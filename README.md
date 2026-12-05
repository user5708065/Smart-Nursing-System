# رعايتي (Riaayati) — نظام خدمات التمريض المنزلية الذكي

تطبيق Android مبني بلغة **Kotlin** و **Jetpack Compose (Material 3)** ومرتبط بقاعدة **Firebase Firestore** والمصادقة عبر **Google Sign-In (Credential Manager)**.

## المتطلبات الأساسية للبناء
- **JDK**: Java 21 (Temurin / OpenJDK 21)
- **Android Studio**: Ladybug / Meerkat أو أحدث (AGP 9.1.1 / Gradle 9.3.1)
- **Android SDK**: `compileSdk 36`، `targetSdk 36`، `minSdk 24`

## أوامر البناء المحلي

### فك ترميز مفتاح التوقيع التجريبي (Debug Keystore)
على Linux / macOS:
```bash
[ -f debug.keystore ] || base64 -d debug.keystore.base64 > debug.keystore
chmod +x gradlew
./gradlew :app:assembleDebug
```

على Windows (PowerShell):
```powershell
if (!(Test-Path debug.keystore)) { [IO.File]::WriteAllBytes("debug.keystore", [Convert]::FromBase64String((Get-Content debug.keystore.base64 -Raw))) }
.\gradlew.bat :app:assembleDebug
```

يتم إنشاء ملف APK في:
`app/build/outputs/apk/debug/app-debug.apk`

## البنية السحابية وقواعد الأمان
- `app/google-services.json`: إعدادات مشروع Firebase المرتبط بالتطبيق.
- `app/src/main/res/values/firebase_applet_config.xml`: معرّف قاعدة بيانات Firestore المخصصة (`firestore_database_id`).
- `firestore.rules` و `firebase-blueprint.json`: قواعد الأمان وهيكلية المجموعات (الزبون، الممرض، المدير، سباق الطلبات، وعزل بيانات الاتصال الخاصة).
- `firestore.test.js`: اختبارات قواعد الأمان المحلية عبر محاكي Firestore.
