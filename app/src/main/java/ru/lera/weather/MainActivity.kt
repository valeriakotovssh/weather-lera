package ru.lera.weather

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels

class MainActivity : ComponentActivity() {
    private val vm: WeatherViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            WeatherTheme {
                when (vm.screen) {
                    Screen.HOME -> HomeScreen(vm)
                    Screen.SEARCH -> SearchScreen(vm)
                    Screen.MAP -> MapScreen(vm)
                }
            }
        }
    }
}
