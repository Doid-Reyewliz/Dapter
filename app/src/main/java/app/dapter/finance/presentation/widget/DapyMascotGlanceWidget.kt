package app.dapter.finance.presentation.widget

import android.content.Context
import android.content.Intent
import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.Button
import androidx.glance.ButtonDefaults
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.Action
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.LinearProgressIndicator
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity as actionStartActivityIntent
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.color.ColorProvider as DayNightColorProvider
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.material3.ColorProviders
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import app.dapter.finance.DapterApp
import app.dapter.finance.MainActivity
import app.dapter.finance.R
import app.dapter.finance.data.currency.CurrencyRateService
import app.dapter.finance.data.local.FinDatabase
import app.dapter.finance.data.local.UserProfileManager
import app.dapter.finance.domain.util.MoneyMath
import app.dapter.finance.presentation.localization.AppLanguage
import app.dapter.finance.ui.theme.DarkColorScheme
import app.dapter.finance.ui.theme.FrostSurfaceContainer
import app.dapter.finance.ui.theme.FrostSurfaceContainerHigh
import app.dapter.finance.ui.theme.FrostSurfaceContainerLow
import app.dapter.finance.ui.theme.LightColorScheme
import app.dapter.finance.ui.theme.LightMint
import app.dapter.finance.ui.theme.LightMintDark
import app.dapter.finance.ui.theme.ObsidianSurfaceContainer
import app.dapter.finance.ui.theme.ObsidianSurfaceContainerHigh
import app.dapter.finance.ui.theme.ObsidianSurfaceContainerLow
import app.dapter.finance.ui.theme.OnMintText
import java.util.Calendar
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

enum class DapyWidgetSizeTier {
    COMPACT_SQUARE,
    MEDIUM_COMPANION,
    LARGE_COMPANION,
}

enum class DapyWidgetMood(
    @DrawableRes val drawableRes: Int,
) {
    IDLE(R.drawable.dapy_widget_idle),
    HAPPY(R.drawable.dapy_widget_happy),
    SPEAKING(R.drawable.dapy_widget_speaking),
    THINKING(R.drawable.dapy_widget_thinking),
}

data class DapyWidgetUiData(
    val mood: DapyWidgetMood,
    val statusBadge: String,
    val mascotSpeech: String,
    val heroAmount: String,
    val compactAmount: String,
    val heroLabel: String,
    val spentTodayText: String,
    val monthSummaryText: String,
    val progressPercentText: String,
    val budgetUsedFraction: Float,
    val isOverBudget: Boolean,
    val isWarningPace: Boolean,
    val hasActivity: Boolean,
    val askDapyLabel: String,
    val addExpenseLabel: String,
    val mascotContentDescription: String,
)

fun resolveDapyWidgetTier(size: DpSize): DapyWidgetSizeTier {
    val w = size.width
    val h = size.height
    if (!w.value.isFinite() || !h.value.isFinite()) return DapyWidgetSizeTier.COMPACT_SQUARE
    return when {
        w >= 250.dp && h >= 170.dp -> DapyWidgetSizeTier.LARGE_COMPANION
        w >= 200.dp -> DapyWidgetSizeTier.MEDIUM_COMPANION
        else -> DapyWidgetSizeTier.COMPACT_SQUARE
    }
}

/**
 * Material 3 Expressive home-screen companion widget featuring Dapy with live financial mood,
 * today's Safe-to-Spend status, and one-tap shortcuts to Dapy AI Chat and rapid expense entry.
 */
class DapyMascotGlanceWidget : GlanceAppWidget() {

