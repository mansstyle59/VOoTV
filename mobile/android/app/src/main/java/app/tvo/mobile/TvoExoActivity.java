package app.tvo.mobile;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.view.WindowManager;
import android.widget.Toast;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import androidx.media3.common.C;
import androidx.media3.common.MediaItem;
import androidx.media3.common.MimeTypes;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.Player;
import androidx.media3.datasource.DefaultHttpDataSource;
import androidx.media3.exoplayer.DefaultRenderersFactory;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory;
import androidx.media3.ui.PlayerView;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Lecteur plein écran du téléphone Android. Le bouton ⚙ du lecteur permet de choisir la langue audio
 * (français choisi par défaut) ; le bouton sous-titres choisit les sous-titres. Les sons Dolby/DTS sont décodés par FFmpeg.
 */
public class TvoExoActivity extends Activity {
    private ExoPlayer player;
    private boolean ended = false;
    private String error = null;
    // « Passer le générique » : durée par défaut envoyée par l'appli (réglage du téléphone, secondes ; 0 = désactivé).
    // Les chapitres du fichier ne sont pas exposés par Media3 1.5.1 ici non plus : même source que le lecteur web/MPV du téléphone.
    private int introSkipSec = 90;
    private boolean skipDismissed = false;
    private android.widget.Button skipBtn;
    private final android.os.Handler skipHandler = new android.os.Handler(android.os.Looper.getMainLooper());
    private final Runnable skipTick = new Runnable() {
        @Override public void run() {
            if (player != null && skipBtn != null) {
                long pos = player.getCurrentPosition(), dur = player.getDuration();
                boolean show = !skipDismissed && introSkipSec > 0 && dur > 0
                    && pos < introSkipSec * 1000L && dur > introSkipSec * 1000L + 120_000L;
                skipBtn.setVisibility(show ? View.VISIBLE : View.GONE);
            }
            checkFrozen();
            skipHandler.postDelayed(this, 500);
        }
    };

    // Image figée alors que le son continue (décodeur 4K bloqué) : aucune image affichée depuis 6 s = décodeur relancé au même endroit.
    // Même règle que sur la télé (FrozenVideo.kt).
    private int framesShown = -1;
    private long frameAt = 0;
    private void checkFrozen() {
        androidx.media3.exoplayer.DecoderCounters c = player == null ? null : player.getVideoDecoderCounters();
        if (c == null || !player.isPlaying() || player.getVideoFormat() == null) { framesShown = -1; return; }
        c.ensureUpdated();
        long now = android.os.SystemClock.elapsedRealtime();
        if (framesShown < 0 || c.renderedOutputBufferCount != framesShown) { framesShown = c.renderedOutputBufferCount; frameAt = now; return; }
        if (now - frameAt < 6000) return;
        framesShown = -1;
        long at = Math.max(0, player.getCurrentPosition() - 1000);
        player.stop(); player.seekTo(at); player.prepare();
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        WindowInsetsControllerCompat ic = WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
        ic.hide(WindowInsetsCompat.Type.systemBars());
        ic.setSystemBarsBehavior(WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);

        Intent in = getIntent();
        Map<String, String> headers = new HashMap<>();
        try {
            JSONObject h = new JSONObject(in.getStringExtra("headers"));
            for (Iterator<String> it = h.keys(); it.hasNext(); ) { String k = it.next(); headers.put(k, h.optString(k)); }
        } catch (Exception ignored) { }
        DefaultHttpDataSource.Factory http = new DefaultHttpDataSource.Factory()
            .setAllowCrossProtocolRedirects(true).setConnectTimeoutMs(15000).setReadTimeoutMs(20000)
            .setDefaultRequestProperties(headers);
        if (headers.containsKey("User-Agent")) http.setUserAgent(headers.get("User-Agent"));

        DefaultRenderersFactory rf = new DefaultRenderersFactory(this)
            .setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER)
            .setEnableDecoderFallback(true);
        player = new ExoPlayer.Builder(this, rf).setMediaSourceFactory(new DefaultMediaSourceFactory(new androidx.media3.datasource.DefaultDataSource.Factory(this, http))).build();
        player.setTrackSelectionParameters(player.getTrackSelectionParameters().buildUpon()
            .setPreferredAudioLanguages("fr", "fre", "fra")
            .setPreferredTextLanguage("fr").setSelectUndeterminedTextLanguage(false)
            .setIgnoredTextSelectionFlags(C.SELECTION_FLAG_DEFAULT)
            .build());

