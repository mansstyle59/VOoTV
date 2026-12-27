package app.tvo.mobile;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.view.WindowManager;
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
    private final android.os.Handler ticks = new android.os.Handler(android.os.Looper.getMainLooper());
    private final Runnable tick = new Runnable() {
        @Override public void run() { checkFrozen(); checkStall(); ticks.postDelayed(this, 500); }
    };

    // Coupure en plein film : on relance au même endroit sans quitter le lecteur (deux fois), puis l'appli prend un lien neuf ou une autre source.
    private boolean started = false;
    private int retries = 0;
    private volatile boolean cushion = false; // il reste du film déjà téléchargé
    private long playingSince = 0, stuckAt = 0, buffered = -1;
    private boolean relaunch() {
        if (!started || retries >= 2) return false;
        final long at = player.getCurrentPosition();
        retries++; playingSince = 0; stuckAt = 0;
        ticks.postDelayed(() -> { if (player != null) { player.stop(); player.seekTo(at); player.prepare(); } }, 1000L * retries);
        return true;
    }
    private void giveUp(String why) { error = why; finishWithResult(); }
    /** Chargement sans rien recevoir depuis 10 s = reprise ; 30 s de lecture normale = compteur remis à zéro. */
    private void checkStall() {
        if (player == null || done) return;
        cushion = player.getTotalBufferedDuration() > 3000;
        long now = android.os.SystemClock.elapsedRealtime();
        if (player.isPlaying()) {
            started = true; stuckAt = 0;
            if (playingSince == 0) playingSince = now; else if (now - playingSince > 30_000) retries = 0;
            return;
        }
        playingSince = 0;
        long b = player.getBufferedPosition();
        if (player.getPlaybackState() != Player.STATE_BUFFERING || !player.getPlayWhenReady() || b != buffered) { buffered = b; stuckAt = now; return; }
        if (stuckAt == 0) stuckAt = now;
        if (now - stuckAt > (started ? 10_000 : 25_000)) { stuckAt = now; if (!relaunch()) giveUp("STALLED"); }
    }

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
        // Petites coupures : on insiste pendant que le film continue sur ce qui est déjà téléchargé (lien refusé : inutile d'insister)
        androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy patient = new androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy(Integer.MAX_VALUE) {
            @Override public long getRetryDelayMsFor(LoadErrorInfo i) {
                if (i.exception instanceof androidx.media3.datasource.HttpDataSource.InvalidResponseCodeException) {
                    int c = ((androidx.media3.datasource.HttpDataSource.InvalidResponseCodeException) i.exception).responseCode;
                    if (c == 401 || c == 403 || c == 404 || c == 410) return C.TIME_UNSET;
                }
                if (i.errorCount > (cushion ? 60 : 2)) return C.TIME_UNSET; // plus rien d'avance : on passe à la suite
                long wait = super.getRetryDelayMsFor(i);
                return wait == C.TIME_UNSET ? wait : Math.min(wait, 3000);
            }
        };
        player = new ExoPlayer.Builder(this, rf).setMediaSourceFactory(new DefaultMediaSourceFactory(new androidx.media3.datasource.DefaultDataSource.Factory(this, http)).setLoadErrorHandlingPolicy(patient))
            // Même réserve que sur la télé : un tiers de la mémoire de l'appli, entre 40 et 160 Mo
            .setLoadControl(new androidx.media3.exoplayer.DefaultLoadControl.Builder().setBufferDurationsMs(50_000, 120_000, 2_500, 5_000)
                .setTargetBufferBytes((int) Math.min(160L << 20, Math.max(40L << 20, Runtime.getRuntime().maxMemory() * 35 / 100))).build())
            .build();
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
        android.widget.FrameLayout root = new android.widget.FrameLayout(this);
        root.addView(pv, new android.widget.FrameLayout.LayoutParams(-1, -1));
        dress(pv, root, in.getStringExtra("title"));
        setContentView(root);
        ticks.post(tick);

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
            @Override public void onPlaybackStateChanged(int st) {
                if (st != Player.STATE_ENDED) return;
                long d = player.getDuration();
                // Le serveur a coupé loin de la vraie fin : on reprend au lieu de marquer le film comme vu
                if (d > 0 && player.getCurrentPosition() < d - 60_000) { if (!relaunch()) giveUp("CUT"); }
                else { ended = true; finishWithResult(); }
            }
            @Override public void onPlayerError(PlaybackException e) {
                if (relaunch()) return;
                giveUp(e.getErrorCodeName()); // l'appli tente un lien neuf, puis une autre source, avant d'afficher quoi que ce soit
            }
        });
        player.prepare();
        player.setPlayWhenReady(true);
    }

    private int dp(float v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    /** Habillage bleu nuit : gros boutons ronds au centre, barre bleue, et en haut un bouton Retour avec le titre. */
    private void dress(PlayerView pv, android.widget.FrameLayout root, String title) {
        View play = pv.findViewById(androidx.media3.ui.R.id.exo_play_pause);
        if (play != null) {
            play.setBackgroundResource(R.drawable.tvo_player_round);
            android.view.ViewGroup.LayoutParams lp = play.getLayoutParams();
            lp.width = lp.height = dp(88);
            play.setLayoutParams(lp);
        }
        // Reculer et avancer : le rond se met sur le cadre du bouton, le bouton garde son dessin et son chiffre
        for (int id : new int[] { androidx.media3.ui.R.id.exo_rew_with_amount, androidx.media3.ui.R.id.exo_ffwd_with_amount }) {
            View b = pv.findViewById(id);
            if (b != null && b.getParent() instanceof android.widget.FrameLayout) ((View) b.getParent()).setBackgroundResource(R.drawable.tvo_player_round);
        }
        View bar = pv.findViewById(androidx.media3.ui.R.id.exo_progress);
        if (bar instanceof androidx.media3.ui.DefaultTimeBar) {
            androidx.media3.ui.DefaultTimeBar tb = (androidx.media3.ui.DefaultTimeBar) bar;
            tb.setPlayedColor(0xFF3D7CFF); tb.setScrubberColor(0xFFFFFFFF); tb.setBufferedColor(0x80FFFFFF); tb.setUnplayedColor(0x40FFFFFF);
        }

        android.widget.LinearLayout top = new android.widget.LinearLayout(this);
        top.setGravity(android.view.Gravity.CENTER_VERTICAL);
        android.widget.ImageButton back = new android.widget.ImageButton(this);
        back.setImageResource(R.drawable.tvo_player_back);
        back.setBackgroundResource(R.drawable.tvo_player_round);
        back.setContentDescription("Fermer le lecteur");
        back.setOnClickListener(v -> finishWithResult());
        top.addView(back, new android.widget.LinearLayout.LayoutParams(dp(52), dp(52)));
        android.widget.TextView name = new android.widget.TextView(this);
        name.setText(title == null ? "" : title);
        name.setTextColor(0xFFFFFFFF); name.setTextSize(18); name.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        name.setMaxLines(2); name.setEllipsize(android.text.TextUtils.TruncateAt.END);
        android.widget.LinearLayout.LayoutParams nlp = new android.widget.LinearLayout.LayoutParams(0, -2, 1);
        nlp.setMarginStart(dp(14));
        top.addView(name, nlp);
        top.setPadding(dp(20), dp(16), dp(20), 0);
        androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(top, (v, insets) -> { // jamais sous la caméra
            androidx.core.graphics.Insets c = insets.getInsets(WindowInsetsCompat.Type.displayCutout());
            v.setPadding(dp(20) + c.left, dp(16) + c.top, dp(20) + c.right, 0);
            return insets;
        });
        top.setVisibility(pv.isControllerFullyVisible() ? View.VISIBLE : View.GONE);
        pv.setControllerVisibilityListener((PlayerView.ControllerVisibilityListener) top::setVisibility);
        root.addView(top, new android.widget.FrameLayout.LayoutParams(-1, -2, android.view.Gravity.TOP));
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
    @Override protected void onDestroy() { super.onDestroy(); ticks.removeCallbacksAndMessages(null); if (player != null) { player.release(); player = null; } }
}
