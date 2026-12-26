package app.dapter.finance.di

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import app.dapter.finance.core.ai.context.AiContextRepository
import app.dapter.finance.core.ai.runtime.BackendMode
import app.dapter.finance.core.ai.runtime.LiteRtLmServiceImpl
import app.dapter.finance.domain.model.Account
import app.dapter.finance.domain.model.AccountType
import app.dapter.finance.domain.model.BankBrand
import app.dapter.finance.presentation.chat.ChatViewModel
import app.dapter.finance.presentation.viewmodel.MainUiState
import app.dapter.finance.presentation.viewmodel.MainUiStateHolder
import java.io.File
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class M3DiModuleTest {

    @Before
    fun setUp() {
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

    @Test
    fun appModule_wiresChatViewModelDirectlyToSingletonOfflineLiteRtLmService_withoutSandbox() {
        val context: Context = ApplicationProvider.getApplicationContext()
        val koinApp = startKoin {
            androidContext(context)
            modules(appModule)
        }

        val contextRepo = koinApp.koin.get<AiContextRepository>()
        val localService = koinApp.koin.get<LiteRtLmServiceImpl>()
        val stateHolder = koinApp.koin.get<MainUiStateHolder>()
        val chatViewModel = koinApp.koin.get<ChatViewModel>()

        assertNotNull(contextRepo)
        assertNotNull(chatViewModel)
        assertEquals(BackendMode.UNLOADED, chatViewModel.activeBackend.value)
        assertFalse(chatViewModel.isModelLoadedInRam.value)

        // ChatViewModel shares the singleton LiteRtLmServiceImpl lifecycle & MainUiStateHolder
        chatViewModel.onChatScreenVisible()
        assertTrue(localService.isScreenActive.value)
        chatViewModel.onChatScreenHidden()
        assertFalse(localService.isScreenActive.value)

        val liveState = MainUiState(
            accounts = listOf(
                Account(
                    id = 1L,
                    name = "Kaspi Gold",
                    type = AccountType.DEBIT_CARD,
                    balance = 175_000.0,
                    currency = "KZT",
                    bankBrand = BankBrand.KASPI,
                    colorHex = "#E53935",
                ),
            ),
            precomputedTotalBalance = 175_000.0,
        )
        stateHolder.update(liveState)
        assertEquals(175_000.0, chatViewModel.uiStateProvider().totalBalance, 0.01)

        val appModuleFile = File("src/main/java/app/dapter/finance/di/AppModule.kt")
            .takeIf { it.exists() }
            ?: File("app/src/main/java/app/dapter/finance/di/AppModule.kt")
        if (appModuleFile.exists()) {
            assertFalse(
                "LocalSandboxLlmDelegate must stay absent from AppModule.kt",
                appModuleFile.readText().contains("LocalSandboxLlmDelegate"),
            )
        }

        localService.close()
    }
}
