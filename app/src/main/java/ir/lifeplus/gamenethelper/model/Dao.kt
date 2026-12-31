package ir.lifeplus.gamenethelper.model

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.RawQuery
import androidx.room.Update
import androidx.sqlite.db.SupportSQLiteQuery

//Shared CRUD operations for every table: the concrete DAOs below only extend this and add queries.
//عملیات مشترک CRUD برای همهٔ جدول‌ها؛ DAOهای پایین فقط از این ارث می‌برند و کوئری اضافه می‌کنند.
interface BaseDao<T> {

    //Insert data of type T in the child class so it can be added to its Dao or replaced if duplicate.
    //درج دادهٔ نوع T؛ اگر ردیف تکراری باشد REPLACE جایگزین می‌کند.
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(obj: T)
    //Insert data of type T in the child class where its PrimaryKey already exists in the database so the new information replaces the old.
    //به‌روزرسانی ردیفی که کلید اصلی‌اش از قبل در دیتابیس هست؛ مقدارهای جدید جایگزین قدیمی می‌شوند.
    @Update
    suspend fun update(obj: T)
    //Insert data of type T in the child class where its PrimaryKey already exists in the system so that information is deleted.
    //حذف ردیفی که کلید اصلی‌اش در دیتابیس موجود است.
    @Delete
    suspend fun delete(obj: T)

}

//Invoice table DAO.
//DAO جدول فاکتور.
@Dao
interface FactureDao : BaseDao<FactureItem> {

    //Retrieve and return the list of all facture
    //برگرداندن لیست همهٔ فاکتورها
    @Query("SELECT * FROM TableFacture ")
    suspend fun getAllFacture(): List<FactureItem>
    //Retrieve and return the facture with the given Id
    //برگرداندن فاکتور با شناسهٔ داده‌شده.
    //NULLABLE: Room may find nothing — callers must null-check (this is the duplicate-payment guard).
    //قابل NULL: ممکن است Room چیزی پیدا نکند — صداکننده باید null چک کند (همان محافظ پرداخت تکراری).
    @Query("SELECT * FROM TableFacture WHERE id = :Id")
    suspend fun getFactureById(Id:Int): FactureItem?
    //Retrieve and return the facture for the given dates.
    //برگرداندن فاکتورهای یک تاریخ مشخص (قالب تاریخ: yyyy-MM-dd).
    @Query("SELECT * FROM TABLEFACTURE WHERE CreateDate = :Date")
    suspend fun getFacturesByDate(Date:String) :List<FactureItem>

    //Retrieve all factures of a date range (used by the weekly report; the CreateDate index keeps this fast)
    //برگرداندن همهٔ فاکتورهای یک بازهٔ تاریخ (برای گزارش هفتگی؛ ایندکس CreateDate این را سریع نگه می‌دارد)
    @Query("SELECT * FROM TABLEFACTURE WHERE CreateDate BETWEEN :fromDate AND :toDate ORDER BY CreateDate")
    suspend fun getFacturesBetween(fromDate: String, toDate: String): List<FactureItem>

    //Per-operator totals of a date range: player-visits and exact played hours (PlayedTimeH is a decimal string)
    //جمع هر اپراتور در یک بازهٔ تاریخ: بازدید بازیکن و ساعت دقیق بازی (PlayedTimeH رشتهٔ اعشاری است)
    @Query("SELECT Operator, SUM(PlayerCount) AS Players, SUM(CAST(PlayedTimeH AS REAL)) AS Hours FROM TABLEFACTURE WHERE CreateDate BETWEEN :fromDate AND :toDate GROUP BY Operator ORDER BY Players DESC, Hours DESC")
    suspend fun getOperatorStatsBetween(fromDate: String, toDate: String): List<OperatorWeekStat>

    //NOTE: the old DELETE (reset) query was removed on purpose — factures are never deleted anymore.
    //نکته: کوئری DELETE قبلی (reset) عمداً حذف شد — فاکتورها دیگر هرگز پاک نمی‌شوند.

    //Insert a batch of factures imported from a backup. Plain insert (never REPLACE):
    //duplicates are filtered by content fingerprint before this is called, and every row
    //gets a fresh auto id, so nothing already in the DB can be overwritten.
    //درج دسته‌ای فاکتورهای بازیابی‌شده از بکاپ. درج ساده (هرگز REPLACE): تکراری‌ها قبل از
    //این صدا با اثر انگشت محتوایی فیلتر شده‌اند و هر ردیف شناسهٔ خودکار تازه می‌گیرد،
    //پس هیچ‌چیزی که از قبل در دیتابیس هست بازنویسی نمی‌شود.
    @Insert
    suspend fun insertFactures(factures: List<FactureItem>)

