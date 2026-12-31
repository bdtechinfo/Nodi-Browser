# Nodi Browser 0.69

Android 10 or later. Normal and private WebViews run separately. Under Settings, use Ad Shield for site exceptions and manual host-list updates. Require VPN checks the default app network for managed requests. It cannot replace Android lockdown. WebView proxies and downloads have different network paths.

Keep the original signing key for in-place upgrades. The application ID is io.nodi.browser and versionCode is 69. Run ../build.ps1 -Unsigned from this directory for local builds. The GitHub variant supports self-update. The Play Store build uses `-PlayStore -Bundle` (`targetSdkVersion="36"`).

[Build instructions](../DEVELOPMENT.md) · [Data handling](../PRIVACY.md)

Home theme indices 4 and 5 are Tidal mint and Harbor slate. Keep theme indices stable for cloud restores. Browser.openPanel owns window transitions and retains the parent for nested protection screens. The exit confirmation uses a centered Prompt. Other prompts keep their sheet layout.

The regular browser prioritizes the keyboard over scroll auto-hide. Test Android 10 visible-frame detection and Android 11+ IME insets separately. Reduce motion switches navigation visibility without sliding.

## Recent shortcuts

Use Add under Recent shortcuts to save a name and web address. Long-press a tile to pin or unpin it. Pins stay first as you browse. The row suggests up to eight sites from history, excluding paths and queries. Clearing history removes suggestions. Saved shortcuts stay on this device until removed.

## Android appearance and sessions

Choose System, Light, Dark or AMOLED appearance. Set a tab limit of 10 to 30 in Settings → Browser (default 20). Oversized sessions keep the active tab. Control background downloads and resume interrupted transfers. Address suggestions are faster with large bookmark libraries.
