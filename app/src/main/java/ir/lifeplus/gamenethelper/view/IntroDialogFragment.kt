package ir.lifeplus.gamenethelper.view

import ir.lifeplus.gamenethelper.R
import android.app.Dialog
import android.os.Bundle
import android.widget.Button
import android.widget.CheckBox
import androidx.fragment.app.DialogFragment
import androidx.appcompat.app.AlertDialog

class IntroDialogFragment : DialogFragment() {

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {

        val view = requireActivity().layoutInflater.inflate(R.layout.dialog_intro, null)

        val dontShowAgain = view.findViewById<CheckBox>(R.id.checkbox_dont_show)
        val btnStart = view.findViewById<Button>(R.id.btn_start)
        val btnLater = view.findViewById<Button>(R.id.btn_later)

        val dialog = AlertDialog.Builder(requireContext())
            .setView(view)
            .create()

        btnStart.setOnClickListener {
            if (dontShowAgain.isChecked) {
                FirstRunHelper.setShowIntro(requireContext(), false)
            }
            FirstRunHelper.setNotFirstRun(requireContext())
            dialog.dismiss()
            (activity as? SplashActivity)?.navigateToMain()
        }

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