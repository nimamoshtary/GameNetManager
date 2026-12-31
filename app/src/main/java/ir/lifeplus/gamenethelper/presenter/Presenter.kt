package ir.lifeplus.gamenethelper.presenter

import android.annotation.SuppressLint
import android.annotation.TargetApi
import android.graphics.Color
import android.os.Build
import android.view.View
import android.widget.Toast
import androidx.room.withTransaction
import com.github.mikephil.charting.data.PieData
import com.github.mikephil.charting.data.PieDataSet
import com.github.mikephil.charting.data.PieEntry
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import ir.lifeplus.gamenethelper.ContractPV
import ir.lifeplus.gamenethelper.R
import ir.lifeplus.gamenethelper.databinding.DialogFactureBinding
import ir.lifeplus.gamenethelper.model.BackupError
import ir.lifeplus.gamenethelper.model.BackupManager
import ir.lifeplus.gamenethelper.model.Converters
import ir.lifeplus.gamenethelper.model.FactureDao
import ir.lifeplus.gamenethelper.model.FactureItem
import ir.lifeplus.gamenethelper.model.OperatorDao
import ir.lifeplus.gamenethelper.model.OperatorItem
import ir.lifeplus.gamenethelper.model.ParseResult
import ir.lifeplus.gamenethelper.model.PlayerDao
import ir.lifeplus.gamenethelper.model.PlayerItem
import ir.lifeplus.gamenethelper.model.Repository
import ir.lifeplus.gamenethelper.model.StatisticDao
import ir.lifeplus.gamenethelper.model.StatisticItem
import ir.lifeplus.gamenethelper.model.WeeklyDao
import ir.lifeplus.gamenethelper.model.WeeklyItem
import ir.lifeplus.gamenethelper.model.database
import ir.lifeplus.gamenethelper.view.HomeFragment
import ir.lifeplus.gamenethelper.view.bottomsheet.PayModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import java.text.SimpleDateFormat
import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.util.Date
import java.util.Locale

//A zero statistics row for a day that has no row yet. Hand it to
//StatisticDao.insertIgnore(), NEVER to insert(): insert() is REPLACE and would overwrite
//a row another writer just created (that race could zero a freshly paid day).
//ردیفِ صفرِ آمار برای روزی که هنوز ردیفی ندارد. آن را به insertIgnore بده، هرگز به
//insert(): از REPLACE استفاده می‌کند و ردیفی را که نویسندهٔ دیگری تازه ساخته بازنویسی
//می‌کند (همین race می‌توانست روزِ تازه‌پرداخت‌شده را صفر کند).
private fun emptyStat(date: String) = StatisticItem(
    date = date,
    Pricereceived = 0L,
    PriceWithPlayer = 0L,
    PriceSpent = 0L,
    PlayerCount = 0,
    FactureCount = 0
    //HoursPlayed and ClosedPrice take their own Kotlin defaults (0.0 and 0)
    //HoursPlayed و ClosedPrice پیش‌فرض خودشان را می‌گیرند (0.0 و 0)
)

//Main Activity Presenter
//پرزنتر اصلی MainActivity
class Presenter : ContractPV.Presenter{

    var View :ContractPV.View?=null

    //Launching the Activity and Setting the HomeFragment
    //راه‌اندازی Activity و نمایش HomeFragment
    override fun OnAtttach(view:ContractPV.View){
        View = view
        View!!.Run(HomeFragment())
    }

    //Detaching an activity
    //جدا شدن (detach) Activity
    override fun OnDetach() {
        View = null
    }

}

//HomeFragment Presenter
//پرزنتر HomeFragment
class HomePresenter :ContractPV.HomePresenter{

    var View :ContractPV.HomeView ?=null
    var Views :View ?=null

    var tableStatic :StatisticDao ?=null
    var tableOperator :OperatorDao ?=null
    var tableFacture :FactureDao ?=null
    var tableWeekly :WeeklyDao ?=null

    //Attach home fragment, store view context, arrange and calculate daily statistics, and send them to the view for display
    //وصل کردن فرگمنت خانه، ذخیرهٔ context نما، محاسبهٔ آمار روزانه و فرستادن آن به نما برای نمایش
    @SuppressLint("NewApi")
    override suspend fun OnAttach(view: ContractPV.HomeView, views: View) {

        View = view
        Views = views

        val db = database.getdb(Views!!.context)
        tableStatic = db.StatisticDao
        tableOperator = db.OperatorDao
        tableFacture = db.FactureDao
        tableWeekly = db.WeeklyDao

        val SDF = SimpleDateFormat("yyyy-MM-dd", Locale("en", "IR")).format(Date())

        //Close the last completed week (Saturday to Friday) once and store it as ONE report row.
        //Factures and daily statistics are NEVER deleted anymore; this replaced the old weekly reset.
        //بستن آخرین هفتهٔ کامل (شنبه تا جمعه) یک بار و ذخیرهٔ آن به‌صورت یک ردیف گزارش.
        //فاکتورها و آمار روزانه دیگر هرگز پاک نمی‌شوند؛ این کار جایگزین ریست هفتگی قدیمی شده است.
        //
        //Toast must NOT run inside this block: Room executes it on its transaction
        //executor (a background thread), and on Android < 11 Toast needs a Looper on the
        //calling thread — so a Toast here would crash with "Can't create handler...".
        //Toast نباید داخل این بلوک اجرا شود: روم بلوک را روی transaction executor خودش
        //(thread پس‌زمینه) اجرا می‌کند و در اندروید زیر ۱۱ Toast به Looper روی thread
        //صدازننده نیاز دارد — پس Toast اینجا با «Can't create handler...» کرش می‌دهد.
        //The flag is set inside the block and the Toast is shown right after it ends.
        //علامت داخل بلوک گذاشته می‌شود و Toast بلافاصله بعد از اتمام آن نمایش داده می‌شود.
        var weeklyNotClosed = false

        db.withTransaction {

            val today = LocalDate.now()

            //End of the last completed week = the most recent Friday strictly before today.
            //When today IS Friday, that Friday is not over yet, so step back one week.
            //پایان آخرین هفتهٔ کامل = نزدیک‌ترین جمعهٔ قبل از امروز.
            //اگر امروز جمعه باشد، همان جمعه هنوز تمام نشده، پس یک هفته به عقب می‌رویم.
            val weekEndLd = today.with(DayOfWeek.FRIDAY).let { if (!it.isBefore(today)) it.minusDays(7) else it }
            val weekStartLd = weekEndLd.minusDays(6)
            //LocalDate.toString() is exactly yyyy-MM-dd — the same format used everywhere else
            //LocalDate.toString() دقیقاً yyyy-MM-dd است — همان قالبی که همه‌جا استفاده می‌شود
            val weekStart = weekStartLd.toString()
            val weekEnd = weekEndLd.toString()

            //Already closed -> stop (idempotent: every app open re-checks the same week)
            //از قبل بسته شده → توقف (ایدمپوتنت: هر بار باز شدن اپ همان هفته را چک می‌کند)
            if (tableWeekly!!.getWeekByStart(weekStart) == null) {

                //One small indexed read per source; no full-table scan anywhere
                //یک خواندن کوچک و ایندکس‌شده از هر منبع؛ هیچ full scan ای در کار نیست
                val weekStatistics = tableStatic!!.getStatisticsBetween(weekStart, weekEnd)
                val weekFactures = tableFacture!!.getFacturesBetween(weekStart, weekEnd)

                //A week the app was never opened has no data -> no report row is written
                //هفته‌ای که اپ اصلاً باز نشده داده‌ای ندارد → ردیف گزارشی نوشته نمی‌شود
                if (weekStatistics.isNotEmpty() || weekFactures.isNotEmpty()) {

                    //Per-operator totals for the popular/comfortable fields (one grouped query)
                    //جمع هر اپراتور برای فیلدهای محبوب/راحت (یک کوئری گروه‌بندی‌شده)
                    val operatorStats = tableFacture!!.getOperatorStatsBetween(weekStart, weekEnd)

                    //Popular = most player-visits; comfortable = most played hours
                    //محبوب‌ترین = بیشترین بازدید بازیکن؛ راحت‌ترین = بیشترین ساعت بازی
                    val popular = operatorStats.maxByOrNull { it.Players }
                    val comfortable = operatorStats.maxByOrNull { it.Hours }

                    //Day with the most factures written (by CreateDate; on a tie the earlier day wins)
                    //پرفاکتورترین روز (بر اساس CreateDate؛ در تساوی روزِ زودتر برنده می‌شود)
                    val busiest = weekFactures.groupingBy { it.CreateDate }.eachCount()
                        .maxWithOrNull(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })

                    //Day with the most money received (daily statistics; days with zero income are skipped)
                    //پردرآمدترین روز (از آمار روزانه؛ روزهای بدون درآمد رد می‌شوند)
                    val richest = weekStatistics.filter { it.Pricereceived > 0 }
                        .maxWithOrNull(compareByDescending<StatisticItem> { it.Pricereceived }.thenBy { it.date })

                    //Fail-closed lock: the week row is written only when EVERY PlayedTimeH
                    //parses to a finite number. One broken value refuses the whole row - no
                    //false zero is written and no crash loop can start.
                    //قفلِ بسته: ردیف هفته فقط وقتی نوشته می‌شود که همهٔ PlayedTimeH ها قابل‌تحلیل
                    //و متناهی باشند. یک مقدار خراب کل ردیف را رد می‌کند - نه صفرِ غلط نوشته
                    //می‌شود، نه حلقهٔ کرش شروع می‌شود.
                    val brokenHours = weekFactures.firstOrNull {
                        it.PlayedTimeH.toDoubleOrNull()?.isFinite() != true
                    }

                    if (brokenHours != null) {

                        //Only the flag is set here; the Toast runs after the transaction
                        //ends, on the caller's thread (see below).
                        //فقط علامت اینجا گذاشته می‌شود؛ Toast بعد از اتمام تراکنش، روی
                        //thread صدازننده اجرا می‌شود (پایین را ببینید).
                        weeklyNotClosed = true

                    } else {

                        //INSERT OR REPLACE: re-running for the same week overwrites instead of duplicating
                        //INSERT OR REPLACE: اجرای دوباره برای همان هفته بازنویسی می‌کند، نه ردیف تکراری
                        tableWeekly!!.insert(
                            WeeklyItem(
                                weekStart = weekStart,
                                weekEnd = weekEnd,
                                //Revenue/expenses come from the daily statistics rows
                                //درآمد/مخارج از ردیف‌های آمار روزانه می‌آیند
                                //No daily-statistics row for this week while factures DO exist
                                //= the stats were never restored (a backup file holds only
                                //tableFacture + tableOperator). UNKNOWN is stored instead of a
                                //fake 0, so the report row cannot contradict its own facture counts.
                                //هیچ ردیف آمارروزانه برای این هفته نیست ولی فاکتور هست
                                //= آمار هرگز بازیابی نشده (فایل بکاپ فقط tableFacture و
                                //tableOperator را دارد). به‌جای صفرِ دروغی UNKNOWN ذخیره می‌شود
                                //تا ردیف گزارش با شمارش فاکتورهای خودش ناسازگار نشود.
                                TotalRevenue = if (weekStatistics.isEmpty()) WeeklyItem.UNKNOWN
                                               else weekStatistics.sumOf { it.Pricereceived },
                                TotalExpenses = if (weekStatistics.isEmpty()) WeeklyItem.UNKNOWN
                                               else weekStatistics.sumOf { it.PriceSpent },
                                //Everything counted from the factures themselves, so a backup
                                //restore (which brings back only tableFacture) keeps the row consistent.
                                //همهٔ شمارش‌ها از خودِ فاکتورها می‌آیند تا بازیابی بکاپ (که فقط
                                //tableFacture را برمی‌گرداند) این ردیف را ناهماهنگ نکند.
                                //Visits, not unique customers: the same player counted once per facture.
                                //بازدید است، نه مشتری یکتا: هر بازیکن به‌ازای هر فاکتور یک بار شمرده می‌شود.
                                FactureCount = weekFactures.size,
                                VisitorCount = weekFactures.sumOf { it.PlayerCount },
                                TotalHours = weekFactures.sumOf { it.PlayedTimeH.toDouble() },
                                PopularOperator = popular?.Operator,
                                PopularOperatorPlayers = popular?.Players ?: 0,
                                ComfortableOperator = comfortable?.Operator,
                                ComfortableOperatorHours = comfortable?.Hours ?: 0.0,
                                BusiestDay = busiest?.key,
                                RichestDay = richest?.date
                            )
                        )

                    }

                }

            }

        }

