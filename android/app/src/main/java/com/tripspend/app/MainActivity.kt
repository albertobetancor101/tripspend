package com.tripspend.app

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import com.tripspend.app.ui.navigation.TripSpendNavHost
import com.tripspend.app.ui.theme.TripSpendTheme
import dagger.hilt.android.AndroidEntryPoint

/** Hereda de AppCompatActivity para poder cambiar el idioma de la app desde Ajustes. */
@AndroidEntryPoint
class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            TripSpendTheme {
                TripSpendNavHost()
            }
        }
    }
}
