package ru.polka.nas;

import java.util.*;
import org.json.*;

/** What of the state of the NAS fits into a widget of a given size. Pure Java. */
final class Face {
    static final int MINI = 0, STRIP = 1, BIG = 2;
    /** Sizes in dp. */
    static int kind(int w, int h) { return h < 130 ? w < 140 ? MINI : STRIP : w < 100 ? MINI : BIG; }
    /** How the height of a big one is shared out: the most useful first. */
    static final class Fit { boolean vols, buttons, shots, copy; int rows, cols, lines; }
    static Fit fit(int w, int h, int text, int vols, int disks, boolean shots, boolean copy) {
        Fit f = new Fit(); f.lines = text * 6.6 > w - 28 ? 2 : 1; f.cols = w < 230 ? 4 : w < 420 ? 7 : 10; int left = h - 28 - 20 - 32 - 24 - 16 * f.lines;
        if (vols > 1 && vols <= 4 && left >= vols * 22 - 8) { f.vols = true; left -= vols * 22 - 8; }
        if (w >= 200 && left >= 58) { f.buttons = true; left -= 58; }
        int r = (disks + f.cols - 1) / f.cols; if (disks > 0 && left >= r * 44 + 8) { f.rows = r; left -= r * 44 + 8; }
        if (shots && left >= 21) { f.shots = true; left -= 21; } if (copy && left >= 21) f.copy = true; return f;
    }
    /** "Drive 10" is 10, "M.2 Drive 1" is M1, "Drive 3 (DX517-1)" is 3. */
    static String number(String name, String id) { String n = name.replaceFirst("(?i)m\\.2", "").replaceFirst("^\\D*(\\d+).*$", "$1"); if (!n.matches("\\d+")) n = "?"; return ((name + id).toLowerCase(Locale.ROOT).matches(".*(m\\.2|nvme|nvc).*") ? "M" : "") + n; }
    /** The part of the disk report that widgets show. */
    static JSONObject brief(JSONObject st) throws JSONException {
        JSONArray v = st.optJSONArray("volumes"), d = st.optJSONArray("disks"), vs = new JSONArray(), ds = new JSONArray(); double free = 0, total = 0; int hot = 0; Map<String, String> bad = Health.of(st, 55);
        for (int i = 0; v != null && i < v.length(); i++) { JSONObject x = v.optJSONObject(i), z = x == null ? null : x.optJSONObject("size"); if (z == null) continue; double t = z.optDouble("total", 0), f = t - z.optDouble("used", 0); total += t; free += f; vs.put(new JSONObject().put("n", x.optString("vol_path", x.optString("id")).replaceFirst("^/?volume_?", "Том ")).put("t", t).put("f", f)); }
        for (int i = 0; d != null && i < d.length(); i++) {
            JSONObject x = d.optJSONObject(i); if (x == null) continue; int t = x.optInt("temp"), s = 0; hot = Math.max(hot, t); String id = x.optString("id");
            for (String k : bad.keySet()) if (k.startsWith("disk:" + id + ":") || k.startsWith("smart:" + id + ":")) s = 2; else if (k.equals("hot:" + id) && s == 0) s = 1;
            ds.put(new JSONObject().put("n", number(x.optString("name", id), id)).put("t", t).put("s", s));
        }
        return new JSONObject().put("free", free).put("total", total).put("hot", hot).put("bad", bad.size()).put("first", bad.isEmpty() ? "" : bad.values().iterator().next()).put("vols", vs).put("disks", ds);
    }
    /** "Загрузка на NAS: 3 из 10" is "Загрузка 3 из 10" where there is little room. */
    static String brief(String title) { return title.replaceFirst("( на NAS)?: ", " "); }
    static int used(double total, double free) { return total > 0 ? (int) Math.round((total - free) / total * 100) : 0; }
    static String notes(int n) { int a = n % 10, b = n % 100; return n + (a == 1 && b != 11 ? " замечание" : a >= 2 && a <= 4 && (b < 12 || b > 14) ? " замечания" : " замечаний"); }
}
