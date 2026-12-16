package android.hardware.display;

/** Minimal AOSP stub matching android.hardware.display.IVirtualDisplayCallback. */
oneway interface IVirtualDisplayCallback {
    void onPaused();
    void onResumed();
    void onStopped();
}
