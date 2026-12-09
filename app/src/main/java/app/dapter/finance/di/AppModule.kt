package app.dapter.finance.di

import app.dapter.finance.core.ai.context.AiContextRepository
import app.dapter.finance.core.ai.runtime.LiteRtLmBackendDelegate
import app.dapter.finance.core.ai.runtime.LiteRtLmServiceImpl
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
            customParserRuleDao = get()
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
        val context = androidContext()
        LiteRtLmServiceImpl(
            backendDelegate = LiteRtLmBackendDelegate(context = context),
            fallbackDelegate = null,
            scope = get()
        )
    }

    viewModel {
        val stateHolder = get<MainUiStateHolder>()
        MainViewModel(
            repository = get(),
            userProfileManager = get(),
            currencyRateService = get(),
            database = get(),
            stateHolder = stateHolder
        )
    }

    viewModel {
        val stateHolder = get<MainUiStateHolder>()
        ChatViewModel(
            contextRepository = get(),
            llmService = get(),
            repository = get(),
            uiStateProvider = { stateHolder.current() }
        )
    }
}
