# Lyria Reader (Android nativo)

App Android nativa (Kotlin + Jetpack Compose + Material 3) para Lyria. **No es un WebView.**

- `applicationId`: `com.lyria.reader` · `minSdk` 26 · `targetSdk`/`compileSdk` 35
- Backend: configurable con `lyria.apiBaseUrl` en `gradle.properties` (debe terminar en `/`).
- Estado por fases: ver `docs/LYRIA_ANDROID_FEATURE_TRACKER.md`.
- Compilar: GitHub Actions (`.github/workflows/android-build.yml`). Localmente: `gradle :app:assembleDebug` (Gradle 8.11.1, JDK 17).
- Firma de release: Fase 8, ver `docs/ANDROID_SIGNING_SETUP.md`.
