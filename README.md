<div align="center">

# Omarchy Launcher

**An Omarchy Quattro & Hyprland-inspired Android Home Launcher built from scratch in Kotlin + Jetpack Compose.**

Bring the minimal, keyboard-first, tiling-WM aesthetic of [Omarchy](https://omarchy.org) to your Android phone — complete with a single permanent Waybar, dynamic numbered app workspaces, real `colors.toml` themes, Walker universal search, and full-screen gesture navigation.

[![Platform](https://img.shields.io/badge/Android-10%E2%80%9315%20(API%2029%E2%80%9335)-3DDC84?logo=android&logoColor=white)](#installation--setup)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.0-7F52FF?logo=kotlin&logoColor=white)](#architecture)
[![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?logo=jetpackcompose&logoColor=white)](#architecture)
[![Latest Release](https://img.shields.io/github/v/release/ArjanitKotorri/omarchy-launcher?include_prereleases&color=2DD5B7&label=APK%20Download)](https://github.com/ArjanitKotorri/omarchy-launcher/releases/latest)

</div>

---

## Preview

<p align="center">
  <img src="docs/screenshots/home-desktop.png" width="270" alt="Home Desktop - Transparent Waybar & Command Dock" />
  &nbsp;&nbsp;
  <img src="docs/screenshots/workspace-overview.png" width="270" alt="Live 1-to-1 Workspace Overview & Shizuku" />
  &nbsp;&nbsp;
  <img src="docs/screenshots/focus-search.png" width="270" alt="Distraction-Free Brave Focus Search" />
</p>
<p align="center">
  <em>Home Desktop (Transparent Waybar, Brave Focus Pill &amp; Command Dock) · Live 1-to-1 Workspace Overview + Shizuku Engine · Distraction-Free Brave Focus Search</em>
</p>

<p align="center">
  <img src="docs/screenshots/widgets-drawer.png" width="270" alt="Hidden Widgets Drawer & Theme Explorer" />
  &nbsp;&nbsp;
  <img src="docs/screenshots/hyprland-app-workspace.png" width="270" alt="Hyprland App Workspace" />
  &nbsp;&nbsp;
  <img src="docs/screenshots/clock-calendar-overlay.png" width="270" alt="Quattro Clock & Calendar Overlay" />
</p>
<p align="center">
  <em>Hidden btop Widgets Drawer + 1-Tap <code>omarchy.org/themes</code> · Hyprland Wallpaper Gutter + Outer <code>‹</code>/<code>›</code> Arrows · Quattro Clock, Year Progress &amp; Calendar</em>
</p>

---

## What You'll Find Here

### 1. Single Permanent Waybar (Transparent by Default & Notch-Safe)
Just like Waybar stays pinned at the top of your monitor in Hyprland while workspaces glide underneath, Omarchy Launcher mounts **one stationary Waybar** across both Home (`N`, `1`) and all open apps (`2`, `3`, ...):
- **Transparent by default** (Omarchy Quattro style) or toggleable **Solid** (`[>_] Menu → Style → Waybar Background`).
- **Infinite Sliding Workspace Strip**: Shows `‹ • 1 2 3 4 ... ›` with no cap on open apps — automatically sliding so the active workspace is always visible and highlighted.
- **Notch-Safe Layout**: Left `[>_]` Menu + Workspaces, Center camera cutout safe zone, Right Notification Bell (unread badge) + live Weather + Clock + color-coded vertical Battery.

### 2. 25 Official Omarchy Themes + 200+ `omarchy.org/themes` Community Explorer + Custom Theme Studio
- **25 authentic Omarchy `colors.toml` themes** + **110 crisp 2160p mobile-optimized WebP wallpapers** decoded in 32-bit `ARGB_8888`, centered on Home with silky continuous parallax.
- **Live `omarchy.org/themes` Community Explorer** (`Widgets → omarchy.org/themes` or `Menu → Style → Theme → Explore`): Browse all 200+ Omarchy community themes with live preview thumbnails, **in-app Theme Preview** before installing, and **1-tap Install & Apply** (downloads `colors.toml` + wallpapers directly from GitHub).
- **Mobile Custom Theme Studio** (`+ Create Custom Theme`): Pick photos from your gallery, tap **Auto-Match Colors** to extract a matching dark surface & vibrant accent, tweak swatches with a live preview, and save.

### 3. Live 1-to-1 Workspace Overview, Shizuku Silent OS Close & Dynamic App Workspaces
- **Dynamic App & Web-App Workspaces**: Every native Android app and Mobile Web App gets its own live numbered workspace (`2`, `3`, `4`...) on the Waybar, framed in your active Omarchy wallpaper gutter (`gaps_out`) + glowing theme `accent` border with outer-edge `‹` / `›` navigation arrows.
- **Live 1-to-1 Workspace Overview** (left dock `Layers` keycap): Mirrors your exact Waybar workspaces (`N`, `1`, `2`, `3`...) with full-color app icons & fetched Web-App favicons so you can jump to or close any workspace in 1 tap (keeps open while closing multiple apps).
- **Optional Zero-Overhead Shizuku Task Engine**: Direct on-demand Binder IPC (`IActivityTaskManager.getRecentTasks` + `removeTask` + `forceStopPackage`) with **0% idle battery drain** — lets `×` and **`CLEAR ALL`** silently remove apps from **both** Omarchy's Waybar **and** Android System Recents while freeing RAM (non-root via Android Wireless Debugging; automatic graceful fallback when Shizuku isn't installed).

### 4. Distraction-Free Brave Focus Search, Power Menu & Omarchy `Remove`
- **Brave Focus Search (`🔍 brave`)**: Ultra-minimal, zero-bloat search bar with auto-focused keyboard — zero news feeds, zero trending clutter — opens searches (`Brave Search`, `DDG`, `Google`) and direct URLs straight in **Brave Browser**.
- **Power-Search Omarchy Menu (`[>_]` or right dock keycap)**: Universal fuzzy search across all installed apps, Web Apps (with **real fetched website favicons**), themes, Omarchy actions, and **20+ deep Android Settings screens** (VPN, Mobile Network, NFC, Storage, Battery Optimization, Security, Privacy, Fingerprint, Developer Options, About Phone, etc.).
- **Omarchy `Remove` Menu** (`Menu → Remove`): Dedicated 5-tab cleanup hub to hide/uninstall Android apps, remove Web Apps, delete installed custom/community themes, remove RSS feeds, and clear reminders.
- **Walker (`swipe up` on Home)**: Instant fuzzy search + inline math (`= 42 * 12`), web search (`? query`), and commands (`>bg next`, `>theme nord`, `>remind ...`).

### 5. Floating Overlays, 1-Tap Location Weather & Collapsible Infinite-Scroll Feeds
- **World Weather (`My Location` + Nominatim Search)**: Tap the crosshair icon (`⌖`) for a **one-shot coarse location lookup** (zero background GPS drain) or search any city/town worldwide (powered by Open-Meteo + OpenStreetMap Nominatim).
- **Collapsible Infinite-Scroll Feeds (`Workspace N`)**: Add any website or RSS/Atom feed, scroll infinitely with automatic pagination, or tap `⌃` to collapse the panel into a sleek single-line header bar so your full wallpaper shines through.
- **Quattro Clock & Calendar**: Live seconds, week number, year progress bar, monthly calendar, and 1-tap **Alarms** & **Timers**.
- **Hidden Widgets Drawer (`⊞ widgets`)**: On-demand `btop`-style MEM/DSK/BAT monitor, quick `Themes` & `omarchy.org/themes` buttons, Scratchpad, Reminders, Weather, and Now Playing media controls.

### 6. Built for Battery Health & Low RAM
- Zero background polling for Shizuku, zero continuous GPS tracking, zero ad SDKs or telemetry, and lightweight Compose rendering designed to stay faster and lighter than bloated OEM launchers like Xiaomi HyperOS.

---

## Gesture Map

| Gesture | Action |
|---|---|
| **Swipe Left / Right** on Home | Switch between `N` (Feeds), `1` (Home), and open apps (`2+`) |
| **Swipe Up** on Home Desktop (`1`) | Open **Walker** universal search |
| **Swipe Down (Left / Center)** on Home or Waybar | Open **Omarchy Notifications & Media Center** |
| **Swipe Down (Right Third)** on Home or Waybar | Pull down **Android Quick Settings Shade** |
| **Swipe Left / Right** on Waybar or Bottom Edge | Cycle workspaces (`N ↔ 1 ↔ 2 ↔ 3 ...`) |
| **Tap outer `‹` / `›`** on open app border | Jump to previous / next workspace |
| **Tap Left Dock Keycap (`Layers`)** | Open **Live 1-to-1 Workspace Overview (Tabs)** |
| **Tap `🔍 brave` / `⊞ widgets`** | Open **Brave Focus Search** / **Hidden Widgets Drawer** |

---

## Installation & Setup

### Download the APK
Grab the latest pre-built APK from **[GitHub Releases](https://github.com/ArjanitKotorri/omarchy-launcher/releases/latest)** and install it on your phone (Android 10 / API 29 or higher).

### Plug-and-Play First-Run Setup (1 Minute)
Open **Omarchy** from your app drawer — the built-in **Quick Setup Wizard** guides you in 3 taps:
1. **Set as Default Launcher** (`SET DEFAULT ›`): Prompts Android's native Home chooser directly so Home & apps stay inside Omarchy.
2. **Enable Waybar & Edge Gestures** (`ENABLE ›`): Turns on `Omarchy Edge Gestures` in Accessibility Settings for the permanent Waybar, Hyprland app borders, and edge swipes.
3. **Optional — Notification Center & Shizuku**:
   - Grant **Notification Access** for unread badges & Now Playing media controls.
   - *(Optional, non-root)* Install **[Shizuku](https://shizuku.rikka.app/)**, start it via Android **Wireless Debugging**, and tap **`Menu → Setup → Shizuku Task Engine → Grant Access`** for true silent OS task closing in Android System Recents.
   - **Accessibility → Downloaded apps → Omarchy Edge Gestures** *(powers the permanent Waybar, Hyprland app borders, outer `‹`/`›` arrows, bottom gesture pill, and Recents workspace sync)*.
   - **Notification access → Omarchy Notifications** *(powers the Waybar bell badge, Notification Center, and Now Playing media controls)*.

### Optional Polish (Android 14+ & Xiaomi HyperOS)
Because Android 14+ restricts custom cross-task animations to the stock system launcher (and Xiaomi HyperOS disables system full-screen gestures on third-party launchers), you can optionally run these 1-line ADB commands (or toggle *Transition animation scale → Off* in Developer Options):

```bash
# Instant Hyprland-style workspace switches (disables Android 14's forced slide-from-right)
adb shell settings put global transition_animation_scale 0

# Xiaomi HyperOS: hide the 3-button nav bar globally when using a 3rd-party launcher
adb shell settings put global force_fsg_nav_bar 1
adb shell settings put global hide_gesture_line 1
```

---

## What to Expect (Honest Android Limits)
Omarchy Launcher is a **100% non-root** Android launcher built with standard Android APIs:
- **No root required**: Everything runs safely via standard `AccessibilityService` and `NotificationListenerService` APIs.
- **Third-party app transparency**: Stock Android does not allow launchers to make other apps' interiors translucent; instead, your active Omarchy wallpaper shines through the Hyprland `gaps_out` frame around open apps.
- **Early Alpha (`v0.2.x`)**: Actively built and tested on Android 14 (Pixel emulator) and Xiaomi HyperOS (Redmi Note 13 Pro+ 5G). Feedback, issues, and PRs are very welcome!

---

## Architecture

```text
app/src/main/java/com/omarchy/launcher/
├── MainActivity.kt              # HOME-only launcher activity (excluded from Recents)
├── OmarchyOverlayActivity.kt    # Transparent overlay host over open third-party apps
├── OmarchyWebActivity.kt        # Omarchy-themed in-app WebView for Web Apps & Feeds
├── theme/                       # colors.toml parser, 25 themes, Custom Theme Studio, 2160p LRU loader
├── data/                        # DataStore preferences, Walker CommandEngine, Weather, Feeds, Workspaces
├── gesture/                     # AccessibilityService (Permanent Waybar, Hyprland frame, side arrows, gestures)
├── notifications/               # NotificationListenerService + MediaSessionManager
└── ui/                          # Jetpack Compose screens, unified OmarchyOverlayMotion, Dock, Menu, Panels
```

### Building from Source
Requires **JDK 17** and **Android SDK (API 35)**:

```bash
git clone https://github.com/ArjanitKotorri/omarchy-launcher.git
cd omarchy-launcher
JAVA_HOME=/path/to/jdk-17 ./gradlew assembleDebug
```

The APK will be generated at `app/build/outputs/apk/debug/app-debug.apk`.

---

## Roadmap
- [x] Core Omarchy Quattro UI, Single Permanent Waybar, 25 Themes & 110 Wallpapers
- [x] Dynamic Hyprland App Workspaces + Live Native Recents Sync
- [x] Mobile Custom Theme Studio (Gallery Photos + Auto-Match Colors)
- [ ] **Phase 2**: Local Wi-Fi / Tailscale sync with your Linux Omarchy PC (sync themes, wallpapers, clipboard, and notifications)

---

<div align="center">
  Built with Kotlin &amp; Jetpack Compose · Inspired by <a href="https://omarchy.org">Omarchy</a>
</div>
