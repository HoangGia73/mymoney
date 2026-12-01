# AGENTS.md

## Project scope

My Money is a native Android app written in Kotlin with Jetpack Compose and Material 3. Phase 2 covers five Vietnamese screens, navigation, and an in-memory mock dataset. Phase 3 requires user approval after UI review. Database, backend, transaction storage, bank notification parsing, biometrics, and backup are outside Phase 2.

## Build conventions

- Use Gradle Kotlin DSL and the checked-in Gradle Wrapper.
- Keep the package and application ID as `com.mymoney.app`.
- Compile SDK 37.2, target SDK 37, and minimum SDK 26.
- Use Java 17 for source and target compatibility.
- Manage Compose libraries through the version catalog and Compose BOM.
- Default to Dark Mode and preserve Light Mode and System Mode. Only the theme preference persists between launches.
- Keep mock financial data centralized in `data/mock` and format VND with `vi-VN`. The financial cycle starts on day 10 and ends on day 9 of the following month.

## Verification

Run the following from the repository root before claiming a successful Android change:

```powershell
.\gradlew.bat clean assembleDebug lintDebug testDebugUnitTest
```

Confirm that `app/build/outputs/apk/debug/app-debug.apk` exists and can be inspected with Android SDK tooling. Do not claim success when the APK build fails.

## Change discipline

- Keep changes within the requested phase.
- Do not change Windows environment variables.
- Do not commit generated build directories, `local.properties`, APKs, signing keys, or IDE metadata.
- Create commits only after relevant verification succeeds.
