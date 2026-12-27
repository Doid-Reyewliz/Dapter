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
import app.dapter.finance.core.domain.deduplication.TransactionDeduplicator
import app.dapter.finance.data.currency.CurrencyRateService
import app.dapter.finance.data.local.FinDatabase
import app.dapter.finance.data.local.UserProfileManager
import app.dapter.finance.data.notification.NotificationHelper
import app.dapter.finance.data.repository.FinanceRepository
import app.dapter.finance.domain.parser.DefaultReceiptImageAnalyzer
import app.dapter.finance.domain.parser.ReceiptImageAnalyzer
import app.dapter.finance.domain.usecase.BankNotificationIngestionUseCase
import app.dapter.finance.domain.usecase.BudgetAndAnomalyAlertEvaluator
import app.dapter.finance.domain.usecase.SharedPrefsBudgetAlertDedupStore
import app.dapter.finance.domain.usecase.StatementImportCoordinator
import app.dapter.finance.domain.usecase.TransactionRecategorizationCoordinator
import app.dapter.finance.presentation.chat.ChatViewModel
import app.dapter.finance.presentation.viewmodel.MainUiStateHolder
import app.dapter.finance.presentation.viewmodel.MainViewModel
import app.dapter.finance.presentation.widget.DapyMascotGlanceWidget
import app.dapter.finance.presentation.widget.SafeToSpendGlanceWidget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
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
    single { get<FinDatabase>().installmentDao() }

    single { CurrencyRateService.getInstance(androidContext()) }

    single { TransactionDeduplicator.fromSharedPreferences(androidContext()) }

    single {
        val rateService = get<CurrencyRateService>()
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
            chatMessageDao = get(),
            currencyConverter = { amount, from, to -> rateService.convert(amount, from, to) },
            installmentDao = get()
        )
    }

    single {
        UserProfileManager(
            context = androidContext(),
            userSettingsDao = get(),
            coroutineScope = get()
        )
    }

    single {
        BudgetAndAnomalyAlertEvaluator(
            dedupStore = SharedPrefsBudgetAlertDedupStore(androidContext())
        )
    }

    single {
        val appCtx = androidContext()
        val scope = get<CoroutineScope>()
        val rateService = get<CurrencyRateService>()
        BankNotificationIngestionUseCase(
            repository = get(),
            userProfileManager = get(),
            deduplicator = get(),
            onTransactionCaptured = { tx, notification, calibratedBalance, candidateCategories, p2pContact ->
                NotificationHelper.showTransactionCapturedNotification(
                    context = appCtx,
                    tx = tx,
                    bankBrand = notification.bankBrand,
                    calibratedBalance = calibratedBalance,
                    candidateCategories = candidateCategories,
                    p2pContactName = p2pContact
                )
            },
            onCashWithdrawalCaptured = { amount, currency, bankBrand, cashBalance ->
                NotificationHelper.showCashWithdrawalCapturedNotification(
                    context = appCtx,
                    amount = amount,
                    currency = currency,
                    bankBrand = bankBrand,
                    cashBalance = cashBalance
                )
            },
            onDataMutated = {
                scope.launch(Dispatchers.IO) {
                    runCatching { SafeToSpendGlanceWidget.updateAllWidgets(appCtx) }
                    runCatching { DapyMascotGlanceWidget.updateAllWidgets(appCtx) }
                }
            },
            budgetAlertEvaluator = get(),
            exchangeRatesProvider = { rateService.rates.value },
            onSmartAlertsTriggered = { alerts ->
                alerts.forEach { alert ->
                    NotificationHelper.showSmartFinanceAlertNotification(appCtx, alert)
                }
            }
        )
    }

    single { AiContextRepository() }

    single { MainUiStateHolder() }

    single {
        LocalAiModelManager(
            context = androidContext(),
            scope = get()
        )
    }

    single {
        val profileManager = get<UserProfileManager>()
        GoogleHydrogenClient(
            isAirGappedProvider = { profileManager.profileFlow.value.airGappedMode }
        )
    }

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

    single { StatementImportCoordinator(repository = get()) }

    single {
        TransactionRecategorizationCoordinator(
            repository = get(),
            aiCategorizer = get()
        )
    }

    viewModel {
        val stateHolder = get<MainUiStateHolder>()
        val appCtx = androidContext()
        val scope = get<CoroutineScope>()
        MainViewModel(
            repository = get(),
            userProfileManager = get(),
            currencyRateService = get(),
            database = get(),
            stateHolder = stateHolder,
            aiCategorizer = get(),
            deduplicator = get(),
            onWidgetsRefresh = {
                scope.launch(Dispatchers.IO) {
                    runCatching { SafeToSpendGlanceWidget.updateAllWidgets(appCtx) }
                    runCatching { DapyMascotGlanceWidget.updateAllWidgets(appCtx) }
                }
            },
            statementImportCoordinator = get(),
            recategorizationCoordinator = get()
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
