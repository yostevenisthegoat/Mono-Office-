package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.monooffice.core.MonoAppContainer
import com.example.monooffice.ui.MonoOfficeApp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = MonoAppContainer.getInstance(applicationContext)
        setContent {
            MonoOfficeApp(container = container)
        }
    }
}
