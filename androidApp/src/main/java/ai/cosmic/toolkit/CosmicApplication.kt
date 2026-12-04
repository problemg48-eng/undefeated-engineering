package ai.cosmic.toolkit

import android.app.Application
import ai.cosmic.toolkit.data.AppDatabase
import ai.cosmic.toolkit.data.SettingsStore
import ai.cosmic.toolkit.data.SecretStore
import ai.cosmic.toolkit.data.ToolkitRepository
import ai.cosmic.toolkit.provider.OpenAiAdapter

class CosmicApplication : Application() {
    lateinit var repository: ToolkitRepository
        private set

    override fun onCreate() {
        super.onCreate()
        val database = AppDatabase.build(this)
        repository = ToolkitRepository(
            database.sessionDao(), database.messageDao(), SettingsStore(this),
            SecretStore(this), OpenAiAdapter()
        )
    }
}
