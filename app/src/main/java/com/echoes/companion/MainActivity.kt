package com.echoes.companion

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.echoes.companion.ui.EchoesDashboardScreen
import com.echoes.companion.ui.theme.EchoesTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            EchoesTheme {
                EchoesDashboardScreen()
            }
        }
    }
}
