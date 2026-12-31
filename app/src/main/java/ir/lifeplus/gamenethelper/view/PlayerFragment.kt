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
import java.util.Locale


//Fragment connected to the fragment_player.xml layout.
//فرگمنت بازیکنان: نمایش شبکه‌ای بازیکنان و دیالوگ افزودن بازیکن جدید با اعتبارسنجی شماره تلفن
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

        //Load the player list through the presenter; it is suspend (Room) so it needs a coroutine.
        //خواندن لیست بازیکنان از پرزنتر؛ چون suspend است (Room) باید داخل coroutine اجرا شود.
        viewLifecycleOwner.lifecycleScope.launch {
            presenter.OnAtttach(this@PlayerFragment, view)
        }

        //Floating button: open the "add player" dialog.
        //دکمهٔ شناور: باز کردن دیالوگ «افزودن بازیکن».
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
                // Phone: convert Persian/Arabic digits to ASCII first, then strip spaces and
                // dashes, so toLong() below can never crash.
                val number = dialogs.edtNumber.editText!!.text.toString().trim()
                    .toAsciiDigits()
                    .replace(Regex("[\\s\\-]+"), "")
                val password = if(dialogs.edtPassword.visibility == View.VISIBLE){ dialogs.edtPassword.editText!!.text.toString().trim() } else { dialogs.edtFullname.editText!!.text.toString().trim() }
                val inviter = dialogs.edtInviter.editText?.text.toString().trim()

                when {
                    //1) Required fields: name or phone empty -> ask again.
                    //۱) فیلدهای الزامی: نام یا شماره خالی بود → درخواست دوباره.
                    name.isEmpty() || number.isEmpty() -> {
                        Toast.makeText(context, getString(R.string.error_fill_required_fields), Toast.LENGTH_SHORT).show()
                    }
                    //2) Any non-digit left after conversion -> reject. This is what stops toLong() from crashing.
                    //۲) بعد از تبدیل، چیزی جز رقم نمانده باشد → رد می‌شود؛ همین جلوی کرش شدن toLong() را می‌گیرد.
                    !number.all { it in '0'..'9' } -> {
                        Toast.makeText(context, getString(R.string.error_phone_digits_only), Toast.LENGTH_SHORT).show()
                    }
                    //3) Iranian mobile numbers are exactly 11 digits (09xxxxxxxxx).
                    //۳) شمارهٔ موبایل ایران دقیقاً ۱۱ رقم است (09xxxxxxxxx).
                    number.length != 11 -> {
                        Toast.makeText(context, getString(R.string.error_phone_length_11), Toast.LENGTH_SHORT).show()
                    }
                    //4) Only now is it safe to call toLong().
                    //۴) فقط در این شاخه فراخوانی toLong() امن است.
                    else -> {
                        val ActionPlayer = PlayerItem(
                            Name = name,
                            Phone = number.toLong(),
                            Username = number,
                            Inviter = inviter)
                        //DB write -> coroutine; the dialog closes only after the save succeeds.
                        //نوشتن در DB → coroutine؛ دیالوگ فقط بعد از موفقیت ذخیره بسته می‌شود.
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
    // Convert Persian (۰..۹) and Arabic (٠..٩) digits to ASCII so toLong() never throws
    // NumberFormatException. Every phone input must pass through this before parsing.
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

        //3-column grid of player cards; name / hours / spent amount per card.
        //شبکهٔ ۳ ستونی کارت‌های بازیکن؛ نام / ساعت / مبلغ خرج‌شده در هر کارت.
        val adapterPlayer = GenericAdapter<PlayerItem>(
            data = Data,
            layoutId = R.layout.item_player,
            bind = { view, item ->
                view.findViewById<TextView>(R.id.txt_PlayerName).text = item.Name
                //2 decimals like the operator list on Home; old rows may still hold a raw
                //double (e.g. 0.016666666666666666 written before the fix).
                //دو رقم اعشار مثل فهرست اپراتورهای Home؛ ردیف‌های قدیمی ممکن است هنوز
                //عددِ خام داشته باشند (مثلاً 0.016666666666666666 قبل از اصلاح).
                view.findViewById<TextView>(R.id.txt_PlayedTime).text = item.PlayedTimeH.toDoubleOrNull()
                    ?.let { String.format(Locale.US, "%.2f", it) } ?: item.PlayedTimeH
                view.findViewById<TextView>(R.id.txt_PayedPrice).text = item.PayedPrice.toString()
                // در نسخه ی 1.0.3 در صورت بودن پلیر در مرکز، آیتم آن به حالت آنلاین تغییر خواهد کرد
                // In version 1.0.3 an item will switch to "online" when the player is at the center.
            },
            // In version 1.0.1 tapping a card will show the player's details.
            // در نسخهٔ 1.0.1 با تپ روی کارت، اطلاعات پلیر نمایش داده خواهد شد.
            onClick = { /* در نسخه ی 1.0.1 اطلاعات پلیر نشان داده خواهد شد */ },
            // In version 1.0.2 a long press will edit the player.
            // در نسخهٔ 1.0.2 با فشار طولانی، ویرایش پلیر ممکن خواهد شد.
            onLongClick = { /* در نسخه ی 1.0.2 قابلیت ویرایش پلیر خواهد آمد */ }
        )

        binding.RcyclerPlayer.adapter = adapterPlayer
        binding.RcyclerPlayer.layoutManager = GridLayoutManager(requireView().context, 3, RecyclerView.VERTICAL,false)
    }

    //Detaching and disconnecting from the presenter
    //جدا شدن از پرزنتر
    override fun onDetach() {
        super.onDetach()

        //isInitialized guard: onCreate may fail before the presenter is created.
        //چک isInitialized: ممکن است onCreate قبل از ساخت پرزنتر شکست بخورد.
        if (::presenter.isInitialized) presenter.OnDetach()

    }
}
