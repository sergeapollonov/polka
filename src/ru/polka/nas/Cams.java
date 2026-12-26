package ru.polka.nas;

import java.io.*;
import java.net.*;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.regex.*;
import org.json.*;

/** Cameras of Surveillance Station. No Android classes here, so it can be tested on a plain JVM. The keys that open a stream stay in this class: the page never sees them. */
final class Cams {
    static final String CAM = "SYNO.SurveillanceStation.Camera", PTZ = "SYNO.SurveillanceStation.PTZ", REC = "SYNO.SurveillanceStation.Recording";
    private static final int BIG = 8 << 20;

    // ---- the list

    static JSONArray list(Syno s) throws IOException, JSONException {
        if (!s.has(CAM)) throw new Syno.ApiError(102, CAM);
        JSONArray l = s.data(CAM, 9, "List", new JSONObject().put("offset", 0).put("limit", -1).put("basic", true).put("streamInfo", true).put("blPrivilege", true).put("privCamType", 1), false).optJSONArray("cameras"), out = new JSONArray();
        for (int i = 0; l != null && i < l.length(); i++) { JSONObject c = l.optJSONObject(i); if (c == null) continue; int id = c.optInt("id", c.optInt("cameraId", -1)); if (id < 0) continue;
            String n = c.optString("newName").trim(); if (n.length() == 0) n = c.optString("name").trim(); if (n.length() == 0) n = "Камера " + id;
            // Before version 9 of this API a camera is described by "enabled", since then by a status where 1 is "normal".
            int st = c.has("enabled") || c.has("camStatus") ? c.optBoolean("enabled", true) ? 1 : 7 : c.optInt("status", 1);
            out.put(new JSONObject().put("id", id).put("name", n).put("st", st).put("model", (c.optString("vendor") + " " + c.optString("model")).trim())); }
        return out;
    }
    /** What this camera can do. A camera that says nothing about it cannot. */
    static JSONObject can(Syno s, int cam) throws IOException, JSONException {
        JSONObject o = new JSONObject().put("move", false).put("zoom", false).put("spots", new JSONArray()), c;
        try { c = s.data(CAM, 9, "GetCapabilityByCamId", new JSONObject().put("cameraId", cam), false); } catch (Syno.ApiError e) { return o; }
        if (!s.has(PTZ)) return o; o.put("move", c.optInt("ptzPan") > 0 || c.optInt("ptzTilt") > 0).put("zoom", c.optInt("ptzZoom") > 0);
        if (c.optInt("ptzPresetNumber") > 0) try { JSONArray l = s.data(PTZ, 3, "ListPreset", new JSONObject().put("cameraId", cam).put("offset", 0).put("limit", 100), false).optJSONArray("presets"), r = new JSONArray(); for (int i = 0; l != null && i < l.length(); i++) { JSONObject x = l.optJSONObject(i); if (x != null && x.optInt("id", -1) >= 0) r.put(new JSONObject().put("id", x.optInt("id")).put("name", x.optString("name"))); } o.put("spots", r); } catch (Syno.ApiError e) { }
        return o;
    }

    // ---- turning

    private static final Set<String> WAYS = new HashSet<String>(Arrays.asList("up", "down", "left", "right")); static long LONGEST = 10000, AGAIN = 1500; private static int turns;
    /** What still has to be stopped: camera and axis, and the number of the start. */
    private static final Map<String, Integer> turning = new HashMap<String, Integer>();
    /** on: starts to move or stops. The stop is also sent by itself after ten seconds, and one that did not get through is sent again: should the phone lose the network under a finger, the camera must not turn for ever. */
    static void move(final Syno s, final int cam, final String way, boolean on) throws IOException, JSONException {
        boolean zoom = way.equals("in") || way.equals("out"); if (!zoom && !WAYS.contains(way)) throw new IllegalArgumentException("way"); String k = System.identityHashCode(s) + ":" + cam + (zoom ? "z" : "m"); Integer my;
        if (on) { synchronized (turning) { my = ++turns; turning.put(k, my); } halt(s, cam, way, k, my, LONGEST); send(s, cam, way, true); return; } // also if the answer to the start is lost: it may have got through
        synchronized (turning) { my = turning.get(k); }
        try { send(s, cam, way, false); } catch (IOException e) { if (my != null) halt(s, cam, way, k, my, AGAIN); throw e; } done(k, my);
    }
    private static void done(String k, Integer my) { synchronized (turning) { if (my != null && my.equals(turning.get(k))) turning.remove(k); } }
    private static void halt(final Syno s, final int cam, final String way, final String k, final Integer my, final long after) {
        Thread t = new Thread("turn") { public void run() { long rest = after; for (int i = 0; i < 40; i++, rest = AGAIN) { try { Thread.sleep(rest); } catch (InterruptedException e) { return; } synchronized (turning) { if (!my.equals(turning.get(k))) return; } try { send(s, cam, way, false); done(k, my); return; } catch (Exception e) { /* once more */ } } } }; t.setDaemon(true); t.start();
    }
    private static void send(Syno s, int cam, String way, boolean on) throws IOException, JSONException {
        boolean zoom = way.equals("in") || way.equals("out"); JSONObject d = new JSONObject().put("cameraId", cam).put(zoom ? "control" : "direction", way).put("moveType", on ? "Start" : "Stop"); if (!zoom) d.put("speed", 3);
        s.data(PTZ, 3, zoom ? "Zoom" : "Move", d, false);
    }
    static void spot(Syno s, int cam, int id) throws IOException, JSONException { s.data(PTZ, 3, "GoPreset", new JSONObject().put("cameraId", cam).put("presetId", id), false); }

