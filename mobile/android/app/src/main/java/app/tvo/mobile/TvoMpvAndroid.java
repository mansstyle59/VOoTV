package app.tvo.mobile;

import android.app.Activity;
import android.content.pm.ActivityInfo;
import android.graphics.Color;
import android.net.Uri;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.webkit.WebView;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import androidx.media3.common.C;
import androidx.media3.common.Format;
import androidx.media3.common.MediaItem;
import androidx.media3.common.MimeTypes;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.PlaybackParameters;
import androidx.media3.common.Player;
import androidx.media3.common.TrackSelectionOverride;
import androidx.media3.common.TrackSelectionParameters;
import androidx.media3.common.Tracks;
import androidx.media3.datasource.DefaultHttpDataSource;
import androidx.media3.exoplayer.DefaultRenderersFactory;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory;
import androidx.media3.ui.AspectRatioFrameLayout;
import androidx.media3.ui.PlayerView;
import androidx.media3.ui.SubtitleView;
import com.getcapacitor.JSArray;
import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import org.json.JSONObject;

/**
 * Même module que le lecteur de l'iPhone (« TvoMpv »), mais avec le moteur ExoPlayer d'Android :
 * la vidéo est placée sous la page web (transparente) et les commandes TVO restent celles de l'iPhone.
 * Langue audio et sous-titres au choix, français par défaut, son Dolby/DTS décodé par FFmpeg.
 */
@CapacitorPlugin(name = "TvoMpv")
public class TvoMpvAndroid extends Plugin {
    private ExoPlayer player;
    private PlayerView view;
    private boolean loadedSent = false;
    private float subScale = 1f;

    private void ui(Runnable r) { getActivity().runOnUiThread(r); }

    @PluginMethod
    public void open(PluginCall call) {
        String url = call.getString("url");
        if (url == null || url.isEmpty()) { call.reject("Adresse vidéo manquante"); return; }
        double start = call.getDouble("start", 0.0);
        JSObject h = call.getObject("headers", new JSObject());
        JSArray subsArr = call.getArray("subtitles", new JSArray());
        ui(() -> {
            teardown();
            Activity act = getActivity();
            Map<String, String> headers = new HashMap<>();
            for (Iterator<String> it = h.keys(); it.hasNext(); ) { String k = it.next(); headers.put(k, h.optString(k)); }
            DefaultHttpDataSource.Factory http = new DefaultHttpDataSource.Factory()
                .setAllowCrossProtocolRedirects(true).setConnectTimeoutMs(15000).setReadTimeoutMs(20000)
                .setDefaultRequestProperties(headers);
            if (headers.containsKey("User-Agent")) http.setUserAgent(headers.get("User-Agent"));
            DefaultRenderersFactory rf = new DefaultRenderersFactory(act)
                .setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER)
                .setEnableDecoderFallback(true);
            player = new ExoPlayer.Builder(act, rf).setMediaSourceFactory(new DefaultMediaSourceFactory(new androidx.media3.datasource.DefaultDataSource.Factory(act, http))).build();
            player.setTrackSelectionParameters(player.getTrackSelectionParameters().buildUpon()
                .setPreferredAudioLanguages("fr", "fre", "fra")
                .setPreferredTextLanguage("fr").setSelectUndeterminedTextLanguage(false)
                .setIgnoredTextSelectionFlags(C.SELECTION_FLAG_DEFAULT).build());

            List<MediaItem.SubtitleConfiguration> subs = new ArrayList<>();
            try {
                for (int i = 0; i < subsArr.length() && i < 40; i++) {
                    JSONObject s = subsArr.getJSONObject(i);
                    String u = s.optString("url"); if (u.isEmpty()) continue;
                    String low = u.toLowerCase();
                    String mime = low.contains(".vtt") ? MimeTypes.TEXT_VTT : (low.contains(".ass") || low.contains(".ssa")) ? MimeTypes.TEXT_SSA : MimeTypes.APPLICATION_SUBRIP;
                    subs.add(new MediaItem.SubtitleConfiguration.Builder(Uri.parse(u)).setMimeType(mime)
                        .setLanguage(s.optString("lang", "und")).setLabel(s.optString("title", "Sous-titres")).build());
                }
            } catch (Exception ignored) { }

            view = new PlayerView(act);
            view.setUseController(false);
            view.setShutterBackgroundColor(Color.BLACK);
            view.setBackgroundColor(Color.BLACK);
            view.setKeepScreenOn(true);
            view.setPlayer(player);
            applySubScale();
            WebView wv = getBridge().getWebView();
            ViewGroup parent = (ViewGroup) wv.getParent();
            parent.addView(view, 0, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            wv.setBackgroundColor(Color.TRANSPARENT);
            act.getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            WindowInsetsControllerCompat ic = WindowCompat.getInsetsController(act.getWindow(), act.getWindow().getDecorView());
            ic.hide(WindowInsetsCompat.Type.systemBars());
            ic.setSystemBarsBehavior(WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);

            loadedSent = false;
            player.addListener(new Player.Listener() {
                @Override public void onPlaybackStateChanged(int st) {
                    if (st == Player.STATE_READY && !loadedSent) { loadedSent = true; emit("loaded"); }
                    if (st == Player.STATE_ENDED) emit("ended");
                }
                @Override public void onTracksChanged(Tracks t) { if (loadedSent) emit("tracks"); }
                @Override public void onPlayerError(PlaybackException e) {
                    JSObject d = new JSObject(); d.put("type", "error"); d.put("message", e.getErrorCodeName());
                    notifyListeners("mpvEvent", d);
                }
            });
            player.setMediaItem(new MediaItem.Builder().setUri(Uri.parse(url)).setSubtitleConfigurations(subs).build(), (long) (start * 1000));
            player.prepare();
            player.setPlayWhenReady(true);
            JSObject r = new JSObject(); r.put("ok", true); call.resolve(r);
        });
    }

