package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.ai.configureAppCheck
import com.example.ui.SalonApp
import com.example.ui.theme.AIHairSalonTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Must run before any Firebase AI Logic call or ViewModel creation.
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        setContent {
            AIHairSalonTheme {
                SalonApp()
            }
        }
    }
}
