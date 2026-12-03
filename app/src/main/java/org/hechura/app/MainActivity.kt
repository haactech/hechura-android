package org.hechura.app

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import org.hechura.app.ui.RootScreen
import org.hechura.app.ui.theme.HechuraTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val obsidian = Color.parseColor("#171412")
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(obsidian),
            navigationBarStyle = SystemBarStyle.dark(obsidian),
        )
        setContent {
            HechuraTheme {
                RootScreen()
            }
        }
    }
}
