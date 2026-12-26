package android.content; import java.io.File;
public class Context { public static final int MODE_PRIVATE=0; final File d; final SharedPreferences p=new SharedPreferences(); public Context(File d){this.d=d;} public File getFilesDir(){return d;} public File getCacheDir(){return d;} public SharedPreferences getSharedPreferences(String n,int m){return p;} }
