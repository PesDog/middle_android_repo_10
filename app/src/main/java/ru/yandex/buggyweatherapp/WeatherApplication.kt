package ru.yandex.buggyweatherapp

import android.app.Application
import ru.yandex.buggyweatherapp.utils.ImageLoader
import ru.yandex.buggyweatherapp.utils.LocationTracker

class WeatherApplication : Application() {

    // Убраем статическое хранение Context, которое вызывает утечки памяти
    
    override fun onCreate() {
        super.onCreate()

        // Инициализация ImageLoader с ApplicationContext
        ImageLoader.initialize(applicationContext)
        // Инициализация LocationTracker
        LocationTracker.getInstance(applicationContext)
    }

    // Чистим кэш при нехватке памяти
    override fun onLowMemory() {
        super.onLowMemory()
        ImageLoader.clearCache()
    }
}