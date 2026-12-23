package ir.lifeplus.gamenethelper.view

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.annotation.LayoutRes
import androidx.recyclerview.widget.RecyclerView

//A generic adapter for any task!
//It requires:
//A data list of type T
//The ID of the desired item layout
//A bind function that fills the layout view
//An OnClick function to perform an action when any part of the item is clicked
//An OnLongClick function to perform an action when the item is long‑clicked
//
//یک adapter عمومی برای همهٔ لیست‌ها!
//ورودی‌های لازم:
//لیست دادهٔ نوع T
//شناسهٔ layout مورد نظر برای هر ردیف
//تابع bind که layout را پر می‌کند
//تابع OnClick برای کلیک روی هر بخشی از ردیف
//تابع OnLongClick برای کلیک طولانی روی ردیف
class GenericAdapter<T>(private val data: List<T>, @LayoutRes private val layoutId: Int, private val bind: (View, T) -> Unit, private val onClick: ((T) -> Unit)? = null, private val onLongClick: ((T) -> Unit)? = null) : RecyclerView.Adapter<GenericAdapter<T>.ViewHolder>() {

    //ViewHolder simply inflates one row and delegates filling it to the bind lambda.
    //ViewHolder فقط یک ردیف را inflate می‌کند و پر کردنش را به lambda می‌سپارد.
    inner class ViewHolder(val view: View) : RecyclerView.ViewHolder(view) {

        fun bindItem(item: T) {

            bind(view, item)

            //Short clicks are optional: null listener means "this list has no row click".
            //کلیک کوتاختیاری است: listener خالی یعنی «این لیست کلیک ردیف ندارد».
            view.setOnClickListener {

                onClick?.invoke(item)

            }

            //Always returns true so the long click is consumed and does not bubble up.
            //همیشه true برمی‌گرداند تا کلیک طولانی مصرف شود و به بالا نرسد.
            view.setOnLongClickListener {

                onLongClick?.invoke(item)
                true

            }

        }

    }

    //Inflate layoutId once per row; the same layout is reused for every item.
    //برای هر ردیف یک بار layoutId ساخته می‌شود؛ همان layout برای همهٔ آیتم‌ها استفاده می‌شود.
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {

        val view = LayoutInflater.from(parent.context).inflate(layoutId, parent, false)
        return ViewHolder(view)

    }

    //Re-bind the row at "position" whenever it scrolls into view.
    //هر بار ردیف در موقعیت "position" دیده شود، دوباره bind می‌شود.
    override fun onBindViewHolder(holder: ViewHolder, position: Int) {

        holder.bindItem(data[position])

    }

    //The list is static: size never changes while the adapter is on screen.
    //لیست ثابت است: تا وقتی adapter نمایش داده می‌شود اندازه‌اش عوض نمی‌شود.
    override fun getItemCount() = data.size

}