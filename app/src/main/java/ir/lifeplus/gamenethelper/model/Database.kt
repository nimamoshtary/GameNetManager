package ir.lifeplus.gamenethelper.model

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.room.migration.Migration

//Room database definition: all entities of the app and the single entry point to get the instance
//تعریف دیتابیس Room: همهٔ entityهای اپ و تنها نقطهٔ دسترسی برای گرفتن instance آن
@Database(
    entities = [PlayerItem::class,FactureItem::class,OperatorItem::class,StatisticItem::class,WeeklyItem::class],
    version = 26,
    exportSchema = false)
//Converters maps Room unsupported types (e.g. List <-> String) to storable columns
//Converters نوع‌های پشتیبانی‌نشدهٔ Room (مثل List <-> String) را به ستون قابل ذخیره تبدیل می‌کند
@TypeConverters(Converters::class)
abstract class database :RoomDatabase(){

    //One DAO per table; every read/write of the app goes through these
    //یک DAO برای هر جدول؛ همهٔ خواندن/نوشتن‌های اپ از این‌ها می‌گذرد
    abstract val  FactureDao: FactureDao
    abstract val  PlayerDao: PlayerDao
    abstract val  OperatorDao: OperatorDao
    abstract val  StatisticDao: StatisticDao
    abstract val  WeeklyDao: WeeklyDao

