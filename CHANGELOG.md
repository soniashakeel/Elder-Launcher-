# Changelog

## 0.1.6-debug (`versionCode = 2`)

- Finalized app identity to `com.elderlauncher` and refreshed **Elder Launcher** branding docs and
  platform metadata.
- Simplified Java Content Browser to **Modrinth-only** for Mods, Shaders, Resource Packs, and
  Modpacks, keeping local `.zip` / `.mcworld` import for Worlds.
- Expanded Cubiq-style Java Advanced Settings with GL/Vulkan driver hints, Low-RAM (1.5 GB) preset,
  per-instance game directory isolation, notch cutout and screen orientation controls, and sanitized
  crash/launch log export.
- Cached preset skin, cape, and avatar head bitmaps in bounded LRU caches and avoided redundant
  cosmetic re-staging during launch handoff.
- Added `.aistudio/` and sandbox image dump exclusions to `.gitignore` and removed unused uploaded
  screenshots from `public/assets/aistudio/`.
- Aligned Android SDK target and GitHub Actions workflow to stable API 36 (`platforms;android-36`)
  and unified release signing secret names (`KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`,
  `KEY_PASSWORD`) with tag-release safeguards against certificate drift.
- Tightened Java preflight validation to require `libraryJarCount > 0`, `assetsReady`, and `libjli.so`
  alongside `libjvm.so` (unless executable `bin/java` fallback is present).
- Encrypted persisted account `accessToken` values at rest with Android Keystore AES-256-GCM and
  automatic migration for legacy plaintext tokens.
- Enforced HTTPS-only downloads across redirects in Bedrock storage and counted directory entries
  against ZIP extraction entry limits for both Bedrock archives and Java worlds.
- Standardized displayed version badge to `0.1.6-debug`, updated Bedrock preferences toast text,
  expanded `README.md`, and added `THIRD_PARTY_NOTICES.md`.

## 0.1.0 — Pre-release

- Improved narrow-screen Bedrock navigation, Modrinth project icons, account setup and launch checks,
  metadata-driven Java runtimes, and textured Dressing Room character rendering.
- Initial Elder Launcher pre-release for Minecraft Java and Bedrock editions.
- Includes Cubiq Java engine/runtime integration, profile skins and capes, Bedrock add-on/world
  storage and export, and Java mods/shaders management.
- Repository sources organized into core engine/runtime, data, UI, and utility packages.
