package com.plzweightme.core

import com.sun.net.httpserver.HttpServer
import java.net.InetAddress
import java.net.InetSocketAddress
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DiscordTest {

    @Test
    fun `knows a webhook link`() {
        assertTrue(Discord.isLink("https://discord.com/api/webhooks/123456789/abc_DEF-123"))
        assertTrue(Discord.isLink("https://canary.discord.com/api/webhooks/123/abc"))
        assertTrue(Discord.isLink("https://discordapp.com/api/v10/webhooks/123/abc"))
        assertFalse(Discord.isLink("http://discord.com/api/webhooks/123/abc"))
        assertFalse(Discord.isLink("https://discord.com.example.com/api/webhooks/123/abc"))
        assertFalse(Discord.isLink("https://discord.com/channels/123/456"))
        assertFalse(Discord.isLink("https://discord.gg/abc"))
    }

    @Test
    fun `sends the message and understands the answer`() {
        val answers = mapOf(
            200 to Discord.Answer.POSTED,
            204 to Discord.Answer.POSTED,
            400 to Discord.Answer.REFUSED,
            401 to Discord.Answer.BAD_LINK,
            404 to Discord.Answer.BAD_LINK,
            429 to Discord.Answer.TRY_LATER,
            503 to Discord.Answer.TRY_LATER,
        )
        var code = 0
        var got = ""
        val server = HttpServer.create(InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0)
        server.createContext("/") {
            got = "${it.requestMethod} ${it.requestURI} " + it.requestBody.reader().readText()
            it.sendResponseHeaders(code, -1)
            it.close()
        }
        server.start()
        try {
            for ((status, answer) in answers) {
                code = status
                val link = "http://127.0.0.1:${server.address.port}/hook"
                assertEquals("$status", answer, Discord.send(link, """{"a":1}"""))
                assertEquals("""POST /hook?wait=true {"a":1}""", got)
            }
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun `asks to try later without a connection`() {
        assertEquals(Discord.Answer.TRY_LATER, Discord.send("http://127.0.0.1:1/hook", "{}"))
    }
}
