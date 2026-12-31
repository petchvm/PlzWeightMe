package com.plzweightme

import android.os.Handler
import android.os.Looper
import android.widget.Toast
import com.plzweightme.core.Discord
import com.plzweightme.core.Post
import com.plzweightme.ui.Card
import java.time.LocalDate

/** Posts when the button is tapped. Outlives the screen, so turning the phone can't post twice. */
class Poster(private val app: App) {
    private val main = Handler(Looper.getMainLooper())

    var busy = false
        private set
    var onChange: (() -> Unit)? = null

    fun post() {
        val link = app.prefs.webhook ?: return
        if (busy) return
        val thread = app.prefs.thread
        val entries = app.store.all()
        val post = Post.of(entries, app.prefs.goal(entries), LocalDate.now())
        if (post == null) {
            say(R.string.post_nothing)
            return
        }
        busy = true
        onChange?.invoke()
        Thread {
            val answer = Discord.send(link, thread, post.json, Card.png(post))
            main.post {
                busy = false
                onChange?.invoke()
                say(answer.text())
            }
        }.start()
    }

    private fun say(text: Int) = Toast.makeText(app, text, Toast.LENGTH_LONG).show()
}

fun Discord.Answer.text() = when (this) {
    Discord.Answer.POSTED -> R.string.post_done
    Discord.Answer.BAD_LINK -> R.string.post_bad_link
    Discord.Answer.NEEDS_THREAD -> R.string.post_needs_thread
    Discord.Answer.BAD_THREAD -> R.string.post_bad_thread
    Discord.Answer.TRY_LATER -> R.string.post_try_later
    Discord.Answer.REFUSED -> R.string.post_refused
}
