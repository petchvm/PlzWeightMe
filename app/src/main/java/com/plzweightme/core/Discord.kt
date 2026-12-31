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

        /** No connection, or Discord is busy. */
        TRY_LATER,

        /** Discord didn't accept the message itself. */
        REFUSED,
    }

    private val LINK = Regex(
        """https://(ptb\.|canary\.)?discord(app)?\.com/api/(v\d+/)?webhooks/\d+/[\w-]+/?""",
    )

    fun isLink(text: String) = LINK.matches(text)

    /** Blocks until Discord answers, so not for the main thread. */
    fun send(link: String, json: String): Answer {
        val connection = try {
            // Without wait, Discord doesn't say if a message was dropped.
            URL(link.trimEnd('/') + "?wait=true").openConnection() as HttpURLConnection
        } catch (e: IOException) {
            return Answer.BAD_LINK
        }
        return try {
            connection.requestMethod = "POST"
            connection.connectTimeout = 15_000
            connection.readTimeout = 15_000
            connection.doOutput = true
            connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
            // The default one names the phone model.
            connection.setRequestProperty("User-Agent", "PlzWeightMe/1.0")
            connection.outputStream.use { it.write(json.toByteArray()) }
            when (connection.responseCode) {
                in 200..299 -> Answer.POSTED
                401, 403, 404 -> Answer.BAD_LINK
                429, in 500..599 -> Answer.TRY_LATER
                else -> Answer.REFUSED
            }
        } catch (e: IOException) {
            Answer.TRY_LATER
        } finally {
            connection.disconnect()
        }
    }
}
