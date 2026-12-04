package ai.cosmic.toolkit.ui.navigation

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

enum class OnboardingStep(val index: Int, val title: String) {
    SPLASH(0, "COSMIC AI Toolkit"),
    APP_INITIALIZATION(1, "Application Initialization"),
    AGENT_SETUP(2, "Agent Setup"),
    PRODUCT_INTRODUCTION(3, "Universal AI Workspace"),
    PERMISSIONS_SETUP(4, "Permissions Setup"),
    BACKGROUND_OPERATION(5, "Background Operation"),
    NOTIFICATION_PERMISSION(6, "Notification Permission"),
    FILE_ACCESS_PERMISSION(7, "File Access Permission"),
    DEVICE_REMOTE_SELECTION(8, "Runtime Selection"),
    ENVIRONMENT_INITIALIZATION(9, "Environment Initialization");

    fun next(): OnboardingStep? = entries.getOrNull(ordinal + 1)
    fun previous(): OnboardingStep? = entries.getOrNull(ordinal - 1)
}

enum class SettingsSection(val title: String, val subtitle: String) {
    GENERAL("General", "Appearance, startup flow, and session defaults"),
    AGENT("Agent", "Capability routing, safety boundaries, and execution mode"),
    PROVIDERS("Providers", "Connected AI providers and encrypted credentials"),
    MODELS("Models", "Model directory, capability filters, and default selection"),
    TOOLS("Tools", "Local and external tool engines with approval gates"),
    PERMISSIONS("Permissions", "Real Android notification and storage permissions"),
    WORKSPACE("Workspace", "Device or remote runtime endpoint and folders"),
    STORAGE("Storage", "Local Room database, cache inspection, and cleanup"),
    SECURITY("Security", "Android Keystore encryption and credential reset"),
    ABOUT("About", "Version, architecture ownership, and build notes")
}

sealed interface CosmicRoute {
    data class Onboarding(val step: OnboardingStep = OnboardingStep.SPLASH) : CosmicRoute
    data object Home : CosmicRoute
    data object Sessions : CosmicRoute
    data class NewSession(val seedName: String = "") : CosmicRoute
    data class Chat(val sessionId: String, val initialMode: String = "Auto") : CosmicRoute
    data class ImageWorkspace(val editMode: Boolean = false) : CosmicRoute
    data class VideoWorkspace(val editMode: Boolean = false) : CosmicRoute
    data object Models : CosmicRoute

    // Provider flow (Settings -> Providers -> Add Provider -> ...)
    data object ProviderDirectory : CosmicRoute
    data class ProviderDetail(val providerId: String) : CosmicRoute
    data class ProviderAuthMethod(val providerId: String) : CosmicRoute
    data class ProviderApiKeyEntry(val providerId: String) : CosmicRoute
    data class ProviderOAuthHandoff(val providerId: String) : CosmicRoute
    data class ProviderAuthWaiting(val providerId: String) : CosmicRoute
    data class ProviderValidation(val providerId: String) : CosmicRoute
    data class ProviderConnected(val providerId: String) : CosmicRoute

    // Settings
    data object SettingsHub : CosmicRoute
    data class SettingsDetail(val section: SettingsSection) : CosmicRoute
}

class CosmicNavController(initialRoute: CosmicRoute = CosmicRoute.Onboarding()) {
    private val backStack = mutableStateListOf<CosmicRoute>(initialRoute)

    var currentRoute: CosmicRoute by mutableStateOf(initialRoute)
        private set

    val canGoBack: Boolean
        get() = backStack.size > 1

    fun navigate(route: CosmicRoute) {
        if (backStack.lastOrNull() == route) return
        backStack.add(route)
        currentRoute = route
    }

    fun replaceRoot(route: CosmicRoute) {
        backStack.clear()
        backStack.add(route)
        currentRoute = route
    }

    fun switchTopLevelTab(tabId: String) {
        val target = when (tabId) {
            "home" -> CosmicRoute.Home
            "sessions" -> CosmicRoute.Sessions
            "models" -> CosmicRoute.Models
            "settings" -> CosmicRoute.SettingsHub
            else -> CosmicRoute.Home
        }
        backStack.clear()
        backStack.add(CosmicRoute.Home)
        if (target != CosmicRoute.Home) {
            backStack.add(target)
        }
        currentRoute = target
    }

    fun popBack(): Boolean {
        if (backStack.size <= 1) return false
        backStack.removeAt(backStack.lastIndex)
        currentRoute = backStack.last()
        return true
    }

    fun popUpToHome() {
        backStack.clear()
        backStack.add(CosmicRoute.Home)
        currentRoute = CosmicRoute.Home
    }
}