        //Back on the caller's thread (withTransaction suspends back to the caller's
        //dispatcher, i.e. Main here), so Toast is safe at this point.
        //بازگشت به thread صدازننده (withTransaction به dispatcher صدازننده، یعنی Main،
        //برمی‌گردد)، پس Toast در این نقطه امن است.
        if (weeklyNotClosed) {
            Toast.makeText(Views!!.context, Views!!.context.getString(R.string.error_weekly_not_closed), Toast.LENGTH_LONG).show()
        }

        //The day list for the horizontal RecyclerView: EVERY day of the last 30 days, today
        //first, activity or not — a day with no data shows as a zero card instead of being
        //skipped. A day that has no row yet gets a zero row IN THE DATABASE, written with
        //insertIgnore (never insert(): insert() is REPLACE and would overwrite a row another
        //writer just created — e.g. a payment from a moment ago). IGNORE leaves any existing
        //row untouched, so at most one INSERT runs per never-active day and the rest are
        //free no-ops. Opening Home itself writes nothing else: the old REPLACE zero-row here
        //raced with PayFacture and could wipe a freshly paid day (silent data loss).
        //فهرست روزها برای RecyclerView افقی: هر ۳۰ روز اخیر، امروز اول، فعال یا غیرفعال —
        //روزِ بدون داده به‌جای حذف‌شدن، کارتِ صفر نشان داده می‌شود. روزی که هنوز ردیفی
        //ندارد ردیفِ صفرِ خودش را در دیتابیس می‌گیرد که با insertIgnore نوشته می‌شود (نه
        //insert(): از REPLACE استفاده می‌کند و ردیفی را که نویسندهٔ دیگری — مثلاً پرداختِ
        //لحظه‌ای پیش — تازه ساخته بازنویسی می‌کند). IGNORE ردیفِ موجود را دست‌نخورده
        //نگه می‌دارد، پس حداکثر یک INSERT برای هر روزِ همیشه‌بی‌فعالیت اجرا می‌شود و بقیه
        //no-op ارزان‌اند. خودِ باز شدن Home هیچ نوشتن دیگری ندارد: ردیفِ صفرِ REPLACE
        //قدیمی اینجا با PayFacture مسابقه می‌داد و می‌توانست روزِ تازه‌پرداخت‌شده را پاک کند.
        val todayLd = LocalDate.now()
        val firstDayLd = todayLd.minusDays(29)
        val rowsByDate = tableStatic!!
            .getStatisticsBetween(firstDayLd.toString(), SDF)
            //yyyy-MM-dd sorts chronologically as plain text
            //yyyy-MM-dd به‌صورت متن ساده مرتب‌ترین ترتیب تاریخی را می‌دهد
            .associateBy { it.date }
        val days = (0L..29L).map { offset ->
            val date = todayLd.minusDays(offset).toString()
            rowsByDate[date] ?: emptyStat(date).also { tableStatic!!.insertIgnore(it) }
        }

        //Operators are shown from the LAST 7 DAYS of factures. CountPlayer is a lifetime total
        //(never reset), so its ever-growing value would mislead the display.
        //نمایش اپراتورها از ۷ روز اخیر فاکتورها. CountPlayer جمعِ همیشگی است (هرگز صفر نمی‌شود)،
        //پس مقدارِ رو به رشدش برای نمایش گمراه‌کننده می‌شود.
        //LocalDate.toString() and SDF are both yyyy-MM-dd, so BETWEEN compares correctly.
        //هر دوی LocalDate.toString() و SDF قالب yyyy-MM-dd دارند، پس BETWEEN درست مقایسه می‌کند.
        val sevenDaysAgo = LocalDate.now().minusDays(6).toString()
        val last7Days = tableFacture!!.getOperatorStatsBetween(sevenDaysAgo, SDF)

        //The query already returns rows ordered by player-visits (most popular first).
        //خودِ کوئری ردیف‌ها را بر اساس بازدید بازیکن مرتب برمی‌گرداند (محبوب‌ترین اول).
        val popularOperators = last7Days.map { it.Operator }
        val mostCountPlayers = last7Days.map { it.Players }
        //Comfortable list is re-sorted by played hours instead.
        //فهرست راحت‌ترین‌ها به‌جای آن بر اساس ساعت بازی مرتب می‌شود.
        val byHours = last7Days.sortedByDescending { it.Hours }
        val comfortableOperators = byHours.map { it.Operator }
        //Shown with 2 decimals: toInt() would truncate (0.99 -> 0) and make different hours look identical.
        //با دو رقم اعشار نمایش داده می‌شود: toInt() برش می‌زند (۰٫۹۹ ← ۰) و ساعت‌های متفاوت یکسان دیده می‌شوند.
        //Locale.US keeps the dot and Latin digits, same as the PlayedTimeH format used elsewhere.
        //Locale.US نقطه و ارقام لاتین را نگه می‌دارد، همان‌طور که در فرمت PlayedTimeH همه‌جا استفاده می‌شود.
        val mostTimePlayed = byHours.map { String.format(Locale.US, "%.2f", it.Hours) }

        View!!.Run(days,popularOperators,mostCountPlayers,comfortableOperators,mostTimePlayed)

    }

    //Build the revenue pie chart for ONE day and return it; the day-card adapter calls this
    //for every page it binds (the old GetChart/SetChart pair only handled "today").
    //ساخت نمودار دایره‌ای درآمد برای یک روز و برگرداندن آن؛ adapter کارتِ روز برای هر صفحه‌ای
    //که bind می‌کند این را صدا می‌زند (جفت GetChart/SetChart قبلی فقط «امروز» را داشت).
    override fun BuildChart(item: StatisticItem): PieData {

        //No DB read: the row comes from the list OnAttach already loaded.
        //خواندنی از DB نیست: ردیف از همان فهرستی می‌آید که OnAttach بار کرده است.
        val TodaysIncome = item.Pricereceived
        var RegisteredCustomerIncome = item.PriceWithPlayer
        var UnregisteredCustomerIncome = TodaysIncome - RegisteredCustomerIncome
        var TodaysExpenses = item.PriceSpent
        val TodaysProfit = TodaysIncome - TodaysExpenses
        //Long to match the money columns; an Int here would overflow before the profit check.
        //Long تا با ستون‌های پولی یکی باشد؛ Int بودنش قبل از چک سود سرریز می‌کرد.
        var TodaysLoss = 0L

        //If profit is negative, meaning the center is in loss, revenue is calculated as zero and the absolute value of profit is stored in the variable **TodayLoss** so that it is shown in red on the chart
        //اگر سود منفی باشد یعنی مرکز زیان دارد؛ درآمد صفر حساب می‌شود و مقدار سود در **TodaysLoss**
        //می‌نشیند تا به‌صورت قرمز روی نمودار دیده شود
        if (TodaysProfit < 0) {

            UnregisteredCustomerIncome = 0L
            RegisteredCustomerIncome = 0L
            TodaysExpenses = 0L
            TodaysLoss = TodaysProfit

        }

        //Input statistics list for the pie chart. Build and design the pie chart dataset and send it to the view
        //فهرست داده‌های نمودار دایره‌ای؛ ساخت و طراحی dataset و فرستادن آن به نما
        val entries = listOf(
            //Revenue from unfamiliar customers (in blue)
            //درآمد از مشتریان ناشناس (آبی)
            PieEntry(UnregisteredCustomerIncome.toFloat()),
            //Amount of expenses (in white)
            //مبلغ هزینه‌ها (سفید)
            PieEntry(TodaysExpenses.toFloat()),
            //Revenue from regular customers (in sky blue)
            //درآمد از مشتریان ثابت (آبی آسمانی)
            PieEntry(RegisteredCustomerIncome.toFloat()),
            //Amount of loss of the center (in red)
            //مبلغ زیان مرکز (قرمز)
            PieEntry(TodaysLoss.toFloat())
        )
        //Label in the centre of the pie = that day's profit.
        //برچسب وسط نمودار = سود همان روز.
        val dataSet = PieDataSet(entries, "$TodaysProfit")
        //Colours must stay in the same order as the entries above.
        //رنگ‌ها باید دقیقاً به ترتیب entryهای بالا بمانند.
        dataSet.colors = listOf(
            Color.parseColor("#0E5EC2"),
            Color.parseColor("#C7E4FF"),
            Color.parseColor("#52D2F6"),
            Color.RED
        )
        dataSet.valueTextSize = 12f
        dataSet.setDrawValues(false)
        val data = PieData(dataSet)

        return data

    }

    //Detaching an Fragment
    //جدا شدن از فرگمنت و آزاد کردن همهٔ نگهدارنده‌ها (پیشگیری از نشتی)
    override fun OnDetach() {

        View = null
        Views = null

        tableStatic = null
        tableOperator = null
        tableFacture = null

    }

}

//PlayerFragment Presenter
//پرزنتر فرگمنت بازیکنان
class PlayerPresenter : ContractPV.PlayerPresenter {

    var View :ContractPV.PlayerView ?=null
    var Views :View ?=null

    var tablePlayer :PlayerDao ?=null

    //Attach Player Fragment, store view context, get data and send them to the view for display
    //وصل کردن فرگمنت بازیکن، ذخیرهٔ context نما، خواندن داده‌ها و فرستادنشان به نما
    override suspend fun OnAtttach(view: ContractPV.PlayerView, views: View) {

        View = view
        Views = views
        tablePlayer = database.getdb(Views!!.context).PlayerDao
        View!!.Run(tablePlayer!!.getAllPlayer())

    }

    //Insert or Update the received player information to the player table
    //درج یا به‌روزرسانی اطلاعات بازیکن دریافت‌شده در جدول بازیکنان (insert با REPLACE)
    override suspend fun AddPlayer(item :PlayerItem) {

        tablePlayer!!.insert(item)
        //Reload the list so the new player appears immediately without leaving the screen.
        //خواندن دوبارهٔ لیست تا بازیکن جدید فوری دیده شود و نیازی به خروج از صفحه نباشد.
        View!!.Run(tablePlayer!!.getAllPlayer())

    }

    //Detaching an Fragment
    //جدا شدن از فرگمنت و پاک کردن View و DAO
    override fun OnDetach() {

        View = null
        Views = null
        tablePlayer = null

    }

}

//FactureFragment Presenter
//پرزنتر فرگمنت فاکتور (بزرگ‌ترین پرزنتر اپ)
class FacturePresenter : ContractPV.FacturePresenter {

    var View :ContractPV.FactureView?=null
    var Views :View?=null

