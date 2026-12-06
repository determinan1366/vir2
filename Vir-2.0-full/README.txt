ویر — اپ یادآوری کار با هشدار و پیامک · نسخهٔ ۲٫۰
طراحی: محسن رحیم‌بیگی

ساختار:
  .github/workflows/build-apk.yml   ساخت خودکار APK در گیت‌هاب
  Vir-Android/                      پروژهٔ کامل اندروید
     app/src/main/assets/index.html   ظاهر و منطق برنامه
     app/src/main/java/ir/vir/app/    کد اندروید (هشدار، پیامک، صدای زنگ، انتخاب عکس)
     app/src/main/res/                آیکون‌ها
  design/                           آیکون ویر در اندازهٔ بزرگ

ساخت APK در گیت‌هاب:
  ۱) محتوای این بسته (پوشه‌های .github و Vir-Android) را در ریشهٔ مخزن بارگذاری کنید.
  ۲) زبانهٔ Actions › آخرین اجرا › Artifacts › Vir-APK

ساخت با Android Studio:
  پوشهٔ Vir-Android را باز کنید › Build › Build APK(s)
