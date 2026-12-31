package ir.lifeplus.gamenethelper.model

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.TypeConverter

//A table of players. Many of the details are not yet used but are being recorded so they can be utilized in the next version
//جدول بازیکنان. بخشی از جزئیات هنوز استفاده نمی‌شوند ولی ثبت می‌شوند تا در نسخهٔ بعدی به کار روند
@Entity("tablePlayer")
data class PlayerItem(
    //A unique ID that is sequentially assigned to players
    //شناسهٔ یکتا که به‌صورت ترتیبی به بازیکنان داده می‌شود
    @PrimaryKey(autoGenerate = true)
    val Id: Int?=null,
    //Full name of the player
    //نام کامل بازیکن
    val Name: String,
    //Player username (by default the player's phone number is used)
    //نام کاربری بازیکن (پیش‌فرض: شماره تلفن بازیکن)
    val Username: String?=null,
    //address of the player's profile picture
    //آدرس تصویر پروفایل بازیکن
    val ImageURL: String?=null,
    //National ID of the player
    //کد ملی بازیکن
    val CardId: Int?=null,
    //Mobile phone number of the player
    //شمارهٔ موبایل بازیکن — Long است؛ ورودی باید قبل از اینجا اعتبارسنجی شود
    val Phone: Long,
    //Player description or biography
    //توضیح یا بیوگرافی بازیکن
    val Sub: String?=null,
    //Friend IDs stored as a string (with a defined format for conversion to a list if needed)
    //شناسهٔ دوستان به‌صورت رشته (با قالب مشخص برای تبدیل به لیست در صورت نیاز)
    val Friends: String?=null,
    //Inviter ID of the player
    //شناسهٔ کسی که این بازیکن را دعوت کرده
    val Inviter: String?=null,
    //Permission to record entry and exit logs at centers
    //اجازهٔ ثبت لاگ ورود/خروج در مراکز
    val Log: Boolean = true,
    //Player wallet balance
    //موجودی کیف پول بازیکن
    val Cash: Int = 0,
    //Money the player spent at the center
    //مبلغی که بازیکن در مرکز خرج کرده
    //Long (not Int): this is a lifetime total per customer and wraps Int into a
    //negative balance after ~2.1 billion of payments. The column stays INTEGER,
    //so no migration is needed.
    //بلند (Long) نه Int: این مقدار جمعِ عمری هر مشتری است و بعد از حدود ۲.۱ میلیارد
    //پرداخت به منفی می‌چرخد. ستون INTEGER می‌ماند پس migration لازم نیست.
    val PayedPrice: Long = 0L,
    //Unknown!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!
    //نامشخص — کاربرد مشخصی ندارد، دست نخوره
    val TimePlay: String = "0",
    //Total time the player has spent playing at the center
    //کل ساعت بازی بازیکن در مرکز — رشتهٔ اعشاری مثل "0.5"؛ هرگز .toInt() مستقیم روش نگذار
    val PlayedTimeH: String = "0",
    //Number of achievements the player has earned
    //تعداد دستاوردی که بازیکن گرفته
    val NumberAchievments: Int = 1,
    //List of achievements the player has received
    //فهرست دستاوردهای بازیکن
    val Achievments: String?=null,
    //Number of times the player has attended the center
    //تعداد دفعات حضور بازیکن در مرکز
    val NumberOfAttendances: Int = 1,
    //Current attendance status of the player at the center
    //وضعیت حضور فعلی بازیکن در مرکز
    val Attendance: Boolean = false,
    //List of centers the player has visited, stored as a string (with a defined format for conversion to a list if needed)
    //فهرست مراکزی که بازیکن رفته، به‌صورت رشته (با قالب مشخص برای تبدیل به لیست)
    val Centers: String?=null)
//Password column for the player (required for account login) <= Next Version
//ستون رمز عبور بازیکن (برای ورود حساب) <= نسخهٔ بعدی

//Coming Soon . . . {
//به‌زودی . . . — این دو کلاس فعلاً جایی استفاده نمی‌شوند و فقط برای نسخهٔ بعدی کنار گذاشته شده‌اند
data class Center(
    val CenterName: String,
    val TimeSpent: String,
    val NumberReferrals: Int = 1,
    val CostSpent: Int
)
data class Achievment(
    val id: Int,
    val Name: String,
    val Rank: Int,
    val date: String,
)
//}