    private void emit(String type) {
        JSObject d = new JSObject(); d.put("type", type); d.put("tracks", tracksJson());
        notifyListeners("mpvEvent", d);
    }

    private void teardown() {
        if (player != null) { player.release(); player = null; }
        if (view != null) { ViewGroup p = (ViewGroup) view.getParent(); if (p != null) p.removeView(view); view = null; }
        Activity act = getActivity();
        act.getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        WindowCompat.getInsetsController(act.getWindow(), act.getWindow().getDecorView()).show(WindowInsetsCompat.Type.systemBars());
    }

    @PluginMethod public void close(PluginCall call) { ui(() -> { teardown(); call.resolve(); }); }
    @PluginMethod public void play(PluginCall call) { ui(() -> { if (player != null) player.setPlayWhenReady(true); call.resolve(); }); }
    @PluginMethod public void pause(PluginCall call) { ui(() -> { if (player != null) player.setPlayWhenReady(false); call.resolve(); }); }
    @PluginMethod public void seek(PluginCall call) {
        double p = call.getDouble("position", 0.0);
        ui(() -> { if (player != null) player.seekTo((long) (p * 1000)); call.resolve(); });
    }
    @PluginMethod public void setSpeed(PluginCall call) {
        double r = call.getDouble("rate", 1.0);
        ui(() -> { if (player != null) player.setPlaybackParameters(new PlaybackParameters((float) r)); call.resolve(); });
    }
    @PluginMethod public void setVolume(PluginCall call) { double v = call.getDouble("value", 1.0); ui(() -> { if (player != null) player.setVolume((float) v); call.resolve(); }); }
    @PluginMethod public void setBrightness(PluginCall call) { call.resolve(); }
    @PluginMethod public void setFit(PluginCall call) {
        boolean cover = "cover".equals(call.getString("mode"));
        ui(() -> { if (view != null) view.setResizeMode(cover ? AspectRatioFrameLayout.RESIZE_MODE_ZOOM : AspectRatioFrameLayout.RESIZE_MODE_FIT); call.resolve(); });
    }
    @PluginMethod public void setAudio(PluginCall call) { String id = call.getString("id", "auto"); ui(() -> { select(C.TRACK_TYPE_AUDIO, id); call.resolve(); }); }
    @PluginMethod public void setSub(PluginCall call) { String id = call.getString("id", "no"); ui(() -> { select(C.TRACK_TYPE_TEXT, id); call.resolve(); }); }
    @PluginMethod public void setSubScale(PluginCall call) { subScale = (float) (double) call.getDouble("scale", 1.0); ui(() -> { applySubScale(); call.resolve(); }); }
    /** ExoPlayer ne sait pas décaler les sous-titres : sans effet sur Android. */
    @PluginMethod public void addSubDelay(PluginCall call) { call.resolve(); }
    @PluginMethod public void pip(PluginCall call) { call.reject("Utilise l'image dans l'image d'Android"); }