    // ---- recordings

    private static final Pattern STAMP = Pattern.compile("(?<!\\d)(20\\d{6})[-_ T]?(\\d{6})(?!\\d)"), EXACT = Pattern.compile("(?<!\\d)(1[4-9]\\d{8}|2\\d{9})(?!\\d)");
    private static long secs(long t) { return t > 10000000000L ? t / 1000 : t; }
    private static long stamp(JSONObject r, String... names) { for (String n : names) { long t = secs(r.optLong(n, 0)); if (t > 1000000000L) return t; } return 0; }
    /** When a recording began, in seconds. Surveillance Station 9.3 no longer says it, but its files carry the time of the NAS in their names, and often the exact moment too. 0: unknown. */
    static long began(JSONObject r, TimeZone z) {
        long t = stamp(r, "startTime", "start_time", "start", "beginTime"); if (t > 0) return t; String f = r.optString("filePath", r.optString("path")); f = f.substring(f.lastIndexOf('/') + 1);
        Matcher m = STAMP.matcher(f), x = EXACT.matcher(f); long at = 0; if (m.find()) try { SimpleDateFormat d = new SimpleDateFormat("yyyyMMddHHmmss", Locale.ROOT); d.setTimeZone(z); d.setLenient(false); at = d.parse(m.group(1) + m.group(2)).getTime() / 1000; } catch (java.text.ParseException e) { }
        while (x.find()) { long y = Long.parseLong(x.group(1)); if (at == 0 || Math.abs(y - at) < 93600) return y; } return at;
    }
    /** Some versions count in megabytes under the name of bytes. No recording is smaller than a hundred kilobytes. */
    static long size(JSONObject r) { long b = r.optLong("sizeByte", r.optLong("event_size_bytes", r.optLong("eventSize", 0))); return b > 0 && b < 100000 ? b << 20 : b; }
    /** What an entry looks like, for the report: names of the fields and the path with every letter and digit hidden. */
    static String shape(JSONObject r) { List<String> k = new ArrayList<String>(); for (Iterator<String> i = r.keys(); i.hasNext(); ) k.add(i.next()); Collections.sort(k); return k.toString().replaceAll("[\\[\\],]", "") + ", \u0444\u0430\u0439\u043b " + r.optString("filePath").replaceAll("\\p{L}", "a").replaceAll("\\d", "9"); }
    /** Continuous or by hand is one thing, what a camera has noticed is another. */
    static final String NOTICED = "2,3,4,7";
    static JSONObject records(Syno s, int cam, long from, long to, TimeZone z) throws IOException, JSONException {
        JSONObject ask = new JSONObject().put("cameraIds", String.valueOf(cam)).put("fromTime", from).put("toTime", to).put("offset", 0).put("limit", 500), d = s.data(REC, 6, "List", ask, false); JSONArray l = d.optJSONArray("recordings"); if (l == null) l = d.optJSONArray("events"); String shape = "";
        List<JSONObject> r = new ArrayList<JSONObject>(); Map<Integer, JSONObject> more = null; for (int i = 0; l != null && i < l.length(); i++) { JSONObject x = l.optJSONObject(i); if (x == null) continue; int id = x.optInt("id", x.optInt("eventId", -1)); if (id < 0) continue; long at = began(x, z), end = stamp(x, "stopTime", "stop_time", "endTime"); if (shape.length() == 0) shape = shape(x);
            if (at == 0 && more == null) { more = new HashMap<Integer, JSONObject>(); try { JSONObject e = s.data(REC, 5, "List", ask, false); JSONArray q = e.optJSONArray("events"); if (q == null) q = e.optJSONArray("recordings"); for (int n = 0; q != null && n < q.length(); n++) { JSONObject y = q.optJSONObject(n); if (y != null) more.put(y.optInt("id", y.optInt("eventId", -1)), y); if (y != null && n == 0) shape += "; v5 " + shape(y); } } catch (Syno.ApiError e) { shape += "; v5 " + e.code; } } // the version before still told the time
            if (at == 0 && more.containsKey(id)) { JSONObject y = more.get(id); at = began(y, z); end = stamp(y, "stopTime", "stop_time", "endTime"); if (y.has("reason") && !x.has("reason")) x.put("reason", y.get("reason")); }
            String f = x.optString("filePath"), why = x.has("reason") ? "," + NOTICED + "," : ""; int dot = f.lastIndexOf('.');
            r.add(new JSONObject().put("id", id).put("at", at).put("len", at > 0 && end > at ? end - at : 0).put("size", size(x)).put("mount", x.optInt("mountId", 0)).put("saw", why.contains("," + x.optString("reason") + ",")).put("old", dot > 0 && f.substring(dot).equalsIgnoreCase(".avi"))); }
        Collections.sort(r, new Comparator<JSONObject>() { public int compare(JSONObject a, JSONObject b) { long x = a.optLong("at"), y = b.optLong("at"); return x != y ? x < y ? 1 : -1 : b.optInt("id") - a.optInt("id"); } });
        return new JSONObject().put("list", new JSONArray(r)).put("total", Math.max(d.optInt("total", 0), r.size())).put("shape", shape);
    }
    static Map<String, String> play(JSONObject rec) throws JSONException { Map<String, String> p = new LinkedHashMap<String, String>(); p.put("recordingId", String.valueOf(rec.getInt("id"))); p.put("mountId", String.valueOf(rec.optInt("mount"))); return p; }
    /** A picture as it is now, or a recording whole. */
    static void save(Syno s, JSONObject what, OutputStream out, Syno.Progress pr) throws IOException {
        try { if (what.has("cam")) { byte[] b = shot(s, what.getInt("cam"), 0); pr.at(b.length); out.write(b); return; }
            Map<String, String> p = new LinkedHashMap<String, String>(); p.put("id", String.valueOf(what.getInt("id"))); p.put("mountId", String.valueOf(what.optInt("mount"))); s.save(REC, 6, "Download", p, out, pr);
        } catch (JSONException e) { throw new IOException(e); }
    }
    /** How many times a camera noticed something. Fails with an ApiError where the NAS cannot count like that. */
    static int noticed(Syno s, int cam, long from, long to) throws IOException, JSONException {
        return s.data(REC, 4, "CountByCategory", new JSONObject().put("cameraIds", String.valueOf(cam)).put("fromTime", from).put("toTime", to).put("reason", NOTICED).put("limit", 0).put("locked", 0).put("evtSrcType", 0).put("evtSrcId", -1).put("blIncludeSnapshot", false).put("includeAllCam", false).put("timezoneOffset", 0), false).getInt("total");
    }