    var tableFacture :FactureDao?=null
    var tablePlayer :PlayerDao?=null
    var tableOperator :OperatorDao?=null
    var tableStatic :StatisticDao?=null

    //Temporary list of names/players chosen for the invoice currently being created.
    //فهرست موقت نام‌ها/بازیکنان انتخاب‌شده برای فاکتوری که در حال ساخت است.
    private val playerNameList = mutableListOf<String>()
    private val playersList = arrayListOf<PlayerItem>()

    //رنگ اپراتورها یک‌بار هنگام attach از دیتابیس خوانده می‌شود تا در هر bind آیتم به DB مراجعه نشود
    //Operator colours are read once at attach so no row bind ever hits the database again.
    private var operatorColors: Map<String, Int> = emptyMap()

    //Colour per stored Model data key ("بردگیم" / "کنسول"); unknown key -> white.
    //رنگ بر اساس کلید ذخیره‌شدهٔ Model («بردگیم» یا «کنسول»)؛ کلید ناشناخته → سفید.
    private fun colorForModel(model: String?): Int = when (model) {

        "بردگیم" -> Color.parseColor("#D97614")
        "کنسول" -> Color.parseColor("#135492")
        else -> Color.WHITE

    }

    //Attach Facture Fragment, store view context, get data and send them to the view for display
    //وصل کردن فرگمنت فاکتور، ذخیرهٔ context نما، خواندن فاکتورهای امروز و رنگ اپراتورها و فرستادن به نما
    @SuppressLint("SimpleDateFormat")
    override suspend fun OnAtttach(view: ContractPV.FactureView, views: View) {

        View = view
        Views = views

        val db = database.getdb(views.context)
        tableFacture = db.FactureDao
        tablePlayer = db.PlayerDao
        tableOperator = db.OperatorDao
        tableStatic = db.StatisticDao

        operatorColors = tableOperator!!.getAllOperator()
            .associate { it.Operator to colorForModel(it.Model) }

        //Date format MUST match PayFacture / HomePresenter (yyyy-MM-dd, en/IR) so the row is found.
        //قالب تاریخ باید با PayFacture و HomePresenter یکی باشد تا ردیف پیدا شود (ارقام لاتین).
        val SDF = SimpleDateFormat("yyyy-MM-dd", Locale("en", "IR")).format( Date()).toString()

        //Only today's factures are listed
        //فقط فاکتورهای امروز نمایش داده می‌شوند
        View!!.Run( tableFacture!!.getFacturesByDate(SDF) )

    }

    //بروزرسانی لیست فاکتورهای امروز؛ بعد از پرداخت در PayModel صدا زده می‌شود تا
    //وضعیت فاکتور پرداخت‌شده در لیست به‌روز شود و امکان پرداخت مجدد برداشته شود
    //Refresh today's invoice list; called after a payment in PayModel so the paid state
    //appears and the same facture cannot be paid again.
    @SuppressLint("SimpleDateFormat")
    override suspend fun RefreshFactures() {

        if (View == null || tableFacture == null) return

        //Same date format as AddNewFacture (yyyy-MM-dd, en/IR) or today's factures would not match.
        //همان قالب تاریخ AddNewFacture تا فاکتورهای امروز پیدا شوند.
        val SDF = SimpleDateFormat("yyyy-MM-dd", Locale("en", "IR")).format( Date()).toString()

        View!!.Run( tableFacture!!.getFacturesByDate(SDF) )

    }

    //Add the customer of the latest factor to the temporary list and Change the customer’s status to online and add to their attendance count and display this customer to view
    //افزودن مشتری فاکتور به لیست موقت، روشن کردن وضعیت حضور، افزودن به شمارندهٔ حضور و نمایش در نما
    override suspend fun AddPlayerToList(playerName: String, viewd: DialogFactureBinding) {

        //Room returns null when no player has that name -> toast instead of a crash.
        //اگر بازیکنی با آن نام نباشد Room null برمی‌گرداند → toast به‌جای کرش.
        val playerItem = tablePlayer!!.getPlayerByName(playerName)
        if (playerItem == null) {
            Toast.makeText(viewd.root.context, viewd.root.context.getString(R.string.error_player_not_found), Toast.LENGTH_SHORT).show()
            return
        }
        val updated = playerItem.copy(

            NumberOfAttendances = playerItem.NumberOfAttendances + 1,
            Attendance = true

        )

        tablePlayer!!.insert(updated)

        playerNameList.add(playerName)
        playersList.add(updated)
        View!!.updatePlayers(playersList,viewd)

    }

