package android.hardware.biometrics;
/** Compile-time outline of an API 28 class; the real one is on the phone, this file is not packed. */
public class BiometricPrompt {
    public static class AuthenticationResult { }
    public abstract static class AuthenticationCallback {
        public void onAuthenticationError(int code, CharSequence text) { }
        public void onAuthenticationSucceeded(AuthenticationResult r) { }
        public void onAuthenticationFailed() { }
    }
    public static class Builder {
        public Builder(android.content.Context c) { }
        public Builder setTitle(CharSequence t) { return this; }
        public Builder setDeviceCredentialAllowed(boolean b) { return this; }
        public Builder setAllowedAuthenticators(int a) { return this; }
        public BiometricPrompt build() { return null; }
    }
    public void authenticate(android.os.CancellationSignal c, java.util.concurrent.Executor e, AuthenticationCallback b) { }
}
