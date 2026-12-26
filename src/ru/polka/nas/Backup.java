package ru.polka.nas;

import android.app.job.*;
import android.content.*;
import android.database.Cursor;
import android.graphics.*;
import android.net.Uri;
import android.net.ConnectivityManager;
import android.os.*;
import android.provider.MediaStore;
import java.io.*;
import java.util.*;
import java.util.concurrent.atomic.*;
import org.json.*;

/** Copies new camera pictures and videos to Synology Photos, oldest first, remembering the last one that made it. */
final class Backup {
    private static final int JOB = 7;
    static final AtomicBoolean running = new AtomicBoolean();
    static volatile boolean stop;
    static volatile int done, total;
    /** For the notification: this run only. */
    static volatile int sentNow, badNow; static volatile long bytes, size; static volatile boolean byUser;
    static volatile String current = "";

    static SharedPreferences prefs(Context c) { return c.getSharedPreferences("backup", Context.MODE_PRIVATE); }
    static boolean allowed(Context c) {
        if (Build.VERSION.SDK_INT >= 33) return c.checkSelfPermission("android.permission.READ_MEDIA_IMAGES") == 0 && c.checkSelfPermission("android.permission.READ_MEDIA_VIDEO") == 0;
        return c.checkSelfPermission("android.permission.READ_EXTERNAL_STORAGE") == 0;
    }
    static JSONObject json(Context c) throws JSONException {
        SharedPreferences p = prefs(c);
        return new JSONObject().put("on", p.getBoolean("on", false)).put("nas", p.getString("nas", "")).put("wifi", p.getBoolean("wifi", true)).put("charge", p.getBoolean("charge", false))
            .put("camera", p.getBoolean("camera", true)).put("last", p.getLong("last", 0)).put("sent", p.getInt("sent", 0)).put("had", p.getInt("had", 0)).put("failed", bad(p).size())
            .put("error", p.getString("error", "")).put("allowed", allowed(c)).put("always", p.getBoolean("always", false)).put("exempt", ((PowerManager) c.getSystemService(Context.POWER_SERVICE)).isIgnoringBatteryOptimizations(c.getPackageName())).put("running", running.get()).put("done", done).put("total", total).put("name", current);
    }
    static void configure(Context c, JSONObject a, String nas) throws JSONException {
        SharedPreferences p = prefs(c); boolean on = a.getBoolean("on"), was = p.getBoolean("on", false);
        SharedPreferences.Editor e = p.edit().putBoolean("on", on).putBoolean("wifi", a.getBoolean("wifi")).putBoolean("charge", a.getBoolean("charge")).putBoolean("camera", a.getBoolean("camera")).putBoolean("always", a.optBoolean("always"));
        if (a.getBoolean("camera") != p.getBoolean("camera", true)) e.putLong("base", p.getLong("mark", 0)); // another choice of folders is for what comes next
        if (on && !was) { long m = a.getBoolean("old") ? 0 : newest(c); e.putLong("mark", m).putLong("base", m).remove("seen"); e.putString("nas", nas).putInt("sent", 0).putInt("had", 0).remove("bad").putLong("since", 0).putLong("added", 0).putString("version", MediaStore.getVersion(c)).putString("error", ""); }
        e.commit();
        if (!on) stop = true; schedule(c); Watcher.keep(c);
    }
    static final int FRESH = 13; static final Uri[] MEDIA = { Uri.parse("content://media/external/images/media"), Uri.parse("content://media/external/video/media") };
    private static JobInfo.Builder job(Context c, int id) { SharedPreferences p = prefs(c); return new JobInfo.Builder(id, new ComponentName(c, BackupJob.class)).setRequiredNetworkType(p.getBoolean("wifi", true) ? JobInfo.NETWORK_TYPE_UNMETERED : JobInfo.NETWORK_TYPE_ANY).setRequiresCharging(p.getBoolean("charge", false)); }
    /** Sets the jobs that are missing or set for other conditions. The one that waits for new pictures does not survive a restart of the phone. */
    static synchronized void schedule(Context c) {
        JobScheduler js = (JobScheduler) c.getSystemService(Context.JOB_SCHEDULER_SERVICE); if (!prefs(c).getBoolean("on", false)) { js.cancel(JOB); js.cancel(FRESH); return; }
        JobInfo want = job(c, JOB).setPeriodic(15 * 60000L).setPersisted(true).build(); boolean a = false, b = false;
        for (JobInfo o : js.getAllPendingJobs()) { boolean same = o.getNetworkType() == want.getNetworkType() && o.isRequireCharging() == want.isRequireCharging(); if (o.getId() == JOB) a = same && o.getIntervalMillis() == want.getIntervalMillis(); if (o.getId() == FRESH) b = same; }
        if (!a) js.schedule(want); if (!b) fresh(c);
    }
    static synchronized boolean fresh(Context c) {
        if (!prefs(c).getBoolean("on", false)) return false;
        try { // API 24
            JobInfo.Builder b = job(c, FRESH); Class<?> t = Class.forName("android.app.job.JobInfo$TriggerContentUri"), k = JobInfo.Builder.class;
            for (Uri u : MEDIA) k.getMethod("addTriggerContentUri", t).invoke(b, t.getConstructor(Uri.class, int.class).newInstance(u, 1));
            k.getMethod("setTriggerContentUpdateDelay", long.class).invoke(b, Marks.REST * 1000L); k.getMethod("setTriggerContentMaxDelay", long.class).invoke(b, 60000L);
            return ((JobScheduler) c.getSystemService(Context.JOB_SCHEDULER_SERVICE)).schedule(b.build()) == JobScheduler.RESULT_SUCCESS;
        } catch (Exception e) { return false; }
    }

