package ru.polka.nas;

import android.content.*;
import android.os.*;
import android.service.quicksettings.*;
import android.widget.Toast;
import java.io.*;
import java.util.*;
import org.json.*;

/** Tiles in the quick settings: wake the NAS, start a backup copy, run a command of one's own. */
public abstract class Shade extends TileService {
    static SharedPreferences prefs(Context c) { return c.getSharedPreferences("shade", MODE_PRIVATE); }
    /** What the tile says. Throws when it has nothing to do yet. */
    abstract String work() throws Exception; boolean guarded() { return true; }
    @Override public void onStartListening() { Tile t = getQsTile(); if (t != null) { t.setState(Tile.STATE_INACTIVE); t.updateTile(); } }
    @Override public void onClick() { if (guarded() && isLocked()) unlockAndRun(new Runnable() { public void run() { go(); } }); else go(); } // the lock screen must not start anything on the NAS
    private void go() {
        final Tile t = getQsTile(); if (t != null) { t.setState(Tile.STATE_ACTIVE); t.updateTile(); } final Context c = getApplicationContext(); final Handler h = new Handler(Looper.getMainLooper());
        new Thread() { public void run() { String s; try { s = work(); } catch (Exception e) { s = say(e); } final String m = s; h.post(new Runnable() { public void run() { Toast.makeText(c, m, Toast.LENGTH_LONG).show(); if (t != null) try { t.setState(Tile.STATE_INACTIVE); t.updateTile(); } catch (RuntimeException e) { } } }); } }.start();
    }
    static String say(Exception e) { String k = Errors.of(e); return k.equals("lan") || k.equals("net") || k.equals("timeout") || k.equals("refused") || k.equals("host") ? "Polka: NAS не отвечает" : "UNSET".equals(e.getMessage()) ? "Выберите действие для этой плитки в Polka: «Настройки», «Плитки в шторке»" : k.startsWith("auth") ? "Polka: войдите в NAS заново" : "Polka: не получилось (" + k + ")"; }

    public static class Wake extends Shade { boolean guarded() { return false; } String work() throws Exception { Store s = new Store(this); JSONObject o = s.find(s.currentId()); JSONArray l = o == null ? null : o.optJSONArray("macs"); if (l == null || l.length() == 0) return "Polka ещё не знает адрес карты NAS. Откройте приложение, пока NAS включён"; List<String> k = new ArrayList<String>(); for (int i = 0; i < l.length(); i++) k.add(l.getString(i)); try { Lan.wake(k); } catch (IOException e) { return "Разбудить NAS можно только из домашней сети"; } return "Сигнал отправлен, NAS загружается несколько минут"; } }
    public static class Copy extends Shade { String work() throws Exception { JSONObject o = new JSONObject(prefs(this).getString("copy", "{}")); if (!o.has("id")) throw new IOException("UNSET"); Syno s = new Store(this).syno(o.getString("nas")); try { s.checkHome(); } catch (IOException e) { } s.data("SYNO.Backup.Task", 1, "backup", new JSONObject().put("task_id", o.get("id")), false); return "Копирование «" + o.optString("name") + "» запущено"; } }
    public static class Command extends Shade { String work() throws Exception { JSONObject o = new JSONObject(prefs(this).getString("cmd", "{}")); if (!o.has("cmd")) throw new IOException("UNSET"); JSONObject r = exec(this, o.getString("nas"), o.optInt("port", 22), o.getString("cmd"), null, 60); if (r.has("need")) return "Сначала подключитесь к терминалу в Polka"; String t = r.optString("out").trim(); return o.optString("name") + ": " + (r.optInt("code") == 0 ? "готово" : r.optInt("code") == -2 ? "ещё выполняется" : "ошибка " + r.optInt("code")) + (t.length() > 0 ? "\n" + (t.length() > 160 ? t.substring(0, 160) + "…" : t) : ""); } }

    /** One command on the NAS over SSH. need: the key of the server has not been confirmed, or the password is not kept. */
    static JSONObject exec(Context c, String nas, int port, String cmd, String trust, int seconds) throws Exception {
        Store store = new Store(c); Syno s = store.syno(nas); try { s.checkHome(); } catch (IOException e) { } if (s.relayed()) throw new IOException("QUICK ssh"); JSONObject o = store.find(nas); String pw = store.password(nas), known = trust != null ? trust : o.optString("sshKey", null); if (known != null && known.length() == 0) known = null; if (pw == null) return new JSONObject().put("need", "pass");
        try { Ssh.Result r = Ssh.run(Ssh.pick(s.hosts(), port, known), port, o.getString("user"), pw, known, cmd, seconds); if (trust != null) store.set(nas, "sshKey", trust); return new JSONObject().put("code", r.code).put("out", r.out).put("cut", r.cut); }
        catch (Ssh.KeyError e) { return new JSONObject().put("need", e.changed ? "changed" : "key").put("fp", e.fp).put("type", e.type); } catch (Ssh.AuthError e) { return new JSONObject().put("need", "pass").put("wrong", true); }
    }
}
