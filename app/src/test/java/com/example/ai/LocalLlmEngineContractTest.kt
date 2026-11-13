package com.example.ai

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.ai.MediaPipeLlmEngine
import com.example.domain.ai.FinancialContextBuilder
import com.example.domain.ai.LlmModelStatus
import com.example.domain.ai.SubscriptionSummary
import com.example.domain.heuristics.DetectedSubscription
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LocalLlmEngineContractTest {

    private lateinit var context: Context
    private lateinit var modelsDir: File

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        modelsDir = File(context.filesDir, "llm_models")
        modelsDir.deleteRecursively()
    }

    @After
    fun tearDown() {
        modelsDir.deleteRecursively()
    }

    @Test
    fun `when no model installed status is NOT_INSTALLED and generateAnswer falls back deterministically`() = runTest {
        val engine = MediaPipeLlmEngine(context)
        assertEquals(LlmModelStatus.NOT_INSTALLED, engine.modelStatus.value)

        val finCtx = FinancialContextBuilder.build(
            transactions = emptyList(),
            accounts = emptyList(),
            categories = emptyList(),
            subscriptions = listOf(
                DetectedSubscription(
                    merchant = "Netflix",
                    averageAmount = 5_500.0,
                    currency = "KZT",
                    cycleDays = 30,
                    cycleDescription = "Ежемесячно",
                    occurrenceCount = 3
                )
            ),
            budgets = emptyList()
        )

        val response = engine.generateAnswer("Какая самая крупная подписка?", finCtx)
        assertTrue(response.isFallback)
        assertTrue(response.answer.contains("Netflix"))
        assertTrue(response.answer.contains("5 500"))
        engine.close()
    }

    @Test
    fun `loadModelFromUri fails cleanly on invalid uri and sets ERROR status`() = runTest {
        val engine = MediaPipeLlmEngine(context)
        val result = engine.loadModelFromUri("content://com.example.invalid/nonexistent.task")
        assertTrue(result.isFailure)
        assertEquals(LlmModelStatus.ERROR, engine.modelStatus.value)
        engine.close()
    }

    @Test
    fun `existing model file marks READY and gracefully falls back if native MediaPipe unavailable on JVM`() = runTest {
        modelsDir.mkdirs()
        File(modelsDir, "qwen2.5-test.task").writeText("dummy-model-bytes")

        val engine = MediaPipeLlmEngine(context)
        assertEquals(LlmModelStatus.READY, engine.modelStatus.value)

        val finCtx = FinancialContextBuilder.build(
            transactions = emptyList(),
            accounts = emptyList(),
            categories = emptyList(),
            subscriptions = emptyList(),
            budgets = emptyList()
        ).copy(
            subscriptions = listOf(
                SubscriptionSummary("Spotify", 2_490.0, "KZT", "Ежемесячно", "detected")
            )
        )

        val response = engine.generateAnswer("Какая самая крупная подписка?", finCtx)
        assertTrue(response.isFallback)
        assertTrue(response.answer.contains("Spotify"))
        engine.close()
    }
}