    //Get the dialog view, extract the entered information from the dialog widgets, and build the factor based on this information.
    //Returns true ONLY when the facture was really written, so the view never claims
    //success for a refused input (the dialog then stays open for correction).
    //گرفتن نما، خواندن اطلاعات واردشده از فیلدهای دیالوگ و ساخت فاکتور بر اساس آن‌ها.
    //فقط وقتی true برمی‌گردد که فاکتور واقعاً ذخیره شده باشد، تا نما هرگز برای ورودیِ
    //ردشده «موفقیت» نگوید (در آن حالت دیالوگ برای اصلاح باز می‌ماند).
    @SuppressLint("SimpleDateFormat")
    override suspend fun AddNewFacture(viewd: DialogFactureBinding): Boolean {
        //Note: Getting the list of information from the view instead of taking the view itself is better.
        //بهتر است به‌جای خودِ نما، لیست اطلاعات از نما گرفته شود.

        //Read the raw dialog values first; the operator lookup (nullable) follows.
        //اول مقادیر خام دیالوگ خوانده می‌شوند؛ بلافاصله بعد جستجوی اپراتور (nullable) می‌آید.
        val StartTime = viewd.edtStartTime.editText!!.text.toString().trim()
        //Blank end time means "still running": normalise it to null instead of keeping
        //spaces, which LocalTime would reject and the backup validator would refuse later.
        //زمان پایان خالی یعنی «هنوز در حال اجرا»: به‌جای نگه‌داشتن فاصله‌ها به null
        //تبدیل می‌شود، چون LocalTime رد می‌کند و اعتبارسنجی بکاپ هم بعداً فایل را رد می‌کند.
        var EndTime :String? = viewd.edtEndTime.editText?.text.toString().trim().ifEmpty { null }
        val PlayerCountText = viewd.edtPlayerCount.editText!!.text.toString()
        val GamesName = viewd.edtGames.editText?.text.toString()
        val Operator = viewd.ACOperator.editText!!.text.toString()

        //Both times must be readable by LocalTime BEFORE anything is calculated or
        //written: a mistyped value used to crash later inside BetweenTimeCalculator,
        //where the user only got a crash instead of a reason.
        //هر دو زمان باید قبل از هر محاسبه یا نوشتنی برای LocalTime خوانا باشند: ورودیِ
        //اشتباه قبلاً بعداً داخل BetweenTimeCalculator کرش می‌داد و کاربر فقط کرش می‌دید، نه دلیلش.
        val timesReadable = try {
            LocalTime.parse(StartTime)
            if (!EndTime.isNullOrEmpty()) LocalTime.parse(EndTime)
            true
        } catch (e: java.time.format.DateTimeParseException) {
            false
        }
        if (!timesReadable) {
            Toast.makeText(viewd.root.context, viewd.root.context.getString(R.string.error_time_invalid), Toast.LENGTH_SHORT).show()
            return false
        }

        val OperatorItem = tableOperator!!.getOperatorByName(Operator)
        if (OperatorItem == null) {
            Toast.makeText(viewd.root.context, viewd.root.context.getString(R.string.error_operator_not_found), Toast.LENGTH_SHORT).show()
            return false
        }

        //PlayerCount must be a whole number inside the operator's range: a console has at
        //most 4 controllers, a board game seats 1..99. The old direct toInt() crashed on
        //an empty or non-numeric field; now the value is read safely and refused with a
        //clear message before anything is written.
        //PlayerCount باید عدد صحیح داخل بازهٔ اپراتور باشد: کنسول حداکثر ۴ دسته، بردگیم
        //۱ تا ۹۹ نفر. toInt() مستقیمِ قبلی روی فیلد خالی یا غیرعددی کرش می‌داد؛ حالا
        //مقدار امن خوانده می‌شود و قبل از هر نوشتنی با پیام روشن رد می‌شود.
        val playerRange = BackupManager.playerRange(OperatorItem.Model)
        val PlayerCount = PlayerCountText.toIntOrNull()
        if (PlayerCount == null || PlayerCount !in playerRange) {
            Toast.makeText(
                viewd.root.context,
                viewd.root.context.getString(R.string.error_player_count_range, playerRange.first, playerRange.last),
                Toast.LENGTH_SHORT
            ).show()
            return false
        }
        //Convert the formatted string to an array list
        //تبدیل رشتهٔ جداشده با کاما به لیست نام‌ها
        val Players = Converters().fromList(playerNameList.toList())
        //Convert the entered paused minutes from the view `edtPausedTime` to hours in the Double data type, if it is not empty or null (only with two decimal places)
        //تبدیل دقیقه‌های مکث واردشده به ساعت (نوع Double، حداکثر دو رقم اعشار)؛ اگر خالی بود "0"
        //The field is free text, so it is read with toDoubleOrNull(): a non-numeric or
        //negative value used to crash toDouble() before anything was written.
        //این فیلد متن آزاد است، پس با toDoubleOrNull() خوانده می‌شود: مقدار غیرعددی یا منفی
        //قبلاً قبل از هر نوشتنی با toDouble() کرش می‌داد.
        val pausedRaw = viewd.edtPausedTime.editText!!.text.toString().trim()
        val pausedMinutes = if (pausedRaw.isEmpty()) 0.0 else pausedRaw.toDoubleOrNull()
        if (pausedMinutes == null || !pausedMinutes.isFinite() || pausedMinutes < 0.0) {
            Toast.makeText(viewd.root.context, viewd.root.context.getString(R.string.error_paused_time_invalid), Toast.LENGTH_SHORT).show()
            return false
        }
        val PausedTime = if (pausedRaw.isEmpty()) "0" else String.format(Locale.US, "%.2f", pausedMinutes / 60.00)

        //End before start: either a typo or a real overnight session. Asked only AFTER
        //every other input passed, and always BEFORE anything is written - the answer
        //decides whether the facture is written at all.
        //پایان قبل از شروع: یا غلطِ تایپی است یا بازی واقعاً بین‌شب. فقط بعد از قبول شدن
        //بقیهٔ ورودی‌ها پرسیده می‌شود و همیشه قبل از هر نوشتنی - جواب تعیین می‌کند که
        //اصلاً فاکتور نوشته شود یا نه.
        val overnight = !EndTime.isNullOrEmpty() && LocalTime.parse(EndTime) < LocalTime.parse(StartTime)
        if (overnight) {
            val confirmed = suspendCancellableCoroutine<Boolean> { continuation ->
                MaterialAlertDialogBuilder(viewd.root.context)
                    .setTitle(R.string.confirm_overnight_title)
                    .setMessage(R.string.confirm_overnight_message)
                    .setPositiveButton(R.string.btn_yes) { _, _ ->
                        if (continuation.isActive) continuation.resume(true)
                    }
                    .setNegativeButton(R.string.btn_cancel) { _, _ ->
                        if (continuation.isActive) continuation.resume(false)
                    }
                    //Back-press counts as "not overnight": nothing is written.
                    //دکمهٔ بازگشت هم «بین‌شب نیست» حساب می‌شود: چیزی نوشته نمی‌شود.
                    .setOnCancelListener {
                        if (continuation.isActive) continuation.resume(false)
                    }
                    .show()
            }
            //Cancelled -> no write at all; the facture dialog stays open to fix the time.
            //لغو شد → هیچ نوشتنی نداریم؛ دیالوگ فاکتور برای درست کردن ساعت باز می‌ماند.
            if (!confirmed) return false
        }

        //CreateDate uses the SAME format as the facture queries (yyyy-MM-dd, en/IR) — Latin digits only.
        //CreateDate با همان قالب کوئری‌های فاکتور ساخته می‌شود تا ردیف همیشه پیدا شود.
        val SDF = SimpleDateFormat("yyyy-MM-dd", Locale("en", "IR")).format( Date() ).toString()

        var PlayedTime :Double = 0.00
        var PlayedTimeS :String = "0.00"
        var Price :Int = 0

        //If the end time of the factor is not entered, the factor will be created in the "running" state, and the played time and cost of the factor will not be calculated
        //اگر زمان پایان وارد نشود، فاکتور در حالت «در حال اجرا» ساخته می‌شود و ساعت/هزینه‌ای محاسبه نمی‌شود
        if ( EndTime.isNullOrEmpty() ) {

            //Subtract the paused time from the played time, but never below zero: a pause
            //longer than the play time must not store negative hours (they would later
            //become a negative price and pull the daily revenue down).
            //کم کردن زمان مکث از ساعت بازی، ولی هرگز زیر صفر: مکثِ بلندتر از مدت بازی
            //نباید ساعت منفی ذخیره کند (بعداً قیمت منفی می‌شود و درآمد روز را پایین می‌کشد).
            val subtractedPlayTime = maxOf(0.00, 0.00 - PausedTime.toDouble())
            PlayedTime = subtractedPlayTime
            PlayedTimeS = subtractedPlayTime.toString()

        }else{

            //Calculate the played time using the function "BetweenTimeCalculator" in minutes, then convert it to hours in the `Double` data type with two decimal places
            //محاسبهٔ ساعت بازی با BetweenTimeCalculator (دقیقه)، کم کردن مکث و تبدیل به ساعت با دو رقم اعشار؛
            //قیمت = ساعت × نرخ ساعتی اپراتور (برای بردگیم در CostCalculator ضرب در تعداد بازیکن هم می‌شود)
            //Never below zero: a pause longer than the session would otherwise build a
            //negative price and drag the daily revenue down.
            //هرگز زیر صفر: مکثِ بلندتر از خودِ نشست وگرنه قیمتِ منفی می‌سازد و درآمد روز را پایین می‌کشد.
            PlayedTime = maxOf( 0.00, ( BetweenTimeCalculator(StartTime,EndTime).toDouble() ) - PausedTime.toDouble() )
            PlayedTimeS = String.format(Locale.US,"%.2f", PlayedTime)

            //No price for this operator -> refuse the facture: a silent 0/1 rate would
            //store a wrong invoice and poison the statistics.
            //بدون قیمت برای این اپراتور → فاکتور رد می‌شود: نرخِ بی‌صداِ ۰ یا ۱ فاکتورِ
            //غلط می‌سازد و آمار را خراب می‌کند.
            val hourlyRate = CostCalculatorByOperator(OperatorItem.Operator, PlayerCount)
            if (hourlyRate == null) {
                Toast.makeText(viewd.root.context, viewd.root.context.getString(R.string.error_operator_price_missing), Toast.LENGTH_SHORT).show()
                return false
            }

            Price = ( PlayedTime * hourlyRate.toDouble() ).toInt()

            //Refuse an unreasonable total BEFORE anything is written: a mistyped hourly
            //rate or an absurd duration must not create a facture that later corrupts
            //the statistics (an Int overflow would show revenue as a negative number).
            //ردِ مبلغ غیرمنطقی قبل از هر نوشتنی: نرخِ اشتباه یا مدتِ غیرمعقول نباید
            //فاکتوری بسازد که بعداً آمار را خراب کند (سرریز Int درآمد را منفی نشان می‌دهد).
            if (Price > BackupManager.MAX_FACTURE_PRICE) {
                Toast.makeText(viewd.root.context, viewd.root.context.getString(R.string.error_price_too_high), Toast.LENGTH_SHORT).show()
                return false
            }

            //Fail-closed, same rule as the weekly lock (weeklyNotClosed above): a
            //finished facture must never be written with a zero price. A session under
            //one minute (BetweenTimeCalculator keeps whole minutes, so 59s -> 0) or an
            //operator rate stored as 0 would silently create a free invoice and drag
            //the daily revenue down. Running factures are NOT affected: their price is
            //legitimately 0 until FinishTime computes it.
            //بسته‌شدن، همان قاعدهٔ قفل هفتگی (weeklyNotClosed بالا): فاکتورِ تمام‌شده
            //نباید هرگز با قیمت صفر نوشته شود. نشستِ کمتر از یک دقیقه (BetweenTimeCalculator
            //دقیقهٔ کامل نگه می‌دارد، پس ۵۹ ثانیه → ۰) یا نرخِ اپراتور که صفر ذخیره شده،
            //بی‌صدا فاکتورِ رایگان می‌سازد و درآمد روز را پایین می‌کشد. فاکتورهای «در حال
            //اجرا» شامل نمی‌شوند: قیمتِ آن‌ها تا FinishTime به‌طور طبیعی صفر است.
            if (Price <= 0) {
                Toast.makeText(viewd.root.context, viewd.root.context.getString(R.string.error_price_zero), Toast.LENGTH_SHORT).show()
                return false
            }

            //Check whether the customer is anonymous or a regular customer, and update their profile information
            //بررسی مشتری ناشناس یا ثابت و به‌روزرسانی پروفایل بازیکنان این فاکتور
            val CheckPlayerList = if(playersList.isNullOrEmpty()) null else playersList
            CheckPlayerList?.forEach{ itemPlayer ->

                val NewPleyedTime = itemPlayer.PlayedTimeH.toDouble() + PlayedTimeS.toDouble()
                val NEWPlayer = itemPlayer.copy(
                    //2 decimals like the other writers (FinishTime/pause): raw toString()
                    //could store 0.016666666666666666 and the player row showed it as-is.
                    //دو رقم اعشار مثل نویسنده‌های دیگر (FinishTime/مکث): خودِ toString()
                    //می‌توانست 0.016666666666666666 ذخیره کند و ردیف بازیکن همان را نشان دهد.
                    PlayedTimeH = String.format(Locale.US,"%.2f", NewPleyedTime),
                    Attendance = false)

                tablePlayer!!.insert(NEWPlayer)

            }

        }

        //Build and save the final item of the factor
        //ساخت و ذخیرهٔ ردیف نهایی فاکتور (PausedTime هنگام ساخت null است)
        val factureItem = FactureItem(

            StartTime = StartTime,
            EndTime = EndTime,
            GamesName = GamesName,
            PausedTime = null,
            Sub = viewd.edtSub.editText?.text.toString(),
            PlayerCount = PlayerCount,
            Players = Players,
            Price = Price,
            Operator = Operator,
            PlayedTimeH = PlayedTimeS ,
            CreateDate = SDF

        )

        tableFacture!!.insert(factureItem)

        //A facture created ALREADY ENDED (end time typed in the dialog) is closed on the spot,
        //so it must land in the day's statistics here — FinishTime will never run for it.
        //Running factures (no end time, price 0) are skipped: FinishTime adds their hours and
        //amount later, on the day they actually close.
        //فاکتوری که هنگام ساخت تمام‌شده ثبت شده (زمان پایان در دیالوگ وارد شده) همان لحظه
        //بسته می‌شود، پس باید همین‌جا وارد آمارِ آن روز شود — FinishTime هرگز برایش اجرا
        //نمی‌شود. فاکتورهای «در حال اجرا» (بدون زمان پایان، قیمت صفر) رد می‌شوند: ساعت و
        //مبلغِ آن‌ها را FinishTime در همان روزی که واقعاً بسته می‌شوند اضافه می‌کند.
        if (!EndTime.isNullOrEmpty() && Price > 0) {
            tableStatic!!.insertIgnore(emptyStat(SDF))
            //Same 2-decimal hours as the facture row and the same truncated price, so the
            //day total matches a hand sum over the visible factures.
            //همان ساعتِ دو رقمِ اعشاری ردیف فاکتور و همان قیمتِ برش‌خورده، تا جمعِ روز با
            //جمعِ دستیِ فاکتورهای دیده‌شده یکی درآید.
            tableStatic!!.addHours(SDF, PlayedTimeS.toDoubleOrNull() ?: 0.0)
            tableStatic!!.addClosedPrice(SDF, Price.toLong())
        }

        //Clear the temporary lists storing the names of the customers of this facture
        //پاک کردن لیست‌های موقت نام مشتریان این فاکتور
        ClearPlayersList()

        //Send today’s factures to the view for display
        //فرستادن فاکتورهای امروز به نما برای نمایش
        View!!.Run(tableFacture!!.getFacturesByDate(SDF))

        //Really written -> the view may dismiss the dialog and confirm the registration.
        //واقعاً نوشته شد → نما می‌تواند دیالوگ را ببندد و ثبت را تأیید کند.
        return true

    }

