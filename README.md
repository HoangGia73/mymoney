# My Money

Ứng dụng Android Native quản lý tài chính cá nhân. Phase 1 chỉ cung cấp project nền và màn hình giới thiệu tối giản; chưa có database, backend hay nghiệp vụ tài chính.

## Công nghệ

- Kotlin 2.4.21 với built-in Kotlin của AGP
- Android Gradle Plugin 9.5.3
- Gradle Wrapper 9.6.1
- Jetpack Compose BOM 2026.11.01
- Material Design 3
- compileSdk 37.2, targetSdk 37, minSdk 26
- Java 17

## Cấu trúc chính

```text
app/src/main/
├── AndroidManifest.xml
├── kotlin/com/mymoney/app/
│   ├── MainActivity.kt
│   └── ui/
│       ├── main/MainScreen.kt
│       └── theme/{Color.kt,Theme.kt}
└── res/
    ├── values/{strings.xml,themes.xml}
    └── values-night/themes.xml
```

## Build

Yêu cầu JDK 17 và Android SDK Platform 37.2. Trên Windows PowerShell:

```powershell
.\gradlew.bat clean assembleDebug
```

APK debug được tạo tại `app/build/outputs/apk/debug/app-debug.apk`.

## Phạm vi Phase 1

- Màn hình hiển thị tên ứng dụng, mô tả và version.
- Light Mode và Dark Mode theo cài đặt hệ thống.
- Không backend, database, nghiệp vụ tài chính hoặc Notification Listener.
