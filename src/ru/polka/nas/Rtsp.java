package ru.polka.nas;

import java.io.*;
import java.net.*;
import java.security.MessageDigest;
import java.util.*;
import java.util.regex.*;

/** Takes the sound, and nothing but the sound, from the stream of a camera. Everything goes through one TCP connection. No Android classes here. */
final class Rtsp implements Closeable {
    /** What the camera sends: pcmu, pcma, l16 or aac (with its setup); rate and channels. */
    static final class Kind { String name = ""; int type = -1, rate = 8000, ch = 1, size = 13, index = 3; byte[] setup; }
    interface Sink { boolean sound(Kind k, byte[] b, int off, int len) throws IOException; }
    private final Socket s = new Socket(); private final InputStream in; private final OutputStream out; private final String url, user, pass; private String realm, nonce, session; private boolean basic, qop; private int no; private String base, control; final Kind kind = new Kind();
    private Map<String, String> head = new HashMap<String, String>(); private String body = "";

    /** url: rtsp://user:key@host:port/path, as Cams.rtsp makes it. */
    Rtsp(String u) throws IOException {
        Matcher m = Pattern.compile("rtsp://(?:([^:@/]+):([^@/]+)@)?([^:/]+):(\\d+)(/.*)").matcher(u); if (!m.matches()) throw new IOException("CAM mute"); user = m.group(1); pass = m.group(2); url = "rtsp://" + m.group(3) + ":" + m.group(4) + m.group(5); boolean ok = false;
        try { try { s.connect(new InetSocketAddress(m.group(3), Integer.parseInt(m.group(4))), 5000); } catch (IOException e) { throw new IOException("CAM port"); }
            s.setSoTimeout(10000); s.setTcpNoDelay(true); in = new BufferedInputStream(s.getInputStream(), 32768); out = s.getOutputStream(); open(); ok = true; } finally { if (!ok) close(); }
    }
    private void open() throws IOException {
        int r = ask("DESCRIBE", url, "Accept: application/sdp\r\n"); if (r == 401) throw new IOException("CAM key"); if (r == 404) throw new IOException("CAM mute"); if (r != 200) throw new IOException("CAM rtsp" + r);
        base = head.containsKey("content-base") ? head.get("content-base") : url; read(body, kind); if (kind.type < 0) throw new IOException("CAM silent"); if (!kind.name.matches("pcmu|pcma|l16|aac")) throw new IOException("CAM codec " + kind.name.replaceAll("[^A-Za-z0-9.-]", ""));
        String to = control.matches("(?i)rtsps?://.*") ? control : control.equals("*") || control.length() == 0 ? base : base + (base.endsWith("/") ? "" : "/") + control;
        r = ask("SETUP", to, "Transport: RTP/AVP/TCP;unicast;interleaved=0-1\r\n"); if (r != 200) throw new IOException("CAM rtsp" + r); session = String.valueOf(head.get("session")).split(";")[0].trim();
        r = ask("PLAY", base, "Range: npt=0.000-\r\n"); if (r != 200) throw new IOException("CAM rtsp" + r);
    }
    /** The part of the description that is about sound. */
    private void read(String sdp, Kind k) { control = parse(sdp, k); }
    static String parse(String sdp, Kind k) {
        String control = ""; boolean on = false; for (String l : sdp.split("\r?\n")) { l = l.trim(); if (l.startsWith("m=")) { if (on) break; on = l.startsWith("m=audio"); if (on) { String[] p = l.split("\\s+"); try { k.type = Integer.parseInt(p[3]); } catch (RuntimeException e) { k.type = -1; return ""; } k.name = k.type == 0 ? "pcmu" : k.type == 8 ? "pcma" : k.type == 14 ? "mp2" : ""; } continue; } if (!on) continue;
            if (l.startsWith("a=control:")) control = l.substring(10).trim();
            Matcher m = Pattern.compile("a=rtpmap:(\\d+)\\s+([^/\\s]+)/(\\d+)(?:/(\\d+))?.*").matcher(l); if (m.matches() && Integer.parseInt(m.group(1)) == k.type) { String n = m.group(2).toLowerCase(Locale.ROOT); k.name = n.equals("mpeg4-generic") ? "aac" : n; k.rate = Math.max(1000, Math.min(192000, Integer.parseInt(m.group(3)))); k.ch = m.group(4) == null ? 1 : Math.max(1, Math.min(2, Integer.parseInt(m.group(4)))); }
            if (l.startsWith("a=fmtp:")) for (String f : l.substring(l.indexOf(' ') + 1).split(";")) { String[] p = f.trim().split("=", 2); if (p.length < 2) continue; String n = p[0].trim().toLowerCase(Locale.ROOT), v = p[1].trim(); if (n.equals("config") && v.matches("([0-9A-Fa-f]{2}){2,32}")) { k.setup = new byte[v.length() / 2]; for (int i = 0; i < k.setup.length; i++) k.setup[i] = (byte) Integer.parseInt(v.substring(i * 2, i * 2 + 2), 16); } else if (n.equals("sizelength") && v.matches("\\d{1,2}")) k.size = Integer.parseInt(v); else if (n.equals("indexlength") && v.matches("\\d{1,2}")) k.index = Integer.parseInt(v); } }
        return control;
    }
    private int ask(String what, String to, String more) throws IOException { int r = once(what, to, more); if (r == 401 && user != null && learn(head.get("www-authenticate"))) r = once(what, to, more); return r; }
    private boolean learn(String a) { if (a == null) return false; basic = a.toLowerCase(Locale.ROOT).startsWith("basic"); realm = pick(a, "realm"); nonce = pick(a, "nonce"); qop = a.toLowerCase(Locale.ROOT).contains("qop="); return basic || realm != null && nonce != null; }
    private static String pick(String a, String k) { Matcher m = Pattern.compile("(?i)" + k + "=\"([^\"]*)\"").matcher(a); return m.find() ? m.group(1) : null; }
    static String md5(String t) throws IOException { try { StringBuilder b = new StringBuilder(); for (byte x : MessageDigest.getInstance("MD5").digest(t.getBytes("UTF-8"))) b.append(String.format(Locale.ROOT, "%02x", x & 255)); return b.toString(); } catch (java.security.NoSuchAlgorithmException e) { throw new IOException(e); } }
    private String auth(String what, String to) throws IOException {
        if (basic) return "Authorization: Basic " + base64((user + ":" + pass).getBytes("UTF-8")) + "\r\n"; if (nonce == null) return "";
        String a = md5(user + ":" + realm + ":" + pass), b = md5(what + ":" + to), q = ""; if (qop) q = ", qop=auth, nc=00000001, cnonce=\"polka\"";
        return "Authorization: Digest username=\"" + user + "\", realm=\"" + realm + "\", nonce=\"" + nonce + "\", uri=\"" + to + "\", response=\"" + md5(a + ":" + nonce + ":" + (qop ? "00000001:polka:auth:" : "") + b) + "\"" + q + "\r\n";
    }
    static String base64(byte[] d) { String A = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"; StringBuilder o = new StringBuilder(); for (int i = 0; i < d.length; i += 3) { int v = (d[i] & 255) << 16 | (i + 1 < d.length ? (d[i + 1] & 255) << 8 : 0) | (i + 2 < d.length ? d[i + 2] & 255 : 0); o.append(A.charAt(v >> 18)).append(A.charAt(v >> 12 & 63)).append(i + 1 < d.length ? A.charAt(v >> 6 & 63) : '=').append(i + 2 < d.length ? A.charAt(v & 63) : '='); } return o.toString(); }
    private void send(String what, String to, String more) throws IOException { if (to.matches("(?s).*[\\r\\n ].*")) throw new IOException("CAM mute"); out.write((what + " " + to + " RTSP/1.0\r\nCSeq: " + ++no + "\r\nUser-Agent: Polka\r\n" + (session == null ? "" : "Session: " + session + "\r\n") + auth(what, to) + more + "\r\n").getBytes("UTF-8")); out.flush(); }
    private int once(String what, String to, String more) throws IOException { send(what, to, more); for (;;) { int c = in.read(); if (c < 0) throw new IOException("CAM drop"); if (c == '$') { skip(); continue; } if (c == '\r' || c == '\n') continue; return answer(c); } }
    private void skip() throws IOException { in.read(); byte[] b = new byte[two()]; full(b); }
    private int two() throws IOException { int a = in.read(), b = in.read(); if (b < 0) throw new IOException("CAM drop"); return a << 8 | b; }
    private void full(byte[] b) throws IOException { int at = 0, n; while (at < b.length) { if ((n = in.read(b, at, b.length - at)) < 0) throw new IOException("CAM drop"); at += n; } }
    private String line() throws IOException { StringBuilder b = new StringBuilder(); int c; while ((c = in.read()) >= 0 && c != '\n') if (c != '\r') { if (b.length() > 4000) throw new IOException("CAM drop"); b.append((char) c); } if (c < 0) throw new IOException("CAM drop"); return b.toString(); }
    private int answer(int first) throws IOException {
        String l = (char) first + line(); int code = 0; Matcher m = Pattern.compile("RTSP/\\d\\.\\d (\\d{3}).*").matcher(l); if (m.matches()) code = Integer.parseInt(m.group(1)); head = new HashMap<String, String>(); body = "";
        for (int i = 0; (l = line()).length() > 0; i++) { if (i > 100) throw new IOException("CAM drop"); int k = l.indexOf(':'); if (k > 0) { String n = l.substring(0, k).trim().toLowerCase(Locale.ROOT); if (!n.equals("www-authenticate") || !head.containsKey(n) || l.toLowerCase(Locale.ROOT).contains("digest")) head.put(n, l.substring(k + 1).trim()); } }
        String z = head.get("content-length"); if (z != null && z.matches("\\d{1,6}") && !z.equals("0")) { byte[] b = new byte[Integer.parseInt(z)]; full(b); body = new String(b, "UTF-8"); } return code;
    }
    /** Runs until the sink has had enough or the stream ends. */
    void play(Sink to) throws IOException {
        long beat = System.currentTimeMillis();
        for (;;) { int c; try { c = in.read(); } catch (SocketTimeoutException e) { throw new IOException("CAM drop"); } if (c < 0) throw new IOException("CAM drop");
            if (c != '$') { if (c != '\r' && c != '\n') answer(c); continue; } int ch = in.read(); byte[] b = new byte[two()]; full(b); if (ch == 0 && !rtp(kind, b, to)) return;
            if (System.currentTimeMillis() - beat > 25000) { beat = System.currentTimeMillis(); send("OPTIONS", base, ""); } } // or the NAS would think that nobody listens any more
    }
    static boolean rtp(Kind k, byte[] b, Sink to) throws IOException {
        if (b.length < 12 || (b[0] >> 6 & 3) != 2 || (b[1] & 127) != k.type) return true; int at = 12 + (b[0] & 15) * 4, end = b.length; if ((b[0] & 32) != 0) end -= b[end - 1] & 255; if ((b[0] & 16) != 0) { if (at + 4 > end) return true; at += 4 + ((b[at + 2] & 255) << 8 | b[at + 3] & 255) * 4; } if (at >= end) return true;
        if (!k.name.equals("aac")) return to.sound(k, b, at, end - at); if (at + 2 > end) return true;
        int bits = (b[at] & 255) << 8 | b[at + 1] & 255, one = k.size + k.index, p = (at + 2) * 8, data = at + 2 + (bits + 7) / 8; if (one <= 0) return true;
        for (int n = bits / one; n > 0; n--, p += one) { int z = 0; for (int i = 0; i < k.size; i++) { int q = p + i; if (q / 8 >= end) return true; z = z << 1 | b[q / 8] >> 7 - q % 8 & 1; } if (z <= 0 || data + z > end) return true; if (!to.sound(k, b, data, z)) return false; data += z; }
        return true;
    }
    /** G.711 and L16 as 16-bit samples, the low byte first. */
    static byte[] pcm(String name, byte[] b, int off, int len) {
        if (name.equals("l16")) { byte[] o = new byte[len & ~1]; for (int i = 0; i + 1 < len; i += 2) { o[i] = b[off + i + 1]; o[i + 1] = b[off + i]; } return o; }
        byte[] o = new byte[len * 2]; for (int i = 0; i < len; i++) { int v; if (name.equals("pcmu")) { int u = ~b[off + i] & 255, t = ((u & 15) << 3) + 0x84 << (u >> 4 & 7); v = (u & 128) != 0 ? 0x84 - t : t - 0x84; } else { int a = (b[off + i] & 255) ^ 0x55, t = (a & 15) << 4, g = a >> 4 & 7; t = g == 0 ? t + 8 : t + 0x108 << g - 1; v = (a & 128) != 0 ? t : -t; } o[i * 2] = (byte) v; o[i * 2 + 1] = (byte) (v >> 8); } return o;
    }
    @Override public void close() { try { s.close(); } catch (IOException e) { } }
}
