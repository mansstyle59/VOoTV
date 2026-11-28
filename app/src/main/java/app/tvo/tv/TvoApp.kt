package app.tvo.tv

import app.tvo.tv.ui.TvoColors
import kotlinx.coroutines.launch
import app.tvo.tv.data.Tmdb
import android.app.Application
import app.tvo.tv.data.AddonClient
import app.tvo.tv.data.Store
import coil.ImageLoader
import coil.ImageLoaderFactory
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

object Tvo {
    /** Monte d'un cran quand on revient dans l'appli après longtemps : les rangées se rechargent (nouveautés). */
    val refreshEpoch = androidx.compose.runtime.mutableIntStateOf(0)
    /** Monte d'un cran à chaque retour dans TVO depuis l'extérieur (écran d'accueil de la TV, installateur annulé…). */
    val foregroundEpoch = androidx.compose.runtime.mutableIntStateOf(0)
    internal var startedActivities = 0
    lateinit var store: Store
        private set
    lateinit var client: AddonClient
        private set

    val http: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }

    lateinit var app: Application
    fun init(app: Application) {
        if (::store.isInitialized) return
        this.app = app
        store = Store(app)
        Tmdb.loadRemoteCached()
        client = AddonClient(http)
        // La couleur d'accent suit le profil actif tout de suite (sans attendre une recomposition de l'écran)
        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.Main.immediate).launch {
            store.currentProfile.collect { TvoColors.setAccent(it?.color) }
        }
    }
}

class TvoApp : Application(), ImageLoaderFactory {
    override fun onCreate() {
        super.onCreate()
        // Rapport de plantage : l'erreur est gardée et affichée au prochain lancement (voir MainActivity)
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { t, e ->
            runCatching {
                val sw = java.io.StringWriter(); e.printStackTrace(java.io.PrintWriter(sw))
                java.io.File(filesDir, "crash.txt").writeText("Fil : ${t.name}\n$sw".take(6000))
            }
            previous?.uncaughtException(t, e)
        }
        Tvo.init(this)
        app.tvo.tv.data.Sync.start()
        // Retour dans TVO depuis une autre appli (pas d'un écran de TVO à un autre, ex. le lecteur vidéo)
        registerActivityLifecycleCallbacks(object : ActivityLifecycleCallbacks {
            override fun onActivityStarted(a: android.app.Activity) { if (Tvo.startedActivities++ == 0) Tvo.foregroundEpoch.intValue++ }
            override fun onActivityStopped(a: android.app.Activity) { Tvo.startedActivities = (Tvo.startedActivities - 1).coerceAtLeast(0) }
            override fun onActivityCreated(a: android.app.Activity, b: android.os.Bundle?) {}
            override fun onActivityResumed(a: android.app.Activity) {}
            override fun onActivityPaused(a: android.app.Activity) {}
            override fun onActivitySaveInstanceState(a: android.app.Activity, b: android.os.Bundle) {}
            override fun onActivityDestroyed(a: android.app.Activity) {}
        })
    }

    override fun newImageLoader(): ImageLoader =
        ImageLoader.Builder(this).crossfade(false).okHttpClient(Tvo.http).build()
}
