package com.raj.mycrm

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

class ApiException(message: String) : Exception(message)

/** An HTTP error from Supabase, before it is turned into a message for the screen. */
class HttpException(val code: Int, message: String) : Exception(message)

/**
 * Small Supabase client over plain HTTP (Auth + PostgREST).
 * Keeps the session in SharedPreferences and refreshes it when it expires.
 */
class SupabaseApi(context: Context) {
    private val baseUrl = BuildConfig.SUPABASE_URL.trimEnd('/')
    private val apiKey = BuildConfig.SUPABASE_KEY
    private val prefs = context.getSharedPreferences("session", Context.MODE_PRIVATE)

    val isSignedIn: Boolean get() = prefs.getString("refresh_token", null) != null
    val email: String? get() = prefs.getString("email", null)

    // ---------- Auth ----------

    suspend fun signIn(email: String, password: String) {
        val body = JSONObject().put("email", email).put("password", password)
        val res = request("POST", "/auth/v1/token?grant_type=password", body.toString(), auth = false)
        saveSession(JSONObject(res))
    }

    /** Returns true when signed in straight away, false when Supabase wants the email confirmed first. */
    suspend fun signUp(email: String, password: String): Boolean {
        val body = JSONObject().put("email", email).put("password", password)
        val res = JSONObject(request("POST", "/auth/v1/signup", body.toString(), auth = false))
        return if (res.has("access_token")) {
            saveSession(res); true
        } else false
    }

    fun signOut() = prefs.edit().clear().apply()

    private fun saveSession(o: JSONObject) {
        val expiresIn = o.optLong("expires_in", 3600)
        prefs.edit()
            .putString("access_token", o.getString("access_token"))
            .putString("refresh_token", o.getString("refresh_token"))
            .putLong("expires_at", System.currentTimeMillis() / 1000 + expiresIn - 60)
            .putString("email", o.optJSONObject("user")?.optString("email") ?: email)
            .commit() // write now, so a closed app never loses a rotated refresh token
    }

    private val refreshLock = Any()

    /**
     * Gets a fresh access token. One refresh at a time: Supabase refresh tokens are single-use,
     * and two parallel refreshes could get the whole session revoked. Only a refresh token the
     * server rejects signs Raj out; no network or a server hiccup keeps him signed in.
     */
    private fun refresh(force: Boolean) = synchronized(refreshLock) {
        val expiresAt = prefs.getLong("expires_at", 0)
        if (!force && System.currentTimeMillis() / 1000 < expiresAt) return@synchronized
        val refresh = prefs.getString("refresh_token", null) ?: throw ApiException("Please sign in again")
        val body = JSONObject().put("refresh_token", refresh)
        val res = try {
            rawRequest("POST", "/auth/v1/token?grant_type=refresh_token", body.toString(), null, emptyMap())
        } catch (e: HttpException) {
            if (e.code == 400 || e.code == 401 || e.code == 403) {
                prefs.edit().remove("refresh_token").commit()
                throw ApiException("Session expired. Please sign in again.")
            }
            throw ApiException(e.message ?: "Request failed")
        }
        saveSession(JSONObject(res))
    }

    // ---------- Data ----------

    suspend fun companies(): List<Company> {
        val res = request("GET", "/rest/v1/companies?select=*&order=sr.asc.nullslast,name.asc")
        val arr = JSONArray(res)
        return (0 until arr.length()).map { Company.fromJson(arr.getJSONObject(it)) }
    }

    suspend fun contacts(): List<Contact> {
        val res = request("GET", "/rest/v1/contacts?select=id,company_id,name,designation,phone,email,department,vtiger_contact_id&order=name.asc")
        val arr = JSONArray(res)
        return (0 until arr.length()).map { Contact.fromJson(arr.getJSONObject(it)) }
    }

