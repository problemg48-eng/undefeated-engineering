package ai.cosmic.toolkit

import ai.cosmic.toolkit.provider.ModelCapability
import ai.cosmic.toolkit.provider.ProviderRegistry
import ai.cosmic.toolkit.ui.navigation.CosmicNavController
import ai.cosmic.toolkit.ui.navigation.CosmicRoute
import ai.cosmic.toolkit.ui.navigation.OnboardingStep
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CosmicNavigationAndRegistryTest {

    @Test
    fun onboardingStepsFollowCompleteSequence() {
        val steps = OnboardingStep.entries
        assertEquals(10, steps.size)
        assertEquals(OnboardingStep.SPLASH, steps.first())
        assertEquals(OnboardingStep.ENVIRONMENT_INITIALIZATION, steps.last())
        assertEquals(OnboardingStep.NOTIFICATION_PERMISSION, OnboardingStep.BACKGROUND_OPERATION.next())
        assertEquals(OnboardingStep.FILE_ACCESS_PERMISSION, OnboardingStep.NOTIFICATION_PERMISSION.next())
    }

    @Test
    fun navigationBackStackAndTabSwitchingWorkCleanly() {
        val nav = CosmicNavController(CosmicRoute.Home)
        assertFalse(nav.canGoBack)

        nav.navigate(CosmicRoute.NewSession(""))
        assertTrue(nav.canGoBack)
        assertEquals(CosmicRoute.NewSession(""), nav.currentRoute)

        assertTrue(nav.popBack())
        assertEquals(CosmicRoute.Home, nav.currentRoute)

        nav.switchTopLevelTab("settings")
        assertEquals(CosmicRoute.SettingsHub, nav.currentRoute)
        assertTrue(nav.canGoBack)

        nav.popUpToHome()
        assertEquals(CosmicRoute.Home, nav.currentRoute)
        assertFalse(nav.canGoBack)
    }

    @Test
    fun providerDirectoryContainsRequiredEightProvidersWithHonestOAuthAndAdapterFlags() {
        val ids = ProviderRegistry.providers.map { it.id }.toSet()
        assertEquals(
            setOf(
                "openai",
                "deepseek",
                "anthropic",
                "gemini",
                "openrouter",
                "xai",
                "mistral",
                "custom-openai-compatible"
            ),
            ids
        )
        val openAi = ProviderRegistry.findProvider("openai")!!
        assertTrue(openAi.adapterImplemented)
        assertFalse(openAi.oauthConfigured)

        ProviderRegistry.providers
            .filter { it.id != "openai" }
            .forEach { provider ->
                assertFalse("Adapter should not be marked live for ${provider.id}", provider.adapterImplemented)
                assertFalse("OAuth should not be marked configured for ${provider.id}", provider.oauthConfigured)
            }
    }

    @Test
    fun modelRegistryCoversAllEightCapabilityLabels() {
        val covered = ProviderRegistry.models.flatMap { it.capabilities }.toSet()
        ModelCapability.entries.forEach { cap ->
            assertTrue("Missing model capability in registry: ${cap.label}", cap in covered)
        }
    }
}
