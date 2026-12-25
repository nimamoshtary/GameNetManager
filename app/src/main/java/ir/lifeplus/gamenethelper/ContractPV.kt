package ir.lifeplus.gamenethelper

import android.widget.TextView
import androidx.fragment.app.Fragment
import com.github.mikephil.charting.data.PieData
import ir.lifeplus.gamenethelper.databinding.DialogFactureBinding
import ir.lifeplus.gamenethelper.model.FactureItem
import ir.lifeplus.gamenethelper.model.OperatorItem
import ir.lifeplus.gamenethelper.model.PlayerItem
import ir.lifeplus.gamenethelper.model.StatisticItem
import ir.lifeplus.gamenethelper.view.HomeFragment
import ir.lifeplus.gamenethelper.view.bottomsheet.PayModel

//MVP contract of the whole app: one interface per Presenter and one per View.
//Every screen (Fragment) implements a *View interface; its logic lives in a Presenter class
//in presenter/Presenter.kt. Neither side touches the other directly, only through these types.
//قرارداد MVP کل اپ: یک interface برای هر Presenter و یکی برای هر View.
//هر صفحه (Fragment) یک interface از نوع *View را پیاده‌سازی می‌کند و منطقش در کلاس‌های
//presenter/Presenter.kt است؛ هیچ‌کدام مستقیم به هم دست نمی‌زنند، فقط از این types.
interface ContractPV {

    //Base presenter lifecycle: attach a view on start, detach on destroy.
    //چرخهٔ حیات پرزنتر پایه: در شروع View وصل می‌شود، در destroy جدا می‌شود.
    interface Presenter{
        fun OnAtttach(view: View)
        fun OnDetach()
    }

    //Presenter of the player list screen (add / load players).
    //پرزنتر صفحهٔ لیست بازیکنان (افزودن/خواندن بازیکنان).
    //suspend: every method that touches Room must be called from a coroutine.
    //suspend: هر متدی که به Room دست می‌زند باید از داخل coroutine صدا زده شود.
    interface PlayerPresenter{
        suspend fun OnAtttach(view: PlayerView, views:android.view.View)
        fun OnDetach()
        suspend fun AddPlayer(item:PlayerItem)
    }

    //Presenter of the invoice (facture) screen: the biggest one in the app.
    //پرزنتر صفحهٔ فاکتور: بزرگ‌ترین پرزنتر اپ.
    interface FacturePresenter{

        suspend fun OnAtttach(view: FactureView, views:android.view.View)

        //Add an existing player to the current invoice's player list (by name lookup).
        //افزودن بازیکن موجود به لیست بازیکنان فاکتور فعلی (جستجو بر اساس نام).
        suspend fun AddPlayerToList(playerName: String, viewd: DialogFactureBinding)

        //Create a new invoice row from the dialog fields and switch the UI to "running".
        //ساخت ردیف فاکتور تازه از فیلدهای دیالوگ و تغییر UI به حالت «در حال اجرا».
        suspend fun AddNewFacture(viewd: DialogFactureBinding)

        //Drop the temporary player list of the dialog (no DB write).
        //پاک کردن لیست موقت بازیکنان دیالوگ (بدون نوشتن در دیتابیس).
        fun ClearPlayersList()

        //Stop a running invoice and compute its final cost.
        //توقف فاکتور در حال اجرا و محاسبهٔ هزینهٔ نهایی.
        suspend fun FinishTime(item:FactureItem)

        //Pause a running invoice (time keeps counting? see implementation).
        //مکث فاکتور در حال اجرا (جزئیات در پیاده‌سازی).
        suspend fun StartPauseFacture(item: FactureItem)

        //Resume a paused invoice.
        //ادامهٔ فاکتور متوقف‌شده.
        suspend fun ReplayPausedFacture(item: FactureItem)

        fun OnDetach()

        //Names of all players, used to fill the dialog's auto-complete.
        //نام همهٔ بازیکنان، برای پر کردن تکمیل خودکار دیالوگ.
        suspend fun GetPlayerName():List<String>

        //Names of all operators, used to fill the dialog's operator spinner.
        //نام همهٔ اپراتورها، برای پر کردن spinner اپراتور دیالوگ.
        suspend fun GetOperatorsName() :List<String>

        //Cached colour of an operator (no DB hit on every row bind).
        //رنگ ذخیره‌شدهٔ یک اپراتور (بدن زدن دیتابیس در هر bind ردیف).
        fun GetOperatorColor(operator: String) :Int

        //Open the payment bottom sheet for a facture.
        //باز کردن bottom sheet پرداخت برای یک فاکتور.
        fun ShowPayModel(item: FactureItem)

        //بروزرسانی لیست فاکتورهای امروز (مثلاً بعد از پرداخت شدن یک فاکتور در PayModel)
        //Refresh today's invoice list (e.g. after a facture is paid in PayModel),
        //so the paid state shows up and the same facture cannot be paid twice.
        //به‌روزرسانی لیست فاکتورهای امروز (مثلاً بعد از پرداخت در PayModel) تا حالت پرداخت‌شده
        //دیده شود و همان فاکتور دوباره پرداخت نشود.
        suspend fun RefreshFactures()