    //Apply the current time as the factor’s end time, change the factor’s status, and calculate the played time and the customer’s cost
    //ثبت زمان حالا به‌عنوان پایان فاکتور و محاسبهٔ ساعت بازی و هزینهٔ مشتری
    @TargetApi(Build.VERSION_CODES.N)
    override suspend fun FinishTime(item: FactureItem): Boolean {

        //Now as "HH:mm" with english digits so LocalTime.parse() accepts it.
        //همین حالا با قالب «HH:mm» و ارقام انگلیسی تا LocalTime.parse() بپذیرد.
        val SDF = SimpleDateFormat("HH:mm", Locale("en", "IR")).format(Date())

        //A row whose StartTime cannot be parsed (typed before the creation-time check
        //existed) must not crash the close: refuse loudly instead of inventing a duration.
        //ردیفی که StartTime آن قابل‌تحلیل نیست (قبل از وجود چکِ هنگام ساخت تایپ شده) نباید
        //هنگام بستن کرش دهد: به‌جای ساختنِ ساعتِ ساختگی، با پیام روشن رد می‌شود.
        val startTimeReadable = try {
            LocalTime.parse(item.StartTime)
            true
        } catch (e: java.time.format.DateTimeParseException) {
            false
        }
        if (!startTimeReadable) {
            Toast.makeText(Views!!.context, Views!!.context.getString(R.string.error_facture_time_unreadable), Toast.LENGTH_SHORT).show()
            return false
        }

        //Elapsed minutes since start + hours already played = total hours (Double).
        //دقیقه‌های گذشته از شروع + ساعت‌های قبلی = کل ساعت بازی (نوع Double).
        val BetwenTime = BetweenTimeCalculator( item.StartTime, SDF )
        //Never below zero, and never crash on a broken string: this row's hours are
        //REPLACED by TotalPlayedTime right below, so an unreadable old value is discarded
        //instead of being summed into the statistics.
        //هرگز زیر صفر و هرگز کرش روی رشتهٔ خراب: ساعتِ همین ردیف همین پایین با
        //TotalPlayedTime جایگزین می‌شود، پس مقدار قدیمیِ ناخوانا دور ریخته می‌شود، نه اینکه
        //در آمار جمع شود.
        val TotalPlayedTime = maxOf( 0.0, BetwenTime + (item.PlayedTimeH.toDoubleOrNull() ?: 0.0) )
        //No price for this operator -> the row stays open: closing must not write a
        //facture with an invented rate.
        //بدون قیمت برای این اپراتور → ردیف باز می‌ماند: بستن نباید فاکتوری با نرخِ
        //ساختگی ذخیره کند.
        val hourlyRate = CostCalculatorByOperator(item.Operator, item.PlayerCount)
        if (hourlyRate == null) {
            Toast.makeText(Views!!.context, Views!!.context.getString(R.string.error_operator_price_missing), Toast.LENGTH_SHORT).show()
            return false
        }
        val CalculatePrice = TotalPlayedTime * hourlyRate.toDouble()

        //Fail-closed, same rule as the weekly lock (weeklyNotClosed above): closing
        //must never overwrite the facture's price with 0. A session under one minute,
        //an operator rate stored as 0, or a broken old PlayedTimeH ("NaN" parses to
        //NaN and becomes 0 through toInt(), which the cap check cannot see) would zero
        //the price without a word - and the daily revenue with it. The row just stays
        //open, exactly like a missing operator rate does below.
        //بسته‌شدن، همان قاعدهٔ قفل هفتگی (weeklyNotClosed بالا): بستن نباید قیمت فاکتور
        //را بی‌صدا با ۰ جایگزین کند. نشستِ کمتر از یک دقیقه، نرخِ صفرِ اپراتور یا
        //PlayedTimeH خراب («NaN» به NaN تبدیل می‌شود و از طریق toInt() صفر می‌شود و
        //چکِ سقف آن را نمی‌بیند) قیمت را بدون هیچ حرفی صفر می‌کنند - و درآمد روز را هم
        //همراهش. ردیف فقط باز می‌ماند، درست مثل نبودِ قیمتِ اپراتورِ پایین.
        if (!CalculatePrice.isFinite() || CalculatePrice <= 0.0) {
            Toast.makeText(Views!!.context, Views!!.context.getString(R.string.error_price_zero), Toast.LENGTH_SHORT).show()
            return false
        }

        //Same 15-million cap as AddNewFacture, checked before the player list and the
        //facture row are touched: an absurd duration or a mistyped rate must not be saved.
        //همان سقف ۱۵ میلیونی AddNewFacture، قبل از دست زدن به لیست بازیکنان و ردیف
        //فاکتور: مدتِ غیرمعقول یا نرخِ اشتباه نباید ذخیره شود.
        if (CalculatePrice > BackupManager.MAX_FACTURE_PRICE) {
            Toast.makeText(Views!!.context, Views!!.context.getString(R.string.error_price_too_high), Toast.LENGTH_SHORT).show()
            return false
        }

        //Convert the formatted string of player names into a list, add to their played hours in the center, and change their status to offline
        //تبدیل رشتهٔ نام بازیکنان به لیست، افزودن ساعت بازی به هر کدام و خاموش کردن وضعیت حضورشان
        val PlayerList :List<String>? = if(item.Players.isNullOrEmpty()) null else Converters().toList(item.Players)
        PlayerList?.forEach{ Item ->

            //Note: ریپازیتوری راه بندار و این رو از ریپازیتوری بگیر
            //Note: بعد از قابلیت حذف مشتری، اینجا چک کن که دیتای این اسم وجود داره یا حذف شده
            //TODO: make the repository blocking and read this from the repository;
            //TODO: after the "delete customer" feature, check here whether this name still exists.
            //Note: null-safe lookup: a deleted player is skipped instead of crashing.
            //جستجوی بدون خطا: بازیکن حذف‌شده رد می‌شود به‌جای کرش.
            val PlayerData = tablePlayer!!.getPlayerByName(Item) ?: return@forEach

            val NewPlayedTime = PlayerData.PlayedTimeH.toDouble() + TotalPlayedTime
            val updated = PlayerData.copy(
                PlayedTimeH = String.format(Locale.US,"%.2f", NewPlayedTime),
                Attendance = false)

            tablePlayer!!.insert(updated)

        }

        //Save the closed facture (insert with REPLACE updates the row by primary key).
        //ذخیرهٔ فاکتور بسته‌شده (insert با REPLACE بر اساس کلید اصلی ردیف را به‌روز می‌کند).
        //2 decimals like EVERY other writer (AddNewFacture, player update, pause): raw
        //toString() used to store 0.016666666666666666 for one minute, which the facture
        //row showed as-is and the operator/weekly sums carried around as garbage digits.
        //دو رقم اعشار مثل همهٔ نویسنده‌های دیگر (AddNewFacture، به‌روزرسانی بازیکن، مکث):
        //خودِ toString() برای یک دقیقه 0.016666666666666666 ذخیره می‌کرد که ردیف فاکتور
        //همان‌طور نشانش می‌داد و جمع‌های اپراتور/هفتگی این ارقام زائد را حمل می‌کردند.
        val updated = item.copy(
            EndTime = SDF.toString(),
            PlayedTimeH = String.format(Locale.US,"%.2f", TotalPlayedTime),
            Price = CalculatePrice.toInt(),
        )
        tableFacture!!.insert(updated)

        //Close day (yyyy-MM-dd) — SDF above is only "HH:mm", so the statistics key needs its
        //own value in the SAME format every other statistics writer uses.
        //روزِ بستن (yyyy-MM-dd) — SDF بالا فقط «HH:mm» است، پس کلید آمار فرمتِ خودش را
        //می‌خواهد: همان قالبی که همهٔ نویسنده‌های آمار استفاده می‌کنند.
        val CloseDate = SimpleDateFormat("yyyy-MM-dd", Locale("en", "IR")).format(Date())

        //Roll this closed session into the day's statistics: hours and the amount now owed
        //(paid or not). Hours use the SAME 2-decimal value stored on the facture row, so the
        //day total equals the sum a user would get by adding up the visible factures.
        //افزودن این نشستِ بسته‌شده به آمارِ آن روز: ساعت و مبلغی که حالا طلب است (پرداخت‌شده
        //یا نه). ساعت همان مقدارِ دو رقمِ اعشاری را می‌گیرد که روی ردیف فاکتور ذخیره شده،
        //پس جمعِ روز برابر می‌شود با جمعِ دستیِ فاکتورهای دیده‌شده.
        //insertIgnore (not insert/REPLACE) so a payment row created a moment ago survives;
        //addHours/addClosedPrice are single atomic statements, so neither side can erase the
        //other's numbers.
        //insertIgnore (نه insert/REPLACE) تا ردیفِ پرداختی که لحظه‌ای پیش ساخته شد زنده بماند؛
        //addHours و addClosedPrice هر کدام یک دستورِ اتمیک‌اند، پس هیچ‌کدام اعداد دیگری را
        //نمی‌تواند پاک کند.
        val ClosedHours = String.format(Locale.US, "%.2f", TotalPlayedTime).toDouble()
        tableStatic!!.insertIgnore(emptyStat(CloseDate))
        tableStatic!!.addHours(CloseDate, ClosedHours)
        tableStatic!!.addClosedPrice(CloseDate, CalculatePrice.toInt().toLong())

        //Really written -> tell the view it may hide the finish button.
        //واقعاً نوشته شد → به نما بگو می‌تواند دکمهٔ پایان را مخفی کند.
        return true

    }

    //Record the stop time of the facture
    //ثبت زمان توقف فاکتور (به‌صورت میلی‌ثانیه)
    override suspend fun StartPauseFacture(item: FactureItem) {

        val updated = item.copy(
            PausedTime = System.currentTimeMillis().toString()
        )
        tableFacture!!.insert(updated)

    }

    //Resume the factor’s time and subtract the stopped duration from the played hours
    //ادامهٔ زمان فاکتور و کم کردن مدت مکث از ساعت بازی
    override suspend fun ReplayPausedFacture(item: FactureItem) {

        //Calculate the time between now and when the facture was paused (in milliseconds)
        //فاصلهٔ بین حالا و لحظهٔ مکث (به میلی‌ثانیه)
        val Between = System.currentTimeMillis() - item.PausedTime!!.toLong()
        //Convert milliseconds to hours
        //تبدیل میلی‌ثانیه به ساعت
        val PausedTime = Between.toDouble() / 3600000.00
        //Subtract the paused time from the played time
        //کم کردن زمان مکث از ساعت بازی
        //Never below zero: a pause longer than the hours already played must not store
        //negative hours, which would later become a negative price.
        //هرگز زیر صفر: مکثِ بلندتر از ساعتِ بازی‌شده نباید ساعت منفی ذخیره کند، چون بعداً
        //تبدیل به قیمت منفی می‌شود.
        val NewPlayedTime = maxOf( 0.0, (item.PlayedTimeH.toDoubleOrNull() ?: 0.0) - PausedTime )

        val updated = item.copy(
            PlayedTimeH = String.format(Locale.US,"%.2f", NewPlayedTime),
            //Clear the pause marker so the row shows as running again.
            //پاک شدن نشانگر مکث تا ردیف دوباره «در حال اجرا» نمایش داده شود.
            PausedTime = null
        )
        tableFacture!!.update(updated)

    }

    //Detaching an Fragment
    //جدا شدن از فرگمنت و آزاد کردن همهٔ DAOها
    override fun OnDetach() {
        View = null
        Views = null
        tableFacture = null
        tablePlayer = null
        tableOperator = null
        tableStatic = null
    }

    //Calculate the difference between the two entered times ("start time" and "end time") in hours
    //محاسبهٔ فاصلهٔ دو زمان ورودی («شروع» و «پایان») به ساعت — خروجی Double ممکن است اعشاری باشد
    @SuppressLint("NewApi")
    override fun BetweenTimeCalculator(startTime: String, endTime: String):Double {

        //LocalTime.parse needs "HH:mm" with english digits (see the SimpleDateFormat above).
        //LocalTime.parse به «HH:mm» با ارقام انگلیسی نیاز دارد.
        val StartTime = LocalTime.parse(startTime)
        val EndTime = LocalTime.parse(endTime)
        val duration = Duration.between(StartTime, EndTime)
        //Overnight session: an end before the start means the game crossed midnight, so
        //a full day is added. Without it the duration - and the price built on it -
        //would go negative and poison the daily statistics.
        //بازی بین‌شب: پایان قبل از شروع یعنی بازی از نیمه‌شب گذشته، پس یک روز کامل اضافه
        //می‌شود. بدون آن مدت - و قیمتی که روی آن ساخته می‌شود - منفی می‌شود و آمار روزانه
        //را خراب می‌کند.
        val fixedDuration = if (duration.isNegative) duration.plusDays(1) else duration
        //Whole minutes / 60 keeps two decimal places of precision.
        //دقیقه‌های کامل تقسیم بر ۶۰ تا دقت دو رقم اعشار حفظ شود.
        val hours = fixedDuration.toMinutes().toInt() / 60.00
        return hours

    }

    //Calculate the cost of the factor based on the operator type.
    //Returns null when the operator or the price that belongs to its model is missing:
    //the caller refuses the facture instead of writing a wrong price or crashing on !!.
    //محاسبهٔ نرخ هر فاکتور بر اساس نوع اپراتور.
    //null برمی‌گردد وقتی اپراتور یا قیمتِ مربوط به مدلش پیدا نشود: فراخواننده فاکتور را
    //رد می‌کند به‌جای نوشتن قیمتِ غلط یا کرش با !!.
    override suspend fun CostCalculatorByOperator(Operator: String, CountPlayer: Int): Long? {

        val OperatorItem = tableOperator!!.getOperatorByName(Operator) ?: return null
        return when(OperatorItem.Model) {

            //Board game: hourly price is multiplied by the number of players.
            //بردگیم: قیمت ساعتی در تعداد بازیکن ضرب می‌شود.
            "بردگیم" -> OperatorItem.CostByCountPlayer?.toLong()?.let { it * CountPlayer }

            //Console: a separate hourly price per number of controllers (1-4).
            //کنسول: قیمت ساعتی جداگانه به تعداد دسته (۱ تا ۴).
            "کنسول" -> when (CountPlayer) {
                1 -> OperatorItem.CostConsoleSingelController?.toLong()
                2 -> OperatorItem.CostConsoleTwoController?.toLong()
                3 -> OperatorItem.CostConsoleThreeController?.toLong()
                else -> OperatorItem.CostConsoleFourController?.toLong()
            }

            //Unknown model -> no price, same as a missing one.
            //نوع ناشناخته → بدون قیمت، همانند نبودِ قیمت.
            else -> null

        }

    }

