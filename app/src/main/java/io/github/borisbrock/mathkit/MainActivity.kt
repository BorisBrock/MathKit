package io.github.borisbrock.mathkit

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import io.github.borisbrock.mathkit.ui.MathKitApp
import io.github.borisbrock.mathkit.ui.theme.MathKitTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MathKitTheme {
                MathKitApp()
            }
        }
    }
}
