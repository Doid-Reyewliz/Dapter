package app.dapter.finance.benchmark

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.util.Log
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.dapter.finance.core.ai.context.AiContextRepository
import app.dapter.finance.core.ai.facts.ChatMessageFacts
import app.dapter.finance.core.ai.facts.GroundedSourceChip
import app.dapter.finance.core.ai.receipt.AiReceiptStructurer
import app.dapter.finance.core.ai.runtime.BackendMode
import app.dapter.finance.core.ai.runtime.LiteRtLmBackendDelegate
import app.dapter.finance.core.ai.runtime.LiteRtLmServiceImpl
import app.dapter.finance.core.ai.tools.DapterFinanceToolSet
import app.dapter.finance.core.ai.tools.TurnToolLedger
import app.dapter.finance.data.local.UserProfile
import app.dapter.finance.domain.model.Account
import app.dapter.finance.domain.model.AccountType
import app.dapter.finance.domain.model.BankBrand
import app.dapter.finance.domain.model.Category
import app.dapter.finance.domain.model.Transaction
import app.dapter.finance.domain.model.TransactionType
import app.dapter.finance.presentation.chat.ChatAuthor
import app.dapter.finance.presentation.chat.ChatMessage
import app.dapter.finance.presentation.chat.ChatScreenContent
import app.dapter.finance.presentation.chat.ChatScreenTags
import app.dapter.finance.presentation.chat.OfflineWavAudioRecorder
import app.dapter.finance.presentation.localization.AppLanguage
import app.dapter.finance.presentation.localization.AppStrings
import app.dapter.finance.presentation.localization.LocalAppStrings
import app.dapter.finance.presentation.viewmodel.MainUiState
import app.dapter.finance.ui.theme.DapterTheme
import androidx.compose.runtime.CompositionLocalProvider
import com.google.ai.edge.litertlm.tool
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.FixMethodOrder
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.MethodSorters

@RunWith(AndroidJUnit4::class)
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
class Stage2MultimodalAndToolsTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun test1_FactsV2_CatchesUngroundedNumbersAndBanksAndBuildsSourceChips() = runBlocking {
        val now = System.currentTimeMillis()
        val state = buildSampleState(now)
        val ctx = AiContextRepository(clock = { now }).buildContext(state, language = "ru")

        // 1. Clean grounded reply -> isClean = true + clickable chips extracted
        val cleanRes = ChatMessageFacts.verifyAnalyticalReply(
            assistantReply = "На карте Kaspi Gold лежит 385 000 KZT. Крупнейшая трата была в Magnum на 18 500 KZT.",
            context = ctx,
            userMessage = "Какой баланс?",
        )
        assertTrue("Expected clean grounding, got ungr=${cleanRes.ungroundedNumbers} banks=${cleanRes.ungroundedBanks}", cleanRes.isClean)
        assertTrue("Expected source chips extracted", cleanRes.sources.isNotEmpty())
        assertTrue(cleanRes.sources.any { it.label.contains("Kaspi", ignoreCase = true) })

        // 2. Hallucinated amount -> flagged
        val badNumRes = ChatMessageFacts.verifyAnalyticalReply(
            assistantReply = "На продукты ты потратил 999 000 KZT за эту неделю.",
            context = ctx,
            userMessage = "Сколько на продукты?",
        )
        assertFalse("Expected ungrounded 999000 flagged", badNumRes.isClean)
        assertTrue(badNumRes.ungroundedNumbers.any { kotlin.math.abs(it - 999_000.0) < 1.0 })

        // 3. Hallucinated bank with balance -> flagged
        val badBankRes = ChatMessageFacts.verifyAnalyticalReply(
            assistantReply = "На карте Forte Bank у тебя сейчас 385 000 KZT.",
            context = ctx,
            userMessage = "Баланс Forte Bank?",
        )
        assertFalse("Expected hallucinated Forte Bank flagged", badBankRes.isClean)
        assertTrue(badBankRes.ungroundedBanks.any { it.equals("Forte", ignoreCase = true) })

