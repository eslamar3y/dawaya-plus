دوايا - سورس الكود الكامل
النسخة: 2.56 (versionCode 69)

المحتوى
  app/src/                 كود جافا: الشاشات، الويدجت، المنبه، قاعدة البيانات
  app/res/                 الصور والتصميمات والنصوص والقوائم
  app/AndroidManifest.xml
  build.sh                 سكربت البناء: aapt2 ثم javac ثم d8 ثم zipalign ثم apksigner
  schema.sql               جداول قاعدة البيانات
  libs/                    مكتبات جوجل فيجن (قراءة اسم الدوا من صورة العلبة)
  *.py                     اختبارات بتتشغل بعد كل بيلد (التصميم، الويدجت، الرصيد، الوحدات)
  REVIEW-BACKLOG.md

مفيش Gradle في المشروع: البناء كله بـ build.sh.
  bash build.sh <versionCode> <versionName>
عدّل ROOT و BT و AJ و JDK في أول السكربت على مسارات جهازك،
ومحتاج SDK build-tools android-14 و android-34 android.jar و JDK.

ملاحظات
  - keystore.jks مش جوه الأرشيف: ده مفتاح توقيع التطبيق.
    سطر التوقيع موجود في build.sh لكن الباسورد متشال ومكتوب مكانه CHANGE-ME.
  - مجلد out (البيلدات) و sdk و jdk مش جوه الأرشيف.

تحديث 22 ديسمبر 2026
  السكربت build.sh بقى بيقرا مسارات الـ JDK والـ SDK من متغيرات DAWAYA_JDK و DAWAYA_SDK
  (الافتراضي /workspace/dawaya/toolchain)، ومفتاح التوقيع الجديد keystore.jks والباسورد
  في keystore.pass جوه نفس المجلد.
  خطوات البناء والفحص كاملة في BUILD.md.
