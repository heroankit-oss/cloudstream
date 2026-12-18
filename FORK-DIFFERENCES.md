# CloudStream — SilverPanda fork vs upstream (recloudstream/cloudstream)

**Status:** 18 Dec 2026 — fork tree = upstream `744105c8` ("Set libass to disabled by
default", the 16 Dec 2026 **pre-release/beta**) + fork-specific changes, verbatim.

## Upstream commits ported (all verified by grep/diff against upstream)

| Upstream | What |
|---|---|
| `76941783` | Player no longer freezes on links whose host doesn't answer (preview retriever per load + previews after first frame) |
| `2bae2026` | Next mirror is tried when a stream fails before it has played (`hasUsedFirstRender`) |
| `e739c501` | Track dialog Apply no longer overwrites the preferred audio language when only video quality changed |
| `2c2029a1` | `setViewPosAndResume` deduplication (dirty cache) |
| `f5a4bab5` | Circular TV focus fix in speed/compressor dialogs |
| `65044cdd` | Extension crash guard: first OkHttp interceptor wraps non-IOExceptions; WebView script callback runs in `safe {}` |
| `5a510b10` | seen.st extractor |
| `e2ac1925` | AGP 9.5.3 / Gradle 9.9.3 |
| `e1223479` | ASS/SSA subtitles rendered with libass (MKV attachments/fonts supported) |
| `744105c8` | libass disabled by default |

## Fork-only changes (kept)

- **Identity:** Netflix-style launcher alias + splash (`NetflixSplashActivity`, Lottie),
  notification icons, setup-screen branding. Same `applicationId` as upstream —
  installs override the original app.
- **Updater removed:** no GitHub in-app updater (`InAppUpdater`/`GithubReleases`/
  `GithubViewModel`/`MainActivityScreen` deleted); `ApkUpdater` is a digest/transfer
  util for plugin downloads only. Updates are manual sideloads.
- **Languages:** app UI forced to English + हिन्दी (`CommonActivity`, `SettingsGeneral`).
- **Player defaults:** preferred audio language (en/hi, account-scoped), separate
  WiFi/Mobile video quality caps, subtitles default None + fetch-only mode,
  built-in subtitle text renderer disabled (custom decoder only).
- **Library:** only Watching / Plan to Watch / Completed tabs; On-Hold (2) → WATCHING
  and Dropped (3) → COMPLETED are migrated one-time (`migrateLegacyWatchTypes`).
- **Downloads:** queue service UI (`ActiveDownloadsAdapter`, `DownloadsSectionAdapter`,
  `StorageRingView`), cancel keeping/deleting partial files.
- **Network:** custom DoH URL option (option 9, `custom_dns_over_https_url`),
  validated on save and safely ignored on read if invalid.
- **Hardening:** stale periodic backup cancelled at startup; Lottie splash has a
  failure listener; search suggestions wait for 2 characters on all layouts.
- **Debug section** (Settings → Debug): opt-in debug mode (`debug_mode_key` →
  `AppDebug.isDebug`, enables mvvm verbose warnings), logcat viewer, log sharing
  (FileProvider, device info header), last-crash sharing (`last_error`).
- **Build:** arm64-v8a only, stable builds signed, conservative R8 keeps for the
  extension ABI, versionCode 681 (own upgrade chain, above upstream 4.9.1 = 68).

## Removed vs upstream (intentional)

Random button, home account switcher, settings profile card, logcat/redo-setup
entries in Updates (moved to the Debug section), ~60 app languages, On-Hold/Dropped
library lists, GitHub updater stack, chromecast subtitle settings screen entry.

## Known stale docs

`BUILD-README.md` may reference older branches/flows; CI triggers now accept
`arena/**` pushes for the arm64 workflow.