    /** The picture on its way, for the notification. When they go quickly, not every one is read. */
    static volatile Bitmap art; private static long artAt;
    private static void picture(Context c, long id, boolean video) { long t = SystemClock.elapsedRealtime(); if (t - artAt < 1500) return; artAt = t; try { byte[] b = Pics.phone(c, id, video, 256); art = BitmapFactory.decodeByteArray(b, 0, b.length); } catch (Exception e) { art = null; } }

    // ---- one run at a time, whoever asks

    private static final AtomicBoolean loop = new AtomicBoolean(); private static volatile boolean asked, later; static volatile Object owner; static volatile boolean hand;
    /** After "Stop" nothing starts by itself for an hour. */
    static volatile long quiet;
    static void halt() { byUser = stop = true; quiet = SystemClock.elapsedRealtime() + 3600000L; }
    /** Sends what is new, and again if something came meanwhile or a picture was not finished yet. False if it has to be tried again. */
    static boolean work(Context c, boolean byHand, Object who) {
        if (byHand) quiet = 0; else if (SystemClock.elapsedRealtime() < quiet) return true;
        if (!loop.compareAndSet(false, true)) { asked = true; return true; }
        PowerManager.WakeLock lock = ((PowerManager) c.getSystemService(Context.POWER_SERVICE)).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "polka:backup"); lock.acquire(3600 * 1000L); owner = who; hand = byHand; stop = false; boolean ok;
        try {
            for (int i = 0; ; i++) { asked = later = false; ok = run(c, byHand); if (!ok || stop || !asked && !later || i > 200) break; for (int w = 0; later && w < Marks.REST * 5 + 5 && !stop; w++) Thread.sleep(200); }
        } catch (InterruptedException e) { ok = false; }
        finally { owner = null; loop.set(false); if (lock.isHeld()) lock.release(); }
        return ok;
    }
    /** Called when something may have changed; costs one question to the phone if nothing has. */
    static void auto(final Context c) {
        if (!prefs(c).getBoolean("on", false)) return;
        new Thread() { public void run() { if (!allowed(c) || !fits(c)) return; Cursor q = null; try { renumbered(c); q = c.getContentResolver().query(FILES, new String[] { "_id" }, where(c, false), null, null); if (q == null || q.getCount() == 0) return; } catch (RuntimeException e) { return; } finally { if (q != null) q.close(); } work(c, false, null); } }.start();
    }
    private static final Uri FILES = Uri.parse("content://media/external/file");
    private static String where(Context c, boolean again) {
        SharedPreferences p = prefs(c); StringBuilder ids = new StringBuilder("-1");
        if (again) for (String s : bad(p)) ids.append(',').append(Long.parseLong(s));
        return "media_type IN (1,3) AND (_id IN (" + ids + ") OR (" + Marks.where(p.getLong("base", p.getLong("mark", 0)), p.getLong("mark", 0), seen(p)) + " AND date_added>=" + p.getLong("since", 0) + (p.getBoolean("camera", true) ? " AND relative_path LIKE 'DCIM/%'" : "") + "))";
    }
    private static Set<String> seen(SharedPreferences p) { return p.getStringSet("seen", new TreeSet<String>()); }
    /** Files that could not be sent; they are tried again on "Upload now". */
    private static Set<String> bad(SharedPreferences p) { return new TreeSet<String>(p.getStringSet("bad", new TreeSet<String>())); }
    /** Android may rebuild its media list and number everything anew; then the date decides what is new. */
    private static void renumbered(Context c) {
        SharedPreferences p = prefs(c); String v = MediaStore.getVersion(c);
        if (!v.equals(p.getString("version", v))) p.edit().putLong("mark", 0).putLong("base", 0).remove("seen").putLong("since", bad(p).isEmpty() ? p.getLong("added", 0) : Math.min(p.getLong("added", 0), p.getLong("badSince", 0))).remove("bad").remove("badSince").putString("version", v).commit();
        else if (!p.contains("version")) p.edit().putString("version", v).commit();
    }
    /** The conditions the person chose, for runs that they did not start by hand. */
    private static boolean fits(Context c) {
        SharedPreferences p = prefs(c);
        if (p.getBoolean("wifi", true) && ((ConnectivityManager) c.getSystemService(Context.CONNECTIVITY_SERVICE)).isActiveNetworkMetered()) return false;
        return !p.getBoolean("charge", false) || ((BatteryManager) c.getSystemService(Context.BATTERY_SERVICE)).isCharging();
    }
    private static long newest(Context c) {
        Cursor q = c.getContentResolver().query(FILES, new String[] { "_id" }, null, null, "_id DESC");
        try { return q != null && q.moveToFirst() ? q.getLong(0) : 0; } finally { if (q != null) q.close(); }
    }
    static void inApp(final Context c, final boolean byHand) {
        if (!byHand && !fits(c)) return; // the scheduled job will do it when the conditions are met
        TransferService.start(c);
        new Thread() { public void run() { work(c, byHand, null); } }.start();
    }

    /** Returns true if there is nothing left to do for now. */
    private static boolean run(Context c, boolean byHand) {
        SharedPreferences p = prefs(c);
        if (!p.getBoolean("on", false) || !running.compareAndSet(false, true)) return true;
        Transfers.load(c); done = total = sentNow = badNow = 0; bytes = size = 0; byUser = false; boolean ok = false; String error = "";
        Cursor q = null;
        try {
            if (!allowed(c)) throw new IOException("PERMISSION");
            renumbered(c); final boolean again = byHand || !bad(p).isEmpty() && Math.abs(System.currentTimeMillis() - p.getLong("badAt", 0)) > 86400000L; if (again) p.edit().putLong("badAt", System.currentTimeMillis()).commit(); // the failed ones get another try once a day
            q = c.getContentResolver().query(FILES, new String[] { "_id", "_display_name", "_size", "date_modified", "media_type", "date_added" }, where(c, again), null, "_id ASC");
            if (!p.contains("base")) p.edit().putLong("base", p.getLong("mark", 0)).commit(); // from a version that did not look back
            final long now = System.currentTimeMillis() / 1000; int n = 0; long sum = 0; while (q != null && q.moveToNext()) if (Marks.ready(q.getLong(3), now)) { n++; sum += Math.max(0, q.getLong(2)); } else later = true; total = n; if (q != null) q.moveToPosition(-1); size = sum; long before = 0; Transfers.ping(true); if (n == 0) return ok = true; // the NAS need not be woken
            TransferService.start(c); // kept alive by the service if Android lets it start now
            Syno s = new Store(c).syno(p.getString("nas", ""));
            try { s.checkHome(); } catch (IOException e) { /* not at home */ }
            while (q != null && q.moveToNext()) {
                if (stop) break;
                if (!byHand && !fits(c)) { error = "paused"; break; } // for example Wi-Fi was lost half way
                if (!Marks.ready(q.getLong(3), now)) continue;
                long id = q.getLong(0); current = String.valueOf(q.getString(1)); String key;
                picture(c, id, q.getInt(4) == 3);
                try { key = send(c, s, id, current, q.getLong(2), q.getLong(3) * 1000, q.getInt(4) == 3) ? "sent" : "had"; }
                catch (FileNotFoundException e) { if (!allowed(c)) throw new IOException("PERMISSION"); key = there(c, id) ? "bad" : null; } // null: deleted meanwhile
                catch (Syno.ApiError e) {
                    // A fault of one file must not hold up the rest; a fault of the NAS or the account must.
                    if (e.api.equals("SYNO.API.Auth") || (e.code >= 102 && e.code <= 107) || e.code == 119 || e.code == 150 || e.code == 402 || e.code == 415 || e.code == 416) throw e;
                    key = "bad";
                } catch (IOException e) {
                    if (stop || readable(c, id, q.getInt(4) == 3)) throw e; // the network, not the file
                    key = "bad";
                }
                Set<String> bad = bad(p); if ("bad".equals(key)) { bad.add(String.valueOf(id)); p.edit().putLong("badSince", Math.min(q.getLong(5), p.getLong("badSince", Long.MAX_VALUE))).commit(); } else bad.remove(String.valueOf(id));
                SharedPreferences.Editor e = p.edit().putStringSet("bad", bad).putLong("mark", Math.max(id, p.getLong("mark", 0))).putStringSet("seen", Marks.add(seen(p), id, p.getLong("base", 0), Math.max(id, p.getLong("mark", 0)))).putLong("added", Math.max(q.getLong(5), p.getLong("added", 0)));
                if ("sent".equals(key) || "had".equals(key)) e.putInt(key, p.getInt(key, 0) + 1);
                e.apply();
                done++; if ("sent".equals(key)) sentNow++; if ("bad".equals(key)) badNow++; before += Math.max(0, q.getLong(2)); bytes = before; Transfers.ping(false);
            }
            ok = !stop && error.length() == 0;
        } catch (Exception e) { if (!stop) error = "PERMISSION".equals(e.getMessage()) ? "permission" : Errors.of(e); }
        finally {
            if (q != null) q.close();
            SharedPreferences.Editor e = p.edit().putString("error", error); if (ok) e.putLong("last", System.currentTimeMillis()); e.apply();
            current = ""; art = null; artAt = 0; running.set(false); Transfers.ping(true);
        }
        return ok;
    }
    /** Whether the gallery still has the picture. When it cannot say, it has. */
    private static boolean there(Context c, long id) { Cursor q = null; try { q = c.getContentResolver().query(FILES, new String[] { "_id" }, "_id=" + id, null, null); return q == null || q.getCount() > 0; } catch (RuntimeException e) { return true; } finally { if (q != null) q.close(); } }
    private static boolean readable(Context c, long id, boolean video) {
        try {
            InputStream i = c.getContentResolver().openInputStream(ContentUris.withAppendedId(Uri.parse("content://media/external/" + (video ? "video" : "images") + "/media"), id));
            try { byte[] b = new byte[65536]; while (i.read(b) > 0) { } return true; } finally { i.close(); }
        } catch (Exception e) { return false; }
    }
    private static boolean send(final Context c, Syno s, long id, String name, long size, long mtime, boolean video) throws IOException {
        final long from = bytes, size0 = size; final Uri u = ContentUris.withAppendedId(Uri.parse("content://media/external/" + (video ? "video" : "images") + "/media"), id);
        // Without this Android removes the place where the picture was taken.
        final boolean geo = c.checkSelfPermission("android.permission.ACCESS_MEDIA_LOCATION") == 0;
        Syno.Source src = new Syno.Source() { public InputStream open() throws IOException {
            InputStream i = null;
            if (geo) try { i = c.getContentResolver().openInputStream(u.buildUpon().appendQueryParameter("requireOriginal", "1").build()); } catch (RuntimeException e) { }
            if (i == null) try { i = c.getContentResolver().openInputStream(u); } catch (SecurityException e) { throw new FileNotFoundException(); }
            if (i == null) throw new FileNotFoundException();
            return i;
        } };
        Syno.Progress pr = new Syno.Progress() { long was; public void at(long d) throws IOException { if (stop) throw new Syno.Halt(); Throttle.take(d - was, s.atHome()); was = d; bytes = from + Math.min(d, Math.max(0, size0)); } };
        try { return s.backupPhoto("SYNO.Foto", name, size, mtime, src, pr); }
        catch (Syno.SizeError e) {
            final File t = Transfers.spool(c, src, pr);
            try { return s.backupPhoto("SYNO.Foto", name, t.length(), mtime, new Syno.Source() { public InputStream open() throws IOException { return new FileInputStream(t); } }, pr); }
            finally { t.delete(); }
        }
    }
}
