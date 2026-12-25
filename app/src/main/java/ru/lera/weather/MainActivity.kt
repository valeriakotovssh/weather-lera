package ru.lera.weather

// Точка входа: с этого файла приложение запускается
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels

class MainActivity : ComponentActivity() {
    // Подключаем "мозг" приложения
    private val vm: WeatherViewModel by viewModels()

    // Выполняется при открытии приложения
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            WeatherTheme {
                // Показываем тот экран, который сейчас выбран
                when (vm.screen) {
                    Screen.HOME -> HomeScreen(vm)
                    Screen.SEARCH -> SearchScreen(vm)
                    Screen.MAP -> MapScreen(vm)
                }
            }
        }
    }
}
