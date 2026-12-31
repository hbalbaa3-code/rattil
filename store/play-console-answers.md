# إجابات Play Console (Policy → App content)

كل حاجة هنا مبنية على الكود الفعلي (الصلاحيات من الـ AAB نفسه، آخر مراجعة ليها build 221، ديسمبر ٢٠٢٦) وعلى PRIVACY.md.

## الصلاحيات الفعلية في الـ AAB
`POST_NOTIFICATIONS` (تذكيرات اختيارية)، وصلاحيات عادية تضيفها مكتبة WorkManager تلقائيًا (`RECEIVE_BOOT_COMPLETED`, `WAKE_LOCK`, `ACCESS_NETWORK_STATE`). `INTERNET` و`FOREGROUND_SERVICE` متشالين من الـ manifest (المصحف كله جوّه التطبيق، والتطبيق مابيشغّلش خدمة في المقدمة). لا إنترنت، لا موقع، لا كاميرا، لا ميكروفون، لا جهات اتصال، **لا AD_ID**.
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
| Foreground service permissions (لو سأل) | غير منطبق: التطبيق مابيشغّلش foreground service، والصلاحية مش موجودة في الـ AAB |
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

ليه "No" صح: الخطة والتقدّم والإعدادات بتتخزن على الهاتف (ونسخة أندرويد الاحتياطية، لو القارئ مفعّلها، بتاخدها لحساب جوجل بتاعه، مش لينا)، التطبيق مالوش سيرفر ولا بيبعت قراءتك، والمصحف كله جوّه التطبيق، في نسخة Play ونسخة GitHub، فمابينزّلش حاجة ومابيعملش أي طلب شبكة، ومالوش صلاحية `INTERNET` أصلًا. النسخ الاحتياطي التلقائي من نظام أندرويد (مش من التطبيق) مذكور في PRIVACY.md.

ملاحظة صراحة: النسخ القديمة من GitHub (قبل 1.0.221) كانت بتنزّل صفحات المصحف من إصدار عام، فـ GitHub كان بيشوف عنوان الشبكة (IP) لحظة التنزيل، والتطبيق ماكانش بيبعت معاه حاجة. ده مكتوب في PRIVACY.md، ومالوش علاقة بالنسخة الجديدة. لو Google سألت في المراجعة، ده الرد.

## ملاحظات على PRIVACY.md (اختيارية، من غير ما تأخر النشر)
- السياسة فيها بريد التواصل (h.balbaa3.dev@gmail.com) واسم المطوّر، وبتقول إن المصحف كله جوّه التطبيق، وإن من الإصدار 1.0.221 التطبيق مابينزّلش حاجة ومالوش صلاحية إنترنت. رقم الإصدار والتاريخ فيها لازم يطابقوا النسخة اللي هتتنشر، والسياسة الجديدة تتنشر على الرابط قبل النسخة أو معاها. اسم المطوّر فيها Retrofit Labs، زي حساب المطوّر في Play Console.
- الرابط لازم يفضل عام ويتفتح بدون تسجيل دخول (هو كده).

## فحص قبل الإرسال
- Play Console بيعرض صفحة "Publishing overview" بأي بند ناقص — خلّيها فاضية قبل ما تطلب الإنتاج.
