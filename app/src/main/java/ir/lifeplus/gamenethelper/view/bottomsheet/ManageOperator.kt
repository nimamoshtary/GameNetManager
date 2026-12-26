package ir.lifeplus.gamenethelper.view.bottomsheet

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.AutoCompleteTextView
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.lifecycle.lifecycleScope
import androidx.appcompat.app.AlertDialog
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import ir.lifeplus.gamenethelper.ContractPV
import ir.lifeplus.gamenethelper.R
import ir.lifeplus.gamenethelper.databinding.BottomsheetManageoperatorBinding
import ir.lifeplus.gamenethelper.databinding.DialogOperatorPriceBinding
import ir.lifeplus.gamenethelper.model.OperatorItem
import ir.lifeplus.gamenethelper.presenter.ManageOperatorPresenter
import ir.lifeplus.gamenethelper.view.GenericAdapter
import kotlinx.coroutines.launch

//Bottom sheet for managing operators: list them in a grid, add a new board-game or console
//operator with its prices, and switch between the "list" and "add" layouts.
//ورقهٔ مدیریت اپراتور: نمایش آن‌ها در شبکه، افزودن اپراتور بردگیم/کنسول جدید با قیمت‌هایش،
//و جابه‌جایی بین دو حالت «نمایش» و «افزودن».
class ManageOperator : BottomSheetDialogFragment() , ContractPV.ManageOperatorView {
    lateinit var binding: BottomsheetManageoperatorBinding
    lateinit var presenter : ContractPV.ManageOperatorPresenter

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View? {
        binding = BottomsheetManageoperatorBinding.inflate(layoutInflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        //Attach the presenter; it loads the operator list (suspend -> coroutine).
        //وصل کردن پرزنتر؛ لیست اپراتورها را می‌خواند (suspend → coroutine).
        presenter = ManageOperatorPresenter()
        viewLifecycleOwner.lifecycleScope.launch {
            presenter.OnAttach(this@ManageOperator, view)
        }

        //"Add operator": open the add form and offer the two model types in the auto-complete.
        //«افزودن اپراتور»: باز کردن فرم افزودن و نمایش دو نوع در تکمیل خودکار.
        binding.btnAddOperator.setOnClickListener {

            //Data keys "بردگیم" / "کنسول" are stored in Room and compared with == — never translate.
            //کلیدهای دادهٔ «بردگیم» / «کنسول» در Room ذخیره و با == مقایسه می‌شوند — ترجمه نشوند.
            show("افزودن")

            val adapterAC = ArrayAdapter(view.context, R.layout.item_nameplayer, listOf("بردگیم","کنسول") )
            (binding.autoCompleteOP.editText as AutoCompleteTextView).setAdapter(adapterAC)
            //Choosing a model switches the form to that model's price fields.
            //با انتخاب هر نوع، فرم به فیلدهای قیمت همان نوع تغییر می‌کند.
            (binding.autoCompleteOP.editText as AutoCompleteTextView).setOnItemClickListener { adapterView, view, position, l ->
                val selectedItem = (binding.autoCompleteOP.editText as AutoCompleteTextView).adapter.getItem(position) as String
                when(selectedItem){
                    "کنسول" -> {
                        show("کنسول")
                    }
                    "بردگیم" -> {
                        show("بردگیم")
                    }
                }
            }

            //Validate the price fields for the chosen model, save, then go back to the list.
            //اعتبارسنجی فیلدهای قیمت بر اساس نوع انتخابی، ذخیره، و بازگشت به حالت نمایش.
            binding.btnSubmit.setOnClickListener {
                val model = binding.autoCompleteOP.editText!!.text.toString()
                val operatorName = binding.edtStartTime.editText!!.text.toString()
                when (model) {
                    "بردگیم" -> {
                        if (isBoardGameValid()) {
                            //Read safely: toInt() crashed on a Persian digit or a number
                            //bigger than Int, and the validity check only tests "not empty".
                            //امن خوانده می‌شود: toInt() روی رقم فارسی یا عددی بزرگ‌تر از Int
                            //کرش می‌داد، و چکِ معتبربودن فقط «خالی نبودن» را می‌سنجد.
                            val price = binding.edtPriceBG.editText!!.text.toString().toIntOrNull()
                            if (price == null) {
                                Toast.makeText(view.context, getString(R.string.error_price_not_number), Toast.LENGTH_LONG).show()
                            } else {
                                viewLifecycleOwner.lifecycleScope.launch {
                                    presenter.AddOperatorBoardGame(operatorName, price)
                                    show("نمایش")
                                }
                            }
                        } else {
                            Toast.makeText(view.context, getString(R.string.error_price_not_entered), Toast.LENGTH_LONG).show()
                        }
                    }
                    "کنسول" -> {
                        if (isConsoleValid()) {
                            //Same safe read for all four controller prices.
                            //همان خواندن امن برای هر چهار قیمتِ تعداد دسته.
                            val prices = listOf(
                                binding.edtPriceCOne.editText!!.text.toString().toIntOrNull(),
                                binding.edtPriceCTwo.editText!!.text.toString().toIntOrNull(),
                                binding.edtPriceCThree.editText!!.text.toString().toIntOrNull(),
                                binding.edtPriceCFour.editText!!.text.toString().toIntOrNull()
                            )
                            val price = prices.filterNotNull()
                            if (price.size != 4) {
                                Toast.makeText(view.context, getString(R.string.error_price_not_number), Toast.LENGTH_LONG).show()
                            } else {
                                viewLifecycleOwner.lifecycleScope.launch {
                                    presenter.AddOperatorConsol(operatorName, price)
                                    show("نمایش")
                                }
                            }
                        } else {
                            Toast.makeText(view.context, getString(R.string.error_all_prices_not_entered), Toast.LENGTH_LONG).show()
                        }
                    }
                    //No model chosen yet -> ask the user to pick one.
                    //هنوز نوعی انتخاب نشده → از کاربر خواسته می‌شود انتخاب کند.
                    else -> {
                        Toast.makeText(view.context, getString(R.string.error_operator_model_not_selected), Toast.LENGTH_LONG).show()
                        null
                    }
                }
            }
        }
    }

    //Render the operator grid; the row layout is item_operators.xml.
    //نمایش شبکهٔ اپراتورها؛ layout هر ردیف item_operators.xml است.
    override fun Run(table: List<OperatorItem>) {

        //Icon depends on the stored Model data key ("بردگیم" / "کنسول").
        //آیکون بر اساس کلید ذخیره‌شدهٔ Model («بردگیم» یا «کنسول») انتخاب می‌شود.
        val adapterPlayer = GenericAdapter<OperatorItem>(
            data = table,
            layoutId = R.layout.item_operators,
            bind = { view, item ->
                view.findViewById<TextView>(R.id.txt_Title).text = item.Operator

                if(item.Model == "بردگیم") {
                    view.findViewById<ImageView>(R.id.img_Operator).setImageResource(R.drawable.ic_operatorboardgame)
                } else {
                    view.findViewById<ImageView>(R.id.img_Operator).setImageResource(R.drawable.ic_operatorconsol)
                }

                //The pencil opens the price editor; the row keeps its own click.
                //مداد ویرایش قیمت را باز می‌کند؛ خودِ ردیف کلیک جداگانهٔ خودش را دارد.
                view.findViewById<ImageView>(R.id.img_Edit).setOnClickListener {
                    ShowEditPrice(item)
                }
            },
            // Show operator details/stats (not implemented yet).
            // نمایش اطلاعات/آمار اپراتور (هنوز پیاده‌سازی نشده است).
            onClick = { /* فرایند نمایش اطلاعات و آمار اپراتور */ },
            // Long click is unused: editing lives on the pencil icon of the row.
            // کلیک بلند استفاده نمی‌شود: ویرایش روی آیکون مدادِ ردیف است.
            onLongClick = { }
        )

        binding.RecyclerOperator.adapter = adapterPlayer
        //One operator per row: with a 3-column grid the name had only a few dp left
        //(icon + pencil + padding) and was unreadable on small screens.
        //یک اپراتور در هر ردیف: در شبکهٔ ۳ ستونی فقط چند dp برای نام می‌ماند (آیکون +
        //مداد + فاصله‌ها) و روی صفحهٔ کوچک ناخوانا می‌شد.
        binding.RecyclerOperator.layoutManager = LinearLayoutManager(requireView().context)

    }

    //Open the price editor for one operator and write the new prices back.
    //باز کردن ویرایشگر قیمت یک اپراتور و نوشتن قیمت‌های جدید.
    private fun ShowEditPrice(item: OperatorItem) {

        if (!isAdded) return

        val dialogBinding = DialogOperatorPriceBinding.inflate(layoutInflater)
        //Stored data keys — never translate.
        //کلیدهای ذخیره‌شدهٔ داده — ترجمه نشوند.
        val isBoardGame = item.Model == "بردگیم"

        dialogBinding.layoutEditBoardgame.visibility = if (isBoardGame) View.VISIBLE else View.GONE
        dialogBinding.layoutEditConsole.visibility = if (isBoardGame) View.GONE else View.VISIBLE

        //Current prices are shown so only the changed one has to be typed.
        //قیمت‌های فعلی نمایش داده می‌شوند تا فقط قیمتِ عوضشده تایپ شود.
        if (isBoardGame) {
            dialogBinding.edtEditPriceBg.setText(item.CostByCountPlayer?.toString() ?: "")
        } else {
            dialogBinding.edtEditPriceC1.setText(item.CostConsoleSingelController?.toString() ?: "")
            dialogBinding.edtEditPriceC2.setText(item.CostConsoleTwoController?.toString() ?: "")
            dialogBinding.edtEditPriceC3.setText(item.CostConsoleThreeController?.toString() ?: "")
            dialogBinding.edtEditPriceC4.setText(item.CostConsoleFourController?.toString() ?: "")
        }

        val dialog = MaterialAlertDialogBuilder(requireContext())
            .setTitle(getString(R.string.operator_edit_price_title, item.Operator))
            .setView(dialogBinding.root)
            .setPositiveButton(R.string.btn_submit, null)
            .setNegativeButton(R.string.btn_cancel, null)
            .create()

        dialog.show()

        //The positive listener replaces the default dismiss, so a bad input shows its
        //message and keeps the dialog open instead of losing the edit.
        //شنوندهٔ مثبت جایگزین بستنِ پیش‌فرض می‌شود؛ ورودیِ نادرست پیامش را نشان می‌دهد
        //و دیالوگ را باز نگه می‌دارد تا ویرایش از بین نرود.
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {

            val price: List<Int?> = if (isBoardGame) {
                listOf(dialogBinding.edtEditPriceBg.text.toString().toIntOrNull())
            } else {
                listOf(
                    dialogBinding.edtEditPriceC1.text.toString().toIntOrNull(),
                    dialogBinding.edtEditPriceC2.text.toString().toIntOrNull(),
                    dialogBinding.edtEditPriceC3.text.toString().toIntOrNull(),
                    dialogBinding.edtEditPriceC4.text.toString().toIntOrNull()
                )
            }

            if (price.any { it == null }) {
                Toast.makeText(requireContext(), getString(R.string.error_price_not_number), Toast.LENGTH_LONG).show()
                return@setOnClickListener
            }

            dialog.dismiss()

            viewLifecycleOwner.lifecycleScope.launch {
                presenter.UpdateOperatorPrices(item, price.filterNotNull())
                show("نمایش")
            }
        }

    }

    //Switches the visible layout of the sheet. The argument is a DATA KEY used as a switch:
    //  "بردگیم" / "کنسول" -> show that model's price fields,
    //  "نمایش" -> list layout (and reload the operators),
    //  "افزودن" -> empty add form.
    //جابه‌جایی layout ورقه. آرگومان یک کلید داده است که به‌عنوان سوییچ استفاده می‌شود:
    //  «بردگیم» / «کنسول» → نمایش فیلدهای قیمت همان نوع،
    //  «نمایش» → حالت لیست (و خواندن دوبارهٔ اپراتورها)،
    //  «افزودن» → فرم خالی افزودن.
    //These literals are stored/compared as data — never translate them.
    //این رشته‌ها به‌عنوان داده ذخیره/مقایسه می‌شوند — ترجمه نشوند.
    fun show(layout: String) {
        when(layout) {
            "بردگیم" -> {
                binding.BoardGame.visibility = View.VISIBLE
                binding.Console.visibility = View.GONE

                binding.edtPriceBG.editText!!.text.clear()
            }
            "کنسول" -> {
                binding.Console.visibility = View.VISIBLE
                binding.BoardGame.visibility = View.GONE

                binding.edtPriceCOne.editText!!.text.clear()
                binding.edtPriceCTwo.editText!!.text.clear()
                binding.edtPriceCThree.editText!!.text.clear()
                binding.edtPriceCFour.editText!!.text.clear()
            }
            "نمایش" -> {
                binding.layoutShow.visibility = View.VISIBLE
                binding.layoutAdd.visibility = View.GONE

                viewLifecycleOwner.lifecycleScope.launch {
                    presenter.OnAttach(this@ManageOperator, requireView())
                }
            }
            "افزودن" -> {
                binding.layoutShow.visibility = View.GONE
                binding.layoutAdd.visibility = View.VISIBLE

                binding.BoardGame.visibility = View.GONE
                binding.Console.visibility = View.GONE

                binding.edtStartTime.editText!!.text.clear()
                binding.autoCompleteOP.editText!!.text.clear()
            }
        }
    }
    //True when the board-game hourly price and the operator name are both filled.
    //درست است وقتی قیمت ساعتی بردگیم و نام اپراتور هر دو پر شده باشند.
    fun isBoardGameValid() =
        binding.edtPriceBG.editText!!.text.isNotEmpty() &&
                binding.autoCompleteOP.editText!!.text.isNotEmpty()
    //True when all four console prices (1-4 controllers) and the operator name are filled.
    //درست است وقتی هر چهار قیمت کنسول (۱ تا ۴ دسته) و نام اپراتور پر شده باشند.
    fun isConsoleValid() =
        binding.edtPriceCOne.editText!!.text.isNotEmpty() &&
                binding.edtPriceCTwo.editText!!.text.isNotEmpty() &&
                binding.edtPriceCThree.editText!!.text.isNotEmpty() &&
                binding.edtPriceCFour.editText!!.text.isNotEmpty() &&
                binding.autoCompleteOP.editText!!.text.isNotEmpty()

    //Detaching and disconnecting from the presenter
    //جدا شدن از پرزنتر (با چک isInitialized چون ممکن است ساخته نشده باشد)
    override fun onDetach() {
        super.onDetach()

        if (::presenter.isInitialized) presenter.OnDetach()

    }
}