        PlayerView pv = new PlayerView(this);
        pv.setPlayer(player);
        pv.setShowSubtitleButton(true);
        pv.setShowNextButton(false); pv.setShowPreviousButton(false);
        pv.setShowFastForwardButton(true); pv.setShowRewindButton(true);
        pv.setKeepScreenOn(true);
        pv.setBackgroundColor(0xFF000000);
        // Bouton « Passer le générique » par-dessus le lecteur : gros, tappable, au-dessus de la barre de commandes
        introSkipSec = in.getIntExtra("introSkip", 90);
        skipBtn = new android.widget.Button(this);
        skipBtn.setText("Passer le générique ⏩");
        skipBtn.setTextSize(16);
        skipBtn.setAllCaps(false);
        skipBtn.setTextColor(0xFF000000);
        android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
        bg.setColor(0xFFFFFFFF); bg.setCornerRadius(999f);
        skipBtn.setBackground(bg);
        skipBtn.setMinHeight((int) (52 * getResources().getDisplayMetrics().density));
        skipBtn.setPadding((int) (22 * getResources().getDisplayMetrics().density), 0, (int) (22 * getResources().getDisplayMetrics().density), 0);
        skipBtn.setVisibility(View.GONE);
        skipBtn.setOnClickListener(v -> {
            if (player != null) player.seekTo(introSkipSec * 1000L);
            skipDismissed = true; skipBtn.setVisibility(View.GONE);
        });
        android.widget.FrameLayout root = new android.widget.FrameLayout(this);
        root.addView(pv, new android.widget.FrameLayout.LayoutParams(-1, -1));
        android.widget.FrameLayout.LayoutParams lp = new android.widget.FrameLayout.LayoutParams(-2, -2);
        lp.gravity = android.view.Gravity.BOTTOM | android.view.Gravity.END;
        int d = (int) (16 * getResources().getDisplayMetrics().density);
        lp.setMargins(0, 0, d, (int) (104 * getResources().getDisplayMetrics().density));
        root.addView(skipBtn, lp);
        setContentView(root);
        skipHandler.post(skipTick);

        List<MediaItem.SubtitleConfiguration> subs = new ArrayList<>();
        try {
            JSONArray a = new JSONArray(in.getStringExtra("subs"));
            for (int i = 0; i < a.length() && i < 40; i++) {
                JSONObject s = a.getJSONObject(i);
                String u = s.optString("url"); if (u.isEmpty()) continue;
                String low = u.toLowerCase();
                String mime = low.contains(".vtt") ? MimeTypes.TEXT_VTT : low.contains(".ass") || low.contains(".ssa") ? MimeTypes.TEXT_SSA : MimeTypes.APPLICATION_SUBRIP;
                subs.add(new MediaItem.SubtitleConfiguration.Builder(Uri.parse(u)).setMimeType(mime)
                    .setLanguage(s.optString("lang", null)).setLabel(s.optString("label", s.optString("lang", "Sous-titres"))).build());
            }
        } catch (Exception ignored) { }

        MediaItem.Builder mb = new MediaItem.Builder().setUri(Uri.parse(in.getStringExtra("url"))).setSubtitleConfigurations(subs);
        String title = in.getStringExtra("title");
        if (title != null && !title.isEmpty()) mb.setMediaMetadata(new androidx.media3.common.MediaMetadata.Builder().setTitle(title).build());
        player.setMediaItem(mb.build(), Math.max(0, in.getLongExtra("start", 0)));
        player.addListener(new Player.Listener() {
            @Override public void onPlaybackStateChanged(int st) { if (st == Player.STATE_ENDED) { ended = true; finishWithResult(); } }
            @Override public void onPlayerError(PlaybackException e) {
                error = e.getErrorCodeName();
                Toast.makeText(TvoExoActivity.this, "Lecture impossible avec cette source. Essaie une autre source.", Toast.LENGTH_LONG).show();
                finishWithResult();
            }
        });
        player.prepare();
        player.setPlayWhenReady(true);
    }

    private boolean done = false;
    private void finishWithResult() {
        if (done) return; done = true;
        Intent r = new Intent();
        if (player != null) {
            long d = player.getDuration();
            r.putExtra("position", ended && d > 0 ? d : Math.max(0, player.getCurrentPosition()));
            r.putExtra("duration", d > 0 ? d : 0);
        }
        r.putExtra("ended", ended);
        if (error != null) r.putExtra("error", error);
        setResult(Activity.RESULT_OK, r);
        finish();
    }

    @Override public void onBackPressed() { finishWithResult(); }
    @Override protected void onPause() { super.onPause(); if (player != null) player.pause(); }
    @Override protected void onDestroy() { super.onDestroy(); skipHandler.removeCallbacks(skipTick); if (player != null) { player.release(); player = null; } }
}
