package ir.lifeplus.gamenethelper.view

import androidx.appcompat.app.AppCompatActivity
import android.content.Intent
import android.content.res.Configuration
import android.os.Bundle
import android.view.View
import androidx.fragment.app.Fragment
import ir.lifeplus.gamenethelper.ContractPV
import ir.lifeplus.gamenethelper.R
import ir.lifeplus.gamenethelper.databinding.ActivityMainBinding
import ir.lifeplus.gamenethelper.presenter.Presenter
import ir.lifeplus.gamenethelper.view.utils.AngledGradientDrawable
import ir.lifeplus.gamenethelper.view.utils.ThemeHelper

//Activity connected to the activity_main.xml layout
//Activity اصلی که به activity_main.xml وصل است: میزبان فرگمنت‌ها، ناوبری پایین و سوییچ تم
class MainActivity : AppCompatActivity() , ContractPV.View {

    companion object {
        // Background gradient angle (degrees; direction the colours progress from start to end).
        // زاویهٔ گرادیان پس‌زمینه (درجه؛ جهت پیشروی رنگ از ابتدا به انتها)
        const val MAIN_GRADIENT_ANGLE = 225.0
    }

    //Connecting the activity to the layout (View) and the presenter (and then the model)
    //اتصال Activity به لیوت (View) و سپس به پرزنتر (و از طریق آن به مدل)
    lateinit var binding : ActivityMainBinding
    lateinit var presenter : ContractPV.Presenter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        presenter = Presenter()

        //Attach the presenter in order to start the process of displaying the contents of this activity in the view
        //وصل کردن پرزنتر تا نمایش محتوای این Activity در View شروع شود
        // (the presenter immediately runs HomeFragment through Run()).
        //(پرزنتر بلافاصله از طریق Run() فرگمنت HomeFragment را نمایش می‌دهد.)
        presenter.OnAtttach(this)

        //Reads a theme attribute (e.g. colorPrimaryVariant) as a concrete colour for the gradient.
        //مقدار یک attribute تم (مثل colorPrimaryVariant) را به‌صورت رنگ واقعی برای گرادیان می‌خواند.
        fun getIntColor(attResId :Int): Int {
            val tA = this.theme.obtainStyledAttributes(intArrayOf(attResId))
            return try {
                tA.getColor(0, 0)
            } finally {
                tA.recycle()
            }
        }

        // گرادیان پس‌زمینه با رنگ‌های تم؛ با روز/شب عوض می‌شود و با تغییر اندازه دوباره رندر می‌شود
        // Screen background gradient built from theme colours; it follows day/night mode and
        // re-renders on size changes because it is a Drawable, not a Bitmap.
        // پس‌زمینه از رنگ‌های تم ساخته می‌شود؛ با روز/شب عوض می‌شود و چون Drawable است
        // (نه Bitmap) با تغییر اندازه دوباره رندر می‌شود.
        val backgroundColor = getIntColor(com.google.android.material.R.attr.colorPrimaryVariant)
        val middleColor = getColor(R.color.main_gradient_mid)
        val ColorTop = getIntColor(com.google.android.material.R.attr.colorSecondary)
        binding.root.background = AngledGradientDrawable(
            MAIN_GRADIENT_ANGLE,
            intArrayOf(backgroundColor, middleColor, ColorTop),
            floatArrayOf(0f, 0.6f, 0.8f)
        )

        //Setting the default navigation and connecting navigation items to their corresponding fragments for display
        //تنظیم ناوبری پیش‌فرض و اتصال آیتم‌های ناوبری به فرگمنت‌های مربوطه
        binding.apply {

            // سوییچ تم: روشن/تاریک — بدون دیالوگ، مستقیم تم را عوض می‌کند
            // Theme switch: light/dark — no dialog, it applies the mode immediately.
            // Initial state comes from the current configuration; ThemeHelper persists the choice.
            // حالت اولیه از پیکربندی فعلی می‌آید و ThemeHelper انتخاب را ذخیره می‌کند.
            switchTheme.isChecked = isNightMode()
            switchTheme.setOnCheckedChangeListener { _, isChecked ->
                ThemeHelper.setMode(this@MainActivity, if (isChecked) ThemeHelper.MODE_NIGHT else ThemeHelper.MODE_DAY)
            }

            //Start on the Home tab and swap fragments on every selection.
            //شروع روی تب Home؛ با هر انتخاب، فرگمنت جایگزین قبلی می‌شود.
            //Home shows ToolBar (with the theme switch); the other screens show ToolBar2.
            //خانه ToolBar (با سوییچ تم) را نشان می‌دهد؛ بقیهٔ صفحه‌ها ToolBar2 را.
            navigationBottom.selectedItemId = R.id.nb_Home
            navigationBottom.setOnItemSelectedListener {

                when(it.itemId){

                    R.id.nb_Player ->{ Run( PlayerFragment() )
                        binding.ToolBar.visibility = View.GONE
                        binding.ToolBar2.visibility = View.VISIBLE
                    }
                    R.id.nb_factor ->{ Run( FactureFragment() )
                        binding.ToolBar.visibility = View.GONE
                        binding.ToolBar2.visibility = View.VISIBLE
                    }
                    R.id.nb_Home   ->{ Run( HomeFragment()    )
                        binding.ToolBar.visibility = View.VISIBLE
                        binding.ToolBar2.visibility = View.GONE
                    }

                }
                true

            }

            //آیکون تنظیمات در ToolBar2 → باز کردن صفحهٔ تنظیمات
            //Settings icon in ToolBar2 -> open the settings screen
            imgSettings.setOnClickListener {
                startActivity(Intent(this@MainActivity, SettingsActivity::class.java))
            }

            //آیکون تنظیمات کنار سوییچ تم در خانه → همان صفحهٔ تنظیمات
            //Settings icon next to the theme switch on Home -> the same settings screen
            imgSettingsHome.setOnClickListener {
                startActivity(Intent(this@MainActivity, SettingsActivity::class.java))
            }

        }

    }

    // آیا حالت فعلی تم شب است؟
    // Is the current configuration in night mode? (used to set the switch position)
    // آیا پیکربندی فعلی در حالت شب است؟ (برای تنظیم موقعیت سوییچ)
    private fun isNightMode(): Boolean =
        (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES

    // Displaying the requested fragment inside the FrameLayout
    // نمایش فرگمنت خواسته‌شده داخل FrameLayout
    // Every replace() creates a fresh fragment, so onViewCreated runs again and data is re-read.
    // هر replace() یک فرگمنت تازه می‌سازد، پس دوباره خوانده می‌شود.
    override fun Run(Fragment: Fragment) {

        supportFragmentManager.beginTransaction().apply {
            replace(R.id.FrameLayout,Fragment)
            commit()
        }

        // لیوت‌های فیلتر/سورت (ap1) فعلاً نمایش داده نمی‌شوند؛ بعداً در موردشان تصمیم گرفته می‌شود
        // The filter/sort layouts (ap1) are hidden for now; a decision about them comes later.

    }

    //Detaching and disconnecting from the presenter, and restarting the data stored in presenter
    //جدا شدن از پرزنتر و پاک شدن داده‌های نگه‌داشته‌شده در آن
    override fun onDestroy() {
        super.onDestroy()

        presenter.OnDetach()

    }

}