    //Clear the temporary lists storing the names of the customers of last facture
    //پاک کردن لیست‌های موقت نام مشتریان آخرین فاکتور
    override fun ClearPlayersList() {

        playerNameList.clear()
        playersList.clear()

    }

    //Get the list of all customer names
    //گرفتن فهرست نام همهٔ مشتریان (برای تکمیل خودکار دیالوگ فاکتور)
    override suspend fun GetPlayerName():List<String> {

        return tablePlayer!!.getTitlePlayer()

    }

    //Get the list of all operator names
    //گرفتن فهرست نام همهٔ اپراتورها
    override suspend fun GetOperatorsName() :List<String> {

        return Repository(tableOperator!!).getXSortByX("operator",null).map { it.toString() }

    }

    //Return the specific color of the operator whose name has been entered (از نقشهٔ از قبل خوانده‌شده؛ بدون کوئری در هنگام bind)
    override fun GetOperatorColor(operator: String) : Int {

        return operatorColors[operator] ?: Color.WHITE

    }

    //Display the bottom sheet "PayModel" and provide the selected factor’s information for update and status change
    //نمایش BottomSheet «PayModel» و دادن اطلاعات فاکتور انتخاب‌شده برای به‌روزرسانی و تغییر وضعیت
    override fun ShowPayModel(item: FactureItem) {

        //Second guard against double payment: a fully paid facture never opens the sheet.
        //دومین محافظ پرداخت تکراری: فاکتور کاملاً پرداخت‌شده هرگز ورقه را باز نمی‌کند.
        if (item.PayedPrice < item.Price) {

            val bottomSheet = PayModel.newInstance(itemId = item.id!!)
            View!!.ShowBottomSheet(bottomSheet)

        } else {

            Toast.makeText( Views!!.context, Views!!.context.getString(R.string.error_facture_already_paid), Toast.LENGTH_SHORT ).show()

        }

    }

}

//BottemSheetManageOperator Presenter
//پرزنتر BottomSheet مدیریت اپراتور
class ManageOperatorPresenter :ContractPV.ManageOperatorPresenter {

    var View :ContractPV.ManageOperatorView ?=null
    var Views :View ?=null

    var tableOperator :OperatorDao ?=null

    //Attach OperatorManager BottemSheet, store view context, get data and send them to the view for display
    //وصل کردن BottomSheet مدیریت اپراتور، ذخیرهٔ context و خواندن و ارسال لیست اپراتورها به نما
    override suspend fun OnAttach(view: ContractPV.ManageOperatorView, views: View) {

        View = view
        Views = views

        tableOperator = database.getdb(Views!!.context).OperatorDao
        View!!.Run(tableOperator!!.getAllOperator())

    }

    //Retrieve the operator information from the board‑game type and store it
    //ساخت و ذخیرهٔ اپراتور نوع بردگیم
    @SuppressLint("NewApi")
    override suspend fun AddOperatorBoardGame(operator: String, price: Int) {

        val item = OperatorItem(
            Operator = operator,
            //Stored data key — never translate.
            //کلید ذخیره‌شدهٔ داده — ترجمه نشود.
            Model = "بردگیم",
            CostByCountPlayer = price
        )

        tableOperator!!.insert(item)

    }

    //Retrieve the operator information from the consol type and store it
    //ساخت و ذخیرهٔ اپراتور نوع کنسول با چهار قیمت (۱ تا ۴ دسته)
    @SuppressLint("NewApi")
    override suspend fun AddOperatorConsol(operator: String, price: List<Int>) {

        val item = OperatorItem(
            Operator = operator,
            //Stored data key — never translate.
            //کلید ذخیره‌شدهٔ داده — ترجمه نشود.
            Model = "کنسول",
            //price[0..3] come from the four console price fields in the dialog.
            //price[0..3] از چهار فیلد قیمت کنسول در دیالوگ می‌آید.
            CostConsoleSingelController = price[0],
            CostConsoleTwoController = price[1],
            CostConsoleThreeController = price[2],
            CostConsoleFourController = price[3]
        )

        tableOperator!!.insert(item)

    }

    //Save the edited prices of an existing operator; only the fields of its model change.
    //ذخیرهٔ قیمت‌های ویرایش‌شدهٔ یک اپراتور موجود؛ فقط فیلدهای همان Model عوض می‌شوند.
    @SuppressLint("NewApi")
    override suspend fun UpdateOperatorPrices(item: OperatorItem, price: List<Int>) {

        //Stored data keys — never translate.
        //کلیدهای ذخیره‌شدهٔ داده — ترجمه نشوند.
        val updated = when (item.Model) {
            "بردگیم" -> item.copy(CostByCountPlayer = price[0])
            else -> item.copy(
                CostConsoleSingelController = price[0],
                CostConsoleTwoController = price[1],
                CostConsoleThreeController = price[2],
                CostConsoleFourController = price[3]
            )
        }

        //update() matches the primary key, so the operator keeps its id and its counters.
        //update() با کلید اصلی تطبیق می‌دهد؛ اپراتور شناسه و شمارنده‌هایش را نگه می‌دارد.
        tableOperator!!.update(updated)

    }

    //Detaching an BottemSheet
    //جدا شدن از BottomSheet و پاک کردن نگهدارنده‌ها
    override fun OnDetach() {

        View = null
        Views = null
        tableOperator = null

    }

}

//BottemSheetPayModel Presenter
//پرزنتر BottomSheet پرداخت
class PayModelPresenter :ContractPV.PayModelPresenter {

    var View :ContractPV.PayModelView?=null
    var Views :View?=null

    var tableFacture :FactureDao?=null
    var tableOperator :OperatorDao?=null
    var tablePlayer :PlayerDao?=null
    var tableStatic :StatisticDao?=null

    //Facture and operator currently being paid; refreshed from the DB inside PayFacture.
    //فاکتور و اپراتوری که در حال پرداخت است؛ داخل PayFacture از دیتابیس تازه می‌شود.
    var PayingFacture :FactureItem?=null
    var PayingOperator :OperatorItem?=null

    //Attach PayModel BottemSheet, store view context, get data and send them to the view for display
    //وصل کردن BottomSheet پرداخت، خواندن فاکتور و اپراتور و فرستادن مبلغ باقی‌مانده به نما
    override suspend fun OnAttach(view: ContractPV.PayModelView, views: View, itemId: Int) {

        View = view
        Views = views

        database.getdb(views.context).apply {
            tableFacture = FactureDao
            tableOperator = OperatorDao
            tablePlayer = PlayerDao
            tableStatic = StatisticDao
        }

        //Both lookups are nullable: a deleted facture/operator shows a toast and stops here.
        //هر دو جستجو nullable هستند: فاکتور/اپراتور حذف‌شده toast می‌دهد و همان‌جا برمی‌گردیم.
        PayingFacture = tableFacture!!.getFactureById(itemId)
        if (PayingFacture == null) {
            Toast.makeText(views.context, views.context.getString(R.string.error_facture_not_found), Toast.LENGTH_SHORT).show()
            return
        }
        PayingOperator = tableOperator!!.getOperatorByName(PayingFacture!!.Operator)
        if (PayingOperator == null) {
            Toast.makeText(views.context, views.context.getString(R.string.error_facture_operator_not_found), Toast.LENGTH_SHORT).show()
            return
        }

        //Show the remaining amount (Status=true marks the sheet as a payment request).
        //نمایش مبلغ باقی‌مانده (Status=true نشان می‌دهد این ورقه برای پرداخت است).
        View!!.Run( PayingFacture!!.copy( Status = true) )

    }

