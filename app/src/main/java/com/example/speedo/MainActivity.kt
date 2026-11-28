package com.example.speedo

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.speedo.ui.SpeedoApp
import com.example.speedo.ui.SpeedoTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SpeedoTheme {
                SpeedoApp(onClose = { finishAndRemoveTask() })
            }
        }
    }
}
