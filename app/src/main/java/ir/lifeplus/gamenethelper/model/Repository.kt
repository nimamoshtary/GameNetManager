package ir.lifeplus.gamenethelper.model

import androidx.sqlite.db.SimpleSQLiteQuery

//Tiny repository that builds an operator query at runtime: the column list and the ORDER BY
//column are passed in as strings, so one DAO method can serve every sorting option in the UI.
//ریپازیتوری کوچک که کوئری اپراتور را در زمان اجرا می‌سازد: ستون‌ها و ستون مرتب‌سازی به‌صورت رشته
//داده می‌شوند، پس یک متد DAO برای همهٔ گزینه‌های مرتب‌سازی UI کافی است.
class Repository(private val dao: OperatorDao) {

    //Returns the values of "column" from TableOperator, optionally sorted DESC by "orderBy".
    //null / empty orderBy means "no sorting, natural order".
    //مقدارهای "column" را از TableOperator برمی‌گرداند؛ در صورت وجود، به‌صورت DESC بر اساس "orderBy" مرتب می‌شود.
    //orderBy خالی یعنی بدون مرتب‌سازی، ترتیب طبیعی جدول.
    suspend fun getXSortByX(column:String,orderBy:String?):List<Any> {

        val query = if( orderBy.isNullOrEmpty() ){

            SimpleSQLiteQuery("SELECT $column FROM TableOperator")

        }else{

            SimpleSQLiteQuery("SELECT $column FROM TableOperator ORDER BY $orderBy DESC")

        }

        //Single DAO entry point shared by all sort options.
        //نقطهٔ دسترسی واحد DAO که همهٔ گزینه‌های مرتب‌سازی از آن استفاده می‌کنند.
        return dao.getXSortByX(query)

    }

}