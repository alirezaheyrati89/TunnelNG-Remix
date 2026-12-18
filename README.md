# TunnelNG

> **Version:** `0.4.0` (`versionCode = 12`)  
> **Maintenance Rule:** Keep this `README.md` updated on every release with version bumps, new metadata entries, changed files, and added or modified functions.

TunnelNG is an Android multi-protocol proxy and VPN client built in Kotlin and Jetpack Compose, combining the **Xray-core** (`libgojni.so` via `libv2ray.aar`), **Aether** (`libaether.so` with WARP, MASQUE, Psiphon `libpsiphon-tunnel-core.so`, and Tor/lyrebird `liblyrebird.so` transports), and **hev-socks5-tunnel** (`libhev-socks5-tunnel.so` / `libhevsockstun.so`).

---

## Table of Contents

1. [Project Metadata](#project-metadata)
2. [Version History & Changelog](#version-history--changelog)
3. [High-Level Architecture](#high-level-architecture)
4. [Package & Function Reference](#package--function-reference)
   - [Application & Constants (`com.v2ray.ang`)](#1-application--constants-comv2rayang)
   - [Core Engine & Config Builder (`com.v2ray.ang.core`)](#2-core-engine--config-builder-comv2rayangcore)
   - [Background Services & TUN (`com.v2ray.ang.service`)](#3-background-services--tun-comv2rayangservice)
   - [Managers, Persistence & Subscriptions (`com.v2ray.ang.handler`)](#4-managers-persistence--subscriptions-comv2rayanghandler)
   - [URI & Config Formatters (`com.v2ray.ang.fmt`)](#5-uri--config-formatters-comv2rayangfmt)
   - [Root Mode & LAN Sharing (`com.v2ray.ang.root`)](#6-root-mode--lan-sharing-comv2rayangroot)
   - [Utilities (`com.v2ray.ang.util`)](#7-utilities-comv2rayangutil)
   - [ViewModels & Repositories (`com.v2ray.ang.vm`)](#8-viewmodels--repositories-comv2rayangvm)
   - [UI Layer, Blurs & Navigation (`com.v2ray.ang.ui`)](#9-ui-layer-blurs--navigation-comv2rayangui)
   - [DTOs, Enums, Helpers, Extensions & Receivers](#10-dtos-enums-helpers-extensions--receivers)
5. [Build, Native Dependencies & Testing](#build-native-dependencies--testing)

---

## Project Metadata

| Property | Value | Source / Location |
|---|---|---|
| **App Name** | `TunnelNG` | `app/src/main/res/values/strings.xml`, `settings.gradle.kts` |
| **Application ID** | `com.tunnelng.client` | `app/build.gradle.kts` (`defaultConfig.applicationId`) |
| **Resource Namespace** | `TNG` | `app/build.gradle.kts` (`android.namespace`) |
| **Current Version** | `0.4.0` (overridable via `-PtunnelngVersion=...`) | `app/build.gradle.kts` |
| **Version Code** | `12` | `app/build.gradle.kts` |
| **Distribution Channel** | `Direct` (`BuildConfig.DISTRIBUTION`) | `app/build.gradle.kts` |
| **Compile SDK** | `36.1` (`release(36) { minorApiLevel = 1 }`) | `app/build.gradle.kts` |
| **Target SDK** | `36` | `app/build.gradle.kts` |
| **Minimum SDK** | `29` (Android 10) | `app/build.gradle.kts` |
| **JDK / JVM Target** | Java `17` (with Core Library Desugaring `2.1.5`) | `app/build.gradle.kts`, `gradle/libs.versions.toml` |
| **AGP / Kotlin / Compose BOM** | AGP `9.1.1` / Kotlin `2.4.21` / Compose BOM `2026.02.01` | `gradle/libs.versions.toml` |
| **Supported Native ABIs** | `arm64-v8a`, `x86` (`abiFilters` in Gradle; scripts also support `armeabi-v7a`, `x86_64`) | `app/build.gradle.kts` |
| **Core Native Libraries** | `libv2ray.aar` (`libgojni.so`), `libaether.so`, `libhev-socks5-tunnel.so`, `libhevsockstun.so`, `liblyrebird.so`, `libpsiphon-tunnel-core.so` | `app/libs/` |
| **UI & Blur Libraries** | Jetpack Compose Material 3, AndroidX TV Material `1.1.0`, scoped GPU `RenderEffect` (`<= 9px`) / frame-cached backdrop blur + `Disable Blur` 90% opacity mode (`TranslucentDropdownMenu`, `TranslucentAlertDialog`), per-icon `IconMotion` (`MotionIconButton`, `MotionIcon`, `MotionPainterIcon`), Coil `3.3.0`, Reorderable `3.1.0` | `gradle/libs.versions.toml`, `BlurOverlay.kt`, `ClickAnimation.kt`, `Theme.kt` |
| **Networking & Storage** | OkHttp `5.3.2`, Gson `2.13.1`, Tencent MMKV `1.3.17`, CameraX `1.5.3` + ZXing `3.5.4`, WorkManager `2.11.0` | `gradle/libs.versions.toml` |
| **Process Topology** | Main UI (default), `:daemon` (`CoreVpnService`, `CoreProxyOnlyService`, `CoreRootService`, `QSTileService`, `WidgetProvider`, `TaskerReceiver`, `Sc*Activity`), `:tasks` (`CoreTestService`, `SubscriptionUpdateService`), `:bg` (`RemoteWorkManagerService`) | `app/src/main/AndroidManifest.xml` |
| **URL Scheme / Deep Links** | `v2rayng://install-config`, `v2rayng://install-sub`, `ACTION_SEND` (`text/plain`) | `app/src/main/AndroidManifest.xml` (`UrlSchemeActivity`) |
| **Predictive Back Support** | `android:enableOnBackInvokedCallback="true"` | `app/src/main/AndroidManifest.xml` |
| **Bundled Assets** | `geoip.dat`, `geosite.dat`, `geoip-only-cn-private.dat`, `psiphon_servers.dat`, `psiphon_servers.stamp`, `v2ray_config.json`, `v2ray_config_with_tun.json`, `custom_routing_*`, `proxy_package_name`, `translators.json` | `app/src/main/assets/` |
| **UI Localization** | `en`, `zh-rCN`, `zh-rTW`, `vi`, `ru`, `fa`, `ar`, `az`, `bn`, `bqi-rIR`, `pt-rBR` | `app/build.gradle.kts` (`localeFilters`) |
| **Upstream / Fork Features** | `cipherSuites`, `curvePreferences`, `enableSessionResumption`, `unsafe` uTLS fingerprint, non-encrypted VLESS/Trojan public addresses, integrated `aether` core | `README.md`, `V2rayConfig.kt`, `CoreConfigManager.kt` |

---

## Version History & Changelog

| Version | Code | Summary of Changes |
|---|---|---|
| **v0.4.0** | `12` | - **Version Bump (`app/build.gradle.kts`):** Incremented `versionCode` to `12` and default `versionName` to `"0.4.0"`.<br>- **Live VPN Speed & Ping in Bottom Bar (`MainBottomBar.kt`, `MainScreen.kt`, `LiveVpnTelemetry.kt`, `ic_download_speed_24dp.xml`, `ic_upload_speed_24dp.xml`):** Replaced the static `"Connected. Tap to check connection."` status text while connected with live download speed + icon, upload speed + icon (derived from the exact outbound traffic sampled for the notification), and a synchronized colored ping pill (`-- ms`, green/orange ms, or red `-1 ms`).<br>- **Foreground-Only App Telemetry & Notification Separation (`CoreServiceManager.kt`, `NotificationManager.kt`, `MainActivity.kt`, `MainViewModel.kt`, `MainRepository.kt`, `MainDataSource.kt`, `MainContract.kt`, `AppConfig.kt`):** Wired `MainActivity.onStart`/`onStop` lifecycle signals (`MSG_UI_FOREGROUND` / `MSG_UI_BACKGROUND` / `MSG_LIVE_TELEMETRY`) so live speed + ping telemetry only runs while the main UI is actively foregrounded and connected; kept background daemon updates strictly notification-only (including current speed info when `PREF_SPEED_ENABLED` is enabled, which is on by default); added single-flight live ping probing and unit/Robolectric tests (`MainViewModelV040Test`, `MainUiRobolectricTest`). |
| **v0.3.2** | `11` | - **Version Bump (`app/build.gradle.kts`):** Incremented `versionCode` to `11` and default `versionName` to `"0.3.2"`.<br>- **Custom Menu Action Icons (`ic_*_24dp.xml`, `ClickAnimation.kt`, `Menu.kt`, `MainImportMenu.kt`, `TvMainTopBar.kt`, `SubSettingActivity.kt`, `RoutingSettingActivity.kt`, `UserAssetActivity.kt`):** Added 10 distinct `24dp` thin-stroke vector icons for every main overflow menu entry (Update Subscriptions, Test Real Delays, TCP Ping All, Sort by Test Results, Locate Selected, Export All, Delete Invalid, Delete Duplicate, Delete All, Restart Service) with semantic orange destructive icon tinting and `IconMotion` mappings, plus leading icons across Subscriptions, Routing, and Assets dropdown menus.<br>- **Blur-Enabled Rendering Optimization (`BlurOverlay.kt`, `MainDrawer.kt`, `MainScreen.kt`, `MainServerPager.kt`):** Added lazy per-overlay cropped blur layers (`overlayArea <= 60%` of source) so floating bars/cards/menus only blur their cropped pixels instead of rasterizing/blurring the entire screen; reduced blur downsample scale to `0.125x` and increased scroll capture throttling (`56ms` post-draw interval + minimum 2 skipped content frames + single trailing catch-up snap); replaced synchronous draw-phase overlay invalidations with coalesced frame-token `syncIfStale` scheduling; skipped inactive coordinate lookups across closed drawers, closed cached menus, offscreen pager pages, and blur-disabled mode; and kept `GroupPagerPage` backdrop source constant to avoid Modifier attach/detach churn during tab swipes. |
| **v0.3.1** | `10` | - **Version Bump (`app/build.gradle.kts`):** Incremented `versionCode` to `10` and default `versionName` to `"0.3.1"`.<br>- **Rendering & Scroll Performance Optimization (`BlurOverlay.kt`, `ServerCard.kt`, `MainServerPager.kt`, `Utils.kt`):** Throttled continuous scroll backdrop blur re-recording to `32ms` with trailing catch-up snap and active-overlay attachment tracking (`hasAttachedOverlays`), replaced per-card `animateColorAsState`/`animateDpAsState` coroutines on `ServerBubbleCard` with lazy `AnimatedSelectionBubbleElement`, removed duplicate bounce indication scaling, isolated pager edge-fade `derivedStateOf` recompositions into `TopEdgeFadeBand`/`BottomEdgeFadeBand`, and added thread-local bounded `SimpleDateFormat` caching in `Utils.formatTimestamp`.<br>- **Backdrop Blur Bug Fixes (`BlurOverlay.kt`, `Dialog.kt`, `MainScreen.kt`, `SubSettingActivity.kt`):** Fixed horizontal pixel-shift offset in `TranslucentWindowBlurredOverlayNode` / `WindowGpuBlurState` (used root coordinates + `cropLeft`/`cropTop` alignment and tightened `POPUP_MOTION_TOLERANCE_PX` to `2`), and wired live backdrop blur onto `SlideUpDeleteConfirmPopup` across Main, Subscriptions, Routing, and Assets.<br>- **Assets Cards Overhaul & Drawer Pill Buttons (`UserAssetActivity.kt`, `MainDrawer.kt`, `strings.xml`):** Redesigned Asset rows as `18.dp` `AssetBubbleCard`s with rotated `"ASSET #%1$d"` left strips, file/link/properties icons, and orange delete triggers with slide-up confirmations; added translucent rounded pill containers (`14.dp`) and borders around every hamburger drawer item.<br>- **Removed Check For Updates (`MainDrawer.kt`, `MainActivity.kt`, `AndroidManifest.xml`, `ClickAnimation.kt`, deleted `CheckUpdateActivity` / `CheckUpdateViewModel` / `UpdateCheckerManager` / `CheckUpdateResult`):** Removed the upstream PattNG Check For Updates entry, screen, and update checker classes; expanded Robolectric/unit test coverage. |
| **v0.3.0** | `9` | - **Version Bump (`app/build.gradle.kts`):** Incremented `versionCode` to `9` and default `versionName` to `"0.3.0"`, adding Robolectric 4.16.1 + Compose UI test dependencies.<br>- **Subscriptions & Connection Rules Card Overhaul (`Components.kt`, `SubSettingActivity.kt`, `RoutingSettingActivity.kt`):** Extracted reusable `LeftStripBubbleFrame` and `Modifier.rotateCounterClockwise90()`; rebuilt subscription items as rounded `18.dp` `SubscriptionBubbleCard`s with a rotated `"SUB"` left strip, name/URL icons (`ic_link_24dp`), orange delete icon buttons (`colorConfigType`), and slide-up delete confirmations; redesigned routing rules in `RoutingSettingActivity` as `RoutingRuleBubbleCard`s with `"RULE #x"` left strips.<br>- **Connect Pill Button & 2-Second Failure Indicator (`MainBottomBar.kt`, `MainContract.kt`, `MainViewModel.kt`, `MainActivity.kt`):** Replaced the circular VPN FAB with a `48.dp`-tall Connect pill (`"Connect"` -> green `"Disconnect"` via crossfade on active tunnel -> red `"Failed!"` with `ic_error_exclamation_24dp` for 2 seconds on `StateStartFailure`).<br>- **Semi-Full-Size `Add...` Popup & Clipboard Subscription Preview (`MainImportMenu.kt`, `MainTopBar.kt`, `ClipboardSubscriptionPreviewDialog.kt`, `ClipboardSubscriptionPreview.kt`, `AngConfigManager.kt`, `MainViewModel.kt`):** Added `AddConfigPopupDialog` featuring `"Raw"` (Clipboard, Local file, QR code in a 3-tile row) and `"Manual"` (all 12 protocol square tiles) sections; clipboard subscription URLs now open `ClipboardSubscriptionPreviewDialog` to inspect parsed configs, edit name/auto-update/interval, and save explicitly.<br>- **Frosted Pill Menus, Rounded QR Frame, Orange Config Delete & Slide-Up Confirmation, Thinner Ping Pills (`Menu.kt`, `Dialog.kt`, `ServerCard.kt`, `MainScreen.kt`):** Added translucent rounded option boxes/pills across `FrostedDropdownMenuItem`, `SelectListDialog`, and `TranslucentDialogPillButton`, rounded `QRCodeDialog` container, orange delete + tactile/border fade selection animation + thinner ping pills on `ServerBubbleCard`, and `SlideUpDeleteConfirmPopup`.<br>- **Settings Reorganization & Robolectric UI Suite (`SettingsActivity.kt`):** Removed the App Settings category, moved **Disable Blur** into **UI Settings**, and added Robolectric UI & launch regression tests covering Main, Subscriptions, Routing, and Settings. |
| **v0.2.2** | `8` | - **Version Bump (`app/build.gradle.kts`):** Incremented `versionCode` to `8` and default `versionName` to `"0.2.2"`.<br>- **Cleaner Server Bubble Cards (`ServerCard.kt`, `MainServerPager.kt`):** Removed the duplicate orange protocol label inside `ServerBubbleCard` (the left vertical uppercase strip already identifies protocol type), reduced config title typography (`13.5.sp` single-column / `12.5.sp` double-column), hoisted `ServerCardPainters` once per pager list instead of per card, and gated `graphicsLayer` allocations to active drag items only.<br>- **Material 3 Expressive Settings & Fast Lazy Expansion (`Theme.kt`, `SettingsItem.kt`, `SettingsSections.kt`, `SettingsActivity.kt`):** Added `ExpressiveMotionSpecs` spring tokens to `MaterialTheme`, redesigned settings with authentic M3 Expressive segmented containers (`20.dp`/`4.dp` corners, tonal surface elevation), native M3 `Switch` (check icon `thumbContent`), M3 `Slider` + tonal pill, and filled tonal `TextField`s; migrated `SettingsScreen` from `Column` + `AnimatedVisibility` to lazy `LazyColumn` category sections with `animateItem` so expanding/collapsing categories is fast while all 8 sections remain closed by default.<br>- **App-Wide Caching & Optimization (`MmkvManager.kt`, `CountryFlagResolver.kt`, `BlurOverlay.kt`, `ClickAnimation.kt`, `MainTopBar.kt`):** Added thread-safe LRU caches (`profileCache` 512, `affCache` 1024) validated on exact raw JSON in `MmkvManager`, synchronous `MmkvMutableState` eliminating 45+ idle settings coroutines, precompiled regexes + bounded caches in `CountryFlagResolver`, `PointerInputModifierNode` press tracking in `ClickBounceIndicationNode` (zero idle collector coroutines), `0.20x` downsample blur scale, `activeProvider` gating, and cached `prewarm = true` top-bar menus (`CachedMenuOverlaySlot`). |
| **v0.2.1** | `7` | - **Version Bump (`app/build.gradle.kts`):** Incremented `versionCode` to `7` and default `versionName` to `"0.2.1"`.<br>- **Startup Crash Fix (`ServerCard.kt`):** Fixed an `IllegalStateException` ("`measure()` may not be called multiple times on the same `Measurable`") in `ServerBubbleFrame` on initial composition by splitting `rightColumn` into independent single-pass `rightTop` (country flag) and `rightBottom` (ping pill) slots measured at most once per layout pass.<br>- **Restored Core Native Libraries & Psiphon Assets (`app/libs/`, `app/src/main/assets/`):** Re-staged `libv2ray.aar` (`libgojni.so` + geo assets) alongside `arm64-v8a` (`libaether.so`, `libhev-socks5-tunnel.so`, `libhevsockstun.so`, `liblyrebird.so`, `libpsiphon-tunnel-core.so`), `x86` (`libhev-socks5-tunnel.so`, `libhevsockstun.so`), and `psiphon_servers.dat`/`psiphon_servers.stamp` so the compiled APK retains full core engines and original ~110 MB size. |
| **v0.2.0** | `6` | - **Version Bump (`app/build.gradle.kts`):** Incremented `versionCode` to `6` and default `versionName` to `"0.2.0"`.<br>- **Bubble Card Server List Redesign (`ServerCard.kt`, `MainServerPager.kt`, `ic_server_name_24dp`, `ic_server_address_24dp`):** Replaced flat dividers with `18.dp` rounded rectangular server bubbles (`#141418` dark / `#F3F3F7` light, `10.dp` card spacing); added a left vertical gray strip with dark-gray `-90°` uppercase protocol text (`VLESS`, `VMESS`, `WIREGUARD`, `SHADOWSOCKS`, etc.), server name + name icon above server address + address icon + transport info + actions, a top-right country flag resolved alongside ping, and a bottom-right colored ping pill (`< 0ms` red `#D32F2F`, `1..200ms` green `#2E7D32`, `>= 201ms` orange `#EF6C00`, white text).<br>- **Server Country Resolution Pipeline (`CountryFlagResolver.kt`, `ServerCountryResolver.kt`, `RealPingWorkerService.kt`, `CoreTestService.kt`, `CoreServiceManager.kt`, `MmkvManager.kt`, `MainViewModel.kt`, `ServerAffiliationInfo.kt`, `ServersCache.kt`, `RealPingResult.kt`, `RealPingEvent.kt`):** Added ISO alpha-2 normalization, regional-indicator flag conversion, GeoIP + DNS + remark/Aether fallback country detection on successful real-delay & single-server delay tests, persisted `countryCode` in `ServerAffiliationInfo`, and exposed flag emoji updates reactively.<br>- **Material 3 Expressive Collapsible Settings (`SettingsActivity.kt`, `SettingsSections.kt`, `SettingsItem.kt`, `ic_*_settings_24dp`):** Upgraded all 8 settings categories (`App Settings`, `UI Settings`, `VPN Settings`, `Core Settings`, `MUX Settings`, `Observatory Settings`, `Advanced Settings`, `Mode Settings`) into collapsible Material 3 Expressive cards with category icons and all sections collapsed by default (`expanded = false`), featuring distinct round-rectangular toggles (`ExpressiveRoundRectToggle`), sliders (`SettingsSliderItem`), and inline rounded text boxes (`SettingsTextBoxItem`). |
| **v0.1.4** | `5` | - **Version Bump (`app/build.gradle.kts`):** Incremented `versionCode` to `5` and default `versionName` to `"0.1.4"`.<br>- **Eliminated Post-Startup Compose Snapshot & Prewarm Crashes (`BlurOverlay.kt`, `MainTopBar.kt`, `MainServerPager.kt`):** Removed draw-phase `MutableState` mutations and `delay(450L)` offscreen `prewarm` rendering from `CachedMenuOverlaySlot`/`MenuCardSurface` (`prewarm = true` dropped in `MainTopBar`), moved `MenuOverlayEntry`/`isActiveForDraw` synchronization to `SideEffect`/`DisposableEffect`, converted `BackdropBlurOwnershipState` (`enabled`, `hasRecordedFrame`, `frameToken`) to plain non-snapshot fields with explicit `BackdropBlurSource.attachOverlay`/`detachOverlay`/`notifyOverlays()` `invalidateDraw()` dispatch (zero snapshot writes inside Draw or Layout), bounded GPU `GraphicsLayer.record` dimensions to finite `1..16384` px, hardened `WindowBackdropHost.captureNow()` against detached windows/finishing activities inside `PixelCopy` callbacks, and removed conditional `rememberBackdropBlurSource()` calls in `GroupPagerPage`.<br>- **Guarded Background Coroutines, WorkManager Sync, & Click Dispatch (`MainViewModel.kt`, `SubscriptionUpdater.kt`, `ClickAnimation.kt`):** Added `CancellationException`-preserving `try/catch` guards across startup `preloadJob` and all async group/filter/ping/subscription coroutines in `MainViewModel`, wrapped `RemoteWorkManager` IPC calls in `SubscriptionUpdater` (`scheduleOne`/`cancelOne`), made `MotionInteractionSource.dispatchToListeners` snapshot-safe on reentrant removals, and checked `isAttached` before `invalidatePlacement()`/`invalidateDraw()` in `IconClickAnimationNode` (`requestPlacementIfAttached`) and `ClickBounceIndicationNode`. |
| **v0.1.3** | `4` | - **Version Bump (`app/build.gradle.kts`):** Incremented `versionCode` to `4` and `versionName` to `"0.1.3"`.<br>- **Restored Scoped Backdrop Blur on `GroupTabBar`, `SubscriptionInfoCard`, & `MainBottomBar` (`BlurOverlay.kt`, `MainScreen.kt`, `MainServerPager.kt`):** Fixed two v0.1.2 regressions that cleared shared blur whenever `groups.size > 1`—extracted `BackdropBlurOwnershipState` (`updateBackdropBlurOwnership`, `releaseBackdropBlurOwnership`) and gated `recordToBackdropSource` strictly to the settled active page so offscreen/adjacent `HorizontalPager` pages never overwrite the active page's `enabled`/`hasRecordedFrame`, converted `frameToken` to `mutableLongStateOf(0L)` so sibling overlays invalidate live during vertical scroll, and avoided allocating `GraphicsLayer` pairs on inactive pages.<br>- **Cached In-Window Dropdown Menus & `GraphicsLayer` Snapshots (`BlurOverlay.kt`, `Theme.kt`, `MainTopBar.kt`):** Introduced `MenuOverlayHost` (`LocalMenuOverlayHost`), `rememberMenuOverlayHost`, `MenuOverlayHostLayer`, `CachedMenuOverlaySlot`, and `MenuCardSurface`, plus `prewarm = true` on `MainTopBar`'s Import (`+`) and More (`3-dot`) `TranslucentDropdownMenu`s; focusable same-window menus now stay composed in a deactivated `ReusableContentHost` (zero closed-state layout/draw passes) backed by a single-pass `rootBackdropSource` (`enabledProvider = { menuOverlayHost.hasVisibleMenu }`) and theme-keyed `GraphicsLayer` transition snapshot cache—eliminating native `Popup` window churn and synchronous `PixelCopy` lag while retaining seamless `Popup` fallback for non-focusable/dialog/TV callers.<br>- **Zero-Coroutine `MotionInteractionSource` & Root Recomposition Isolation (`ClickAnimation.kt`, `MainScreen.kt`, `MainServerPager.kt`, `MainDrawer.kt`, `Theme.kt`, `SettingsItem.kt`):** Added `MotionInteractionSource` (synchronous press/release/cancel listener dispatch without idle `coroutineScope.launch` collectors) across `MotionIconButton`, `ServerListItem`, and `MainDrawerContent`; added `MainContentProjection`, `MainTopBarHost`, and `MainBottomBarHost` so 1s status/speed ticks and `isLoading` transitions never recompose `MainScreen` or the server pager; added `LazyColumn`/`LazyVerticalGrid` `contentType` + hoisted row strings/styles; wrapped `MainDrawerContent` in `Modifier.graphicsLayer {}`; memoized `SettingsListItem` option zips; and switched `AppTheme` system bar updates from `SideEffect` to `DisposableEffect`. |
| **v0.1.2** | `3` | - **Version Bump (`app/build.gradle.kts`):** Incremented `versionCode` to `3` and `versionName` to `"0.1.2"`.<br>- **The Great Optimization — Zero-Allocation `Modifier.Node` Animations & Scrollbars (`ClickAnimation.kt`, `Scrollbar.kt`, `Theme.kt`):** Rewrote `Modifier.iconClickAnimation`, `Modifier.tactileClick`, `ClickBounceIndicationNodeFactory`, `Modifier.verticalScrollbar`, and `Modifier.horizontalScrollbar` as pure `ModifierNodeElement` / `Modifier.Node` implementations (eliminating `Modifier.composed` subcompositions); click/icon `Animatable` objects and coroutines are now created lazily only while actively pressed (`placeable.place(0, 0)` when idle), and scrollbars track packed primitive `Long` scroll tokens with allocation-free grid row math and non-canceling fade watchers.<br>- **The Great Optimization — Single-Pass Shared Blur & Fast Menu Open (`BlurOverlay.kt`, `MainTopBar.kt`, `MainServerPager.kt`, `MainScreen.kt`):** Eliminated nested double full-screen list recording (`listBackdropSource` + `pageBackdropSource`) by recording once into `activePageBackdropSource` at rest (`pagerSwipeBackdropSource` only during horizontal tab swipes) and pre-blurring a single shared `0.25x` `GraphicsLayer` (`BackdropBlurSource.blurredLayer`) blitted cleanly across `GroupTabBar`, `SubscriptionInfoCard`, and `MainBottomBar`; converted `backdropBlurSource`, `translucentBlurredOverlay`, and `translucentWindowBlurredOverlay` to `ModifierNodeElement`s with instant `0.9f` fast-pathing when `LocalBlurDisabled` is enabled and `withinPopupMotionTolerance` guarding popup scale animations against redundant `BlurEffect` re-recording.<br>- **The Great Optimization — Recomposition & Layout Pass Elimination (`MainScreen.kt`, `MainServerPager.kt`, `MainGroupTab.kt`, `AppNotification.kt`, `Components.kt`):** Isolated `MainContentArea` + `derivedStateOf` (`drawerBlurEnabled`, `isPagerScrolling`, `selectedTabIndex`) and memoized action callbacks so 1s status ticks and drawer drags never recompose the server list or top bar; replaced `ServerListItem` `IntrinsicSize.Min` double measurement with `Modifier.drawBehind`; moved edge fade animations/brushes into `drawWithCache`; removed root `BoxWithConstraints` subcompositions from `AppNotificationHost` and `GroupTabBar`; isolated group tab count badges via `map { it.size }.distinctUntilChanged()`; and stripped idle `Surface` + `animateDpAsState` wrappers from `ReorderableListItem`/`ReorderableGridItem`. |
| **v0.1.1** | `2` | - **Version Bump (`app/build.gradle.kts`):** Incremented `versionCode` to `2` and `versionName` to `"0.1.1"`.<br>- **Lighter `<= 9px` Scoped Blur & Lower CPU/GPU Overhead (`BlurOverlay.kt`, `MainDrawer.kt`, `MainScreen.kt`, `MainServerPager.kt`):** Capped blur intensity at `MAX_BLUR_RADIUS_PX = 9f` (`DEFAULT_BLUR_RADIUS = 3.dp`), added `BlurFrameCache` to reuse GPU-blurred crops when backdrop coordinates/tokens are unchanged, converted API 31+ `translucentWindowBlurredOverlay` to window-local GPU `BlurEffect` (`WindowGpuBlurState`) with single `PixelCopy` + bitmap reuse (retaining tiny-radius `stackBlurPixels` only on API 29–30 or software canvases), and gated offscreen `backdropBlurSource` recording to active/scrolling pager pages.<br>- **Disable Blur Toggle in `App Settings` (`AppConfig.kt`, `SettingsChangeManager.kt`, `Theme.kt`, `BlurOverlay.kt`, `SettingsActivity.kt`, `TvSettingsForm.kt`, `TvGroupTab.kt`, `TvMainDrawer.kt`, `strings.xml`):** Added `PREF_DISABLE_BLUR` (`ThemeManager.blurDisabled` / `LocalBlurDisabled`) under a new collapsible **App Settings** category at the top of Settings; enabling it bypasses all backdrop recording, `PixelCopy` captures, and blur passes while rendering translucent overlays at `DISABLED_BLUR_OVERLAY_ALPHA = 0.9f` (90% opaqueness), and disabling it restores `0.5f` + `<= 9px` blur immediately without restarting the tunnel.<br>- **Config List Top & Bottom Gradient Fades (`MainServerPager.kt`, `MainScreen.kt`):** Added theme-aware vertical edge fades behind floating bars—darkened (`lerp(background, Color.Black, 0.42f)`) in dark mode and lightened (`lerp(background, Color.White, 0.72f)`) in light mode—with animated visibility driven by scroll state and expanded bottom bar clearance.<br>- **Unique Per-Icon Click Animations (`ClickAnimation.kt`, mobile/editor/TV UI files):** Added 26 icon-matched `IconMotion` behaviors (`iconMotionForDrawable`, `Modifier.iconClickAnimation`, `MotionIconButton`, `MotionIcon`, `MotionPainterIcon`) so each icon plays a distinct tactile press/release animation (spinning refresh/gear, sliding back/menu, popping flash, rotating `+`, wobbling delete/pencil, flipping page, etc.). |
| **v0.1.0** | `1` | - **Version Reset for Stable Release (`app/build.gradle.kts`):** Reset `versionCode` to `1` and default `versionName` to `"0.1.0"` now that core connectivity, scoped GPU blur, and concurrent ping stability are in place.<br>- **Top Bar Drag-to-Reorder Subscriptions (`MainGroupTab.kt`, `MainScreen.kt`, `MainContract.kt`, `MainDataSource.kt`, `MainRepository.kt`, `MainViewModel.kt`):** Added long-press pickup + horizontal drag reordering on subscription tabs (`computeDraggedTabTargetIndex`, `computeTabVisualShiftX`, haptic pickup lift, edge auto-scroll) pinned after `"All"`, dispatching `MainAction.MoveGroup` -> `MainViewModel.moveSubscription` -> `MmkvManager.tryMoveSubscription`.<br>- **Always-Shown Subscription Info Card & Bottom Clearance (`GroupMapItem.kt`, `MainViewModel.kt`, `MainSubscriptionInfo.kt`, `MainServerPager.kt`, `strings.xml`):** Enabled `hasSubscription` / `lastUpdated` on `GroupMapItem` so every subscription tab renders `SubscriptionInfoCard` even when quota headers/fields are incomplete (falling back to config count + last updated timestamp while keeping link buttons hidden unless parsed), and increased bottom padding beneath the card (`+4.dp` list top clearance and `8.dp`/`6.dp` card padding).<br>- **More Rounded Popup Menus (`BlurOverlay.kt`):** Changed `TranslucentDropdownMenu` default corner shape from `MenuDefaults.shape` (`4.dp`) to `RoundedCornerShape(18.dp)` across all dropdown popups (`+`, 3-dot overflow, and form menus).<br>- **Gentle Button Click Animations (`ClickAnimation.kt`, `MainBottomBar.kt`, `MainDrawer.kt`, `MainGroupTab.kt`, `ServerProxyChainActivity.kt`, `LogcatActivity.kt`):** Softened `tactileClick` defaults (`pressedScale = 0.97f`, `overshootScale = 1.0f` non-bouncy spring) and `ClickBounceIndicationNodeFactory` (`0.99f -> 1.0f` without outward `1.015f` pop) so taps feel smooth and natural instead of jumpy. |
| **v0.3.3** | `771` | - **Popup Blur Crash Fix & Live Navigation Drawer Blur (`BlurOverlay.kt`, `MainDrawer.kt`, `MainScreen.kt`):** Replaced `PopupBackdropBlurView` `AbstractComposeView.addView(...)` injection with pure-Compose `TranslucentDropdownMenu` across all dropdown menus (`MainTopBar`, `TvMainTopBar`, `FormFields`, `PresetFields`, `AppPickerActivity`, `SubSettingActivity`, `UserAssetActivity`, `PerAppProxyActivity`, `RoutingSettingActivity`) to eliminate popup crashes; wired `ModalNavigationDrawer` sliding offset invalidation (`invalidateOnDraw = { drawerState.currentOffset }`) + drag detection so the hamburger drawer shows real scoped GPU backdrop blur while opening or open.<br>- **Concurrent, Fast Real-Delay Testing (`CoreConfigManager.kt`, `RealPingWorkerService.kt`, `SpeedtestManager.kt`, `SettingsManager.kt`, `MainViewModel.kt`):** Added `CoreConfigManager.trimCustomConfigForSpeedtest(json)` (removing `inbounds`, `dns`, `fakedns`, `routing`, `stats`, `policy`, `observatory` and promoting the `"proxy"` outbound), removed `customConfigMutex` serialization from `RealPingExecutionLimiter`, added bounded async DNS resolution inside `SpeedtestManager.socketConnectTime`, raised `AppConfig.DEFAULT_REAL_PING_CONCURRENCY` to `"32"`, and lowered UI result flush latency to `100L` ms.<br>- **Streamlined Subscription Updates & Auto Real-Delay Test (`MainImportMenu.kt`, `MainViewModel.kt`, `SubscriptionUpdateViewModel.kt`, `MainSubscriptionInfo.kt`):** Removed `"Update Subscription (More)"` from the main 3-dot menu and chained `testAllRealPing(onlyTcp = false)` automatically after successful subscription updates triggered via either `"Update Subscription"` or the `SubscriptionInfoCard` refresh icon button.<br>- **Subscription Name Parsing Fix (`SubscriptionInfoParser.kt`, `MainViewModel.kt`):** Stopped reading proxy node `"remarks"` or uncontextualized config `"name"`/`"title"` fields as `SubscriptionUsageInfo.title` and cleared stale config-remark titles in `MainViewModel.setupGroupTab`.<br>- **Speed Display Enabled by Default & Tactile Click Animations (`AppConfig.kt`, `ClickAnimation.kt`, `Theme.kt`):** Added `AppConfig.DEFAULT_SPEED_ENABLED = true` across all preference readers and added spring press/overshoot click animations (`Modifier.tactileClick` + `ClickBounceIndicationNodeFactory`) across buttons, toggles, checkboxes, tabs, and action items. |
| **v0.3.2** | `770` | - **Notification Bar & Quick Settings Key Icon:** Replaced legacy `ic_stat_name`, `ic_stat_name_black`, `ic_stat_proxy`, and `ic_stat_direct` drawables across `mdpi`–`xxxhdpi` with an anti-aliased monochrome silhouette of the exact key from the app launcher icon (`ic_tunnelng_key_1796645819955.jpg`) on a transparent background (adding clean bottom-right globe/arrow badges for proxy/direct traffic states).<br>- **Real Scoped GPU Backdrop Blur (Zero Whole-GUI Blur, Quarter-Res Downsampled):** Implemented `BackdropBlurSource` (`backdropBlurSource`, `translucentBlurredOverlay`) for floating Compose surfaces (`GroupTabBar`, `SubscriptionInfoCard`, `MainBottomBar`, and `MainDrawerContent` only while open/animating) and `WindowBackdropHost` (`LocalWindowBackdropHost` in `Theme.kt`, `TranslucentAlertDialog`, `PopupBackdropBlurView` via `ApplyTranslucentPopupWindowBlur`) for cross-window dropdowns and dialogs—cropping and downsampling (`0.25x`) only each menu's rounded backdrop via API 31+ GPU `RenderEffect` (`BlurEffect`/`RenderNode`) while keeping the surrounding GUI sharp and smooth. |
| **v0.3.1** | `769` | - **Xray-core v26 Outbound Initialization Fixes:** Added `CoreOutboundNormalizer` (`normalizeConfigOutbounds`, `normalizeOutbound`) to migrate legacy nested `vnext[0]` (`vless`, `vmess`), `servers[0]` (`trojan`, `shadowsocks`, `socks`, `http`), and deprecated outbound `proxySettings.tag` -> `streamSettings.sockopt.dialerProxy`, and enforce required VLESS `encryption: "none"` and VMess `security: "auto"` defaults across `CoreConfigManager.buildV2rayCustomConfig`, `CustomOutboundFmt`, `CustomFmt`, `EchOutbound.serialize`, `CoreOutboundBuilder`, and `VlessFmt`.<br>- **Optimized Scoped Menu Backdrop Blur:** Removed `dev.chrisbanes.haze` full-screen offscreen GUI capture (`hazeSource`/`hazeEffect`) from `MainScreen`, `MainServerPager`, `MainGroupTab`, `MainSubscriptionInfo`, `MainBottomBar`, and `MainDrawer`; removed whole-screen `FLAG_BLUR_BEHIND`; and updated `ApplyTranslucentDialogWindowBlur` (`BlurOverlay.kt`) to apply hardware-accelerated `Window.setBackgroundBlurRadius` (API 31+, gated by `isCrossWindowBlurEnabled`) once per dialog mount via `DisposableEffect` strictly within each dialog menu's `28.dp` rounded backdrop bounds while keeping lightweight `Modifier.translucentOverlay` (`0.5f` alpha) on floating overlays and drawers. |
| **v0.3.0** | `768` | - **Service & Custom Config Startup Fixes:** Added quote-aware JSONC/trailing-comma/BOM sanitization (`JsonUtil.sanitizeJson`, `Strictness.LENIENT`, `parseElement`), custom JSON `log.access`/`log.error` path sanitization (`CoreConfigManager.sanitizeCustomLogPaths`), Xray `tun`/`xray0` MTU + FakeDNS sniffing normalization (`CoreConfigManager.normalizeCustomTunInbounds`), null-safe `MTU` alt-name & outbound helpers (`V2rayConfig`), cross-process file locking + atomic staging for assets (`SettingsManager.initAssets`, invoked before `Libv2ray.initCoreEnv` in `CoreNativeManager`), and granular `MSG_STATE_START_FAILURE` error surfacing (`CoreServiceManager`, `CoreVpnService`).<br>- **Compact Subscription Card:** Reduced vertical height of `SubscriptionInfoCard` (`MainSubscriptionInfo.kt`) with tight padding, `labelLarge`/`labelSmall` typography, `30.dp` icon buttons, and a `4.dp` linear usage bar.<br>- **Minimalist Iconography:** Redesigned functional icons in `res/drawable/` and `res/drawable-night/` using uniform `24dp` thin-stroke (`1.6dp`–`1.8dp`, rounded caps/joins) monochrome line vectors.<br>- **50% Translucent + Backdrop Blur UI:** Added `BlurOverlay.kt` with `0.5f` alpha translucent overlays and Android window blur across dialogs, dropdown menus, floating tabs, subscription banner, bottom bar, and drawers.<br>- **Documentation:** Created this root `README.md` with architecture diagrams, metadata table, and function-level map. |
| **v0.2.0** | — | - **Subscription Quota & Metadata Banner:** Implemented `SubscriptionInfoParser` + `SubscriptionInfoCard` parsing HTTP `Subscription-Userinfo` headers, JSON metadata fields, and first-node server remarks for subscription name, remaining/used traffic, expiry days, Telegram link button, and web user-panel link button. |
| **v0.1.1** | — | - Removed in-app donation links, external Telegram promotion links, and similar promotional buttons. |
| **v0.1.0** | — | - Added minimal dark-theme key launcher icon aligned with Material You monochrome/adaptive icon layers and enabled Android predictive back gesture (`android:enableOnBackInvokedCallback="true"`). |

---

## High-Level Architecture

### 1. Multi-Process & Tunnel Lifecycle

```
┌─────────────────────────────────────────────────────────────────────────┐
│ Main UI Process (default)                                               │
│  MainActivity / TvMainActivity                                          │
│   └─ MainViewModel ──▶ AngConfigManager / SettingsManager / MmkvManager │
│         │                                                               │
│         ├─ Launches daemon via LauncherManager                          │
│         └─ Sends/receives IPC messages via MessageHelper (Broadcast)    │
└─────────────────────────┬───────────────────────────────────────────────┘
                          │ Intent / Broadcast IPC
┌─────────────────────────▼───────────────────────────────────────────────┐
│ Daemon Process (:daemon)                                                │
│  CoreVpnService | CoreProxyOnlyService | CoreRootService | QSTileService│
│   └─ CoreServiceManager                                                 │
│       ├─ CoreConfigManager.getV2rayConfig()                             │
│       │    ├─ Standard profiles -> buildUnifiedConfig() + DNS/Routing   │
│       │    └─ Custom profiles   -> buildV2rayCustomConfig()             │
│       ├─ CoreNativeManager.initCoreEnv() -> SettingsManager.initAssets()│
│       ├─ Optional Aether process (AetherCoreManager / libaether.so)     │
│       ├─ Xray core loop (Libv2ray.newCoreController(...))               │
│       └─ Tunnel interface:                                              │
│            ├─ TProxyService (libhev-socks5-tunnel.so JNI)               │
│            ├─ Xray-core built-in TUN inbound ("xray0")                  │
│            └─ RootProxyManager (iptables + libhevsockstun.so via su)    │
└─────────────────────────────────────────────────────────────────────────┘
```

### 2. Jetpack Compose UI & Scoped Overlay Layering (`MainScreen` / `MainServerPager`)

Each floating menu/overlay crops and `0.25x`-downsamples **only** the region directly behind its own rounded shape (`<= 9px` GPU blur, cached between frames) on API 31+ GPU `RenderEffect`/`RenderNode`, tinted at `0.5f` alpha—never blurring the rest of the GUI. When **App Settings -> Disable Blur** (`PREF_DISABLE_BLUR`) is enabled, all recording and `PixelCopy` passes are bypassed and overlays switch directly to `0.9f` opaque transparency:

```
AppTheme (provides LocalBlurDisabled, LocalWindowBackdropHost, LocalMenuOverlayHost & ClickBounceIndicationNodeFactory)
 ├─ Root Content [backdropBlurSource(rootBackdropSource, enabledProvider = { menuOverlayHost.hasVisibleMenu })]
 │   └─ ModalNavigationDrawer
 │       ├─ Scaffold (backdropBlurSource(drawerBackdropSource) active while drawer is open/dragged)
 │       │   ├─ MainTopBarHost (Import/More TranslucentDropdownMenus via LocalMenuOverlayHost)
 │       │   └─ Box
 │       │       ├─ HorizontalPager (backdropBlurSource(pagerSwipeBackdropSource) while swiping)
 │       │       │    └─ GroupPagerPage (top/bottom darkened/lightened scroll edge fades)
 │       │       │         ├─ ServerList Box [backdropBlurSource(activePageBackdropSource) on active page only]
 │       │       │         └─ SubscriptionInfoCard [translucentBlurredOverlay(activePageBackdropSource)]
 │       │       ├─ GroupTabBar [Alignment.TopCenter, translucentBlurredOverlay(overlayBackdropSource)]
 │       │       └─ MainBottomBarHost -> MainBottomBar [Alignment.BottomCenter, translucentBlurredOverlay(overlayBackdropSource)]
 │       └─ MainDrawerContent [translucentBlurredOverlay(drawerBackdropSource, invalidateOnDraw = drawerState.currentOffset)]
 └─ MenuOverlayHostLayer (SideEffect-synced slots with translucentBlurredOverlay(rootBackdropSource))

Dialog Windows (TranslucentAlertDialog -> BasicAlertDialog + translucentWindowBlurredOverlay)
 └─ Window-local GPU BlurEffect (API 31+) or 0.9f translucent fallback when blurDisabled
```

---

## Package & Function Reference

### 1. Application & Constants (`com.v2ray.ang`)

- **`AngApplication.kt`** (`class AngApplication : Application()`)
  - `onCreate()`: Initializes `MMKV`, triggers `SettingsManager.initApp(this)`, configures WorkManager multi-process initialization (`getWorkManagerConfiguration()`), and manages global `Application` singleton reference.
- **`AppConfig.kt`** (`object AppConfig`)
  - Centralizes MMKV preference keys (`PREF_*`, including `PREF_DISABLE_BLUR`), protocol schemes (`VMESS`, `VLESS`, `TROJAN`, `SHADOWSOCKS`, `SOCKS`, `HTTP`, `WIREGUARD`, `HYSTERIA2`, `MASQUE`, `AETHER`), asset filenames (`GEOSITE_DAT`, `GEOIP_DAT`, `GEOIP_ONLY_CN_PRIVATE_DAT`, `PSIPHON_SERVERS_DAT`, `PSIPHON_SERVERS_STAMP`), default ports, `DEFAULT_SUBSCRIPTION_ID = "__default_subscription__"`, and broadcast message constants (`MSG_STATE_*`, `MSG_MEASURE_*`).

---

### 2. Core Engine & Config Builder (`com.v2ray.ang.core`)

#### `CoreConfigManager.kt` (`object CoreConfigManager`)
Builds final Xray JSON configs for runtime execution and speed testing.
- `getV2rayConfig(context, guid): ConfigResult` — Entry point for runtime config generation; dispatches to `buildV2rayCustomConfig` for `EConfigType.CUSTOM` or `buildUnifiedConfig` for structured profiles.
- `getV2rayConfig4Speedtest(context, guid): ConfigResult` — Generates a slimmed-down Xray config (via `postProcessForSpeedtest`/`trimOutboundsForSpeedtest` for structured configs and `buildV2rayCustomConfig(..., forSpeedtest = true)` -> `trimCustomConfigForSpeedtest` for custom profiles) for fast concurrent real-delay measurements without starting TUN.
- `buildV2rayCustomConfig(configContext, routeAether, forSpeedtest)` — Parses user-supplied custom JSON, runs `sanitizeCustomLogPaths(json)` and `CoreOutboundNormalizer.normalizeConfigOutbounds(json)`, trims runtime sections when `forSpeedtest = true`, otherwise configures speed stats (`AppConfig.DEFAULT_SPEED_ENABLED`), TUN normalization, & Aether routing before serializing cleanly for `libv2ray`.
- `trimCustomConfigForSpeedtest(json)` — Removes blocking runtime blocks (`inbounds`, `dns`, `fakedns`, `routing`, `stats`, `policy`, `observatory`, `burstObservatory`, `metrics`, `api`), strips `mux`/`targetStrategy`, and promotes the `"proxy"` outbound (or first non-builtin outbound) to index `0`.
- `sanitizeCustomLogPaths(json)` — Replaces non-empty file paths in custom `log.access` / `log.error` with `"none"` so Android sandbox/scoped-storage restrictions do not abort Xray startup.
- `normalizeCustomTunInbounds(json, isXrayTun, vpnMtu, sniffingEnabled, fakeDnsEnabled)` — For `tun` inbounds in custom configs, ensures `settings.name = "xray0"`, sets `settings.MTU` from `vpnMtu`, and enables `sniffing` (`http`, `tls`, `quic`, plus `fakedns` when FakeDNS is active).
- `hasFakeDnsServer(json)` — Detects whether a custom JSON `dns.servers` array includes `"fakedns"`.
- `buildUnifiedConfig(configContext)` / `initV2rayConfig(configContext)` — Assembles base template (`v2ray_config.json` or `v2ray_config_with_tun.json`), configures inbounds, DNS, routing, observability/balancers, and outbounds.
- `buildOutbounds(...)`, `handleNormalResolvedOutbound(...)`, `handleProxyChainResolvedOutbound(...)`, `handlePolicyGroupResolvedOutbound(...)` — Translates single hops, multi-hop chains (`chainHops`), and policy groups into Xray `OutboundBean` lists and balancer rules.
- `configureInbounds(v2rayConfig)` — Sets SOCKS/HTTP local ports, optional authentication, LAN sharing bind addresses, and `xray0` TUN inbound.
- `configureDns(...)`, `configureLocalDns(...)`, `configureRootModeDns(...)`, `buildDnsHostsFromRoutingRules(...)`, `buildDnsValidateRegionFromRoutingRules(...)`, `buildDnsFromRoutingRules(...)` — Builds split domestic/remote/FakeDNS rules, static `hosts`, and domain ruleset routing.
- `configureRouting(...)` / `appendRoutingUserRule(...)` — Appends domain/IP/port/protocol/process rulesets and balancer targets.
- `resolveOutboundDomainsToHosts(...)` — Pre-resolves outbound server hostnames into static DNS hosts when needed.
- `routeAetherThroughXray(...)`, `withNodeContent(...)`, `exitNodeProblem(...)`, `speedtestCoresRefusal(...)` — Integrates an Aether subprocess outbound into Xray or detects invalid Aether exit-node/port states before launch.

#### `CoreConfigContextBuilder.kt`
- `buildCoreConfigContext(...)` — Walks a target profile, resolving policy groups, proxy chains, exit nodes, ECH/Aether dependencies, and routing DNS regions into an immutable `CoreConfigContext`.

#### `CoreServiceManager.kt` (`object CoreServiceManager`)
Lifecycle controller for active tunnel loops inside `:daemon`.
- `startCoreLoop(vpnInterface): Boolean` — Locks startup via `CoreVpnService`, builds config, starts native/Aether cores, starts `NetworkMonitor`, and emits `MSG_STATE_START_SUCCESS` or detailed `MSG_STATE_START_FAILURE`.
- `doStartCoreLoop(service, vpnInterface)` / `launchCore(...)` / `launchNativeCore(...)` — Coordinates Aether carrier checks (`checkAetherPorts`, `announceAetherWarmUp`), Browser Dialer reconciliation (`CoreNativeManager.reconcileBrowserDialer`), and `coreController.startLoop(config, tunFd)`.
- `stopCoreLoop(): Boolean` — Stops Xray loop, Aether processes, Browser Dialer, and `NetworkMonitor`, releasing wake/service state.
- `reloadCore(askedBy)` / `claimReload(...)` / `stopServiceAfterFailedReload(...)` — Handles network switch/loss reloads atomically.
- `queryAllOutboundTrafficStats(): List<OutboundTrafficStat>` — Queries per-outbound uplink/downlink byte counters for UI stats.
- `measureV2rayDelay(requestId)` — Runs single-server real-delay check for the active profile.
- `userFacingReason(e): String` — Unwraps root cause message from startup exceptions for actionable user feedback.

#### `CoreNativeManager.kt` (`object CoreNativeManager`)
JNI bridge wrapper around `go.Seq`, `libv2ray.Libv2ray`, and `DialerNativeService`.
- `initCoreEnv(context)` — Calls `SettingsManager.initAssets(context, context.assets)` before invoking `Libv2ray.initCoreEnv(assetDir, deviceKey)` so `.dat` files exist safely on disk.
- `reconcileBrowserDialer(dialerAddr)` — Starts or stops the Android WebView/local HTTP dialer listener when `dialerAddr` is configured.
- `measureOutboundDelay(config, testUrl, batch)` / `cancelOutboundDelays(batch)` — Invokes `Libv2ray.measureOutboundDelay` / `cancelOutboundDelays` cleanly.
- `openExit(context, configuration)` / `closeExit()` — Starts or closes local proxy test exits for ping tasks.
- `newCoreController(handler)` / `getLibVersion()` — Creates `CoreController` instances and queries Xray core version string.

#### `AetherCoreManager.kt` (`object AetherCoreManager`)
Manages native `libaether.so`, `libpsiphon-tunnel-core.so`, and `liblyrebird.so` subprocesses.
- `isSupported(context)` / `isPsiphonSupported(context)` / `isTorTransportsSupported(context)` — Verifies executable native binaries inside `nativeLibraryDir`.
- `buildArguments(...)` — Constructs CLI arguments for MASQUE/WARP endpoints, ECH DNS/domain options, TCP/UDP fragment, Psiphon regions, and Tor/Pluggable Transport bridges.
- `start(...)` / `stop(...)` / `scanPort(...)` / `reachesWarpThroughCarrier(...)` / `clearPsiphonState(...)` — Spawns, monitors, awaits ready state, and cleans up Aether/Psiphon/Tor child processes.

#### Supporting Files in `com.v2ray.ang.core`
- `LauncherManager.kt`: `startServiceFromToggle(context)`, `startService(context, guid?)`, `stopService(context)`, `restartService(context)`, `restartServiceOrStart(...)`, `hasUsableServer(config)` — Chooses `CoreVpnService`, `CoreRootService`, or `CoreProxyOnlyService` based on `SettingsManager`.
- `CoreOutboundBuilder.kt`: Builds `V2rayConfig.OutboundBean` objects for VMess, VLESS, Trojan, Shadowsocks, SOCKS, HTTP, WireGuard, Hysteria2, and MASQUE (ensuring non-blank VLESS `encryption` and VMess `security` defaults alongside `unsafe` uTLS `cipherSuites`, `curvePreferences`, and session resumption).
- `CoreOutboundNormalizer.kt`: `normalizeConfigOutbounds(root)`, `normalizeOutbound(outbound)` — Upgrades legacy Xray outbound JSON (`settings.vnext[0]` for VLESS/VMess, `settings.servers[0]` for Trojan/Shadowsocks/SOCKS/HTTP, and `proxySettings.tag` -> `streamSettings.sockopt.dialerProxy`) into the flat v26 schema while defaulting missing/blank VLESS `encryption` to `"none"` and VMess `security` to `"auto"`.
- `EchOutbound.kt`: Extracts/merges Encrypted Client Hello (ECH) configs and normalizes custom/ECH outbounds inside `serialize(config)`.
- `PsiphonServerList.kt`: `entriesFile(...)`, `unpack(...)`, `regions(...)`, `remember(...)` — Verifies RSA-signed `psiphon_servers.dat`, unpacks server entries, and persists selected regions.
- `SocksAnswers.kt`, `TlsSettingsCheck.kt`, `TcpUserTimeoutRule.kt`, `ReloadOutcome.kt`: Validation rules for TLS/ALPN combinations, TCP keepalive timeouts, SOCKS probe answers, and reload states.

---

### 3. Background Services & TUN (`com.v2ray.ang.service`)

- **`CoreVpnService.kt`** (`class CoreVpnService : VpnService(), ServiceControl`)
  - `onStartCommand(...)` / `setupVpnService()` — Establishes Android `VpnService` interface (supporting Always-on VPN & fallback `establishFallingBackToIpv4` when IPv6 route fails), applies per-app proxy allowlist/blocklist (`configurePerAppProxy`), configures DNS servers (`addVpnDnsServers`) & routes, starts `CoreServiceManager.startCoreLoop(vpnInterface)`, and starts `TProxyService` when using `hev-socks5-tunnel`.
  - `runTun2socks()` / `stopAllService(isForced)` / `tryLockStart()` / `unlockStart()` — Coordinates startup mutex and TUN teardown.
- **`TProxyService.kt`** (`class TProxyService : Tun2SocksControl`)
  - JNI interface (`TProxyStartService`, `TProxyStopService`, `TProxyGetStats`) backed by `libhev-socks5-tunnel.so`; `buildConfig()` generates hev-socks5-tunnel YAML config pointing at the local SOCKS5/UDP port, MTU, IPv4/IPv6 TUN addresses, and optional mapdns/socks username/password.
- **`CoreProxyOnlyService.kt`** & **`CoreRootService.kt`**
  - Non-VPN foreground services implementing `ServiceControl` for Proxy-Only mode (SOCKS/HTTP local listeners only) and Root mode (`RootProxyManager` global iptables transparent redirection).
- **`CoreTestService.kt`** & **`RealPingWorkerService.kt`**
  - Runs in `:tasks` process to execute batch TCPing (`SpeedtestManager.tcping`) and Xray real-delay tests concurrently without blocking UI or daemon traffic.
- **`SubscriptionUpdateService.kt`**
  - Background WorkManager/foreground service updating one or all subscriptions safely in `:tasks`.
- **`QSTileService.kt`**, **`NetworkMonitor.kt`**, **`ProcessService.kt`**, **`HandoverGate.kt`**
  - Android Quick Settings tile toggle, ConnectivityManager default-network watcher (triggering core reload on Wi-Fi/cellular switch), native child process supervisor, and handover lock.
- **`DialerNativeService.kt`** & **`DialerWebviewService.kt`**
  - Local HTTP/WebSocket browser dialer bridge allowing Xray/Aether WebSocket/HTTPUpgrade/XHTTP traffic to traverse Android WebView networking when configured.

---

### 4. Managers, Persistence & Subscriptions (`com.v2ray.ang.handler`)

- **`AngConfigManager.kt`** (`object AngConfigManager`)
  - `importBatchConfig(server, subid, append): Pair<Int, Int>` — Parses multi-line share links (`vmess://`, `vless://`, `trojan://`, `ss://`, `socks://`, `hy2://`, `wg://`, `masque://`, `aether://`), base64-encoded subscription payloads, JSON/JSON-array custom configs, `v2rayn://` items, or subscription URLs.
  - `parseCustomConfigServer(server, subid, append)` — Parses custom Xray/V2Ray JSON configs using `JsonUtil.parseElement`, extracting outbound metadata, `remarks`, and assigning `EConfigType.CUSTOM`.
  - `updateConfigViaSubAll()` / `updateConfigViaSub(it)` — Downloads subscription payloads (respecting user-agent, insecure cert toggle, pre-proxy/direct routing), imports parsed nodes, applies `applySubscriptionOverrides`, invokes `SubscriptionInfoParser.parse` to persist quota/expiry/panel/Telegram metadata into MMKV, and cleans removed nodes.
  - `share2Clipboard(...)`, `shareNonCustomConfigsToClipboard(...)`, `share2QRCode(...)`, `shareFullContent2Clipboard(...)`, `generateDescription(profile)`.
- **`SubscriptionInfoParser.kt`** (`object SubscriptionInfoParser`)
  - `parse(headers, responseBody, profiles, subscriptionUrl, fallbackRemarks): SubscriptionUsageInfo?` — Combines multiple signals in priority order:
    1. Standard HTTP `Subscription-Userinfo` headers (`upload=...; download=...; total=...; expire=...`) + `Profile-Title`, `Profile-Web-Page-Url`, `Support-Url`.
    2. JSON subscription payload metadata fields (`subscriptionInfo`, `userinfo`, `data`, `user`, `url`, `telegram`, etc.).
    3. Regex extraction from decoded node/config `remarks` (detecting used/total/remaining GB/TB/MB, remaining days, panel URLs, and `t.me` / `telegram.me` handles).
  - `mergeUsageInfo(...)`, `withWebPageFallback(...)`, `sanitizeLink(...)`, `isTelegramLink(...)`.
- **`MmkvManager.kt`** (`object MmkvManager`)
  - Multi-process MMKV key-value store backed by `MMKV.MULTI_PROCESS_MODE`: manages server configs (`encodeServerConfig`/`decodeServerConfig`), raw custom config JSON (`encodeServerRaw`/`decodeServerRaw`), subscription entries & `SubscriptionUsageInfo` (`encodeSubscription`/`decodeSubscriptions`/`tryMoveSubscription`), server test delays, resolved `countryCode`, & affiliation info (`encodeServerTestResult`/`encodeServerCountryCode`), routing rulesets, WebDAV config, and settings primitives (`encodeSettings`/`decodeSettings*`).
- **`ServerCountryResolver.kt`** (`object ServerCountryResolver`) — Cached DNS (`1.2s`) + direct GeoIP (`api.ip.sb`/`api.country.is`, `1.8s` timeout) + custom JSON outbound address extractor + profile remark/Aether fallback country resolver invoked alongside real-delay ping tests.
- **`SettingsManager.kt`** (`object SettingsManager`)
  - `initApp(context)` — Runs first-launch migrations (`migrateServerListToSubscriptions`, `migrateProxyChainProfileList`, `migrateHysteria2PinSHA256`, `migrateGeoFilesSource`) and populates default preferences/routing rulesets (`initRoutingRulesets`, `ensureDefaultSettings`).
  - `initAssets(context, assets)` — Uses exclusive `FileChannel.lock()` + temp-file + `fd.sync()` + atomic `renameTo` to safely stage missing/empty `<1024L` `geoip.dat`, `geosite.dat`, `geoip-only-cn-private.dat`, and `psiphon_servers.dat` across concurrent `:ui`, `:daemon`, and `:tasks` processes.
  - `customRawBypassesLan(raw)` — Safely inspects custom JSON routing rules to honor LAN-bypass rules.
  - Routing/mode/port queries: `getSocksPort()`, `getHttpPort()`, `getAetherListenPort()`, `getVpnMtu()`, `isVpnMode()`, `isRootMode()`, `isUsingHevTun()`, `isUsingXrayTun()`, `isLocalProxyKept()`, `isAppendingHttpProxy()`, DNS getters, and ruleset CRUD (`resetRoutingRulesets`, `getRoutingRuleset`, `saveRoutingRuleset`, `removeRoutingRuleset`).
- **`SubscriptionUpdater.kt`** — Schedules and executes periodic background subscription updates via WorkManager (`UpdateTask`).
- **`SpeedtestManager.kt`** — Implements `tcping`/`socketConnectTime` (with bounded-timeout async DNS resolution via `dnsExecutor` and immediate IP fast-path), `testConnection(context, port)`, and `getRemoteIPInfo(url)`.
- **`WebDavManager.kt`**, **`CertificateFingerprintManager.kt`**, **`UpdateCheckerManager.kt`**, **`AppLocaleManager.kt`**, **`AppNotificationManager.kt`**, **`OrphanProfileCleaner.kt`**, **`ProfileReplacement.kt`** — WebDAV backup/restore sync, SHA-256 certificate pinning helpers, GitHub release update checking, per-app language switching (`AppCompatDelegate.setApplicationLocales`), persistent VPN/test notifications, and safe orphaned profile cleanup.

---

### 5. URI & Config Formatters (`com.v2ray.ang.fmt`)

Each protocol formatter implements `parse(...)` (inbound URI/conf to `ProfileItem`) and `toUri(...)` (outbound share string) built atop `FmtBase`:
- `FmtBase.kt`: `toUri`, `getQueryParam`, `getItemFormQuery`, `getQueryDic` (encodes/decodes transport, TLS, SNI, ALPN, `fingerprint`, `cipherSuites`, `curvePreferences`, `pcs`/session resumption).
- `VlessFmt.kt` / `VmessFmt.kt` / `TrojanFmt.kt`: Handle `vless://` (defaulting empty `encryption` to `"none"`), `vmess://` (base64 JSON & AEAD standard URI), and `trojan://`.
- `ShadowsocksFmt.kt`: `parseSip002`, `parseLegacy`, `toUri`.
- `SocksFmt.kt`, `Hysteria2Fmt.kt`, `WireguardFmt.kt` (`parseWireguardConfFile`), `MasqueFmt.kt`, `V2rayNFmt.kt`, `CustomFmt.kt`, `CustomOutboundFmt.kt` (`taggedAsProxy`, `toOutbound`, `asWritten` normalized via `CoreOutboundNormalizer`).
- `AetherFmt.kt`: Full parser/serializer & validator (`normalize`, `takenListenPort`, `isEchDns`, `isEchDomain`, `isMasqueSni`, `bridgeLines`, `sharedListenPort`, `invalidListenPort`, `unreachableListener`) for `aether://` profiles.

---

### 6. Root Mode & LAN Sharing (`com.v2ray.ang.root`)

- `RootManager.kt`: `isRootAvailable(forceRefresh)`, `cachedRoot()`, `refresh()` — Probes `su` availability cleanly on IO dispatcher.
- `RootProxyManager.kt`: `start(context)`, `stop(context)`, `buildHevConfig(...)`, `buildMangleMarking(...)`, `buildDnsDnat(...)`, `buildV6Blackhole(...)`, `buildLanShareSetup(...)`, `buildTeardown(context)` — Generates root iptables/ip6tables transparent proxy rules and launches standalone `libhevsockstun.so` with YAML config.
- `RootLanSharing.kt` & `RootShell.kt` & `RootProcessRunner.kt`: Executes privileged shell scripts cleanly with timeout bounds and manages LAN device sharing (`PROXY_SHARING`).

---

### 7. Utilities (`com.v2ray.ang.util`)

- **`JsonUtil.kt`** (`object JsonUtil`):
  - `sanitizeJson(src)`: Quote-aware preprocessor stripping UTF-8 BOM, `//` single-line comments, `/* ... */` block comments, and trailing commas outside string literals.
  - `parseElement(src)`, `parseString(src)`, `fromJson(src, cls)`, `fromJsonSafe(src, cls)`, `toJson(src)`, `toJsonPretty(src)`, `parseHeadersToMap(headersJson)`: Uses `Strictness.LENIENT` so JSON5/JSONC configs and top-level arrays parse cleanly.
- **`HttpUtil.kt`** (`object HttpUtil`):
  - `toIdnUrl`, `toIdnDomain`, `resolveHostToIP`, `getUrlContent`, `getUrlContentWithUserAgent`, `downloadToFile` (returns body + lowercase HTTP response headers for `SubscriptionInfoParser`).
- **`Utils.kt`**: Base64 `encode`/`decode`, IPv4/IPv6/CIDR validation (`isIpAddress`, `isPureIpAddress`, `isDomainName`, `isIpInCidr`), URI/clipboard/asset helpers (`userAssetPath`, `readTextFromAssets`, `findRandomFreePort`, `formatTimestamp`, `isXray()`).
- **`CountryFlagResolver.kt`**: ISO 3166-1 alpha-2 / country-name normalization, regional-indicator flag emoji conversion (`toFlagEmoji`), and Aether/remark fallback parsing.
- **`ZipUtil.kt`**, **`QRCodeDecoder.kt`**, **`AppIconFetcher.kt`**, **`AppManagerUtil.kt`**, **`PackageUidResolver.kt`**, **`LogUtil.kt`**: Backup zipping/unzipping, ML/ZXing QR bitmap decoding, Coil `Fetcher` for installed app icons, installed-app enumeration for Per-App Proxy, and log file export.

---

### 8. ViewModels & Repositories (`com.v2ray.ang.vm`)

- **`MainViewModel.kt`** (`class MainViewModel : AndroidViewModel`)
  - Drives main screen reactive state (`StateFlow` for group tabs with `hasSubscription`/`lastUpdated`, per-group server lists, running status, speed stats, search filter, real-delay test state, and locate-server events) via `MainRepository`.
  - Key actions: `importBatchConfig`, `importClipboardAsync`, `updateSubscriptionsOnly`, `testAllRealPing`, `testCurrentServerRealPing`, `cancelAllPing`, `moveServer`, `moveSubscription` (`MainAction.MoveGroup`), `removeServerAndRefresh`, `removeAllServerAsync`, `removeDuplicateServerAsync`, `removeInvalidServerAsync`, `sortByTestResultsAsync`, `exportAllAsync`.
- **`SettingsViewModel.kt`**: Backs global application, VPN, DNS, MUX, observatory, and UI theme preferences.
- **`ServerViewModel.kt` / `ProfileEditorViewModel.kt` / `ServerAetherViewModel.kt` / `ServerCustomConfigViewModel.kt` / `ServerGroupViewModel.kt` / `ServerProxyChainViewModel.kt` / `AetherKeysViewModel.kt`**: State holders for each profile type editor and live validation.
- **`SubscriptionsViewModel.kt` / `SubEditViewModel.kt` / `SubscriptionUpdateViewModel.kt`**: Subscription group CRUD and update progress.
- **`RoutingSettingsViewModel.kt` / `RoutingEditViewModel.kt` / `UserAssetViewModel.kt` / `UserAssetUrlViewModel.kt` / `PerAppProxyViewModel.kt` / `AppPickerViewModel.kt` / `BackupViewModel.kt` / `CheckUpdateViewModel.kt` / `LogcatViewModel.kt` / `ScannerViewModel.kt`**: Feature ViewModels following MVVM + `ViewModelEvent` channels.

---

### 9. UI Layer, Blurs & Navigation (`com.v2ray.ang.ui`)

#### Backdrop Blur & Overlay System (`com.v2ray.ang.ui.mobile.compose`)
- **`BlurOverlay.kt`**:
  - `BLUR_DOWNSAMPLE_SCALE = 0.20f`, `OVERLAY_ALPHA = 0.5f`, `DISABLED_BLUR_OVERLAY_ALPHA = 0.9f`, `MAX_BLUR_RADIUS_PX = 9f`, `POPUP_MOTION_TOLERANCE_PX = 24`, `DEFAULT_BLUR_RADIUS = 3.dp`
  - `clampBlurRadiusPx(rawPx)`, `effectiveOverlayAlpha(blurDisabled)`, `translucentOverlayColor(color, blurDisabled)`, `withinPopupMotionTolerance(...)`: Bounds blur radius at `<= 9px`, switches between 50% blurred translucency (`0.5f`) and 90% opaque transparency (`0.9f`) when blur is disabled, and guards popup/dialog blur crops against scale-in jitter.
  - `BackdropBlurOwnershipState`, `BackdropBlurSource`, `rememberBackdropBlurSource()`, `Modifier.backdropBlurSource(source, enabled, enabledProvider)`: Pure `ModifierNodeElement` coordinating single-owner recording into `source.layer` (bounded to finite `1..16384` px) using plain non-snapshot ownership/frame tokens and explicit overlay listener notification (`attachOverlay`, `detachOverlay`, `notifyOverlays()`, `resetBlurCache()`) with draw-phase `enabledProvider` (skipping closed drawers, inactive pager pages, `< API 31`, and Disable Blur mode).
  - `Modifier.translucentBlurredOverlay(backdropSource, containerColor, borderColor, shape, blurRadius, fallbackBackground, activeProvider)`: Pure `ModifierNodeElement` registering directly with `backdropSource`, populating `backdropSource.blurredLayer` at most once per `frameToken` at `0.20x` resolution via GPU `BlurEffect` (`TileMode.Clamp`) on API 31+, skipping draw/blur when `activeProvider` returns false, and blitting each overlay's cropped bounds directly (`clipRect` + `drawLayer`) with `0.5f` tint and `0.5.dp` border (instant `0.9f` fallback when blur is disabled).
  - `MenuOverlayHost`, `LocalMenuOverlayHost`, `rememberMenuOverlayHost(rootView)`, `MenuOverlayHostLayer`, `CachedMenuOverlaySlot`, `MenuCardSurface`: In-window dropdown menu overlay host syncing `MenuOverlayEntry` state via `SideEffect`/`DisposableEffect`, retaining composed `MenuCardSurface` slots in 0x0 unplaced layouts when `prewarm = true` or previously opened for instant popup presentation, and sharing `rootBackdropSource` blur without native `Popup` window or `PixelCopy` churn.
  - `WindowBackdropHost`, `LocalWindowBackdropHost`, `rememberWindowBackdropHost(rootView)` (retaining reusable `backdropBitmap` buffers across opens and guarding `captureNow()` against detached anchors or finishing activities inside `PixelCopy` callbacks), `WindowGpuBlurState`, `Modifier.translucentWindowBlurredOverlay(...)`: Pure `ModifierNodeElement` acquiring `PixelCopy` snapshots only while a dialog or fallback popup is mounted and blur is enabled, rendering API 31+ GPU `BlurEffect` inside a window-local `GraphicsLayer` (`withinPopupMotionTolerance`) with zero cross-window `RenderNode` sharing and instant `0.9f` fast-pathing when `LocalBlurDisabled.current` is true.
  - `TranslucentAlertDialog(...)`: Material 3 `BasicAlertDialog` wrapper applying `translucentWindowBlurredOverlay` strictly to the `28.dp` dialog `Surface` plus `ApplyTranslucentDialogWindowBlur()`.
  - `TranslucentDropdownMenu(..., prewarm = false)`: Pure-Compose menu defaulting to `RoundedCornerShape(18.dp)`; routes focusable same-window menus through `LocalMenuOverlayHost` (`MenuOverlayHostLayer`, enabled with `prewarm = true` in `MainTopBar`) and seamlessly falls back to `Popup` + `translucentWindowBlurredOverlay` for non-focusable editable dropdowns, dialogs, or TV.
- **`ClickAnimation.kt`**:
  - `MotionInteractionSource`: Custom `MutableInteractionSource` dispatching `PressInteraction` synchronously to registered listeners (snapshot-safe on listener self-removal) so idle clickable rows, `MotionIconButton`s, and drawer items allocate zero collector coroutines.
  - `IconMotion` (26 tailored icon animations) & `iconMotionForDrawable(iconRes)` + `Modifier.iconClickAnimation(motion, interactionSource)`: Pure `ModifierNodeElement` + `LayoutModifierNode` (`placeable.place(0, 0)` while idle, `requestPlacementIfAttached()` guard, lazy `Animatable`s only when pressed) driving distinct per-icon micro-animations (`MotionIconButton`, `MotionIcon`, `MotionPainterIcon`, `LocalClickMotionInteractionSource`).
  - `Modifier.tactileClick(pressedScale = 0.97f, overshootScale = 1.0f)` & `ClickBounceIndicationNodeFactory` (`0.99f -> 1.0f` non-bouncy spring, `isAttached`-guarded invalidation): Pure `ModifierNodeElement` / `DelegatingNode` implementations allocating zero idle `Animatable`s or collector coroutines (when paired with `MotionInteractionSource`) while still giving smooth press/release feedback across buttons, toggles, checkboxes, tabs, and action controls.
- **`Scrollbar.kt`**: Allocation-free `ModifierNodeElement` + `DrawModifierNode` (`verticalScrollbar`, `horizontalScrollbar`) using packed `Long` scroll tokens and non-canceling fade watchers.
- **`Theme.kt`**: `ThemeManager` (`themeMode`, `dynamicColorEnabled`, `blurDisabled` + `LocalBlurDisabled`, `LocalOverlayFallbackColor`, `LocalScrollbarThumbColor`), `Menu.kt`, `Dialog.kt`, `FormFields.kt`, `ServerSelectListDialog.kt`, `SubscriptionUpdateDialog.kt`, `Components.kt`: Shared Material 3 composables, dynamic theming, `DisposableEffect`-scoped system bar styling, `LocalWindowBackdropHost` + `LocalMenuOverlayHost` wiring, and frosted menus/dialogs.

#### Main Mobile Screens (`com.v2ray.ang.ui.mobile.main.component`)
- **`MainScreen.kt`**: Orchestrates `ModalNavigationDrawer`, `Scaffold` (`drawerBackdropSource` gated via `derivedStateOf`), isolated `MainContentProjection` (`MainTopBarHost`, `MainBottomBarHost`, and `MainContentArea` with `HorizontalPager`, `pagerSwipeBackdropSource` enabled only during swipe, and floating `GroupTabBar`) so 1s status/speed ticks and `isLoading` toggles never recompose the server list.
- **`ServerCard.kt`** (`ServerBubbleCard`, `ServerBubbleFrame`) & **`MainServerPager.kt`**: Renders each group's single-pass `18.dp` rounded bubble server cards (`#141418` dark / `#F3F3F7` light, `10.dp` spacing) inside `LazyColumn`/`LazyVerticalGrid` with a left `-90°` uppercase protocol strip, server name & address icons, top-right country flag (shown once ping > 0 resolves), bottom-right colored ping pill (`Red`/`Green`/`Orange` with white text), `SubscriptionInfoCard` whenever `showSubscriptionCard || usageInfo != null`, `drawWithCache` edge fades (`TopEdgeFadeBand`, `BottomEdgeFadeBand`), reorderable drag-and-drop handles, and active-page-only `activePageBackdropSource`.
- **`MainSubscriptionInfo.kt`**:
  - `buildSubscriptionInfoUiModel(...)` — Formats subscription title (falling back to localized generic label), `hasTrafficInfo`, data usage summary, remaining days, normalized `[0f..1f]` progress bar ratio, and optional panel/Telegram URLs.
  - `SubscriptionInfoCard(...)` — Compact 50% translucent card with scoped GPU backdrop blur pinned at the top of subscription config pages; renders quota/expiry progress or config count + last updated fallback when quota metadata is absent, optional user-panel & Telegram icon buttons (hidden when absent), and a primary refresh button (`MainAction.UpdateGroupSubscription`).
- **`MainGroupTab.kt`**, **`MainBottomBar.kt`**, **`MainTopBar.kt`**, **`MainDrawer.kt`**, **`MainDialogs.kt`**, **`MainImportMenu.kt`**: Floating 50% translucent blurred subscription tab strip (`EqualOrNaturalTabsLayout` + `TabCountBadge` + `computeDraggedTabTargetIndex` / `computeTabVisualShiftX` supporting long-press drag-to-reorder without `BoxWithConstraints`), pill bottom bar (`Status` / `Test` / `Connect` FAB), search/overflow top bar (`18.dp` rounded `TranslucentDropdownMenu` and `"Update Subscription"` auto-running real-delay test), and `graphicsLayer`-cached blurred navigation drawer (`invalidateOnDraw = { drawerState.currentOffset }`).

#### Server Editors & Feature Activities (`com.v2ray.ang.ui.mobile.*` & `com.v2ray.ang.ui.tv.*`)
- Protocol editors (`ServerVlessActivity`, `ServerVmessActivity`, `ServerTrojanActivity`, `ServerShadowsocksActivity`, `ServerSocksActivity`, `ServerHttpActivity`, `ServerWireguardActivity`, `ServerHysteria2Activity`, `ServerMasqueActivity`, `ServerAetherActivity`, `ServerAetherKeysActivity`, `ServerCustomConfigActivity`, `ServerGroupActivity`, `ServerProxyChainActivity`).
- Settings & tools (`SettingsActivity`, `SettingsSections.kt`, & `SettingsItem.kt` with `LazyColumn` category extensions, collapsible Material 3 Expressive segmented containers all closed by default, native M3 `ExpressiveM3Switch` / `Switch`, `SettingsSliderItem`, `SettingsTextBoxItem`; plus `RoutingSettingActivity`, `RoutingEditActivity`, `SubSettingActivity`, `SubEditActivity`, `UserAssetActivity`, `UserAssetUrlActivity`, `PerAppProxyActivity`, `AppPickerActivity`, `ScannerActivity`, `LogcatActivity`, `BackupActivity`, `CheckUpdateActivity`, `AboutActivity`, `TranslatorsActivity`, `UrlSchemeActivity`).
- Leanback / Android TV UI (`TvMainActivity`, `TvMainScreen`, `TvGroupTab`, `TvMainDrawer`, `TvMainDialogs`, `TvMainTopBar`, `TvMainStatusBar`, `TvMainProfiles`, `TvSettingsActivity`, `TvSettingsDialogs`) plus shortcut activities (`ScStartActivity`, `ScStopActivity`, `ScSwitchActivity`, `ScScannerActivity`, `TaskerActivity`).

---

### 10. DTOs, Enums, Helpers, Extensions & Receivers

- **DTOs (`com.v2ray.ang.dto`)**: `ProfileItem`, `SubscriptionItem`, `SubscriptionUsageInfo`, `RulesetItem`, `V2rayConfig` (with `@SerializedName("MTU", alternate = ["mtu"])` & null-safe `getProxyOutbound()`/`getAllProxyOutbound()`), `GroupMapItem`, `ConfigResult`, `CoreConfigContext`, `OutboundTrafficStat`, `RealPingEvent`, `RealPingResult`, `SubscriptionUpdateResult`, `AetherEndpoint`, `AetherRange`, `CertSha256`, `IPAPIInfo`, `GitHubRelease`, `VmessQRCode`, `V2rayNShareItem`.
- **Enums (`com.v2ray.ang.enums`)**: `EConfigType`, `NetworkType`, `RoutingType`, `AetherOption`, `BalancerStrategyType`, `BrowserDialerMode`, `CoreResolvedType`, `Language`, `PermissionType`, `VpnInterfaceAddressConfig`.
- **Helpers & Extensions**: `FileChooserHelper`, `MessageHelper`, `NotificationHelper`, `PermissionHelper`, `QRCodeScannerHelper`, `_Ext.kt`, `ListExt.kt`, `StringExt.kt`, `ToastExt.kt`.
- **Receivers (`com.v2ray.ang.receiver`)**: `WidgetProvider` (home screen toggle widget), `BootReceiver` (auto-start on boot), `TaskerReceiver` (automation intents).

---

## Build, Native Dependencies & Testing

### Staging Native Libraries & Assets

Native libraries and `.dat` asset files are excluded by `.gitignore`:
1. **`app/libs/`**:
   - `libv2ray.aar` (AndroidX/Xray Lite library providing `libgojni.so`).
   - `arm64-v8a/` & `x86/` native `.so` binaries (`libaether.so`, `libhev-socks5-tunnel.so`, `libhevsockstun.so`, `liblyrebird.so`, `libpsiphon-tunnel-core.so`) built via `compile-aether.sh`, `compile-hevtun.sh`, `compile-psiphon.sh`, and `compile-pt.sh`.
2. **`app/src/main/assets/`**:
   - `geoip.dat`, `geosite.dat`, `geoip-only-cn-private.dat`, `psiphon_servers.dat`, `psiphon_servers.stamp` (fetched via `fetch-psiphon-servers.sh`).

### Common Gradle Commands

```bash
# Build debug APK (signed with debugConfig)
./gradlew :app:assembleDebug

# Override versionName at build time
./gradlew :app:assembleDebug -PtunnelngVersion=0.2.2

# Run core JVM unit tests
./gradlew :app:testDebugUnitTest \
  --tests "com.v2ray.ang.util.JsonUtilTest" \
  --tests "com.v2ray.ang.core.*" \
  --tests "com.v2ray.ang.fmt.*" \
  --tests "com.v2ray.ang.handler.*" \
  --tests "com.v2ray.ang.service.RealPingExecutionLimiterTest" \
  --tests "com.v2ray.ang.service.HandoverGateTest" \
  --tests "com.v2ray.ang.service.SubscriptionTestPhasesTest" \
  --tests "com.v2ray.ang.service.VpnIpv6FallbackTest" \
  --tests "com.v2ray.ang.ui.*" \
  --tests "com.v2ray.ang.UtilsTest" \
  --tests "com.v2ray.ang.HttpUtilTest"
```
