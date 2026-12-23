package ir.lifeplus.gamenethelper.view

import ir.lifeplus.gamenethelper.R
import android.app.Dialog
import android.os.Bundle
import android.widget.Button
import android.widget.CheckBox
import androidx.fragment.app.DialogFragment
import androidx.appcompat.app.AlertDialog

//Welcome dialog shown by SplashActivity on a fresh install: "Start" / "Later" plus a
//"do not show again" checkbox. Both buttons end the dialog the same way; only the checkbox differs.
//دیالوگ خوش‌آمد که SplashActivity در نصب تازه نشان می‌دهد: «شروع» / «بعداً» به‌همراه چک‌باکس
//«دیگر نشان نده». هر دو دکمه یک‌جور دیالوگ را می‌بندند؛ فقط چک‌باکس فرق دارد.
class IntroDialogFragment : DialogFragment() {

    //Build the dialog from dialog_intro.xml and wire its two buttons.
    //ساخت دیالوگ از dialog_intro.xml و اتصال دو دکمهٔ آن.
    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {

        val view = requireActivity().layoutInflater.inflate(R.layout.dialog_intro, null)

        val dontShowAgain = view.findViewById<CheckBox>(R.id.checkbox_dont_show)
        val btnStart = view.findViewById<Button>(R.id.btn_start)
        val btnLater = view.findViewById<Button>(R.id.btn_later)

        val dialog = AlertDialog.Builder(requireContext())
            .setView(view)
            .create()

        //"Start": remember the choice, close the dialog and continue into the app.
        //"شروع": انتخاب ذخیره می‌شود، دیالوگ بسته می‌شود و اپ ادامه پیدا می‌کند.
        btnStart.setOnClickListener {
            //Persist "never show this again" only when the box is ticked.
            //«دیگر نشان نده» فقط وقتی چک‌باکس تیک خورده ذخیره می‌شود.
            if (dontShowAgain.isChecked) {
                FirstRunHelper.setShowIntro(requireContext(), false)
            }
            //Either way the first run is over, so the main screen becomes the default from now on.
            //در هر دو حالت اجرای اولیه تمام است و از این به بعد صفحهٔ اصلی پیش‌فرض است.
            FirstRunHelper.setNotFirstRun(requireContext())
            dialog.dismiss()
            //SplashActivity hosts this dialog and owns the navigation that follows.
            //SplashActivity میزبان این دیالوگ است و ناوبری بعدی را بر عهده دارد.
            (activity as? SplashActivity)?.navigateToMain()
        }

        //"Later" behaves exactly like "Start"; the name only tells the user they can skip the tour.
        //«بعداً» دقیقاً مثل «شروع» عمل می‌کند؛ اسمش فقط به کاربر می‌گوید می‌تواند از تور صرف‌نظر کند.
        btnLater.setOnClickListener {
            if (dontShowAgain.isChecked) {
                FirstRunHelper.setShowIntro(requireContext(), false)
            }
            FirstRunHelper.setNotFirstRun(requireContext())
            dialog.dismiss()
            (activity as? SplashActivity)?.navigateToMain()
        }

        return dialog

    }

}