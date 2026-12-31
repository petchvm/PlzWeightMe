package com.plzweightme.ui

import android.app.Activity
import android.content.ClipData
import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import com.plzweightme.core.Post
import java.io.File
import java.io.FileNotFoundException

/** Opens Android's share menu with the card, for apps that can't be posted to directly. */
fun Activity.shareCard(post: Post, opened: () -> Unit) {
    val context = applicationContext
    Thread {
        val card = SharedCard.save(context, Card.png(post))
        runOnUiThread {
            opened()
            if (isFinishing || isDestroyed) return@runOnUiThread
            val send = Intent(Intent.ACTION_SEND)
                .setType(SharedCard.TYPE)
                .putExtra(Intent.EXTRA_STREAM, card)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            // The share menu needs this to show the card.
            send.clipData = ClipData.newRawUri(null, card)
            startActivity(Intent.createChooser(send, null))
        }
    }.start()
}

/** Lets the app that was picked in the share menu read the card, and no other app. */
class SharedCard : ContentProvider() {

    override fun onCreate() = true

    override fun getType(uri: Uri) = TYPE

    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
        if (mode != "r") throw FileNotFoundException("Read only")
        return ParcelFileDescriptor.open(file(uri), ParcelFileDescriptor.MODE_READ_ONLY)
    }

    override fun query(
        uri: Uri, columns: Array<out String>?, where: String?, values: Array<out String>?, order: String?,
    ): Cursor {
        val size = file(uri).length()
        val names = columns ?: arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE)
        return MatrixCursor(names, 1).apply {
            addRow(
                names.map {
                    when (it) {
                        OpenableColumns.DISPLAY_NAME -> Post.FILE
                        OpenableColumns.SIZE -> size
                        else -> null
                    }
                },
            )
        }
    }

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null

    override fun update(uri: Uri, values: ContentValues?, where: String?, args: Array<out String>?) = 0

    override fun delete(uri: Uri, where: String?, args: Array<out String>?) = 0

    private fun file(uri: Uri): File {
        val name = uri.lastPathSegment.orEmpty()
        if (!NAME.matches(name)) throw FileNotFoundException("$uri")
        return File(folder(requireNotNull(context)), name)
    }

    companion object {
        const val TYPE = "image/png"
        private val NAME = Regex("""\d+\.png""")

        private fun folder(context: Context) = File(context.cacheDir, "cards")

        /** Keeps only the newest card. Each has its own name, so apps don't show an old one. */
        fun save(context: Context, png: ByteArray): Uri {
            val folder = folder(context)
            folder.deleteRecursively()
            folder.mkdirs()
            val name = "${System.currentTimeMillis()}.png"
            File(folder, name).writeBytes(png)
            return Uri.parse("content://${context.packageName}.card/$name")
        }
    }
}
