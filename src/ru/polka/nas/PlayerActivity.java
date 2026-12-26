package ru.polka.nas;

import android.app.Activity;
import android.content.*;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Bundle;
import android.view.*;
import android.widget.*;

/** Full-screen video. Uses the phone's own decoders; formats they lack go to another player. */
public class PlayerActivity extends Activity {
    private VideoView video; private int at;
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
        final Uri u = Uri.parse(getIntent().getStringExtra("url"));
        FrameLayout f = new FrameLayout(this); f.setBackgroundColor(0xFF000000);
        video = new VideoView(this);
        f.addView(video, new FrameLayout.LayoutParams(-1, -1, Gravity.CENTER));
        final ProgressBar wait = new ProgressBar(this); f.addView(wait, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));
        setContentView(f);
        MediaController m = new MediaController(this); m.setAnchorView(video); video.setMediaController(m);
        video.setOnPreparedListener(new MediaPlayer.OnPreparedListener() { public void onPrepared(MediaPlayer p) { wait.setVisibility(View.GONE); if (at > 0) video.seekTo(at); video.start(); } });
        video.setOnErrorListener(new MediaPlayer.OnErrorListener() { public boolean onError(MediaPlayer p, int w, int x) {
            if (x == -1004 || x == -110) { Toast.makeText(PlayerActivity.this, "Связь с NAS прервалась. Откройте видео ещё раз.", Toast.LENGTH_LONG).show(); finish(); return true; } // MEDIA_ERROR_IO, MEDIA_ERROR_TIMED_OUT
            Toast.makeText(PlayerActivity.this, "Телефон не умеет такой формат, выберите другой плеер", Toast.LENGTH_LONG).show();
            try { startActivity(Intent.createChooser(new Intent(Intent.ACTION_VIEW).setDataAndType(u, "video/*"), null)); } catch (ActivityNotFoundException e) { }
            finish(); return true;
        } });
        at = b != null ? b.getInt("at") : getIntent().getIntExtra("at", 0);
        video.setVideoURI(u);
    }
    @Override protected void onPause() { at = video.getCurrentPosition(); super.onPause(); }
    @Override protected void onSaveInstanceState(Bundle b) { super.onSaveInstanceState(b); b.putInt("at", at); }
}
