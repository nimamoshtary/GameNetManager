package ir.lifeplus.gamenethelper.view.bottomsheet

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.annotation.RequiresApi
import androidx.lifecycle.lifecycleScope
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import ir.lifeplus.gamenethelper.ContractPV
import ir.lifeplus.gamenethelper.R
import ir.lifeplus.gamenethelper.databinding.BottomsheetPaymodelBinding
import ir.lifeplus.gamenethelper.model.FactureItem
import ir.lifeplus.gamenethelper.presenter.PayModelPresenter
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

//Bottom sheet for paying one facture: choose cash ("money") or credit ("Electronic"),
//then PayFacture writes the payment and notifies the invoice list through REQUEST_PAY.
//ورقهٔ پرداخت یک فاکتور: نقدی ("money") یا اعتباری ("Electronic") را انتخاب کنید؛
//سپس PayFacture پرداخت را ثبت می‌کند و لیست فاکتورها را با REQUEST_PAY خبر می‌دهد.
class PayModel : BottomSheetDialogFragment() , ContractPV.PayModelView{
    lateinit var binding: BottomsheetPaymodelBinding
    lateinit var presenter: ContractPV.PayModelPresenter
    companion object {
        //The facture id is passed in the fragment arguments under this key.
        //شناسهٔ فاکتور با این کلید در arguments فرگمنت رد و بدل می‌شود.
        private const val ARG_ID = "arg_id"

        //کلید نتیجه‌ای که PayModel بعد از پرداخت موفق برای FactureFragment می‌فرستد
        //Result key PayModel sends to FactureFragment after a successful payment;
        //FactureFragment listens for it and calls RefreshFactures().
        //کلیدی که FactureFragment گوش می‌دهد و بعد از آن RefreshFactures() را صدا می‌زند.
        const val REQUEST_PAY = "request_pay_facture"

        //Factory: build the sheet for one facture id.
        //کارخانه: ساخت ورقه برای یک شناسهٔ فاکتور مشخص.
        fun newInstance(itemId: Int): PayModel {
            val fragment = PayModel()
            val args = Bundle()
            args.putInt(ARG_ID, itemId)
            fragment.arguments = args
            return fragment
        }
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        binding = BottomsheetPaymodelBinding.inflate(layoutInflater, container, false)
        presenter = PayModelPresenter()
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        //Today's date shown on the sheet — SAME format as everywhere else (yyyy-MM-dd, en/IR).
        //تاریخ امروز روی ورقه — همان قالب همه‌جای اپ (yyyy-MM-dd با Locale("en","IR")) تا آمار پیدا شود.
        val SDF = SimpleDateFormat("yyyy-MM-dd", Locale("en", "IR")).format(Date())
        binding.txtDate.text = SDF

        //Load the facture through the presenter (suspend -> coroutine).
        //خواندن فاکتور از پرزنتر (suspend → coroutine).
        viewLifecycleOwner.lifecycleScope.launch {
            presenter.OnAttach(this@PayModel, view, arguments?.getInt(ARG_ID)!!)
        }

        //Payment method; "money" / "Electronic" are stored data keys — never translate them.
        //روش پرداخت؛ "money" و "Electronic" کلیدهای ذخیره‌شده در دیتابیس‌اند — هرگز ترجمه نشوند.
        var Status = "money"
        binding.RadioGroup.check(R.id.rb_PayMoney)
        //Cash vs credit: dim the unselected option and change the confirm button label.
        //نقدی در برابر اعتباری: گزینهٔ انتخاب‌نشده تیره می‌شود و متن دکمهٔ تأیید عوض می‌شود.
        binding.RadioGroup.setOnCheckedChangeListener { _ , id ->
            when(id){
                R.id.rb_PayMoney -> {
                    binding.apply {
                        rbPayMoney.alpha = 0.7F
                        rbPayElectronic.alpha = 1F
                        btnCheckPay.text = getString(R.string.pay_confirm_cash)
                        Status = "money"
                    }
                }
                R.id.rb_PayElectronic -> {
                    binding.apply {
                        rbPayMoney.alpha = 1F
                        rbPayElectronic.alpha = 0.7F
                        btnCheckPay.text = getString(R.string.pay_confirm_credit)
                        Status = "Electronic"
                    }
                }
            }
        }

        //Confirm payment: write it, notify the invoice list, then close the sheet.
        //تأیید پرداخت: ثبت، خبر دادن به لیست فاکتورها و سپس بستن ورقه.
        binding.btnCheckPay.setOnClickListener {
            //Ignore every further tap while the payment is being written; a second tap
            //used to start a second coroutine that passed the duplicate guard before
            //the first one had written anything.
            //نادیده گرفتن هر لمسِ دیگر تا ثبت پرداخت تمام شود؛ لمس دوم قبلاً coroutine
            //دومی را شروع می‌کرد که قبل از نوشتنِ اولی از محافظ رد می‌شد.
            binding.btnCheckPay.isEnabled = false
            viewLifecycleOwner.lifecycleScope.launch {
                //PayFacture re-reads the facture and refuses one that is already paid,
                //so this button can never double-charge (the RefreshFactures guard).
                //PayFacture فاکتور را دوباره می‌خواند و اگر پرداخت شده باشد رد می‌کند؛
                //پس این دکمه هرگز دوباره نمی‌گیرد (محافظ RefreshFactures).
                presenter.PayFacture( arguments?.getInt(ARG_ID)!! ,Status )

                //به فرگمنت فاکتور اطلاع داده می‌شود تا لیست رفرش شود؛
                //هم وضعیت پرداخت درست دیده شود، هم پرداخت مجدد ممکن نباشد
                //Tell FactureFragment to refresh: the paid state shows up and
                //the same facture cannot be paid a second time.
                parentFragmentManager.setFragmentResult(REQUEST_PAY, Bundle())

                dismiss()
            }
        }

        //Close without paying.
        //بستن بدون پرداخت.
        binding.exit.setOnClickListener {
            dismiss()
        }



    }

    //Show the remaining amount: Price - what has already been paid.
    //نمایش باقی‌ماندهٔ قابل پرداخت: Price − مبلغ پرداخت‌شده.
    override fun Run(Facture: FactureItem) {

        val price = Facture.Price - Facture.PayedPrice
        binding.txtPriceFacture.text = price.toString()

    }

    //Detach from the presenter when the sheet is destroyed.
    //جدا شدن از پرزنتر هنگام از بین رفتن ورقه.
    override fun onDetach() {
        super.onDetach()
        presenter.OnDetach()
    }
}
