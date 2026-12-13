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
        val res = request("GET", "/rest/v1/contacts?select=id,company_id,name,designation,phone,email,department,vtiger_contact_id,created_at&order=name.asc")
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

    suspend fun templates(): List<EmailTemplate> {
        val arr = JSONArray(request("GET", "/rest/v1/email_templates?select=id,name,subject,body&order=created_at.asc"))
        return (0 until arr.length()).map {
            val o = arr.getJSONObject(it)
            EmailTemplate(o.str("id"), o.str("name"), o.str("subject"), o.str("body"))
        }
    }

    suspend fun saveTemplate(t: EmailTemplate, isNew: Boolean) {
        val o = JSONObject().put("name", t.name.trim()).put("subject", t.subject.trim()).put("body", t.body)
        if (isNew) request("POST", "/rest/v1/email_templates", o.toString())
        else request("PATCH", "/rest/v1/email_templates?id=eq.${t.id}", o.toString())
    }

    suspend fun deleteTemplate(id: String) {
        request("DELETE", "/rest/v1/email_templates?id=eq.$id")
    }

    /** Adds a company by name (customer type New) and returns its id. */
    suspend fun addCompany(name: String): String {
        val o = JSONObject().put("name", name.trim()).put("customer_type", "New")
        val res = request("POST", "/rest/v1/companies", o.toString(), extraHeaders = mapOf("Prefer" to "return=representation"))
        return JSONArray(res).getJSONObject(0).getString("id")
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
            .put("annual_revenue", c.annualRevenue ?: JSONObject.NULL)
            .put("lat", c.lat ?: JSONObject.NULL)
            .put("lng", c.lng ?: JSONObject.NULL)
            .put("comp_cameras", c.compCameras.trim())
            .put("comp_telecom", c.compTelecom.trim())
            .put("comp_access", c.compAccess.trim())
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

    /** Every saved visit, read page by page (Supabase sends at most 1,000 rows at a time). */
    suspend fun allVisits(): List<VisitRow> {
        val all = mutableListOf<JSONObject>()
        var from = 0
        while (true) {
            val arr = JSONArray(request("GET", "/rest/v1/visits?select=id,plan_date,company_id,company_name,visit_stage,contact_name,designation,status,feedback,contact_phone,department,crm_event_id,next_action,next_date,next_done,checkin_at,checkout_at&order=plan_date.asc,seq.asc,id.asc&limit=$PAGE&offset=$from"))
            for (i in 0 until arr.length()) all += arr.getJSONObject(i)
            if (arr.length() < PAGE) break
            from += PAGE
        }
        return all.map { o ->
            VisitRow(
                java.time.LocalDate.parse(o.getString("plan_date")),
                if (o.isNull("company_id")) null else o.getString("company_id"),
                o.optString("company_name"), o.optString("visit_stage"), o.optString("contact_name"), o.optString("designation"),
                o.str("status"), o.str("feedback"), o.str("contact_phone"), o.str("department"), o.str("crm_event_id"),
                id = o.str("id"), nextAction = o.str("next_action"), nextDate = o.str("next_date"),
                nextDone = o.optBoolean("next_done", false), checkinAt = o.str("checkin_at"), checkoutAt = o.str("checkout_at"),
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

    /**
     * Saves the day's plan or report. Visits already saved are updated in place (matched by row id, else by company),
     * new ones are added, and only then are dropped ones deleted, so a lost connection never wipes the day.
     * The CRM event link is never written here, so the CRM run's links survive any save.
     * Also keeps each company's contact and the Contacts list up to date (same as the web app).
     */
    suspend fun savePlan(date: String, visits: List<Visit>) {
        val arr = JSONArray(request("GET", "/rest/v1/visits?select=id,company_id,company_name&plan_date=eq.$date&order=seq.asc"))
        data class Row(val id: String, val companyId: String?, val name: String)
        val free = (0 until arr.length()).map {
            val o = arr.getJSONObject(it)
            Row(o.getString("id"), if (o.isNull("company_id")) null else o.getString("company_id"), o.optString("company_name"))
        }.toMutableList()
        fun take(v: Visit): String? {
            var i = if (v.id.isNotBlank()) free.indexOfFirst { it.id == v.id } else -1
            if (i < 0) i = free.indexOfFirst {
                if (v.companyId != null) it.companyId == v.companyId else it.companyId == null && it.name.equals(v.companyName, true)
            }
            return if (i < 0) null else free.removeAt(i).id
        }
        val added = JSONArray()
        visits.forEachIndexed { i, v ->
            val id = take(v)
            val row = v.toJson(date, i + 1)
            if (id != null) request("PATCH", "/rest/v1/visits?id=eq.$id", row.toString()) else added.put(row)
        }
        if (added.length() > 0) request("POST", "/rest/v1/visits", added.toString())
        if (free.isNotEmpty()) request("DELETE", "/rest/v1/visits?id=in.(${free.joinToString(",") { it.id }})")

        val named = visits.filter { it.companyId != null && it.contactName.isNotBlank() }
        val people: MutableList<Contact> = if (named.isEmpty()) mutableListOf() else contacts().toMutableList()
        // New people are added only where the company has no A/C ID yet (they make its Raw Data). At CRM accounts a
        // typed name may just be spelt differently from the CRM contact, so only an exact match is updated there.
        val withAc: Set<String> = if (named.isEmpty()) emptySet() else JSONArray(request("GET",
            "/rest/v1/companies?select=id&crm_account_no=neq.&id=in.(${named.mapNotNull { it.companyId }.distinct().joinToString(",")})")).let { a ->
            (0 until a.length()).map { a.getJSONObject(it).getString("id") }.toSet()
        }
        for (v in visits) {
            val id = v.companyId ?: continue
            // Only filled-in values: a blank visit field never wipes what the company already has.
            val o = JSONObject().put("customer_type", v.customerType)
            if (v.contactName.isNotBlank()) o.put("contact_name", v.contactName.trim())
            if (v.designation.isNotBlank()) o.put("designation", v.designation.trim())
            if (v.consultant.isNotBlank()) o.put("consultant", v.consultant.trim())
            request("PATCH", "/rest/v1/companies?id=eq.$id", o.toString())
            val change = contactChange(v, people) ?: continue
            if (change.id.isNotBlank()) {
                request("PATCH", "/rest/v1/contacts?id=eq.${change.id}", JSONObject(change.fields).toString())
            } else if (id !in withAc) {
                request("POST", "/rest/v1/contacts", JSONObject(change.fields).toString())
                people += Contact("", id, v.contactName.trim(), "", "")
            }
        }
    }


    // ---------- Locations, visit tracking, deals, quotes, photos (app only; never the CRM) ----------

    /** Sets or clears a company's map location without touching its other fields. */
    suspend fun setLocation(companyId: String, lat: Double?, lng: Double?) {
        val o = JSONObject().put("lat", lat ?: JSONObject.NULL).put("lng", lng ?: JSONObject.NULL)
        request("PATCH", "/rest/v1/companies?id=eq.$companyId", o.toString())
    }

    /** Sets a company's website (used for a company added from a scanned card). */
    suspend fun setWebsite(companyId: String, website: String) {
        request("PATCH", "/rest/v1/companies?id=eq.$companyId", JSONObject().put("website", website.trim()).toString())
    }

    /** Saves a check-in or check-out time (ISO) on a visit, or clears it with null. */
    suspend fun setCheck(visitId: String, field: String, iso: String?) {
        require(field == "checkin_at" || field == "checkout_at")
        request("PATCH", "/rest/v1/visits?id=eq.$visitId", JSONObject().put(field, iso ?: JSONObject.NULL).toString())
    }

    suspend fun setNextDone(visitId: String, done: Boolean) {
        request("PATCH", "/rest/v1/visits?id=eq.$visitId", JSONObject().put("next_done", done).toString())
    }

    /** Every visit to one company, newest first. */
    suspend fun companyVisits(companyId: String): List<Visit> {
        val arr = JSONArray(request("GET", "/rest/v1/visits?company_id=eq.$companyId&order=plan_date.desc,seq.asc&select=*"))
        return (0 until arr.length()).map { Visit.fromJson(arr.getJSONObject(it)) }
    }

    // ---------- System integrators (kept apart from customers; never the CRM) ----------

    suspend fun integrators(): List<Integrator> {
        val arr = JSONArray(request("GET", "/rest/v1/system_integrators?select=*&order=company.asc,contact_name.asc"))
        return (0 until arr.length()).map { Integrator.fromJson(arr.getJSONObject(it)) }
    }

    suspend fun saveIntegrator(i: Integrator) {
        val o = i.toJson().put("updated_at", java.time.OffsetDateTime.now().toString())
        if (i.id.isBlank()) request("POST", "/rest/v1/system_integrators", o.toString())
        else request("PATCH", "/rest/v1/system_integrators?id=eq.${i.id}", o.toString())
    }

    suspend fun deleteIntegrator(id: String) {
        request("DELETE", "/rest/v1/system_integrators?id=eq.$id")
    }

    suspend fun siMeetings(): List<SiMeeting> {
        val arr = JSONArray(request("GET", "/rest/v1/si_meetings?select=*&order=met_on.desc,created_at.desc"))
        return (0 until arr.length()).map { SiMeeting.fromJson(arr.getJSONObject(it)) }
    }

    suspend fun saveSiMeeting(m: SiMeeting) {
        if (m.id.isBlank()) request("POST", "/rest/v1/si_meetings", m.toJson().toString())
        else request("PATCH", "/rest/v1/si_meetings?id=eq.${m.id}", m.toJson().toString())
    }

    suspend fun deleteSiMeeting(id: String) {
        request("DELETE", "/rest/v1/si_meetings?id=eq.$id")
    }

    suspend fun deals(): List<Deal> {
        val arr = JSONArray(request("GET", "/rest/v1/opportunities?select=*&order=created_at.desc"))
        return (0 until arr.length()).map { Deal.fromJson(arr.getJSONObject(it)) }
    }

    suspend fun saveDeal(d: Deal) {
        val o = d.toJson()
        if (d.id.isBlank()) request("POST", "/rest/v1/opportunities", o.toString())
        else request("PATCH", "/rest/v1/opportunities?id=eq.${d.id}", o.put("updated_at", java.time.OffsetDateTime.now().toString()).toString())
    }

    suspend fun deleteDeal(id: String) {
        request("DELETE", "/rest/v1/opportunities?id=eq.$id")
    }

    suspend fun quotes(): List<Quote> {
        val arr = JSONArray(request("GET", "/rest/v1/quotes?select=*&order=quote_date.desc,created_at.desc"))
        return (0 until arr.length()).map { Quote.fromJson(arr.getJSONObject(it)) }
    }

    suspend fun saveQuote(q: Quote) {
        if (q.id.isBlank()) request("POST", "/rest/v1/quotes", q.toJson().put("source", "manual").put("needs_review", false).toString())
        else request("PATCH", "/rest/v1/quotes?id=eq.${q.id}", q.toJson().toString())
    }

    /** Marks a quote found by the mail check as checked, optionally linking it to a company. */
    suspend fun confirmQuote(id: String, companyId: String?, companyName: String?) {
        val o = JSONObject().put("needs_review", false)
        if (companyId != null) o.put("company_id", companyId)
        if (companyName != null) o.put("company_name", companyName)
        request("PATCH", "/rest/v1/quotes?id=eq.$id", o.toString())
    }

    suspend fun deleteQuote(id: String) {
        request("DELETE", "/rest/v1/quotes?id=eq.$id")
    }

    /** Photos of one visit ("visit_id") or of all visits to a company ("company_id"), oldest first. */
    suspend fun visitPhotos(field: String, id: String): List<VisitPhoto> {
        require(field == "visit_id" || field == "company_id")
        val arr = JSONArray(request("GET", "/rest/v1/visit_photos?select=*&$field=eq.$id&order=created_at.asc"))
        return (0 until arr.length()).map { VisitPhoto.fromJson(arr.getJSONObject(it)) }
    }

    /** The signed-in user's id (the access token's "sub"); photo files go in a folder named after it. */
    private suspend fun userId(): String = withContext(Dispatchers.IO) {
        refresh(force = false)
        val token = prefs.getString("access_token", null) ?: throw ApiException("Please sign in again")
        val part = token.split('.').getOrNull(1) ?: throw ApiException("Please sign in again")
        val json = String(java.util.Base64.getUrlDecoder().decode(part.trimEnd('=')))
        JSONObject(json).optString("sub").ifBlank { throw ApiException("Please sign in again") }
    }

    /** Uploads an already compressed JPEG for a visit, then adds its row. */
    suspend fun addVisitPhoto(visitId: String, companyId: String?, jpeg: ByteArray) {
        val path = "${userId()}/$visitId/${java.util.UUID.randomUUID()}.jpg"
        requestBytes("POST", "/storage/v1/object/visit-photos/$path", jpeg, "image/jpeg")
        val o = JSONObject().put("visit_id", visitId).put("company_id", companyId ?: JSONObject.NULL).put("path", path)
        request("POST", "/rest/v1/visit_photos", o.toString())
    }

    /** A link to a photo file that works for an hour. */
    suspend fun signedPhotoUrl(path: String): String {
        val res = JSONObject(request("POST", "/storage/v1/object/sign/visit-photos/$path", JSONObject().put("expiresIn", 3600).toString()))
        val signed = res.optString("signedURL").ifBlank { res.optString("signedUrl") }
        if (signed.isBlank()) throw ApiException("Couldn't open the photo")
        return baseUrl + "/storage/v1" + (if (signed.startsWith("/")) signed else "/$signed")
    }

    suspend fun deletePhoto(p: VisitPhoto) {
        request("DELETE", "/storage/v1/object/visit-photos/${p.path}")
        request("DELETE", "/rest/v1/visit_photos?id=eq.${p.id}")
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

    /** Like [request], for a file body (photo upload). */
    private suspend fun requestBytes(method: String, path: String, body: ByteArray, contentType: String): String = withContext(Dispatchers.IO) {
        refresh(force = false)
        val headers = mapOf("Content-Type" to contentType)
        try {
            rawRequest(method, path, null, prefs.getString("access_token", null), headers, body)
        } catch (e: HttpException) {
            if (e.code != 401) throw ApiException(e.message ?: "Request failed")
            refresh(force = true)
            wrap { rawRequest(method, path, null, prefs.getString("access_token", null), headers, body) }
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
        bytes: ByteArray? = null,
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
            val out = bytes ?: body?.toByteArray()
            if (out != null) {
                conn.doOutput = true
                conn.outputStream.use { it.write(out) }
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

        /** Shared by every SupabaseApi (the app and the background check), so only one refresh runs at a time. */
        private val refreshLock = Any()

        /** Supabase sends at most 1,000 rows per request. */
        private const val PAGE = 1000
    }
}
