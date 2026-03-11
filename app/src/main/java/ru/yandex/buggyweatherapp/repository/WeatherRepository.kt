package ru.yandex.buggyweatherapp.repository

import com.google.gson.JsonObject
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response
import ru.yandex.buggyweatherapp.api.RetrofitInstance
import ru.yandex.buggyweatherapp.model.Location
import ru.yandex.buggyweatherapp.model.WeatherData

class WeatherRepository {
    
    
    private val weatherApi = RetrofitInstance.weatherApi
    
    
    private var cachedWeatherData: WeatherData? = null
    
    
    fun getWeatherData(location: Location, callback: (WeatherData?, Exception?) -> Unit) {
        // Использую enqueue для асинхронного выполнения запросов
        weatherApi.getCurrentWeather(location.latitude, location.longitude).enqueue(object : Callback<JsonObject> {
                override fun onResponse(call: Call<JsonObject>, response: Response<JsonObject>) {
                    if (response.isSuccessful && response.body() != null) {
                            try {
                                val json = response.body()!!
                                val weatherData = parseWeatherData(json, location)
                                cachedWeatherData = weatherData
                                callback(weatherData, null)
                            } catch (e: Exception) {
                                callback(null, Exception("Error parsing weather data: ${e.message}"))
                            }
                        } else {
                            callback(null, Exception("Empty response body"))
                        }
                }

                override fun onFailure(call: Call<JsonObject>, t: Throwable) {
                    callback(null, Exception(t))
                }
            })
        }
    
    fun getWeatherByCity(cityName: String, callback: (WeatherData?, Exception?) -> Unit) {
        weatherApi.getWeatherByCity(cityName).enqueue(object : Callback<JsonObject> {
            override fun onResponse(call: Call<JsonObject>, response: Response<JsonObject>) {
                if (response.isSuccessful && response.body() != null) {
                    try {
                        val json = response.body()!!
                        val location = extractLocationFromResponse(json)
                        val weatherData = parseWeatherData(json, location)
                        callback(weatherData, null)
                    } catch (e: Exception) {
                        
                        callback(null, e)
                    }
                } else {
                    callback(null, Exception("Error fetching weather data"))
                }
            }
            
            override fun onFailure(call: Call<JsonObject>, t: Throwable) {
                callback(null, Exception(t))
            }
        })
    }
    
    
    private fun parseWeatherData(json: JsonObject, location: Location): WeatherData {
        // Добавил безопасное извлечение данных
        val main = json.getAsJsonObject("main") ?: throw IllegalArgumentException("Missing 'main' field")
        val wind = json.getAsJsonObject("wind") ?: JsonObject()
        val sys = json.getAsJsonObject("sys") ?: JsonObject()
        val weatherArray = json.getAsJsonArray("weather")
        val weather = if (weatherArray != null && weatherArray.size() > 0) {
            weatherArray.get(0).asJsonObject
        } else {
            JsonObject()
        }
        val clouds = json.getAsJsonObject("clouds") ?: JsonObject()

        return WeatherData(
            cityName = json.get("name")?.asString ?: location.name ?: "Unknown",
            country = sys.get("country")?.asString ?: "",
            temperature = main.get("temp")?.asDouble ?: 0.0,
            feelsLike = main.get("feels_like")?.asDouble ?: 0.0,
            minTemp = main.get("temp_min")?.asDouble ?: 0.0,
            maxTemp = main.get("temp_max")?.asDouble ?: 0.0,
            humidity = main.get("humidity")?.asInt ?: 0,
            pressure = main.get("pressure")?.asInt ?: 0,
            windSpeed = wind.get("speed")?.asDouble ?: 0.0,
            windDirection = wind.get("deg")?.asInt ?: 0,
            description = weather.get("description")?.asString ?: "",
            icon = weather.get("icon")?.asString ?: "",
            cloudiness = clouds.get("all")?.asInt ?: 0,
            sunriseTime = sys.get("sunrise")?.asLong ?: 0L,
            sunsetTime = sys.get("sunset")?.asLong ?: 0L,
            timezone = json.get("timezone")?.asInt ?: 0,
            timestamp = json.get("dt")?.asLong ?: 0L,
            rawApiData = json.toString(),
            rain = json.getAsJsonObject("rain")?.get("1h")?.asDouble,
            snow = json.getAsJsonObject("snow")?.get("1h")?.asDouble
        )
    }

    private fun extractLocationFromResponse(json: JsonObject): Location {
        val coord = json.getAsJsonObject("coord") ?: JsonObject()
        val lat = coord.get("lat")?.asDouble ?: 0.0
        val lon = coord.get("lon")?.asDouble ?: 0.0
        val name = json.get("name")?.asString ?: ""
        
        return Location(lat, lon, name)
    }
}