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
            // Bug connu de certaines télés : le fil système des sorties audio (barre de son, HDMI) plante tout seul.
            // Ce n'est pas l'appli : on laisse ce fil s'arrêter sans fermer TVO.
            if (t.name == "AudioPortEventHandler" || (t !== android.os.Looper.getMainLooper().thread &&
                    e.stackTrace.any { it.className.startsWith("android.media.AudioPortEventHandler") })) {
                android.util.Log.w("TVO", "Erreur système audio ignorée", e); return@setDefaultUncaughtExceptionHandler
            }
            runCatching {
                val sw = java.io.StringWriter(); e.printStackTrace(java.io.PrintWriter(sw))
                val all = sw.toString().lines()
                // On garde le début et toutes les lignes de TVO (la pile Compose est très longue et couperait la cause)
                val keep = all.take(40) + all.drop(40).filter { it.contains("app.tvo") || it.startsWith("Caused") }
                java.io.File(filesDir, "crash.txt").writeText("Fil : ${t.name}\n${keep.joinToString("\n")}".take(8000))
            }
            previous?.uncaughtException(t, e)
        }
        Tvo.init(this)
        app.tvo.tv.data.Sync.start()
        app.tvo.tv.data.Started.start()
    }

    /** La télé manque de mémoire : on vide ce qui peut être rechargé, au lieu de laisser l'appli se fermer. */
    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        @Suppress("DEPRECATION")
        if (level == TRIM_MEMORY_RUNNING_CRITICAL || level >= TRIM_MEMORY_MODERATE) runCatching { Tvo.client.clearCaches() }
    }

    override fun newImageLoader(): ImageLoader =
        // Mémoire des images plafonnée (40 Mo) et en 16 bits quand l'image n'a pas de transparence : moitié moins de mémoire
        // par affiche, pour ne plus manquer de mémoire sur les télés qui n'en donnent que 128 Mo à l'appli.
        ImageLoader.Builder(this).crossfade(false).okHttpClient(Tvo.http).allowRgb565(true)
            .memoryCache { coil.memory.MemoryCache.Builder(this).maxSizeBytes(40 * 1024 * 1024).build() }.build()
}
