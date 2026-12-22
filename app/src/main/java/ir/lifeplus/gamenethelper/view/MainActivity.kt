package ir.lifeplus.gamenethelper.view

import androidx.appcompat.app.AppCompatActivity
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
class MainActivity : AppCompatActivity() , ContractPV.View {

    companion object {
        // زاویهٔ گرادیان پس‌زمینه (درجه؛ جهت پیشروی رنگ از ابتدا به انتها)
        const val MAIN_GRADIENT_ANGLE = 225.0
    }

    //Connecting the activity to the layout (View) and the presenter (and then the model)
    lateinit var binding : ActivityMainBinding
    lateinit var presenter : ContractPV.Presenter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        presenter = Presenter()

        //Attach the presenter in order to start the process of displaying the contents of this activity in the view
        presenter.OnAtttach(this)

        fun getIntColor(attResId :Int): Int {
            val tA = this.theme.obtainStyledAttributes(intArrayOf(attResId))
            return try {
                tA.getColor(0, 0)
            } finally {
                tA.recycle()
            }
        }

        // گرادیان پس‌زمینه با رنگ‌های تم؛ با روز/شب عوض می‌شود و با تغییر اندازه دوباره رندر می‌شود
        val backgroundColor = getIntColor(com.google.android.material.R.attr.colorPrimaryVariant)
        val middleColor = getColor(R.color.main_gradient_mid)
        val ColorTop = getIntColor(com.google.android.material.R.attr.colorSecondary)
        binding.root.background = AngledGradientDrawable(
            MAIN_GRADIENT_ANGLE,
            intArrayOf(backgroundColor, middleColor, ColorTop),
            floatArrayOf(0f, 0.6f, 0.8f)
        )

        //Setting the default navigation and connecting navigation items to their corresponding fragments for display
        binding.apply {

            // سوییچ تم: روشن/تاریک — بدون دیالوگ، مستقیم تم را عوض می‌کند
            switchTheme.isChecked = isNightMode()
            switchTheme.setOnCheckedChangeListener { _, isChecked ->
                ThemeHelper.setMode(this@MainActivity, if (isChecked) ThemeHelper.MODE_NIGHT else ThemeHelper.MODE_DAY)
            }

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

        }

    }

    // آیا حالت فعلی تم شب است؟
    private fun isNightMode(): Boolean =
        (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES

    // Displaying the requested fragment inside the FrameLayout
    override fun Run(Fragment: Fragment) {

        supportFragmentManager.beginTransaction().apply {
            replace(R.id.FrameLayout,Fragment)
            commit()
        }

        // لیوت‌های فیلتر/سورت (ap1) فعلاً نمایش داده نمی‌شوند؛ بعداً در موردشان تصمیم گرفته می‌شود

    }

    //Detaching and disconnecting from the presenter, and restarting the data stored in presenter
    override fun onDestroy() {
        super.onDestroy()

        presenter.OnDetach()

    }

}



