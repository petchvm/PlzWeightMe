package com.plzweightme

import android.os.Handler
import android.os.Looper
import android.widget.Toast
import com.plzweightme.core.Discord
import com.plzweightme.core.Message
import com.plzweightme.core.Summary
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
        val entries = app.store.all()
        val summary = Summary.of(entries, LocalDate.now())
        if (summary == null) {
            say(R.string.post_nothing)
            return
        }
        val json = Message.json(summary, app.prefs.goal(entries))
        busy = true
        onChange?.invoke()
        Thread {
            val answer = Discord.send(link, json)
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
    Discord.Answer.TRY_LATER -> R.string.post_try_later
    Discord.Answer.REFUSED -> R.string.post_refused
}
