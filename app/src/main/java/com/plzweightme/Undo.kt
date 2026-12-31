package com.plzweightme

import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.accessibility.AccessibilityManager

/** The last thing that can be taken back, for a few seconds. Outlives the screen, like [Poster]. */
class Undo(private val app: App) {
    private val main = Handler(Looper.getMainLooper())
    private val forget = Runnable { clear() }
    private var action: (() -> Unit)? = null

    /** What was done, or null if there is nothing to take back. */
    var text: String? = null
        private set
    var onChange: (() -> Unit)? = null

    fun offer(text: String, action: () -> Unit) {
        this.text = text
        this.action = action
        main.removeCallbacks(forget)
        main.postDelayed(forget, time())
        onChange?.invoke()
    }

    fun take() {
        val action = action ?: return
        action()
        clear()
    }

    private fun clear() {
        main.removeCallbacks(forget)
        text = null
        action = null
        onChange?.invoke()
    }

    /** Some people need more time, and can say so in the settings of newer phones. */
    private fun time(): Long {
        if (Build.VERSION.SDK_INT < 29) return TIME.toLong()
        val flags = AccessibilityManager.FLAG_CONTENT_TEXT or AccessibilityManager.FLAG_CONTENT_CONTROLS
        return app.getSystemService(AccessibilityManager::class.java).getRecommendedTimeoutMillis(TIME, flags).toLong()
    }

    private companion object {
        const val TIME = 10_000
    }
}