    //Change the Facture status to paid. Update the data of the related operator. Update the data of the customers of this invoice. Record the statistics obtained from this Facture in the statistics table
    //تغییر وضعیت فاکتور به پرداخت‌شده، به‌روزرسانی اپراتور و مشتریان این فاکتور و ثبت آمار روزانه
    @TargetApi(Build.VERSION_CODES.N)
    override suspend fun PayFacture(itemId: Int, Status: String) {
        //Note: اگر آمار و فرایند حسابداری به حالت پرداخت(نقدی-اعتباری) نیاز داشت، از Status استفاده کن
        //TODO: if the accounting ever needs cash vs credit, use the Status parameter here.

        //EVERYTHING below runs inside ONE Room transaction: the facture, the operator,
        //the players and the daily statistics either all get written or none of them do.
        //A crash in the middle can no longer leave a "paid" facture with no statistics,
        //and two rapid taps are serialised here, so the duplicate-payment guard below
        //sees the first write and refuses the second one.
        //همه‌چیزِ پایین در یک تراکنش Room اجرا می‌شود: فاکتور، اپراتور، بازیکنان و آمار
        //روزانه یا همه با هم نوشته می‌شوند یا هیچ‌کدام. کرش وسط کار دیگر نمی‌تواند
        //فاکتورِ «پرداخت‌شده» بدون آمار بگذارد، و دو لمس سریع هم اینجا پشت سر هم می‌روند،
        //پس محافظ پرداخت تکراریِ پایین نوشتنِ اول را می‌بیند و دومی را رد می‌کند.
        database.getdb(Views!!.context).withTransaction {

            //جلوگیری از پرداخت تکراری: وضعیت لحظه‌ای فاکتور و اپراتور آن از دیتابیس خوانده می‌شود،
            //چون شیء نگه‌داشته‌شده در OnAttach ممکن است کهنه شده باشد (مثلاً بعد از یک پرداخت موفق)
            //Duplicate-payment guard: re-read the facture/operator from the DB, because the object
            //kept since OnAttach may be stale (e.g. after a successful payment).
            val LatestFacture = tableFacture!!.getFactureById(itemId)
            if (LatestFacture == null) {
                Toast.makeText(Views!!.context, Views!!.context.getString(R.string.error_facture_not_found), Toast.LENGTH_SHORT).show()
                return@withTransaction
            }
            //Already fully paid -> stop (this is what blocks a second payment).
            //کاملاً پرداخت شده → توقف (همین جلوی پرداخت دوم را می‌گیرد).
            if (LatestFacture.PayedPrice >= LatestFacture.Price) {
                Toast.makeText(Views!!.context, Views!!.context.getString(R.string.error_facture_paid_before), Toast.LENGTH_SHORT).show()
                return@withTransaction
            }
            //Operator may have been deleted since the sheet opened -> stop.
            //ممکن است اپراتور از وقتی ورقه باز شده حذف شده باشد → توقف.
            val LatestOperator = tableOperator!!.getOperatorByName(LatestFacture.Operator)
            if (LatestOperator == null) {
                Toast.makeText(Views!!.context, Views!!.context.getString(R.string.error_facture_operator_not_found), Toast.LENGTH_SHORT).show()
                return@withTransaction
            }
            //Work with the fresh copies from here on (not the possibly stale cached ones).
            //از اینجا به بعد با نسخه‌های تازه کار می‌شود (نه نسخه‌های کهنهٔ ذخیره‌شده).
            PayingFacture = LatestFacture
            PayingOperator = LatestOperator

            //Date/time of payment — SAME date format as everywhere else (yyyy-MM-dd, en/IR)
            //so the statistics row for today can be found.
            //تاریخ/زمان پرداخت — همان قالب تاریخ همه‌جای اپ (yyyy-MM-dd با Locale("en","IR"))
            //تا ردیف آمار امروز پیدا شود.
            val Date = SimpleDateFormat("yyyy-MM-dd", Locale("en", "IR")).format(Date())
            val Time = SimpleDateFormat("HH:mm", Locale("en", "IR")).format(Date())

            //Mark the facture as fully paid: PayedPrice = Price and the paid date/time stamped.
            //علامت‌گذاری فاکتور به‌عنوان کاملاً پرداخت‌شده: PayedPrice = Price به‌همراه تاریخ/زمان پرداخت.
            //Status = true means "paid". It used to be saved as false here, which made the
            //column meaningless for every row ever written (the backup lock has to work
            //around it with Price vs PayedPrice).
            //Status =یعنی «پرداخت‌شده». قبلاً همین‌جا false ذخیره می‌شد، که ستون را برای همهٔ
            //ردیف‌های نوشته‌شده بی‌معنا می‌کرد (قفل بکاپ مجبور است با مقایسهٔ Price و
            //PayedPrice دور بزندش).
            tableFacture!!.insert(
                PayingFacture!!.copy(
                    PayedPrice = PayingFacture!!.Price,
                    Status = true,
                    Note = null,
                    PayedDate = Date,
                    PayedTime = Time
                )
            )

            //Roll this facture into the operator's lifetime player counter (hours are summed from factures on demand).
            //افزودن این فاکتور به شمارندهٔ همیشگی بازیکن اپراتور (ساعت‌ها در صورت نیاز از روی فاکتورها جمع می‌شوند).
            //CountPlayer is nullable (INTEGER without NOT NULL) and old rows restored by a
            //migration can hold NULL, so it is read as 0 instead of with `!!`.
            //CountPlayer nullable است (INTEGER بدون NOT NULL) و ردیف‌های قدیمیِ بازسازی‌شده در
            //migration می‌توانند NULL داشته باشند؛ پس به‌جای `!!` با 0 خوانده می‌شود.
            tableOperator!!.insert(
                PayingOperator!!.copy(
                    CountPlayer = (PayingOperator!!.CountPlayer ?: 0) + PayingFacture!!.PlayerCount
                )
            )

            //Retrieve the Data of each individual customer in this Facture and update their profile
            //خواندن اطلاعات هر مشتری این فاکتور و به‌روزرسانی پروفایلش
            //Long: this money column overflows Int on a busy day.
            //Long: این ستون پولی در روز شلوغ از Int سرریز می‌کرد.
            var PriceWithplayer = 0L
            val Players = extractPlayerNames(PayingFacture!!.Players, PayingFacture!!.PlayerCount)
            //فقط وقتی درآمد مشتریان ثابت ثبت می‌شود که حداقل یک بازیکن واقعی وجود داشته باشد؛
            //فاکتور مشتری ناشناس نباید جزو درآمد مشتریان ثابت حساب شود
            //Regular-customer revenue counts only when at least one real player exists;
            //an anonymous facture must not be counted here.
            if( Players.isNotEmpty() ){

                PriceWithplayer = PayingFacture!!.Price.toLong()

                //مبلغ فاکتور بین بازیکنان تقسیم می‌شود؛ اگر تعداد اسم‌ها از PlayerCount بیشتر بود
                //(ثبت اشتباه تعداد بازیکن) از تعداد واقعی اسم‌ها استفاده می‌شود تا سهم هر بازیکن
                //بیش از سهم واقعی‌اش نشود. ضریب 1 هم جلوی تقسیم بر صفر را می‌گیرد
                //The invoice is split between the players. If there are more names than PlayerCount
                //(a mis-entered player count) the real number of names is used so no player gets
                //more than their share; the 1 also prevents a divide-by-zero.
                val PlayerDivisor = maxOf(PayingFacture!!.PlayerCount, Players.size, 1)

                Players.forEach { player ->

                    //Deleted player -> skipped (null-safe lookup).
                    //بازیکن حذف‌شده → رد می‌شود (جستجوی بدون خطا).
                    var Player = tablePlayer!!.getPlayerByName(player) ?: return@forEach
                    val PricePerPlayer = PayingFacture!!.Price / PlayerDivisor

                    val updatedPlayer = Player.copy(
                        PayedPrice = Player.PayedPrice + PricePerPlayer,
                        Attendance = false
                    )

                    tablePlayer!!.insert(updatedPlayer)

                }

            }

            //Daily statistics: create the day's row ONLY if it is still missing, then add this
            //payment in ONE atomic UPDATE. The old code read the row, copied it and wrote the
            //whole thing back with REPLACE — so a facture closed between that read and that
            //write (FinishTime / AddNewFacture now write HoursPlayed and ClosedPrice) would have
            //been erased, and a zero row from Home could have erased THIS payment.
            //آمار روزانه: ردیفِ روز فقط وقتی ساخته می‌شود که هنوز نباشد، سپس این پرداخت در
            //یک UPDATEِ اتمیک اضافه می‌شود. کدِ قبلی ردیف را می‌خواند، کپی می‌کرد و با REPLACE
            //کلش را برمی‌گرداند — پس فاکتوری که بین این خواندن و نوشتن بسته می‌شد (FinishTime
            //و AddNewFacture حالا HoursPlayed و ClosedPrice را می‌نویسند) پاک می‌شد، و ردیفِ
            //صفرِ Home هم می‌توانست همین پرداخت را پاک کند.
            tableStatic!!.insertIgnore(emptyStat(Date))
            tableStatic!!.addPayment(
                date = Date,
                received = PayingFacture!!.Price.toLong(),
                withPlayer = PriceWithplayer,
                visitors = PayingFacture!!.PlayerCount
            )

        }

    }

    //Extract the names of the players from a string‑formatted and convert them into a list.
    //استخراج نام بازیکنان از رشتهٔ ذخیره‌شده و تبدیل آن به لیست.
    override fun extractPlayerNames(raw: String?, count: Int): List<String> {

        //null means the field was never recorded -> no players at all.
        //یعنی اصلاً ثبت نشده → اصلاً بازیکنی نیست.
        if (raw == null) return emptyList()

        //نام‌ها با جداکنندهٔ «,» در FactureItem.Players ذخیره می‌شوند؛ تعداد واقعی از خودِ رشته
        //خوانده می‌شود نه از PlayerCount، تا اگر کاربر تعداد بازیکن را اشتباه وارد کرد نام‌ها
        //به «A,B» تبدیل نشوند و پیدا کردن بازیکن در دیتابیس شکست نخورد.
        //مورد count برای سازگاری با قرارداد قبلی نگه داشته شده و دیگر استفاده نمی‌شود.
        //Names are stored comma-separated in FactureItem.Players. The real count is read from
        //the string itself, not from PlayerCount, so a wrong player count can never merge
        //"A,B" into one name and break the player lookup. "count" is kept only for
        //compatibility with the old contract and is no longer used.
        return Converters().toList(raw)
            .map { it.trim() }
            //ورودی‌های خالی حذف می‌شوند تا فاکتور مشتری ناشناس (رشتهٔ خالی) لیست بازیکن نسازد
            //Empty entries are dropped so an anonymous facture ("") builds no player list.
            .filter { it.isNotEmpty() }

    }

    //Detaching an BottemSheet
    //جدا شدن از BottomSheet و آزاد کردن فاکتور/اپراتور نگه‌داشته‌شده
    override fun OnDetach() {

        View = null
        Views = null

        tableFacture = null
        tablePlayer = null
        tableOperator = null

        PayingFacture = null
        PayingOperator = null

    }

}

//BottemSheetBackup Presenter
//پرزنتر BottomSheet بکاپ: خروجی فاکتورها در فایل JSON و بازیابی ادغامی آن.
class BackupPresenter : ContractPV.BackupPresenter {

    var View :ContractPV.BackupView?=null
    var Views :View?=null

    //Application context is enough for the ContentResolver and survives the sheet's death.
    //context اپلیکیشن برای ContentResolver کافی است و بعد از مرگ ورقه هم سر جایش می‌ماند.
    var appContext : android.content.Context?=null

    var tableFacture :FactureDao?=null
    var tableOperator :OperatorDao?=null

    //Factures and not-yet-present operators waiting for the answer on the "import the
    //missing operators?" dialog; cleared on decline and on detach.
    //فاکتورها و اپراتورهای غایبی که منتظر پاسخ دیالوگ «اپراتورهای غایب را وارد کنیم؟»
    //هستند؛ با ردِ کردن و با detach پاک می‌شوند.
    var pendingFactures :List<FactureItem>?=null
    var pendingOperators :List<OperatorItem>?=null

    //Attach: hand the sheet to the presenter and tell it whether an open facture locks it.
    //Attach: سپردن ورقه به پرزنتر و گفتن اینکه آیا فاکتور باز ورقه را قفل کرده است.
    override suspend fun OnAttach(view: ContractPV.BackupView, views: View) {

        View = view
        Views = views
        appContext = views.context.applicationContext

        database.getdb(views.context).apply {
            tableFacture = FactureDao
            tableOperator = OperatorDao
        }

        //Any facture that is still running or not fully paid locks BOTH cards: a backup
        //file may only be written when everything is finished and paid, and may only be
        //restored when nothing local is open.
        //هر فاکتوری که هنوز تمام یا پرداخت‌نشده باشد هر دو کارت را قفل می‌کند: فایل بکاپ
        //فقط وقتی ساخته می‌شود که همه تمام و پرداخت‌شده باشند، و فقط وقتی بازیابی می‌شود
        //که هیچ‌کدام محلی باز نباشد.
        val openFactures = tableFacture!!.countOpenFactures()
        View?.Run(openFactures > 0)

    }

    //Write every facture and every operator of the DB into the file the user picked
    //(pretty JSON, UTF-8) - but only while nothing is running or unpaid, so a written
    //file can always be restored again.
    //نوشتن همهٔ فاکتورها و اپراتورهای دیتابیس در فایلی که کاربر انتخاب کرده (JSON خوانا،
    //UTF-8) - اما فقط تا وقتی هیچ‌چیز در حال اجرا یا پرداخت‌نشده نباشد، تا فایلِ
    //نوشته‌شده همیشه دوباره قابل بازیابی بماند.
    override suspend fun Export(uri: android.net.Uri) {

        val v = View
        val context = appContext
        if (v == null || context == null) return

        try {
            //Same lock as import (second guard; the card is disabled too): a backup file
            //must only contain finished, fully paid factures.
            //همان قفل بازیابی (دومین محافظ؛ خودِ کارت هم غیرفعال است): فایل بکاپ فقط
            //باید شامل فاکتورهای تمام‌شده و کاملاً پرداخت‌شده باشد.
            if (tableFacture!!.countOpenFactures() > 0) {
                v.Run(true)
                v.ShowError(BackupError.LOCKED, -1)
                return
            }

            val factures = tableFacture!!.getAllFacture()
            //Operators ride along so this file alone can set up another device.
            //اپراتورها همراه فایل می‌روند تا خودِ همین فایل دستگاه دیگری را راه‌اندازی کند.
            val operators = tableOperator!!.getAllOperator()
            val json = BackupManager.buildJson(factures, operators, fileTimestamp())

            //"wt" truncates first, so re-exporting over an old file never appends to it.
            //"wt" اول فایل را خالی می‌کند، پس خروجی دوباره روی فایل قبلی هیچ‌وقت ادامه پیدا نمی‌کند.
            val output = context.contentResolver.openOutputStream(uri, "wt")
            if (output == null) {
                v.ShowError(BackupError.WRITE_FAILED, -1)
            } else {
                output.use { it.write(json.toByteArray(Charsets.UTF_8)) }
                v.ShowExportResult(factures.size)
            }

        } catch (e: CancellationException) {
            //The sheet was closed mid-operation; let the coroutine die quietly instead of
            //reporting a failure that never happened.
            //ورقه وسط عملیات بسته شد؛ بگذار coroutine بی‌صدا تمام شود تا خطایی که رخ نداده گزارش نشود.
            throw e
        } catch (e: Exception) {
            v.ShowError(BackupError.WRITE_FAILED, -1)
        } finally {
            v.SetBusy(false)
        }

    }

