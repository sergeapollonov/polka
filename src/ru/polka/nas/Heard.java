package ru.polka.nas;

import android.content.Context;
import android.media.*;
import java.io.IOException;
import java.nio.ByteBuffer;
import org.json.*;

/** The sound of the camera that is being watched. Lives as long as the page asks about it: a few seconds after the page is gone or hidden it falls silent by itself. */
final class Heard implements AudioManager.OnAudioFocusChangeListener {
    private static Heard now; static final long IDLE = 7000;
    private final int cam; private final AudioManager am; private volatile long asked = System.currentTimeMillis(); private volatile String st = "wait", why = ""; private volatile boolean over; private volatile Rtsp r;
    private Heard(AudioManager am, final Syno s, int cam) { this.am = am; this.cam = cam; Thread t = new Thread("sound") { public void run() { String w = ""; try { go(s); w = "cam:drop"; } catch (Exception e) { w = Errors.of(e); } finally { why = over ? "" : w; st = "off"; close(); } } }; t.setDaemon(true); t.start();
        new Thread("sound off") { public void run() { while (!over) { if (System.currentTimeMillis() - asked > IDLE) close(); try { Thread.sleep(500); } catch (InterruptedException e) { return; } } } }.start(); }
    static synchronized void set(Context c, Syno s, int cam, boolean on) { if (now != null) now.close(); now = on ? new Heard((AudioManager) c.getSystemService(Context.AUDIO_SERVICE), s, cam) : null; }
    static synchronized JSONObject state(int cam) throws JSONException { if (now == null || now.cam != cam) return new JSONObject().put("st", "off").put("why", ""); now.asked = System.currentTimeMillis(); return new JSONObject().put("st", now.st).put("why", now.why); }
    @SuppressWarnings("deprecation") private void close() { if (over) return; over = true; final Rtsp x = r; if (x != null) new Thread() { public void run() { x.close(); } }.start(); am.abandonAudioFocus(this); }
    @Override public void onAudioFocusChange(int f) { if (f == AudioManager.AUDIOFOCUS_LOSS || f == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) close(); }

    @SuppressWarnings("deprecation") private void go(Syno s) throws IOException, JSONException {
        r = new Rtsp(Cams.loud(s, cam)); if (over) { r.close(); return; } final Rtsp.Kind k = r.kind; final boolean aac = k.name.equals("aac"); final AudioTrack[] t = { null }; final MediaCodec dec = aac ? MediaCodec.createDecoderByType("audio/mp4a-latm") : null;
        try {
            if (aac) { MediaFormat f = MediaFormat.createAudioFormat("audio/mp4a-latm", k.rate, k.ch); if (k.setup != null) f.setByteBuffer("csd-0", ByteBuffer.wrap(k.setup)); dec.configure(f, null, null, 0); dec.start(); } else t[0] = track(k.rate, k.ch);
            am.requestAudioFocus(this, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN_TRANSIENT); final MediaCodec.BufferInfo i = new MediaCodec.BufferInfo();
            r.play(new Rtsp.Sink() { long n; public boolean sound(Rtsp.Kind k, byte[] b, int off, int len) throws IOException {
                if (over) return false; if (!aac) { byte[] p = Rtsp.pcm(k.name, b, off, len); t[0].write(p, 0, p.length); st = "on"; return !over; }
                int q = dec.dequeueInputBuffer(20000); if (q >= 0) { ByteBuffer x = dec.getInputBuffer(q); x.clear(); int z = Math.min(len, x.remaining()); x.put(b, off, z); dec.queueInputBuffer(q, 0, z, n++ * 1024000000L / k.rate, 0); }
                for (int o; (o = dec.dequeueOutputBuffer(i, 0)) != MediaCodec.INFO_TRY_AGAIN_LATER; ) { if (o == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED || o >= 0 && t[0] == null) { MediaFormat f = dec.getOutputFormat(); if (t[0] != null) t[0].release(); t[0] = track(f.getInteger("sample-rate"), f.getInteger("channel-count")); } if (o < 0) continue; byte[] p = new byte[i.size]; ByteBuffer y = dec.getOutputBuffer(o); y.position(i.offset); y.get(p); dec.releaseOutputBuffer(o, false); t[0].write(p, 0, p.length); st = "on"; }
                return !over; } });
        } catch (IllegalStateException e) { throw new IOException("CAM codec AAC"); } finally { if (t[0] != null) t[0].release(); if (dec != null) dec.release(); r.close(); }
    }
    @SuppressWarnings("deprecation") private static AudioTrack track(int rate, int ch) throws IOException {
        int c = ch > 1 ? AudioFormat.CHANNEL_OUT_STEREO : AudioFormat.CHANNEL_OUT_MONO, z = AudioTrack.getMinBufferSize(rate, c, AudioFormat.ENCODING_PCM_16BIT); if (z <= 0) throw new IOException("CAM codec " + rate);
        AudioTrack t = new AudioTrack(AudioManager.STREAM_MUSIC, rate, c, AudioFormat.ENCODING_PCM_16BIT, Math.max(z, rate * ch * 2 / 4), AudioTrack.MODE_STREAM); if (t.getState() != AudioTrack.STATE_INITIALIZED) { t.release(); throw new IOException("CAM codec " + rate); } t.play(); return t;
    }
}
