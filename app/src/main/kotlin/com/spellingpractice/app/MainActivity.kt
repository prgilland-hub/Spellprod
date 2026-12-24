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
        setContent { SpellingTheme { SpellingApp(viewModel) } }
    }

    override fun onStop() {
        super.onStop()
        viewModel.speaker.stop()
    }
}
