package app.dapter.finance.benchmark

import android.os.Debug
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Content
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.RepetitionPenaltyConfig
import com.google.ai.edge.litertlm.SamplerConfig
import com.google.ai.edge.litertlm.SpeculativeDecodingConfig
import com.google.ai.edge.litertlm.SpeculativeDecodingMode
import com.google.ai.edge.litertlm.ThinkingConfig
import java.io.File
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Empirically benchmarks Gemma 4 E4B acceleration configurations on Pixel 10 Pro:
 * - GPU baseline (Speculative OFF)
 * - GPU + Speculative ADAPTIVE
 * - GPU + Speculative ON
 * - Backend.GOOGLE_TENSOR (if supported by model/device)
 * - GPU + visionBackend=GPU + audioBackend=CPU (multimodal encoder overhead)
 */
@RunWith(AndroidJUnit4::class)
class Gemma4AccelBenchmarkTest {

    private data class AccelVariant(
        val id: String,
        val buildConfig: (modelPath: String, cacheDir: String) -> EngineConfig,
    )

    @Test
    fun runAccelerationComparison() {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        val modelFile = File(ctx.noBackupFilesDir, "models/gemma-4-E4B-it.litertlm")
        assertTrue("Expected gemma-4-E4B-it.litertlm installed at ${modelFile.absolutePath}", modelFile.exists())

        val cacheDir = File(ctx.cacheDir, "litertlm_accel_bench").apply {
            deleteRecursively()
            mkdirs()
        }

        val prompts = listOf(
            "Какой у меня общий баланс? [ДАННЫЕ] Общий баланс: 505 000 KZT (Kaspi Gold 385 000, Halyk Black 120 000). [/ДАННЫЕ]",
            "Осы айда ең көп қай санатқа жұмсадым? [ДЕРЕКТЕР] Продукты: 32 700 KZT (51%), Кафе: 25 900 KZT (41%). [/ДЕРЕКТЕР]",
            "Compare my spending this month (63 100 KZT) with last month (43 800 KZT) in 2 short sentences.",
        )

        val variants = listOf(
            AccelVariant("gpu_baseline") { path, cache ->
                EngineConfig(
                    modelPath = path,
                    backend = Backend.GPU(),
                    maxNumTokens = 4096,
                    cacheDir = cache,
                    speculativeDecodingConfig = SpeculativeDecodingConfig(mode = SpeculativeDecodingMode.OFF),
                )
            },
            AccelVariant("gpu_spec_adaptive") { path, cache ->
                EngineConfig(
                    modelPath = path,
                    backend = Backend.GPU(),
                    maxNumTokens = 4096,
                    cacheDir = cache,
                    speculativeDecodingConfig = SpeculativeDecodingConfig(mode = SpeculativeDecodingMode.ADAPTIVE),
                )
            },
            AccelVariant("gpu_spec_on") { path, cache ->
                EngineConfig(
                    modelPath = path,
                    backend = Backend.GPU(),
                    maxNumTokens = 4096,
                    cacheDir = cache,
                    speculativeDecodingConfig = SpeculativeDecodingConfig(mode = SpeculativeDecodingMode.ON),
                )
            },
            AccelVariant("google_tensor") { path, cache ->
                EngineConfig(
                    modelPath = path,
                    backend = Backend.GOOGLE_TENSOR(),
                    maxNumTokens = 4096,
                    cacheDir = cache,
                )
            },
            AccelVariant("gpu_multimodal_va") { path, cache ->
                EngineConfig(
                    modelPath = path,
                    backend = Backend.GPU(),
                    visionBackend = Backend.GPU(),
                    audioBackend = Backend.CPU(),
                    maxNumTokens = 4096,
                    maxNumImages = 1,
                    cacheDir = cache,
                    speculativeDecodingConfig = SpeculativeDecodingConfig(mode = SpeculativeDecodingMode.OFF),
                )
            },
        )

        val results = JSONArray()
        for (variant in variants) {
            val variantCache = File(cacheDir, variant.id).apply { mkdirs() }
            val pssBefore = readPssKb()
            val obj = JSONObject().apply { put("id", variant.id) }
            var engine: Engine? = null
            try {
                val initStart = System.nanoTime()
                engine = Engine(variant.buildConfig(modelFile.absolutePath, variantCache.absolutePath))
                engine.initialize()
                val initMs = (System.nanoTime() - initStart) / 1_000_000L
                val pssAfterLoad = readPssKb()

                var totalTtft = 0L
                var totalDecode = 0L
                var totalChars = 0L
                var peakPss = pssAfterLoad
                val replies = JSONArray()

                for (prompt in prompts) {
                    val conv = engine.createConversation(
                        ConversationConfig(
                            systemInstruction = Contents.of("Отвечай кратко (1-2 предложения), строго по цифрам."),
                            samplerConfig = SamplerConfig(topK = 24, topP = 0.85, temperature = 0.2),
                            maxOutputToken = 200,
                            thinkingConfig = ThinkingConfig(enableThinking = false),
                        ),
                    )
                    try {
                        val t0 = System.nanoTime()
                        var tFirst = 0L
                        val sb = StringBuilder()
                        runBlocking {
                            withTimeout(60_000L) {
                                conv.sendMessageAsync(
                                    prompt,
                                    repetitionPenaltyConfig = RepetitionPenaltyConfig(repetitionPenalty = 1.05f, windowSize = 64),
                                ).collect { msg ->
                                    val txt = msg.contents.contents
                                        .filterIsInstance<Content.Text>()
                                        .joinToString("") { it.text }
                                    if (txt.isNotEmpty()) {
                                        if (tFirst == 0L) tFirst = System.nanoTime()
                                        sb.append(txt)
                                    }
                                }
                            }
                        }
                        val tEnd = System.nanoTime()
                        val ttft = if (tFirst > 0L) (tFirst - t0) / 1_000_000L else (tEnd - t0) / 1_000_000L
                        val dec = if (tFirst > 0L) ((tEnd - tFirst) / 1_000_000L).coerceAtLeast(1L) else 1L
                        totalTtft += ttft
                        totalDecode += dec
                        totalChars += sb.length
                        val p = readPssKb()
                        if (p > peakPss) peakPss = p
                        replies.put(sb.toString().trim().take(120))
                    } finally {
                        conv.close()
                    }
                }

                obj.put("status", "OK")
                obj.put("initMs", initMs)
                obj.put("avgTtftMs", totalTtft / prompts.size)
                obj.put("avgCharsPerSec", (totalChars * 1000.0) / totalDecode.coerceAtLeast(1L))
                obj.put("pssBeforeMb", pssBefore / 1024)
                obj.put("pssAfterLoadMb", pssAfterLoad / 1024)
                obj.put("peakPssMb", peakPss / 1024)
                obj.put("sampleReplies", replies)
                Log.i(
                    TAG,
                    "VARIANT=${variant.id} OK init=${initMs}ms avgTtft=${totalTtft / prompts.size}ms c/s=${String.format("%.1f", totalChars * 1000.0 / totalDecode.coerceAtLeast(1L))} peakPss=${peakPss / 1024}MB",
                )
            } catch (t: Throwable) {
                obj.put("status", "FAILED")
                obj.put("error", "${t::class.simpleName}: ${t.message}")
                Log.w(TAG, "VARIANT=${variant.id} FAILED: ${t::class.simpleName}: ${t.message}")
            } finally {
                try {
                    engine?.close()
                } catch (_: Throwable) {
                }
                variantCache.deleteRecursively()
            }
            results.put(obj)
        }

        cacheDir.deleteRecursively()
        val outDir = File(ctx.getExternalFilesDir(null) ?: ctx.filesDir, "benchmark_reports").apply { mkdirs() }
        val outFile = File(outDir, "gemma4_accel_ab.json")
        outFile.writeText(results.toString(2), Charsets.UTF_8)
        Log.i(TAG, "ACCEL_REPORT: ${outFile.absolutePath}")
    }

    private fun readPssKb(): Int {
        val mi = Debug.MemoryInfo()
        Debug.getMemoryInfo(mi)
        return mi.totalPss
    }

    companion object {
        private const val TAG = "Gemma4AccelBench"
    }
}