//A table of Factures. Rows are NEVER deleted anymore; the CreateDate index keeps date lookups fast as the table grows.
//جدول فاکتورها. دیگر هیچ ردیفی حذف نمی‌شود؛ ایندکس CreateDate باعث می‌شود جستجوی تاریخ با بزرگ شدن جدول هم سریع بماند.
@Entity("tableFacture", indices = [Index(value = ["CreateDate"])])
data class FactureItem(
    //A unique ID that is sequentially assigned to factures
    //شناسهٔ یکتای فاکتور، به‌صورت ترتیبی
    @PrimaryKey(autoGenerate = true)
    val id: Int?=null,
    //facture creation date
    //تاریخ ساخت فاکتور — قالب yyyy-MM-dd با Locale("en","IR")؛ باید با HomePresenter یکی باشد
    val CreateDate: String,
    //Operator involved in the facture
    //اپراتوری که این فاکتور مربوط به آن است (کلید داده: "بردگیم" یا "کنسول")
    val Operator: String,
    //Games played on the operator related to this facture
    //بازی‌هایی که روی این اپراتور انجام شده
    val GamesName: String?=null,
    //facture notes or description
    //یادداشت یا توضیح فاکتور
    val Sub: String?=null,
    //Cost and payable amount by the customer for this facture
    //مبلغ قابل پرداخت مشتری برای این فاکتور
    val Price: Int = 0,
    //Playtime on the operator related to this facture (in hours)
    //مدت بازی روی این اپراتور (به ساعت) — رشتهٔ اعشاری؛ .toDouble().toInt() بزن نه .toInt()
    val PlayedTimeH: String = "0",
    //Number of players who played on the operator related to this facture
    //تعداد بازیکنان این فاکتور
    val PlayerCount: Int = 1,
    //List of players who played on the operator related to this facture (stored as a String convertible to an ArrayList)
    //نام بازیکنان این فاکتور، جداشده با کاما. "" یعنی مشتری ناشناس؛ null یعنی اصلاً ثبت نشده.
    //همیشه با filter { it.isNotEmpty() } بخوانش چون Converters.toList("") برابر [""] برمی‌گرداند.
    val Players: String?=null,
    //Game start time of the player on the operator related to this facture
    //زمان شروع بازی (HH:mm)
    val StartTime: String,
    //facture stop time
    //زمان مکث فاکتور
    var PausedTime: String?=null,
    //Game end time of the players on the operator related to this facture
    //زمان پایان بازی
    val EndTime: String?=null,
    //Note written at the time of payment
    //یادداشتی که هنگام پرداخت نوشته می‌شود
    val Note: String?=null,
    //facture payment time
    //زمان پرداخت فاکتور
    val PayedTime :String?=null,
    //facture payment date
    //تاریخ پرداخت فاکتور
    val PayedDate :String?=null,
    //Money or credit paid so far for this facture
    //مبلغی که تا الان برای این فاکتور پرداخت شده؛ اگر >= Price باشد دوباره پرداخت نمی‌شود
    val PayedPrice: Int = 0,
    //facture payment status
    //وضعیت پرداخت فاکتور
    val Status: Boolean = false)

