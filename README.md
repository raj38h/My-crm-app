# Visit Plan (my-crm-app)

Sales visit planner: Android app + web app on one Supabase backend.

1. Pick the companies you will visit today and fill in each visit.
2. Send the morning "Today's Plan" on WhatsApp (text is editable first). "Save only" works for back-dated visits.
3. In the evening, fill the day report (status, contact, feedback) and send it.
4. History tab: past plans and reports. Companies tab: filters for Raw Data pending / awaiting approval / no A/C ID.
5. Download Excel: vertical key-account sheet and visit tracker.

Phase 2: CRM Events for held visits and CRM Raw Data for new contacts. See the rules in [CLAUDE.md](CLAUDE.md).

## Install

- **Android:** every push to `main` builds a signed APK on GitHub Actions and publishes it as Release `build-N`. Install `VisitPlan-N.apk` once; after that the app updates itself.
- **Web:** `web/` deploys to Vercel automatically on push.

## Setup

- Backend: Supabase (free tier). Schema in `supabase/migrations/`. Run new migrations in the SQL editor before pushing code that needs them.
- `gradle.properties` / `web/src/api.ts` hold the Supabase URL and the publishable key only.
- The signing key is stored in GitHub Actions secrets (`KEYSTORE_B64`, `KEYSTORE_PASSWORD`), not in the repo.

Working on this with Claude? Read [CLAUDE.md](CLAUDE.md) first.
