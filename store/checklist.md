# Before publishing on Google Play

## Account and testing
- [x] Play Console developer account created (23 Nov 2026, personal, trader status: non-trader).
- [x] Identity, contact phone and Android device verified.
- [ ] New personal accounts: a **closed test** with **at least 12 testers opted in for 14
      days in a row** before production can be requested. Start this as early as possible.
      Testers join through the test link and install from Play (not the GitHub APK).

## Signing (keep your own Khatma)
- [x] (28 Nov 2026: done, Play signing key = `2B:B2:58:E3…5E:31`, same as GitHub builds.) When creating the app, choose to **use your own app signing key** and upload
      your copy of `rattil.jks` (alias `rattil`, kept off the repository) with Google's PEPK tool, as Play Console shows.
      Then the Play version is signed like the GitHub builds and installs over them, keeping
      the Khatma. (If Google generates a new key instead, the Play version cannot replace the
      installed one: uninstalling would lose the Khatma, so make a backup file first.)
- [x] Upload `rattil.aab` from the latest `build-N` release (Play takes the bundle). build-110 sent for review on 28 Nov 2026 (closed test "Alpha", testers: Google Group rattil-khatma-tester@googlegroups.com, all countries).

## App content
- [ ] Privacy policy, Data safety, content rating, target audience, ads: see
      `play-console-answers.md` (and `data-safety.md`).
- [ ] Store listing in Arabic (default) and English: see `listing.md`; graphics are ready:
      `feature-graphic-ar.png`, `feature-graphic-en.png`, `screenshots/ar|en/01-08.png`.
- [ ] Hadith English in the store (owner, 21 Dec 2026): from build 214 on, five hadith read
      differently in English (al-Bukhari 6464, 5054, 5031, 39; Muslim 1893's chain). The English
      screenshots and the Play video must show the new wording; `screenshots/en/07.png` shows
      al-Bukhari 39's old line ("take good news"). Not yet: wait until the owner has seen the new
      store design, then remake them with it.
- [ ] Testers: `testers-plan.md` (aim for 20 sign-ups; 12+ must stay opted in 14 days).

## Rights
- [x] Licences and credits screen in the app (Settings → About).
- [x] The Mushaf fonts belong to the King Fahd Complex. Written permission came on 6 Dec 2026
      (the Complex's Administrative Communications, comm@qurancomplex.gov.sa): use the Complex's
      electronic releases published on its official site, follow its usage policy, no change to
      the version used, keep its intellectual property and credit the font to the Complex, and no
      commercial use or income of any kind. The owner confirmed all of it the same day. The credit
      (app and listing) says: the Complex's release, used with its permission unmodified, all
      rights the Complex's, Rattil independent, free, earning nothing.
- [x] Check that the 604 page fonts we ship are the ones the Complex publishes (owner, 6 Dec
      2026). Done 11 Dec 2026: they are the QPC V2 set that the Nov request named and the Complex
      approved on 6 Dec. Its site publishes no page fonts and no longer offers its Windows
      program, and taking the fonts out of that program would mean changing them. Ours come from
      Quran.com's WOFF2 copies, converted to TTF with no change to any glyph; all 604 pages
      render complete, and page starts and sajdah marks match the printed Mushaf (owner, 11 Dec).

## Quality
- [x] Look through the 604-page proof once (Actions → Test bot → Run workflow → "proof";
      then the `mushaf-proof` pre-release). Done: all pages clean.
- [x] The test bot runs on Android 15 (API 35); CI checks 16 KB alignment and lists the
      merged manifest's permissions on every build ("Permissions" notice).
- [x] Signing key and passwords in the Actions secrets only; the public repo has neither.
- [x] The icon, 512 × 512 for the store: `store/icon-512.png` (the emerald seal on its own colour, since 14 Dec 2026).
- [ ] Your own page-turn recording, if you make one.
