package ir.lifeplus.gamenethelper.model

import androidx.room.Entity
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
    val PayedPrice: Int = 0,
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

//A table of Factures. Data in this table is deleted every week after statistics are recorded in the statistics table
//جدول فاکتورها. هر هفته بعد از ثبت آمار در جدول آمار، داده‌های این جدول پاک می‌شوند
@Entity("tableFacture")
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

//A table of Operators. Operator stats reset weekly after report submission
//جدول اپراتورها. آمار اپراتور هر هفته بعد از ارسال گزارش صفر می‌شود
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
    //Number of players who played with this operator this week
    //تعداد بازیکنان این اپراتور در هفتهٔ جاری
    val CountPlayer: Int?=0,
    //Hours played with the operator this week
    //ساعت بازی با این اپراتور در هفتهٔ جاری
    val TimePlayed: Int?=0,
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
    val CostConsoleFourController: Int?=null,
    //Date of last statistics reset for this operator.
    //تاریخ آخرین صفر شدن آمار این اپراتور (برای جلوگیری از صفر شدن دوباره در همان هفته)
    val lastcleanup: String?=null)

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
    val Pricereceived: Int,
    //Center revenue from regular customers on this day
    //درآمد از مشتریان ثابت در این روز — فقط فاکتورهایی که Players خالی نیست
    val PriceWithPlayer: Int,
    //Center expenses on this day
    //هزینه‌های مرکز در این روز
    val PriceSpent: Int,
    //Number of players who visited the center on this day
    //تعداد بازیکنانی که در این روز به مرکز آمده‌اند
    val PlayerCount: Int,
    //Total time all players spent in the center playing
    //مجموع ساعت بازی همهٔ بازیکنان در این روز
    val TimePlayed: Int,
    //Number of invoices recorded on this day
    //تعداد فاکتورهای ثبت‌شده در این روز
    val FactureCount: Int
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