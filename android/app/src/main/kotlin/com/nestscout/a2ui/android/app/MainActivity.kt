package com.nestscout.a2ui.android.app

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nestscout.a2ui.android.core.catalog.theme.NestScoutTheme
import com.nestscout.a2ui.android.feature.search.SearchRoute
import com.nestscout.a2ui.android.feature.search.SearchViewModel

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val appContainer = (application as NestScoutApplication).appContainer
        val searchViewModel = ViewModelProvider(
            this,
            appContainer.searchViewModelFactory,
        )[SearchViewModel::class.java]

        setContent {
            val uiState by searchViewModel.uiState.collectAsStateWithLifecycle()
            val darkTheme = uiState.darkThemeOverride ?: isSystemInDarkTheme()

            LaunchedEffect(darkTheme) {
                val barStyle = if (darkTheme) {
                    SystemBarStyle.dark(Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                }
                enableEdgeToEdge(
                    statusBarStyle = barStyle,
                    navigationBarStyle = barStyle,
                )
            }

            NestScoutTheme(darkTheme = darkTheme) {
                SearchRoute(viewModel = searchViewModel)
            }
        }
    }
}
