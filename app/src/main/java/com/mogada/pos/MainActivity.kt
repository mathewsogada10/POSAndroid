package com.mogada.pos

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.mogada.pos.core.network.PosApi
import com.mogada.pos.core.security.SecureStore
import com.mogada.pos.core.settings.AppearancePreferences
import com.mogada.pos.data.repository.PosRepository
import com.mogada.pos.ui.PosApp
import com.mogada.pos.ui.PosViewModel
import com.mogada.pos.ui.theme.PosTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val factory = viewModelFactory {
            initializer { PosViewModel(PosRepository(PosApi(), SecureStore(applicationContext))) }
        }
        val appearance = AppearancePreferences(applicationContext)
        setContent {
            var darkTheme by remember { mutableStateOf(appearance.darkTheme) }
            LaunchedEffect(darkTheme) {
                val style =
                    if (darkTheme) SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                    else
                        SystemBarStyle.light(
                            android.graphics.Color.TRANSPARENT,
                            android.graphics.Color.TRANSPARENT,
                        )
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }
            PosTheme(darkTheme) {
                Surface(Modifier.fillMaxSize()) {
                    PosApp(viewModel(factory = factory), darkTheme) { enabled ->
                        appearance.darkTheme = enabled
                        darkTheme = enabled
                    }
                }
            }
        }
    }
}