    // ---- pictures

    /** size: 0 the best, 1 middle, 2 small. */
    static byte[] shot(Syno s, int cam, int size) throws IOException {
        Map<String, String> p = new LinkedHashMap<String, String>(); p.put("id", String.valueOf(cam)); p.put("cameraId", String.valueOf(cam)); p.put("profileType", String.valueOf(size));
        HttpURLConnection c = s.open(CAM, 9, "GetSnapshot", p); try { byte[] b = whole(c.getInputStream()); if (!jpeg(b)) throw new IOException("CAM blind"); return b; } finally { c.disconnect(); }
    }
    static boolean jpeg(byte[] b) { return b.length > 100 && (b[0] & 255) == 0xFF && (b[1] & 255) == 0xD8; }
    private static byte[] whole(InputStream in) throws IOException { ByteArrayOutputStream o = new ByteArrayOutputStream(); byte[] b = new byte[32768]; int n; try { while ((n = in.read(b)) > 0) { o.write(b, 0, n); if (o.size() > BIG) throw new IOException("BIG"); } } finally { in.close(); } return o.toByteArray(); }

    private static JSONObject paths(Syno s, int cam) throws IOException, JSONException {
        Map<String, String> p = new LinkedHashMap<String, String>(); p.put("idList", String.valueOf(cam)); JSONArray l = s.list(CAM, 9, "GetLiveViewPath", p); for (int i = 0; i < l.length(); i++) { JSONObject o = l.optJSONObject(i); if (o != null && o.optInt("id") == cam) return o; } throw new IOException("CAM blind");
    }
    /** The NAS names its own address, often one that is of no use outside. Only the path is taken from it, so the key never goes anywhere but to the NAS we know. */
    static String only(String url) throws IOException {
        String f; try { f = new URL(url.replace("\"", "%22")).getFile(); } catch (MalformedURLException e) { throw new IOException("CAM blind"); }
        if (!url.matches("(?s)https?://.*") || !f.matches("/web(api|man)/[A-Za-z0-9_./]+\\?[A-Za-z0-9_.=&%,:-]+") || f.contains("..")) throw new IOException("CAM blind"); return f;
    }
    private static final Pattern RTSP = Pattern.compile("rtsp://(?:([^/@\\s]+)@)?[^/@\\s]+?(?::(\\d{1,5}))?(/[A-Za-z0-9_.=&?/%-]*)");
    /** The stream with sound. It is not encrypted, so it is given out only for a private address, that is at home or over a VPN. */
    static String loud(Syno s, int cam) throws IOException, JSONException {
        String u = paths(s, cam).optString("rtspPath"), host = s.host(); // the address that has just answered with the right certificate
        InetAddress at = InetAddress.getByName(host); if (s.relayed() || !at.isSiteLocalAddress() && !(shared(at) && tunnel())) throw new IOException("CAM away"); return rtsp(u, host);
    }
    /** 100.64.0.0/10: Tailscale gives out such addresses, but so do mobile operators... */
    static boolean shared(InetAddress a) { byte[] b = a.getAddress(); return b.length == 4 && b[0] == 100 && (b[1] & 0xC0) == 64; }
    /** ...so the phone itself must have one inside a VPN, which encrypts everything. */
    private static boolean tunnel() { try { for (NetworkInterface n : Collections.list(NetworkInterface.getNetworkInterfaces())) if (n.isUp() && n.getName().matches("(tun|wg|tailscale)\\d*")) for (InetAddress a : Collections.list(n.getInetAddresses())) if (shared(a)) return true; } catch (IOException e) { } catch (RuntimeException e) { } return false; }
    static String rtsp(String u, String host) throws IOException { Matcher m = RTSP.matcher(u); if (!m.matches() || m.group(1) != null && !m.group(1).matches("[A-Za-z0-9._~%-]+:[A-Za-z0-9._~%-]+")) throw new IOException("CAM mute"); return "rtsp://" + (m.group(1) == null ? "" : m.group(1) + "@") + host + ":" + (m.group(2) == null ? "554" : m.group(2)) + m.group(3); }

