package ir.lifeplus.gamenethelper

import android.app.Application
import ir.lifeplus.gamenethelper.view.utils.ThemeHelper

// اعمال تم ذخیره‌شده قبل از ساخت اولین اکتیویتی
class GameNetApp : Application() {
    override fun onCreate() {
        super.onCreate()
        ThemeHelper.applySavedMode(this)
    }
}
