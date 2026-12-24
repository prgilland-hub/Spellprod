package com.spellingpractice.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.spellingpractice.app.ui.SpellingApp
import com.spellingpractice.app.ui.SpellingTheme

class MainActivity : ComponentActivity() {
    private val viewModel: AppViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { SpellingTheme(viewModel.data.theme) { SpellingApp(viewModel) } }
    }

    private val updater get() = (application as SpellingApplication).updater

    override fun onStart() {
        super.onStart()
        viewModel.refreshToday()
        updater?.check()
    }

    override fun onStop() {
        super.onStop()
        // Only from the home screen: installing closes the app, which elsewhere could lose unsaved words.
        if (viewModel.atHome && !isChangingConfigurations) updater?.installInBackground()
        viewModel.speaker.stop()
    }
}
