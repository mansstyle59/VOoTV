package app.tvo.tv.player

/** Reconnaissance du français dans une piste audio (code de langue ou nom de piste), partagée par tous les lecteurs. */
object AudioLang {
    private val code = Regex("^(fr|fre|fra|fran|french|francais|français)([-_ ]|$)", RegexOption.IGNORE_CASE)
    private val label = Regex(
        "french|fran[cç]ais|francophone|\\bvff?\\b|\\bvfq\\b|\\bvfi\\b|\\bvf2\\b|true[ ._-]?french|\\bfr\\b|\\bfra\\b|\\bfre\\b|\\bfr[-_](fr|ca|be|ch)\\b|\uD83C\uDDEB\uD83C\uDDF7",
        RegexOption.IGNORE_CASE)

    fun isFrench(language: String?, name: String? = null): Boolean =
        code.containsMatchIn(language.orEmpty().trim()) || label.containsMatchIn(name.orEmpty())

    /** Langue renseignée et connue (ni vide, ni « und »). */
    fun isLabelled(language: String?): Boolean = language.orEmpty().trim().let { it.isNotEmpty() && !it.equals("und", true) && !it.equals("zxx", true) }
}
