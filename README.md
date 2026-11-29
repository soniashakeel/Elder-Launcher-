# Elder Launcher BETA

Elder Launcher BETA is an independent Android launcher shell by Hamid, made in
Pakistan. It is not affiliated with Mojang Studios or Microsoft.

> **BETA:** This project currently provides edition entry screens and an
> informational UI. The Cubiq Java launcher and LeviLauncher Android engine
> are not included or integrated, so Java launch and the manager screens are
> not functional yet. Bedrock launch opens the official Minecraft app already
> installed on the device; it does not install, unlock, or modify that app.

## Features shown in this BETA

- Separate Java Edition and Bedrock Edition entry screens.
- Bedrock app launch via `com.mojang.minecraftpe`, when installed.
- Preview screens for Version Manager, Mods & Modpacks, Worlds / Maps,
  Skins & Capes, Shaders, and Smart Controls.
- Local preferences for touch-controls visibility, touch mode, and mouse mode.
- Credits with links to the upstream projects and licenses.

Manager previews and home-screen instance cards do not install content or
launch/select individual worlds. No Minecraft assets, accounts, or game files
are bundled.

## Build and install

1. Install Android Studio or configure the Android SDK, including Android SDK
   Platform 35.
2. Open this repository in Android Studio and allow Gradle to sync, or run
   `gradle :app:assembleDebug` with a compatible JDK and Android SDK configured.
3. Find the debug APK at `app/build/outputs/apk/debug/app-debug.apk`.
4. Install it on an Android device. Install Minecraft from an official source
   first to use the Bedrock launch action.

Package: `com.elder.launcher.beta`  
App name: Elder Launcher BETA  
Version: `1.0-BETA`

## Credits and licenses

- **Main developer:** MADE BY HAMID | MADE IN PAKISTAN — Elder Launcher
  developer.
- **Java engine:** [Cubiq Launcher by VivxKumar07](https://github.com/VivxKumar07/Cubiq-Launcher)
  (GPL-3.0). Credited, but not included in this BETA.
- **Bedrock engine:** [LeviLauncher-Android by LiteLDev](https://github.com/LiteLDev/LeviLauncher-Android)
  (Apache-2.0). Credited, but not included in this BETA.
- **Minecraft:** Minecraft is developed by Mojang Studios / Microsoft. Elder
  Launcher is not affiliated with or endorsed by Mojang Studios or Microsoft.
- **This project:** [GPL-3.0](https://www.gnu.org/licenses/gpl-3.0.html).
  Preserve the original license headers and third-party attributions when
  integrating upstream code.