    suspend fun saveContact(c: Contact, isNew: Boolean) {
        val o = JSONObject()
            .put("company_id", c.companyId ?: JSONObject.NULL)
            .put("name", c.name.trim())
            .put("designation", c.designation.trim())
            .put("phone", c.phone.trim())
            .put("email", c.email.trim())
            .put("department", c.department.trim())
        if (isNew) request("POST", "/rest/v1/contacts", o.toString())
        else request("PATCH", "/rest/v1/contacts?id=eq.${c.id}", o.toString())
    }

    suspend fun deleteContact(id: String) {
        request("DELETE", "/rest/v1/contacts?id=eq.$id")
    }

    suspend fun saveCompany(c: Company, isNew: Boolean) {
        val o = JSONObject()
            .put("name", c.name.trim())
            .put("customer_type", c.customerType)
            .put("contact_name", c.contactName.trim())
            .put("designation", c.designation.trim())
            .put("consultant", c.consultant.trim())
            .put("crm_account_no", c.crmAccountNo.trim().uppercase().ifBlank { null } ?: JSONObject.NULL)
            .put("industry", c.industry.trim())
            .put("sub_industry", c.subIndustry.trim())
            .put("cin", c.cin.trim().uppercase())
            .put("gstin", c.gstin.trim().uppercase())
            .put("website", c.website.trim())
            .put("ownership", c.ownership)
            .put("city", c.city.trim().uppercase())
            .put("pincode", c.pincode.trim())
            .put("employees", c.employees ?: JSONObject.NULL)
        if (isNew) request("POST", "/rest/v1/companies", o.toString())
        else request("PATCH", "/rest/v1/companies?id=eq.${c.id}", o.toString())
    }

    suspend fun deleteCompany(id: String) {
        request("DELETE", "/rest/v1/companies?id=eq.$id")
    }

    /** Adds many company names at once; names that already exist are skipped. */
    suspend fun importCompanies(names: List<String>) {
        if (names.isEmpty()) return
        val arr = JSONArray()
        names.forEach { arr.put(JSONObject().put("name", it)) }
        request(
            "POST", "/rest/v1/companies?on_conflict=user_id,name", arr.toString(),
            extraHeaders = mapOf("Prefer" to "resolution=ignore-duplicates,return=minimal"),
        )
    }

    /** The most recent earlier visit to this company, used to pre-fill a new plan. */
    suspend fun lastVisit(companyId: String, before: String): Visit? {
        val res = request("GET", "/rest/v1/visits?select=*&company_id=eq.$companyId&plan_date=lt.$before&order=plan_date.desc&limit=1")
        val arr = JSONArray(res)
        return if (arr.length() > 0) Visit.fromJson(arr.getJSONObject(0)) else null
    }

    suspend fun allVisits(): List<VisitRow> {
        val res = request("GET", "/rest/v1/visits?select=plan_date,company_id,company_name,visit_stage,contact_name,designation,status,feedback,contact_phone,department,crm_event_id&order=plan_date.asc,seq.asc")
        val arr = JSONArray(res)
        return (0 until arr.length()).map {
            val o = arr.getJSONObject(it)
            VisitRow(
                java.time.LocalDate.parse(o.getString("plan_date")),
                if (o.isNull("company_id")) null else o.getString("company_id"),
                o.optString("company_name"), o.optString("visit_stage"), o.optString("contact_name"), o.optString("designation"),
                o.str("status"), o.str("feedback"), o.str("contact_phone"), o.str("department"), o.str("crm_event_id"),
            )
        }
    }

    suspend fun profile(): Profile {
        val arr = JSONArray(request("GET", "/rest/v1/profile?select=*"))
        if (arr.length() == 0) return Profile()
        val o = arr.getJSONObject(0)
        return Profile(o.optString("emp_id"), o.optString("owner_name"), o.optString("quarter"), o.str("claude_url"))
    }

