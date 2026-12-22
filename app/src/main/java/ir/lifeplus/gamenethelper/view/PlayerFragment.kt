package ir.lifeplus.gamenethelper.view

import android.R.attr.height
import android.R.attr.width
import android.annotation.SuppressLint
import android.app.AlertDialog
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.graphics.drawable.BitmapDrawable
import android.os.Build
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import android.widget.Toast
import androidx.annotation.RequiresApi
import androidx.core.graphics.drawable.toDrawable
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import ir.lifeplus.gamenethelper.ContractPV
import ir.lifeplus.gamenethelper.R
import ir.lifeplus.gamenethelper.databinding.DialogPlayerBinding
import ir.lifeplus.gamenethelper.databinding.FragmentPlayerBinding
import ir.lifeplus.gamenethelper.model.PlayerItem
import ir.lifeplus.gamenethelper.presenter.PlayerPresenter
import kotlinx.coroutines.launch


class PlayerFragment : Fragment() , ContractPV.PlayerView{
    lateinit var binding: FragmentPlayerBinding
    lateinit var presenter : ContractPV.PlayerPresenter

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        binding = FragmentPlayerBinding.inflate(layoutInflater, container, false)
        presenter = PlayerPresenter()
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        viewLifecycleOwner.lifecycleScope.launch {
            presenter.OnAtttach(this@PlayerFragment, view)
        }

        binding.fab.setOnClickListener {
            val alert = AlertDialog.Builder(context).create()
            val dialogs = DialogPlayerBinding.inflate(layoutInflater)
            alert.setView(dialogs.root)
            alert.setCancelable(true)
            alert.show()
            dialogs.btnSubmit.setOnClickListener {
                val name = dialogs.edtFullname.editText!!.text.toString().trim()
                // شماره تلفن: اول ارقام فارسی/عربی به انگلیسی تبدیل می‌شود و بعد
                // فاصله و خط تیره حذف می‌شود تا toLong() کرش نکند
                val number = dialogs.edtNumber.editText!!.text.toString().trim()
                    .toAsciiDigits()
                    .replace(Regex("[\\s\\-]+"), "")
                val password = if(dialogs.edtPassword.visibility == View.VISIBLE){ dialogs.edtPassword.editText!!.text.toString().trim() } else { dialogs.edtFullname.editText!!.text.toString().trim() }
                val inviter = dialogs.edtInviter.editText?.text.toString().trim()

                when {
                    name.isEmpty() || number.isEmpty() -> {
                        Toast.makeText(context, getString(R.string.error_fill_required_fields), Toast.LENGTH_SHORT).show()
                    }
                    !number.all { it in '0'..'9' } -> {
                        Toast.makeText(context, getString(R.string.error_phone_digits_only), Toast.LENGTH_SHORT).show()
                    }
                    number.length != 11 -> {
                        Toast.makeText(context, getString(R.string.error_phone_length_11), Toast.LENGTH_SHORT).show()
                    }
                    else -> {
                        val ActionPlayer = PlayerItem(
                            Name = name,
                            Phone = number.toLong(),
                            Username = number,
                            Inviter = inviter)
                        viewLifecycleOwner.lifecycleScope.launch {
                            presenter.AddPlayer(ActionPlayer)
                            alert.dismiss()
                        }
                    }
                }
            }
        }
    }

    // تبدیل ارقام فارسی (۰..۹) و عربی (٠..٩) به انگلیسی تا toLong() کرش نکند
    private fun String.toAsciiDigits(): String {
        val sb = StringBuilder(length)
        for (c in this) {
            sb.append(
                when (c) {
                    in '۰'..'۹' -> '0' + (c - '۰')
                    in '٠'..'٩' -> '0' + (c - '٠')
                    else -> c
                }
            )
        }
        return sb.toString()
    }

    override fun Run(Data: List<PlayerItem>) {

        val adapterPlayer = GenericAdapter<PlayerItem>(
            data = Data,
            layoutId = R.layout.item_player,
            bind = { view, item ->
                view.findViewById<TextView>(R.id.txt_PlayerName).text = item.Name
                view.findViewById<TextView>(R.id.txt_PlayedTime).text = item.PlayedTimeH
                view.findViewById<TextView>(R.id.txt_PayedPrice).text = item.PayedPrice.toString()
                // در نسخه ی 1.0.3 در صورت بودن پلیر در مرکز، آیتم آن به حالت آنلاین تغییر خواهد کرد
            },
            onClick = { /* در نسخه ی 1.0.1 اطلاعات پلیر نشان داده خواهد شد */ },
            onLongClick = { /* در نسخه ی 1.0.2 قابلیت ویرایش پلیر خواهد آمد */ }
        )

        binding.RcyclerPlayer.adapter = adapterPlayer
        binding.RcyclerPlayer.layoutManager = GridLayoutManager(requireView().context, 3, RecyclerView.VERTICAL,false)
    }

    //Detaching and disconnecting from the presenter
    override fun onDetach() {
        super.onDetach()

        if (::presenter.isInitialized) presenter.OnDetach()

    }
}
