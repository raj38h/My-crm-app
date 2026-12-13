# CLAUDE.md

Instructions for Claude (and anyone) adding features to this repo.

## What this is

A sales-visit planner for one field sales rep, in two clients that share one Supabase backend:

- **Android app** (`app/`): Kotlin + Jetpack Compose, Material 3. Plain HTTP to Supabase (no SDK).
- **Web app** (`web/`): React + Vite + TypeScript. Same features and the same tables.

Daily flow: pick companies, fill each visit, send the morning **"Today's Plan"** WhatsApp message.
In the evening, fill the **day report** and send it. Then download the Excel sheets (the vertical
key-account sheet and the visit tracker). The History tab shows past plans and reports.

## Hard rules

- **The repo is PUBLIC.** Never commit any of these:
  - secrets: the Supabase service_role/secret keys, keystores or passwords
  - customer data: company names, contact names, phone numbers, emails
  - CRM URLs or personal emails

  The Supabase *publishable* key is fine, and it's already in `gradle.properties` and `web/src/api.ts`.
- Customer data lives only in Supabase. To load or fix data, run SQL in the Supabase dashboard. Never seed it from the repo.
- Keep Android and web in step: a feature added to one goes into the other in the same change.
- Free tiers only (GitHub Actions on a public repo, Supabase Free, Vercel Hobby). Ask before anything that costs money.
- Before you change the DB schema, write a migration file. Apply it in production **before** pushing code that needs it, or the installed app breaks.

## Layout

```
app/src/main/java/com/raj/mycrm/
  Models.kt          data classes, CRM option lists, validation (emailProblem, rawDataMissing, rawDataState)
  SupabaseApi.kt     auth (single-flight token refresh, retry once on 401) and REST calls
  MainActivity.kt    AppState (screens, selection, save/send)
  Screens.kt         all Compose screens
  ReportFormatter.kt plan and day-report WhatsApp text
  Sheets.kt, Xlsx.kt Excel export (vertical sheet + visit tracker)
  Updater.kt         self-update from the latest GitHub release
  EmailTemplates.kt  email template blanks (web: email.ts)
  Assistant.kt       CRM to-do list (events, Raw Data, approvals) + 2-hourly background check and notifications
app/src/test/        unit tests (ReportFormatterTest etc.)
web/src/             model.ts, api.ts, assistant.ts, report.ts, sheets.ts, xlsx.ts, App.tsx, styles.css, report.test.ts
supabase/migrations/ schema, in order
```

## Build, test, release

- **Android:** every push to `main` that touches anything outside `web/` runs `.github/workflows/android.yml`. It does three things:
  1. runs the unit tests and checks that the Excel output opens;
  2. builds a signed APK (the keystore comes from the `KEYSTORE_B64` / `KEYSTORE_PASSWORD` Actions secrets);
  3. publishes GitHub Release `build-N` with `VisitPlan-N.apk`.

  The app checks `releases/latest` and offers the update in-app.
- Locally: `./gradlew testDebugUnitTest` (needs JDK 17 + Android SDK). If you have no SDK, push and read the Actions log.
- **Web:** `cd web && npm ci && npm test && npx tsc --noEmit -p . && npm run build`. Vercel auto-deploys `main`. The project root dir is `web`, `web/vercel.json` has the SPA rewrite, and the custom domain is a subdomain whose DNS is at the registrar.
- Do not loosen the release signing or the update check. Before the repo goes private, the APK hosting and the updater must move off public GitHub releases.

## Supabase

- Tables, all with RLS "own rows" (`user_id = auth.uid()`):
  - `companies`: name, customer_type, crm_account_no (Vtiger `ACC…`), industry, sub_industry, annual_revenue, employees, cin, gstin, website, ownership, city, pincode, raw_data_status, raw_data_no, sr, month_plan
  - `contacts`: company_id, name, department, designation, phone, email
  - `visits`: plan_date, seq, company, stage, meeting_time, contact fields, report fields (status, feedback, contact_phone, contact_email, department), crm_event_id
  - `profile`: emp_id, owner_name, quarter
  - `email_templates`: name, subject, body (filled blanks: {name} {first name} {company} {designation} {date} {stage}; Gmail opens with it, Raj presses Send)
  - `system_integrators` (+ `si_meetings` log): Raj's SI partners, kept apart from companies/contacts. Never in the CRM, Raw Data, events, Excel or the Assistant.
- To change the schema, add `supabase/migrations/<timestamp>_<name>.sql` (idempotent: `add column if not exists`), run it in the dashboard SQL editor, then push the code.
- Email confirmation is on for sign-up.
- Saving a plan or report updates that day's visit rows in place (matched by row id, else company), adds new ones, then deletes dropped ones. It never writes `crm_event_id`: only the CRM run sets it. It also adds the visit's contact to `contacts` (new people only at companies without an A/C ID).

## Vtiger CRM rules (phase 2: Claude enters data in the CRM)

The CRM is Vtiger NG. In the new UI, Leads are called "Raw Data" (`module=inquiries`) and Opportunities are called "Deals". Option lists come from `/api/apps/modules?app=vtiger&name=<module>`.

**Events** (one per held visit):
- Name = the organization name in CAPS. Status **Held**. Event Mode **Onsite Meeting**. Activity Type **Onsite meeting**.
- Activity Types = the visit stage. Use one of the 8 CRM values in `VISIT_STAGES`, e.g. FOLLOWUP or SALES PRESENTATION.
- Account Type **CUSTOMER**. Location **Goa**. Account = the CRM organization.
- Times: plain website times between 10:00 and 18:00. 3–4 visits a day spread across the day, each at least 1 h, with at least 40 min between visits. Random start times. Set the start first, then the end (changing the start resets the end).
- No CRM account means no event. Hold the visit until its Raw Data is approved.

**Raw Data** (a new contact or company):
- Needed when a company has a contact but no A/C ID ("Raw Data pending"). It's also used for new contacts at existing accounts. Approval takes 1–3 days, then the A/C ID goes into the app.
- Required:
  - first and last name, Title (CRM list, e.g. IT HEAD)
  - mobile
  - **company-domain email** (no gmail, yahoo etc.; see `emailProblem`)
  - company name in CAPS, Organization link
  - **CIN or GST**
  - industry and sub-industry, ownership (PRIVATE / PUBLIC / GOVERNMENT), annual revenue in INR
  - **number of employees**
  - website, email domain
  - city, state Goa, country India, PIN
- Fixed values:
  - Lifecycle Raw Data, Status New, Region INDIA
  - Sales Territory IND KRT-GOA, Sales Offices BANGALORE
  - Data Source FIELD SALES / Sub Source DIRECT CUSTOMER
  - Type of Raw Data CUSTOMER, Key Account ticked
  - **Contact Created? = No**
- Use "View Full Form", because the quick form lacks CIN and the other fields.
- Auto mode (the rep's decision): Claude saves Raw Data itself. Only for real companies and contacts the rep added from visits, never test entries. Check for an existing record first. If a required field is missing, skip it and flag it; never save an incomplete record.
- Account IDs: fill from the CRM only when the organization is a certain match; list unsure ones for the rep.

## Conventions

- UI text is short and plain. Keep the theme (teal / navy / cream, Plus Jakarta Sans).
- The Excel exports stay plain: no highlight colours and no extra columns unless asked.
- The final WhatsApp text is always editable before sending.
- Commit messages say what changed for the user.
