package ir.lifeplus.gamenethelper

import android.app.Application
import ir.lifeplus.gamenethelper.view.utils.ThemeHelper

//Application subclass: runs once before any Activity is created.
//زیرکلاس Application: فقط یک بار و پیش از ساخت هر Activity اجرا می‌شود.
// اعمال تم ذخیره‌شده قبل از ساخت اولین اکتیویتی
// Apply the saved day/night mode before the first Activity is built, so the app never
// flashes the wrong theme on startup.
// اعمال حالت روز/شب ذخیره‌شده پیش از ساخت اولین Activity، تا اپ هنگام شروع
// به اشتباه تم دیگری را یک لحظه نشان ندهد.
class GameNetApp : Application() {
    override fun onCreate() {
        super.onCreate()
        ThemeHelper.applySavedMode(this)
    }
}