    @PluginMethod public void setOrientation(PluginCall call) {
        String mode = call.getString("mode", "auto");
        ui(() -> {
            getActivity().setRequestedOrientation("landscape".equals(mode) ? ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                : "portrait".equals(mode) ? ActivityInfo.SCREEN_ORIENTATION_PORTRAIT : ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED);
            call.resolve();
        });
    }

    @PluginMethod public void getState(PluginCall call) {
        ui(() -> {
            JSObject s = new JSObject();
            if (player == null) { s.put("active", false); call.resolve(s); return; }
            int st = player.getPlaybackState();
            long d = player.getDuration();
            s.put("active", true);
            s.put("time", Math.max(0, player.getCurrentPosition()) / 1000.0);
            s.put("duration", d > 0 ? d / 1000.0 : -1);
            s.put("paused", !player.getPlayWhenReady());
            s.put("buffering", st == Player.STATE_BUFFERING || st == Player.STATE_IDLE);
            s.put("eof", st == Player.STATE_ENDED);
            s.put("speed", player.getPlaybackParameters().speed);
            call.resolve(s);
        });
    }
    @PluginMethod public void getTracks(PluginCall call) { ui(() -> { JSObject r = new JSObject(); r.put("tracks", tracksJson()); call.resolve(r); }); }

    private void applySubScale() {
        if (view == null) return;
        SubtitleView sv = view.getSubtitleView();
        if (sv != null) sv.setFractionalTextSize(SubtitleView.DEFAULT_TEXT_SIZE_FRACTION * subScale);
    }

    /** Pistes au même format que le lecteur de l'iPhone : id « groupe:piste », type audio / sub / video. */
    private JSArray tracksJson() {
        JSArray out = new JSArray();
        if (player == null) return out;
        List<Tracks.Group> gs = player.getCurrentTracks().getGroups();
        for (int g = 0; g < gs.size(); g++) {
            Tracks.Group grp = gs.get(g);
            String type = grp.getType() == C.TRACK_TYPE_AUDIO ? "audio" : grp.getType() == C.TRACK_TYPE_TEXT ? "sub" : grp.getType() == C.TRACK_TYPE_VIDEO ? "video" : null;
            if (type == null) continue;
            for (int i = 0; i < grp.length; i++) {
                if (!grp.isTrackSupported(i) && !"sub".equals(type)) continue;
                Format f = grp.getTrackFormat(i);
                JSObject o = new JSObject();
                o.put("type", type);
                o.put("id", g + ":" + i);
                o.put("lang", f.language == null ? "" : f.language);
                o.put("title", f.label == null ? "" : f.label);
                String codec = f.sampleMimeType == null ? "" : f.sampleMimeType.replaceAll("^.*/", "").replace("vnd.dts", "dts").replace("eac3", "e-ac3");
                o.put("codec", codec);
                o.put("channels", f.channelCount > 0 ? f.channelCount : 0);
                o.put("selected", grp.isTrackSelected(i));
                o.put("external", f.id != null && f.id.contains(":"));
                out.put(o);
            }
        }
        return out;
    }

    private void select(int trackType, String id) {
        if (player == null) return;
        TrackSelectionParameters.Builder b = player.getTrackSelectionParameters().buildUpon();
        if ("no".equals(id)) { b.setTrackTypeDisabled(trackType, true); player.setTrackSelectionParameters(b.build()); return; }
        b.setTrackTypeDisabled(trackType, false);
        if ("auto".equals(id)) { b.clearOverridesOfType(trackType); player.setTrackSelectionParameters(b.build()); return; }
        try {
            String[] p = id.split(":");
            Tracks.Group grp = player.getCurrentTracks().getGroups().get(Integer.parseInt(p[0]));
            b.setOverrideForType(new TrackSelectionOverride(grp.getMediaTrackGroup(), Integer.parseInt(p[1])));
            player.setTrackSelectionParameters(b.build());
        } catch (Exception ignored) { }
    }

    /** Appli quittée sans image dans l'image : la vidéo se met en pause (comme sur l'iPhone). */
    @Override protected void handleOnStop() {
        super.handleOnStop();
        if (player != null && !(android.os.Build.VERSION.SDK_INT >= 24 && getActivity().isInPictureInPictureMode())) player.setPlayWhenReady(false);
    }
    @Override protected void handleOnDestroy() { if (player != null) { player.release(); player = null; } super.handleOnDestroy(); }
}
