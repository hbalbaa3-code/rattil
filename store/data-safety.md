# Data safety form (Play Console → Policy → App content → Data safety)

- Does your app collect or share any of the required user data types? **No.**
  - Nothing leaves the phone. Every install (Play or GitHub) downloads the Mushaf once from a
    public GitHub release (github.com/hbalbaa3-code/rattil-data); that download, and the
    small updates of changed files from the same release, send no user data, and Rattil makes no
    other network request.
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

## Note, build 177: Google Play's asset delivery library

Since build 177 the Mushaf comes through Google Play's own Play Asset Delivery library (fast-follow
pack). Google's page for the library (developer.android.com/guide/playcore/asset-delivery) lists, in
its data safety table: data collected on usage, device metadata and the application version; used
"to serve the right asset pack to the device and to preserve installed asset packs after an
update"; encrypted; not transferred to third parties; deleted after a fixed retention period.
Rattil itself collects nothing. The owner decides whether the form's answers change.
