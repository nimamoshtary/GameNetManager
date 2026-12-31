package ir.lifeplus.gamenethelper.view

import android.app.AlertDialog
import android.content.Context
import android.graphics.Color
import android.os.Bundle
import androidx.fragment.app.Fragment
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.AutoCompleteTextView
import android.widget.TextView
import android.widget.Toast
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import ir.lifeplus.gamenethelper.ContractPV
import ir.lifeplus.gamenethelper.R
import ir.lifeplus.gamenethelper.databinding.DialogFactureBinding
import ir.lifeplus.gamenethelper.databinding.FragmentFactureBinding
import ir.lifeplus.gamenethelper.model.Converters
import ir.lifeplus.gamenethelper.model.FactureItem
import ir.lifeplus.gamenethelper.model.PlayerItem
import ir.lifeplus.gamenethelper.presenter.FacturePresenter
import ir.lifeplus.gamenethelper.view.bottomsheet.BackupModel
import ir.lifeplus.gamenethelper.view.bottomsheet.PayModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import androidx.core.graphics.toColorInt
import ir.lifeplus.gamenethelper.databinding.ItemFactureBinding
import ir.lifeplus.gamenethelper.view.utils.AngledGradientDrawable

//Fragment connected to the fragment_facture.xml layout.
//فرگمنت فاکتور: ساخت فاکتور، نمایش لیست فاکتورهای امروز، تایمر شروع/مکث/پایان و باز کردن ورقهٔ پرداخت
class FactureFragment : Fragment() , ContractPV.FactureView {

