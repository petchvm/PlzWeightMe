package com.plzweightme

import android.os.Handler
import android.os.Looper
import android.widget.Toast
import com.plzweightme.core.Discord
import com.plzweightme.core.Post
import com.plzweightme.ui.Card

/** Posts when the button is tapped. Outlives the screen, so turning the phone can't post twice. */
class Poster(private val app: App) {
    private val main = Handler(Looper.getMainLooper())

    var busy = false
        private set
    var onChange: (() -> Unit)? = null

    fun post(post: Post) {
        val link = app.prefs.webhook ?: return
        val thread = app.prefs.thread
        run({ Discord.send(link, thread, post.json, Card.png(post)) }) { sent ->
            if (sent.answer == Discord.Answer.DONE && sent.id != null) {
                app.undo.offer(app.getString(R.string.post_done)) { remove(link, thread, sent.id) }
            } else {
                say(sent.answer.text())
            }
        }
    }

    private fun remove(link: String, thread: String?, id: String) =
        run({ Discord.remove(link, thread, id) }) { answer ->
            say(
                when (answer) {
                    Discord.Answer.DONE -> R.string.remove_done
                    Discord.Answer.TRY_LATER -> R.string.remove_offline
                    else -> R.string.remove_refused
                },
            )
        }

    /** Asks Discord something in the background. One thing at a time. */
    private fun <T> run(ask: () -> T, done: (T) -> Unit) {
        if (busy) return
        busy = true
        onChange?.invoke()
        Thread {
            val answer = ask()
            main.post {
                busy = false
                onChange?.invoke()
                done(answer)
            }
        }.start()
    }

    private fun say(text: Int) = Toast.makeText(app, text, Toast.LENGTH_LONG).show()
}

fun Discord.Answer.text() = when (this) {
    Discord.Answer.DONE -> R.string.post_done
    Discord.Answer.BAD_LINK -> R.string.post_bad_link
    Discord.Answer.NEEDS_THREAD -> R.string.post_needs_thread
    Discord.Answer.BAD_THREAD -> R.string.post_bad_thread
    Discord.Answer.TRY_LATER -> R.string.post_try_later
    Discord.Answer.REFUSED -> R.string.post_refused
}
