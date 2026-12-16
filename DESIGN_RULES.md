# Omarchy Launcher — Design & Motion Rules

All future UI components, overlays, and workspace transitions MUST follow these unified rules so the launcher feels cohesive across both the Home Desktop and Open Apps.

## 1. Unified Overlay Motion (`OmarchyOverlayMotion`)
- **Single animation wrapper**: Every floating overlay (`OmarchyMenu`, `WalkerOverlay`, `ClockCalendarPopup`, `WeatherPanel`, `NotificationsPanel`, `WidgetsDrawer`, `WindowSwitcherOverlay`, `DockEditorModal`) MUST use `OmarchyOverlayMotion` from `com.omarchy.launcher.ui.OmarchyMotion`.
- **Enter**: `fadeIn(170ms, FastOutSlowInEasing)` + `slideInVertically(190ms, FastOutSlowInEasing) { -it / 16 }`
- **Exit**: `fadeOut(140ms, FastOutLinearInEasing)` + `slideOutVertically(140ms, FastOutLinearInEasing) { -it / 18 }`
- **Floating Over Open Apps (`OmarchyOverlayActivity`)**:
  - Always disable Android's default window transition (`windowAnimationStyle = @null`, `overridePendingTransition(0, 0)`).
  - Always play the full 140ms exit animation (`visible = false; delay(145ms); finish()`) before closing the Activity so overlays never snap-vanish differently from Home.

## 2. Unified Workspace ↔ App Transitions
- Switching between Home workspaces (`N`, `1`) uses the smooth Compose `HorizontalPager`.
- Switching across Home ↔ Dynamic App Workspaces (`2`, `3`, ...) uses a single, direct `130ms` Hyprland `fade` transition (`omarchy_ws_fade_in` / `omarchy_ws_fade_out`) with zero intermediate curtain screen and zero directional conflict with Android's cross-task shell transitions.

## 3. Single Permanent Waybar Architecture
- **One Waybar across the entire OS**: When `OmarchyGestureService` is active, `PersistentWaybarView` (`TYPE_ACCESSIBILITY_OVERLAY`) is the **single permanent Waybar** rendered across BOTH the Home Desktop (`N`, `1`) and all open third-party apps (`2`, `3`, ...). It never hides, swaps, or redraws into a different bar during workspace/app transitions (only hiding when Android System Overview/Recents is open).
- **No Duplicate Bar on Home**: `LauncherScreen` renders a `38.dp` top `Spacer` whenever `isGestureServiceActive == true`, keeping the Compose `OmarchyTopBar` strictly as a fallback when Accessibility is disabled.
- **Notch-Safe Layout**: Left zone holds `>_` + scrollable workspace strip (`‹ • 1 2 ›`) + sticky `⊞` (Widgets) and `◈` (Notifications with unread badge) pinned right beside the camera punch-hole; right zone holds `-4°` (Weather), `HH:mm` (Clock/Calendar), and `100%` (Battery).
- **Unified Overlay Clearance**: All floating panels use `56.dp` top clearance and shared `StateFlow` caches (`WeatherRepository.cachedWeather`, `WorkspaceSessionManager.openWorkspaces`, `OmarchyNotificationService.notifications`).

## 4. Non-Interfering Gesture Map
- **Side-Edge `BACK` Zones**: Active **only inside open third-party apps** (`14dp` slim, lower-middle `42%` height, `84dp` above bottom). Completely disabled (`View.GONE`) on Home (`N`, `1`) so horizontal workspace swiping is never hijacked.
- **Bottom Gesture Pill (`14dp`)**:
  - **Swipe Left / Right** → Smoothly cycles workspaces across the full rail (`N ↔ 1 ↔ 2 ↔ 3...`).
  - **Swipe Up (Center)** → Returns smoothly to Home (`1`).
  - **Swipe Up & Hold (Center)** → Opens **Tabs / Active Windows Switcher**.
  - **Swipe Up (Left Corner)** → **Walker Search**; **Swipe Up (Right Corner)** → **Omarchy Menu**.
- **Top Waybar & Home Desktop Pull-Down (HyperOS Split)**:
  - **Swipe Down (Left / Center)** → **Omarchy Notifications & Media Center**.
  - **Swipe Down (Right Third)** → **Android Quick Settings / System Shade**.
  - **Home Desktop (`1`) Vertical Swipes** are scoped strictly to page `1` with all overlays closed so scrolling Feeds (`N`) never triggers Walker or Notifications.