    companion object {
        val COMPACT_SQUARE_SIZE = DpSize(110.dp, 110.dp)
        val MEDIUM_COMPANION_SIZE = DpSize(220.dp, 110.dp)
        val LARGE_COMPANION_SIZE = DpSize(260.dp, 180.dp)

        val DAPY_WIDGET_SIZES: Set<DpSize> = setOf(
            COMPACT_SQUARE_SIZE,
            MEDIUM_COMPANION_SIZE,
            LARGE_COMPANION_SIZE,
        )

        private val refreshScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        fun updateAllWidgets(context: Context) {
            val appCtx = context.applicationContext
            refreshScope.launch {
                runCatching { DapyMascotGlanceWidget().updateAll(appCtx) }
                runCatching { SafeToSpendGlanceWidget().updateAll(appCtx) }
            }
        }

        private val CardSurface = DayNightColorProvider(
            day = FrostSurfaceContainerLow,
            night = ObsidianSurfaceContainerLow,
        )
        private val SpeechBubbleSurface = DayNightColorProvider(
            day = FrostSurfaceContainer,
            night = ObsidianSurfaceContainer,
        )
        private val MascotAuraSurface = DayNightColorProvider(
            day = Color(0xFFE7EEFF),
            night = Color(0xFF212848),
        )
        private val TrackSurface = DayNightColorProvider(
            day = FrostSurfaceContainerHigh,
            night = ObsidianSurfaceContainerHigh,
        )
        private val HealthyBadgeBg = DayNightColorProvider(
            day = LightMint,
            night = LightMintDark,
        )
        private val HealthyBadgeText = DayNightColorProvider(
            day = OnMintText,
            night = LightMint,
        )
        private val WarningBadgeBg = DayNightColorProvider(
            day = Color(0xFFFEF3C7),
            night = Color(0xFF422F12),
        )
        private val WarningBadgeText = DayNightColorProvider(
            day = Color(0xFF92400E),
            night = Color(0xFFFBBF24),
        )
        private val WarningProgressTint = DayNightColorProvider(
            day = Color(0xFFD97706),
            night = Color(0xFFF59E0B),
        )
        private val AccentPrimaryBg = DayNightColorProvider(
            day = Color(0xFF4F5BD5),
            night = Color(0xFF6B77F5),
        )
        private val AccentTonalBg = DayNightColorProvider(
            day = Color(0xFFE6EAFA),
            night = Color(0xFF272E4F),
        )
        private val AccentTonalText = DayNightColorProvider(
            day = Color(0xFF2A357A),
            night = Color(0xFFD8DFFF),
        )
    }

    override val sizeMode: SizeMode = SizeMode.Responsive(DAPY_WIDGET_SIZES)

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val data = loadDapyWidgetData(context)

