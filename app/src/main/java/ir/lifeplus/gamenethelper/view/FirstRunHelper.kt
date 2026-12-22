package ir.lifeplus.gamenethelper.view

import android.content.Context
import androidx.core.content.edit

object FirstRunHelper {
    private const val PREFS = "app_prefs"
    private const val KEY_FIRST_RUN = "is_first_run"
    private const val KEY_SHOW_INTRO = "show_intro"

    fun isFirstRun(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return prefs.getBoolean(KEY_FIRST_RUN, true)
    }

    fun setNotFirstRun(context: Context) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs.edit { putBoolean(KEY_FIRST_RUN, false) }
    }

    fun shouldShowIntro(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return prefs.getBoolean(KEY_SHOW_INTRO, true)
    }

    fun setShowIntro(context: Context, show: Boolean) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs.edit { putBoolean(KEY_SHOW_INTRO, show) }
    }

}
