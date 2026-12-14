package app.dapter.finance

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import app.dapter.finance.domain.model.Category
import app.dapter.finance.domain.model.Transaction
import app.dapter.finance.domain.model.TransactionType
import app.dapter.finance.presentation.screens.InboxZeroSwipeContent
import app.dapter.finance.ui.theme.DapterTheme
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.GlobalContext
import org.koin.core.context.stopKoin
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36])
class InboxZeroRadialSwipeTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @After
    fun tearDown() {
        if (GlobalContext.getOrNull() != null) {
            stopKoin()
        }
    }

    private val sampleCategories = listOf(
        Category(id = 1L, name = "Продукты", iconName = "shopping_cart", colorHex = "#00A887", type = TransactionType.EXPENSE),
        Category(id = 2L, name = "Кафе", iconName = "local_cafe", colorHex = "#F57C00", type = TransactionType.EXPENSE),
        Category(id = 3L, name = "Транспорт", iconName = "directions_car", colorHex = "#1976D2", type = TransactionType.EXPENSE),
        Category(id = 4L, name = "Развлечения", iconName = "movie", colorHex = "#7B1FA2", type = TransactionType.EXPENSE),
        Category(id = 5L, name = "Здоровье", iconName = "local_hospital", colorHex = "#D32F2F", type = TransactionType.EXPENSE),
        Category(id = 6L, name = "Покупки", iconName = "shopping_bag", colorHex = "#E91E63", type = TransactionType.EXPENSE)
    )

    private val sampleTransactions = listOf(
        Transaction(
            id = 101L,
            accountId = 1L,
            categoryId = 1L,
            amount = 4500.0,
            currency = "₸",
            type = TransactionType.EXPENSE,
            timestamp = System.currentTimeMillis(),
            merchant = "Magnum Supermarket",
            note = "Grocery shopping"
        ),
        Transaction(
            id = 102L,
            accountId = 1L,
            categoryId = 2L,
            amount = 2100.0,
            currency = "₸",
            type = TransactionType.EXPENSE,
            timestamp = System.currentTimeMillis() - 3600000,
            merchant = "Starbucks Coffee",
            note = "Latte"
        )
    )

    @Test
    fun testInboxZero_initialLayoutRendersCardAndAllRadialCategories() {
        composeTestRule.setContent {
            DapterTheme {
                InboxZeroSwipeContent(
                    transactions = sampleTransactions,
                    categories = sampleCategories,
                    onConfirm = {},
                    onChange = { _, _ -> },
                    onExclude = {},
                    onClose = {}
                )
            }
        }

        // Header and counter
        composeTestRule.onNodeWithText("🗂️ Inbox Zero Swipe").assertIsDisplayed()
        composeTestRule.onNodeWithText("2").assertIsDisplayed()

        // Central card and details
        composeTestRule.onNodeWithTag("inbox_zero_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("inbox_zero_merchant").assertIsDisplayed().assertTextContains("Magnum Supermarket", substring = true)
        composeTestRule.onNodeWithTag("inbox_zero_amount").assertIsDisplayed().assertTextContains("4", substring = true)

        // Suggested category pill
        composeTestRule.onNodeWithTag("inbox_zero_suggested_pill").assertIsDisplayed()
        composeTestRule.onAllNodesWithText("Продукты").assertCountEquals(2)

        // Radial category bubbles
        sampleCategories.forEach { cat ->
            composeTestRule.onNodeWithTag("inbox_zero_category_bubble_${cat.id}").assertIsDisplayed()
        }

        // Action buttons
        composeTestRule.onNodeWithTag("inbox_zero_exclude_btn").assertIsDisplayed()
        composeTestRule.onNodeWithTag("inbox_zero_confirm_btn").assertIsDisplayed()
        composeTestRule.onNodeWithTag("inbox_zero_close_btn").assertIsDisplayed()
    }

    @Test
    fun testInboxZero_confirmSuggestedCategoryAdvances() {
        var confirmedTx: Transaction? = null

        composeTestRule.setContent {
            DapterTheme {
                InboxZeroSwipeContent(
                    transactions = sampleTransactions,
                    categories = sampleCategories,
                    onConfirm = { confirmedTx = it },
                    onChange = { _, _ -> },
                    onExclude = {},
                    onClose = {}
                )
            }
        }

        composeTestRule.onNodeWithTag("inbox_zero_confirm_btn").performClick()
        composeTestRule.waitForIdle()

        assertNotNull(confirmedTx)
        assertEquals(101L, confirmedTx?.id)

        // Card should advance to transaction 102 (Starbucks Coffee)
        composeTestRule.onNodeWithTag("inbox_zero_merchant").assertIsDisplayed().assertTextContains("Starbucks Coffee", substring = true)
        composeTestRule.onNodeWithTag("inbox_zero_amount").assertIsDisplayed().assertTextContains("2", substring = true)
    }

    @Test
    fun testInboxZero_excludeTransactionAdvances() {
        var excludedTx: Transaction? = null

        composeTestRule.setContent {
            DapterTheme {
                InboxZeroSwipeContent(
                    transactions = sampleTransactions,
                    categories = sampleCategories,
                    onConfirm = {},
                    onChange = { _, _ -> },
                    onExclude = { excludedTx = it },
                    onClose = {}
                )
            }
        }

        composeTestRule.onNodeWithTag("inbox_zero_exclude_btn").performClick()
        composeTestRule.waitForIdle()

        assertNotNull(excludedTx)
        assertEquals(101L, excludedTx?.id)

        // Card should advance to Starbucks Coffee
        composeTestRule.onNodeWithTag("inbox_zero_merchant").assertIsDisplayed().assertTextContains("Starbucks Coffee")
    }

    @Test
    fun testInboxZero_tapRadialCategoryBubbleAssignsAndAdvances() {
        var changedTx: Transaction? = null
        var changedCat: Category? = null

        composeTestRule.setContent {
            DapterTheme {
                InboxZeroSwipeContent(
                    transactions = sampleTransactions,
                    categories = sampleCategories,
                    onConfirm = {},
                    onChange = { tx, cat ->
                        changedTx = tx
                        changedCat = cat
                    },
                    onExclude = {},
                    onClose = {}
                )
            }
        }

        // Tap the "Кафе" category bubble (id = 2)
        composeTestRule.onNodeWithTag("inbox_zero_category_bubble_2").performClick()
        composeTestRule.waitForIdle()

        assertNotNull(changedTx)
        assertEquals(101L, changedTx?.id)
        assertNotNull(changedCat)
        assertEquals(2L, changedCat?.id)
        assertEquals("Кафе", changedCat?.name)

        // Card advances to next transaction
        composeTestRule.onNodeWithTag("inbox_zero_merchant").assertIsDisplayed().assertTextContains("Starbucks Coffee")
    }

    @Test
    fun testInboxZero_dragCardTowardsCategoryAssignsAndAdvances() {
        var changedTx: Transaction? = null
        var changedCat: Category? = null

        composeTestRule.setContent {
            DapterTheme {
                InboxZeroSwipeContent(
                    transactions = sampleTransactions,
                    categories = sampleCategories,
                    onConfirm = {},
                    onChange = { tx, cat ->
                        changedTx = tx
                        changedCat = cat
                    },
                    onExclude = {},
                    onClose = {}
                )
            }
        }

        // Measure exact bounds of card and target category bubble 2 ("Кафе", id = 2)
        val cardBounds = composeTestRule.onNodeWithTag("inbox_zero_card").getBoundsInRoot()
        val targetBubbleBounds = composeTestRule.onNodeWithTag("inbox_zero_category_bubble_2").getBoundsInRoot()

        // Perform drag gesture directly to target category bubble
        composeTestRule.onNodeWithTag("inbox_zero_card").performTouchInput {
            val cardCenterX = (cardBounds.left + cardBounds.right).toPx() / 2f
            val cardCenterY = (cardBounds.top + cardBounds.bottom).toPx() / 2f
            val bubbleCenterX = (targetBubbleBounds.left + targetBubbleBounds.right).toPx() / 2f
            val bubbleCenterY = (targetBubbleBounds.top + targetBubbleBounds.bottom).toPx() / 2f
            val dragVector = Offset(
                bubbleCenterX - cardCenterX,
                bubbleCenterY - cardCenterY
            )
            down(center)
            moveBy(dragVector)
            up()
        }
        composeTestRule.waitForIdle()

        // Verify genuine assignment without shortcuts
        assertNotNull("Expected changedTx to be assigned, but was null", changedTx)
        assertEquals(101L, changedTx?.id)
        assertNotNull("Expected changedCat to be assigned, but was null", changedCat)
        assertEquals(2L, changedCat?.id)
        assertEquals("Кафе", changedCat?.name)

        // Card advances to next transaction
        composeTestRule.onNodeWithTag("inbox_zero_merchant").assertIsDisplayed().assertTextContains("Starbucks Coffee", substring = true)
    }

    @Test
    fun testInboxZero_dragCardUpwardsExcludesAndAdvances() {
        var excludedTx: Transaction? = null

        composeTestRule.setContent {
            DapterTheme {
                InboxZeroSwipeContent(
                    transactions = sampleTransactions,
                    categories = sampleCategories,
                    onConfirm = {},
                    onChange = { _, _ -> },
                    onExclude = { excludedTx = it },
                    onClose = {}
                )
            }
        }

        val cardBounds = composeTestRule.onNodeWithTag("inbox_zero_card").getBoundsInRoot()
        val excludeBounds = composeTestRule.onNodeWithTag("inbox_zero_exclude_target").getBoundsInRoot()

        composeTestRule.onNodeWithTag("inbox_zero_card").performTouchInput {
            val cardCenterX = (cardBounds.left + cardBounds.right).toPx() / 2f
            val cardCenterY = (cardBounds.top + cardBounds.bottom).toPx() / 2f
            val excludeCenterX = (excludeBounds.left + excludeBounds.right).toPx() / 2f
            val excludeCenterY = (excludeBounds.top + excludeBounds.bottom).toPx() / 2f
            val dragVector = Offset(
                excludeCenterX - cardCenterX,
                excludeCenterY - cardCenterY
            )
            down(center)
            moveBy(dragVector)
            up()
        }
        composeTestRule.waitForIdle()

        assertNotNull("Expected excludedTx to be assigned, but was null", excludedTx)
        assertEquals(101L, excludedTx?.id)

        // Card advances to next transaction
        composeTestRule.onNodeWithTag("inbox_zero_merchant").assertIsDisplayed().assertTextContains("Starbucks Coffee", substring = true)
    }

    @Test
    fun testInboxZero_cardAndRadialBubblesDoNotOverlapAtRest() {
        composeTestRule.setContent {
            DapterTheme {
                InboxZeroSwipeContent(
                    transactions = sampleTransactions,
                    categories = sampleCategories,
                    onConfirm = {},
                    onChange = { _, _ -> },
                    onExclude = {},
                    onClose = {}
                )
            }
        }

        val cardBounds = composeTestRule.onNodeWithTag("inbox_zero_card").getBoundsInRoot()
        sampleCategories.forEach { cat ->
            val bubbleBounds = composeTestRule.onNodeWithTag("inbox_zero_category_bubble_${cat.id}").getBoundsInRoot()
            val overlaps = !(bubbleBounds.right <= cardBounds.left ||
                             bubbleBounds.left >= cardBounds.right ||
                             bubbleBounds.bottom <= cardBounds.top ||
                             bubbleBounds.top >= cardBounds.bottom)
            assertFalse("Bubble for ${cat.name} must not overlap card at rest", overlaps)
        }
    }

    @Test
    fun testInboxZero_dragCardBelowThresholdSpringsBackWithoutAdvancing() {
        var changedTx: Transaction? = null
        var excludedTx: Transaction? = null

        composeTestRule.setContent {
            DapterTheme {
                InboxZeroSwipeContent(
                    transactions = sampleTransactions,
                    categories = sampleCategories,
                    onConfirm = {},
                    onChange = { tx, _ -> changedTx = tx },
                    onExclude = { excludedTx = it },
                    onClose = {}
                )
            }
        }

        composeTestRule.onNodeWithTag("inbox_zero_card").performTouchInput {
            down(center)
            moveBy(Offset(15f, 15f))
            up()
        }
        composeTestRule.waitForIdle()

        assertNull("Transaction must not be changed on minor displacement", changedTx)
        assertNull("Transaction must not be excluded on minor displacement", excludedTx)
        composeTestRule.onNodeWithTag("inbox_zero_merchant").assertIsDisplayed().assertTextContains("Magnum Supermarket")
    }

    @Test
    fun testInboxZero_allCompletedDisplaysInboxZeroCelebration() {
        composeTestRule.setContent {
            DapterTheme {
                InboxZeroSwipeContent(
                    transactions = emptyList(),
                    categories = sampleCategories,
                    onConfirm = {},
                    onChange = { _, _ -> },
                    onExclude = {},
                    onClose = {}
                )
            }
        }

        composeTestRule.onNodeWithText("🎉 Inbox Zero!").assertIsDisplayed()
        composeTestRule.onNodeWithText("Все неразобранные операции проверены и разложены по полочкам.").assertIsDisplayed()
        composeTestRule.onNodeWithText("Отлично").assertIsDisplayed()
    }
}