    //Number of factures that are still open: the game has not ended yet (EndTime is null)
    //OR it has not been paid yet (Status is false AND the money is short). While this is
    //above zero, BOTH cards of the backup sheet (export and import) stay locked.
    //Status alone is not enough: rows saved before the Status fix all carry Status = 0
    //even when fully paid, so Price vs PayedPrice decides about those.
    //تعداد فاکتورهای باز: بازی هنوز تمام نشده (EndTime خالی) یا هنوز پرداخت نشده
    //(Status نادرست و پول کم است). تا این عدد غیر از صفر باشد، هر دو کارت ورقهٔ بکاپ
    //(خروجی و بازیابی) قفل می‌مانند.
    //فقط Status کافی نیست: ردیف‌های قبل از اصلاح Status همه Status = 0 دارند حتی وقتی
    //کاملاً پرداخت شده‌اند؛ پس مقایسهٔ Price با PayedPrice دربارهٔ آن‌ها تصمیم می‌گیرد.
    @Query("SELECT COUNT(*) FROM TableFacture WHERE EndTime IS NULL OR (Status = 0 AND PayedPrice < Price)")
    suspend fun countOpenFactures(): Int

}

//Player table DAO.
//DAO جدول بازیکن.
@Dao
interface PlayerDao : BaseDao<PlayerItem> {

    //Retrieve and return the list of all players
    //برگرداندن لیست همهٔ بازیکنان
    @Query("SELECT * from TablePlayer")
    suspend fun getAllPlayer(): List<PlayerItem>
    //Retrieve and return the list of all player names.
    //برگرداندن فقط نام همهٔ بازیکنان (برای auto-complete دیالوگ فاکتور).
    @Query("SELECT NAME FROM TablePlayer")
    suspend fun getTitlePlayer(): List<String>
    //Retrieve and return the player information for the given name.
    //برگرداندن اطلاعات بازیکن با نام داده‌شده.
    //NULLABLE: no player with that name -> null, so presenters must null-check.
    //قابل NULL: اگر بازیکنی با آن نام نباشد null برمی‌گردد و پرزنتر باید چک کند.
    @Query("SELECT * FROM TablePlayer WHERE Name = :name")
    suspend fun getPlayerByName(name:String): PlayerItem?

}

//Operator table DAO.
//DAO جدول اپراتور.
@Dao
interface OperatorDao : BaseDao<OperatorItem> {

    //Retrieve and return the list of all operators
    //برگرداندن لیست همهٔ اپراتورها
    @Query("SELECT * from tableOperator")
    suspend fun getAllOperator(): List<OperatorItem>
    //Retrieve and return a list of column data you entered (X), sorted by the column you specified (X).
    //برگرداندن مقادیر ستون داده‌شده، مرتب‌شده بر اساس ستون انتخابی — پیاده‌سازی توسط Repository.
    @RawQuery
    suspend fun getXSortByX(query: SupportSQLiteQuery) :List<String>
    //Retrieve and return the operator information for the given name
    //برگرداندن اطلاعات اپراتور با نام داده‌شده.
    //NULLABLE: no operator with that name -> null (callers null-check before using price/colour).
    //قابل NULL: اگر اپراتوری با آن نام نباشد null (قبل از خواندن قیمت/رنگ باید چک شود).
    @Query("SELECT * FROM tableOperator WHERE Operator = :name")
    suspend fun getOperatorByName(name:String): OperatorItem?

}

//Daily statistics table DAO (one row per date).
//DAO جدول آمار روزانه (یک ردیف برای هر تاریخ).
@Dao
interface StatisticDao : BaseDao<StatisticItem> {

    //Retrieve and return the list of all statistics
    //برگرداندن لیست همهٔ ردیف‌های آمار
    @Query("SELECT * FROM tableStatistic")
    suspend fun getAllStatistic() :List<StatisticItem>
    //Retrieve and return the date statistics you entered
    //برگرداندن آمار یک تاریخ مشخص؛ NULLABLE اگر آن روز ثبت نشده باشد
    // (HomePresenter hands the view an in-memory zero row when it is missing; it does NOT write).
    //اگر آن روز ثبت نشده باشد null برمی‌گردد (HomePresenter یک ردیفِ صفرِ در حافظه به نما
    //می‌دهد؛ در دیتابیس چیزی نمی‌نویسد).
    @Query("SELECT * FROM tableStatistic WHERE date = :statisticsDate")
    suspend fun getStatisticByDate( statisticsDate:String) :StatisticItem?

