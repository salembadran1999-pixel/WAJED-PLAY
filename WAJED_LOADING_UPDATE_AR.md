# تحديث شاشة تجهيز واجد بلاي

## ما تم تعديله
- إضافة شاشة تجهيز متوافقة مع الوضعين الأفقي والرأسي وبألوان وهوية واجد بلاي.
- إظهار حالة التحقق من الهوست والاشتراك، ثم تحميل المكتبة، مع توضيح أن الدخول يتم تلقائيًا بعد اكتمال الاتصال.
- عرض التحميل على هيئة مراحل فعلية (وليس نسبة تنزيل وهمية).
- ربط الشاشة بحالة `isLoading` و`loadingMessage` الحالية؛ عند نجاح الاتصال ينتقل التطبيق تلقائيًا إلى الصفحة الرئيسية، وعند الفشل يعود لمسار الخطأ الحالي.
- إزالة طلب مصادقة Xtream الإضافي بعد `resolve`؛ لأن مسار Host Manager موثق في المشروع على أنه يتحقق من بيانات الحساب على الهوست المحدد. هذا يلغي round-trip شبكيًا قبل تحميل المكتبة.
- تحميل القنوات والأفلام والمسلسلات ما زال متوازيًا داخل `XtreamApi.loadLibrary` كما هو مطبق أصلًا.

## ملفات التحديث
- `app/src/main/java/com/goldeniptv/player/ui/screens/WajedLoadingScreen.kt` (جديد)
- `app/src/main/java/com/goldeniptv/player/ui/screens/GoldenApp.kt`
- `app/src/main/java/com/goldeniptv/player/ui/viewmodel/GoldenViewModel.kt`

## ملاحظة تحقق
حاولت تشغيل `testDebugUnitTest` و`assembleDebug`، لكن بيئة التنفيذ لم تتمكن من الوصول إلى `services.gradle.org` لتنزيل Gradle 8.13؛ لذلك لم أتمكن من تأكيد نجاح البناء هنا. شغّل البناء من GitHub Actions بعد رفع التعديلات.
