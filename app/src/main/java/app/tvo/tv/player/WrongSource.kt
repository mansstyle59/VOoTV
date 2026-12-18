package app.tvo.tv.player

import android.app.Activity
import android.widget.Toast
import app.tvo.tv.Tvo
import app.tvo.tv.data.PlayRequest

/** Bouton « Ce n'est pas le bon film » des trois lecteurs : arrête la lecture, écarte la source pour cette vidéo, retour aux sources. */
object WrongSource {
    /** Vrai pendant la fermeture : le lecteur ne doit pas enregistrer la position d'un mauvais contenu. */
    @Volatile var skipSave = false

    fun label(req: PlayRequest) = if (req.type == "series") "Ce n'est pas le bon épisode" else "Ce n'est pas le bon film"
    fun available(req: PlayRequest) = req.type != "tv" && req.type != "channel"

    fun report(a: Activity, req: PlayRequest) {
        skipSave = true
        Tvo.store.markWrong(req.videoId, req.url)
        Tvo.store.clearLastStream(req.videoId) // « Reprendre » ne doit pas relancer le mauvais contenu
        Toast.makeText(a, "Source écartée. Choisis-en une autre.", Toast.LENGTH_LONG).show()
        a.finish()
    }
}
