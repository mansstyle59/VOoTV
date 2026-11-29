package app.tvo.mobile;

import android.app.DownloadManager;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.os.Environment;
import android.os.StatFs;

import com.getcapacitor.JSArray;
import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Iterator;

/**
 * Téléchargements hors connexion (films et épisodes) sur téléphone Android.
 * Utilise le gestionnaire de téléchargements d'Android : le téléchargement continue appli fermée,
 * avec une notification, et peut être limité au Wi-Fi. Les fichiers restent dans le dossier privé de TVO
 * (supprimés si on désinstalle l'appli).
 */
@CapacitorPlugin(name = "TvoDownload")
public class TvoDownloadPlugin extends Plugin {

    private DownloadManager dm() { return (DownloadManager) getContext().getSystemService(Context.DOWNLOAD_SERVICE); }

    private File dir() {
        File base = getContext().getExternalFilesDir(Environment.DIRECTORY_MOVIES);
        if (base == null) base = getContext().getFilesDir();
        File d = new File(base, "tvo");
        if (!d.exists()) d.mkdirs();
        return d;
    }

    private static String safe(String s) { return s == null ? "x" : s.replaceAll("[^A-Za-z0-9._-]", "_"); }

    @PluginMethod
    public void start(PluginCall call) {
        String url = call.getString("url");
        String file = safe(call.getString("file", "video.mp4"));
        if (url == null || url.isEmpty()) { call.reject("Adresse manquante"); return; }
        try {
            File out = new File(dir(), file);
            if (out.exists()) out.delete();
            DownloadManager.Request r = new DownloadManager.Request(Uri.parse(url));
            JSObject h = call.getObject("headers", new JSObject());
            for (Iterator<String> it = h.keys(); it.hasNext(); ) { String k = it.next(); r.addRequestHeader(k, h.optString(k)); }
            r.setTitle(call.getString("title", "TVO"));
            r.setDescription("Téléchargement TVO");
            r.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE);
            r.setDestinationUri(Uri.fromFile(out));
            boolean wifi = Boolean.TRUE.equals(call.getBoolean("wifiOnly", true));
            r.setAllowedOverMetered(!wifi);
            r.setAllowedOverRoaming(!wifi);
            if (wifi) r.setAllowedNetworkTypes(DownloadManager.Request.NETWORK_WIFI);
            long id = dm().enqueue(r);
            JSObject o = new JSObject();
            o.put("nid", String.valueOf(id));
            o.put("path", out.getAbsolutePath());
            call.resolve(o);
        } catch (Exception e) {
            call.reject("Téléchargement impossible : " + e.getMessage());
        }
    }

    @PluginMethod
    public void status(PluginCall call) {
        JSArray ids = call.getArray("ids", new JSArray());
        JSArray out = new JSArray();
        try {
            long[] arr = new long[ids.length()];
            for (int i = 0; i < ids.length(); i++) arr[i] = Long.parseLong(ids.getString(i));
            if (arr.length > 0) {
                Cursor c = dm().query(new DownloadManager.Query().setFilterById(arr));
                if (c != null) {
                    while (c.moveToNext()) {
                        JSObject o = new JSObject();
                        o.put("nid", String.valueOf(c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_ID))));
                        int st = c.getInt(c.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS));
                        String s = st == DownloadManager.STATUS_SUCCESSFUL ? "done" : st == DownloadManager.STATUS_FAILED ? "failed"
                            : st == DownloadManager.STATUS_PAUSED ? "waiting" : st == DownloadManager.STATUS_PENDING ? "waiting" : "running";
                        o.put("state", s);
                        o.put("bytes", c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR)));
                        o.put("total", c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES)));
                        o.put("reason", c.getInt(c.getColumnIndexOrThrow(DownloadManager.COLUMN_REASON)));
                        out.put(o);
                    }
                    c.close();
                }
            }
        } catch (Exception ignored) { }
        JSObject r = new JSObject();
        r.put("items", out);
        call.resolve(r);
    }

    @PluginMethod
    public void cancel(PluginCall call) {
        try { dm().remove(Long.parseLong(call.getString("nid", "0"))); } catch (Exception ignored) { }
        call.resolve();
    }

    @PluginMethod
    public void remove(PluginCall call) {
        String p = call.getString("path");
        boolean ok = false;
        if (p != null && p.startsWith(dir().getParentFile().getAbsolutePath())) ok = new File(p).delete();
        JSObject o = new JSObject();
        o.put("ok", ok);
        call.resolve(o);
    }

    @PluginMethod
    public void exists(PluginCall call) {
        String p = call.getString("path");
        File f = p == null ? null : new File(p);
        JSObject o = new JSObject();
        o.put("exists", f != null && f.exists());
        o.put("size", f != null && f.exists() ? f.length() : 0);
        call.resolve(o);
    }

    /** Petit fichier (affiche, image de fond) pour l'affichage hors connexion. */
    @PluginMethod
    public void fetchSmall(PluginCall call) {
        String url = call.getString("url");
        String file = safe(call.getString("file", "img.jpg"));
        if (url == null || url.isEmpty()) { call.reject("Adresse manquante"); return; }
        new Thread(() -> {
            HttpURLConnection c = null;
            try {
                File out = new File(dir(), file);
                c = (HttpURLConnection) new URL(url).openConnection();
                c.setInstanceFollowRedirects(true);
                c.setConnectTimeout(15000);
                c.setReadTimeout(20000);
                try (InputStream in = c.getInputStream(); FileOutputStream fo = new FileOutputStream(out)) {
                    byte[] b = new byte[16384]; int n;
                    while ((n = in.read(b)) > 0) fo.write(b, 0, n);
                }
                JSObject o = new JSObject();
                o.put("path", out.getAbsolutePath());
                call.resolve(o);
            } catch (Exception e) {
                call.reject("Image indisponible");
            } finally { if (c != null) c.disconnect(); }
        }).start();
    }

    @PluginMethod
    public void storage(PluginCall call) {
        JSObject o = new JSObject();
        try {
            File d = dir();
            StatFs fs = new StatFs(d.getAbsolutePath());
            o.put("free", fs.getAvailableBytes());
            o.put("total", fs.getTotalBytes());
            long used = 0;
            File[] l = d.listFiles();
            if (l != null) for (File f : l) used += f.length();
            o.put("used", used);
        } catch (Exception ignored) { }
        call.resolve(o);
    }
}
