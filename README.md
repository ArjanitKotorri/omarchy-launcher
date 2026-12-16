# Omarchy Launcher (Android)

An **Omarchy Quattro + Hyprland**-inspired Android Home Launcher built in **Kotlin + Jetpack Compose**, designed for full-screen gesture navigation on modern Android / Xiaomi HyperOS devices.

## Highlights
- **Single Permanent Waybar**: One stationary, notch-safe Waybar across both Home (`N`, `1`) and open apps (`2`, `3`, ...), with **Transparent** (Omarchy Quattro default) and **Solid** background modes.
- **Real Omarchy `colors.toml` Theme Engine & Wallpapers**: 11 authentic Omarchy themes + 29 curated wallpapers with continuous edge-to-edge parallax.
- **Dynamic Hyprland App Workspaces**: Opening apps creates live numbered workspaces (`2`, `3`, ...) framed by your active Omarchy wallpaper (`gaps_out`) + accent border, with outer-edge `‹` / `›` arrows and live sync with Android Recents.
- **Walker Universal Search & Quattro Fuzzy Menu**: Launch native apps, Mobile Web Apps, math (`=`), web search (`?`), commands (`>`), themes, and settings from one keyboard-first overlay.
- **Omarchy Panels & Hidden Widgets**: Quattro Clock/Calendar (with Alarms & Timers), Multi-City World Weather (Open-Meteo), Omarchy Notification & Now Playing Media Center, RSS/Atom Feeds (`N`), and on-demand Widgets Drawer (`btop`, Scratchpad, Reminders, Weather, Media).
- **Omarchy Quattro Command Dock**: Fixed-width, infinite-looping paged bottom dock (long-press any app or the Menu button to customize).

## Installing on Your Phone (Xiaomi HyperOS / Android)
1. Download the latest `omarchy-launcher-*.apk` from **GitHub Releases** on your phone and install it (allow *Install unknown apps* when prompted).
2. Set **Omarchy Launcher** as your **Default Home App** (*Settings → Apps → Default apps → Home app*).
3. Open **`[>_] Omarchy Menu → Setup`** (or Android Settings) and enable:
   - **Accessibility → Omarchy Edge Gestures** (powers the permanent Waybar, Hyprland app borders, outer side arrows, and bottom gesture pill).
   - **Notification Access → Omarchy Notifications** (powers the Waybar bell badge, Notification Center, and Now Playing media controls).
4. *(Optional HyperOS / Android 14 polish via ADB)*:
   ```bash
   # Instant Hyprland-style workspace cuts (eliminates Android 14's forced cross-task slide)
   adb shell settings put global transition_animation_scale 0

   # Force-hide 3-button nav bar on Xiaomi HyperOS when using a 3rd-party launcher
   adb shell settings put global force_fsg_nav_bar 1
   adb shell settings put global hide_gesture_line 1
   ```

## Building from Source
```bash
JAVA_HOME=/path/to/jdk-17 ./gradlew assembleDebug
```
The APK is output to `app/build/outputs/apk/debug/app-debug.apk`.
