package app.tvo.mobile;

import android.app.Activity;
import android.content.Intent;
import androidx.activity.result.ActivityResult;
import com.getcapacitor.JSArray;
import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.ActivityCallback;
import com.getcapacitor.annotation.CapacitorPlugin;
import org.json.JSONObject;

/** Lecteur natif Android (ExoPlayer) : ouvre la vidéo en plein écran et renvoie la position à la fermeture. */
@CapacitorPlugin(name = "TvoExo")
public class TvoExoPlugin extends Plugin {
    private boolean opening = false; // empêche d'empiler 2 lecteurs
    @PluginMethod
    public void open(PluginCall call) {
        String url = call.getString("url");
        if (url == null) { call.reject("url manquante"); return; }
        if (opening) { call.reject("Lecteur déjà ouvert"); return; }
        opening = true;
        Intent i = new Intent(getContext(), TvoExoActivity.class);
        i.putExtra("url", url);
        i.putExtra("title", call.getString("title", ""));
        i.putExtra("wrongLabel", call.getString("wrongLabel", ""));
        i.putExtra("start", (long) (call.getDouble("start", 0.0) * 1000));
        JSObject h = call.getObject("headers", new JSObject());
        i.putExtra("headers", h.toString());
        JSArray subs = call.getArray("subs", new JSArray());
        i.putExtra("subs", subs.toString());
        startActivityForResult(call, i, "onResult");
    }

    @ActivityCallback
    private void onResult(PluginCall call, ActivityResult result) {
        opening = false;
        if (call == null) return;
        Intent d = result.getData();
        JSObject r = new JSObject();
        r.put("position", d != null ? d.getLongExtra("position", 0) / 1000.0 : 0);
        r.put("duration", d != null ? d.getLongExtra("duration", 0) / 1000.0 : 0);
        r.put("ended", d != null && d.getBooleanExtra("ended", false));
        r.put("error", d != null ? d.getStringExtra("error") : null);
        r.put("wrong", d != null && d.getBooleanExtra("wrong", false));
        call.resolve(r);
    }
}
