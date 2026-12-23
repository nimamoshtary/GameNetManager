package ir.lifeplus.gamenethelper.model

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

//Room database definition: all entities of the app and the single entry point to get the instance.
//تعریف دیتابیس Room: همهٔ entityهای اپ و تنها نقطهٔ دسترسی برای گرفتن instance آن.
@Database(
    entities = [PlayerItem::class,FactureItem::class,OperatorItem::class,StatisticItem::class],
    version = 22,
    exportSchema = false)
//Converters maps Room unsupported types (e.g. List <-> String) to storable columns.
//Converters نوع‌های پشتیبانی‌نشدهٔ Room (مثل List <-> String) را به ستون قابل ذخیره تبدیل می‌کند.
@TypeConverters(Converters::class)
abstract class database :RoomDatabase(){

    //One DAO per table; every read/write of the app goes through these.
    //یک DAO برای هر جدول؛ همهٔ خواندن/نوشتن‌های اپ از این‌ها می‌گذرد.
    abstract val  FactureDao: FactureDao
    abstract val  PlayerDao: PlayerDao
    abstract val  OperatorDao: OperatorDao
    abstract val  StatisticDao: StatisticDao

    companion object{

        //Holds the one and only database instance. @Volatile makes the write visible to other threads.
        //نگهدارندهٔ تنها instance دیتابیس. @Volatile باعث می‌شود نوشتن برای بقیهٔ threadها دیده شود.
        @Volatile
        private var databasee: database? = null

        //Thread-safe accessor: builds the database on the first call and returns the cached one afterwards.
        //دسترسی امن از نظر thread: در اولین فراخوانی دیتابیس ساخته می‌شود و بعد همان نسخهٔ ذخیره‌شده برمی‌گردد.
        fun getdb(context: Context): database {

            synchronized(this){

                var instance= databasee
                if(instance==null){
                    //allowMainThreadQueries() intentionally removed: every DAO call is suspend now,
                    //so the main thread never blocks on SQLite.
                    //allowعمداً حذف شد: همهٔ DAOها حالا suspend هستند،
                    //پس main thread هیچ‌وقت پشت SQLite معطل نمی‌شود.
                    instance= Room.databaseBuilder(context.applicationContext,
                        database::class.java,"DB")
                        //Do not wipe existing user data if the schema version does not match.
                        //اگر نسخهٔ schema یکسان نبود، دیتای کاربر پاک نشود.
                        .fallbackToDestructiveMigration(false)
                        .build()
                    databasee = instance
                    }
                return instance!!

            }

        }

    }

}