package vip.sowhat.tilo.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import dagger.hilt.android.AndroidEntryPoint
import vip.sowhat.tilo.app.ui.TiloApp
import vip.sowhat.tilo.core.design.theme.TiloTheme

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            TiloTheme {
                TiloApp()
            }
        }
    }
}
