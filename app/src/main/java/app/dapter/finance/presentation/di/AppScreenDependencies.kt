package app.dapter.finance.presentation.di

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import app.dapter.finance.core.ai.categorization.AiMerchantCategorizer
import app.dapter.finance.core.ai.insights.AiFinancialInsightEngine
import app.dapter.finance.core.ai.mcp.LocalMcpLoopbackServer
import app.dapter.finance.core.ai.receipt.AiReceiptStructurer
import app.dapter.finance.core.ai.runtime.GoogleHydrogenClient
import app.dapter.finance.core.ai.runtime.LiteRtLmServiceImpl
import app.dapter.finance.core.ai.runtime.LocalAiModelManager

/**
 * Composition-root dependency bag provided once by [app.dapter.finance.MainActivity] via
 * [LocalAppScreenDependencies]. Eliminates direct `GlobalContext.getOrNull()` Service Locator
 * lookups inside UI Composables while keeping standalone Compose previews & Robolectric UI tests
 * crash-proof without a running Koin container.
 */
@Immutable
data class AppScreenDependencies(
    val hydrogenClient: GoogleHydrogenClient? = null,
    val localModelManager: LocalAiModelManager? = null,
    val localLlmService: LiteRtLmServiceImpl? = null,
    val receiptStructurer: AiReceiptStructurer? = null,
    val aiCategorizer: AiMerchantCategorizer? = null,
    val insightEngine: AiFinancialInsightEngine? = null,
    val mcpLoopbackServer: LocalMcpLoopbackServer? = null
)

val LocalAppScreenDependencies = staticCompositionLocalOf { AppScreenDependencies() }
