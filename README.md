# Elder Launcher

Elder Launcher is an Android launcher for Minecraft Java Edition and Bedrock Edition, featuring a
Minecraft-inspired waterfall, stone, and emerald interface.

- **Application ID:** `com.elderlauncher`
- **Version:** `0.1.6-debug` (`versionCode = 2`)
- **Target / Min SDK:** API 36 / API 24

## Features

- Unified Java Edition and Bedrock Edition hub. **Bedrock Edition launches the separately installed
  official Minecraft Bedrock app** (`com.mojang.minecraftpe`); Elder Launcher's Bedrock settings save
  launcher-side preferences and do not modify the official app's internal config.
- `CubiqEngineRuntime` integration for native Java engine hooks (`ZLBridge`, `VMLauncher`, JNI).
- Dynamic Android/Bionic OpenJDK runtime discovery, one-time background setup, and one-shot repair.
- Background download manager with persistent mini-bar progress and pause/resume controls.
- Modrinth-only Java Content Browser covering Mods, Shaders, Resource Packs, and Modpacks, plus local
  World archive import and Open Directory support.
- Cubiq-style Java Advanced Settings: renderer backends (`GL4ES`, `ANGLE`, `Zink`, `OSMesa`),
  GL/Vulkan driver hints, JVM arg & heap presets (including Low-RAM 1.5 GB), per-instance game
  directory isolation, resolution scaling, fullscreen/notch cutout/orientation controls, console &
  verbose logging, and sanitized crash/launch log export.
- Accounts & Sign-In flow plus Dressing Room with bundled Steve/Alex/mob avatars, verbatim Cubiq
  skins and capes, custom PNG support, and cached bitmap previews.
- Encrypted account token storage backed by Android Keystore (`AES/GCM/NoPadding`) with automatic
  migration for legacy plaintext entries.
- Unified Bedrock storage for add-ons and worlds, including HTTPS-only downloads (with redirect
  scheme checks) and ZIP-safe archive extraction enforcing entry limits across both files and
  directories.
- Token-safe launch logging with automatic redaction and repository-backed online token lookup.
- On-demand `RECORD_AUDIO` permission request only when enabling voice-chat mods, with clear denied
  fallback feedback.

## Project Layout

```text
app/src/main/java/com/elderlauncher/
├── core/
│   ├── engine/       # Cubiq Java engine bridge and launch specifications
│   └── runtime/      # OpenJDK installer, downloads, offline auth, log sanitizer, launch config
├── data/
│   ├── model/        # Launcher and feature models
│   └── storage/      # Bedrock storage and Java content managers
├── ui/
│   ├── components/
│   ├── screens/      # Main launcher screens + game/ launch overlay & console drawer
│   └── theme/
└── utils/
```

The `com.movtery.zalithlauncher`, `com.oracle.dalvik`, and `org.lwjgl` packages preserve their
expected class names for JNI compatibility. Native C/C++ sources live under `app/src/main/jni/`.

## Build

Requirements:
- JDK 17 or newer (JDK 21 used in CI)
- Android SDK platform 36 (`platforms;android-36`, `build-tools;36.0.0`)
- Android NDK `25.2.9519653` (required for native `ndk-build` bridges; automatically detected via
  `ANDROID_NDK_HOME`, `ANDROID_NDK_ROOT`, or `$ANDROID_SDK_ROOT/ndk/25.2.9519653`)
- Local `debug.keystore` at the repository root for fresh checkouts (gitignored; see signing notes
  below)

### Native Components (`app/src/main/jni/Android.mk`)

When NDK `25.2.9519653` is installed, Gradle runs `ndk-build` for:
- `libpojavexec.so` (EGL/OSMesa/VirGL bridges, JNI launcher, input & dlopen hooks)
- `libexithook.so` (ByteHook-backed exit & SDL hooks)
- `libdriver_helper.so` (Adreno / namespace bypass helpers)
- `liblinkerhook.so` and `libvulkan_check.so`
- `libpojavexec_awt.so`, `libawt_xawt.so` (`awt_headless` stub deleted post-link)
- `libflite.so`, `libfliteWrapper.so`, `libflite_cmu_us_kal16.so`

Optional upstream Cubiq/Zalith renderer AAR/JAR dependencies belong in `app/libs/`.

### Local `debug.keystore` (Fresh Checkouts)

`debug.keystore` is intentionally excluded from Git. Before running `assembleDebug` locally on a
fresh clone, generate one at the repo root (or let CI generate an ephemeral one):

```bash
keytool -genkeypair -keystore debug.keystore -storepass android \
  -alias androiddebugkey -keypass android -keyalg RSA -keysize 2048 -validity 365 \
  -dname "CN=Elder Launcher Debug,OU=Android,O=ElderLauncher,C=PK"
```

### Gradle Commands

```bash
# Run Robolectric unit tests (pinned to API 35)
./gradlew :app:testDebugUnitTest --console=plain

# Build debug APK
./gradlew :app:assembleDebug --console=plain
```

The APK output path is `app/build/outputs/apk/debug/app-debug.apk`.

### Android Studio

Open the repository root, let Gradle sync finish, install Android SDK platform 36 and NDK
`25.2.9519653` through SDK Manager, ensure `debug.keystore` exists at the root, and run the `app`
configuration or `assembleDebug`.

### Stable CI Signing (GitHub Actions)

`.github/workflows/debug-apk-release.yml` produces the APK and a SHA-256 checksum artifact. Both
Gradle release signing (`app/build.gradle.kts`) and CI use the same secret names:

- `KEYSTORE_BASE64` — base64-encoded `.jks` or `.keystore` file
- `KEYSTORE_PASSWORD` — keystore store password (Gradle also accepts legacy `STORE_PASSWORD`)
- `KEY_ALIAS` — signing key alias (Gradle falls back to `upload` if unset)
- `KEY_PASSWORD` — signing key password

On tag releases (`v*`), CI fails if any of the four secrets are missing so signing certificates
cannot silently drift across releases. On branch/PR runs without secrets, CI logs a warning and
uses an ephemeral debug keystore for build verification only.

## Credits & Attribution

- Java engine integration and `CubiqEngineRuntime` are credited to **Cubiq-Launcher**, licensed
  under **GPL-3.0**. See [LICENSE](LICENSE), [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md), and
  `app/src/main/assets/licenses/`.
- Android OpenJDK runtime discovery and packaging are informed by **PojavLauncherTeam** and
  **ZalithLauncher**.
- **Made by Hamid**.
- **Made in Pakistan**.

Minecraft is a trademark of Mojang Studios. Elder Launcher is not affiliated with or endorsed by
Mojang Studios or Microsoft.
