package com.example.core

import android.content.Context
import com.example.model.KolkataData
import com.example.model.KolkataSpot
import org.json.JSONArray
import org.json.JSONObject

private const val PREFS_NAME = "kolkata_ride_favorites"
private const val KEY_FAVORITES_JSON = "favorites_json"

object FavoritesStore {

    fun loadFavorites(context: Context): List<KolkataSpot> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_FAVORITES_JSON, null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    val spot = KolkataSpot(
                        name = obj.getString("name"),
                        zone = obj.optString("zone", "Saved"),
                        xNorm = obj.optDouble("xNorm", 0.5).toFloat(),
                        yNorm = obj.optDouble("yNorm", 0.5).toFloat(),
                        lat = obj.optDouble("lat", 22.5535),
                        lng = obj.optDouble("lng", 88.3506),
                        isCustom = obj.optBoolean("isCustom", false)
                    )
                    if (spot.isCustom) KolkataData.registerCustomSpot(spot)
                    add(spot)
                }
            }
        }.getOrDefault(emptyList())
    }

    fun saveFavorites(context: Context, spots: List<KolkataSpot>) {
        val array = JSONArray()
        spots.forEach { spot ->
            val obj = JSONObject()
                .put("name", spot.name)
                .put("zone", spot.zone)
                .put("xNorm", spot.xNorm.toDouble())
                .put("yNorm", spot.yNorm.toDouble())
                .put("lat", spot.lat)
                .put("lng", spot.lng)
                .put("isCustom", spot.isCustom)
            array.put(obj)
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_FAVORITES_JSON, array.toString())
            .apply()
    }
}