    /** Cuts a stream of pictures (multipart/x-mixed-replace) into pictures. */
    static final class Cut {
        interface Sink { boolean frame(byte[] b) throws IOException; }
        /** Ends when the stream ends or the sink has had enough. */
        static void read(InputStream raw, Sink to) throws IOException {
            BufferedInputStream in = new BufferedInputStream(raw, 65536); byte[] f;
            for (;;) { int len = -1; String l; boolean head = false; while ((l = line(in)) != null) { if (l.length() == 0) { if (head) break; continue; } head = true; if (l.toLowerCase(Locale.ROOT).startsWith("content-length:")) try { len = Integer.parseInt(l.substring(15).trim()); } catch (NumberFormatException e) { len = -1; } }
                if (l == null) return; if (len > BIG) throw new IOException("BIG"); f = len > 0 ? exactly(in, len) : loose(in); if (f == null) return; if (jpeg(f) && !to.frame(f)) return; }
        }
        private static String line(InputStream in) throws IOException { StringBuilder b = new StringBuilder(); int c; while ((c = in.read()) >= 0) { if (c == '\n') { int n = b.length(); if (n > 0 && b.charAt(n - 1) == '\r') b.setLength(n - 1); return b.toString(); } if (b.length() < 1000) b.append((char) c); } return null; }
        private static byte[] exactly(InputStream in, int len) throws IOException { byte[] b = new byte[len]; int at = 0, n; while (at < len) { if ((n = in.read(b, at, len - at)) < 0) return null; at += n; } return b; }
        /** Without a length: from the mark of the beginning to the mark of the end. */
        private static byte[] loose(InputStream in) throws IOException { ByteArrayOutputStream o = new ByteArrayOutputStream(); int p = -1, c; while ((c = in.read()) >= 0) { o.write(c); if (p == 0xFF && c == 0xD9) return o.toByteArray(); if (o.size() > BIG) throw new IOException("BIG"); p = c; } return null; }
    }

