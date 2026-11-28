# إجابات Play Console (Policy → App content)

كل حاجة هنا مبنية على الكود الفعلي لـ build-43 (الصلاحيات من الـ AAB نفسه) وعلى PRIVACY.md.

## الصلاحيات الفعلية في الـ AAB
`INTERNET`، `POST_NOTIFICATIONS` (تذكيرات اختيارية)، وصلاحيات عادية تضيفها مكتبة WorkManager تلقائيًا (`RECEIVE_BOOT_COMPLETED`, `WAKE_LOCK`, `ACCESS_NETWORK_STATE`, `FOREGROUND_SERVICE`). لا موقع، لا كاميرا، لا ميكروفون، لا جهات اتصال، **لا AD_ID**.
فحوصات تقنية عدّت: `targetSdk = 36` (مطلوب للتطبيقات الجديدة من ٣١ أغسطس ٢٠٢٦)، والمكتبات native (٢ مكتبة من androidx) محاذاتها 16 KB.

## الإجابات

| القسم | الإجابة |
|---|---|
| Privacy policy | https://github.com/hbalbaa3-code/rattil-data/blob/main/PRIVACY.md |
| App access | All functionality is available without special access (لا حساب ولا تسجيل دخول) |
| Ads | **No, my app does not contain ads** |
| Content rating | استبيان IARC — الفئة **Reference, News, or Educational** (انظر تحت) |
| Target audience | **13–15، 16–17، 18+** (بدون 12 وأقل). Appeal to children: No |
| News app | No |
| COVID-19 contact tracing / status | No |
| Data safety | **No data collected, No data shared** (انظر تحت) |
| Government app | No |
| Financial features | None / My app doesn't provide any financial features |
| Health apps | My app doesn't have any health features |
| Advertising ID | **No** (التطبيق مش بيستخدمه) |
| Foreground service permissions (لو سأل) | التطبيق نفسه ما بيشغّلش foreground service؛ الصلاحية العادية جاية من مكتبة WorkManager |
| Photo/video permissions | غير منطبق |

## استبيان تصنيف المحتوى (IARC)
- Email: بريدك. Category: **Reference, News, or Educational**.
- كل الأسئلة **No**: عنف، دم، محتوى جنسي أو عُري، لغة خشنة، مخدرات/كحول/تبغ، قمار، محتوى يخيف.
- User-generated content: No. User-to-user interaction/sharing: No. Location sharing: No. Digital purchases: No. Unrestricted internet access/browser: No.
- المتوقع: **Everyone / PEGI 3 / USK 0**. (لازم تعمل الاستبيان — التطبيقات غير المصنّفة مش مسموحة.)

## Data safety — إجابات الاستمارة
1. Does your app collect or share any of the required user data types? → **No**.
2. تحت اللي قبل: مفيش حاجة تتملي (مفيش types، لا encryption ولا deletion question).
3. Privacy policy URL → نفس الرابط.

ليه "No" صح: الخطة والتقدّم والإعدادات بتتخزن على الهاتف فقط، التطبيق مالوش سيرفر ولا بيبعت قراءتك، ونسخة Play فيها المصحف جوّه التطبيق نفسه فمابتتصلش بالإنترنت خالص (نسخة GitHub بس هي اللي بتنزّله من إصدار عام). النسخ الاحتياطي التلقائي من نظام أندرويد (مش من التطبيق) مذكور في PRIVACY.md.

ملاحظة صراحة: GitHub بيشوف عنوان الشبكة (IP) لحظة التنزيل — ده طلب عادي لملف عام والتطبيق مابيبعتش معاه حاجة، وده مكتوب في PRIVACY.md. لو Google اعترضت في المراجعة، ده الرد.

## ملاحظات على PRIVACY.md (اختيارية، من غير ما تأخر النشر)
- السياسة بتوجّه الأسئلة لـ GitHub Issues بدون بريد. Play بيطلب بريد تواصل في صفحة المتجر، وده كفاية، بس إضافة سطر بالبريد أو ذكر Google Play أحسن.
- الرابط لازم يفضل عام ويتفتح بدون تسجيل دخول (هو كده).

## فحص قبل الإرسال
- Play Console بيعرض صفحة "Publishing overview" بأي بند ناقص — خلّيها فاضية قبل ما تطلب الإنتاج.
