package ru.yandex.buggyweatherapp.utils

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.widget.ImageView
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.URL
import java.util.concurrent.ConcurrentHashMap

object ImageLoader {
    
    private lateinit var appContext: Context
    
    // Кэш растет бесконечно, ограничил его и добавил метод очистки
    private val imageCache = ConcurrentHashMap<String, Bitmap>()
    private const val MAX_CACHE_SIZE = 50
    private val coroutineScope = CoroutineScope(Dispatchers.Main + Job())

    // Здесь утечка будет из-за хранения ссылок на ImageView
    
    fun initialize(context: Context) {
        appContext = context.applicationContext
    }
    
    
    suspend fun loadImage(url: String): Bitmap? {
        return if (imageCache.containsKey(url)) {
            imageCache[url]
        } else {
            try {
                
                val bitmap = withContext(Dispatchers.IO) {
                    val connection = URL(url).openConnection()
                    connection.connectTimeout = 5000
                    connection.readTimeout = 5000
                    connection.connect()
                    
                    val inputStream = connection.getInputStream()
                    val bitmap = BitmapFactory.decodeStream(inputStream)
                    inputStream.close()

                    // Использую addToCache вместо прямого добавления
                    if (bitmap != null) {
                        addToCache(url, bitmap)
                    }
                    bitmap
                }
                bitmap
            } catch (e: Exception) {
                
                null
            }
        }
    }
    
    
    fun loadImageSync(url: String): Bitmap? {
        return if (imageCache.containsKey(url)) {
            imageCache[url]
        } else {
            try {
                val connection = URL(url).openConnection()
                connection.connectTimeout = 5000
                connection.readTimeout = 5000
                connection.connect()

                val inputStream = connection.getInputStream()
                val bitmap = BitmapFactory.decodeStream(inputStream)
                inputStream.close()

                // Использую addToCache вместо прямого добавления
                if (bitmap != null) {
                    addToCache(url, bitmap)
                }
                bitmap
            } catch (e: Exception) {
                null
            }
        }
    }


    fun loadInto(url: String, imageView: ImageView) {
        // Создает утечку

        if (imageCache.containsKey(url)) {
            imageView.setImageBitmap(imageCache[url])
        } else {
            // Корутина вместо создания нового Thread для каждой загрузки
            coroutineScope.launch {
                val bitmap = loadImage(url)
                withContext(Dispatchers.Main) {
                    bitmap?.let { imageView.setImageBitmap(it) }
                }
            }
        }
    }

    fun clearCache() {
        imageCache.clear()
    }

    private fun addToCache(url: String, bitmap: Bitmap) {
        if (imageCache.size >= MAX_CACHE_SIZE) {
            imageCache.keys.firstOrNull()?.let { imageCache.remove(it) }
        }
        imageCache[url] = bitmap
    }
    
    
}