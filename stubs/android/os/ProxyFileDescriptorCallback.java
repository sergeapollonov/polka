package android.os;
/** Compile-time outline of an API 26 class; not packed. */
public abstract class ProxyFileDescriptorCallback {
    public long onGetSize() throws android.system.ErrnoException { return 0; }
    public int onRead(long offset, int size, byte[] data) throws android.system.ErrnoException { return 0; }
    public abstract void onRelease();
}
