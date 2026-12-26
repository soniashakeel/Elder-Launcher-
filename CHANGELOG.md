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

## 0.1.0 — Pre-release

- Improved narrow-screen Bedrock navigation, Modrinth project icons, account setup and launch checks,
  metadata-driven Java runtimes, and textured Dressing Room character rendering.
- Initial Elder Launcher pre-release for Minecraft Java and Bedrock editions.
- Includes Cubiq Java engine/runtime integration, profile skins and capes, Bedrock add-on/world
  storage and export, and Java mods/shaders management.
- Repository sources organized into core engine/runtime, data, UI, and utility packages.