//A table of Operators. CountPlayer is a lifetime total (never reset); the display reads the last 7 days of factures instead.
//The TimePlayed column was removed (migration 24 -> 25): hours are summed from tableFacture on demand.
//جدول اپراتورها. CountPlayer جمعِ همیشگی است (هرگز صفر نمی‌شود)؛ نمایش به‌جای آن از ۷ روز اخیر فاکتورها می‌خواند.
//ستون TimePlayed حذف شد (مهاجرت ۲۴ → ۲۵)؛ ساعت‌ها در صورت نیاز از tableFacture جمع می‌شوند.
@Entity("tableOperator")
data class OperatorItem(
    //A unique ID that is sequentially assigned to operators
    //شناسهٔ یکتای اپراتور، به‌صورت ترتیبی
    @PrimaryKey(autoGenerate = true)
    val id: Int?=null,
    //Operator display name
    //نام نمایشی اپراتور (کلید اصلی منطقی برای جستجو)
    val Operator: String,
    //Operator type
    //نوع اپراتور — کلید داده: "بردگیم" یا "کنسول"؛ در when مقایسه می‌شود، ترجمه نشود
    val Model: String,
    //Lifetime number of players who played with this operator (only incremented by PayFacture, never reset)
    //جمع همیشگی بازیکنان این اپراتور (فقط PayFacture زیادش می‌کند، هرگز صفر نمی‌شود)
    val CountPlayer: Int?=0,
    //Cost in operators of type boardgame and billiard, calculated as (hourly rate * number of players)
    //هزینهٔ اپراتورهای بردگیم/بلیارد: (قیمت ساعتی × تعداد بازیکن)
    val CostByCountPlayer: Int?=null,
    //Cost in operators of type console and video game system, calculated based on the time a single controller or device is used
    //هزینهٔ کنسول با یک دسته
    val CostConsoleSingelController: Int?=null,
    //Cost in operators of type console and video game system, calculated based on the time two controllers or devices is used
    //هزینهٔ کنسول با دو دسته
    val CostConsoleTwoController: Int?=null,
    //Cost in operators of type console and video game system, calculated based on the time three controllers or devices is used
    //هزینهٔ کنسول با سه دسته
    val CostConsoleThreeController: Int?=null,
    //Cost in operators of type console and video game system, calculated based on the time four controllers or devices are used
    //هزینهٔ کنسول با چهار دسته
    val CostConsoleFourController: Int?=null)

//NOTE: the lastcleanup column was removed (migration 23 -> 24): weekly resets no longer exist.
//نکته: ستون lastcleanup حذف شد (مهاجرت ۲۳ → ۲۴): دیگر ریست هفتگی‌ای در کار نیست.

//A table of Statistics. Daily statistics are stored in this table, and currently there is no cleanup plan, which may cause memory leak!!
//جدول آمار. آمار روزانه اینجا ذخیره می‌شود و فعلاً برنامه‌ای برای پاک‌سازی ندارد؛ ممکن است رشد کند!
@Entity ("tableStatistic")
data class StatisticItem(
    //Unique date value that calculated that day's statistics
    //تاریخ یکتا (yyyy-MM-dd) که کلید اصلی ردیف آمار همان روز است
    @PrimaryKey
    val date: String,
    //Center revenue on this day
    //کل درآمد مرکز در این روز — در PayFacture از Price نوشته می‌شود (نه PayedPrice)
    //Long (not Int): 143 factures of 15,000,000 already reach 2.145 billion and the
    //next one wraps Int around into a negative "income". SQLite keeps 8-byte integers,
    //so only the Kotlin type changes; the column stays INTEGER and no migration is needed.
    //بلند (Long) نه Int: ۱۴۳ فاکتور ۱۵ میلیونی به ۲.۱۴۵ میلیارد می‌رسند و فاکتور بعدی
    //Int را دور می‌زند و «درآمد» منفی می‌شود. SQLite اعداد ۸ بایتی نگه می‌دارد، پس فقط
    //تایپ Kotlin عوض می‌شود؛ ستون INTEGER می‌ماند و migration لازم نیست.
    val Pricereceived: Long,
    //Center revenue from regular customers on this day
    //درآمد از مشتریان ثابت در این روز — فقط فاکتورهایی که Players خالی نیست
    val PriceWithPlayer: Long,
    //Center expenses on this day
    //هزینه‌های مرکز در این روز
    val PriceSpent: Long,
    //Number of players who visited the center on this day
    //تعداد بازیکنانی که در این روز به مرکز آمده‌اند
    val PlayerCount: Int,
    //NOTE: the TimePlayed column was removed (migration 24 -> 25): daily hours are summed from
    //tableFacture on demand (the weekly report already does this with SUM(CAST(PlayedTimeH AS REAL))).
    //نکته: ستون TimePlayed حذف شد (مهاجرت ۲۴ → ۲۵)؛ ساعت روز در صورت نیاز از tableFacture
    //جمع می‌شود (گزارش هفتگی همین‌طور با SUM(CAST(PlayedTimeH AS REAL)) انجام می‌دهد).
    //Number of invoices recorded on this day
    //تعداد فاکتورهای ثبت‌شده در این روز
    val FactureCount: Int,
    //Total played hours of sessions that ENDED on this day (added when a facture closes,
    //independent of payment). Needed by shift closing and shown in the day list.
    //جمع ساعت بازیِ نشست‌هایی که در این روز تمام شده‌اند (هنگام بستن فاکتور اضافه می‌شود،
    //مستقل از پرداخت). برای بستن شیفت لازم است و در فهرست روزها نمایش داده می‌شود.
    //DEFAULT 0 on the column + default 0.0 here: migration 25 -> 26 uses ADD COLUMN,
    //so rows written before the upgrade start at zero instead of NULL.
    //ستون DEFAULT 0 دارد و اینجا هم پیش‌فرض 0.0 است: مهاجرت ۲۵ → ۲۶ با ADD COLUMN انجام
    //می‌شود، پس ردیف‌های قدیمی به‌جای NULL از صفر شروع می‌شوند.
    @ColumnInfo(defaultValue = "0")
    val HoursPlayed: Double = 0.0,
    //Total value of factures CLOSED on this day, paid or not (added when a facture closes).
    //ClosedPrice - Pricereceived = money the center is still owed; the owner sees a
    //shortfall on the day it happens and watches it fill in as payments arrive.
    //جمع مبلغ فاکتورهایی که در این روز بسته شده‌اند، پرداخت‌شده یا نه (هنگام بستن اضافه
    //می‌شود). ClosedPrice منهای Pricereceived یعنی پولی که هنوز به مرکز نرسیده؛ صاحب
    //مجموعه کسری را در همان روز می‌بیند و با آمدن پرداخت‌ها پر می‌شود.
    //NOT decremented on payment (user decision 30 Dec 2026): it keeps meaning
    //"closed that day" so the day list can be summed without tracking payments back.
    //هنگام پرداخت کم نمی‌شود (تصمیم کاربر ۳۰ دسامبر ۲۰۲۶): همچنان معنای «بسته‌شده در آن
    //روز» را دارد تا فهرست روزها بدون ردگیریِ پرداخت‌ها قابل جمع زدن باشد.
    @ColumnInfo(defaultValue = "0")
    val ClosedPrice: Long = 0
)

