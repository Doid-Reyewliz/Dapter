package app.dapter.finance.domain.heuristics

import app.dapter.finance.domain.model.Category
import app.dapter.finance.domain.model.Transaction
import kotlin.math.roundToInt

data class SplitPreset(
    val id: String,
    val title: String,
    val primaryCategoryKeyword: String,
    val secondaryCategoryKeyword: String,
    val primaryRatio: Double, // e.g. 0.80
    val secondaryRatio: Double // e.g. 0.20
)

data class SplitResult(
    val primaryTransaction: Transaction,
    val secondaryTransaction: Transaction
)

object ReceiptSplitter {

    val PRESETS = listOf(
        SplitPreset(
            id = "groceries_home_80_20",
            title = "80% Еда / 20% Дом",
            primaryCategoryKeyword = "Продукты",
            secondaryCategoryKeyword = "Коммунальные",
            primaryRatio = 0.80,
            secondaryRatio = 0.20
        ),
        SplitPreset(
            id = "groceries_pet_70_30",
            title = "70% Еда / 30% Питомец",
            primaryCategoryKeyword = "Продукты",
            secondaryCategoryKeyword = "Шопинг",
            primaryRatio = 0.70,
            secondaryRatio = 0.30
        ),
        SplitPreset(
            id = "split_50_50",
            title = "50% Личное / 50% Общее",
            primaryCategoryKeyword = "Кафе",
            secondaryCategoryKeyword = "Другое",
            primaryRatio = 0.50,
            secondaryRatio = 0.50
        )
    )

    fun splitByPreset(
        parentTx: Transaction,
        preset: SplitPreset,
        availableCategories: List<Category>
    ): SplitResult {
        val primaryCat = availableCategories.find {
            it.name.contains(preset.primaryCategoryKeyword, ignoreCase = true)
        } ?: availableCategories.find { it.id == parentTx.categoryId }
        ?: availableCategories.firstOrNull()

        val secondaryCat = availableCategories.find {
            it.name.contains(preset.secondaryCategoryKeyword, ignoreCase = true)
        } ?: availableCategories.find { it.name.contains("Другое", ignoreCase = true) }
        ?: availableCategories.lastOrNull()

        val primaryAmount = ((parentTx.amount * preset.primaryRatio * 100).roundToInt()) / 100.0
        val secondaryAmount = ((parentTx.amount - primaryAmount) * 100).roundToInt() / 100.0

        val primaryTx = parentTx.copy(
            amount = primaryAmount,
            categoryId = primaryCat?.id ?: parentTx.categoryId,
            note = if (parentTx.note.isNotBlank()) "${parentTx.note} [Сплит: ${preset.title}]" else "Сплит: ${preset.title}"
        )

        val secondaryTx = Transaction(
            id = 0,
            accountId = parentTx.accountId,
            amount = secondaryAmount,
            currency = parentTx.currency,
            type = parentTx.type,
            categoryId = secondaryCat?.id ?: parentTx.categoryId,
            subcategoryId = null,
            merchant = parentTx.merchant,
            timestamp = parentTx.timestamp + 1, // Slight millisecond offset to keep order
            note = "Сплит часть 2: ${preset.title}",
            tags = parentTx.tags + listOf("rule_split"),
            isAutoCaptured = parentTx.isAutoCaptured,
            splitParentId = parentTx.id
        )

        return SplitResult(primaryTx, secondaryTx)
    }
}
