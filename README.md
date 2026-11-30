# Elder Launcher BETA

Elder Launcher BETA is an independent Android launcher shell by Hamid, made in
Pakistan. It is not affiliated with Mojang Studios or Microsoft.

> **BETA:** The wrapper routes Java launches to the installed Cubiq Launcher
> app and Bedrock launches to the installed LeviLauncher Android app. These
> upstream projects are separate Android applications, so their APKs must be
> installed separately; they are tracked as source submodules, not merged into
> the Elder Launcher APK. If LeviLauncher is not installed, the Bedrock button
> opens the official Minecraft app (`com.mojang.minecraftpe`) when available.

## Features shown in this BETA

- Java button opens Cubiq Launcher (`com.cubiq.app`), when installed.
- Bedrock button opens LeviLauncher Android (`org.levimc.launcher`), or falls
  back to `com.mojang.minecraftpe` when LeviLauncher is not installed.
- Preview screens for Version Manager, Mods & Modpacks, Worlds / Maps,
  Skins & Capes, Shaders, and Smart Controls.
- Local preferences for touch-controls visibility, touch mode, and mouse mode.
- Credits with links to the upstream projects and licenses.

Manager previews do not install content or launch/select individual worlds.
No Minecraft assets, accounts, or game files are bundled.

## Build and install

1. Install Android Studio or configure the Android SDK, including Android SDK
   Platform 35. The root app build does not require the SDKs used by the
   separate engine projects.
2. Open this repository in Android Studio and allow Gradle to sync, or run
   `gradle :app:assembleDebug` with a compatible JDK and Android SDK configured.
3. Find the debug APK at `app/build/outputs/apk/debug/app-debug.apk`.
4. Install the wrapper and the engine APK for your chosen edition. Install
   Minecraft from an official source to play Bedrock Edition.

GitHub Actions builds the wrapper APK on pushes, pull requests, and manual
workflow runs. Download it from the `elder-launcher-beta-debug` workflow
artifact. Engine source is available in `engines/cubiq` and `engines/levi`;
each upstream project documents its own APK build and runtime requirements.

Package: `com.elder.launcher.beta`  
App name: Elder Launcher BETA  
Version: `1.0-BETA`

## Credits and licenses

- **Main developer:** MADE BY HAMID | MADE IN PAKISTAN — Elder Launcher
  developer.
- **Java engine:** [Cubiq Launcher by VivxKumar07](https://github.com/VivxKumar07/Cubiq-Launcher)
  (GPL-3.0), tracked as the `engines/cubiq` submodule.
- **Bedrock engine:** [LeviLauncher-Android by LiteLDev](https://github.com/LiteLDev/LeviLauncher-Android)
  (Apache-2.0), tracked as the `engines/levi` submodule. The previous
  `LeviLaunchroid` URL redirects to this repository.
- **Minecraft:** Minecraft is developed by Mojang Studios / Microsoft. Elder
  Launcher is not affiliated with or endorsed by Mojang Studios or Microsoft.
- **This project:** [GPL-3.0](https://www.gnu.org/licenses/gpl-3.0.html).
  Preserve the original license headers and third-party attributions when
  integrating upstream code.
