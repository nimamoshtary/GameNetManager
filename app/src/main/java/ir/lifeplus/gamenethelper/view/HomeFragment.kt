package ir.lifeplus.gamenethelper.view

import android.os.Bundle
import android.view.Gravity
import android.view.MotionEvent
import androidx.fragment.app.Fragment
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.TextView
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.github.mikephil.charting.charts.PieChart
import ir.lifeplus.gamenethelper.ContractPV
import ir.lifeplus.gamenethelper.R
import ir.lifeplus.gamenethelper.databinding.FragmentHomeBinding
import ir.lifeplus.gamenethelper.model.StatisticItem
import ir.lifeplus.gamenethelper.presenter.HomePresenter
import ir.lifeplus.gamenethelper.view.bottomsheet.ManageOperator
import kotlinx.coroutines.launch

//Fragment connected to the fragment_home.xml layout
//فرگمنت خانه: بنر، فهرست افقی روزهای اخیر (هر روز یک کارت با نمودار خودش) و آمار هفتگی اپراتورها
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

        //Day pager arrows. The list direction follows the device language, so the side that
        //holds "older days" flips too: RTL (Persian) grows to the left, LTR (an English or
        //left-aligned phone) grows to the right. Put the next/previous arrows on the matching
        //sides and mirror the chevron so it always points the way the list moves.
        //فلش‌های پیمایش روز. جهت لیست از زبان دستگاه می‌آید، پس سمتِ «روزهای قدیمی‌تر» هم عوض
        //می‌شود: راست‌چین به چپ زیاد می‌شود و چپ‌چین به راست. فلش بعدی/قبلی در همان سمت
        //گذاشته می‌شود و جهت تیر هم آینه می‌شود تا همیشه در جهت حرکت لیست اشاره کند.
        orientDayArrows()
        binding.btnDayNext.setOnClickListener { moveDay(+1) }
        binding.btnDayPrev.setOnClickListener { moveDay(-1) }

    }

    //Place the two pager arrows on the correct sides for the list's real direction and point
    //each chevron the way its list moves. Runs once, right after inflation.
    //قرار دادن دو فلش پیمایش در سمت درستِ جهت واقعی لیست و اشارهٔ هر تیر در جهت حرکت خودش.
    //یک بار، درست بعد از ساخت نما اجرا می‌شود.
    private fun orientDayArrows() {

        val rtl = binding.recyclerDays.layoutDirection == View.LAYOUT_DIRECTION_RTL
        val margin = (8 * resources.displayMetrics.density).toInt()

        //Next = deeper into the past: left side on RTL, right side on LTR.
        //بعدی = رفتن به گذشته: در راست‌چین سمت چپ، در چپ‌چین سمت راست.
        placeArrow(
            view = binding.btnDayNext, left = rtl, margin = margin,
            icon = if (rtl) R.drawable.ic_arrow_left else R.drawable.ic_arrow_right
        )
        placeArrow(
            view = binding.btnDayPrev, left = !rtl, margin = margin,
            icon = if (rtl) R.drawable.ic_arrow_right else R.drawable.ic_arrow_left
        )

    }

    //One arrow: absolute side (so it does not depend on the view's own direction), equal
    //margins on both edges, and the matching chevron.
    //یک فلش: سمت مطلق (تا به جهت خودِ view وابسته نباشد)، حاشیهٔ یکسان در دو طرف، و تیرِ مناسب.
    private fun placeArrow(view: ImageView, left: Boolean, margin: Int, icon: Int) {

        val lp = view.layoutParams as FrameLayout.LayoutParams
        lp.gravity = (if (left) Gravity.LEFT else Gravity.RIGHT) or Gravity.CENTER_VERTICAL
        lp.leftMargin = margin
        lp.rightMargin = margin
        view.layoutParams = lp
        view.setImageResource(icon)

    }

    //Receive the day list from the presenter: one card per day in the horizontal RecyclerView,
    //plus the weekly operator rankings in their own card.
    //دریافت فهرست روزها از پرزنتر: یک کارت برای هر روز در RecyclerView افقی،
    //به‌علاوهٔ رتبه‌بندی هفتگی اپراتورها در کارت جداگانهٔ خودشان.
    override fun Run(days: List<StatisticItem>, popularOP: List<Any>, mostCP: List<Any>, comfortableOP: List<Any>, mostTP: List<Any>) {

        //Weekly operator rankings live OUTSIDE the day cards now (they are not per-day data).
        //رتبه‌بندی هفتگی اپراتورها حالا بیرون کارت‌های روز است (دادهٔ روزانه نیستند).
        binding.apply {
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

        //One page per day, swipe left/right for older days (today is page 0).
        //یک صفحه برای هر روز؛ اسکرول چپ/راست برای روزهای قدیمی‌تر (امروز صفحهٔ ۰).
        binding.recyclerDays.layoutManager = LinearLayoutManager(requireView().context, RecyclerView.HORIZONTAL, false)
        binding.recyclerDays.adapter = GenericAdapter(days, R.layout.item_day_stat, ::bindDay)

        //Note: در نسخه ی بعدی مدیریت شیفت را راه اندازی کن
    }

    //Move the day list by exactly one page, stopping at both ends (page 0 is today).
    //جابه‌جایی فهرست روزها دقیقاً به اندازهٔ یک صفحه، با توقف در دو انتها (صفحهٔ ۰ = امروز).
    private fun moveDay(delta: Int) {

        val adapter = binding.recyclerDays.adapter ?: return
        if (adapter.itemCount == 0) return
        val lm = binding.recyclerDays.layoutManager as? LinearLayoutManager ?: return
        val target = (lm.findFirstVisibleItemPosition() + delta)
            .coerceIn(0, adapter.itemCount - 1)
        binding.recyclerDays.smoothScrollToPosition(target)

    }

    //Fill one day card: numbers, profit and that day's own pie chart.
    //پر کردن یک کارت روز: اعداد، سود و نمودار دایره‌ای همان روز.
    private fun bindDay(v: View, item: StatisticItem) {

        //Profit = revenue - expenses (expenses are still always 0).
        //سود = درآمد − مخارج (مخارج هنوز همیشه صفر است).
        val profit = item.Pricereceived - item.PriceSpent

        //R ids stay snake_case (only ViewBinding properties are camelCased).
        //شناسه‌های R همان snake_case می‌مانند (فقط پراپرتی‌های ViewBinding camelCase می‌شوند).
        v.findViewById<TextView>(R.id.txt_day).text = item.date
        v.findViewById<TextView>(R.id.txt_profit).text = profit.toString()
        v.findViewById<TextView>(R.id.txt_income).text = item.Pricereceived.toString()
        v.findViewById<TextView>(R.id.txt_registered_customer_income).text = item.PriceWithPlayer.toString()
        v.findViewById<TextView>(R.id.txt_customer_count).text = item.PlayerCount.toString()
        v.findViewById<TextView>(R.id.txt_facture_count).text = item.FactureCount.toString()

        //Two horizontal scroll layers sit on top of each other: the day RecyclerView grabs
        //every horizontal swipe to move between days, so the box strip inside the card never
        //received one and could not scroll. Claim the gesture ONLY when the touch STARTS on
        //the strip (requestDisallowInterceptTouchEvent at ACTION_DOWN); a touch anywhere else
        //on the card still moves between days.
        //دو لایهٔ اسکرول افقی روی هم نشسته‌اند: RecyclerView روزها هر اسکرول افقی را برای
        //جابه‌جایی بین روزها برمی‌دارد، پس نوار جعبه‌ها داخل کارت هیچ‌وقت لمسی نمی‌گرفت و
        //اسکرول نمی‌شد. مالکیت فقط وقتی ادعا می‌شود که لمس روی خودِ نوار شروع شود
        //(requestDisallowInterceptTouchEvent در ACTION_DOWN)؛ لمسِ بقیهٔ کارت همچنان
        //بین روزها جابه‌جا می‌کند.
        v.findViewById<HorizontalScrollView>(R.id.hscroll_days).setOnTouchListener { view, event ->
            if (event.actionMasked == MotionEvent.ACTION_DOWN) {
                view.parent?.requestDisallowInterceptTouchEvent(true)
            }
            false
        }

        //Chart cosmetics: no description/legend, label in the centre. No animation here —
        //re-binding on every swipe would restart it and make scrolling feel laggy.
        //ظاهر نمودار: بدون توضیح و راهنما، برچسب در مرکز. اینجا انیمیشن ندارد چون با هر
        //اسکرول دوباره ساخته می‌شود و لمس را کند می‌کند.
        v.findViewById<PieChart>(R.id.pieChart).apply {
            data = presenter.BuildChart(item)
            description.isEnabled = false
            centerText = data.dataSet.label
            setCenterTextSize(14f)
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
