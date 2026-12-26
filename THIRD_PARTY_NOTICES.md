# Third-Party Notices

Elder Launcher (`com.elderlauncher`) incorporates and interoperates with the following open-source
projects, bundled runtime components, assets, fonts, and libraries. Full GPL-3.0 text is included in
[LICENSE](LICENSE) and `app/src/main/assets/licenses/Elder-Java-Engine-GPL-3.0.txt`.

## Upstream Launcher & Engine Projects

- **Cubiq-Launcher** (`VivxKumar07/Cubiq-Launcher`) — GPL-3.0  
  Source of `CubiqEngineRuntime`, `ZLBridge` / `VMLauncher` integration patterns, native C/C++ bridge
  sources under `app/src/main/jni/`, and verbatim bundled runtime components, skins, and capes.
- **ZalithLauncher** — GPL-3.0  
  Package naming compatibility (`com.movtery.zalithlauncher`) and Android launcher/runtime patterns.
- **PojavLauncherTeam (PojavLauncher)** — GPL-3.0  
  Native bridge conventions (`libpojavexec.so`, `com.oracle.dalvik`, `org.lwjgl`) and OpenJDK on
  Android discovery patterns.

## Bundled Runtime Components & JARs (`app/src/main/assets/`)

### Authentication Libraries (`components/auth_libs/`, bundle version `4`)
- `authlib-injector.jar` — Yggdrasil / authlib-injector (MIT) — https://github.com/yushijinhun/authlib-injector
- `nide8auth.jar` — Nide8Auth / UnifiedPass agent (upstream component bundled via Cubiq-Launcher)

### Caciocavallo AWT Backends
- `components/caciocavallo/` (bundle version `1`, OpenJDK 8):
  - `cacio-androidnw-1.10-SNAPSHOT.jar`
  - `cacio-shared-1.10-SNAPSHOT.jar`
  - `ResConfHack.jar`
- `components/caciocavallo17/` (bundle version `7`, OpenJDK 17+):
  - `cacio-agent.jar`
  - `cacio-shared-1.19.1-SNAPSHOT.jar`
  - `cacio-tta-1.19.1-SNAPSHOT.jar`  
  Source: Caciocavallo project (GPL-2.0 with Classpath Exception) — https://github.com/CaciocavalloTeam/caciocavallo

### Launcher Agents & Patches (`components/launcher/`, build `2026/09/27 03:30:00`)
- `AWTBlockerAgent.jar` — Cubiq / PojavLauncher / ZalithLauncher AWT blocker agent (GPL-3.0)
- `forge_installer.jar` — Automated Forge installer helper (bundled via Cubiq-Launcher)
- `JarExceptionCatcher.jar` — Launcher JAR exception catcher agent (bundled via Cubiq-Launcher)
- `MioLaunchWrapper.jar` — Launch wrapper helper (bundled via Cubiq-Launcher)
- `MioLibPatcher.jar` — Library compatibility patcher (bundled via Cubiq-Launcher)

### Native Runtime Helpers & Config
- `runtimes/jna/jna-arm64.zip` (bundle version `2`) — Java Native Access (JNA) ARM64 binaries
  (LGPL-2.1-or-later / Apache-2.0 dual-licensed) — https://github.com/java-native-access/jna
- `components/log4j-1.7.xml`, `components/log4j-1.12.xml` — Log4j compatibility configurations
  sourced via Cubiq-Launcher.
- `game/options.txt`, `game/unlist_versions.json`, `game/version-alias.csv`, `game/versions.txt` —
  Bundled default game metadata files from Cubiq-Launcher.

### Bundled Textures (`assets/skins/`, `assets/capes/`)
- Default Minecraft-style character skins (`steve.png`, `alex.png`, `ari.png`, `efe.png`, `kai.png`,
  `makena.png`, `noor.png`, `sunny.png`, `zuri.png`) and capes (`15th_anniversary.png`, `cherry.png`,
  `migrator.png`, `minecon_2011.png`–`minecon_2016.png`, `vanilla.png`) copied verbatim from
  Cubiq-Launcher assets.
- `skins/elder_adventurer.png` and `capes/elder_beta.png` — Elder Launcher custom branding assets.

## Bundled Fonts (`app/src/main/res/font/`)

- `chakra_petch.ttf` — Chakra Petch (SIL Open Font License 1.1)
- `jetbrains_mono.ttf` — JetBrains Mono (SIL Open Font License 1.1)
- `plus_jakarta_sans.ttf` — Plus Jakarta Sans (SIL Open Font License 1.1)
- `silkscreen.ttf` — Silkscreen (SIL Open Font License 1.1)
- `space_grotesk.ttf` — Space Grotesk (SIL Open Font License 1.1)

## Gradle & Native Libraries

- **ByteHook** (`com.bytedance:bytehook:1.0.10`) — MIT License
- **XZ for Java** (`org.tukaani:xz:1.11`) — 0BSD / Public Domain
- **Coil Compose** (`io.coil-kt:coil-compose:2.7.0`) — Apache License 2.0
- **AndroidX, Jetpack Compose & Material 3** (`composeBom = 2026.06.01`) — Apache License 2.0
- **Kotlin Coroutines** — Apache License 2.0
- **Robolectric** (`org.robolectric:robolectric:4.16.1`, test only) — MIT License
- **JUnit 4** (`junit:junit:4.13.2`, test only) — Eclipse Public License 1.0

Minecraft is a trademark of Mojang Studios. Elder Launcher is not affiliated with or endorsed by
Mojang Studios or Microsoft.
