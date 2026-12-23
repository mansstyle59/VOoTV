package app.tvo.tv.data

/**
 * Lecture du nom d'une source (texte libre des add-ons) pour en tirer des informations claires :
 * type de fichier, image, son, poids, partages. Rien n'est inventé : ce qui n'est pas écrit reste vide.
 */
class SourceInfo(
    val release: String, val video: List<String>, val audio: String, val size: String, val seeds: Int?, val file: String,
) {
    companion object {
        private val I = RegexOption.IGNORE_CASE
        private val EXPLICIT = Regex("(?<![0-9a-z])(2160|1080|720|576|480)\\s?[pi](?![a-z0-9])", I)
        private val BARE = Regex("(?<![0-9a-z])(2160|1080|720|576|480)(?![0-9a-z])(?!\\s?(?:MB|Mo|GB|Go|ms|kb))", I)
        private val UHD = Regex("(?<![0-9a-z])(4k(?:[ ._-]?light)?|uhd|ultra[ ._-]?hd|(?:3840|4096)\\s?[x×]\\s?\\d{4})(?![0-9a-z])", I)
        private val FHD = Regex("(?<![0-9a-z])(fhd|full\\s?hd)(?![0-9a-z])", I)
        private val SD = Regex("(?<![0-9a-z])sd(?![0-9a-z])", I)
        private val SIZE = Regex("(\\d+(?:[.,]\\d+)?)\\s?(TB|To|GB|Go|MB|Mo)\\b", I)
        private val SEEDS = Regex("(?:👤|👥|🌱|⬆️?|seeders?\\s*:?)\\s*(\\d+)", I)
        private val DV = Regex("dolby[ ._-]?vision|\\bdovi\\b|\\bdv\\b", I)
        private val HDR10P = Regex("hdr10(\\+|plus)", I)
        private val HDR = Regex("\\bhdr(10)?\\b", I)
        private val HEVC = Regex("hevc|x265|h[ .]?265", I)
        private val AVC = Regex("x264|h[ .]?264|\\bavc\\b", I)
        private val AV1 = Regex("\\bav1\\b", I)
        private val VC1 = Regex("\\bvc-?1\\b", I)
        private val CHANNELS = Regex("(?<![0-9])([257])[. ]([01])(?![0-9])")
        private val EMOJI = Regex("[\\x{1F000}-\\x{1FAFF}\\x{2600}-\\x{27BF}\\x{2B00}-\\x{2BFF}\\x{FE0F}\\x{200D}]")
        private val EXT = Regex("\\.(mkv|mp4|avi|m4v|ts|webm)$", I)
        private val SEP = Regex("(?<=\\w)[._](?=\\w)|(?<=\\w)\\.(?=\\[|\\()")
        private val RELEASES = listOf(
            Regex("remux", I) to "Remux", Regex("web[ ._-]?dl", I) to "WEB-DL", Regex("web[ ._-]?rip", I) to "WEBRip",
            Regex("hd[ ._-]?light|4k[ ._-]?light", I) to "HDLight", Regex("blu[ ._-]?ray|\\bbd[ ._-]?rip|\\bbr[ ._-]?rip", I) to "BluRay",
            Regex("dvd[ ._-]?rip|\\bdvd\\b", I) to "DVD", Regex("hdtv|tv[ ._-]?rip", I) to "TV", Regex("(?<![a-z])web(?![a-z])", I) to "WEB",
            Regex("(?<![a-z])(cam|hd[ ._-]?cam|telesync|hd[ ._-]?ts)(?![a-z])", I) to "Filmé en salle")

        private fun level(p: String) = when (p) { "2160" -> 4; "1080" -> 3; "720" -> 2; else -> 1 }

        /**
         * Qualité : 4 = 4K, 3 = 1080p, 2 = 720p, 1 = SD, 0 = inconnue.
         * Le nom du fichier (« 1080p ») passe avant l'étiquette de l'add-on (« 4K »), et un chiffre avant « UHD » :
         * un « UHD BluRay 1080p » est bien du 1080p.
         */
        fun quality(name: String, title: String): Int {
            for (t in listOf(title, name)) EXPLICIT.find(t)?.let { return level(it.groupValues[1]) }
            val all = "$title $name"
            BARE.find(all)?.let { return level(it.groupValues[1]) }
            return when { UHD.containsMatchIn(all) -> 4; FHD.containsMatchIn(all) -> 3; SD.containsMatchIn(all) -> 1; else -> 0 }
        }

        fun of(s: StreamItem): SourceInfo {
            val t = s.name + "\n" + s.title
            val video = buildList {
                if (DV.containsMatchIn(t)) add("Dolby Vision")
                if (HDR10P.containsMatchIn(t)) add("HDR10+") else if (HDR.containsMatchIn(t)) add("HDR")
                when { AV1.containsMatchIn(t) -> add("AV1"); HEVC.containsMatchIn(t) -> add("HEVC"); AVC.containsMatchIn(t) -> add("H.264"); VC1.containsMatchIn(t) -> add("VC-1") }
            }
            val codec = when {
                t.contains("atmos", true) -> "Dolby Atmos"
                t.contains("truehd", true) -> "TrueHD"
                Regex("dts[ ._:-]?x\\b", I).containsMatchIn(t) -> "DTS:X"
                Regex("dts[ ._-]?hd", I).containsMatchIn(t) -> "DTS-HD"
                Regex("\\bdts\\b", I).containsMatchIn(t) -> "DTS"
                Regex("e-?ac-?3|ddp|dd\\+", I).containsMatchIn(t) -> "Dolby Digital+"
                Regex("\\bac-?3\\b|\\bdd5", I).containsMatchIn(t) -> "Dolby Digital"
                Regex("\\baac", I).containsMatchIn(t) -> "AAC"
                else -> ""
            }
            val ch = CHANNELS.find(t)?.let { "${it.groupValues[1]}.${it.groupValues[2]}" }.orEmpty()
            val size = SIZE.find(t)?.let { m -> m.groupValues[1].replace(".", ",") + " " + when (m.groupValues[2].take(1).lowercase()) { "t" -> "To"; "g" -> "Go"; else -> "Mo" } }.orEmpty()
            val raw = s.title.lines().map { EMOJI.replace(it, " ").trim() }.firstOrNull { it.length > 3 && !it.equals(s.name.trim(), true) } ?: s.name.replace("\n", " ")
            return SourceInfo(
                release = RELEASES.firstOrNull { it.first.containsMatchIn(t) }?.second?.let { if (it == "Remux") "BluRay Remux" else it }.orEmpty(),
                video = video, audio = listOf(codec, ch).filter { it.isNotEmpty() }.joinToString(" "), size = size,
                seeds = SEEDS.find(t)?.groupValues?.get(1)?.toIntOrNull(),
                file = raw.replace(EXT, "").replace(SEP, " ").replace(Regex("\\s+"), " ").trim(),
            )
        }
    }
}
