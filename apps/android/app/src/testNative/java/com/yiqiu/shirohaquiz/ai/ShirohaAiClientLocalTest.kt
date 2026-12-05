package com.yiqiu.shirohaquiz.ai

import com.yiqiu.shirohaquiz.importer.model.Option
import com.yiqiu.shirohaquiz.importer.model.Question
import com.yiqiu.shirohaquiz.importer.model.QuestionImage
import com.yiqiu.shirohaquiz.importer.model.QuestionType
import java.io.Closeable
import java.net.InetAddress
import java.net.ServerSocket
import java.util.concurrent.Executors
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import okio.buffer
import okio.source
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** HTTP fixture restricted to loopback. No external credentials or provider. */
internal class LocalAiServer(
    requestLimit: Int = 1,
    reply: (Int) -> String = { """{"reply":"请先比较单位。","revisedAnalysis":"合成解析草稿"}""" }
) : Closeable {
    data class Request(val headers: List<String>, val body: JSONObject) {
        private val messages get() = body.getJSONArray("messages")
        val system get() = messages.getJSONObject(0).getString("content")
        val payload get() = JSONObject(messages.getJSONObject(1).getString("content"))
    }

    private val server = ServerSocket(0, 4, InetAddress.getByName("127.0.0.1"))
    private val executor = Executors.newSingleThreadExecutor()
    private val requests = LinkedBlockingQueue<Request>()
    val baseUrl = "http://127.0.0.1:${server.localPort}"

    init {
        executor.submit {
            repeat(requestLimit) { index ->
                server.accept().use { socket ->
                    socket.soTimeout = 5000
                    val reader = socket.getInputStream().source().buffer()
                    val headers = buildList {
                        while (true) {
                            val line = reader.readUtf8LineStrict()
                            if (line.isEmpty()) break
                            add(line)
                        }
                    }
                    val length = headers.first { it.startsWith("Content-Length:", true) }.substringAfter(':').trim().toLong()
                    requests.add(Request(headers, JSONObject(reader.readUtf8(length))))
                    val content = JSONObject().put("message", JSONObject().put("content", reply(index)))
                    val output = JSONObject().put("choices", JSONArray().put(content)).toString().toByteArray()
                    socket.getOutputStream().apply {
                        write("HTTP/1.1 200 OK\r\nContent-Type: application/json\r\nContent-Length: ${output.size}\r\nConnection: close\r\n\r\n".toByteArray())
                        write(output)
                        flush()
                    }
                }
            }
        }
    }

    fun nextRequest(waitMillis: Long = 5000): Request? = requests.poll(waitMillis, TimeUnit.MILLISECONDS)

    override fun close() {
        server.close()
        executor.shutdownNow()
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class ShirohaAiClientLocalTest {
    private val question = Question(id = "local-question-id", type = QuestionType.JUDGE,
        question = "合成题：判断导线是否导电。 ![图](https://image.invalid/PRIVATE-IMAGE)",
        options = listOf(Option("A", "对"), Option("B", "错")),
        answer = listOf("PRIVATE-ANSWER"), analysis = "PRIVATE-ANALYSIS",
        blankAnswers = listOf(listOf("PRIVATE-BLANK")),
        source = "PRIVATE-METADATA",
        images = listOf(QuestionImage(localPath = "/local/PRIVATE-IMAGE.png")))

    @Test fun realChatCompletionWithoutKeyUsesLocalEndpoint() {
        LocalAiServer(reply = { """{"ok":true,"message":"connected"}""" }).use { server ->
            val result = ShirohaAiClient.testConnection(server.baseUrl, "", "fake-local")
            assertTrue(result.contains("connected"))
            val request = requireNotNull(server.nextRequest())
            assertEquals("POST /v1/chat/completions HTTP/1.1", request.headers.first())
            assertFalse(request.headers.any { it.startsWith("Authorization:", true) })
            assertEquals("fake-local", request.body.getString("model"))
        }
    }

    @Test fun hintOmitsReferencesAndImagesEvenWhenCallersSupplyThem() {
        LocalAiServer().use { server ->
            val result = ShirohaAiClient.followUpSingleQuestion(server.baseUrl, "", "fake-local", question,
                userAnswer = listOf("PRIVATE-SELECTION"),
                initialAnalysis = AiSingleQuestionAnalysis("id", "PRIVATE-INITIAL", true, "draft", "HIGH", false, ""),
                currentAnalysisDraft = "PRIVATE-DRAFT",
                conversation = emptyList(), followUp = "从哪里开始？", hintOnly = true)
            assertEquals("请先比较单位。", result.reply)
            assertTrue(result.revisedAnalysis.isEmpty())
            val request = requireNotNull(server.nextRequest())
            assertTrue(request.system.contains("只给一步启发"))
            assertEquals("single_question_hint", request.payload.getString("task"))
            assertFalse(request.body.toString().contains("PRIVATE-"))
            assertFalse(request.body.toString().contains(question.id))
            val info = request.payload.getJSONObject("question")
            assertEquals(setOf("question", "options", "type", "hasUnsentImages", "questionId"), info.keys().asSequence().toSet())
            assertTrue(info.getBoolean("hasUnsentImages"))
        }
    }

    @Test fun reviewCanAskDirectlyAndReceivesNoImagesOrBankMetadata() {
        LocalAiServer().use { server ->
            val result = ShirohaAiClient.followUpSingleQuestion(server.baseUrl, "", "fake-local", question,
                conversation = emptyList(), followUp = "为什么这个答案成立？")
            assertEquals("合成解析草稿", result.revisedAnalysis)
            val request = requireNotNull(server.nextRequest())
            val payload = request.payload
            assertFalse(payload.has("initialAnalysis"))
            assertEquals("为什么这个答案成立？", payload.getString("followUp"))
            val info = payload.getJSONObject("question")
            assertEquals("PRIVATE-ANALYSIS", info.getString("analysis"))
            assertEquals("PRIVATE-ANSWER", info.getJSONArray("answer").getString(0))
            assertTrue(info.getBoolean("hasUnsentImages"))
            assertFalse(request.body.toString().contains("PRIVATE-IMAGE"))
            assertFalse(request.body.toString().contains("PRIVATE-METADATA"))
        }
    }

    @Test fun fakeTransportTimeoutReturnsReadableMessage() {
        LocalAiServer(reply = { Thread.sleep(30_000); "{\"reply\":\"late\"}" }).use { server ->
            val failure = runCatching {
                ShirohaAiClient.followUpSingleQuestion(server.baseUrl, "", "fake-local", question,
                    conversation = emptyList(), followUp = "给一步提示", hintOnly = true, timeoutSeconds = 15)
            }.exceptionOrNull()
            assertNotNull(server.nextRequest())
            assertTrue(failure?.cause is java.io.InterruptedIOException)
            assertTrue(failure?.message.orEmpty().contains("超时") || failure?.cause?.message == "timeout")
        }
    }
}