    //Read the picked file, validate every record, and insert only the factures whose
    //content fingerprint is new (never delete or overwrite). Two steps when the file
    //needs operators this device does not have: ask first, then write.
    //خواندن فایل انتخابی، اعتبارسنجی همهٔ رکوردها، و درج فقط فاکتورهایی که اثر انگشت
    //محتوایی‌شان تازه است (بدون حذف یا بازنویسی). وقتی فایل اپراتورهایی لازم دارد که
    //این دستگاه ندارد در دو مرحله می‌رود: اول پرسیده می‌شود، بعد نوشته می‌شود.
    override suspend fun Import(uri: android.net.Uri) {

        val v = View
        val context = appContext
        if (v == null || context == null) return

        try {

            //Last-moment lock re-check, right before anything is read: a facture may have
            //been opened while the file picker was on screen.
            //چکِ دوبارهٔ قفل در آخرین لحظه، درست قبل از خواندن: ممکن است حین باز بودن
            //انتخاب‌گر فایل، فاکتور بازی باز شده باشد.
            if (tableFacture!!.countOpenFactures() > 0) {
                v.Run(true)
                v.ShowError(BackupError.LOCKED, -1)
                return
            }

            val text = context.contentResolver.openInputStream(uri)
                ?.use { BackupManager.readCapped(it) }
            if (text == null) {
                v.ShowError(BackupError.READ_FAILED, -1)
                return
            }

            //Whole-file validation first: one broken record refuses the file, so nothing
            //half-healthy is ever written.
            //اول اعتبارسنجی کل فایل: یک رکورد خراب فایل را رد می‌کند، پس هیچ‌چیز
            //نیمه‌سالمی هرگز نوشته نمی‌شود.
            val parsed = when (val result = BackupManager.parse(text)) {
                is ParseResult.Failure -> {
                    v.ShowError(result.error, result.index)
                    return
                }
                is ParseResult.Success -> result
            }

            val dbOperators = tableOperator!!.getAllOperator().associateBy { it.Operator }
            val fileModels = parsed.operators.associate { it.Operator to it.Model }

            //The model decides the allowed PlayerCount range (console 1..4, board game
            //1..99); it comes from this device when the operator exists here, otherwise
            //from the file. An operator found in neither place means the file cannot be
            //set up - restore refused, nothing written.
            //مدل بازهٔ مجاز PlayerCount را تعیین می‌کند (کنسول ۱ تا ۴، بردگیم ۱ تا ۹۹)؛
            //اگر اپراتور این‌جاست از همین‌جاست وگرنه از فایل. اپراتوری که نه این‌جا هست
            //نه فایل یعنی فایل قابل راه‌اندازی نیست - بازیابی رد و چیزی نوشته نمی‌شود.
            for ((index, facture) in parsed.factures.withIndex()) {
                val model = dbOperators[facture.Operator]?.Model ?: fileModels[facture.Operator]
                if (model == null) {
                    v.ShowError(BackupError.OPERATORS_MISSING, index)
                    return
                }
                if (facture.PlayerCount !in BackupManager.playerRange(model)) {
                    v.ShowError(BackupError.PLAYER_COUNT_INVALID, index)
                    return
                }
            }

            //Operators the file needs but this device does not have: ask before writing
            //anything. The factures wait in pendingFactures until the user answers.
            //اپراتورهایی که فایل لازم دارد و این دستگاه ندارد: قبل از هر نوشتنی پرسیده
            //می‌شود. فاکتورها تا پاسخ کاربر در pendingFactures می‌مانند.
            val missing = parsed.operators.filter { it.Operator !in dbOperators }
            if (missing.isEmpty()) {
                finishImport(parsed.factures, emptyList())
                return
            }

            pendingFactures = parsed.factures
            pendingOperators = missing
            v.ConfirmOperators(missing)

        } catch (e: CancellationException) {
            //The sheet was closed mid-operation; let the coroutine die quietly instead of
            //reporting a failure that never happened.
            //ورقه وسط عملیات بسته شد؛ بگذار coroutine بی‌صدا تمام شود تا خطایی که رخ نداده گزارش نشود.
            throw e
        } catch (e: Exception) {
            v.ShowError(BackupError.READ_FAILED, -1)
        } finally {
            //Busy stays on when the operators dialog takes over; OperatorsAnswer clears it.
            //در حالت دیالوگِ اپراتورها busy می‌ماند؛ OperatorsAnswer آن را آزاد می‌کند.
            if (pendingFactures == null) v.SetBusy(false)
        }

    }

    //The user answered the missing-operators dialog. Declining cancels the whole restore
    //and reports it; accepting writes the operators first and the factures after.
    //پاسخ کاربر به دیالوگ اپراتورهای غایب. رد کردن کل بازیابی را لغو و گزارش می‌کند؛
    //پذیرفتن اول اپراتورها و بعد فاکتورها را می‌نویسد.
    override suspend fun OperatorsAnswer(accepted: Boolean) {

        val v = View
        val factures = pendingFactures
        val operators = pendingOperators
        pendingFactures = null
        pendingOperators = null

        if (v == null) return

        if (!accepted) {
            //Nothing was written - say so and release the busy state.
            //چیزی نوشته نشد - همین گفته می‌شود و حالت در حال اجرا آزاد می‌شود.
            v.SetBusy(false)
            v.ShowError(BackupError.OPERATORS_MISSING, -1)
            return
        }

        if (factures == null || operators == null) {
            //The sheet was closed before the answer arrived; nothing to do.
            //ورقه قبل از رسیدن پاسخ بسته شده؛ کاری در کار نیست.
            v.SetBusy(false)
            return
        }

        finishImport(factures, operators)
    }

    //The actual write: missing operators first (factures may reference them by name),
    //then only the factures whose fingerprint is new. The open-facture lock is checked
    //AGAIN at the last moment, because time passed while the dialog was up.
    //خودِ نوشتن: اول اپراتورهای غایب (فاکتورها ممکن است با نام به آن‌ها اشاره کنند)،
    //بعد فقط فاکتورهایی که اثر انگشتشان تازه است. قفلِ فاکتور باز همین‌جا و در آخرین
    //لحظه دوباره چک می‌شود چون با باز بودن دیالوگ زمان گذشته است.
    private suspend fun finishImport(factures: List<FactureItem>, operators: List<OperatorItem>) {

        val v = View
        val context = appContext
        if (v == null || context == null) return

        try {
            //Last-moment lock re-check: a facture may have been opened while the dialog
            //with the operator question was up.
            //چک دوبارهٔ قفل در آخرین لحظه: ممکن است وسط باز بودن دیالوگِ پرسشِ اپراتورها
            //فاکتور بازی باز شده باشد.
            if (tableFacture!!.countOpenFactures() > 0) {
                v.Run(true)
                v.ShowError(BackupError.LOCKED, -1)
                return
            }

            //ONE Room transaction for BOTH writes: if anything throws in the middle
            //(a bad row, a cancelled coroutine, a full disk), SQLite rolls everything
            //back - no operator and no facture survives a failed restore, so "failed"
            //really means "nothing changed". The UI calls stay OUTSIDE the block
            //because withTransaction runs it on a background thread.
            //یک تراکنش Room برای هر دو نوشتن: اگر وسط کار exception بدهد (ردیف خراب،
            //لغو شدن coroutine، پر شدن دیسک)، SQLite همه‌چیز را برمی‌گرداند - هیچ
            //اپراتور و هیچ فاکتوری از بازیابیِ ناموفق جان سالم به در نمی‌برد، پس
            //«ناموفق» واقعاً یعنی «هیچ تغییری رخ نداده». فراخوانی‌های UI بیرونِ بلوک
            //می‌مانند چون withTransaction آن را روی thread پس‌زمینه اجرا می‌کند.
            val (imported, skippedCount) = database.getdb(context).withTransaction {

                //Operators first: a facture below may reference them by name.
                //اول اپراتورها: ردیف‌های پایین ممکن است با نام به آن‌ها اشاره کنند.
                for (operator in operators) tableOperator!!.insert(operator)

                //Merge: fingerprints of what is already in the DB, then keep only the
                //factures whose fingerprint is new (duplicates inside the file count too).
                //ادغام: اثر انگشت‌های چیزی که از قبل در دیتابیس هست، سپس فقط فاکتورهایی
                //نگه داشته می‌شوند که اثر انگشتشان تازه باشد (تکراری‌های داخل فایل هم حساب‌اند).
                val seen = HashSet<String>()
                for (existing in tableFacture!!.getAllFacture())
                    seen.add(BackupManager.fingerprint(existing))

                val fresh = ArrayList<FactureItem>()
                var skipped = 0
                for (facture in factures) {
                    if (seen.add(BackupManager.fingerprint(facture))) fresh.add(facture)
                    else skipped++
                }

                //Nothing is ever deleted or overwritten; fresh rows only get new auto ids.
                //هیچ‌چیز حذف یا بازنویسی نمی‌شود؛ ردیف‌های تازه فقط شناسهٔ خودکار تازه می‌گیرند.
                if (fresh.isNotEmpty()) tableFacture!!.insertFactures(fresh)

                fresh.size to skipped
            }

            v.ShowImportResult(imported, skippedCount)

        } catch (e: CancellationException) {
            //The sheet was closed mid-operation; let the coroutine die quietly instead of
            //reporting a failure that never happened.
            //ورقه وسط عملیات بسته شد؛ بگذار coroutine بی‌صدا تمام شود تا خطایی که رخ نداده گزارش نشود.
            throw e
        } catch (e: Exception) {
            v.ShowError(BackupError.WRITE_FAILED, -1)
        } finally {
            v.SetBusy(false)
        }

    }

    //Timestamp written in the file header: same Latin digits and en/IR locale as the app.
    //متنِ زمان در هدر فایل: همان ارقام لاتین و Locale("en","IR") بقیهٔ اپ.
    private fun fileTimestamp(): String =
        SimpleDateFormat("yyyy-MM-dd HH:mm", Locale("en", "IR")).format(Date())

    //Detaching an BottemSheet
    //جدا شدن از BottomSheet و آزاد کردن همهٔ نگه‌داشته‌شده‌ها
    override fun OnDetach() {

        View = null
        Views = null
        appContext = null
        tableFacture = null
        tableOperator = null

        //A pending operators dialog must not survive the sheet.
        //دیالوگ معلقِ اپراتورها نباید از ورقه بیشتر زنده بماند.
        pendingFactures = null
        pendingOperators = null

    }

}