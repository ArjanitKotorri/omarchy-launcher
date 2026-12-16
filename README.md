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
  <img src="docs/screenshots/home-osaka-jade.png" width="270" alt="Home Desktop - Osaka Jade" />
  &nbsp;&nbsp;
  <img src="docs/screenshots/hyprland-app-workspace.png" width="270" alt="Hyprland App Workspace" />
  &nbsp;&nbsp;
  <img src="docs/screenshots/clock-calendar-overlay.png" width="270" alt="Quattro Clock & Calendar Overlay" />
</p>

<p align="center">
  <em>Left: Home Desktop (Osaka Jade, Transparent Waybar &amp; Command Dock) · Center: Open App Framed in Hyprland Wallpaper Gutter + Outer <code>‹</code>/<code>›</code> Arrows · Right: Quattro Clock, Year Progress &amp; Calendar Overlay</em>
</p>

---

## What You'll Find Here

### 1. Single Permanent Waybar (Notch-Safe)
Just like Waybar stays pinned at the top of your monitor in Hyprland while workspaces glide underneath, Omarchy Launcher mounts **one stationary Waybar** across both Home (`N`, `1`) and all open apps (`2`, `3`, ...):
- **Transparent (default, Omarchy Quattro style)** or **Solid** background (`[>_] Menu → Style → Waybar Background`).
- **Left**: Rounded `[>_]` Omarchy Menu icon + spacious workspace strip (`‹ • 1 2 3 ›`).
- **Center**: Camera punch-hole safe zone.
- **Right**: Notification Bell (with unread badge) + live Weather (`-5°`) + Clock (`07:16`) + color-coded vertical Battery (`100%`).

### 2. 25 Real Omarchy `colors.toml` Themes + 110 Retina Wallpapers + Custom Theme Studio
- Ships with **25 authentic Omarchy themes** parsed straight from official `colors.toml` files (`Tokyo Night`, `Osaka Jade`, `Hackerman`, `Catppuccin`, `Nord`, `Gruvbox`, `Rose Pine`, `Kanagawa`, `Everforest`, `Matte Black`, `Ethereal`, `Jade Horse`, `Retro 82`, `Starship`, `Vantablack`, `Lumon`, `Lupine`, `Miasma`, `Solitude`, `Last Horizon`, `Ristretto`, `Flexoki Light`, `White`, `Catppuccin Latte`, and `The Black Pharaoh`).
- **110 crisp 2160p mobile-optimized WebP wallpapers** decoded in full 32-bit `ARGB_8888`, centered on the main subject on Home (`1`) with silky continuous parallax.
- **Mobile Custom Theme Studio** (`[>_] Menu → Style → Theme → + Create Custom Theme`): Pick 1 or more photos from your gallery, tap **Auto-Match Colors** to extract a matching dark surface & vibrant accent automatically, tweak base/accent swatches with a live preview, and save.

### 3. Dynamic Hyprland App Workspaces
- **Static workspaces**: `N` (RSS/Atom News & Links reader on the left) and `1` (Clean Home Desktop).
- **Dynamic app workspaces**: Every app you open gets its own live workspace number (`2`, `3`, `4`...) on the Waybar, framed by your real active Omarchy wallpaper (`gaps_out`) + glowing theme `accent` border.
- **Outer-edge `‹` / `›` arrows** tucked strictly outside the app border let you jump seamlessly between Home and open apps without interfering with in-app swipes.
- **Live Native Recents Sync**: Swiping away an app (or tapping *Clear all*) in Android Recents automatically removes its workspace from the Waybar.

### 4. Walker Universal Search & Omarchy Quattro Menu
- **Walker (`>_` / swipe up on Home / left dock button)**: Instant fuzzy search across installed apps, **Mobile Web Apps** (opening in an Omarchy-themed in-app browser), inline math (`= 42 * 12`), web search (`? query`), and commands (`>bg next`, `>theme nord`, `>remind ...`).
- **Omarchy Quattro Menu (`[>_]` on Waybar or right dock button)**: Hierarchical menu with universal fuzzy search across every app, web app, theme, and setting.

### 5. Floating Omarchy Overlays (Over Both Home & Open Apps)
Every panel floats smoothly directly on top of open apps with unified enter/exit motion:
- **Quattro Clock & Calendar**: Live seconds, week number, year progress bar, monthly calendar, plus 1-tap **Alarms** & **Timers**.
- **World Weather**: Multi-city live weather powered by Open-Meteo (tap any city to pin to the Waybar).
- **Notifications & Media Center**: Live notifications + Now Playing controls (`Play/Pause`, `Prev`, `Next`).
- **Hidden Widgets Drawer (`⊞ widgets`)**: On-demand `btop`-style RAM/Storage/Battery monitor, Scratchpad, Reminders, Weather, and Media controls — completely hidden until summoned.
- **Omarchy Quattro Command Dock**: Fixed-width, infinite-looping 4-app paged dock (long-press any app or the Menu button to customize).

---

## Gesture Map

| Gesture | Action |
|---|---|
| **Swipe Left / Right** on Home | Switch between `N` (Feeds), `1` (Home), and open apps (`2+`) |
| **Swipe Up** on Home Desktop (`1`) | Open **Walker** universal search |
| **Swipe Down (Left / Center)** on Home or Waybar | Open **Omarchy Notifications & Media Center** |
| **Swipe Down (Right Third)** on Home or Waybar | Pull down **Android Quick Settings Shade** |
| **Swipe Left / Right** on Waybar or Bottom Edge | Cycle workspaces (`N ↔ 1 ↔ 2 ↔ 3`) |
| **Tap outer `‹` / `›`** on open app border | Jump to previous / next workspace |
| **Swipe Up (Bottom Center / Hold)** | Return Home / Open **Active Windows Switcher** |
| **Swipe Up (Bottom-Left / Bottom-Right)** | Open **Walker** / Open **Omarchy Menu** |

---

## Installation & Setup

### Download the APK
Grab the latest pre-built APK from **[GitHub Releases](https://github.com/ArjanitKotorri/omarchy-launcher/releases/latest)** and install it on your phone (Android 10 / API 29 or higher).

### First-Time Setup (2 Minutes)
1. **Set as Default Home App**: *Settings → Apps → Default apps → Home app → Omarchy Launcher*.
2. **Grant the 2 Omarchy Permissions** (also linked directly inside **`[>_] Omarchy Menu → Setup`**):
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