    //Connecting the fragment to the layout (View) and the presenter (and then the model).
    //اتصال فرگمنت به لیوت (View) و سپس به پرزنتر (و از طریق آن به مدل).
    lateinit var binding: FragmentFactureBinding
    lateinit var presenter : ContractPV.FacturePresenter

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {

        binding = FragmentFactureBinding.inflate(layoutInflater, container, false)
        return binding.root

    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        //Note: به کل صفحه ویوپیجر بزار تا با اسکرول شدن بره به روزهای قبل و فاکتور های روز قبل رو نشون بده

        presenter = FacturePresenter()
        //Attach the presenter in order to start the process of displaying the contents of this fragment in the view
        //وصل کردن پرزنتر تا نمایش محتوای این فرگمنت شروع شود.
        //OnAtttach is suspend (Room work), so it runs inside a view-lifecycle coroutine.
        //OnAtttach از نوع suspend است (کار Room)، پس داخل coroutine مربوط به lifecycle نما اجرا می‌شود.
        viewLifecycleOwner.lifecycleScope.launch {
            presenter.OnAtttach(this@FactureFragment, view)
        }

        //رفرش لیست فاکتورها بعد از پرداخت در PayModel؛ هم وضعیت پرداخت درست نمایش داده می‌شود
        //و هم چون آیتم از نو خوانده می‌شود، امکان پرداخت مجدد یک فاکتور از بین می‌رود
        //Refresh the invoice list after a payment in PayModel: the paid state shows up and,
        //because the item is re-read from the DB, the same invoice cannot be paid twice.
        //این listener با کلید PayModel.REQUEST_PAY ثبت شده است.
        parentFragmentManager.setFragmentResultListener(PayModel.REQUEST_PAY, viewLifecycleOwner) { _, _ ->
            viewLifecycleOwner.lifecycleScope.launch {
                presenter.RefreshFactures()
            }
        }

        //رفرش لیست فاکتورها بعد از بازیابی بکاپ در BackupModel؛ فاکتورهای تازه افزوده‌شده
        //باید بلافاصله در لیست دیده شوند
        //Refresh the invoice list after a backup import in BackupModel: the factures that
        //were just added must show up right away.
        //این listener با کلید BackupModel.REQUEST_REFRESH ثبت شده است.
        parentFragmentManager.setFragmentResultListener(BackupModel.REQUEST_REFRESH, viewLifecycleOwner) { _, _ ->
            viewLifecycleOwner.lifecycleScope.launch {
                presenter.RefreshFactures()
            }
        }

        val SDF = SimpleDateFormat( "HH:mm", Locale("en", "IR") ).format( Date() )

        //Show DialogFacture...
        //نمایش دیالوگ ساخت فاکتور جدید
        binding.fabAddFacture.setOnClickListener {
            viewLifecycleOwner.lifecycleScope.launch {

                //اول داده‌ها از دیتابیس خوانده می‌شوند، بعد دیالوگ نمایش داده می‌شود
                //Read the player/operator names from the DB *before* inflating the dialog,
                //so the auto-complete adapters are ready when it appears.
                //داده‌ها *قبل از* ساخت دیالوگ از دیتابیس خوانده می‌شوند تا adapterهای تکمیل خودکار آماده باشند.
                val playerNames = presenter.GetPlayerName()
                val operatorNames = presenter.GetOperatorsName()

                val dialogs = DialogFactureBinding.inflate(layoutInflater)
                val alert = AlertDialog.Builder(context).create().apply {
                    setView(dialogs.root)
                    setCancelable(true)
                    show()
                }

                val adapterACNp = ArrayAdapter(
                    dialogs.root.context,
                    R.layout.item_nameplayer,
                    playerNames)
                val adapterACOn = ArrayAdapter(
                    dialogs.root.context,
                    R.layout.item_nameplayer,
                    operatorNames
                )

            dialogs.apply {

                //Default start time = now ("HH:mm", english digits so the parser accepts it).
                //زمان پیش‌فرض شروع = همین حالا («HH:mm» با ارقام انگلیسی تا parse شود).
                edtStartTime.editText!!.setText(SDF)
                RGPlayerStatus.check(R.id.RB_AnyPlayer)
                (ACPlayer.editText as AutoCompleteTextView).setAdapter(adapterACNp)
                (ACOperator.editText as AutoCompleteTextView).setAdapter(adapterACOn)

                //When an item from the 'NamePlayerList' is clicked, that player or customer are added to the facture’s customer list
                //با کلیک روی یک نام از فهرست، آن بازیکن به لیست مشتریان فاکتور اضافه می‌شود
                (ACPlayer.editText as AutoCompleteTextView).setOnItemClickListener { _, _, position, _ ->

                    val name = adapterACNp.getItem(position) ?: return@setOnItemClickListener
                    viewLifecycleOwner.lifecycleScope.launch {
                        presenter.AddPlayerToList(name, dialogs)
                    }

                }

                //Radio group: "known customer" shows the name auto-complete (and pushes the Ok
                //button down); "anonymous" hides it and clears the temporary player list.
                //گروه رادیویی: «مشتری ثابت» فیلد نام را نشان می‌دهد (و دکمهٔ ثبت را پایین می‌برد)؛
                //«مشتری ناشناس» آن را مخفی می‌کند و لیست موقت بازیکنان را خالی.
                RGPlayerStatus.setOnCheckedChangeListener { RG, RB ->

                    when (RB) {

                        R.id.RB_FamilierPlayer -> {

                            ACPlayer.visibility = View.VISIBLE

                            //The function 'toPX()' converts a Int into pixel
                            //تابع 'toPX()' یک عدد Int را به پیکسل تبدیل می‌کند
                            fun Int.toPx(context: Context): Int =
                                (this * context.resources.displayMetrics.density).toInt()
                            //By the amount of 'marginInDp', the 'Ok' button moves lower
                            //به اندازهٔ 'marginInDp'، دکمهٔ «ثبت» پایین‌تر می‌رود (تا لیست بازیکنان جای نمایش داشته باشد)
                            val marginInDp = 55
                            val marginInPx = marginInDp.toPx(view.context)
                            val params = dialogs.btnSubmit.layoutParams as ConstraintLayout.LayoutParams
                            params.topMargin = marginInPx
                            btnSubmit.layoutParams = params

                        }

                        R.id.RB_AnyPlayer -> {

                            ACPlayer.visibility = View.GONE
                            RVPlayerName.visibility = View.GONE
                            presenter.ClearPlayersList()

                            //The function 'toPX()' converts a Int into pixel
                            //تابع 'toPX()' یک عدد Int را به پیکسل تبدیل می‌کند
                            fun Int.toPx(context: Context): Int =
                                (this * context.resources.displayMetrics.density).toInt()
                            //The 'Ok' button returns to its original position
                            //دکمهٔ «ثبت» به جای اصلی‌اش برمی‌گردد
                            val marginInPx = 0.toPx(view.context)
                            val params = dialogs.btnSubmit.layoutParams as ConstraintLayout.LayoutParams
                            params.topMargin = marginInPx
                            dialogs.btnSubmit.layoutParams = params

                        }

                    }

                }

                //Send the entered information to the presenter for registration
                //فرستادن اطلاعات واردشده به پرزنتر برای ثبت
                btnSubmit.setOnClickListener {

                    //Only the start time and the operator are required; the rest have defaults.
                    //فقط زمان شروع و اپراتور الزامی‌اند؛ بقیهٔ فیلدها مقدار پیش‌فرض دارند.
                    if(dialogs.edtStartTime.editText!!.text.isNotEmpty() && dialogs.ACOperator.editText!!.text.isNotEmpty() ) {

                        viewLifecycleOwner.lifecycleScope.launch {

                            //Only a really written facture closes the dialog and confirms;
                            //a refused input (bad time, out-of-range count, cancelled
                            //overnight question) keeps the dialog open for correction.
                            //فقط فاکتوری که واقعاً نوشته شده دیالوگ را می‌بندد و تأیید
                            //می‌دهد؛ ورودیِ ردشده (ساعت خراب، تعداد خارج از بازه، لغوِ
                            //پرسش بین‌شب) دیالوگ را باز نگه می‌دارد تا اصلاح شود.
                            val saved = presenter.AddNewFacture(dialogs)

                            if (saved) {

                                alert.dismiss()

                                Toast.makeText(view.context, getString(R.string.facture_created_success), Toast.LENGTH_SHORT).show()

                            }

                        }

                    } else {

                        Toast.makeText(view.context, getString(R.string.error_facture_missing_inputs), Toast.LENGTH_SHORT).show()

                    }

                }

            }

            }
        }

    }

