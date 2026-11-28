# Before publishing on Google Play

## Account and testing
- [x] Play Console developer account created (23 Nov 2026, personal, trader status: non-trader).
- [ ] Identity verified by Google (waiting), then contact phone and Android device verification
      (Play Console app on the phone). Steps in `publish-guide.md`.
- [ ] New personal accounts: a **closed test** with **at least 12 testers opted in for 14
      days in a row** before production can be requested. Start this as early as possible.
      Testers join through the test link and install from Play (not the GitHub APK).

## Signing (keep your own Khatma)
- [ ] When creating the app, choose to **use your own app signing key** and upload
      your copy of `rattil.jks` (alias `rattil`, kept off the repository) with Google's PEPK tool, as Play Console shows.
      Then the Play version is signed like the GitHub builds and installs over them, keeping
      the Khatma. (If Google generates a new key instead, the Play version cannot replace the
      installed one: uninstalling would lose the Khatma, so make a backup file first.)
- [ ] Upload `rattil.aab` from the latest `build-N` release (Play takes the bundle).

## App content
- [ ] Privacy policy, Data safety, content rating, target audience, ads: see
      `play-console-answers.md` (and `data-safety.md`).
- [ ] Store listing in Arabic (default) and English: see `listing.md`; graphics are ready:
      `feature-graphic-ar.png`, `feature-graphic-en.png`, `screenshots/ar|en/01-06.png`.
- [ ] Testers: `testers-plan.md` (aim for 20 sign-ups; 12+ must stay opted in 14 days).

## Rights
- [x] Licences and credits screen in the app (Settings → About).
- [ ] The Mushaf fonts belong to the King Fahd Complex. Their end-user licence allows using,
      copying and distributing them free of charge, unmodified and never sold; Rattil is
      free and ships them as they are. For a public app, asking the Complex for written
      confirmation is the safest step (their developers' platform: qurancomplex.gov.sa).

## Quality
- [x] Look through the 604-page proof once (Actions → Test bot → Run workflow → "proof";
      then the `mushaf-proof` pre-release). Done: all pages clean.
- [x] The test bot runs on Android 15 (API 35); CI checks 16 KB alignment and lists the
      merged manifest's permissions on every build ("Permissions" notice).
- [ ] Signing key and passwords moved to the repository's Actions secrets (same key), then
      removed from the repo: on the owner's PC.
- [x] The icon, 512 × 512 for the store: `store/icon-512.png` (the emerald seal on matte black).
- [ ] Your own page-turn recording, if you make one.
