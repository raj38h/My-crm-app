# Visit Plan (my-crm-app)

Android app for Raj's daily sales visit plan.

1. Pick the companies you will visit today.
2. Fill in each visit: New/Existing, type of visit/stage, meeting time, contact, designation, consultant/project.
3. Tap **Send on WhatsApp**: the plan is saved and WhatsApp opens with the "Today's Plan" report ready to send.

Phase 2 (planned): create a matching Event in Vtiger CRM for every saved visit (`visits.crm_event_id`).

## Install

Every push to `main` builds an APK on GitHub Actions and publishes it under **Releases**.
Download `VisitPlan-N.apk` on the phone and open it (allow "install unknown apps" once).

## Setup

- Backend: Supabase (free tier). Schema in `supabase/migrations/`.
- Set `SUPABASE_URL` and `SUPABASE_KEY` (publishable key) in `gradle.properties`.
- The release signing key is stored as GitHub Actions secrets (`KEYSTORE_B64`, `KEYSTORE_PASSWORD`), not in the repo.
