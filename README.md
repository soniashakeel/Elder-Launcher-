# Elder Launcher BETA

Elder Launcher BETA is an independent Android launcher by Hamid, made in
Pakistan. It is not affiliated with Mojang or Microsoft.

## Editions

- **Java Edition:** The Java Edition button opens Cubiq Launcher
  (`com.cubiq.app`), which must be installed separately from its official
  [GitHub project](https://github.com/VivxKumar07/Cubiq-Launcher). Cubiq's
  source is kept unchanged in `engines/cubiq`.
- **Bedrock Edition:** The in-app Elder Bedrock Engine checks for the official
  Minecraft app (`com.mojang.minecraftpe`) and can open it or direct users to
  its Google Play listing. Its version, world, skin, shader, and resource-pack
  actions open Minecraft; content is managed by Minecraft itself. The engine
  does not import worlds, skins, shaders, or resource packs.
- Smart-control preferences are stored locally. They are not injected into or
  applied by Minecraft.

No Minecraft assets, accounts, or game files are bundled.

## Build and install

1. Install Android Studio or configure the Android SDK, including Android SDK
   Platform 35.
2. Open this repository in Android Studio and allow Gradle to sync, or run
   `gradle :app:assembleDebug` with a compatible JDK and Android SDK configured.
3. Find the debug APK at `app/build/outputs/apk/debug/app-debug.apk`.
4. Install the debug APK. Install Cubiq Launcher for Java Edition and install
   Minecraft from an official source for Bedrock Edition.

GitHub Actions builds the debug APK on pushes, pull requests, and manual
workflow runs. Download it from the `elder-launcher-beta-debug` workflow
artifact. Cubiq's upstream project documents its own APK build and runtime
requirements.

Package: `com.elder.launcher.beta`  
App name: Elder Launcher BETA  
Version: `1.0-BETA`

## Credits and licenses

- **Main developer:** MADE BY HAMID | MADE IN PAKISTAN — creator of Elder
  Launcher and Elder Bedrock Engine.
- **Java engine:** [Cubiq Launcher by VivxKumar07](https://github.com/VivxKumar07/Cubiq-Launcher)
  (GPL-3.0), tracked as the `engines/cubiq` submodule. Keep its original
  license headers.
- **Minecraft:** Minecraft by Mojang. Elder Launcher is not affiliated with or
  endorsed by Mojang.
- **This project:** [GPL-3.0](https://www.gnu.org/licenses/gpl-3.0.html).
  Preserve third-party attributions when integrating upstream code.
