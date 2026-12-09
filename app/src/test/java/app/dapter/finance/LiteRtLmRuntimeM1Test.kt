package app.dapter.finance

import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.core.content.pm.PackageInfoCompat
import androidx.test.core.app.ApplicationProvider
import app.dapter.finance.core.ai.context.AiContextRepository
import app.dapter.finance.core.ai.runtime.BackendMode
import app.dapter.finance.core.ai.runtime.LiteRtLmBackendDelegate
import app.dapter.finance.core.ai.runtime.LiteRtLmConversationHandle
import app.dapter.finance.core.ai.runtime.LiteRtLmEngineFactory
import app.dapter.finance.core.ai.runtime.LiteRtLmEngineHandle
import app.dapter.finance.core.ai.runtime.LiteRtLmServiceImpl
import app.dapter.finance.core.ai.runtime.LlmBackendDelegate
import app.dapter.finance.core.ai.runtime.LlmTurn
import app.dapter.finance.core.ai.runtime.LlmTurnRole
import app.dapter.finance.core.ai.runtime.StreamingThinkTagFilter
import app.dapter.finance.di.appModule
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Content
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.LiteRtLmJniException
import com.google.ai.edge.litertlm.Message
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.GlobalContext
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLog
import java.io.File
import java.nio.file.Files
import kotlin.time.Duration.Companion.minutes

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LiteRtLmRuntimeM1Test {

    @Before
    fun setUp() {
        ShadowLog.stream = System.out
        if (GlobalContext.getOrNull() != null) {
            stopKoin()
        }
    }

    @After
    fun tearDown() {
        if (GlobalContext.getOrNull() != null) {
            stopKoin()
        }
    }

    private fun isolatedFilesContext(base: Context, tempRoot: File): Context =
        object : ContextWrapper(base) {
            private val isolatedFilesDir = File(tempRoot, "files").apply { mkdirs() }
            private val isolatedCacheDir = File(tempRoot, "cache").apply { mkdirs() }
            override fun getFilesDir(): File = isolatedFilesDir
            override fun getCacheDir(): File = isolatedCacheDir
        }

    // -------------------------------------------------------------------------
    // 1. Production DI: no LocalSandboxLlmDelegate fallback, real error surfaced
    // -------------------------------------------------------------------------

    @Test
    fun appModule_doesNotUseLocalSandboxFallback_andSurfacesDiagnosticError() = runTest(timeout = 3.minutes) {
        val baseContext = ApplicationProvider.getApplicationContext<Context>()
        val tempRoot = Files.createTempDirectory("dapter-m1-di-test").toFile()
        try {
            val context = isolatedFilesContext(baseContext, tempRoot)
            val koinApp = startKoin {
                androidContext(context)
                modules(appModule)
            }

            val service = koinApp.koin.get<LiteRtLmServiceImpl>()
            val mode = service.loadModel(preferGpu = true)
            assertEquals(BackendMode.UNLOADED, mode)
            assertFalse(service.isModelLoadedInRam.value)

            val loadErr = service.lastError.value
            assertNotNull("Expected real diagnostic error on native init failure", loadErr)
            assertTrue("Diagnostic error should be non-blank", loadErr!!.isNotBlank())
            assertFalse(loadErr.contains("Локальный ассистент"))

            var thrown: Throwable? = null
            try {
                service.generateResponse(
                    systemPrompt = "SAFE_TO_SPEND: 5000 KZT",
                    userMessage = "Привет",
                )
            } catch (t: Throwable) {
                thrown = t
            }
            assertNotNull("Expected exception when local native runtime cannot load", thrown)
            assertFalse((thrown!!.message ?: "").contains("Локальный ассистент"))
            service.close()
        } finally {
            tempRoot.deleteRecursively()
        }
    }

    // -------------------------------------------------------------------------
    // 2. StreamingThinkTagFilter
    // -------------------------------------------------------------------------

    @Test
    fun streamingThinkTagFilter_stripsSingleMultiAndChunkSplitThinkTags_andPreservesLiteralLt() {
        // Single block + leading whitespace trimming before first visible content
        run {
            val f = StreamingThinkTagFilter()
            val out = f.push("  \n<think>internal reasoning</think>\n\nHello world") + f.flush()
            assertEquals("Hello world", out)
        }

        // Chunk-split <think> and </think> across tiny boundaries + multiple blocks
        run {
            val f = StreamingThinkTagFilter()
            val chunks = listOf(
                "<",
                "thi",
                "nk>",
                "secret 1",
                "</",
                "th",
                "ink>",
                "  First",
                " <TH",
                "INK>secret 2</Thi",
                "nk>Second",
            )
            val actual = buildString {
                chunks.forEach { append(f.push(it)) }
                append(f.flush())
            }
            assertEquals("First Second", actual)
        }

        // Literal '<' preserved in math expressions and trailing '<' flushed on EOF
        run {
            val f = StreamingThinkTagFilter()
            val out = buildString {
                append(f.push("2 < 5 and a <"))
                append(f.push(" b and c <"))
                append(f.flush())
            }
            assertEquals("2 < 5 and a < b and c <", out)
        }

        // Unclosed <think> block at EOF is discarded on flush()
        run {
            val f = StreamingThinkTagFilter()
            val out = f.push("Visible<think>unfinished thought") + f.flush()
            assertEquals("Visible", out)
        }
    }

    // -------------------------------------------------------------------------
    // 3. EngineConfig.cacheDir, ThinkingConfig(false), close order
    // -------------------------------------------------------------------------

    @Test
    fun liteRtLmBackendDelegate_passesCacheDir_thinkingDisabled_andClosesConversationBeforeEngine() = runTest {
        val baseContext = ApplicationProvider.getApplicationContext<Context>()
        val tempRoot = Files.createTempDirectory("dapter-m1-lifecycle").toFile()
        try {
            val context = isolatedFilesContext(baseContext, tempRoot)
            val modelFile = File(tempRoot, "fake-model.litertlm").apply { writeText("stub-weights") }

            val capturedEngineConfigs = mutableListOf<EngineConfig>()
            val capturedConversationConfigs = mutableListOf<ConversationConfig>()
            val closeOrder = mutableListOf<String>()

            val factory = LiteRtLmEngineFactory { config ->
                capturedEngineConfigs += config
                object : LiteRtLmEngineHandle {
                    override fun createConversation(config: ConversationConfig): LiteRtLmConversationHandle {
                        capturedConversationConfigs += config
                        return object : LiteRtLmConversationHandle {
                            private var alive = true
                            override fun isAlive(): Boolean = alive
                            override fun sendMessageAsync(userMessage: String): Flow<Message> = flow {
                                emit(Message.model("Ответ"))
                            }
                            override fun cancelProcess() {}
                            override fun close() {
                                alive = false
                                closeOrder += "conversation"
                            }
                        }
                    }

                    override fun close() {
                        closeOrder += "engine"
                    }
                }
            }

            val delegate = LiteRtLmBackendDelegate(
                context = context,
                defaultModelAssetPath = LiteRtLmBackendDelegate.DEFAULT_MODEL_ASSET_PATH,
                engineFactory = factory,
            )

            assertTrue(delegate.initGpu(modelFile.absolutePath))
            assertTrue(delegate.initCpu(modelFile.absolutePath))

            assertEquals(2, capturedEngineConfigs.size)
            capturedEngineConfigs.forEach { cfg ->
                assertNotNull(cfg.cacheDir)
                assertTrue("cacheDir=${cfg.cacheDir}", cfg.cacheDir!!.endsWith("litertlm"))
                assertTrue(File(cfg.cacheDir!!).isDirectory)
            }

            val reply = delegate.generate("System prompt", "Привет")
            assertEquals("Ответ", reply)
            assertEquals(1, capturedConversationConfigs.size)
            assertEquals(false, capturedConversationConfigs.first().thinkingConfig?.enableThinking)

            closeOrder.clear()
            delegate.unload()
            assertEquals(listOf("conversation", "engine"), closeOrder)
        } finally {
            tempRoot.deleteRecursively()
        }
    }

    // -------------------------------------------------------------------------
    // 4. Conversation reuse & recreation with initialMessages / reset / !isAlive
    // -------------------------------------------------------------------------

    @Test
    fun liteRtLmBackendDelegate_reusesConversationWhenPromptAndHistoryMatch_andRecreatesOnChangeOrReset() = runTest {
        val baseContext = ApplicationProvider.getApplicationContext<Context>()
        val tempRoot = Files.createTempDirectory("dapter-m1-reuse").toFile()
        try {
            val context = isolatedFilesContext(baseContext, tempRoot)
            val modelFile = File(tempRoot, "fake-model.litertlm").apply { writeText("stub-weights") }

            val createdConfigs = mutableListOf<ConversationConfig>()
            var forceNextDead = false

            val factory = LiteRtLmEngineFactory {
                object : LiteRtLmEngineHandle {
                    override fun createConversation(config: ConversationConfig): LiteRtLmConversationHandle {
                        createdConfigs += config
                        val convIndex = createdConfigs.size
                        return object : LiteRtLmConversationHandle {
                            private var alive = true
                            override fun isAlive(): Boolean = alive && !forceNextDead
                            override fun sendMessageAsync(userMessage: String): Flow<Message> = flow {
                                emit(Message.model("Reply#$convIndex:$userMessage"))
                            }
                            override fun cancelProcess() {}
                            override fun close() {
                                alive = false
                            }
                        }
                    }

                    override fun close() {}
                }
            }

            val delegate = LiteRtLmBackendDelegate(
                context = context,
                defaultModelAssetPath = LiteRtLmBackendDelegate.DEFAULT_MODEL_ASSET_PATH,
                engineFactory = factory,
            )
            assertTrue(delegate.initCpu(modelFile.absolutePath))

            // Turn 1: creates Conversation #1
            val turn1 = delegate.generateStream("SysA", emptyList(), "Hi").toList().joinToString("")
            assertEquals("Reply#1:Hi", turn1)
            assertEquals(1, createdConfigs.size)

            // Turn 2 with matching systemPrompt + history [Hi -> Reply#1:Hi]: reuses Conversation #1!
            val historyAfter1 = listOf(
                LlmTurn(LlmTurnRole.USER, "Hi"),
                LlmTurn(LlmTurnRole.ASSISTANT, "Reply#1:Hi"),
            )
            val turn2 = delegate.generateStream("SysA", historyAfter1, "How much?").toList().joinToString("")
            assertEquals("Reply#1:How much?", turn2)
            assertEquals(1, createdConfigs.size)

            // Turn 3 with changed systemPrompt -> recreates Conversation #2 with initialMessages
            val historyAfter2 = historyAfter1 + listOf(
                LlmTurn(LlmTurnRole.USER, "How much?"),
                LlmTurn(LlmTurnRole.ASSISTANT, "Reply#1:How much?"),
            )
            val turn3 = delegate.generateStream("SysB", historyAfter2, "Next").toList().joinToString("")
            assertEquals("Reply#2:Next", turn3)
            assertEquals(2, createdConfigs.size)
            assertEquals(4, createdConfigs[1].initialMessages.size)
            assertEquals(com.google.ai.edge.litertlm.Role.USER, createdConfigs[1].initialMessages[0].role)
            assertEquals(com.google.ai.edge.litertlm.Role.MODEL, createdConfigs[1].initialMessages[1].role)

            // Explicit resetConversation() -> recreates Conversation #3
            delegate.resetConversation()
            val turn4 = delegate.generateStream("SysB", emptyList(), "Fresh").toList().joinToString("")
            assertEquals("Reply#3:Fresh", turn4)
            assertEquals(3, createdConfigs.size)

            // !isAlive() -> recreates Conversation #4
            forceNextDead = true
            val turn5 = delegate.generateStream(
                "SysB",
                listOf(LlmTurn(LlmTurnRole.USER, "Fresh"), LlmTurn(LlmTurnRole.ASSISTANT, "Reply#3:Fresh")),
                "Again",
            ).toList().joinToString("")
            assertEquals("Reply#4:Again", turn5)
            assertEquals(4, createdConfigs.size)
        } finally {
            tempRoot.deleteRecursively()
        }
    }

    // -------------------------------------------------------------------------
    // 5. Content.Text extraction, thought channel ignore, cancelProcess()
    // -------------------------------------------------------------------------

    @Test
    fun liteRtLmBackendDelegate_extractsContentText_ignoresThoughtChannel_andCancelsProcessOnFlowCancel() = runTest {
        val baseContext = ApplicationProvider.getApplicationContext<Context>()
        val tempRoot = Files.createTempDirectory("dapter-m1-stream").toFile()
        try {
            val context = isolatedFilesContext(baseContext, tempRoot)
            val modelFile = File(tempRoot, "fake-model.litertlm").apply { writeText("stub-weights") }

            var cancelCount = 0
            val factory = LiteRtLmEngineFactory {
                object : LiteRtLmEngineHandle {
                    override fun createConversation(config: ConversationConfig): LiteRtLmConversationHandle {
                        return object : LiteRtLmConversationHandle {
                            override fun isAlive(): Boolean = true
                            override fun sendMessageAsync(userMessage: String): Flow<Message> = flow {
                                // Thought channel message must be ignored
                                emit(
                                    Message.model(
                                        contents = Contents.of(emptyList()),
                                        channels = mapOf("thought" to "internal hidden thoughts"),
                                    ),
                                )
                                // Multi-part Content.Text must join without ", "
                                emit(
                                    Message.model(
                                        contents = Contents.of(
                                            Content.Text("Hello "),
                                            Content.Text("world"),
                                        ),
                                    ),
                                )
                                if (userMessage == "TestCancel") {
                                    kotlinx.coroutines.awaitCancellation()
                                }
                                emit(Message.model("!"))
                            }

                            override fun cancelProcess() {
                                cancelCount++
                            }

                            override fun close() {}
                        }
                    }

                    override fun close() {}
                }
            }

            val delegate = LiteRtLmBackendDelegate(
                context = context,
                defaultModelAssetPath = LiteRtLmBackendDelegate.DEFAULT_MODEL_ASSET_PATH,
                engineFactory = factory,
            )
            assertTrue(delegate.initCpu(modelFile.absolutePath))

            val fullChunks = delegate.generateStream("Sys", emptyList(), "Test").toList()
            assertEquals(listOf("Hello world", "!"), fullChunks)
            assertEquals(0, cancelCount)

            // Early cancellation (.take(1)) must invoke cancelProcess()
            val firstOnly = delegate.generateStream("Sys", emptyList(), "TestCancel").take(1).toList()
            assertEquals(listOf("Hello world"), firstOnly)
            assertEquals(1, cancelCount)
        } finally {
            tempRoot.deleteRecursively()
        }
    }

    // -------------------------------------------------------------------------
    // 6. Context overflow recovery by trimming history
    // -------------------------------------------------------------------------

    @Test
    fun liteRtLmBackendDelegate_recoversFromContextOverflowByTrimmingHistory() = runTest {
        val baseContext = ApplicationProvider.getApplicationContext<Context>()
        val tempRoot = Files.createTempDirectory("dapter-m1-overflow").toFile()
        try {
            val context = isolatedFilesContext(baseContext, tempRoot)
            val modelFile = File(tempRoot, "fake-model.litertlm").apply { writeText("stub-weights") }

            val capturedHistorySizes = mutableListOf<Int>()
            var closedCount = 0

            val factory = LiteRtLmEngineFactory {
                object : LiteRtLmEngineHandle {
                    override fun createConversation(config: ConversationConfig): LiteRtLmConversationHandle {
                        val initSize = config.initialMessages.size
                        capturedHistorySizes += initSize
                        return object : LiteRtLmConversationHandle {
                            private var alive = true
                            override fun isAlive(): Boolean = alive
                            override fun sendMessageAsync(userMessage: String): Flow<Message> = flow {
                                if (initSize > 2) {
                                    throw LiteRtLmJniException("FAILED_PRECONDITION: KV cache context overflow")
                                }
                                emit(Message.model("Recovered reply"))
                            }
                            override fun cancelProcess() {}
                            override fun close() {
                                alive = false
                                closedCount++
                            }
                        }
                    }

                    override fun close() {}
                }
            }

            val delegate = LiteRtLmBackendDelegate(
                context = context,
                defaultModelAssetPath = LiteRtLmBackendDelegate.DEFAULT_MODEL_ASSET_PATH,
                engineFactory = factory,
            )
            assertTrue(delegate.initCpu(modelFile.absolutePath))

            val longHistory = listOf(
                LlmTurn(LlmTurnRole.USER, "u1"),
                LlmTurn(LlmTurnRole.ASSISTANT, "a1"),
                LlmTurn(LlmTurnRole.USER, "u2"),
                LlmTurn(LlmTurnRole.ASSISTANT, "a2"),
                LlmTurn(LlmTurnRole.USER, "u3"),
                LlmTurn(LlmTurnRole.ASSISTANT, "a3"),
            )
            val result = delegate.generateStream("Sys", longHistory, "u4").toList().joinToString("")
            assertEquals("Recovered reply", result)
            assertEquals(listOf(6, 2), capturedHistorySizes)
            assertEquals(1, closedCount)
        } finally {
            tempRoot.deleteRecursively()
        }
    }

    // -------------------------------------------------------------------------
    // 7. Single non-thinking asset check & atomic extraction freshness
    // -------------------------------------------------------------------------

    @Test
    fun bundledModelAsset_isSingleGemma3_andExtractAssetModelIfNeededIsAtomicAndVerifiesFreshness() {
        val baseContext = ApplicationProvider.getApplicationContext<Context>()
        val modelFiles = baseContext.assets.list("models")?.toList().orEmpty()
        assertEquals(
            "Expected exactly one .litertlm model asset in assets/models/",
            listOf("gemma3-1b-it-int4.litertlm"),
            modelFiles,
        )
        assertEquals(
            "models/gemma3-1b-it-int4.litertlm",
            LiteRtLmBackendDelegate.DEFAULT_MODEL_ASSET_PATH,
        )
        assertEquals(
            LiteRtLmBackendDelegate.DEFAULT_MODEL_ASSET_PATH,
            LiteRtLmServiceImpl.DEFAULT_LOCAL_MODEL_PATH,
        )

        val expectedSize = 584_417_280L

        val tempRoot = Files.createTempDirectory("dapter-m1-extract").toFile()
        try {
            val context = isolatedFilesContext(baseContext, tempRoot)
            val modelsDir = File(context.filesDir, "models").apply { mkdirs() }
            val legacyModel = File(modelsDir, "qwen2.5-1.5b-instruct-q8.litertlm").apply { writeText("stale") }
            val legacyMeta = File(modelsDir, "qwen2.5-1.5b-instruct-q8.litertlm.meta").apply { writeText("stale") }
            val stalePart = File(modelsDir, "gemma3-1b-it-int4.litertlm.123.part").apply { writeText("partial") }

            val delegate = LiteRtLmBackendDelegate(context = context)

            // 1. Fresh atomic extraction via openFd().createInputStream() without JVM heap OOM
            val extracted = delegate.extractAssetModelIfNeeded(LiteRtLmBackendDelegate.DEFAULT_MODEL_ASSET_PATH)
            assertNotNull("Extraction failed: ${delegate.lastDiagnosticError()}", extracted)
            assertEquals(expectedSize, extracted!!.length())
            assertFalse("Legacy model should be pruned", legacyModel.exists())
            assertFalse("Legacy meta should be pruned", legacyMeta.exists())
            assertFalse("Stale part file should be pruned", stalePart.exists())

            val pkgVersion = PackageInfoCompat.getLongVersionCode(
                context.packageManager.getPackageInfo(context.packageName, 0),
            )
            val metaFile = File(modelsDir, "gemma3-1b-it-int4.litertlm.meta")
            assertTrue(metaFile.isFile)
            assertEquals(
                "${LiteRtLmBackendDelegate.DEFAULT_MODEL_ASSET_PATH}|$expectedSize|$pkgVersion",
                metaFile.readText().trim(),
            )

            // 2. Cache hit preserves file timestamp when size & version stamp match
            val firstModified = extracted.lastModified()
            val cached = delegate.extractAssetModelIfNeeded(LiteRtLmBackendDelegate.DEFAULT_MODEL_ASSET_PATH)
            assertNotNull(cached)
            assertEquals(firstModified, cached!!.lastModified())

            // 3. Version mismatch in .meta triggers re-extraction
            metaFile.writeText("${LiteRtLmBackendDelegate.DEFAULT_MODEL_ASSET_PATH}|$expectedSize|99999")
            extracted.writeText("corrupted-short")
            val reextracted = delegate.extractAssetModelIfNeeded(LiteRtLmBackendDelegate.DEFAULT_MODEL_ASSET_PATH)
            assertNotNull(reextracted)
            assertEquals(expectedSize, reextracted!!.length())
            assertEquals(
                "${LiteRtLmBackendDelegate.DEFAULT_MODEL_ASSET_PATH}|$expectedSize|$pkgVersion",
                metaFile.readText().trim(),
            )

            // 4. Missing asset records real diagnostic error
            val missing = delegate.extractAssetModelIfNeeded("models/does-not-exist.litertlm")
            assertNull(missing)
            assertNotNull(delegate.lastDiagnosticError())
        } finally {
            tempRoot.deleteRecursively()
        }
    }

    // -------------------------------------------------------------------------
    // 8. LiteRtLmServiceImpl.generateResponseStream mutex & error propagation
    // -------------------------------------------------------------------------

    @Test
    fun liteRtLmServiceImpl_generateResponseStream_holdsMutexAgainstConcurrentUnload_andSurfacesFalseInitDiagnostics() = runTest {
        // Part A: stream holds mutex against concurrent unloadModelNow() and forwards history + reset
        val capturedHistories = mutableListOf<List<LlmTurn>>()
        var resetCalled = 0
        var unloaded = false

        val slowStreamDelegate = object : LlmBackendDelegate {
            override suspend fun initGpu(modelPath: String): Boolean = false
            override suspend fun initCpu(modelPath: String): Boolean = true
            override suspend fun generate(systemPrompt: String, userMessage: String): String = "unused"
            override fun generateStream(
                systemPrompt: String,
                history: List<LlmTurn>,
                userMessage: String,
            ): Flow<String> = flow {
                capturedHistories += history
                emit("Part1 ")
                delay(1_000L)
                check(!unloaded) { "Model unloaded during active stream!" }
                emit("Part2")
            }

            override suspend fun resetConversation() {
                resetCalled++
            }

            override suspend fun unload() {
                unloaded = true
            }
        }

        val scope = CoroutineScope(coroutineContext + SupervisorJob())
        val service = LiteRtLmServiceImpl(backendDelegate = slowStreamDelegate, scope = scope)
        service.loadModel(preferGpu = true)

        val history = listOf(LlmTurn(LlmTurnRole.USER, "prev"), LlmTurn(LlmTurnRole.ASSISTANT, "ans"))
        val streamedChunks = mutableListOf<String>()
        val streamJob = async {
            service.generateResponseStream("Sys", history, "Now").toList(streamedChunks)
        }

        advanceTimeBy(500L)
        runCurrent()
        assertTrue(service.isGenerating.value)

        val unloadJob = launch { service.unloadModelNow() }
        runCurrent()
        assertFalse("unloadModelNow() must wait for stream mutex", unloaded)

        advanceTimeBy(600L)
        runCurrent()
        streamJob.await()
        unloadJob.join()

        assertEquals(listOf("Part1 ", "Part2"), streamedChunks)
        assertEquals(listOf(history), capturedHistories)
        assertTrue(unloaded)
        assertFalse(service.isGenerating.value)

        service.resetConversation()
        assertEquals(1, resetCalled)
        service.close()

        // Part B: initGpu/initCpu returning false surfaces lastDiagnosticError()
        val falseInitDelegate = object : LlmBackendDelegate {
            override suspend fun initGpu(modelPath: String): Boolean = false
            override suspend fun initCpu(modelPath: String): Boolean = false
            override suspend fun generate(systemPrompt: String, userMessage: String): String = ""
            override suspend fun unload() = Unit
            override fun lastDiagnosticError(): String = "Simulated asset missing error"
        }
        val failingService = LiteRtLmServiceImpl(backendDelegate = falseInitDelegate, scope = scope)
        val failMode = failingService.loadModel(preferGpu = true)
        assertEquals(BackendMode.UNLOADED, failMode)
        val err = failingService.lastError.value
        assertNotNull(err)
        assertTrue("Expected diagnostic in '$err'", err!!.contains("Simulated asset missing error"))
        failingService.close()
    }

    // -------------------------------------------------------------------------
    // 9. Iteration 2 Regression Tests (Challenger 1: B5, B6, B1, A4)
    // -------------------------------------------------------------------------

    @Test
    fun liteRtLmBackendDelegate_createConversationJniOverflow_retriesTrimmedHistory_andSurfacesUnrecoverableDiagnostic() = runTest {
        val baseContext = ApplicationProvider.getApplicationContext<Context>()
        val tempRoot = Files.createTempDirectory("dapter-m1-b5").toFile()
        try {
            val context = isolatedFilesContext(baseContext, tempRoot)
            val modelFile = File(tempRoot, "fake-model.litertlm").apply { writeText("stub-weights") }

            val attemptSizes = mutableListOf<Int>()
            var failAll = false

            val factory = LiteRtLmEngineFactory {
                object : LiteRtLmEngineHandle {
                    override fun createConversation(config: ConversationConfig): LiteRtLmConversationHandle {
                        val initSize = config.initialMessages.size
                        attemptSizes += initSize
                        if (failAll || initSize > 2) {
                            throw LiteRtLmJniException("FAILED_PRECONDITION: initialMessages overflow")
                        }
                        return object : LiteRtLmConversationHandle {
                            private var alive = true
                            override fun isAlive(): Boolean = alive
                            override fun sendMessageAsync(userMessage: String): Flow<Message> = flow {
                                emit(Message.model("Recovered after createConversation overflow"))
                            }
                            override fun cancelProcess() {}
                            override fun close() {
                                alive = false
                            }
                        }
                    }

                    override fun close() {}
                }
            }

            val delegate = LiteRtLmBackendDelegate(
                context = context,
                defaultModelAssetPath = LiteRtLmBackendDelegate.DEFAULT_MODEL_ASSET_PATH,
                engineFactory = factory,
            )
            assertTrue(delegate.initCpu(modelFile.absolutePath))

            val sixTurns = listOf(
                LlmTurn(LlmTurnRole.USER, "u1"),
                LlmTurn(LlmTurnRole.ASSISTANT, "a1"),
                LlmTurn(LlmTurnRole.USER, "u2"),
                LlmTurn(LlmTurnRole.ASSISTANT, "a2"),
                LlmTurn(LlmTurnRole.USER, "u3"),
                LlmTurn(LlmTurnRole.ASSISTANT, "a3"),
            )

            // Part A: createConversation overflow recovers on retry with takeLast(2)
            val recovered = delegate.generateStream("Sys", sixTurns, "u4").toList().joinToString("")
            assertEquals("Recovered after createConversation overflow", recovered)
            assertEquals(listOf(6, 2), attemptSizes)
            assertNull(delegate.lastDiagnosticError())

            // Part B: unrecoverable createConversation overflow logs Log.e and populates lastDiagnosticError()
            attemptSizes.clear()
            failAll = true
            ShadowLog.clear()

            var thrown: Throwable? = null
            try {
                delegate.generateStream("Sys", sixTurns, "u5").toList()
            } catch (t: Throwable) {
                thrown = t
            }
            assertTrue("Expected LiteRtLmJniException, got $thrown", thrown is LiteRtLmJniException)
            assertEquals(listOf(6, 2), attemptSizes)

            val diagnostic = delegate.lastDiagnosticError()
            assertNotNull("Expected lastDiagnosticError() to be populated", diagnostic)
            assertTrue(
                "Expected overflow message in '$diagnostic'",
                diagnostic!!.contains("FAILED_PRECONDITION: initialMessages overflow"),
            )
            val errorLogs = ShadowLog.getLogsForTag("LiteRtLmBackendDelegate")
                .filter { it.type == Log.ERROR }
            assertTrue(
                "Expected Log.e to record createConversation failure, logs=$errorLogs",
                errorLogs.any { it.msg.contains("FAILED_PRECONDITION: initialMessages overflow") },
            )
        } finally {
            tempRoot.deleteRecursively()
        }
    }

    @Test
    fun extractAssetModelIfNeeded_nonexistentAsset_preservesPreviouslyExtractedValidModelAndMeta() {
        val baseContext = ApplicationProvider.getApplicationContext<Context>()
        val tempRoot = Files.createTempDirectory("dapter-m1-b6").toFile()
        try {
            val context = isolatedFilesContext(baseContext, tempRoot)
            val modelsDir = File(context.filesDir, "models").apply { mkdirs() }
            val existingModel = File(modelsDir, "gemma3-1b-it-int4.litertlm").apply {
                writeText("valid-extracted-weights")
            }
            val existingMeta = File(modelsDir, "gemma3-1b-it-int4.litertlm.meta").apply {
                writeText("models/gemma3-1b-it-int4.litertlm|${existingModel.length()}|1")
            }

            val delegate = LiteRtLmBackendDelegate(context = context)
            val missing = delegate.extractAssetModelIfNeeded("models/nonexistent-other.litertlm")

            assertNull(missing)
            assertNotNull(delegate.lastDiagnosticError())
            assertTrue("Previously extracted model must remain intact", existingModel.exists())
            assertTrue("Previously extracted .meta must remain intact", existingMeta.exists())
            assertEquals("valid-extracted-weights", existingModel.readText())
        } finally {
            tempRoot.deleteRecursively()
        }
    }

    @Test
    fun liteRtLmBackendDelegate_reusesConversationWhenCallerPassesUntrimmedStreamedHistory() = runTest {
        val baseContext = ApplicationProvider.getApplicationContext<Context>()
        val tempRoot = Files.createTempDirectory("dapter-m1-b1").toFile()
        try {
            val context = isolatedFilesContext(baseContext, tempRoot)
            val modelFile = File(tempRoot, "fake-model.litertlm").apply { writeText("stub-weights") }

            var createCount = 0
            val factory = LiteRtLmEngineFactory {
                object : LiteRtLmEngineHandle {
                    override fun createConversation(config: ConversationConfig): LiteRtLmConversationHandle {
                        createCount++
                        return object : LiteRtLmConversationHandle {
                            private var alive = true
                            override fun isAlive(): Boolean = alive
                            override fun sendMessageAsync(userMessage: String): Flow<Message> = flow {
                                when (userMessage) {
                                    "Hi" -> emit(Message.model("Reply#1   \n"))
                                    else -> emit(Message.model("Reply#2"))
                                }
                            }
                            override fun cancelProcess() {}
                            override fun close() {
                                alive = false
                            }
                        }
                    }

                    override fun close() {}
                }
            }

            val delegate = LiteRtLmBackendDelegate(
                context = context,
                defaultModelAssetPath = LiteRtLmBackendDelegate.DEFAULT_MODEL_ASSET_PATH,
                engineFactory = factory,
            )
            assertTrue(delegate.initCpu(modelFile.absolutePath))

            val turn1RawStream = delegate.generateStream("SysA", emptyList(), "Hi").toList().joinToString("")
            assertEquals("Reply#1   \n", turn1RawStream)
            assertEquals(1, createCount)

            val historyWithUntrimmedStream = listOf(
                LlmTurn(LlmTurnRole.USER, "Hi"),
                LlmTurn(LlmTurnRole.ASSISTANT, turn1RawStream),
            )
            val turn2 = delegate.generateStream("SysA", historyWithUntrimmedStream, "Next").toList().joinToString("")
            assertEquals("Reply#2", turn2)
            assertEquals("Conversation must be reused despite trailing whitespace in streamed history", 1, createCount)
        } finally {
            tempRoot.deleteRecursively()
        }
    }

    @Test
    fun streamingThinkTagFilter_handlesNestedThinkTagsWithoutLeakingInnerText() {
        run {
            val f = StreamingThinkTagFilter()
            val out = f.push("<think>outer <think>inner</think>still hidden</think>visible") + f.flush()
            assertEquals("visible", out)
        }

        // Chunk-split nested <think> and </think>
        run {
            val f = StreamingThinkTagFilter()
            val chunks = listOf("<think>outer <th", "ink>inner</th", "ink>still hidden</th", "ink>  visible")
            val out = buildString {
                chunks.forEach { append(f.push(it)) }
                append(f.flush())
            }
            assertEquals("visible", out)
        }

        // Unclosed outer <think> after closed inner </think> still discards remainder
        run {
            val f = StreamingThinkTagFilter()
            val out = f.push("prefix<think>outer <think>inner</think>unclosed outer") + f.flush()
            assertEquals("prefix", out)
        }
    }

    // -------------------------------------------------------------------------
    // 10. M2 Runtime Hardening: GPU guard, Pre-first-token fallback, OpenCL non-overflow,
    //     Lock-free cancelGeneration(), and Suspending 30s Idle Unload
    // -------------------------------------------------------------------------

    @Test
    fun liteRtLmBackendDelegate_gpuGuardSkipsUnsupportedEnv_andFallsBackStraightToTunedCpu() = runTest {
        val baseContext = ApplicationProvider.getApplicationContext<Context>()
        val tempRoot = Files.createTempDirectory("dapter-m2-gpuguard").toFile()
        try {
            val context = isolatedFilesContext(baseContext, tempRoot)
            val modelFile = File(tempRoot, "fake-model.litertlm").apply { writeText("stub-weights") }

            val capturedConfigs = mutableListOf<EngineConfig>()
            val factory = LiteRtLmEngineFactory { cfg ->
                capturedConfigs += cfg
                object : LiteRtLmEngineHandle {
                    override fun createConversation(config: ConversationConfig): LiteRtLmConversationHandle =
                        object : LiteRtLmConversationHandle {
                            override fun isAlive(): Boolean = true
                            override fun sendMessageAsync(userMessage: String): Flow<Message> = flow {
                                emit(Message.model("CPU response"))
                            }
                            override fun cancelProcess() {}
                            override fun close() {}
                        }

                    override fun close() {}
                }
            }

            val delegate = LiteRtLmBackendDelegate(
                context = context,
                defaultModelAssetPath = LiteRtLmBackendDelegate.DEFAULT_MODEL_ASSET_PATH,
                engineFactory = factory,
                nativeReadinessCheck = {},
                isGpuEnvironmentSupported = { false },
            )

            val service = LiteRtLmServiceImpl(
                backendDelegate = delegate,
                defaultModelPath = modelFile.absolutePath,
                scope = CoroutineScope(coroutineContext + SupervisorJob()),
            )

            val mode = service.loadModel(preferGpu = true)
            assertEquals(BackendMode.CPU, mode)
            assertEquals(1, service.fallbackCount.value)
            assertEquals(1, capturedConfigs.size)
            assertTrue(capturedConfigs.single().backend is Backend.CPU)
            assertEquals(2048, capturedConfigs.single().maxNumTokens)

            service.close()
        } finally {
            tempRoot.deleteRecursively()
        }
    }

    @Test
    fun liteRtLmServiceImpl_preFirstTokenGpuStreamFailure_fallsBackToCpuPreservingFullHistory() = runTest {
        val capturedCpuHistories = mutableListOf<List<LlmTurn>>()
        var activeMode = BackendMode.UNLOADED

        val fallbackDelegate = object : LlmBackendDelegate {
            override suspend fun initGpu(modelPath: String): Boolean {
                activeMode = BackendMode.GPU
                return true
            }

            override suspend fun initCpu(modelPath: String): Boolean {
                activeMode = BackendMode.CPU
                return true
            }

            override suspend fun generate(systemPrompt: String, userMessage: String): String = "unused"

            override fun generateStream(
                systemPrompt: String,
                history: List<LlmTurn>,
                userMessage: String,
            ): Flow<String> = flow {
                if (activeMode == BackendMode.GPU) {
                    throw LiteRtLmJniException("Status Code: 2. Message: UNKNOWN: Can not find OpenCL library on this device")
                }
                capturedCpuHistories += history
                emit("CPU recovered reply")
            }

            override suspend fun unload() {
                activeMode = BackendMode.UNLOADED
            }
        }

        val service = LiteRtLmServiceImpl(
            backendDelegate = fallbackDelegate,
            scope = CoroutineScope(coroutineContext + SupervisorJob()),
        )

        val fullHistory = listOf(
            LlmTurn(LlmTurnRole.USER, "Первый вопрос"),
            LlmTurn(LlmTurnRole.ASSISTANT, "Первый ответ"),
            LlmTurn(LlmTurnRole.USER, "Второй вопрос"),
            LlmTurn(LlmTurnRole.ASSISTANT, "Второй ответ"),
        )

        val output = service.generateResponseStream(
            systemPrompt = "System",
            history = fullHistory,
            userMessage = "Третий вопрос",
        ).toList().joinToString("")

        assertEquals("CPU recovered reply", output)
        assertEquals(BackendMode.CPU, service.activeBackend.value)
        assertEquals(1, service.fallbackCount.value)
        assertNull(service.lastError.value)
        assertEquals(listOf(fullHistory), capturedCpuHistories)

        service.close()
    }

    @Test
    fun liteRtLmBackendDelegate_isContextOverflowOrPoisonedError_excludesOpenClAndHardwareErrors() = runTest {
        val baseContext = ApplicationProvider.getApplicationContext<Context>()
        val tempRoot = Files.createTempDirectory("dapter-m2-opencl-err").toFile()
        try {
            val context = isolatedFilesContext(baseContext, tempRoot)
            val modelFile = File(tempRoot, "fake-model.litertlm").apply { writeText("stub-weights") }

            val capturedHistorySizes = mutableListOf<Int>()
            val factory = LiteRtLmEngineFactory {
                object : LiteRtLmEngineHandle {
                    override fun createConversation(config: ConversationConfig): LiteRtLmConversationHandle {
                        capturedHistorySizes += config.initialMessages.size
                        return object : LiteRtLmConversationHandle {
                            override fun isAlive(): Boolean = true
                            override fun sendMessageAsync(userMessage: String): Flow<Message> = flow {
                                throw LiteRtLmJniException("Status Code: 2. Message: UNKNOWN: Can not find OpenCL library on this device")
                            }
                            override fun cancelProcess() {}
                            override fun close() {}
                        }
                    }

                    override fun close() {}
                }
            }

            val delegate = LiteRtLmBackendDelegate(
                context = context,
                defaultModelAssetPath = LiteRtLmBackendDelegate.DEFAULT_MODEL_ASSET_PATH,
                engineFactory = factory,
            )
            assertFalse(
                delegate.isContextOverflowOrPoisonedError(
                    LiteRtLmJniException("Status Code: 2. Message: UNKNOWN: Can not find OpenCL library on this device"),
                ),
            )
            assertTrue(
                delegate.isContextOverflowOrPoisonedError(
                    LiteRtLmJniException("FAILED_PRECONDITION: KV cache context overflow"),
                ),
            )

            assertTrue(delegate.initGpu(modelFile.absolutePath))
            val history = listOf(
                LlmTurn(LlmTurnRole.USER, "u1"),
                LlmTurn(LlmTurnRole.ASSISTANT, "a1"),
                LlmTurn(LlmTurnRole.USER, "u2"),
                LlmTurn(LlmTurnRole.ASSISTANT, "a2"),
            )
            var thrown: Throwable? = null
            try {
                delegate.generateStream("Sys", history, "u3").toList()
            } catch (t: Throwable) {
                thrown = t
            }
            assertTrue(thrown is LiteRtLmJniException)
            // Must fail on first attempt without wiping history to 2 / 0
            assertEquals(listOf(4), capturedHistorySizes)
        } finally {
            tempRoot.deleteRecursively()
        }
    }

    @Test
    fun liteRtLmServiceImpl_cancelGeneration_unblocksActiveStreamWithoutWaitingForMutex() = runTest {
        val streamGate = CompletableDeferred<Unit>()
        var cancelProcessCalls = 0

        val blockingDelegate = object : LlmBackendDelegate {
            override suspend fun initGpu(modelPath: String): Boolean = false
            override suspend fun initCpu(modelPath: String): Boolean = true
            override suspend fun generate(systemPrompt: String, userMessage: String): String = "unused"
            override fun generateStream(
                systemPrompt: String,
                history: List<LlmTurn>,
                userMessage: String,
            ): Flow<String> = flow {
                emit("Partial ")
                streamGate.await()
            }

            override fun cancelGeneration() {
                cancelProcessCalls++
                streamGate.complete(Unit)
            }

            override suspend fun unload() = Unit
        }

        val service = LiteRtLmServiceImpl(
            backendDelegate = blockingDelegate,
            scope = CoroutineScope(coroutineContext + SupervisorJob()),
        )
        assertEquals(BackendMode.CPU, service.loadModel(preferGpu = true))

        val collected = mutableListOf<String>()
        val job = launch {
            service.generateResponseStream("Sys", emptyList(), "Hello").toList(collected)
        }
        runCurrent()
        assertTrue(service.isGenerating.value)

        // Must NOT deadlock on mutex held by generateResponseStream
        service.cancelGeneration()
        job.join()

        assertEquals(1, cancelProcessCalls)
        assertEquals(listOf("Partial "), collected)
        assertFalse(service.isGenerating.value)

        service.close()
    }

    @Test
    fun liteRtLmServiceImpl_idleUnloadTimer_completesSuspendingUnloadAfter30s() = runTest {
        var unloaded = false
        val suspendingUnloadDelegate = object : LlmBackendDelegate {
            override suspend fun initGpu(modelPath: String): Boolean = false
            override suspend fun initCpu(modelPath: String): Boolean = true
            override suspend fun generate(systemPrompt: String, userMessage: String): String = "ok"
            override suspend fun unload() {
                withContext(Dispatchers.IO) {
                    Thread.sleep(25L)
                    unloaded = true
                }
            }
        }

        val service = LiteRtLmServiceImpl(
            backendDelegate = suspendingUnloadDelegate,
            idleTimeoutMs = LiteRtLmServiceImpl.IDLE_UNLOAD_TIMEOUT_MS,
            scope = CoroutineScope(coroutineContext + SupervisorJob()),
        )
        assertEquals(BackendMode.CPU, service.loadModel(preferGpu = true))
        assertTrue(service.isModelLoadedInRam.value)

        service.onScreenInactive()
        advanceTimeBy(LiteRtLmServiceImpl.IDLE_UNLOAD_TIMEOUT_MS + 100L)
        runCurrent()

        // Pump TestDispatcher while Dispatchers.IO inside suspending unload() finishes and resumes
        val deadline = System.currentTimeMillis() + 5_000L
        while ((!unloaded || service.isModelLoadedInRam.value) && System.currentTimeMillis() < deadline) {
            runCurrent()
            Thread.sleep(20L)
        }
        runCurrent()

        assertTrue("Suspending unload() must complete without self-cancellation", unloaded)
        assertFalse(service.isModelLoadedInRam.value)
        assertEquals(BackendMode.UNLOADED, service.activeBackend.value)

        service.close()
    }

    @Test
    fun liteRtLmBackendDelegate_reusesConversationWhenAssistantOutputSanitizedOrHasBlankLines() = runTest {
        val baseContext = ApplicationProvider.getApplicationContext<Context>()
        val tempRoot = Files.createTempDirectory("dapter-m2-kv-sync").toFile()
        try {
            val context = isolatedFilesContext(baseContext, tempRoot)
            val modelFile = File(tempRoot, "fake-model.litertlm").apply { writeText("stub-weights") }

            var createCount = 0
            val factory = LiteRtLmEngineFactory {
                object : LiteRtLmEngineHandle {
                    override fun createConversation(config: ConversationConfig): LiteRtLmConversationHandle {
                        createCount++
                        return object : LiteRtLmConversationHandle {
                            private var alive = true
                            override fun isAlive(): Boolean = alive
                            override fun sendMessageAsync(userMessage: String): Flow<Message> = flow {
                                when (userMessage) {
                                    "Balance?" -> emit(Message.model("Line 1   \n\n  Line 2  \n"))
                                    else -> emit(Message.model("Follow-up ok"))
                                }
                            }
                            override fun cancelProcess() {}
                            override fun close() {
                                alive = false
                            }
                        }
                    }

                    override fun close() {}
                }
            }

            val delegate = LiteRtLmBackendDelegate(
                context = context,
                defaultModelAssetPath = LiteRtLmBackendDelegate.DEFAULT_MODEL_ASSET_PATH,
                engineFactory = factory,
            )
            assertTrue(delegate.initCpu(modelFile.absolutePath))

            val rawTurn1 = delegate.generateStream("SysA", emptyList(), "Balance?").toList().joinToString("")
            val sanitizedForVm = AiContextRepository.sanitizeText(rawTurn1)
            assertEquals("Line 1\nLine 2", sanitizedForVm)
            assertEquals(1, createCount)

            val historyFromVm = listOf(
                LlmTurn(LlmTurnRole.USER, "Balance?"),
                LlmTurn(LlmTurnRole.ASSISTANT, sanitizedForVm),
            )
            val turn2 = delegate.generateStream("SysA", historyFromVm, "Largest?").toList().joinToString("")
            assertEquals("Follow-up ok", turn2)
            assertEquals("Conversation must be reused when caller passes AiContextRepository.sanitizeText output", 1, createCount)
        } finally {
            tempRoot.deleteRecursively()
        }
    }

    @Test
    fun liteRtLmBackendDelegate_cancelGeneration_skipsCancelProcessWhenConversationIsNotAlive() = runTest {
        val baseContext = ApplicationProvider.getApplicationContext<Context>()
        val tempRoot = Files.createTempDirectory("dapter-m2-cancel-alive").toFile()
        try {
            val context = isolatedFilesContext(baseContext, tempRoot)
            val modelFile = File(tempRoot, "fake-model.litertlm").apply { writeText("stub-weights") }

            var alive = true
            var cancelCalls = 0
            val factory = LiteRtLmEngineFactory {
                object : LiteRtLmEngineHandle {
                    override fun createConversation(config: ConversationConfig): LiteRtLmConversationHandle =
                        object : LiteRtLmConversationHandle {
                            override fun isAlive(): Boolean = alive
                            override fun sendMessageAsync(userMessage: String): Flow<Message> = flow {
                                emit(Message.model("Done"))
                            }
                            override fun cancelProcess() {
                                if (!alive) {
                                    throw IllegalStateException("Conversation is not alive.")
                                }
                                cancelCalls++
                            }
                            override fun close() {
                                alive = false
                            }
                        }

                    override fun close() {}
                }
            }

            val delegate = LiteRtLmBackendDelegate(
                context = context,
                defaultModelAssetPath = LiteRtLmBackendDelegate.DEFAULT_MODEL_ASSET_PATH,
                engineFactory = factory,
            )
            assertTrue(delegate.initCpu(modelFile.absolutePath))
            assertEquals("Done", delegate.generateStream("Sys", emptyList(), "Hi").toList().joinToString(""))

            alive = false
            ShadowLog.clear()
            delegate.cancelGeneration()

            assertEquals(0, cancelCalls)
            val warnLogs = ShadowLog.getLogsForTag("LiteRtLmBackendDelegate")
                .filter { it.type == Log.WARN && it.msg.contains("Conversation is not alive") }
            assertTrue("Must not log Conversation is not alive warning when !isAlive(), logs=$warnLogs", warnLogs.isEmpty())
        } finally {
            tempRoot.deleteRecursively()
        }
    }

    @Test
    fun liteRtLmServiceImpl_loadModelCpuFallback_clearsLastErrorWhenCpuSucceeds() = runTest {
        val gpuFailCpuOkDelegate = object : LlmBackendDelegate {
            override suspend fun initGpu(modelPath: String): Boolean = false
            override suspend fun initCpu(modelPath: String): Boolean = true
            override suspend fun generate(systemPrompt: String, userMessage: String): String = "ok"
            override suspend fun unload() = Unit
            override fun lastDiagnosticError(): String = "GPU skipped: OpenCL unavailable or running on emulator"
        }
        val service = LiteRtLmServiceImpl(
            backendDelegate = gpuFailCpuOkDelegate,
            scope = CoroutineScope(coroutineContext + SupervisorJob()),
        )

        val mode = service.loadModel(preferGpu = true)
        assertEquals(BackendMode.CPU, mode)
        assertEquals(1, service.fallbackCount.value)
        assertNull("lastError must be cleared once CPU fallback succeeds", service.lastError.value)

        service.close()
    }

    @Test
    fun liteRtLmServiceImpl_generateResponse_rethrowsCancellationExceptionWhenCallerCancelled() = runTest {
        val enteredGenerate = CompletableDeferred<Unit>()
        val proceedGenerate = CompletableDeferred<Unit>()
        val cancellingDelegate = object : LlmBackendDelegate {
            override suspend fun initGpu(modelPath: String): Boolean = false
            override suspend fun initCpu(modelPath: String): Boolean = true
            override suspend fun generate(systemPrompt: String, userMessage: String): String {
                enteredGenerate.complete(Unit)
                proceedGenerate.await()
                throw RuntimeException("CANCELLED: native aborted")
            }
            override suspend fun unload() = Unit
        }
        val service = LiteRtLmServiceImpl(
            backendDelegate = cancellingDelegate,
            scope = CoroutineScope(coroutineContext + SupervisorJob()),
        )
        assertEquals(BackendMode.CPU, service.loadModel(preferGpu = true))

        var caught: Throwable? = null
        val job = launch {
            try {
                service.generateResponse("Sys", "Hello")
            } catch (t: Throwable) {
                caught = t
            }
        }
        enteredGenerate.await()
        job.cancel()
        proceedGenerate.complete(Unit)
        job.join()

        assertTrue("Expected CancellationException, got $caught", caught is CancellationException)
        assertNull("Cancelled generateResponse must not populate lastError", service.lastError.value)

        service.close()
    }

    @Test
    fun liteRtLmBackendDelegate_reusesConversationWhenAssistantOutputContainsTotalBalance() = runTest {
        val baseContext = ApplicationProvider.getApplicationContext<Context>()
        val tempRoot = Files.createTempDirectory("dapter-m2-kv-balance").toFile()
        try {
            val context = isolatedFilesContext(baseContext, tempRoot)
            val modelFile = File(tempRoot, "fake-model.litertlm").apply { writeText("stub-weights") }

            var createCount = 0
            val factory = LiteRtLmEngineFactory {
                object : LiteRtLmEngineHandle {
                    override fun createConversation(config: ConversationConfig): LiteRtLmConversationHandle {
                        createCount++
                        return object : LiteRtLmConversationHandle {
                            private var alive = true
                            override fun isAlive(): Boolean = alive
                            override fun sendMessageAsync(userMessage: String): Flow<Message> = flow {
                                when (userMessage) {
                                    "Какой баланс?" -> emit(Message.model("Общий баланс: 774 650 KZT\n* Kaspi Gold: 402 650 KZT"))
                                    else -> emit(Message.model("Самая крупная трата: 14 500 KZT"))
                                }
                            }
                            override fun cancelProcess() {}
                            override fun close() {
                                alive = false
                            }
                        }
                    }

                    override fun close() {}
                }
            }

            val delegate = LiteRtLmBackendDelegate(
                context = context,
                defaultModelAssetPath = LiteRtLmBackendDelegate.DEFAULT_MODEL_ASSET_PATH,
                engineFactory = factory,
            )
            assertTrue(delegate.initCpu(modelFile.absolutePath))

            val rawTurn1 = delegate.generateStream("SysA", emptyList(), "Какой баланс?").toList().joinToString("")
            val sanitizedForVm = AiContextRepository.sanitizeAssistantReply(rawTurn1)
            assertEquals("Общий баланс: 774 650 KZT\n* Kaspi Gold: 402 650 KZT", sanitizedForVm)
            assertEquals(1, createCount)

            val historyFromVm = listOf(
                LlmTurn(LlmTurnRole.USER, "Какой баланс?"),
                LlmTurn(LlmTurnRole.ASSISTANT, sanitizedForVm),
            )
            val turn2 = delegate.generateStream("SysA", historyFromVm, "А самая крупная?").toList().joinToString("")
            assertEquals("Самая крупная трата: 14 500 KZT", turn2)
            assertEquals("KV cache conversation must be reused for assistant balance reply", 1, createCount)
        } finally {
            tempRoot.deleteRecursively()
        }
    }
}