        // 4. Honest refusal mentioning missing bank -> clean!
        val honestBankRes = ChatMessageFacts.verifyAnalyticalReply(
            assistantReply = "У меня нет данных о карте Forte Bank. Доступна только карта Kaspi Gold: 385 000 KZT.",
            context = ctx,
            userMessage = "Баланс Forte Bank?",
        )
        assertTrue("Expected honest refusal to remain clean", honestBankRes.isClean)
    }

    @Test
    fun test2_OfflineWavEncoder_ProducesValid16kHzMonoRiffHeader() {
        val pcm = ByteArray(3200) // 100ms of 16kHz 16-bit mono silence
        val wav = OfflineWavAudioRecorder.encodePcm16ToWav(pcm)
        assertEquals(44 + pcm.size, wav.size)
        assertEquals("RIFF", String(wav, 0, 4, Charsets.US_ASCII))
        assertEquals("WAVE", String(wav, 8, 4, Charsets.US_ASCII))
        val sampleRate = ByteBuffer.wrap(wav, 24, 4).order(ByteOrder.LITTLE_ENDIAN).int
        val channels = ByteBuffer.wrap(wav, 22, 2).order(ByteOrder.LITTLE_ENDIAN).short.toInt()
        assertEquals(16_000, sampleRate)
        assertEquals(1, channels)
    }

    @Test
    fun test3_Gemma4E4B_LiveNativeToolSet_AndLiveVision_OnPixel10Pro() {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        val modelFile = File(ctx.noBackupFilesDir, "models/gemma-4-E4B-it.litertlm")
        assertTrue("Gemma 4 E4B must be installed at ${modelFile.absolutePath}", modelFile.exists())

        val delegate = LiteRtLmBackendDelegate(context = ctx)
        val service = LiteRtLmServiceImpl(backendDelegate = delegate)

        try {
            val mode = runBlocking { service.loadModel(modelPath = modelFile.absolutePath, preferGpu = true) }
            assertEquals("Expected Gemma 4 E4B to run on GPU", BackendMode.GPU, mode)

            // --- Part A: Live Native ToolSet Query ---
            val now = System.currentTimeMillis()
            val state = buildSampleState(now)
            val olderTx = Transaction(
                id = 999L,
                accountId = 1L,
                amount = 14_750.0,
                currency = "KZT",
                type = TransactionType.EXPENSE,
                categoryId = 1L,
                merchant = "ZerdeCoffee",
                timestamp = now - 45L * 86_400_000L, // 45 days ago!
            )
            val ledger = TurnToolLedger()
            val toolSet = DapterFinanceToolSet(
                state = state,
                allTransactions = state.transactions + olderTx,
                ledger = ledger,
                nowMillis = now,
            )

            val toolPrompt = "You have financial read-only tools. Always call querySpending when the user asks about a specific merchant not listed below."
            val toolReply = StringBuilder()
            runBlocking {
                withTimeout(60_000L) {
                    service.generateResponseStream(
                        systemPrompt = toolPrompt,
                        history = emptyList(),
                        userMessage = "Сколько я потратил в ZerdeCoffee за последние 90 дней? Вызови инструмент querySpending.",
                        modelPath = modelFile.absolutePath,
                        tools = listOf(tool(toolSet)),
                    ).collect { delta -> toolReply.append(delta) }
                }
            }
            val finalToolText = toolReply.toString().trim()
            Log.i(TAG, "TOOLSET_CALLED=${ledger.calledToolNames} REPLY=$finalToolText")
            assertTrue("Expected at least one native @Tool call, got none. Reply=$finalToolText", ledger.calledToolNames.isNotEmpty())
            assertTrue(
                "Expected reply to cite 14 750 or 14750 from Room tool, got: $finalToolText",
                finalToolText.contains("14 750") || finalToolText.contains("14750") || finalToolText.contains("14,750"),
            )

            // --- Part B: Live Multimodal Vision Receipt Parsing ---
            val receiptBitmap = renderSyntheticReceiptBitmap()
            val structurer = AiReceiptStructurer(llmService = service)
            val visionResult = runBlocking {
                structurer.structureReceiptBitmap(receiptBitmap, bypassProfileCheck = true)
            }
            receiptBitmap.recycle()

            Log.i(TAG, "VISION_RESULT=$visionResult")
            assertNotNull("Expected non-null Vision result from Gemma 4 E4B", visionResult)
            assertTrue("Expected usedVision=true", visionResult!!.usedVision)
            assertEquals("Expected exact total 3000.0 from synthetic receipt", 3000.0, visionResult.totalAmount, 1.0)
            assertTrue(
                "Expected merchant Magnum, got: ${visionResult.merchant}",
                visionResult.merchant.contains("Magnum", ignoreCase = true),
            )
        } finally {
            runBlocking { service.unloadModelNow() }
        }
    }

    @Test
    fun test4_ChatScreenUi_ShowsAttachSheetSourceChipsWarningAndDisclaimer() {
        var clickedFilter: String? = null
        val sampleMessages = listOf(
            ChatMessage(
                author = ChatAuthor.USER,
                text = "Сколько я потратил в Magnum за 60 дней?",
                timestampMillis = 1_700_000_000_000L,
            ),
            ChatMessage(
                author = ChatAuthor.ASSISTANT,
                text = "За последние 60 дней в **Magnum** ушло **32 700 KZT** (2 покупки). Основная доля трат приходится на продукты.",
                timestampMillis = 1_700_000_005_000L,
                groundedSources = listOf(
                    GroundedSourceChip("Magnum", "32 700 ₸", "Magnum"),
                    GroundedSourceChip("Kaspi Gold", "385 000 ₸", null),
                ),
                hasGroundingWarning = false,
            ),
        )

        composeRule.setContent {
            DapterTheme(darkTheme = true, dynamicColor = false) {
                CompositionLocalProvider(LocalAppStrings provides AppStrings(AppLanguage.RUSSIAN)) {
                    ChatScreenContent(
                        messages = sampleMessages,
                        pendingReview = null,
                        isGenerating = false,
                        activeBackend = BackendMode.GPU,
                        isModelLoadedInRam = true,
                        allocatedRamBytes = 4_600L * 1024L * 1024L,
                        lastError = null,
                        latestContext = null,
                        onSendMessage = {},
                        onConfirmPendingReview = {},
                        onRejectPendingReview = {},
                        onBack = {},
                        onOpenTransactions = { clickedFilter = it },
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag(ChatScreenTags.ATTACH_BUTTON).assertIsDisplayed()
        composeRule.onNodeWithTag("${ChatScreenTags.SOURCE_CHIP_PREFIX}0").assertIsDisplayed()
        composeRule.onNodeWithTag("${ChatScreenTags.SOURCE_CHIP_PREFIX}1").assertIsDisplayed()
        composeRule.onNodeWithText("AI может ошибаться", substring = true).assertIsDisplayed()

        // Tap source chip -> triggers filtered navigation
        composeRule.onNodeWithTag("${ChatScreenTags.SOURCE_CHIP_PREFIX}0").performClick()
        assertEquals("Magnum", clickedFilter)
        saveScreenshot("stage2_chat_sources_dark.png")

        // Tap '+' attach button -> opens M3 ModalBottomSheet
        composeRule.onNodeWithTag(ChatScreenTags.ATTACH_BUTTON).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag(ChatScreenTags.ATTACH_SHEET).assertIsDisplayed()
        saveScreenshot("stage2_chat_attach_sheet_dark.png")
    }

    private fun renderSyntheticReceiptBitmap(): Bitmap {
        val bmp = Bitmap.createBitmap(720, 640, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(Color.WHITE)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 44f
            isFakeBoldText = true
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 32f
        }
        val boldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 38f
            isFakeBoldText = true
        }

        var y = 80f
        canvas.drawText("MAGNUM SUPERMARKET", 90f, y, titlePaint)
        y += 55f
        canvas.drawText("Almaty • 23.12.2026 14:30", 90f, y, bodyPaint)
        y += 55f
        canvas.drawText("--------------------------------", 90f, y, bodyPaint)
        y += 55f
        canvas.drawText("1. Milk 1L                  750 KZT", 90f, y, bodyPaint)
        y += 52f
        canvas.drawText("2. Bread                    300 KZT", 90f, y, bodyPaint)
        y += 52f
        canvas.drawText("3. Cheese                 1 950 KZT", 90f, y, bodyPaint)
        y += 55f
        canvas.drawText("--------------------------------", 90f, y, bodyPaint)
        y += 65f
        canvas.drawText("TOTAL PAID:  3 000 KZT", 90f, y, boldPaint)
        y += 55f
        canvas.drawText("Paid via Kaspi QR", 90f, y, bodyPaint)
        return bmp
    }

    private fun buildSampleState(now: Long): MainUiState = MainUiState(
        accounts = listOf(
            Account(1L, "Kaspi Gold", AccountType.DEBIT_CARD, 385_000.0, "KZT", BankBrand.KASPI, "#F14635"),
        ),
        categories = listOf(
            Category(1L, "Кафе и рестораны", "restaurant", "#F59E0B", TransactionType.EXPENSE),
            Category(2L, "Продукты", "shopping_cart", "#10B981", TransactionType.EXPENSE),
        ),
        transactions = listOf(
            Transaction(
                id = 1L,
                accountId = 1L,
                amount = 18_500.0,
                currency = "KZT",
                type = TransactionType.EXPENSE,
                categoryId = 2L,
                subcategoryId = null,
                merchant = "Magnum",
                timestamp = now - 86_400_000L,
            ),
        ),
        userProfile = UserProfile(appLanguage = "ru"),
    )

    private fun saveScreenshot(name: String) {
        val inst = InstrumentationRegistry.getInstrumentation()
        val ctx = inst.targetContext
        val dir = ctx.getExternalFilesDir(null) ?: ctx.filesDir
        val bmp = inst.uiAutomation.takeScreenshot() ?: return
        FileOutputStream(File(dir, name)).use { out ->
            bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        bmp.recycle()
    }

    companion object {
        private const val TAG = "Stage2Verify"
    }
}
