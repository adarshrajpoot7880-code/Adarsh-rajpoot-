package com.example.game

import android.content.Context
import android.content.SharedPreferences

class GamePreferences(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    var bestScore: Int
        get() = prefs.getInt(KEY_BEST_SCORE, 0)
        set(value) {
            prefs.edit().putInt(KEY_BEST_SCORE, value).apply()
        }

    var soundEnabled: Boolean
        get() = prefs.getBoolean(KEY_SOUND_ENABLED, true)
        set(value) {
            prefs.edit().putBoolean(KEY_SOUND_ENABLED, value).apply()
        }

    var selectedSkin: CarSkin
        get() = CarSkin.fromId(prefs.getString(KEY_SKIN, CarSkin.CRIMSON.id))
        set(value) {
            prefs.edit().putString(KEY_SKIN, value.id).apply()
        }

    private companion object {
        const val PREFS_NAME = "car_fire_battle_prefs"
        const val KEY_BEST_SCORE = "best_score"
        const val KEY_SOUND_ENABLED = "sound_enabled"
        const val KEY_SKIN = "selected_skin"
    }
}
