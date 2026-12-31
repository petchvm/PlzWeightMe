package com.plzweightme.core

import com.sun.net.httpserver.HttpServer
import java.net.InetAddress
import java.net.InetSocketAddress
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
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
    fun `finds the thread in what people copy`() {
        val id = "1234567890123456789"
        for (text in listOf(
            id,
            "https://discord.com/channels/987654321098765432/$id",
            "https://ptb.discord.com/channels/987654321098765432/$id/",
            "https://discord.com/channels/987654321098765432/$id/1111111111111111111",
            "https://discord.com/channels/987654321098765432/222222222222222222/threads/$id",
        )) {
            assertEquals(text, id, Discord.threadId(text))
        }
        for (text in listOf(
            "", "123", "my thread",
            "https://discord.com/channels/987654321098765432",
            "https://discord.com/api/webhooks/$id/abc",
            "https://example.com/channels/987654321098765432/$id",
        )) {
            assertNull(text, Discord.threadId(text))
        }
    }

    @Test
    fun `sends the message and understands the answer`() {
        val answers = listOf(
            Triple(200, "{}", Discord.Answer.DONE),
            Triple(204, "", Discord.Answer.DONE),
            Triple(400, """{"code": 50035}""", Discord.Answer.REFUSED),
            Triple(400, """{"message": "a", "code": 220001}""", Discord.Answer.NEEDS_THREAD),
            Triple(400, """{"message": "a", "code": 10003}""", Discord.Answer.BAD_THREAD),
            Triple(404, """{"message": "a", "code": 10003}""", Discord.Answer.BAD_THREAD),
            Triple(403, """{"message": "a", "code": 160005}""", Discord.Answer.BAD_THREAD),
            Triple(404, """{"message": "a", "code": 10015}""", Discord.Answer.BAD_LINK),
            Triple(401, "", Discord.Answer.BAD_LINK),
            Triple(404, "", Discord.Answer.BAD_LINK),
            Triple(429, "{}", Discord.Answer.TRY_LATER),
            Triple(503, "", Discord.Answer.TRY_LATER),
        )
        var code = 0
        var body = ""
        var got = ""
        var type = ""
        var form = ""
        val png = "picture".toByteArray()
        val server = HttpServer.create(InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0)
        server.createContext("/") {
            got = "${it.requestMethod} ${it.requestURI}"
            type = it.requestHeaders.getFirst("Content-Type").orEmpty()
            form = it.requestBody.reader().readText()
            it.sendResponseHeaders(code, if (body.isEmpty()) -1 else body.length.toLong())
            if (body.isNotEmpty()) it.responseBody.write(body.toByteArray())
            it.close()
        }
        server.start()
        try {
            val link = "http://127.0.0.1:${server.address.port}/hook"
            for ((status, text, answer) in answers) {
                code = status
                body = text
                assertEquals("$status $text", answer, Discord.send(link, null, """{"a":1}""", png).answer)
                assertEquals("POST /hook?wait=true", got)
            }
            val line = "--" + type.substringAfter("multipart/form-data; boundary=")
            val parts = form.split(line)
            assertEquals(4, parts.size)
            assertTrue(parts[1], parts[1].contains("name=\"payload_json\""))
            assertTrue(parts[1], parts[1].endsWith("\r\n\r\n{\"a\":1}\r\n"))
            assertTrue(parts[2], parts[2].contains("name=\"files[0]\"; filename=\"weight.png\""))
            assertTrue(parts[2], parts[2].endsWith("\r\n\r\npicture\r\n"))
            assertEquals("--\r\n", parts[3])

            Discord.send(link, "123", "{}", png)
            assertEquals("POST /hook?wait=true&thread_id=123", got)

            // The message has the ID it needs to remove it, between others.
            code = 200
            body = """{"attachments": [{"id": "5"}], "content": "}\"id\": \"6\"", "author": {"id": "7"}, "id": "42"}"""
            assertEquals("42", Discord.send(link, "123", "{}", png).id)
            body = "{}"
            assertNull(Discord.send(link, null, "{}", png).id)

            code = 204
            body = ""
            assertEquals(Discord.Answer.DONE, Discord.remove(link, "123", "42"))
            assertEquals("DELETE /hook/messages/42?thread_id=123", got)
            assertEquals(Discord.Answer.DONE, Discord.remove(link, null, "42"))
            assertEquals("DELETE /hook/messages/42", got)
            code = 404
            body = """{"message": "Unknown Message", "code": 10008}"""
            assertEquals(Discord.Answer.DONE, Discord.remove(link, null, "42"))
            body = """{"message": "Unknown Webhook", "code": 10015}"""
            assertEquals(Discord.Answer.BAD_LINK, Discord.remove(link, null, "42"))
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun `asks to try later without a connection`() {
        assertEquals(Discord.Answer.TRY_LATER, Discord.send("http://127.0.0.1:1/hook", null, "{}", ByteArray(0)).answer)
        assertEquals(Discord.Answer.TRY_LATER, Discord.remove("http://127.0.0.1:1/hook", null, "1"))
    }
}
