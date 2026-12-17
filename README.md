<div align="center">

# Omarchy Launcher

**An Omarchy Quattro & Hyprland-inspired Android Home Launcher built from scratch in Kotlin + Jetpack Compose.**

Bring the minimal, keyboard-first, tiling-WM aesthetic of [Omarchy](https://omarchy.org) to your Android phone — complete with **true non-root Hyprland single & 2-window vertical split-tiling**, **live app snapshot workspace previews**, a **single permanent notch-symmetrical Waybar**, **automatic Gboard theme sync**, real `colors.toml` themes, and full-screen gesture navigation.

[![Platform](https://img.shields.io/badge/Android-10%E2%80%9316%20(API%2029%E2%80%9336)-3DDC84?logo=android&logoColor=white)](#installation--setup)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.0-7F52FF?logo=kotlin&logoColor=white)](#architecture)
[![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?logo=jetpackcompose&logoColor=white)](#architecture)
[![Latest Release](https://img.shields.io/github/v/release/ArjanitKotorri/omarchy-launcher?include_prereleases&color=2DD5B7&label=APK%20Download)](https://github.com/ArjanitKotorri/omarchy-launcher/releases/latest)

</div>

---

## Preview

<p align="center">
  <img src="docs/screenshots/home-desktop.png" width="270" alt="Home Desktop - Symmetrical Waybar & Infinite Command Dock" />
  &nbsp;&nbsp;
  <img src="docs/screenshots/hyprland-split-tiling.png" width="270" alt="2-Window Vertical Hyprland Split-Tiling" />
  &nbsp;&nbsp;
  <img src="docs/screenshots/workspace-overview.png" width="270" alt="Live Workspace Overview with Stacked Split Snapshots" />
</p>
<p align="center">
  <em>Home Desktop (Osaka Jade, Symmetrical Waybar &amp; Infinite Dock Carousel) · True 2-Window Vertical Hyprland Split-Tiling · Live Tabs Overview with Stacked Split Snapshots</em>
</p>

<p align="center">
  <img src="docs/screenshots/walker-apps-menu.png" width="270" alt="Walker Apps Menu with Recent/Top Used, SPLIT/FLOAT & Auto-Synced Gboard" />
  &nbsp;&nbsp;
  <img src="docs/screenshots/omarchy-root-menu.png" width="270" alt="Grouped Omarchy Root Menu" />
  &nbsp;&nbsp;
  <img src="docs/screenshots/widgets-drawer.png" width="270" alt="Hidden Widgets Drawer & Theme Explorer" />
</p>
<p align="center">
  <em>Walker Apps Menu (<code>RECENT</code>, <code>QUICK ACCESS</code>, <code>SPLIT</code>/<code>FLOAT</code> &amp; Auto-Synced Gboard) · Grouped Omarchy Root Menu · Hidden btop Widgets Drawer + <code>omarchy.org/themes</code></em>
</p>

---

## What's New in `v0.7.0`

- **True 2-Window Vertical Hyprland Split-Tiling (Non-Root)**: Stack any two Android apps vertically on the same workspace using live `VirtualDisplay` tiles — complete with active/inactive Hyprland window borders, focused-pane Back routing, a portrait-safe draggable divider (double-tap for 50/50), inline `⇅` swap, and `×` close-split. Trigger via the **`SPLIT`** pill in Walker or by **long-pressing `[⛶]`** on the Waybar.
- **Live App & Split Snapshots in Tabs (`Super+Tab`)**: The Workspace Overview now renders crisp, GPU-accelerated live snapshots of your open apps (with stacked Top + Bottom previews for `SPLIT` workspaces), zero background polling, and automatic memory eviction when closed.
- **Symmetrical Camera-Notch Waybar**: Window controls (`[⛶]` Expand Fullscreen / `[⊡]` Restore Tile Gaps and `[×]` Close) hug the camera punch-hole with exact mirror symmetry, while the right side uses a spacious 3-item `spaceBetween` cluster (`Weather · Clock · Battery`).
- **Automatic Gboard & Material You (Monet) Theme Sync**: Switching any Omarchy theme automatically updates Android's Material You Monet palette so **Gboard** (with Dynamic Color) matches your active theme seamlessly (`Menu → Style → Keyboard Theme`).
- **Redesigned Walker Apps Menu & Grouped Root Menu**:
  - Walker now opens to **`RECENT`** by default with `RECENT` · `TOP USED` · `ALL` · `WEB` tabs, a 5-icon **`QUICK ACCESS`** strip, and **`SPLIT`** / **`FLOAT`** action pills.
  - Root Menu is cleanly organized into **`LAUNCH`**, **`WORKSPACE & STYLE`**, and **`SYSTEM`** groups, with inline search inside `Remove → Apps` and working `REQUEST_DELETE_PACKAGES` uninstall.
- **Universal Swipe-to-Close Overlays**: Swipe down or sideways anywhere on any menu, panel, or modal to dismiss it effortlessly.
- **Infinite Bottom Dock Carousel**: Swipe left from the last dock page to wrap straight to the first (and right from the first to the last) with zero backtracking.
- **Unified Media + Notifications Drawer**: Pull down on the left/center of the Waybar for notifications + built-in multi-session `OmarchyMediaEngine` playback controls without pausing tiled apps.

---

## Core Features

### 1. Single Permanent Waybar (Transparent & Notch-Symmetrical)
Just like Waybar stays pinned at the top of your monitor in Hyprland while workspaces glide underneath, Omarchy Launcher mounts **one stationary Waybar** across both Home (`N`, `1`) and all open apps (`2`, `3`, ...):
- **Transparent by default** (Omarchy Quattro style) or toggleable **Solid** (`[>_] Menu → Style → Waybar Background`).
- **Infinite Sliding Workspace Strip**: Shows `• 1 2 3 4 ...` with no cap on open apps — automatically sliding so the active workspace is always visible and highlighted.
- **Mirror-Symmetrical Notch Controls**: `[⛶]` (Expand Fullscreen / Long-press to Split) and `[⊡]` (Restore Hyprland Gaps) sit on the left of the camera cutout; `[×]` (Close & Free RAM) sits at the exact mirror distance on the right.

### 2. True Hyprland Single & 2-Window Split-Tiling (Zero VM, Zero Root)
Powered by `HyprlandCompositorManager` + Shizuku `VirtualDisplay` rendering:
- **Borderless Hyprland Tiles**: Apps render live inside crisp `8.5dp` side / `16dp` bottom wallpaper gaps with zero clipping and theme-reactive rounded borders.
- **1-Tap Fullscreen ↔ Tile Toggle**: Tap `[⛶]` on the Waybar to pop any app out to native Display 0 fullscreen (with hardware-matched curved bottom corners), or tap `[⊡]` to snap it right back into Hyprland gaps.
- **2-Window Vertical Split**: Run two live Android apps simultaneously in one workspace with independent touch & Back routing, `⇅` instant pane swap, draggable center divider, and `×` close-split.

### 3. 25 Official Omarchy Themes + 200+ `omarchy.org/themes` Explorer + Custom Theme Studio
- **25 authentic Omarchy `colors.toml` themes** + **110 crisp 2160p mobile-optimized WebP wallpapers** decoded in 32-bit `ARGB_8888`, centered on Home with silky continuous parallax.
- **Automatic Gboard Sync**: Matches your keyboard colors to your active Omarchy theme via Material You Monet.
- **Live `omarchy.org/themes` Community Explorer**: Browse 200+ community themes with live preview thumbnails, in-app preview, and 1-tap Install & Apply.
- **Mobile Custom Theme Studio**: Pick photos from your gallery, auto-extract matching dark surfaces & accents, tweak swatches, and save.

### 4. Distraction-Free Brave Focus Search, Power Menu & Omarchy `Remove`
- **Brave Focus Search (`🔍 brave`)**: Ultra-minimal search bar with auto-focused keyboard — zero news feeds, zero trending clutter — opens searches (`Brave Search`, `DDG`, `Google`) and direct URLs straight in **Brave Browser**.
- **Power-Search Omarchy Menu (`[>_]` or right dock keycap)**: Universal fuzzy search across all installed apps, Web Apps (with real fetched website favicons), themes, Omarchy actions, and **20+ deep Android Settings screens**.
- **Omarchy `Remove` Menu** (`Menu → Remove`): Dedicated 5-tab cleanup hub to search, hide, or uninstall Android apps, remove Web Apps, delete custom/community themes, remove RSS feeds, and clear reminders.
- **Walker (`swipe up` on Home)**: Instant fuzzy search + `RECENT` / `TOP USED` / `ALL` / `WEB` tabs, `QUICK ACCESS`, inline math (`= 42 * 12`), web search (`? query`), and commands (`>bg next`, `>theme nord`, `>remind ...`).

### 5. Built for Battery Health, Low RAM & 100% Banking Safety
- **Zero VM overhead, zero root required**: Banking apps, Google Wallet, and NFC payments work 100% natively (and sensitive apps can always pop to Display 0 fullscreen with `[⛶]`).
- **0% idle battery drain**: Zero background polling for Shizuku, zero continuous GPS tracking, zero ad SDKs or telemetry, and automatic thumbnail eviction on close.

---

## Gesture Map

| Gesture | Action |
|---|---|
| **Swipe Left / Right** on Home | Switch between `N` (Feeds), `1` (Home), and open apps (`2+`) |
| **Swipe Up** on Home Desktop (`1`) | Open **Walker** apps & universal search (`RECENT` / `QUICK ACCESS`) |
| **Swipe Down (Left / Center)** on Home or Waybar | Open **Omarchy Notifications & Media Center** |
| **Swipe Down (Right Third)** on Home or Waybar | Pull down **Android Quick Settings Shade** |
| **Swipe Left / Right** on Waybar or Bottom Rail | Cycle workspaces (`N ↔ 1 ↔ 2 ↔ 3 ...`) even inside fullscreen apps |
| **Tap `[⛶]` / `[⊡]`** on Waybar | Toggle Fullscreen ↔ Hyprland Tile Gaps |
| **Long-press `[⛶]`** on Waybar | Open **Split-Tile Picker** to stack a 2nd app vertically |
| **Swipe Down or Sideways** on any Menu/Overlay | Dismiss overlay cleanly |
| **Swipe Left / Right** on Bottom Dock Pill | Infinite wrap-around app dock carousel |
| **Tap Left Dock Keycap (`Layers`)** | Open **Live Snapshot Workspace Overview (Tabs)** |

---

## Installation & Setup

### Download the APK
Grab the latest signed release APK from **[GitHub Releases](https://github.com/ArjanitKotorri/omarchy-launcher/releases/latest)** and install it on your phone (Android 10 / API 29 or higher; tested live on Android 16 / HyperOS 3.0).

### Plug-and-Play First-Run Setup (1 Minute)
Open **Omarchy** from your app drawer — the built-in **Quick Setup Wizard** guides you step by step:
1. **Set as Default Launcher** (`SET DEFAULT ›`): Prompts Android's native Home chooser directly so Home & apps stay inside Omarchy.
2. **Enable Waybar & Edge Gestures** (`ENABLE ›`): Turns on `Omarchy Edge Gestures` in Accessibility Settings for the permanent Waybar and workspace gestures.
3. **Notification Access & Shizuku (Non-Root)**:
   - Grant **Notification Access** for the unified Notifications & Media Center.
   - Install **[Shizuku](https://shizuku.rikka.app/)**, start it via Android **Wireless Debugging**, and tap **`Grant Access`** to unlock live Hyprland single & 2-window split-tiling, silent OS task closing in System Recents, and HyperOS 3.0 3-button nav-bar hiding.

---

## Architecture

```text
app/src/main/java/com/omarchy/launcher/
├── MainActivity.kt              # HOME-only launcher activity (excluded from Recents)
├── OmarchyOverlayActivity.kt    # Transparent overlay host over Display-0 fullscreen apps
├── OmarchyWebActivity.kt        # Omarchy-themed in-app WebView for Web Apps & Feeds
├── compositor/                  # HyprlandCompositorManager (VirtualDisplay engine) + WorkspaceSnapshotCache
├── media/                       # OmarchyMediaEngine (multi-session playback & WebApp bridge)
├── theme/                       # colors.toml parser, 25 themes, MonetThemeSync (Gboard), 2160p LRU loader
├── data/                        # DataStore preferences, Walker CommandEngine, ShizukuTaskEngine, Workspaces
├── gesture/                     # AccessibilityService (Permanent Notch Waybar, Bottom Carousel, Gestures)
├── notifications/               # NotificationListenerService + MediaSession integration
└── ui/                          # Jetpack Compose screens, OmarchyOverlayMotion, Split Tiles, Tabs, Dock, Menus
```

### Building from Source
Requires **JDK 17** and **Android SDK (API 35)**:

```bash
git clone https://github.com/ArjanitKotorri/omarchy-launcher.git
cd omarchy-launcher
JAVA_HOME=/path/to/jdk-17 ./gradlew assembleRelease
```

The APK will be generated at `app/build/outputs/apk/release/app-release.apk`.

---

## Roadmap
- [x] Core Omarchy Quattro UI, Single Permanent Notch-Symmetrical Waybar, 25 Themes & 110 Wallpapers
- [x] True Non-Root Hyprland Single & 2-Window Vertical Split-Tiling (`VirtualDisplay` + Shizuku)
- [x] Live App & Split-Screen Snapshots in Workspace Overview (`Super+Tab`)
- [x] Automatic Gboard & Material You Theme Sync + Mobile Custom Theme Studio + `omarchy.org/themes` Explorer
- [ ] **Phase 2**: Local Wi-Fi / Tailscale sync with your Linux Omarchy PC (sync themes, wallpapers, clipboard, and notifications)

---

<div align="center">
  Built with Kotlin &amp; Jetpack Compose · Inspired by <a href="https://omarchy.org">Omarchy</a>
</div>