        //Minutes (as Double) between two "HH:mm" timestamps; negative if end < start.
        //دقیقه (با نوع Double) بین دو زمان «HH:mm»؛ اگر end < start منفی می‌شود.
        fun BetweenTimeCalculator(startTime: String, endTime: String):Double

        //Price of one invoice = per-hour price of the operator × players × hours.
        //قیمت یک فاکتور = قیمت ساعتی اپراتور × تعداد بازیکنان × ساعت.
        suspend fun CostCalculatorByOperator(Operator: String, CountPlayer: Int) :Long

    }

    //Presenter of the home dashboard (daily statistics and charts).
    //پرزنتر صفحهٔ خانه (آمار روزانه و نمودارها).
    interface HomePresenter{
        suspend fun OnAttach(view: HomeView, views:android.view.View)
        fun GetChart()
        fun OnDetach()
    }

    //Presenter of the operator management screen (add board-game / console operators).
    //پرزنتر صفحهٔ مدیریت اپراتور (افزودن اپراتور بردگیم/کنسول).
    interface ManageOperatorPresenter{
        suspend fun OnAttach(view: ManageOperatorView, views: android.view.View)
        suspend fun AddOperatorBoardGame(operator: String, price: Int)
        suspend fun AddOperatorConsol(operator: String, price: List<Int>)
        fun OnDetach()
    }

    //Presenter of the payment bottom sheet; PayFacture writes both the facture and StatisticItem.
    //پرزنتر bottom sheet پرداخت؛ تابع PayFacture هم فاکتور و هم StatisticItem را می‌نویسد.
    interface PayModelPresenter {
        suspend fun OnAttach(view: ContractPV.PayModelView, views: android.view.View, itemId: Int)
        //status is the data key "money" or "Electronic" — do not translate it.
        //status کلید دادهٔ "money" یا "Electronic" است — ترجمه نشود.
        suspend fun PayFacture(itemId: Int, Status: String)
        //Split a raw Players string (comma separated) into real names; "" means anonymous.
        //تبدیل رشتهٔ Players (جداشده با کاما) به نام‌های واقعی؛ رشتهٔ "" یعنی مشتری ناشناس.
        fun extractPlayerNames(raw: String?, count: Int): List<String>
        fun OnDetach()
    }

    //Reserved for a future settings screen.
    //برای صفحهٔ تنظیمات در آینده کنار گذاشته شده.
    interface SettingPresenter {

    }

    //--- Views (implemented by Fragments) -------------------------------------
    //--- Viewها (توسط Fragmentها پیاده‌سازی می‌شوند) ---

    //Main screen: only swaps the current fragment (default = HomeFragment).
    //صفحهٔ اصلی: فقط فرگمنت فعلی را عوض می‌کند (پیش‌فرض = HomeFragment).
    interface View{
        fun Run(Fragment: Fragment = HomeFragment() )
    }

    //Player screen: render the loaded list of players.
    //صفحهٔ بازیکنان: نمایش لیست خوانده‌شدهٔ بازیکنان.
    interface PlayerView{
        fun Run(Data: List<PlayerItem>)
    }

    //Invoice screen: render today's invoices, the dialog's player list and the payment sheet.
    //صفحهٔ فاکتور: نمایش فاکتورهای امروز، لیست بازیکنان دیالوگ و ورقهٔ پرداخت.
    interface FactureView{

        fun Run(table: List<FactureItem>)
        fun updatePlayers(players: ArrayList<PlayerItem>, viewd: DialogFactureBinding)
        fun ShowBottomSheet(bottomSheet : PayModel)

        //Remaining amount to pay = Price - PayedPrice (used to enable/disable the pay button).
        //باقی‌ماندهٔ قابل پرداخت = Price - PayedPrice (برای فعال/غیرفعال کردن دکمهٔ پرداخت).
        fun CheckPaying(Price: Int, PayedPrice: Int) :Int

    }

    //Home screen: numbers, chart and the "most ..." rankings.
    //صفحهٔ خانه: اعداد، نمودار و رتبه‌بندی‌های «بیشترین ...».
    interface HomeView{
        fun Run(item: StatisticItem, popularOP: List<Any>, mostCP: List<Any>, comfortableOP: List<Any>, mostTP: List<Any>)
        fun setTextValues(textViews: List<TextView>, values: List<String>)
        fun SetChart(data: PieData)
    }

    //Operator management screen: render the operator table.
    //صفحهٔ مدیریت اپراتور: نمایش جدول اپراتورها.
    interface ManageOperatorView{
        fun Run(table: List<OperatorItem>)
    }

    //Payment sheet: show the facture being paid.
    //ورقهٔ پرداخت: نمایش فاکتوری که در حال پرداخت است.
    interface PayModelView {
        fun Run(Facture: FactureItem)
    }

    //Reserved for the future settings screen.
    //برای صفحهٔ تنظیمات در آینده کنار گذاشته شده.
    interface SettingView {

        fun Run()
        fun click()

    }
}
