package com.nestscout.a2ui.android.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.ViewModelProvider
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
            NestScoutTheme {
                SearchRoute(viewModel = searchViewModel)
            }
        }
    }
}
