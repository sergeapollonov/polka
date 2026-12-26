package ru.polka.nas;

import android.media.AudioTrack;
import android.os.SystemClock;
import java.io.IOException;

/** Plays the sound of a recording beside the player of the phone, when that one leaves it out. Follows its clock. */
final class Voice {
    private volatile boolean over, on, mute; private volatile long at, when; private volatile String about = ""; private final Feed feed;
    Voice(Feed.Door d) { feed = new Feed(d); Thread t = new Thread("voice") { public void run() { try { go(); } catch (IOException e) { } catch (RuntimeException e) { } catch (OutOfMemoryError e) { /* an index too big for this phone: no sound, but the film goes on */ } finally { feed.close(); } } }; t.setDaemon(true); t.start(); }
    /** Told several times a second by whoever owns the player. */
    void clock(int ms, boolean plays) { at = ms; when = SystemClock.elapsedRealtime(); on = plays; }
    void mute(boolean m) { mute = m; } String about() { return about; } void close() { over = true; feed.close(); }
    private long now() { return at + Math.min(1000, SystemClock.elapsedRealtime() - when); }
    private void go() throws IOException {
        Mp4a m = Mp4a.open(new Mp4a.Src() { public int read(long at, byte[] b, int off, int len) throws IOException { return feed.read(at, b, off, len); } public long size() throws IOException { return feed.size(); } });
        about = m == null ? "\u0437\u0432\u0443\u043a\u0430 \u0432 \u0444\u0430\u0439\u043b\u0435 \u043d\u0435\u0442" : m.code + " " + m.rate; if (m == null || !m.ours()) return; about += ", \u0438\u0433\u0440\u0430\u0435\u0442 Polka"; AudioTrack t = Heard.track(m.rate, m.ch); long next = -1, written = 0;
        try { while (!over) {
            if (!on || mute) { if (next >= 0) { t.pause(); t.flush(); next = -1; } SystemClock.sleep(40); continue; }
            long left = next < 0 ? 0 : (written - (t.getPlaybackHeadPosition() & 0xFFFFFFFFL)) * 1000 / m.rate; if (next < 0 || Math.abs(next - left - now()) > 350) { t.pause(); t.flush(); written = 0; left = 0; next = now() + 60; t.play(); } // started, moved or drifted apart
            if (left > 300) { SystemClock.sleep(30); continue; } byte[] b = m.at(next, 100); if (b == null) { SystemClock.sleep(100); next = -1; continue; } if (over) return; t.write(b, 0, b.length); written += b.length / 2 / m.ch; next += 100;
        } } finally { t.release(); }
    }
}
