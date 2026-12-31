package com.plzweightme.ui

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.os.Build
import android.text.InputType
import android.text.format.DateFormat
import android.text.method.DigitsKeyListener
import android.view.WindowInsets
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import com.plzweightme.R
import com.plzweightme.app
import com.plzweightme.core.Entry
import com.plzweightme.core.Post
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Keeps the page clear of the status bar, the camera and the keyboard on Android 11 and newer. */
fun Activity.fitScreen() {
    if (Build.VERSION.SDK_INT < 30) return
    findViewById<android.view.View>(R.id.page).setOnApplyWindowInsetsListener { page, insets ->
        val edges = insets.getInsets(
            WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout() or WindowInsets.Type.ime(),
        )
        page.setPadding(edges.left, edges.top, edges.right, edges.bottom)
        insets
    }
}

/** The time the way this phone shows it, with 12 or 24 hours. */
fun Context.clock(time: LocalTime): String = time.format(
    DateTimeFormatter.ofPattern(if (DateFormat.is24HourFormat(this)) "HH:mm" else "h:mm a", Locale.ENGLISH),
)

/** A number keyboard that also takes a comma, which many countries use for decimals. */
fun EditText.weightInput() {
    inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
    keyListener = DigitsKeyListener.getInstance("0123456789.,")
    setRawInputType(InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL)
}

/**
 * Asks for one line of text. [save] returns null when it is fine, or what is wrong with it, and then
 * the question stays open.
 */
fun Activity.askText(
    title: Int,
    now: String,
    help: Int = 0,
    remove: (() -> Unit)? = null,
    setUp: EditText.() -> Unit,
    save: (String) -> Int?,
) {
    val input = EditText(this).apply {
        setText(now)
        setUp()
        imeOptions = EditorInfo.IME_ACTION_DONE
        selectAll()
    }
    val side = resources.getDimensionPixelSize(R.dimen.dialog_side)
    val frame = FrameLayout(this).apply {
        setPadding(side, side / 3, side, 0)
        addView(input)
    }
    val builder = AlertDialog.Builder(this)
        .setTitle(title)
        .setView(frame)
        .setPositiveButton(R.string.save, null)
        .setNegativeButton(R.string.cancel, null)
    if (help != 0) builder.setMessage(help)
    if (remove != null) builder.setNeutralButton(R.string.remove) { _, _ -> remove() }
    val box = builder.create()
    box.showTyping(input) {
        val wrong = save(input.text.toString())
        if (wrong == null) box.dismiss() else input.error = getString(wrong)
    }
}

/** Shows the box with the keyboard open. Save and the keyboard's own Done key both run [save]. */
fun AlertDialog.showTyping(input: EditText, save: () -> Unit) {
    window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE)
    show()
    input.requestFocus()
    getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener { save() }
    input.setOnEditorActionListener { _, action, _ ->
        if (action == EditorInfo.IME_ACTION_DONE) save()
        action == EditorInfo.IME_ACTION_DONE
    }
}

/** Shows the card that would be posted, because a post can't be missed by others. */
fun Activity.askToPost(post: Post, yes: () -> Unit): AlertDialog {
    val picture = ImageView(this).apply {
        setImageBitmap(Card.draw(post))
        adjustViewBounds = true
        contentDescription = post.words
    }
    val side = resources.getDimensionPixelSize(R.dimen.dialog_side)
    val frame = FrameLayout(this).apply {
        setPadding(side, side * 2 / 3, side, 0)
        addView(picture)
    }
    return AlertDialog.Builder(this)
        .setTitle(R.string.post_ask)
        .setView(frame)
        .setPositiveButton(R.string.post_yes) { _, _ -> yes() }
        .setNegativeButton(R.string.cancel, null)
        .show()
}

/** Deletes the weights, and offers to put them back. */
fun Activity.deleteWeights(entries: List<Entry>) {
    val app = app
    app.store.delete(entries)
    app.undo.offer(resources.getQuantityString(R.plurals.deleted, entries.size, entries.size)) {
        app.store.restore(entries)
    }
}