//A table that closes one row per week (Saturday to Friday of the previous week) and never deletes anything.
//Inserted with REPLACE so re-running the report for the same week overwrites instead of duplicating.
//جدول گزارش هفتگی: هر هفته (شنبه تا جمعهٔ هفتهٔ قبل) یک ردیف ذخیره می‌شود و هیچ‌چیز پاک نمی‌شود.
//با REPLACE درج می‌شود تا اجرای دوبارهٔ گزارش همان هفته ردیف تکراری نسازد.
@Entity("tableWeekly")
data class WeeklyItem(
    //Saturday date (yyyy-MM-dd) that starts the week — primary key of the report row
    //تاریخ شنبه (yyyy-MM-dd) که هفته با آن شروع می‌شود — کلید اصلی ردیف گزارش
    @PrimaryKey
    val weekStart: String,
    //Friday date (yyyy-MM-dd) that ends the week
    //تاریخ جمعه (yyyy-MM-dd) که هفته با آن تمام می‌شود
    val weekEnd: String,
    //Total revenue of the week (sum of Price)
    //جمع درآمد هفته (مجموع Price)
    //Long: seven daily rows of Int-sized revenue would overflow the weekly sum too.
    //بلند (Long): جمع هفت ردیف روزانهٔ بزرگ هم سرریز می‌کرد.
    val TotalRevenue: Long = UNKNOWN,
    //Total expenses of the week (sum of daily PriceSpent; stays 0 until expense entry exists)
    //جمع مخارج هفته (مجموع PriceSpent روزانه؛ تا بخش هزینه ساخته نشود صفر می‌ماند)
    val TotalExpenses: Long = UNKNOWN,
    //Total number of factures in the week
    //جمع تعداد فاکتورهای هفته
    val FactureCount: Int = 0,
    //Total visitors of the week (sum of daily PlayerCount from tableStatistic — counts days with no data as 0)
    //جمع تعداد حضور مشتریان در هفته (مجموع PlayerCount روزانه از tableStatistic؛ روزِ بدون داده صفر حساب می‌شود)
    val VisitorCount: Int = 0,
    //Total hours played on ALL operators in the week
    //جمع ساعت بازی‌شده در همهٔ اپراتورها در این هفته
    val TotalHours: Double = 0.0,
    //Name of the most popular operator (the one with the most customers that week)
    //نام محبوب‌ترین اپراتور (بیشترین مشتری در این هفته)
    val PopularOperator: String?=null,
    //Number of customers who played with the popular operator that week
    //تعداد مشتریانی که در این هفته با محبوب‌ترین اپراتور بازی کردند
    val PopularOperatorPlayers: Int = 0,
    //Name of the operator where customers spent the most hours (the most comfortable one)
    //نام راحت‌ترین اپراتور (بیشترین ساعتی که مشتریان در آن گذراندند)
    val ComfortableOperator: String?=null,
    //Hours customers spent on the comfortable operator that week
    //میزان ساعتی که مشتریان در راحت‌ترین اپراتور گذراندند
    val ComfortableOperatorHours: Double = 0.0,
    //Date (yyyy-MM-dd) with the most factures in the week
    //تاریخ پرفاکتورترین روز هفته
    val BusiestDay: String?=null,
    //Date (yyyy-MM-dd) with the highest revenue in the week
    //تاریخ پردرآمدترین روز هفته
    val RichestDay: String?=null
) {
    companion object {
        //Sentinel for "revenue/expenses unknown": the daily-statistics rows of that week
        //are missing, which happens after a backup restore (the backup file holds only
        //tableFacture and tableOperator, never tableStatistic). Writing 0 would store a
        //fake "earning nothing" week next to real facture counts — an imbalance.
        //Long.MIN_VALUE is used instead of -1 because rows written before the Long fix
        //may already hold a negative (overflowed) sum, and -1 is a possible wrap result.
        //نگه‌بانِ «درآمد/مخارج نامعلوم»: ردیف‌های آمارروزانهٔ آن هفته وجود ندارند؛
        //این اتفاق بعد از بازیابی بکاپ می‌افتد (فایل بکاپ فقط tableFacture و
        //tableOperator را دارد، نه tableStatistic). نوشتن صفر یعنی ثبتِ دروغیِ هفتهٔ
        //«بی‌درآمد» کنار تعداد واقعی فاکتورها → ناترازی.
        //به‌جای ۱- از Long.MIN_VALUE استفاده شده چون ردیف‌های نوشته‌شده قبل از اصلاح
        //Long ممکن است منفی (سرریزشده) باشند و ۱- یکی از نتایج ممکنِ wrap است.
        const val UNKNOWN: Long = Long.MIN_VALUE
    }
}

