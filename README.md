# Elder Launcher BETA

Elder Launcher BETA is an independent Android launcher by Hamid, made in
Pakistan. It is not affiliated with Mojang or Microsoft.

## Editions

- **Java Edition:** The Elder Java engine is built into the Elder Launcher APK.
  The Java Edition button opens its in-process launcher, with
  its bundled runtime, version manager, mod and modpack tools, worlds, skins,
  shaders, resource packs, and controls. No separate launcher app is required.
- **Bedrock Edition:** The launcher checks whether the official Minecraft app
  (`com.mojang.minecraftpe`) is installed. If present, it opens that app;
  otherwise, it opens Minecraft's Google Play listing. Bedrock itself runs in
  the separate Minecraft app, not inside this launcher.
- The Java content managers import mods, worlds, shader packs, and resource
  packs into the launcher's default `.minecraft` directory. World archives are
  unpacked, but Bedrock `.mcworld` files are not converted to Java worlds. Skin
  images are saved locally for preview; they are not applied to an account.
- Smart-control preferences are stored locally. They are not injected into or
  applied by either game.

No Minecraft assets, accounts, or game files are bundled.

## Build and install

1. Install Android Studio or configure JDK 17 and the Android SDK, including
   Android SDK Platform 37, Build Tools 37.0.0, and NDK 25.2.9519653.
2. Open this repository in Android Studio and allow Gradle to sync, or run
   `./gradlew assembleDebug` from the repository root.
3. Find the debug APK in the `:app` module's `build/outputs/apk/debug` directory.
4. Install the debug APK. Install Minecraft from an official source for
   Bedrock Edition.

GitHub Actions builds the integrated debug APK on pushes, pull requests, and
manual workflow runs. Download it from the `elder-launcher-beta-debug`
workflow artifact.

Package: `com.elder.launcher.beta`  
App name: Elder Launcher BETA  
Version: `1.0-BETA`

## Credits and licenses

- **Main developer:** MADE BY HAMID | MADE IN PAKISTAN — creator of Elder
  Launcher and its Bedrock and Java integrations.
- **Java Engine:** Cubiq Launcher by VivxKumar07 -
  https://github.com/VivxKumar07/Cubiq-Launcher (GPL-3.0), included as the
  Java Edition engine. Its license and upstream copyright headers are
  preserved.
- **Minecraft:** Minecraft by Mojang. Elder Launcher is not affiliated with or
  endorsed by Mojang.
- **This project:** [GPL-3.0](https://www.gnu.org/licenses/gpl-3.0.html).
  Preserve third-party attributions when integrating upstream code.
