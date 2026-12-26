package ru.polka.nas;

import android.app.*;
import android.content.*;
import android.database.ContentObserver;
import android.net.*;
import android.os.*;

/** "Always in the background": stays alive with a quiet notification and sends pictures as soon as the camera has finished them. */
public class Watcher extends Service {
    private final Handler h = new Handler(Looper.getMainLooper()); private ContentObserver eye; private ConnectivityManager.NetworkCallback net; private static volatile boolean up;
    private final Runnable go = new Runnable() { public void run() { h.removeCallbacks(this); Backup.auto(Watcher.this); h.postDelayed(this, 15 * 60000L); } };
    private void soon(long ms) { h.removeCallbacks(go); h.postDelayed(go, ms); }

    static void keep(Context c) {
        SharedPreferences p = Backup.prefs(c); boolean on = p.getBoolean("on", false) && p.getBoolean("always", false); Intent i = new Intent(c, Watcher.class);
        if (!on) { c.stopService(i); return; } if (up) return;
        try { Context.class.getMethod("startForegroundService", Intent.class).invoke(c, i); } catch (Exception e) { /* not from the background; the jobs go on without it */ }
    }
    @Override public int onStartCommand(Intent i, int f, int id) {
        up = true; PendingIntent open = PendingIntent.getActivity(this, 0, new Intent(this, MainActivity.class).putExtra("tab", "photos"), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        try { startForeground(9, TransferService.builder(this, "watching", "Автозагрузка фото", 1).setSmallIcon(R.drawable.ic_note).setContentTitle("Автозагрузка фото включена").setShowWhen(false).setOngoing(true).setContentIntent(open).build()); } catch (RuntimeException e) { up = false; stopSelf(); return START_NOT_STICKY; } // Android does not allow it now; the jobs go on without it
        SharedPreferences p = Backup.prefs(this); if (!p.getBoolean("on", false) || !p.getBoolean("always", false)) { stopForeground(true); stopSelf(); return START_NOT_STICKY; }
        if (eye == null) {
            eye = new ContentObserver(h) { @Override public void onChange(boolean self) { soon((Marks.REST + 1) * 1000L); } };
            for (Uri u : Backup.MEDIA) getContentResolver().registerContentObserver(u, true, eye);
            net = new ConnectivityManager.NetworkCallback() { @Override public void onAvailable(Network n) { soon(5000); } };
            ((ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE)).registerNetworkCallback(new NetworkRequest.Builder().addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET).build(), net);
            soon(3000);
        }
        return START_STICKY;
    }
    /** The time limit of Android 15 does not concern this app now; if it ever does, the jobs take over. */
    public void onTimeout(int id, int type) { stopForeground(true); stopSelf(); }
    @Override public void onDestroy() { up = false; h.removeCallbacks(go); if (eye != null) { getContentResolver().unregisterContentObserver(eye); ((ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE)).unregisterNetworkCallback(net); eye = null; } super.onDestroy(); }
    @Override public IBinder onBind(Intent i) { return null; }

    /** After a restart of the phone or an update of the app. */
    public static final class Boot extends BroadcastReceiver { @Override public void onReceive(Context c, Intent i) { String a = i.getAction(); if (Intent.ACTION_BOOT_COMPLETED.equals(a) || Intent.ACTION_MY_PACKAGE_REPLACED.equals(a)) { Backup.schedule(c); keep(c); } } }
}
