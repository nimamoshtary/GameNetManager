package ir.lifeplus.gamenethelper.view

import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import ir.lifeplus.gamenethelper.databinding.DialogPrivacyConsentBinding

//Shared privacy-policy consent dialog, used by IntroActivity (after "شروع"/Skip)
//and SplashActivity (for users who installed before this dialog existed).
//دیالوگ مشترک پذیرش سیاست حریم خصوصی؛ توسط IntroActivity (بعد از «شروع»/Skip)
//و SplashActivity (برای کاربرانی که قبل از وجود این دیالوگ نصب کرده‌اند) استفاده می‌شود.
object PrivacyConsentDialog {

    //Show the consent dialog; run onAccepted only after the user ticks the box and
    //presses "موافقم و تأیید". If already accepted, onAccepted runs immediately.
    //Decline closes the app (section 1 of the policy: no use without agreement).
    //نمایش دیالوگ موافقت؛ onAccepted فقط بعد از زدن چک‌باکس و فشردن «موافقم و تأیید»
    //اجرا می‌شود. اگر قبلاً پذیرفته شده باشد، onAccepted فوری اجرا می‌شود.
    //انصراف اپ را می‌بندد (بخش ۱ متن: بدون توافق، ادامه ممکن نیست).
    fun show(activity: AppCompatActivity, onAccepted: () -> Unit) {

        // Already accepted on this device -> straight ahead.
        // قبلاً روی این دستگاه پذیرفته شده → مستقیم ادامه.
        if (FirstRunHelper.isPrivacyAccepted(activity)) {
            onAccepted()
            return
        }

        val consent = DialogPrivacyConsentBinding.inflate(activity.layoutInflater)

        //Not cancelable: accept it or leave (the text says an exit is not offered).
        //قابل لغو نیست: بپذیر یا خارج شو (متن می‌گوید راه خروجی نیست).
        val dialog = MaterialAlertDialogBuilder(activity)
            .setView(consent.root)
            .setCancelable(false)
            .create()

        dialog.show()

        //Responsive sizing: on a phone the window takes ~80% of the screen (capped at
        //900dp so a tablet dialog does not become enormous); the ScrollView inside has
        //weight=1, so it absorbs the leftover space and the checkbox/buttons keep
        //their natural height instead of being squeezed.
        //اندازه ریسپانسیو: در گوشی پنجره ~۸۰٪ صفحه را می‌گیرد (با سقف ۹۰۰dp تا در
        //تبلت غول‌پیکر نشود)؛ ScrollView داخلی weight=1 دارد پس فضای باقی‌مانده را
        //خودش می‌گیرد و چک‌باکس و دکمه‌ها به‌جای فشرده شدن، ارتفاع طبیعی‌شان را حفظ
        //می‌کنند.
        val metrics = activity.resources.displayMetrics
        val maxWidth = minOf((metrics.widthPixels * 0.95).toInt(), (640 * metrics.density).toInt())
        val maxHeight = minOf((metrics.heightPixels * 0.8).toInt(), (900 * metrics.density).toInt())
        dialog.window?.setLayout(maxWidth, maxHeight)

        //The confirm button unlocks only after the box is ticked.
        //دکمهٔ تأیید فقط بعد از زدن چک‌باکس باز می‌شود.
        consent.checkboxAcceptPrivacy.setOnCheckedChangeListener { _, checked ->
            consent.btnPrivacyAgree.isEnabled = checked
        }

        consent.btnPrivacyAgree.setOnClickListener {
            FirstRunHelper.setPrivacyAccepted(activity)
            dialog.dismiss()
            onAccepted()
        }

        //Decline = leave the app; the policy cannot be skipped. Anything queued so far
        //was collected without consent, so it is dropped and can never be sent later.
        //انصراف = خروج از اپ؛ سیاست قابل رد شدن نیست. هرچه تا این لحظه صف شده بدون
        //موافقت جمع شده و باید حذف شود تا هرگز بعداً ارسال نشود.
        consent.btnPrivacyDecline.setOnClickListener {
            BaleQueue.clearAll(activity)
            dialog.dismiss()
            activity.finish()
        }
    }
}
