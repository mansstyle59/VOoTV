package app.tvo.tv.player

import okhttp3.OkHttpClient
import okhttp3.Request

/**
 * Analyse d'une source en arrière-plan : on lit seulement les premiers Ko du fichier (MKV) ou la liste des
 * pistes (HLS) pour savoir s'il y a une piste audio française, sans lancer la lecture.
 * Résultat : true = piste française présente, false = toutes les pistes ont une langue connue et aucune n'est française,
 * null = on ne peut pas savoir (MP4, pistes sans langue, fichier illisible…). Aucune erreur n'est jamais levée.
 */
object SourceProbe {
    private const val HEAD_BYTES = 393_216
    private class Aud(val lang: String, val name: String)

    fun hasFrench(http: OkHttpClient, url: String, headers: Map<String, String>): Boolean? = runCatching {
        if (url.substringBefore("?").endsWith(".m3u8", true)) hls(http, url, headers) else mkv(read(http, url, headers, true))
    }.getOrNull()

    private fun read(http: OkHttpClient, url: String, headers: Map<String, String>, range: Boolean): ByteArray? {
        val b = Request.Builder().url(url)
        headers.forEach { (k, v) -> if (!k.equals("Range", true)) b.header(k, v) }
        if (range) b.header("Range", "bytes=0-${HEAD_BYTES - 1}")
        http.newCall(b.build()).execute().use { r ->
            if (!r.isSuccessful) return null
            val s = r.body?.byteStream() ?: return null
            val buf = ByteArray(HEAD_BYTES); var n = 0
            while (n < buf.size) { val k = s.read(buf, n, buf.size - n); if (k < 0) break; n += k }
            return buf.copyOf(n)
        }
    }

    private fun verdict(auds: List<Aud>, complete: Boolean): Boolean? {
        if (auds.isEmpty()) return null
        if (auds.any { AudioLang.isFrench(it.lang, it.name) }) return true
        return if (complete && auds.all { AudioLang.isLabelled(it.lang) }) false else null
    }

    // ---- HLS : lignes #EXT-X-MEDIA:TYPE=AUDIO,LANGUAGE="fr",NAME="Français" ----
    private fun hls(http: OkHttpClient, url: String, headers: Map<String, String>): Boolean? {
        val text = read(http, url, headers, false)?.toString(Charsets.UTF_8) ?: return null
        val auds = text.lineSequence().filter { it.startsWith("#EXT-X-MEDIA") && "TYPE=AUDIO" in it }.map { l ->
            fun attr(k: String) = Regex("$k=\"([^\"]*)\"").find(l)?.groupValues?.get(1).orEmpty()
            Aud(attr("LANGUAGE"), attr("NAME"))
        }.toList()
        return verdict(auds, true)
    }

    // ---- Matroska (MKV) : éléments EBML Segment > Tracks > TrackEntry ----
    private fun idAt(b: ByteArray, p: Int): Pair<Long, Int>? {
        if (p >= b.size) return null
        val f = b[p].toInt() and 0xFF
        val len = when { f >= 0x80 -> 1; f >= 0x40 -> 2; f >= 0x20 -> 3; f >= 0x10 -> 4; else -> return null }
        if (p + len > b.size) return null
        var v = 0L
        for (i in 0 until len) v = (v shl 8) or (b[p + i].toLong() and 0xFF)
        return v to len
    }
    private fun sizeAt(b: ByteArray, p: Int): Pair<Long, Int>? {
        if (p >= b.size) return null
        val f = b[p].toInt() and 0xFF
        var len = 1; var mask = 0x80
        while (len <= 8 && (f and mask) == 0) { len++; mask = mask shr 1 }
        if (len > 8 || p + len > b.size) return null
        var v = (f and (mask - 1)).toLong()
        var ones = (f and (mask - 1)) == mask - 1
        for (i in 1 until len) { val x = b[p + i].toInt() and 0xFF; v = (v shl 8) or x.toLong(); if (x != 0xFF) ones = false }
        return (if (ones) -1L else v) to len
    }

    private fun mkv(b: ByteArray?): Boolean? {
        if (b == null || b.size < 64 || b[0] != 0x1A.toByte() || b[1] != 0x45.toByte() || b[2] != 0xDF.toByte() || b[3] != 0xA3.toByte()) return null
        var p = 0
        var inSegment = false
        while (p < b.size) {
            val (id, il) = idAt(b, p) ?: return null
            val (sz, sl) = sizeAt(b, p + il) ?: return null
            val start = p + il + sl
            when {
                id == 0x18538067L -> { inSegment = true; p = start; continue }           // Segment : on entre dedans
                id == 0x1654AE6BL && inSegment -> {                                         // Tracks
                    val truncated = sz < 0 || start + sz > b.size
                    val end = if (sz < 0) b.size else minOf(b.size.toLong(), start + sz).toInt()
                    return tracks(b, start, end, !truncated)
                }
                id == 0x1F43B675L -> return null                                            // Cluster : Tracks introuvable
            }
            if (sz < 0 || start + sz > b.size) return null
            p = (start + sz).toInt()
        }
        return null
    }

    private fun tracks(b: ByteArray, from: Int, end: Int, complete: Boolean): Boolean? {
        val auds = ArrayList<Aud>()
        var p = from
        while (p < end) {
            val (id, il) = idAt(b, p) ?: break
            val (sz, sl) = sizeAt(b, p + il) ?: break
            val start = p + il + sl
            if (sz < 0 || start + sz > end) break
            if (id == 0xAEL) entry(b, start, (start + sz).toInt())?.let { auds.add(it) }
            p = (start + sz).toInt()
        }
        return verdict(auds, complete)
    }

    /** Une piste (TrackEntry) : renvoie sa langue et son nom si c'est une piste audio. */
    private fun entry(b: ByteArray, from: Int, end: Int): Aud? {
        var type = -1L; var lang = ""; var bcp = ""; var name = ""
        var p = from
        while (p < end) {
            val (id, il) = idAt(b, p) ?: break
            val (sz, sl) = sizeAt(b, p + il) ?: break
            val start = p + il + sl
            if (sz < 0 || start + sz > end) break
            val e = (start + sz).toInt()
            when (id) {
                0x83L -> { var v = 0L; for (i in start until e) v = (v shl 8) or (b[i].toLong() and 0xFF); type = v }
                0x22B59CL -> lang = String(b, start, e - start, Charsets.UTF_8).trim('\u0000', ' ')
                0x22B59DL -> bcp = String(b, start, e - start, Charsets.UTF_8).trim('\u0000', ' ')
                0x536EL -> name = String(b, start, e - start, Charsets.UTF_8).trim('\u0000', ' ')
            }
            p = e
        }
        return if (type == 2L) Aud(bcp.ifEmpty { lang }, name) else null
    }
}