    suspend fun saveProfile(p: Profile) {
        val o = JSONObject().put("emp_id", p.empId.trim()).put("owner_name", p.ownerName.trim()).put("quarter", p.quarter.trim())
        request("POST", "/rest/v1/profile?on_conflict=user_id", o.toString(),
            extraHeaders = mapOf("Prefer" to "resolution=merge-duplicates,return=minimal"))
    }

    suspend fun visitsFor(date: String): List<Visit> {
        val res = request("GET", "/rest/v1/visits?select=*&plan_date=eq.$date&order=seq.asc")
        val arr = JSONArray(res)
        return (0 until arr.length()).map { Visit.fromJson(arr.getJSONObject(it)) }
    }

    /** Replaces the day's plan with these visits and remembers contacts on each company.
     *  Each visit keeps its CRM event id, so a re-saved day doesn't lose its events or duplicate them. */
    suspend fun savePlan(date: String, visits: List<Visit>) {
        request("DELETE", "/rest/v1/visits?plan_date=eq.$date")
        if (visits.isNotEmpty()) {
            val arr = JSONArray()
            visits.forEachIndexed { i, v -> arr.put(v.toJson(date, i + 1)) }
            request("POST", "/rest/v1/visits", arr.toString())
        }
        for (v in visits) {
            val id = v.companyId ?: continue
            val o = JSONObject()
                .put("customer_type", v.customerType)
                .put("contact_name", v.contactName.trim())
                .put("designation", v.designation.trim())
                .put("consultant", v.consultant.trim())
            request("PATCH", "/rest/v1/companies?id=eq.$id", o.toString())
        }
    }

    // ---------- HTTP ----------

    private suspend fun request(
        method: String,
        path: String,
        body: String? = null,
        auth: Boolean = true,
        extraHeaders: Map<String, String> = emptyMap(),
    ): String = withContext(Dispatchers.IO) {
        if (baseUrl.contains("YOUR-PROJECT")) throw ApiException("App is not connected to Supabase yet")
        if (!auth) return@withContext wrap { rawRequest(method, path, body, null, extraHeaders) }
        refresh(force = false)
        try {
            rawRequest(method, path, body, prefs.getString("access_token", null), extraHeaders)
        } catch (e: HttpException) {
            if (e.code != 401) throw ApiException(e.message ?: "Request failed")
            // Token rejected early (clock skew, revoked): refresh once and try again.
            refresh(force = true)
            wrap { rawRequest(method, path, body, prefs.getString("access_token", null), extraHeaders) }
        }
    }

    private inline fun wrap(block: () -> String): String =
        try { block() } catch (e: HttpException) { throw ApiException(e.message ?: "Request failed") }

    private fun rawRequest(
        method: String,
        path: String,
        body: String?,
        token: String?,
        extraHeaders: Map<String, String>,
    ): String {
        val conn = URL(baseUrl + path).openConnection() as HttpURLConnection
        try {
            conn.requestMethod = method
            conn.connectTimeout = 15000
            conn.readTimeout = 20000
            conn.setRequestProperty("apikey", apiKey)
            conn.setRequestProperty("Authorization", "Bearer ${token ?: apiKey}")
            conn.setRequestProperty("Content-Type", "application/json")
            conn.setRequestProperty("Accept", "application/json")
            extraHeaders.forEach { (k, v) -> conn.setRequestProperty(k, v) }
            if (body != null) {
                conn.doOutput = true
                conn.outputStream.use { it.write(body.toByteArray()) }
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader()?.use { it.readText() } ?: ""
            if (code !in 200..299) {
                val msg = try {
                    val o = JSONObject(text)
                    o.optString("msg").ifBlank { o.optString("message") }
                        .ifBlank { o.optString("error_description") }
                        .ifBlank { o.optString("error") }
                } catch (e: Exception) { "" }
                throw HttpException(code, msg.ifBlank { "Request failed ($code)" })
            }
            return text
        } finally {
            conn.disconnect()
        }
    }

    companion object {
        fun enc(s: String): String = URLEncoder.encode(s, "UTF-8")
    }
}
