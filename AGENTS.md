# AGENTS.md

## Project scope

My Money is a native Android app written in Kotlin with Jetpack Compose and Material 3. Phase 1 is intentionally limited to the starter screen and basic light/dark themes. Do not add a backend, database, finance features, or Notification Listener until the user explicitly approves a later phase.

## Build conventions

- Use Gradle Kotlin DSL and the checked-in Gradle Wrapper.
- Keep the package and application ID as `com.mymoney.app`.
- Compile SDK 37.2, target SDK 37, and minimum SDK 26.
- Use Java 17 for source and target compatibility.
- Manage Compose libraries through the version catalog and Compose BOM.
- Preserve system-driven Light Mode and Dark Mode support.

## Verification

Run the following from the repository root before claiming a successful Android change:

```powershell
.\gradlew.bat clean assembleDebug
```

Confirm that `app/build/outputs/apk/debug/app-debug.apk` exists and can be inspected with Android SDK tooling. Do not claim success when the APK build fails.

## Change discipline

- Keep changes within the requested phase.
- Do not change Windows environment variables.
- Do not commit generated build directories, `local.properties`, APKs, signing keys, or IDE metadata.
- Create commits only after relevant verification succeeds.
