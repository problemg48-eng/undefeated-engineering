package ai.cosmic.toolkit

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import ai.cosmic.toolkit.data.AppDatabase
import ai.cosmic.toolkit.data.SecretStore
import ai.cosmic.toolkit.data.SettingsStore
import ai.cosmic.toolkit.data.ToolkitRepository
import ai.cosmic.toolkit.provider.OpenAiAdapter
import ai.cosmic.toolkit.ui.CosmicApp
import ai.cosmic.toolkit.ui.navigation.CosmicRoute
import ai.cosmic.toolkit.ui.theme.CosmicTheme
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CosmicUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var database: AppDatabase
    private lateinit var repository: ToolkitRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = ToolkitRepository(
            sessionDao = database.sessionDao(),
            messageDao = database.messageDao(),
            settingsStore = SettingsStore(context),
            secretStore = SecretStore(context),
            openAiAdapter = OpenAiAdapter()
        )
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun homeDashboardNavigatesToNewSessionAndCreatesChatSession() {
        composeRule.setContent {
            CosmicTheme {
                CosmicApp(repository = repository, initialRoute = CosmicRoute.Home)
            }
        }

        composeRule.onNodeWithText("COSMIC AI").assertIsDisplayed()
        composeRule.onNodeWithText("New Session").performClick()

        composeRule.onNodeWithText("Create Session").assertIsDisplayed()
        composeRule.onNodeWithText("e.g. Android UI Architecture").performTextInput("Launch Plan")
        composeRule.onNodeWithText("Create Session").performClick()

        composeRule.onNodeWithText("Launch Plan").assertIsDisplayed()
        composeRule.onNodeWithText("Message COSMIC Agent…").assertIsDisplayed()
    }

    @Test
    fun providerSearchFiltersEntriesAndShowsOAuthUnsupported() {
        composeRule.setContent {
            CosmicTheme {
                CosmicApp(repository = repository, initialRoute = CosmicRoute.ProviderDirectory)
            }
        }

        composeRule.onNodeWithText("OpenAI").assertIsDisplayed()
        composeRule.onNodeWithText("Search OpenAI, DeepSeek, Anthropic, Gemini…")
            .performTextInput("DeepSeek")

        composeRule.onNodeWithText("DeepSeek").assertIsDisplayed()
        composeRule.onNodeWithText("OpenAI").assertDoesNotExist()

        composeRule.onNodeWithText("DeepSeek").performClick()
        composeRule.onNodeWithText("Add Provider Credentials").performClick()
        composeRule.onNodeWithText("NOT CONFIGURED").assertIsDisplayed()
    }

    @Test
    fun settingsHubDisplaysAllRequiredPages() {
        composeRule.setContent {
            CosmicTheme {
                CosmicApp(repository = repository, initialRoute = CosmicRoute.SettingsHub)
            }
        }

        listOf(
            "General",
            "Agent",
            "Providers",
            "Models",
            "Tools",
            "Permissions",
            "Workspace",
            "Storage",
            "Security",
            "About"
        ).forEach { label ->
            composeRule.onNodeWithText(label).assertIsDisplayed()
        }
    }

    @Test
    fun imageGeneratorWorkspaceReportsMissingEngineHonestly() {
        composeRule.setContent {
            CosmicTheme {
                CosmicApp(
                    repository = repository,
                    initialRoute = CosmicRoute.ImageWorkspace(editMode = false)
                )
            }
        }

        composeRule.onNodeWithText("Image Generator").assertIsDisplayed()
        composeRule.onNodeWithText("Describe the image you want to create…")
            .performTextInput("Minimal geometric spacecraft")
        composeRule.onNodeWithText("Generate Image").performClick()
        composeRule.onNodeWithText("Image Backend Unavailable").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Navigate back").assertIsDisplayed()
    }
}
