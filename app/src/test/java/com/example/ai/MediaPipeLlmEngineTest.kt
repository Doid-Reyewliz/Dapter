package com.example.ai

import android.content.Context
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import com.example.data.ai.MediaPipeLlmEngine
import com.example.domain.ai.FinancialContextBuilder
import com.example.domain.ai.LlmModelStatus
import com.example.domain.heuristics.DetectedSubscription
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import java.io.File
import java.io.InputStream
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MediaPipeLlmEngineTest {

    private lateinit var context: Context
    private lateinit var modelsDir: File
    private lateinit var tempSourceDir: File

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        modelsDir = File(context.filesDir, "llm_models")
        modelsDir.deleteRecursively()
        tempSourceDir = File(context.cacheDir, "test_models")
        tempSourceDir.deleteRecursively()
        tempSourceDir.mkdirs()
    }

    @After
    fun tearDown() {
        modelsDir.deleteRecursively()
        tempSourceDir.deleteRecursively()
    }

    @Test
    fun `NOT_INSTALLED status falls back deterministically`() = runTest {
        val engine = MediaPipeLlmEngine(context)
        assertEquals(LlmModelStatus.NOT_INSTALLED, engine.modelStatus.value)

        val ctx = FinancialContextBuilder.build(
            transactions = emptyList(),
            accounts = emptyList(),
            categories = emptyList(),
            subscriptions = listOf(
                DetectedSubscription(
                    merchant = "Spotify",
                    averageAmount = 2_490.0,
                    currency = "KZT",
                    cycleDays = 30,
                    cycleDescription = "Ежемесячно",
                    occurrenceCount = 3
                )
            ),
            budgets = emptyList()
        )

        val response = engine.generateAnswer("Какая самая крупная подписка?", ctx)
        assertTrue(response.isFallback)
        assertTrue(response.answer.contains("Spotify"))
        engine.close()
    }

    @Test
    fun `invalid URI sets ERROR status and returns failure`() = runTest {
        val engine = MediaPipeLlmEngine(context)
        val result = engine.loadModelFromUri("content://com.example.invalid/missing.task")
        assertTrue(result.isFailure)
        assertEquals(LlmModelStatus.ERROR, engine.modelStatus.value)
        engine.close()
    }

    @Test
    fun `unsupported extension sets ERROR status and does not create model file`() = runTest {
        val badFile = File(tempSourceDir, "not_a_model.jpg").apply { writeText("hello") }
        val engine = MediaPipeLlmEngine(context)
        val result = engine.loadModelFromUri(Uri.fromFile(badFile).toString())
        assertTrue(result.isFailure)
        assertEquals(LlmModelStatus.ERROR, engine.modelStatus.value)
        assertTrue(modelsDir.listFiles().isNullOrEmpty())
        engine.close()
    }

    @Test
    fun `empty and corrupt files are cleaned up and set ERROR status`() = runTest {
        val emptyFile = File(tempSourceDir, "empty.task").apply { writeBytes(ByteArray(0)) }
        val engine = MediaPipeLlmEngine(context)

        val emptyResult = engine.loadModelFromUri(Uri.fromFile(emptyFile).toString())
        assertTrue(emptyResult.isFailure)
        assertEquals(LlmModelStatus.ERROR, engine.modelStatus.value)
        assertFalse(File(modelsDir, "empty.task").exists())
        assertFalse(File(modelsDir, "empty.task.tmp").exists())

        // Corrupt/non-MediaPipe bytes: createInferenceInstance fails on JVM, destFile must be deleted
        val corruptFile = File(tempSourceDir, "corrupt.task").apply { writeText("corrupt-bytes") }
        val corruptResult = engine.loadModelFromUri(Uri.fromFile(corruptFile).toString())
        assertTrue(corruptResult.isFailure)
        assertEquals(LlmModelStatus.ERROR, engine.modelStatus.value)
        assertFalse(File(modelsDir, "corrupt.task").exists())
        assertFalse(File(modelsDir, "corrupt.task.tmp").exists())

        engine.close()
    }

    @Test
    fun `CancellationException is propagated and cleans up tmp file`() = runTest {
        val uri = Uri.parse("content://com.example.test/slow_model.task")
        val startedLatch = CountDownLatch(1)
        val slowStream = object : InputStream() {
            private var calls = 0
            override fun read(): Int = -1
            override fun read(b: ByteArray, off: Int, len: Int): Int {
                calls++
                if (calls == 1) {
                    startedLatch.countDown()
                    b[off] = 42
                    return 1
                }
                Thread.sleep(50)
                b[off] = 42
                return 1
            }
        }
        Shadows.shadowOf(context.contentResolver).registerInputStream(uri, slowStream)

        val engine = MediaPipeLlmEngine(context, ioDispatcher = Dispatchers.IO)
        var caughtCancellation = false

        val deferred = async(Dispatchers.IO) {
            try {
                engine.loadModelFromUri(uri.toString())
            } catch (ce: CancellationException) {
                caughtCancellation = true
                throw ce
            }
        }

        assertTrue(startedLatch.await(3, TimeUnit.SECONDS))
        delay(20)
        deferred.cancelAndJoin()

        assertTrue(caughtCancellation)
        assertEquals(LlmModelStatus.NOT_INSTALLED, engine.modelStatus.value)
        assertFalse(File(modelsDir, "slow_model.task.tmp").exists())
        assertFalse(File(modelsDir, "slow_model.task").exists())
        engine.close()
    }

    @Test
    fun `close resets status safely when no model is on disk`() = runTest {
        val engine = MediaPipeLlmEngine(context)
        engine.close()
        assertEquals(LlmModelStatus.NOT_INSTALLED, engine.modelStatus.value)

        modelsDir.mkdirs()
        File(modelsDir, "valid.task").writeText("dummy")
        val engineWithModel = MediaPipeLlmEngine(context)
        assertEquals(LlmModelStatus.READY, engineWithModel.modelStatus.value)
        engineWithModel.close()
        assertEquals(LlmModelStatus.READY, engineWithModel.modelStatus.value)
    }
}
