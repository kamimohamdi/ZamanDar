# زمان‌دار (ZamanDar)

اپلیکیشن اندروید آفلاین‌محور برای ثبت تاریخ‌دار هزینه‌ها، درآمدها، منابع درآمد، یادداشت‌ها و سرویس خودرو؛
با موتور قالب مشترک، تقویم شمسی/میلادی، رابط Liquid Glass، گاوصندوق رمزنگاری‌شده و خروجی Excel/Word.

## ساخت

```bash
./gradlew :app:assembleDebug
./gradlew :app:assembleRelease
```

نیازمند JDK 17 و Android SDK 36. امضای ریلیز از `keystore.properties` یا متغیرهای محیطی
`ZAMANDAR_KEYSTORE_PATH`، `ZAMANDAR_KEYSTORE_PASSWORD`، `ZAMANDAR_KEY_ALIAS`، `ZAMANDAR_KEY_PASSWORD` خوانده می‌شود.

## ساختار

- `core:domain` — مدل‌ها، تقویم، قالب‌ها، خروجی Excel/Word، رمزنگاری پشتیبان
- `core:data` — SQLCipher + مخازن (Entry, Template, Vault, Settings)
- `core:design-system` — تم، Liquid Glass، آیکون‌ها، فونت وزیرمتن
- `feature:home`، `feature:composer` — صفحه خانه و شیت ساخت/ویرایش
- `app` — Activity، ViewModel، ناوبری
