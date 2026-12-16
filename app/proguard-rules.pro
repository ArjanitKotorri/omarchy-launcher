# Omarchy Launcher — Production R8 / ProGuard Rules

# Keep Shizuku Binder API, Provider, and AIDL stubs
-keep class rikka.shizuku.** { *; }
-keep class moe.shizuku.** { *; }
-dontwarn rikka.shizuku.**
-dontwarn moe.shizuku.**

# Keep HiddenApiBypass
-keep class org.lsposed.hiddenapibypass.** { *; }
-dontwarn org.lsposed.hiddenapibypass.**

# Keep our Activities, Services, and Data models referenced by reflection / AndroidManifest
-keep class com.omarchy.launcher.MainActivity { *; }
-keep class com.omarchy.launcher.OmarchyWebActivity { *; }
-keep class com.omarchy.launcher.OmarchyOverlayActivity { *; }
-keep class com.omarchy.launcher.gesture.OmarchyGestureService { *; }
-keep class com.omarchy.launcher.notifications.OmarchyNotificationService { *; }
-keep class com.omarchy.launcher.compositor.** { *; }
-keep class android.hardware.display.IVirtualDisplayCallback** { *; }
-dontwarn android.hardware.display.IDisplayManager**
-dontwarn android.hardware.input.IInputManager**

# Keep Android hidden framework classes accessed via reflection
-dontwarn android.app.IActivityTaskManager
-dontwarn android.app.IActivityTaskManager$Stub
-dontwarn android.app.IActivityManager
-dontwarn android.app.IActivityManager$Stub
-dontwarn android.app.ActivityOptions
-dontwarn android.content.pm.IPackageManager
-dontwarn android.content.pm.IPackageManager$Stub
-dontwarn android.content.pm.ParceledListSlice
-dontwarn android.content.om.IOverlayManager
-dontwarn android.content.om.IOverlayManager$Stub
-dontwarn android.hardware.input.InputManagerGlobal
-dontwarn android.view.IWindowManager
-dontwarn android.view.IWindowManager$Stub
-dontwarn android.os.ServiceManager
-dontwarn android.app.StatusBarManager

# Strip verbose debug logs in production builds
-assumenosideeffects class android.util.Log {
    public static int d(...);
    public static int v(...);
    public static int i(...);
}
