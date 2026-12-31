package com.plzweightme.core

import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** Sends messages to a channel through its webhook link. */
object Discord {

    enum class Answer {
        POSTED,

        /** The link is wrong, or the webhook was deleted. Trying again won't help. */
        BAD_LINK,

        /** The channel is a forum, where a webhook can only post in a thread. */
        NEEDS_THREAD,

        /** The thread is locked, gone or in another channel than the webhook. */
        BAD_THREAD,

        /** No connection, or Discord is busy. */
        TRY_LATER,

        /** Discord didn't accept the message itself. */
        REFUSED,
    }

    private val LINK = Regex(
        """https://(ptb\.|canary\.)?discord(app)?\.com/api/(v\d+/)?webhooks/\d+/[\w-]+/?""",
    )

    /** What Copy Link gives for a thread or a message in it, what a browser shows, or just the ID. */
    private val THREAD = Regex(
        """(?:https://(?:ptb\.|canary\.)?discord(?:app)?\.com/channels/\d+/(?:\d+/threads/)?)?(\d{15,20})(?:/\d+)?/?""",
    )

    private val CODE = Regex(""""code":\s*(\d+)""")

    fun isLink(text: String) = LINK.matches(text)

    /** The ID of the thread, or null if the text doesn't lead to one. */
    fun threadId(text: String): String? = THREAD.matchEntire(text)?.groupValues?.get(1)

    /** Blocks until Discord answers, so not for the main thread. */
    fun send(link: String, thread: String?, json: String, png: ByteArray): Answer {
        val connection = try {
            // Without wait, Discord doesn't say if a message was dropped.
            val options = "?wait=true" + if (thread == null) "" else "&thread_id=$thread"
            URL(link.trimEnd('/') + options).openConnection() as HttpURLConnection
        } catch (e: IOException) {
            return Answer.BAD_LINK
        }
        return try {
            connection.requestMethod = "POST"
            connection.connectTimeout = 15_000
            connection.readTimeout = 15_000
            connection.doOutput = true
            connection.setRequestProperty("Content-Type", "multipart/form-data; boundary=$BOUNDARY")
            // The default one names the phone model.
            connection.setRequestProperty("User-Agent", "PlzWeightMe/1.0")
            connection.outputStream.use { it.write(form(json, png)) }
            val status = connection.responseCode
            when (status) {
                in 200..299 -> Answer.POSTED
                429, in 500..599 -> Answer.TRY_LATER
                else -> reason(connection) ?: if (status in BAD_LINK) Answer.BAD_LINK else Answer.REFUSED
            }
        } catch (e: IOException) {
            Answer.TRY_LATER
        } finally {
            connection.disconnect()
        }
    }

    /** The message and its picture, the way a web form uploads them. */
    private fun form(json: String, png: ByteArray): ByteArray {
        val start = "--$BOUNDARY\r\n" +
            "Content-Disposition: form-data; name=\"payload_json\"\r\n" +
            "Content-Type: application/json; charset=utf-8\r\n\r\n" +
            "$json\r\n--$BOUNDARY\r\n" +
            "Content-Disposition: form-data; name=\"files[0]\"; filename=\"${Post.FILE}\"\r\n" +
            "Content-Type: image/png\r\n\r\n"
        return start.toByteArray() + png + "\r\n--$BOUNDARY--\r\n".toByteArray()
    }

    private const val BOUNDARY = "PlzWeightMe-7d1f0c52b9e84a36"

    private val BAD_LINK = listOf(401, 403, 404)

    /** What Discord's own error code says about the thread, or null if it is about something else. */
    private fun reason(connection: HttpURLConnection): Answer? {
        val body = connection.errorStream?.use { it.reader().readText() } ?: return null
        return when (CODE.find(body)?.groupValues?.get(1)) {
            "220001" -> Answer.NEEDS_THREAD
            "10003", "160005" -> Answer.BAD_THREAD
            else -> null
        }
    }
}
