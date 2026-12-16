# Zar

Keyboard-first predictive Android launcher with commutative dot-chain commands, SAF file management, universal zoomable file previewer, and local Wi-Fi HTTPS/QR sharing.

## Build Requirements

- **Android Gradle Plugin:** `9.1.1`
- **Gradle Wrapper:** `9.3.1`
- **JDK:** `21` (Temurin)
- **Compile SDK:** Android `36.1` (`minSdk = 24`, `targetSdk = 36`)

## GitHub Actions CI & Release

### 1. Continuous Integration (`.github/workflows/android-ci.yml`)
Runs automatically on pushes and pull requests to `main`/`master` (and manually via **Actions → Android CI → Run workflow**) on `ubuntu-24.04`:
- Uses `actions/checkout@v7`, `actions/setup-java@v6` (JDK 21 Temurin), `gradle/actions/setup-gradle@v6`, and `actions/upload-artifact@v7`.
- Accepts Android SDK licenses and installs `platforms;android-36.1` + `build-tools;36.0.0`.
- Restores `debug.keystore` from `debug.keystore.base64`, runs `:app:testDebugUnitTest`, builds `:app:assembleDebug`, and uploads `app-debug.apk` directly (`archive: false`).

### 2. Signed Release Builds (`.github/workflows/android-release.yml`)
Triggered on `v*` tags (e.g. `v1.0.0`) or manually via **Actions → Android Release → Run workflow**. Produces signed Release APK (`app-release.apk`) and Google Play App Bundle (`app-release.aab`), and creates a GitHub Release on tags.

Add these Repository Secrets under **Settings → Secrets and variables → Actions**:
- `RELEASE_KEYSTORE_BASE64`: Base64-encoded JKS upload keystore containing key alias `upload` (`base64 -w 0 my-upload-key.jks`)
- `STORE_PASSWORD`: Keystore password
- `KEY_PASSWORD`: Key password for alias `upload`
