package com.example.ai

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.FinDatabase
import com.example.data.repository.FinanceRepository
import com.example.domain.ai.DeterministicFinancialQaEngine
import com.example.domain.ai.FinancialContext
import com.example.domain.ai.LlmModelStatus
import com.example.domain.ai.LlmResponse
import com.example.domain.ai.LocalLlmEngine
import com.example.domain.model.Account
import com.example.domain.model.AccountType
import com.example.domain.model.BankBrand
import com.example.domain.model.Category
import com.example.domain.model.RecurringFrequency
import com.example.domain.model.RecurringRule
import com.example.domain.model.TransactionType
import com.example.presentation.screens.AiAssistantScreen
import com.example.ui.theme.FinOfflineTheme
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel8, sdk = [36])
class AiAssistantScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var db: FinDatabase
    private lateinit var repository: FinanceRepository

    private class FakeLocalLlmEngine(
        initialStatus: LlmModelStatus = LlmModelStatus.NOT_INSTALLED
    ) : LocalLlmEngine {
        private val _status = MutableStateFlow(initialStatus)
        override val modelStatus: StateFlow<LlmModelStatus> = _status

        override suspend fun generateAnswer(question: String, context: FinancialContext): LlmResponse {
            return if (_status.value == LlmModelStatus.READY) {
                LlmResponse(
                    answer = "Ответ от локальной модели: ${DeterministicFinancialQaEngine.answer(question, context)}",
                    isFallback = false,
                    modelName = "qwen2.5-1.5b.task"
                )
            } else {
                LlmResponse(
                    answer = DeterministicFinancialQaEngine.answer(question, context),
                    isFallback = true
                )
            }
        }

        override suspend fun loadModelFromUri(uriString: String): Result<Unit> {
            _status.value = LlmModelStatus.READY
            return Result.success(Unit)
        }
    }

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, FinDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = FinanceRepository(
            db.accountDao(),
            db.transactionDao(),
            db.categoryDao(),
            db.subcategoryDao(),
            db.budgetDao(),
            db.recurringRuleDao(),
            db.userSettingsDao(),
            db.goalDao(),
            db.p2pRuleDao(),
            db.impulseCooldownDao(),
            db.smartRuleDao(),
            db.balanceHistoryDao()
        )

        runBlocking {
            val accountId = repository.insertAccount(
                Account(
                    name = "Kaspi Gold",
                    type = AccountType.DEBIT_CARD,
                    balance = 120_000.0,
                    currency = "KZT",
                    bankBrand = BankBrand.KASPI,
                    colorHex = "#F14635"
                )
            )
            val catId = repository.insertCategory(
                Category(
                    name = "Подписки",
                    iconName = "subscriptions",
                    colorHex = "#7E57C2",
                    type = TransactionType.EXPENSE
                )
            )
            repository.insertRecurringRule(
                RecurringRule(
                    accountId = accountId,
                    title = "YouTube Premium",
                    amount = 4_990.0,
                    frequency = RecurringFrequency.MONTHLY,
                    nextDueDate = System.currentTimeMillis() + 86_400_000L,
                    categoryId = catId
                )
            )
        }
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `renders privacy header, suggested prompts, and answers via prompt chip`() {
        val fakeEngine = FakeLocalLlmEngine(LlmModelStatus.NOT_INSTALLED)
        var backClicked = false

        composeTestRule.setContent {
            FinOfflineTheme {
                AiAssistantScreen(
                    repository = repository,
                    llmEngine = fakeEngine,
                    onBack = { backClicked = true }
                )
            }
        }

        composeTestRule.onNodeWithText("AI-ассистент").assertIsDisplayed()
        composeTestRule.onNodeWithText("100% On-Device").assertIsDisplayed()
        composeTestRule.onNodeWithTag("ai_import_model_button").assertIsDisplayed()

        // Wait for Room Flow to populate financialContext before clicking prompt
        composeTestRule.waitUntil(timeoutMillis = 3_000) {
            composeTestRule.onAllNodes(hasText("Какая самая крупная подписка?")).fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("ai_prompt_chip_1").performClick()
        composeTestRule.waitUntil(timeoutMillis = 3_000) {
            composeTestRule.onAllNodes(hasText("YouTube Premium", substring = true)).fetchSemanticsNodes().isNotEmpty()
        }

        composeTestRule.onNodeWithText("YouTube Premium", substring = true).assertIsDisplayed()
        composeTestRule.onNodeWithText("4 990", substring = true).assertIsDisplayed()

        composeTestRule.onNodeWithTag("ai_back_button").performClick()
        assertTrue(backClicked)
    }

    @Test
    fun `sends custom question and shows on-device LLM tag when model ready`() {
        val fakeEngine = FakeLocalLlmEngine(LlmModelStatus.READY)

        composeTestRule.setContent {
            FinOfflineTheme {
                AiAssistantScreen(
                    repository = repository,
                    llmEngine = fakeEngine,
                    onBack = {}
                )
            }
        }

        composeTestRule.onNodeWithTag("ai_input_field").performTextInput("Сколько денег на счетах?")
        composeTestRule.onNodeWithTag("ai_send_button").performClick()
        composeTestRule.waitUntil(timeoutMillis = 3_000) {
            composeTestRule.onAllNodes(hasText("120 000", substring = true)).fetchSemanticsNodes().isNotEmpty()
        }

        composeTestRule.onNodeWithText("Qwen 2.5 On-Device").assertIsDisplayed()
        composeTestRule.onNodeWithText("120 000", substring = true).assertIsDisplayed()
    }

    @Test
    fun `disables import button during LOADING and disables send button when input is empty`() {
        val fakeEngine = FakeLocalLlmEngine(LlmModelStatus.LOADING)

        composeTestRule.setContent {
            FinOfflineTheme {
                AiAssistantScreen(
                    repository = repository,
                    llmEngine = fakeEngine,
                    onBack = {}
                )
            }
        }

        composeTestRule.onNodeWithTag("ai_import_model_button").assertIsNotEnabled()
        composeTestRule.onNodeWithTag("ai_send_button").assertIsNotEnabled()

        composeTestRule.onNodeWithTag("ai_input_field").performTextInput("   ")
        composeTestRule.onNodeWithTag("ai_send_button").assertIsNotEnabled()

        composeTestRule.onNodeWithTag("ai_input_field").performTextInput("Баланс?")
        composeTestRule.onNodeWithTag("ai_send_button").assertIsEnabled()
    }
}