    //Receive data from presenter and display it with the generic adapter on RecyclerView
    //دریافت لیست فاکتورها از پرزنتر و نمایش با GenericAdapter روی RecyclerView
    override fun Run(table: List<FactureItem>) {

        //Short click does nothing yet (edit screen not implemented); long click opens payment.
        //کلیک کوتاه فعلاً کاری نمی‌کند (صفحهٔ ویرایش پیاده‌سازی نشده)؛ کلیک طولانی پرداخت را باز می‌کند.
        val adapterFacture = GenericAdapter<FactureItem>(
            data = table,
            layoutId = R.layout.item_facture,
            bind = { viewA, item -> bindRC(viewA, item) },
            onClick = { clicked() },
            onLongClick = { presenter.ShowPayModel(it) }
        )
        binding.RcyclerFacture.adapter = adapterFacture
        binding.RcyclerFacture.layoutManager = LinearLayoutManager(requireView().context, RecyclerView.VERTICAL,false)

    }

    //Bind Facture items in the RecyclerView
    //پر کردن هر ردیف فاکتور در RecyclerView
    fun bindRC(view: View, item: FactureItem) {

        // Setting view background color based on operator model and payment status
        // رنگ پس‌زمینهٔ ردیف بر اساس اپراتور و وضعیت پرداخت؛ چپ = رنگ پرداخت (قرمز/آبی)، راست = رنگ اپراتور
        val leftColor = CheckPaying(item.Price, item.PayedPrice)
        val rightColor =  presenter.GetOperatorColor(item.Operator)
        val gradientDrawable = AngledGradientDrawable(
            50.0,
            intArrayOf(
                leftColor,
                Color.parseColor("#690A63"),
                Color.parseColor("#65065F"),
                Color.parseColor("#62045C"),
                Color.parseColor("#62045C"),
                rightColor
            ),
            floatArrayOf(0f, 0.3f, 0.42f, 0.53f, 0.60f, 1f)
        )
        view.background = gradientDrawable

        val ItemBinding = ItemFactureBinding.bind(view)

        //First name shown on the row; Players "" or null -> "new customer".
        //نامی که روی ردیف نمایش داده می‌شود؛ اگر Players خالی یا null باشد «مشتری جدید».
        val firstPlayer = Converters().toList(item.Players.toString()).firstOrNull() ?: getString(R.string.facture_new_customer)

        val priceTextColor = CheckPaying(item.Price, item.PayedPrice)

        //State flags derived from nullable time fields: a timer can be running, paused or finished.
        //پرچم‌های وضعیت از فیلدهای زمانی nullable؛ تایمر می‌تواند در حال اجرا، مکث‌شده یا تمام‌شده باشد.
        val isPaused = !item.PausedTime.isNullOrEmpty()
        val isFinished = !item.EndTime.isNullOrEmpty()

        //Set data in Item
        //قرار دادن داده‌ها در Viewهای ردیف
        ItemBinding.apply {
            txtOnePlayer.text = firstPlayer
            txtStartTime.text = item.StartTime
            txtEndTime.text = (item.EndTime ?: "").ifEmpty { " - " }
            //2 decimals like the operator list on Home; old rows may still hold a raw
            //double (e.g. 0.016666666666666666 written by FinishTime before the fix).
            //دو رقم اعشار مثل فهرست اپراتورهای Home؛ ردیف‌های قدیمی ممکن است هنوز عددِ
            //خام داشته باشند (مثلاً 0.016666666666666666 که FinishTime قبل از اصلاح می‌نوشت).
            txtPlayedTimeM.text = item.PlayedTimeH.toDoubleOrNull()
                ?.let { String.format(Locale.US, "%.2f", it) } ?: item.PlayedTimeH
            txtPlayerCount.text = item.PlayerCount.toString()
            txtPlayers.text = item.Players
            txtPrice.text = item.Price.toString()
            txtPrice.setTextColor(priceTextColor)
            txtGames.text = item.GamesName
            txtOperator.text = item.Operator

            //Close the facture and record the current time as the end time of this factor (the end button disappears after being pressed and the facture is closed)
            //بستن فاکتور و ثبت زمان حالا به‌عنوان EndTime (بعد از فشردن، دکمهٔ پایان مخفی می‌شود)
            //FinishTime itself is suspend (DB write) -> run it in a coroutine.
            //خودِ FinishTime از نوع suspend است (نوشتن در DB) → داخل coroutine اجرا می‌شود.
            btnFinish.visibility = if(isFinished) {View.INVISIBLE} else { if(isPaused) { View.INVISIBLE } else { View.VISIBLE} }
            btnFinish.setOnClickListener {

                //Disable while writing so a second tap cannot run FinishTime twice
                //(player hours would be added twice). The button becomes GONE ONLY when
                //FinishTime really closed the row; a refused close (unreadable time,
                //missing rate, zero/too-high price) re-enables it so the user can fix
                //the input and retry instead of losing the button until the tab reopens.
                //هنگام نوشتن غیرفعال می‌شود تا لمس دوم FinishTime را دوباره اجرا نکند
                //(ساعت بازیکنان دو بار جمع می‌شود). دکمه فقط وقتی GONE می‌شود که
                //FinishTime واقعاً ردیف را بسته باشد؛ بستنِ رد‌شده (ساعت خراب، نرخ
                //ناموجود، قیمت صفر یا بیش از حد) دوباره فعالش می‌کند تا کاربر ورودی را
                //درست کند و دوباره تلاش کند، نه اینکه دکمه را تا باز شدن تب از دست بدهد.
                btnFinish.isEnabled = false
                viewLifecycleOwner.lifecycleScope.launch {
                    val closed = presenter.FinishTime(item)
                    if (closed) {
                        btnFinish.visibility = View.GONE
                    } else {
                        btnFinish.isEnabled = true
                    }
                }

            }

            // Resuming the Facture timer and taking it out of pause
            // ادامهٔ تایمر فاکتور و خروج از حالت مکث (فقط وقتی مکث باشد دیده می‌شود)
            btnPlay.visibility = if(isPaused) View.VISIBLE else View.INVISIBLE
            //Swap the buttons back to "running" state and resume the timer in the DB.
            //برگرداندن دکمه‌ها به حالت «در حال اجرا» و ادامهٔ تایمر در دیتابیس.
            btnPlay.setOnClickListener {
                btnPlay.visibility = View.INVISIBLE
                btnFinish.visibility = View.VISIBLE

                viewLifecycleOwner.lifecycleScope.launch {
                    presenter.ReplayPausedFacture(item)
                }
            }

            // Pausing the Facture timer
            // مکث تایمر فاکتور (بعد از مکث، فقط دکمهٔ ادامه دیده می‌شود)
            btnPause.visibility = if(isFinished) { View.INVISIBLE } else { if(isPaused) { View.INVISIBLE } else { View.VISIBLE} }
            //Pause the timer in the DB and show only the resume button.
            //متوقف کردن تایمر در دیتابیس و نمایش فقط دکمهٔ ادامه.
            btnPause.setOnClickListener {
                viewLifecycleOwner.lifecycleScope.launch {
                    presenter.StartPauseFacture(item)
                }
                btnPlay.visibility = View.VISIBLE
                btnPause.visibility = View.INVISIBLE
                btnFinish.visibility = View.INVISIBLE
            }

        }

    }

