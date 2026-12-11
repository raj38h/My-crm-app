# quote-intake

Adds quotes found in sent mail to the quote tracker. Insert only: it never reads, changes or deletes rows.

- URL: `POST https://<project-ref>.supabase.co/functions/v1/quote-intake`
- Auth: header `x-intake-key`, compared with the `QUOTE_INTAKE_KEY` function secret (at least 32 characters). JWT verification is off for this function.
- Owner: rows are written for the user in the `QUOTE_OWNER_ID` function secret.
- Until both secrets are set it answers 503 `not set up`.

Body: one object, an array, or `{ "quotes": [...] }`, at most 25 per call.

| field | required | notes |
|---|---|---|
| `source_key` | yes | unique per quote, e.g. `gmail:<message id>:<attachment name>`; 6–200 of `A-Z a-z 0-9 : . _ @ -` |
| `company_name` | one of these two | as written on the quote |
| `quote_no` | one of these two | |
| `quote_date` | no | `YYYY-MM-DD`; today if left out |
| `products` | no | |
| `value` | no | number, or text like `1,25,000` / `₹ 4,500.50` |
| `notes` | no | |

Every row is saved with `source = 'email'`, `needs_review = true`, `status = 'Sent'` and no company link; the app shows it under "Needs review" so the company can be matched and the row confirmed. A `source_key` already saved is skipped, not changed.

Reply: `{ "inserted": n, "already_saved": [keys], "rejected": [{ "index", "error" }] }`.

Tests: `node --experimental-strip-types --test supabase/functions/quote-intake/validate.test.ts`