    //Create a day's zero row ONLY when it is still missing. IGNORE (not REPLACE) means a
    //row that another writer just created — e.g. PayFacture inside its transaction — is
    //never overwritten with zeros. REPLACE used to silently wipe a freshly paid day.
    //ساختِ ردیفِ صفرِ یک روز فقط وقتی که هنوز وجود ندارد. IGNORE (نه REPLACE) یعنی
    //ردیفی که نویسندهٔ دیگری تازه ساخته — مثلاً PayFacture داخل تراکنشش — هرگز با صفر
    //جایگزین نمی‌شود. قبلاً REPLACE بی‌صدا روزِ تازه‌پرداخت‌شده را پاک می‌کرد.
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(obj: StatisticItem)

    //--- Atomic increments: ONE statement each, no read-modify-write ---
    //A payment reads the row, adds to it and writes the WHOLE row back; if a facture is
    //closed between that read and that write, the close (hours/closed amount) would be
    //erased, and vice versa. `SET col = col + ?` lets SQLite serialise the additions so
    //neither side can lose the other's numbers.
    //--- افزایش‌های اتمیک: هر کدام یک دستور، بدون خواندن-تغییر-نوشتن ---
    //پرداخت ردیف را می‌خواند، به‌ آن اضافه می‌کند و کل ردیف را برمی‌گرداند؛ اگر وسطِ این
    //خواندن و نوشتن فاکتوری بسته شود، ساعت/مبلغِ بسته‌شده پاک می‌شود، و بالعکس.
    //«SET col = col + ?» به SQLite اجازه می‌دهد اضافه‌ها را پشت سر هم اجرا کند تا هیچ‌کدام
    //اعدادِ دیگری را از دست ندهد.

    //Played hours of sessions closed on that date.
    //ساعت بازیِ نشست‌هایی که در آن تاریخ بسته شده‌اند.
    @Query("UPDATE tableStatistic SET HoursPlayed = HoursPlayed + :hours WHERE date = :date")
    suspend fun addHours(date: String, hours: Double)

    //Value of factures closed on that date (NOT reduced when they are later paid).
    //مبلغ فاکتورهایی که در آن تاریخ بسته شده‌اند (هنگام پرداختِ بعدی کم نمی‌شود).
    @Query("UPDATE tableStatistic SET ClosedPrice = ClosedPrice + :amount WHERE date = :date")
    suspend fun addClosedPrice(date: String, amount: Long)

    //All four payment counters of one day in a single statement (revenue, regular-customer
    //revenue, visitors, invoices) — the row must already exist (call insertIgnore first).
    //هر چهار شمارندهٔ پرداختِ یک روز در یک دستور واحد (درآمد، درآمد مشتریان ثابت،
    //بازدید، فاکتور) — ردیف باید از قبل وجود داشته باشد (اول insertIgnore صدا زده شود).
    @Query(
        "UPDATE tableStatistic SET " +
            "Pricereceived = Pricereceived + :received, " +
            "PriceWithPlayer = PriceWithPlayer + :withPlayer, " +
            "PlayerCount = PlayerCount + :visitors, " +
            "FactureCount = FactureCount + 1 " +
            "WHERE date = :date"
    )
    suspend fun addPayment(date: String, received: Long, withPlayer: Long, visitors: Int)

    //All daily statistics of a date range (used by the weekly report; at most one row per day)
    //همهٔ آمار روزانهٔ یک بازهٔ تاریخ (برای گزارش هفتگی؛ حداکثر یک ردیف برای هر روز)
    @Query("SELECT * FROM tableStatistic WHERE date BETWEEN :fromDate AND :toDate ORDER BY date")
    suspend fun getStatisticsBetween(fromDate: String, toDate: String): List<StatisticItem>

}

//Weekly report table DAO (one row per closed week, keyed by its Saturday date).
//DAO جدول گزارش هفتگی (یک ردیف برای هر هفتهٔ بسته‌شده، با کلید تاریخ شنبه).
@Dao
interface WeeklyDao : BaseDao<WeeklyItem> {

    //Return the report of a week (keyed by its Saturday date) or null when that week is not closed yet
    //برگرداندن گزارش یک هفته (با کلید تاریخ شنبهٔ آن)؛ اگر آن هفته هنوز بسته نشده باشد null برمی‌گردد
    @Query("SELECT * FROM tableWeekly WHERE weekStart = :weekStart")
    suspend fun getWeekByStart(weekStart: String): WeeklyItem?

}
