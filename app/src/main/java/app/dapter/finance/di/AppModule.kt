package app.dapter.finance.di

import app.dapter.finance.core.ai.categorization.AiMerchantCategorizer
import app.dapter.finance.core.ai.context.AiContextRepository
import app.dapter.finance.core.ai.insights.AiFinancialInsightEngine
import app.dapter.finance.core.ai.mcp.BlindMcpRelayService
import app.dapter.finance.core.ai.mcp.LocalMcpLoopbackServer
import app.dapter.finance.core.ai.receipt.AiReceiptStructurer
import app.dapter.finance.core.ai.runtime.GoogleHydrogenClient
import app.dapter.finance.core.ai.runtime.LiteRtLmBackendDelegate
import app.dapter.finance.core.ai.runtime.LiteRtLmServiceImpl
import app.dapter.finance.core.ai.runtime.LocalAiModelManager
import app.dapter.finance.data.currency.CurrencyRateService
import app.dapter.finance.data.local.FinDatabase
import app.dapter.finance.data.local.UserProfileManager
import app.dapter.finance.data.repository.FinanceRepository
import app.dapter.finance.domain.parser.DefaultReceiptImageAnalyzer
import app.dapter.finance.domain.parser.ReceiptImageAnalyzer
import app.dapter.finance.presentation.chat.ChatViewModel
import app.dapter.finance.presentation.viewmodel.MainUiStateHolder
import app.dapter.finance.presentation.viewmodel.MainViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.koin.android.ext.koin.androidContext
import org.koin.androidx.viewmodel.dsl.viewModel
import org.koin.dsl.module

val appModule = module {
    single { CoroutineScope(SupervisorJob() + Dispatchers.Default) }

    single<ReceiptImageAnalyzer> { DefaultReceiptImageAnalyzer() }

    single { FinDatabase.getDatabase(androidContext(), get()) }

    single { get<FinDatabase>().accountDao() }
    single { get<FinDatabase>().transactionDao() }
    single { get<FinDatabase>().categoryDao() }
    single { get<FinDatabase>().subcategoryDao() }
    single { get<FinDatabase>().budgetDao() }
    single { get<FinDatabase>().recurringRuleDao() }
    single { get<FinDatabase>().userSettingsDao() }
    single { get<FinDatabase>().goalDao() }
    single { get<FinDatabase>().p2pRuleDao() }
    single { get<FinDatabase>().impulseCooldownDao() }
    single { get<FinDatabase>().debtDao() }
    single { get<FinDatabase>().customParserRuleDao() }
    single { get<FinDatabase>().chatMessageDao() }

    single {
        FinanceRepository(
            accountDao = get(),
            transactionDao = get(),
            categoryDao = get(),
            subcategoryDao = get(),
            budgetDao = get(),
            recurringRuleDao = get(),
            userSettingsDao = get(),
            goalDao = get(),
            p2pRuleDao = get(),
            impulseCooldownDao = get(),
            debtDao = get(),
            customParserRuleDao = get(),
            database = get(),
            chatMessageDao = get()
        )
    }

    single {
        UserProfileManager(
            context = androidContext(),
            userSettingsDao = get(),
            coroutineScope = get()
        )
    }

    single { CurrencyRateService.getInstance(androidContext()) }

    single { AiContextRepository() }

    single { MainUiStateHolder() }

    single {
        LocalAiModelManager(
            context = androidContext(),
            scope = get()
        )
    }

    single { GoogleHydrogenClient() }

    single {
        val context = androidContext()
        LiteRtLmServiceImpl(
            backendDelegate = LiteRtLmBackendDelegate(context = context),
            fallbackDelegate = null,
            scope = get()
        )
    }

    single {
        AiMerchantCategorizer(
            llmService = get(),
            modelManager = get()
        )
    }

    single {
        AiReceiptStructurer(
            llmService = get(),
            modelManager = get()
        )
    }

    single {
        AiFinancialInsightEngine(
            context = androidContext(),
            llmService = get(),
            modelManager = get()
        )
    }

    single { BlindMcpRelayService() }

    single {
        val appCtx = androidContext()
        LocalMcpLoopbackServer(
            relayService = get(),
            contextRepository = get(),
            repository = get(),
            uiStateHolder = get(),
            scope = get(),
            isAppLockedProvider = {
                app.dapter.finance.data.security.BiometricAuthManager.getInstance(appCtx).isLocked.value
            }
        )
    }

    viewModel {
        val stateHolder = get<MainUiStateHolder>()
        MainViewModel(
            repository = get(),
            userProfileManager = get(),
            currencyRateService = get(),
            database = get(),
            stateHolder = stateHolder,
            aiCategorizer = get()
        )
    }

    viewModel {
        val stateHolder = get<MainUiStateHolder>()
        ChatViewModel(
            contextRepository = get(),
            llmService = get(),
            cloudHydrogenClient = get(),
            repository = get(),
            uiStateProvider = { stateHolder.current() },
            modelManager = get(),
            chatMessageDao = get(),
            receiptStructurer = get(),
            receiptImageAnalyzer = get(),
        )
    }
}