        provideContent {
            GlanceTheme(
                colors = ColorProviders(
                    light = LightColorScheme,
                    dark = DarkColorScheme,
                ),
            ) {
                val tier = resolveDapyWidgetTier(LocalSize.current)
                DapyMascotWidgetContent(
                    context = context,
                    data = data,
                    tier = tier,
                )
            }
        }
    }

    private fun resolveLanguage(context: Context): AppLanguage {
        val code = runCatching {
            UserProfileManager(context.applicationContext).profileFlow.value.appLanguage
        }.getOrDefault("ru")
        return when (code.lowercase()) {
            "kk", "kz" -> AppLanguage.KAZAKH
            "en" -> AppLanguage.ENGLISH
            else -> AppLanguage.RUSSIAN
        }
    }

    private fun formatCompactKzt(amount: Double, language: AppLanguage): String {
        val safe = maxOf(0.0, amount)
        val thousandSuffix = when (language) {
            AppLanguage.KAZAKH -> "м"
            AppLanguage.RUSSIAN -> "к"
            AppLanguage.ENGLISH -> "k"
        }
        return when {
            safe >= 1_000_000.0 -> String.format(Locale.US, "%.1fM ₸", safe / 1_000_000.0)
            safe >= 100_000.0 -> "${(safe / 1_000.0).roundToInt()}$thousandSuffix ₸"
            else -> "${MoneyMath.formatMoney(safe)} ₸"
        }
    }

    private suspend fun loadDapyWidgetData(context: Context): DapyWidgetUiData {
        val lang = resolveLanguage(context)
        return try {
            val app = context.applicationContext as? DapterApp
            val db = app?.database ?: FinDatabase.getDatabase(context, CoroutineScope(Dispatchers.IO))

            val cal = Calendar.getInstance()
            val currentYear = cal.get(Calendar.YEAR)
            val currentMonth = cal.get(Calendar.MONTH) + 1
            val currentDay = cal.get(Calendar.DAY_OF_MONTH).coerceAtLeast(1)
            val maxDays = cal.getActualMaximum(Calendar.DAY_OF_MONTH).coerceAtLeast(1)
            val daysRemaining = maxOf(1, maxDays - currentDay + 1)
            val monthKey = String.format(Locale.US, "%04d-%02d", currentYear, currentMonth)

            val todayCal = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val startOfToday = todayCal.timeInMillis

            val monthCal = Calendar.getInstance().apply {
                set(Calendar.DAY_OF_MONTH, 1)
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val startOfMonth = monthCal.timeInMillis

            val allTxs = db.transactionDao().getAllTransactionsSync()
            val monthExpenses = allTxs.filter {
                it.timestamp >= startOfMonth &&
                    it.type == "EXPENSE" &&
                    !it.isExcludedFromAnalytics &&
                    it.splitParentId == null
            }
            val monthSpent = monthExpenses.sumOf { it.amount }
            val spentToday = monthExpenses.filter { it.timestamp >= startOfToday }.sumOf { it.amount }
            val monthIncome = allTxs
                .filter {
                    it.timestamp >= startOfMonth &&
                        it.type == "INCOME" &&
                        !it.isExcludedFromAnalytics &&
                        it.splitParentId == null
                }
                .sumOf { it.amount }

            val hideAmounts = app?.userProfileManager?.profileFlow?.value?.hideWidgetAmounts
                ?: UserProfileManager.isWidgetPrivacyEnabled(context)
            val allBudgets = db.budgetDao().getAllBudgetsSync()
            val budgets = allBudgets.filter { it.monthKey == monthKey }.ifEmpty { allBudgets }
            val accounts = db.accountDao().getAllAccountsSync()
            val rateService = CurrencyRateService.getInstance(context)
            val endOfMonthCal = Calendar.getInstance().apply {
                set(Calendar.DAY_OF_MONTH, maxDays)
                set(Calendar.HOUR_OF_DAY, 23)
                set(Calendar.MINUTE, 59)
                set(Calendar.SECOND, 59)
                set(Calendar.MILLISECOND, 999)
            }
            val nowMs = System.currentTimeMillis()
            val pendingInstallmentsKzt = runCatching {
                db.installmentDao().getActiveInstallmentsSync()
                    .map { it.toDomain() }
                    .filter { !it.isClosed && it.remainingMonths > 0 && it.nextDueDateMillis in nowMs..endOfMonthCal.timeInMillis }
                    .sumOf { rateService.convert(it.monthlyPayment, it.currency.ifBlank { "KZT" }, "KZT") }
            }.getOrDefault(0.0)

            val hasActivity = allTxs.isNotEmpty() || budgets.isNotEmpty() || accounts.any { it.balance > 0.0 }

            val dailySafe: Double
            val referenceBudget: Double
            val usedFraction: Float
            val usedPercent: Int
            val isOverBudget: Boolean
            val isWarningPace: Boolean

            if (budgets.isNotEmpty()) {
                val totalBudget = budgets.sumOf { it.amountLimit + it.rolloverAmount }
                val remaining = maxOf(0.0, totalBudget - monthSpent - pendingInstallmentsKzt)
                dailySafe = remaining / daysRemaining
                referenceBudget = totalBudget
                usedFraction = if (totalBudget > 0.0 && monthSpent > 0.0) {
                    (monthSpent / totalBudget).toFloat().coerceIn(0f, 1f)
                } else {
                    0f
                }
                usedPercent = if (totalBudget > 0.0 && monthSpent > 0.0) {
                    ((monthSpent / totalBudget) * 100.0).roundToInt().coerceAtLeast(0)
                } else {
                    0
                }
                isOverBudget = totalBudget > 0.0 && monthSpent > totalBudget
                val expectedFraction = currentDay.toFloat() / maxDays.toFloat()
                isWarningPace = !isOverBudget && totalBudget > 0.0 && usedFraction > expectedFraction + 0.10f
            } else {
                val liquidBalance = accounts
                    .filter { !it.isArchived && it.type in setOf("CHECKING", "CASH", "CARD", "DEBIT_CARD") }
                    .sumOf { rateService.convert(it.balance, it.currency.ifBlank { "KZT" }, "KZT") }
                val safeLiquid = maxOf(0.0, liquidBalance - pendingInstallmentsKzt)
                dailySafe = safeLiquid / daysRemaining
                referenceBudget = maxOf(safeLiquid + monthSpent, monthIncome, 0.0)
                usedFraction = if (referenceBudget > 0.0 && monthSpent > 0.0) {
                    (monthSpent / referenceBudget).toFloat().coerceIn(0f, 1f)
                } else {
                    0f
                }
                usedPercent = if (monthSpent > 0.0) (usedFraction * 100f).roundToInt() else 0
                isOverBudget = liquidBalance <= 0.0 && monthSpent > 0.0
                isWarningPace = false
            }

            val mood = when {
                !hasActivity -> DapyWidgetMood.IDLE
                isOverBudget || isWarningPace -> DapyWidgetMood.THINKING
                spentToday <= 0.0 -> DapyWidgetMood.HAPPY
                else -> DapyWidgetMood.SPEAKING
            }

            val statusBadge = localizedStatusBadge(lang, hasActivity, isOverBudget, isWarningPace, spentToday <= 0.0)
            val speech = localizedSpeech(lang, hasActivity, isOverBudget, isWarningPace, spentToday <= 0.0)

            val heroAmount = when {
                hideAmounts -> "•••• ₸"
                hasActivity -> "${MoneyMath.formatMoney(dailySafe)} ₸"
                else -> "—"
            }
            val compactAmount = when {
                hideAmounts -> "•••• ₸"
                hasActivity -> formatCompactKzt(dailySafe, lang)
                else -> "—"
            }
            val spentTodayText = when (lang) {
                AppLanguage.KAZAKH -> "Бүгін: ${if (hideAmounts) "•••• ₸" else "${MoneyMath.formatMoney(spentToday)} ₸"}"
                AppLanguage.RUSSIAN -> "Сегодня: ${if (hideAmounts) "•••• ₸" else "${MoneyMath.formatMoney(spentToday)} ₸"}"
                AppLanguage.ENGLISH -> "Today: ${if (hideAmounts) "•••• ₸" else "${MoneyMath.formatMoney(spentToday)} ₸"}"
            }
            val monthSummaryText = if (hideAmounts) {
                "•••• / •••• ₸"
            } else if (hasActivity && referenceBudget > 0.0) {
                "${formatCompactKzt(monthSpent, lang)} / ${formatCompactKzt(referenceBudget, lang)}"
            } else {
                when (lang) {
                    AppLanguage.KAZAKH -> "Осы айда шығын жоқ"
                    AppLanguage.RUSSIAN -> "Пока без трат в этом месяце"
                    AppLanguage.ENGLISH -> "No spending yet this month"
                }
            }

            DapyWidgetUiData(
                mood = mood,
                statusBadge = statusBadge,
                mascotSpeech = speech,
                heroAmount = heroAmount,
                compactAmount = compactAmount,
                heroLabel = when (lang) {
                    AppLanguage.KAZAKH -> "Бүгінге қолжетімді"
                    AppLanguage.RUSSIAN -> "Доступно на сегодня"
                    AppLanguage.ENGLISH -> "Safe to spend today"
                },
                spentTodayText = spentTodayText,
                monthSummaryText = monthSummaryText,
                progressPercentText = "$usedPercent%",
                budgetUsedFraction = usedFraction,
                isOverBudget = isOverBudget,
                isWarningPace = isWarningPace,
                hasActivity = hasActivity,
                askDapyLabel = when (lang) {
                    AppLanguage.KAZAKH -> "Dapy-мен чат"
                    AppLanguage.RUSSIAN -> "Чат с Dapy"
                    AppLanguage.ENGLISH -> "Ask Dapy"
                },
                addExpenseLabel = when (lang) {
                    AppLanguage.KAZAKH -> "+ Шығын"
                    AppLanguage.RUSSIAN -> "+ Трата"
                    AppLanguage.ENGLISH -> "+ Spend"
                },
                mascotContentDescription = "Dapy",
            )
        } catch (_: Exception) {
            DapyWidgetUiData(
                mood = DapyWidgetMood.IDLE,
                statusBadge = "Dapy",
                mascotSpeech = localizedSpeech(lang, hasActivity = false, isOverBudget = false, isWarningPace = false, zeroToday = true),
                heroAmount = "—",
                compactAmount = "—",
                heroLabel = when (lang) {
                    AppLanguage.KAZAKH -> "Бүгінге қолжетімді"
                    AppLanguage.RUSSIAN -> "Доступно на сегодня"
                    AppLanguage.ENGLISH -> "Safe to spend today"
                },
                spentTodayText = "—",
                monthSummaryText = "—",
                progressPercentText = "0%",
                budgetUsedFraction = 0f,
                isOverBudget = false,
                isWarningPace = false,
                hasActivity = false,
                askDapyLabel = when (lang) {
                    AppLanguage.KAZAKH -> "Dapy-мен чат"
                    AppLanguage.RUSSIAN -> "Чат с Dapy"
                    AppLanguage.ENGLISH -> "Ask Dapy"
                },
                addExpenseLabel = when (lang) {
                    AppLanguage.KAZAKH -> "+ Шығын"
                    AppLanguage.RUSSIAN -> "+ Трата"
                    AppLanguage.ENGLISH -> "+ Spend"
                },
                mascotContentDescription = "Dapy",
            )
        }
    }

    private fun localizedStatusBadge(
        lang: AppLanguage,
        hasActivity: Boolean,
        isOverBudget: Boolean,
        isWarningPace: Boolean,
        zeroToday: Boolean,
    ): String = when {
        !hasActivity -> "Dapy"
        isOverBudget -> when (lang) {
            AppLanguage.KAZAKH -> "Асып кетті"
            AppLanguage.RUSSIAN -> "Перерасход"
            AppLanguage.ENGLISH -> "Over limit"
        }
        isWarningPace -> when (lang) {
            AppLanguage.KAZAKH -> "Қарқын жоғары"
            AppLanguage.RUSSIAN -> "Быстрый темп"
            AppLanguage.ENGLISH -> "Fast pace"
        }
        zeroToday -> when (lang) {
            AppLanguage.KAZAKH -> "Тыныш күн"
            AppLanguage.RUSSIAN -> "Спокойный день"
            AppLanguage.ENGLISH -> "Calm day"
        }
        else -> when (lang) {
            AppLanguage.KAZAKH -> "Қалыпты"
            AppLanguage.RUSSIAN -> "В норме"
            AppLanguage.ENGLISH -> "On track"
        }
    }

    private fun localizedSpeech(
        lang: AppLanguage,
        hasActivity: Boolean,
        isOverBudget: Boolean,
        isWarningPace: Boolean,
        zeroToday: Boolean,
    ): String = when {
        !hasActivity -> when (lang) {
            AppLanguage.KAZAKH -> "Сәлем! Қаржы туралы сұра немесе трата қос"
            AppLanguage.RUSSIAN -> "Привет! Спроси о финансах или запиши трату"
            AppLanguage.ENGLISH -> "Hi! Ask about your money or log a spend"
        }
        isOverBudget -> when (lang) {
            AppLanguage.KAZAKH -> "Лимит асып кетті — бірге қарайық па?"
            AppLanguage.RUSSIAN -> "Лимит превышен — разберём траты?"
            AppLanguage.ENGLISH -> "Over budget — let's review together?"
        }
        isWarningPace -> when (lang) {
            AppLanguage.KAZAKH -> "Шығын қарқыны артты — көз салайық"
            AppLanguage.RUSSIAN -> "Темп трат ускорился — заглянем в чат?"
            AppLanguage.ENGLISH -> "Spending picked up — check in with Dapy?"
        }
        zeroToday -> when (lang) {
            AppLanguage.KAZAKH -> "Бүгін шығын жоқ — тамаша бастама!"
            AppLanguage.RUSSIAN -> "Сегодня без трат — лимит свободен!"
            AppLanguage.ENGLISH -> "Zero spend today — full limit open!"
        }
        else -> when (lang) {
            AppLanguage.KAZAKH -> "Тамаша қарқын! Барлығы бақылауда"
            AppLanguage.RUSSIAN -> "Отличный темп! Всё под контролем"
            AppLanguage.ENGLISH -> "Great pace! Everything is on track"
        }
    }

    private fun buildAiChatIntent(context: Context): Intent =
        Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("NAVIGATE_TAB", "AI_CHAT")
        }

    private fun buildQuickAddIntent(context: Context): Intent =
        Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("EXTRA_ACTION_RAPID_EXPENSE", true)
        }

    @Composable
    private fun DapyMascotWidgetContent(
        context: Context,
        data: DapyWidgetUiData,
        tier: DapyWidgetSizeTier,
    ) {
        val openChatAction = actionStartActivityIntent(buildAiChatIntent(context))
        val quickAddAction = actionStartActivityIntent(buildQuickAddIntent(context))

        val statusBg: ColorProvider = when {
            data.isOverBudget -> GlanceTheme.colors.errorContainer
            data.isWarningPace -> WarningBadgeBg
            else -> HealthyBadgeBg
        }
        val statusFg: ColorProvider = when {
            data.isOverBudget -> GlanceTheme.colors.onErrorContainer
            data.isWarningPace -> WarningBadgeText
            else -> HealthyBadgeText
        }
        val progressTint: ColorProvider = when {
            data.isOverBudget -> GlanceTheme.colors.error
            data.isWarningPace -> WarningProgressTint
            else -> AccentPrimaryBg
        }

        when (tier) {
            DapyWidgetSizeTier.COMPACT_SQUARE -> CompactSquareDapyLayout(
                data = data,
                statusBg = statusBg,
                statusFg = statusFg,
                onOpenChat = openChatAction,
            )
            DapyWidgetSizeTier.MEDIUM_COMPANION -> MediumCompanionDapyLayout(
                data = data,
                statusBg = statusBg,
                statusFg = statusFg,
                onOpenChat = openChatAction,
                onQuickAdd = quickAddAction,
            )
            DapyWidgetSizeTier.LARGE_COMPANION -> LargeCompanionDapyLayout(
                data = data,
                statusBg = statusBg,
                statusFg = statusFg,
                progressTint = progressTint,
                onOpenChat = openChatAction,
                onQuickAdd = quickAddAction,
            )
        }
    }

    /**
     * Custom M3 Expressive Glance pill button avoiding Android `Button` hidden minWidth/padding
     * clipping on 2-cell and 3-cell launcher widgets.
     */
    @Composable
    private fun DapyPillAction(
        text: String,
        onClick: Action,
        backgroundColor: ColorProvider,
        contentColor: ColorProvider,
        modifier: GlanceModifier = GlanceModifier,
        fontSize: androidx.compose.ui.unit.TextUnit = 11.sp,
        cornerRadiusDp: androidx.compose.ui.unit.Dp = 15.dp,
    ) {
        Box(
            modifier = modifier
                .background(backgroundColor)
                .cornerRadius(cornerRadiusDp)
                .clickable(onClick)
                .padding(horizontal = 10.dp, vertical = 4.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = text,
                style = TextStyle(
                    color = contentColor,
                    fontSize = fontSize,
                    fontWeight = FontWeight.Bold,
                ),
                maxLines = 1,
            )
        }
    }

    @Composable
    private fun CompactSquareDapyLayout(
        data: DapyWidgetUiData,
        statusBg: ColorProvider,
        statusFg: ColorProvider,
        onOpenChat: Action,
    ) {
        Box(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(CardSurface)
                .cornerRadius(22.dp)
                .clickable(onOpenChat)
                .padding(8.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = GlanceModifier.fillMaxSize(),
                horizontalAlignment = Alignment.Horizontal.CenterHorizontally,
                verticalAlignment = Alignment.Vertical.CenterVertically,
            ) {
                Box(
                    modifier = GlanceModifier
                        .size(46.dp)
                        .background(MascotAuraSurface)
                        .cornerRadius(23.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        provider = ImageProvider(data.mood.drawableRes),
                        contentDescription = data.mascotContentDescription,
                        contentScale = ContentScale.Fit,
                        modifier = GlanceModifier.size(40.dp),
                    )
                }

                Spacer(modifier = GlanceModifier.height(4.dp))

                Text(
                    text = data.compactAmount,
                    style = TextStyle(
                        color = GlanceTheme.colors.onSurface,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    maxLines = 1,
                )

                Spacer(modifier = GlanceModifier.height(3.dp))

                Box(
                    modifier = GlanceModifier
                        .background(statusBg)
                        .cornerRadius(8.dp)
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = data.statusBadge,
                        style = TextStyle(
                            color = statusFg,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        maxLines = 1,
                    )
                }
            }
        }
    }

    @Composable
    private fun MediumCompanionDapyLayout(
        data: DapyWidgetUiData,
        statusBg: ColorProvider,
        statusFg: ColorProvider,
        onOpenChat: Action,
        onQuickAdd: Action,
    ) {
        Box(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(CardSurface)
                .cornerRadius(24.dp)
                .clickable(onOpenChat)
                .padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
            Row(
                modifier = GlanceModifier.fillMaxSize(),
                verticalAlignment = Alignment.Vertical.CenterVertically,
            ) {
                // Left: Expressive Dapy avatar stage sized cleanly for 110dp widget height
                Box(
                    modifier = GlanceModifier
                        .size(64.dp)
                        .background(MascotAuraSurface)
                        .cornerRadius(32.dp)
                        .clickable(onOpenChat),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        provider = ImageProvider(data.mood.drawableRes),
                        contentDescription = data.mascotContentDescription,
                        contentScale = ContentScale.Fit,
                        modifier = GlanceModifier.size(56.dp),
                    )
                }

                Spacer(modifier = GlanceModifier.width(12.dp))

                // Right: Header + Hero amount + pinned pill actions (total ~76dp <= 90dp inner height)
                Column(
                    modifier = GlanceModifier
                        .defaultWeight()
                        .fillMaxHeight(),
                ) {
                    Row(
                        modifier = GlanceModifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Vertical.CenterVertically,
                    ) {
                        Text(
                            text = data.heroLabel,
                            modifier = GlanceModifier.defaultWeight(),
                            style = TextStyle(
                                color = GlanceTheme.colors.onSurfaceVariant,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Medium,
                            ),
                            maxLines = 1,
                        )
                        Spacer(modifier = GlanceModifier.width(6.dp))
                        Box(
                            modifier = GlanceModifier
                                .background(statusBg)
                                .cornerRadius(8.dp)
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                        ) {
                            Text(
                                text = data.statusBadge,
                                style = TextStyle(
                                    color = statusFg,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                ),
                                maxLines = 1,
                            )
                        }
                    }

                    Spacer(modifier = GlanceModifier.defaultWeight())

                    Text(
                        text = data.heroAmount,
                        style = TextStyle(
                            color = GlanceTheme.colors.onSurface,
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        maxLines = 1,
                    )

                    Spacer(modifier = GlanceModifier.defaultWeight())

                    Row(
                        modifier = GlanceModifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Vertical.CenterVertically,
                    ) {
                        DapyPillAction(
                            text = data.askDapyLabel,
                            onClick = onOpenChat,
                            backgroundColor = AccentPrimaryBg,
                            contentColor = ColorProvider(Color.White),
                            modifier = GlanceModifier
                                .defaultWeight()
                                .height(30.dp),
                            fontSize = 11.sp,
                            cornerRadiusDp = 15.dp,
                        )
                        Spacer(modifier = GlanceModifier.width(6.dp))
                        DapyPillAction(
                            text = "+",
                            onClick = onQuickAdd,
                            backgroundColor = AccentTonalBg,
                            contentColor = AccentTonalText,
                            modifier = GlanceModifier
                                .width(34.dp)
                                .height(30.dp),
                            fontSize = 16.sp,
                            cornerRadiusDp = 15.dp,
                        )
                    }
                }
            }
        }
    }

    @Composable
    private fun LargeCompanionDapyLayout(
        data: DapyWidgetUiData,
        statusBg: ColorProvider,
        statusFg: ColorProvider,
        progressTint: ColorProvider,
        onOpenChat: Action,
        onQuickAdd: Action,
    ) {
        Box(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(CardSurface)
                .cornerRadius(26.dp)
                .clickable(onOpenChat)
                .padding(12.dp),
        ) {
            Column(modifier = GlanceModifier.fillMaxSize()) {
                // Header: Compact Dapy Avatar + Speech Bubble (~48dp)
                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Vertical.CenterVertically,
                ) {
                    Box(
                        modifier = GlanceModifier
                            .size(48.dp)
                            .background(MascotAuraSurface)
                            .cornerRadius(24.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Image(
                            provider = ImageProvider(data.mood.drawableRes),
                            contentDescription = data.mascotContentDescription,
                            contentScale = ContentScale.Fit,
                            modifier = GlanceModifier.size(42.dp),
                        )
                    }

                    Spacer(modifier = GlanceModifier.width(10.dp))

                    Column(
                        modifier = GlanceModifier
                            .defaultWeight()
                            .background(SpeechBubbleSurface)
                            .cornerRadius(14.dp)
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                    ) {
                        Box(
                            modifier = GlanceModifier
                                .background(statusBg)
                                .cornerRadius(8.dp)
                                .padding(horizontal = 6.dp, vertical = 1.dp),
                        ) {
                            Text(
                                text = data.statusBadge,
                                style = TextStyle(
                                    color = statusFg,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                ),
                                maxLines = 1,
                            )
                        }
                        Spacer(modifier = GlanceModifier.height(2.dp))
                        Text(
                            text = data.mascotSpeech,
                            style = TextStyle(
                                color = GlanceTheme.colors.onSurface,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                            ),
                            maxLines = 1,
                        )
                    }
                }

                Spacer(modifier = GlanceModifier.defaultWeight())

                // Hero metric + spent today
                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Vertical.Bottom,
                ) {
                    Column(modifier = GlanceModifier.defaultWeight()) {
                        Text(
                            text = data.heroLabel,
                            style = TextStyle(
                                color = GlanceTheme.colors.onSurfaceVariant,
                                fontSize = 10.sp,
                            ),
                            maxLines = 1,
                        )
                        Text(
                            text = data.heroAmount,
                            style = TextStyle(
                                color = GlanceTheme.colors.onSurface,
                                fontSize = 21.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                            maxLines = 1,
                        )
                    }
                    Spacer(modifier = GlanceModifier.width(6.dp))
                    Text(
                        text = data.spentTodayText,
                        style = TextStyle(
                            color = GlanceTheme.colors.onSurfaceVariant,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Medium,
                        ),
                        maxLines = 1,
                    )
                }

                Spacer(modifier = GlanceModifier.height(4.dp))

                // Honest progress track
                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Vertical.CenterVertically,
                ) {
                    Text(
                        text = data.monthSummaryText,
                        modifier = GlanceModifier.defaultWeight(),
                        style = TextStyle(
                            color = GlanceTheme.colors.onSurfaceVariant,
                            fontSize = 10.sp,
                        ),
                        maxLines = 1,
                    )
                    Spacer(modifier = GlanceModifier.width(6.dp))
                    Text(
                        text = data.progressPercentText,
                        style = TextStyle(
                            color = GlanceTheme.colors.primary,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        maxLines = 1,
                    )
                }

                Spacer(modifier = GlanceModifier.height(3.dp))

                LinearProgressIndicator(
                    progress = data.budgetUsedFraction,
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .cornerRadius(3.dp),
                    color = progressTint,
                    backgroundColor = TrackSurface,
                )

                Spacer(modifier = GlanceModifier.defaultWeight())

                // Pinned Equal-Weight Pill Actions: Chat with Dapy + Quick Expense
                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Vertical.CenterVertically,
                ) {
                    DapyPillAction(
                        text = data.askDapyLabel,
                        onClick = onOpenChat,
                        backgroundColor = AccentPrimaryBg,
                        contentColor = ColorProvider(Color.White),
                        modifier = GlanceModifier
                            .defaultWeight()
                            .height(32.dp),
                        fontSize = 11.sp,
                        cornerRadiusDp = 16.dp,
                    )
                    Spacer(modifier = GlanceModifier.width(8.dp))
                    DapyPillAction(
                        text = data.addExpenseLabel,
                        onClick = onQuickAdd,
                        backgroundColor = AccentTonalBg,
                        contentColor = AccentTonalText,
                        modifier = GlanceModifier
                            .defaultWeight()
                            .height(32.dp),
                        fontSize = 11.sp,
                        cornerRadiusDp = 16.dp,
                    )
                }
            }
        }
    }
}

class DapyMascotWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = DapyMascotGlanceWidget()
}
