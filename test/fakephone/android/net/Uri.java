package android.net;
public class Uri { private final String s; private Uri(String s) { this.s = s; } public static Uri parse(String s) { return new Uri(s); } public String toString() { return s; } public Builder buildUpon() { return new Builder(); } public class Builder { public Builder appendQueryParameter(String k, String v) { return this; } public Uri build() { return Uri.this; } } }