    //Update the list of selected players and display it in the RVPlayerName RecyclerView
    //به‌روزرسانی لیست بازیکنان انتخاب‌شده و نمایش آن در RecyclerView داخل دیالوگ
    override fun updatePlayers(players: ArrayList<PlayerItem>,viewd: DialogFactureBinding) {

        viewd.RVPlayerName.visibility = View.VISIBLE
        val adapterPlayerName = GenericAdapter<PlayerItem>(
            data = players,
            layoutId = R.layout.item_playervertical,
            bind = { viewA, item ->
                viewA.findViewById<TextView>(R.id.txt_TitleV).text = item.Name
                viewA.findViewById<TextView>(R.id.txt_AttendancesNumber).text = item.NumberOfAttendances.toString()
            }
        )
        viewd.RVPlayerName.adapter = adapterPlayerName
        viewd.RVPlayerName.layoutManager = LinearLayoutManager(viewd.root.context, RecyclerView.VERTICAL,false)

    }

    //Show the PayModel BottomSheet
    //نمایش BottomSheet پرداخت (PayModel)
    override fun ShowBottomSheet(bottomSheet: PayModel) {

        bottomSheet.show(parentFragmentManager, bottomSheet.tag)

    }

    // Check Facture payment status and returning red if unpaid, green if paid
    // بررسی وضعیت پرداخت: اگر چیزی مانده باشد قرمز، وگرنه آبی — رنگ متن قیمت و سمت چپ ردیف
    override fun CheckPaying(Price: Int, PayedPrice: Int) :Int{

        if (Price > PayedPrice) {
            return "#DC1010".toColorInt()
        } else {
            return "#1674CC".toColorInt()
        }

    }

    //On tap an FactureItem in the RecyclerView, open the Facture edit screen; after edit and confirm, update editable fields in the database
    //با کلیک روی یک فاکتور، صفحهٔ ویرایش باز شود؛ بعد از ویرایش و تأیید، فیلدها در دیتابیس به‌روز شوند
    fun clicked() { /* باز شدن صفحه ی ویرایش فاکتور  که فعلا امکان پذیر نیست و باید درموردش  فکر کنم*/ }

    //Detaching and disconnecting from the presenter, and restarting the data stored in presenter
    //جدا شدن از پرزنتر و پاک شدن داده‌های نگه‌داشته‌شده در آن
    override fun onDetach() {
        super.onDetach()

        presenter.OnDetach()

    }

}