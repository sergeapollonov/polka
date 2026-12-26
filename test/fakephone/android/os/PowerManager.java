package android.os;
public class PowerManager { public static final int PARTIAL_WAKE_LOCK = 1; public boolean isIgnoringBatteryOptimizations(String p) { return true; } public WakeLock newWakeLock(int f, String n) { return new WakeLock(); } public static class WakeLock { public void acquire(long t) { } public boolean isHeld() { return false; } public void release() { } } }
