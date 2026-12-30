# Kebab cart POS (Phase 4: cashier app)

## What the app does now
First-run setup, menu editor behind an admin PIN (products, sizes, add-ons, sold out, deactivate),
selling, cash and QRIS checkout, queue numbers, receipt preview (58mm). Works without internet.

## Not built yet
Printing (Phase 5), cloud and Google Sheets sync (Phase 6), sales history, voids and staff (Phase 7).
Sales stay on the tablet only. Use this build for TESTING, not for real sales.

## Get the APK with GitHub (no Android Studio needed)
1. Create a free account at github.com, then a new PRIVATE repository.
2. Upload everything in this folder, including the hidden .github folder.
3. Open the repository's Actions tab and wait for "Build test APK".
4. Download "kasir-kebab-test-apk" from the finished run, unzip it, copy the APK to the tablet and install it.
The app installs as "Kasir Kebab (uji)". Test builds are signed with a throwaway key kept in the Actions cache. If GitHub drops the cache
(after about a week without builds), uninstall the old test app before installing the new one.

## Checks
Passed: core logic (cart, money, dates, PIN, 58mm receipt layout).
Type-checked with stand-ins for Android libraries: data and view-model code.
NOT compiled: the screens. No real build has run yet, so expect the first one to need fixes.
The Supabase SQL (supabase/) passed local tests in Phase 3; it is not on a real project yet.

## Set up Supabase (only needed for Phase 6)
1. Create a free project, open SQL Editor, run supabase/migrations/0001_schema.sql once.
2. Add one user for the tablet, then: insert into members values ('<tablet user id>', 'device');
Do not run supabase/tests on the real project. Never put the service_role key in the app.
