package ai.cosmic.toolkit

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import ai.cosmic.toolkit.ui.CosmicApp
import ai.cosmic.toolkit.ui.theme.CosmicTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val repository = (application as CosmicApplication).repository
        setContent {
            CosmicTheme {
                CosmicApp(repository)
            }
        }
    }
}
