package ir.lifeplus.gamenethelper.view

import android.os.Bundle
import androidx.fragment.app.Fragment
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.lifecycle.lifecycleScope
import com.github.mikephil.charting.data.PieData
import ir.lifeplus.gamenethelper.ContractPV
import ir.lifeplus.gamenethelper.databinding.FragmentHomeBinding
import ir.lifeplus.gamenethelper.model.StatisticItem
import ir.lifeplus.gamenethelper.presenter.HomePresenter
import ir.lifeplus.gamenethelper.view.bottomsheet.ManageOperator
import kotlinx.coroutines.launch

//Fragment connected to the fragment_home.xml layout
//فرگمنت خانه: داشبورد آمار روزانه (درآمد، سود، مشتریان ثابت، رتبه‌بندی‌ها و نمودار دایره‌ای)
class HomeFragment : Fragment() , ContractPV.HomeView {

    //Connecting the fragment to the layout (View) and the presenter (and then the model)
    //اتصال فرگمنت به لیوت (View) و سپس به پرزنتر (و از طریق آن به مدل)
    lateinit var binding: FragmentHomeBinding
    lateinit var presenter: ContractPV.HomePresenter

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {

        binding = FragmentHomeBinding.inflate(layoutInflater, container, false)
        return binding.root

    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        presenter = HomePresenter()
        //Attach the presenter in order to start the process of displaying the contents of this activity in the view
        //وصل کردن پرزنتر تا نمایش محتوا شروع شود.
        //OnAttach is suspend (it hits Room), so it must run inside a coroutine tied to the
        //view lifecycle: the job is cancelled automatically if the view is destroyed.
        //OnAttach از نوع suspend است (به Room دست می‌زند)، پس باید داخل coroutine با lifecycle
        //نما اجرا شود؛ اگر نما از بین برود coroutine خودکار لغو می‌شود.
        viewLifecycleOwner.lifecycleScope.launch {
            presenter.OnAttach(this@HomeFragment, view)
        }

        //Show the ManageOperator BottomSheet
        //نمایش BottomSheet مدیریت اپراتور
        binding.btnManageoperator.setOnClickListener {

            val bottomSheet = ManageOperator()
            bottomSheet.show(parentFragmentManager, bottomSheet.tag)

        }

    }

    //Receive data from presenter and display it with the items
    //دریافت داده از پرزنتر و نمایش آن‌ها روی Viewها
    override fun Run(item: StatisticItem, popularOP: List<Any>, mostCP: List<Any>, comfortableOP: List<Any>, mostTP: List<Any>) {

        //Calculate profit and income generated from registered customers
        //محاسبهٔ درآمد و سود امروز؛ سود = درآمد کل − هزینه‌ها
        //Pricereceived is written by PayFacture from Price (not PayedPrice).
        //Pricereceived را PayFacture از روی Price می‌نویسد (نه PayedPrice).
        val TodaysIncome = item.Pricereceived
        val TodaysProfit = TodaysIncome - item.PriceSpent
        //Revenue only from invoices that have named (non-anonymous) players.
        //درآمد فقط از فاکتورهایی که بازیکن نام‌دار (غیرناشناس) دارند.
        val RegisteredCustomerIncome = item.PriceWithPlayer

/*        val TodaysExpenses = item.PriceSpent فعلا مخارج ثبت نمیشه که ضرر هم بکنیم
        binding.txtExpenses.text = TodaysExpenses.toString() */

        // Setting data into the views and displaying them
        // قرار دادن داده‌ها در Viewها و نمایششان
        binding.apply {

            txtIncome.text = TodaysIncome.toString()
            txtRegisteredCustomerIncome.text = RegisteredCustomerIncome.toString()
            txtCustomerCount.text = item.PlayerCount.toString()
            txtFactureCount.text = item.FactureCount.toString()
            txtProfit.text = TodaysProfit.toString()
            txtDay.text = item.date

            setTextValues(
                listOf(txtBestCP1Operator, txtBestCP2Operator, txtBestCP3Operator),
                popularOP.map { it.toString() }
            )
            setTextValues(
                listOf(txtBestCP1Count, txtBestCP2Count, txtBestCP3Count),
                mostCP.map { it.toString() }
            )
            setTextValues(
                listOf(txtComfortable1, txtComfortable2, txtComfortable3),
                comfortableOP.map { it.toString() }
            )
            setTextValues(
                listOf(txtMostTimePlay1, txtMostTimePlay2, txtMostTimePlay3),
                mostTP.map { it.toString() }
            )
        }

        //Calculating the required data for rendering the chart
        //محاسبهٔ داده‌های لازم برای رسم نمودار (صدا زدن پرزنتر)
        presenter.GetChart()

        //Note: در نسخه ی بعدی مدیریت شیفت را راه اندازی کن
    }

    // Rendering the chart based on the input 'datas' received from the presenter
    // رسم نمودار بر اساس داده‌های 'datas' که از پرزنتر آمده
    override fun SetChart(datas: PieData) {

        //Chart cosmetics: no description/legend, label in the centre, a 2s vertical animation.
        //ظاهر نمودار: بدون توضیح و راهنما، برچسب در مرکز، انیمیشن عمودی ۲ ثانیه‌ای.
        binding.pieChart.apply {
            data = datas
            description.isEnabled = false
            centerText = datas.dataSet.label
            setCenterTextSize(16f)
            animateY(2000)
            animateX(1000)
            legend.isEnabled = false
        }

    }

    // Setting the TextViews based on the intered values, in order
    // قرار دادن مقادیر در TextViewها به ترتیب؛ اگر مقداری کمتر از تعداد TextView باشد "-" می‌گذارد
    override fun setTextValues(textViews: List<TextView>, values: List<String>) {

        textViews.forEachIndexed { index, textView ->
            textView.text = values.getOrNull(index) ?: "-"
        }

    }
    //Detaching and disconnecting from the presenter, and restarting the data stored in presenter
    //جدا شدن از پرزنتر و پاک شدن داده‌های نگه‌داشته‌شده در آن
    override fun onDetach() {
        super.onDetach()

        presenter.OnDetach()

    }

}