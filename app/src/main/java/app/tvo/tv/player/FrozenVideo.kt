package app.tvo.tv.player

/**
 * Image figée alors que le son continue : le décodeur vidéo de la télé s'est bloqué (surtout en 4K).
 * Le lecteur ne le signale pas, car c'est le son qui fait avancer le film. On compte donc les images vraiment affichées.
 * Décisions seulement : le lecteur les applique.
 */
class FrozenVideo {
    enum class Step { None, Restart, Lighter }

    private var rendered = -1
    private var dropped = 0
    private var goodAt = 0L
    private val restarts = ArrayDeque<Long>()

    /**
     * À appeler toutes les 2 secondes.
     * @param playing lecture en cours avec une piste vidéo (pause et chargement ne comptent pas)
     * @param shown images affichées et [late] images jetées depuis le début
     */
    fun check(playing: Boolean, shown: Int, late: Int, now: Long): Step {
        val dShown = shown - rendered; val dLate = late - dropped
        val first = rendered < 0 || !playing || dShown < 0 // compteurs repartis de zéro après une relance
        rendered = if (playing) shown else -1; dropped = late
        // Quelques images au milieu d'une masse d'images jetées : c'est figé aussi pour celui qui regarde
        if (first || (dShown > 0 && dLate <= dShown * 4)) { goodAt = now; return Step.None }
        if (now - goodAt < FROZEN_MS) return Step.None
        goodAt = now; rendered = -1
        while (restarts.isNotEmpty() && now - restarts.first() > MEMORY_MS) restarts.removeFirst()
        if (restarts.size >= MAX_RESTARTS) { restarts.clear(); return Step.Lighter }
        restarts.addLast(now)
        return Step.Restart
    }

    fun reset() { rendered = -1; dropped = 0; restarts.clear() }

    companion object {
        const val FROZEN_MS = 6_000L
        const val MEMORY_MS = 10 * 60_000L
        /** Relances du décodeur en 10 minutes avant de passer à une source moins lourde. */
        const val MAX_RESTARTS = 2
    }
}
