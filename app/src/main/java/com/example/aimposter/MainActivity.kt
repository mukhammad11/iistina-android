// MainActivity.kt
package com.example.aimposter

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.fillMaxSize
import com.example.aimposter.ui.AppNav
import com.example.aimposter.ui.theme.AImposterTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            AImposterTheme {
                Surface(Modifier.fillMaxSize()) { AppNav() }
            }
        }
    }
}