    companion object{

        //Migration 22 -> 23: adds the CreateDate index (keeps date lookups fast now that factures are never deleted)
        //and the weekly report table. ONLY creates things — never DROP/DELETE, so existing user data stays intact.
        //مهاجرت ۲۲ → ۲۳: ایندکس CreateDate (تا جستجوی تاریخ با حذف نشدن فاکتورها سریع بماند)
        //و جدول گزارش هفتگی را می‌سازد. فقط CREATE اجرا می‌کند — هیچ DROP/DELETE ای در کار نیست
        //تا دیتای قبلی کاربرها دست‌نخورده بماند.
        //IMPORTANT: index name and column types must match the @Entity definitions exactly or Room throws
        //نکتهٔ مهم: نام ایندکس و نوع ستون‌ها باید دقیقاً با @Entityها یکی باشند وگرنه Room خطا می‌دهد
        val MIGRATION_22_23 = object : Migration(22, 23) {
            override fun migrate(db: SupportSQLiteDatabase) {
                //Index on the facture date — the table only ever grows from now on
                //ایندکس تاریخ فاکتور — از این به بعد این جدول فقط رشد می‌کند
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_tableFacture_CreateDate` ON `tableFacture` (`CreateDate`)")
                //Weekly report table: one row per closed Saturday-to-Friday week
                //جدول گزارش هفتگی: یک ردیف برای هر هفتهٔ بسته‌شدهٔ شنبه تا جمعه
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `tableWeekly` (" +
                        "`weekStart` TEXT NOT NULL, " +
                        "`weekEnd` TEXT NOT NULL, " +
                        "`TotalRevenue` INTEGER NOT NULL, " +
                        "`TotalExpenses` INTEGER NOT NULL, " +
                        "`FactureCount` INTEGER NOT NULL, " +
                        "`VisitorCount` INTEGER NOT NULL, " +
                        "`TotalHours` REAL NOT NULL, " +
                        "`PopularOperator` TEXT, " +
                        "`PopularOperatorPlayers` INTEGER NOT NULL, " +
                        "`ComfortableOperator` TEXT, " +
                        "`ComfortableOperatorHours` REAL NOT NULL, " +
                        "`BusiestDay` TEXT, " +
                        "`RichestDay` TEXT, " +
                        "PRIMARY KEY(`weekStart`))"
                )
            }
        }

        //Migration 23 -> 24: drops the unused lastcleanup column from tableOperator.
        //SQLite only supports ALTER TABLE ... DROP COLUMN from 3.35 (Android 13+), and minSdk is 23,
        //so the table is rebuilt the safe way: create new -> copy rows -> drop old -> rename.
        //NO data is lost: every row and every other column is copied over.
        //مهاجرت ۲۳ → ۲۴: حذف ستون بلااستفادهٔ lastcleanup از tableOperator.
        //SQLite فقط از نسخهٔ 3.35 (اندروید ۱۳ به بعد) ALTER TABLE ... DROP COLUMN دارد و minSdk برابر ۲۳ است،
        //پس جدول به‌صورت امن بازسازی می‌شود: ساخت جدید → کپی ردیف‌ها → حذف قدیمی → تغییر نام.
        //هیچ داده‌ای از بین نمی‌رود: همهٔ ردیف‌ها و همهٔ ستون‌های دیگر کپی می‌شوند.
        val MIGRATION_23_24 = object : Migration(23, 24) {
            override fun migrate(db: SupportSQLiteDatabase) {
                //Leftover from a previously interrupted run must not poison the rebuild
                //باقی‌ماندهٔ اجرای ناتمام قبلی نباید بازسازی را خراب کند
                db.execSQL("DROP TABLE IF EXISTS `tableOperator_new`")
                //Same schema as the entity, WITHOUT lastcleanup (column types must match Room exactly)
                //همان schema مربوط به entity، بدون lastcleanup (نوع ستون‌ها باید دقیقاً با Room یکی باشد)
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `tableOperator_new` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT, " +
                        "`Operator` TEXT NOT NULL, " +
                        "`Model` TEXT NOT NULL, " +
                        "`CountPlayer` INTEGER, " +
                        "`TimePlayed` INTEGER, " +
                        "`CostByCountPlayer` INTEGER, " +
                        "`CostConsoleSingelController` INTEGER, " +
                        "`CostConsoleTwoController` INTEGER, " +
                        "`CostConsoleThreeController` INTEGER, " +
                        "`CostConsoleFourController` INTEGER)"
                )
                //Copy every row and every kept column across
                //کپی همهٔ ردیف‌ها و همهٔ ستون‌های نگه‌داشته‌شده
                db.execSQL(
                    "INSERT INTO `tableOperator_new` " +
                        "(`id`,`Operator`,`Model`,`CountPlayer`,`TimePlayed`,`CostByCountPlayer`," +
                        "`CostConsoleSingelController`,`CostConsoleTwoController`,`CostConsoleThreeController`,`CostConsoleFourController`) " +
                        "SELECT `id`,`Operator`,`Model`,`CountPlayer`,`TimePlayed`,`CostByCountPlayer`," +
                        "`CostConsoleSingelController`,`CostConsoleTwoController`,`CostConsoleThreeController`,`CostConsoleFourController` " +
                        "FROM `tableOperator`"
                )
                db.execSQL("DROP TABLE `tableOperator`")
                db.execSQL("ALTER TABLE `tableOperator_new` RENAME TO `tableOperator`")
            }
        }

        //Migration 24 -> 25: removes the unused TimePlayed column from tableStatistic and tableOperator.
        //Same safe rebuild pattern as 23 -> 24 (SQLite < 3.35 has no DROP COLUMN): create new -> copy rows
        //(dropping only the TimePlayed column) -> drop old -> rename. Every other column is preserved.
        //مهاجرت ۲۴ → ۲۵: حذف ستون بلااستفادهٔ TimePlayed از tableStatistic و tableOperator.
        //همان الگوی امنِ بازسازیِ ۲۳ → ۲۴ (SQLite نسخهٔ کمتر از 3.35 DROP COLUMN ندارد): ساخت جدید → کپی ردیف‌ها
        //(فقط ستون TimePlayed جا می‌افتد) → حذف قدیمی → تغییر نام. همهٔ ستون‌های دیگر حفظ می‌شوند.
        val MIGRATION_24_25 = object : Migration(24, 25) {
            override fun migrate(db: SupportSQLiteDatabase) {

                //--- tableStatistic ---
                //Leftover from a previously interrupted run must not poison the rebuild
                //باقی‌ماندهٔ اجرای ناتمام قبلی نباید بازسازی را خراب کند
                db.execSQL("DROP TABLE IF EXISTS `tableStatistic_new`")
                //Same schema as the entity, WITHOUT TimePlayed (column types must match Room exactly)
                //همان schema مربوط به entity، بدون TimePlayed (نوع ستون‌ها باید دقیقاً با Room یکی باشد)
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `tableStatistic_new` (" +
                        "`date` TEXT NOT NULL, " +
                        "`Pricereceived` INTEGER NOT NULL, " +
                        "`PriceWithPlayer` INTEGER NOT NULL, " +
                        "`PriceSpent` INTEGER NOT NULL, " +
                        "`PlayerCount` INTEGER NOT NULL, " +
                        "`FactureCount` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`date`))"
                )
                db.execSQL(
                    "INSERT INTO `tableStatistic_new` " +
                        "(`date`,`Pricereceived`,`PriceWithPlayer`,`PriceSpent`,`PlayerCount`,`FactureCount`) " +
                        "SELECT `date`,`Pricereceived`,`PriceWithPlayer`,`PriceSpent`,`PlayerCount`,`FactureCount` " +
                        "FROM `tableStatistic`"
                )
                db.execSQL("DROP TABLE `tableStatistic`")
                db.execSQL("ALTER TABLE `tableStatistic_new` RENAME TO `tableStatistic`")

                //--- tableOperator ---
                db.execSQL("DROP TABLE IF EXISTS `tableOperator_new`")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `tableOperator_new` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT, " +
                        "`Operator` TEXT NOT NULL, " +
                        "`Model` TEXT NOT NULL, " +
                        "`CountPlayer` INTEGER, " +
                        "`CostByCountPlayer` INTEGER, " +
                        "`CostConsoleSingelController` INTEGER, " +
                        "`CostConsoleTwoController` INTEGER, " +
                        "`CostConsoleThreeController` INTEGER, " +
                        "`CostConsoleFourController` INTEGER)"
                )
                db.execSQL(
                    "INSERT INTO `tableOperator_new` " +
                        "(`id`,`Operator`,`Model`,`CountPlayer`,`CostByCountPlayer`," +
                        "`CostConsoleSingelController`,`CostConsoleTwoController`,`CostConsoleThreeController`,`CostConsoleFourController`) " +
                        "SELECT `id`,`Operator`,`Model`,`CountPlayer`,`CostByCountPlayer`," +
                        "`CostConsoleSingelController`,`CostConsoleTwoController`,`CostConsoleThreeController`,`CostConsoleFourController` " +
                        "FROM `tableOperator`"
                )
                db.execSQL("DROP TABLE `tableOperator`")
                db.execSQL("ALTER TABLE `tableOperator_new` RENAME TO `tableOperator`")

            }
        }

        //Migration 25 -> 26: adds the two daily-statistics columns written when a facture
        //closes (played hours + closed amount). ADD COLUMN is safe on minSdk 23 — unlike
        //DROP COLUMN, which needs SQLite 3.35 / Android 13 — so no table rebuild is needed
        //and every existing row keeps its numbers with a zero in the new columns.
        //مهاجرت ۲۵ → ۲۶: افزودن دو ستون آمار روزانه که هنگام بستن فاکتور نوشته می‌شوند
        //(ساعت بازی + مبلغ بسته‌شده). ADD COLUMN روی minSdk 23 امن است — برخلاف DROP
        //COLUMN که SQLite 3.35 / اندروید ۱۳ می‌خواهد — پس بازسازی جدول لازم نیست و همهٔ
        //ردیف‌های موجود اعدادشان حفظ می‌شود و در ستون‌های جدید صفر می‌گیرند.
        val MIGRATION_25_26 = object : Migration(25, 26) {
            override fun migrate(db: SupportSQLiteDatabase) {
                //DEFAULT 0 must be written explicitly: SQLite refuses NOT NULL ADD COLUMN
                //without a default, and Room's schema check compares this default with
                //@ColumnInfo(defaultValue = "0") on the entity.
                //DEFAULT 0 باید صریح نوشته شود: SQLite افزودن ستونِ NOT NULL بدون پیش‌فرض
                //را رد می‌کند و چکِ schema روم همین default را با @ColumnInfo(defaultValue = "0")
                //در entity مقایسه می‌کند.
                db.execSQL("ALTER TABLE `tableStatistic` ADD COLUMN `HoursPlayed` REAL NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `tableStatistic` ADD COLUMN `ClosedPrice` INTEGER NOT NULL DEFAULT 0")
            }
        }

        //Holds the one and only database instance. @Volatile makes the write visible to other threads
        //نگهدارندهٔ تنها instance دیتابیس. @Volatile باعث می‌شود نوشتن برای بقیهٔ threadها دیده شود
        @Volatile
        private var databasee: database? = null

        //Thread-safe accessor: builds the database on the first call and returns the cached one afterwards
        //دسترسی امن از نظر thread: در اولین فراخوانی دیتابیس ساخته می‌شود و بعد همان نسخهٔ ذخیره‌شده برمی‌گردد
        fun getdb(context: Context): database {

            synchronized(this){

                var instance= databasee
                if(instance==null){
                    //allowMainThreadQueries() intentionally removed: every DAO call is suspend now
                    //so the main thread never blocks on SQLite
                    //allowعمداً حذف شد: همهٔ DAOها حالا suspend هستند
                    //پس main thread هیچ‌وقت پشت SQLite معطل نمی‌شود
                    instance= Room.databaseBuilder(context.applicationContext,
                        database::class.java,"DB")
                        //Run hand-written migrations on version upgrade so existing user data survives
                        //اجرای migration دستی هنگام ارتقای نسخه تا دیتای موجود کاربر حفظ شود
                        .addMigrations(MIGRATION_22_23, MIGRATION_23_24, MIGRATION_24_25, MIGRATION_25_26)
                        //Do not wipe existing user data if the schema version does not match
                        //اگر نسخهٔ schema یکسان نبود، دیتای کاربر پاک نشود
                        .fallbackToDestructiveMigration(false)
                        .build()
                    databasee = instance
                    }
                return instance!!

            }

        }

    }

}