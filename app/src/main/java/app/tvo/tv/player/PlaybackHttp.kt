package app.tvo.tv.player

import app.tvo.tv.Tvo
import okhttp3.ConnectionPool
import okhttp3.Dispatcher
import okhttp3.Dns
import okhttp3.OkHttpClient
import okhttp3.Protocol
import java.net.Inet4Address
import java.net.InetAddress
import java.util.concurrent.TimeUnit

/**
 * Réseau réservé à la vidéo, séparé de celui des affiches et des add-ons :
 * - HTTP/1.1 : le film a sa propre connexion au lieu d'en partager une avec d'autres requêtes ;
 * - IPv4 d'abord : pas d'attente de plusieurs secondes quand l'IPv6 de la box fonctionne mal ;
 * - connexions gardées ouvertes : avancer ou reculer repart plus vite.
 */
object PlaybackHttp {
    val client: OkHttpClient by lazy { build(Tvo.http) }

    internal fun build(base: OkHttpClient): OkHttpClient {
        val own = base.newBuilder()
            .dispatcher(Dispatcher().apply { maxRequestsPerHost = 16 })
            .connectionPool(ConnectionPool(8, 5, TimeUnit.MINUTES))
            .dns(object : Dns {
                override fun lookup(hostname: String): List<InetAddress> = ipv4First(Dns.SYSTEM.lookup(hostname))
            })
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
        val modern = own.build()
        // Quelques serveurs refusent (403) l'HTTP/1.1 : une seule nouvelle demande avec le protocole habituel
        return own.protocols(listOf(Protocol.HTTP_1_1)).addInterceptor { chain ->
            val r = chain.proceed(chain.request())
            if (r.code != 403 || !chain.request().isHttps) r
            else { r.close(); modern.newCall(chain.request()).execute() }
        }.build()
    }

    internal fun ipv4First(l: List<InetAddress>): List<InetAddress> = l.sortedBy { if (it is Inet4Address) 0 else 1 }
}