    /** One camera as it is now. Runs while the page keeps asking for pictures and ends by itself a few seconds after it has stopped: nothing has to be switched off, whatever happens to the page. */
    static final class Live {
        private static Live now; static long IDLE = 5000;
        final Syno s; final int cam; private volatile long asked = System.currentTimeMillis(); private byte[] frame; private long no, given, got, since = System.currentTimeMillis(); private String how = "wait", bad = ""; private boolean over; private volatile HttpURLConnection c;
        private Live(Syno s, int cam) { this.s = s; this.cam = cam; Thread t = new Thread("live") { public void run() { try { go(); } catch (RuntimeException e) { fail(new IOException("CAM blind")); } finally { halt(); } } }; t.setDaemon(true); t.start(); }
        static byte[] next(Syno s, int cam) throws IOException { Live l; synchronized (Live.class) { if (now == null || now.s != s || now.cam != cam || now.done()) { if (now != null) now.halt(); now = new Live(s, cam); } l = now; } return l.next(); }
        static synchronized JSONObject state(int cam) throws JSONException { return now == null || now.cam != cam ? new JSONObject().put("how", "none") : now.say(); }
        static synchronized void end() { if (now != null) now.halt(); now = null; }
        private synchronized boolean done() { return over; } private boolean wanted() { return !done() && System.currentTimeMillis() - asked < IDLE; }
        private synchronized byte[] next() throws IOException {
            asked = System.currentTimeMillis(); long end = asked + 9000, left; while (no == given && !over && (left = end - System.currentTimeMillis()) > 0) { asked = System.currentTimeMillis(); try { wait(Math.min(left, 1000)); } catch (InterruptedException e) { throw new InterruptedIOException(); } }
            if (no == given) throw new SocketTimeoutException(); given = no; return frame;
        }
        private synchronized JSONObject say() throws JSONException { long t = Math.max(1000, System.currentTimeMillis() - since), r = got * 1000 / t; if (t > 6000) { since = System.currentTimeMillis() - 3000; got = r * 3; } return new JSONObject().put("how", how).put("rate", r).put("bad", bad); }
        private void take(byte[] b, String by) { synchronized (this) { frame = b; no++; got += b.length; how = by; bad = ""; notifyAll(); } }
        private void halt() { synchronized (this) { over = true; notifyAll(); } final HttpURLConnection x = c; c = null; if (x != null) new Thread() { public void run() { x.disconnect(); } }.start(); }
        private void fail(IOException e) { synchronized (this) { bad = Errors.of(e); } }
        private void rest(long ms) { long end = System.currentTimeMillis() + ms; while (wanted() && System.currentTimeMillis() < end) try { Thread.sleep(Math.min(100, ms)); } catch (InterruptedException e) { return; } }
        /** The stream first. Where there is none, one picture after another. Through a relay a stream would be too much, so there only the pictures. */
        private void go() {
            int none = s.relayed() ? 9 : 0; final long[] seen = { 0 };
            while (wanted()) try {
                if (none < 2) { final long had = seen[0]; none++; HttpURLConnection k = s.path(only(paths(s, cam).optString("mjpegHttpPath"))); c = k; if (!wanted()) return; k.setReadTimeout(8000);
                    Cut.read(k.getInputStream(), new Cut.Sink() { public boolean frame(byte[] b) { seen[0]++; take(b, "stream"); return wanted(); } }); if (seen[0] > had) { none = 0; rest(500); } }
                else { long t = System.currentTimeMillis(); byte[] b = shot(s, cam, s.relayed() ? 2 : 1); take(b, "shots"); long spent = System.currentTimeMillis() - t; rest(Math.max(100, (s.relayed() ? 2500 : 700) - spent)); }
            } catch (IOException e) { fail(e); drop(); if (seen[0] > 0) { seen[0] = 0; none = 0; } rest(none < 2 ? 300 : 2000); } catch (JSONException e) { none = 9; } finally { drop(); }
        }
        private void drop() { HttpURLConnection x = c; c = null; if (x != null) x.disconnect(); }
    }
}