//Query result (NOT a table): per-operator totals of a date range, used for the 7-day operator display
//و نتیجهٔ کوئری (نه جدول): جمع هر اپراتور در یک بازهٔ تاریخ، برای نمایش اپراتورهای ۷ روز اخیر
data class OperatorWeekStat(
    //Operator name (stored data key: "بردگیم" or "کنسول") — never translate
    //نام اپراتور (کلید ذخیره‌شده: «بردگیم» یا «کنسول») — ترجمه نشود
    val Operator: String,
    //Sum of PlayerCount (player-visits) for that operator in the range
    //مجموع PlayerCount (بازدید بازیکن) آن اپراتور در بازه
    val Players: Int,
    //Sum of played hours (PlayedTimeH cast to REAL) for that operator in the range
    //مجموع ساعت بازی (PlayedTimeH تبدیل‌شده به REAL) آن اپراتور در بازه
    val Hours: Double
)

//One slide of the intro onboarding pager (title + image).
//یک صفحهٔ اینترو (عنوان + تصویر).
data class IntroSlide(
    val title : String,
    val imageRes : Int
)


//A class that converts a formatted string to a list and can also convert a list back to a formatted string
//کلاس تبدیل رشتهٔ جداشده با کاما به لیست و برعکس — توسط Room برای ستون Players استفاده می‌شود.
//نکته: toList("") برابر [""] برمی‌گرداند، پس خواننده همیشه filter { it.isNotEmpty() } بزند.
class Converters {
    //List -> comma separated string for storage.
    //لیست → رشتهٔ جداشده با کاما برای ذخیره.
    @TypeConverter
    fun fromList(Players: List<Any>): String {
        return Players.joinToString(",")
    }

    //Comma separated string -> list. "" becomes [""], not an empty list (see the note above).
    //رشتهٔ جداشده با کاما → لیست. رشتهٔ "" می‌شود [""] نه لیست خالی (به نکتهٔ بالا مراجعه کن).
    @TypeConverter
    fun toList(Players: String): List<String> {
        return Players.split(",").map { it.toString() }
    }
}