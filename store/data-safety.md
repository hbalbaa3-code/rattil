# Data safety form (Play Console → Policy → App content → Data safety)

- Does your app collect or share any of the required user data types? **No.**
  - Nothing is sent to the developer, and Rattil has no server. (If Android's own backup is on,
    Android may copy the Khatma and settings to the reader's Google account; see below.) The copy
    from Google Play carries the whole Mushaf inside the app and makes no network request. Only a
    copy installed from GitHub downloads the Mushaf once from a public GitHub release
    (github.com/hbalbaa3-code/rattil-data), and later only the files that changed; that sends no
    user data, and it is the only use of the internet permission.
  - Android's own cloud backup of app data is handled by the system for the user, not by
    the app, and is not "collection" by the developer.
- Is all of the user data collected by your app encrypted in transit? (Not shown when nothing
  is collected.)
- Do you provide a way for users to request that their data is deleted? Not applicable:
  nothing is collected. (Uninstalling removes everything on the phone.)

Other App content answers:

- **Privacy policy:** https://github.com/hbalbaa3-code/rattil-data/blob/main/PRIVACY.md
- **Ads:** No.
- **App access:** All functionality is available without special access.
- **Content rating:** answer the questionnaire as a reference app: no violence, sexual
  content, gambling, user interaction or sharing of location. Expected: Everyone / PEGI 3.
- **Target audience:** 13+ (or "all ages" if you are ready for the Families policy; 13+ is
  simpler and Rattil does not target children).
- **News app:** No. **Government app:** No. **Financial features:** None. **Health:** None.
