package app.dapter.finance.di

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import app.dapter.finance.core.ai.context.AiContextRepository
import app.dapter.finance.core.ai.runtime.BackendMode
import app.dapter.finance.core.ai.runtime.LiteRtLmServiceImpl
import app.dapter.finance.presentation.viewmodel.MainUiStateHolder
import java.io.File
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertSame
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
class M2DiModuleTest {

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
    fun appModule_resolvesOfflineAiSingletons_andExcludesSandboxAndCloudBindings() {
        val context: Context = ApplicationProvider.getApplicationContext()
        val koinApp = startKoin {
            androidContext(context)
            modules(appModule)
        }

        val contextRepo1 = koinApp.koin.get<AiContextRepository>()
        val contextRepo2 = koinApp.koin.get<AiContextRepository>()
        val stateHolder = koinApp.koin.get<MainUiStateHolder>()
        val localService1 = koinApp.koin.get<LiteRtLmServiceImpl>()
        val localService2 = koinApp.koin.get<LiteRtLmServiceImpl>()

        assertNotNull(contextRepo1)
        assertSame(contextRepo1, contextRepo2)
        assertNotNull(stateHolder)
        assertNotNull(localService1)
        assertSame(localService1, localService2)

        // Verify LocalSandboxLlmDelegate is not wired as fallback in production DI
        assertEquals(BackendMode.UNLOADED, localService1.activeBackend.value)
        val appModuleFile = File("src/main/java/app/dapter/finance/di/AppModule.kt")
            .takeIf { it.exists() }
            ?: File("app/src/main/java/app/dapter/finance/di/AppModule.kt")
        if (appModuleFile.exists()) {
            val source = appModuleFile.readText()
            assertFalse(
                "LocalSandboxLlmDelegate must stay absent from AppModule.kt",
                source.contains("LocalSandboxLlmDelegate"),
            )
            listOf(
                "HybridLlmRouter",
                "CloudLlmClient",
                "HttpCloudLlmClient",
                "AiSettingsRepository",
                "NetworkConnectivityMonitor",
            ).forEach { forbidden ->
                assertFalse(
                    "Cloud/routing symbol '$forbidden' must stay absent from AppModule.kt",
                    source.contains(forbidden),
                )
            }
        }

        localService1.close()
    }
}
