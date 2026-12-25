package ir.lifeplus.gamenethelper.view.bottomsheet

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.lifecycle.lifecycleScope
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import ir.lifeplus.gamenethelper.ContractPV
import ir.lifeplus.gamenethelper.R
import ir.lifeplus.gamenethelper.databinding.BottomsheetBackupBinding
import ir.lifeplus.gamenethelper.model.BackupError
import ir.lifeplus.gamenethelper.model.OperatorItem
import ir.lifeplus.gamenethelper.presenter.BackupPresenter
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

//Bottom sheet for backup: export every facture to a readable JSON file, and merge-import
//a backup file back (only new rows are added; nothing is ever deleted or overwritten).
//Both cards stay locked while a facture is still running or not fully paid: a file may
//only be written when everything is finished and paid, and may only be restored when
//nothing local is open.
//ورقهٔ بکاپ: خروجی همهٔ فاکتورها در فایل JSON خوانا، و بازیابی ادغامی فایل بکاپ
//(فقط ردیف‌های تازه افزوده می‌شوند؛ هیچ‌چیز حذف یا بازنویسی نمی‌شود).
//تا وقتی فاکتوری در حال اجرا یا پرداخت‌نشده باشد هر دو کارت قفل‌اند: فایل فقط وقتی
//ساخته می‌شود که همه تمام و پرداخت‌شده باشند، و فقط وقتی بازیابی می‌شود که هیچ‌کدام
//محلی باز نباشد.
class BackupModel : BottomSheetDialogFragment(), ContractPV.BackupView {

    lateinit var binding: BottomsheetBackupBinding
    lateinit var presenter: ContractPV.BackupPresenter

    //Locked = a facture is still running or not fully paid, so BOTH cards stay disabled.
    //قفل = فاکتوری هنوز در حال اجرا یا پرداخت‌نشده است، پس هر دو کارت غیرفعال می‌مانند.
    private var locked = false

    //Busy = an export/import job is running (cards are disabled meanwhile).
    //در حال اجرا = یک عملیات خروجی/بازیابی می‌رود (کارت‌ها همین‌وقت غیرفعال‌اند).
    private var busy = false

    //The "import the missing operators?" dialog, held so the sheet can close it with
    //itself; operatorAnswered stops the dismissal from being counted as a decline.
    //دیالوگ «اپراتورهای غایب را وارد کنیم؟» که ورقه با خودش می‌بنددش؛ operatorAnswered
    //جلوی شمرده شدنِ بسته‌شدن به‌عنوان «رد» را می‌گیرد.
    private var operatorDialog: AlertDialog? = null
    private var operatorAnswered = true

    //SAF launchers: the user picks the destination/source file in the system picker,
    //so no storage permission is needed on any Android version.
    //انتخاب‌گرهای SAF: کاربر مقصد/منبع را در انتخاب‌گر سیستم انتخاب می‌کند،
    //پس در هیچ نسخه‌ای از اندروید مجوز ذخیره‌سازی لازم نیست.
    private val exportLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            val uri = result.data?.data
            if (result.resultCode == Activity.RESULT_OK && uri != null && view != null) {
                SetBusy(true)
                viewLifecycleOwner.lifecycleScope.launch { presenter.Export(uri) }
            }
        }

    private val importLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            val uri = result.data?.data
            if (result.resultCode == Activity.RESULT_OK && uri != null && view != null) {
                SetBusy(true)
                viewLifecycleOwner.lifecycleScope.launch { presenter.Import(uri) }
            }
        }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        binding = BottomsheetBackupBinding.inflate(layoutInflater, container, false)
        presenter = BackupPresenter()
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        //Attach tells us whether an open facture locks the sheet (suspend -> coroutine).
        //Attach می‌گوید آیا فاکتور باز ورقه را قفل کرده (suspend → coroutine).
        viewLifecycleOwner.lifecycleScope.launch {
            presenter.OnAttach(this@BackupModel, view)
        }

        //Export: blocked while a facture is running or unpaid (a backup file must only
        //contain finished, fully paid factures); SAF then asks where to save the JSON.
        //خروجی: تا فاکتوری در حال اجرا یا پرداخت‌نشده باشد مسدود است (فایل بکاپ فقط
        //باید شامل فاکتورهای تمام‌شده و پرداخت‌شده باشد)؛ بعد SAF می‌پرسد کجا ذخیره شود.
        binding.cardExport.setOnClickListener {
            if (busy) return@setOnClickListener
            if (locked) {
                Toast.makeText(requireContext(), getString(R.string.backup_locked), Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = "application/json"
                putExtra(
                    Intent.EXTRA_TITLE,
                    "GameNetHelper-backup-" +
                        SimpleDateFormat("yyyy-MM-dd", Locale("en", "IR")).format(Date()) + ".json"
                )
            }
            exportLauncher.launch(intent)
        }

        //Import: blocked while a facture is running or unpaid; the presenter re-checks
        //the lock again at the last moment before writing anything.
        //بازیابی: تا فاکتوری در حال اجرا یا پرداخت‌نشده باشد مسدود است؛ پرزنتر قبل از
        //هر نوشتنی در آخرین لحظه دوباره قفل را چک می‌کند.
        binding.cardImport.setOnClickListener {
            if (busy) return@setOnClickListener
            if (locked) {
                Toast.makeText(requireContext(), getString(R.string.backup_locked), Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = "*/*"
            }
            importLauncher.launch(intent)
        }

        //Close the sheet.
        //بستن ورقه.
        binding.btnClose.setOnClickListener { dismiss() }
    }

    //The dialog must not outlive the sheet: it holds the sheet's context, and closing the
    //sheet must never pop an error toast on its way out.
    //دیالوگ نباید از ورقه بیشتر زنده بماند: context ورقه را نگه می‌دارد و بستنِ ورقه
    //نباید در راهِ رفتن Toast خطا نشان دهد.
    override fun onDestroyView() {
        operatorAnswered = true
        operatorDialog?.dismiss()
        operatorDialog = null
        super.onDestroyView()
    }

    //--- BackupView (called by BackupPresenter) --------------------------------
    //--- BackupView (توسط BackupPresenter صدا زده می‌شود) ---

    //True while the sheet still has a view. A coroutine can be cancelled mid-operation
    //(the user swipes the sheet away), so every callback must check before touching the UI.
    //درست است تا وقتی ورقه view دارد. ممکن است وسط عملیات coroutine لغو شود (کاربر ورقه را
    //بکشد)، پس هر callback قبل از دست زدن به UI باید چک کند.
    private fun alive(): Boolean = isAdded && view != null

    //Sheet is ready: an open facture dims BOTH cards and shows the reason.
    //ورقه آماده است: فاکتور باز هر دو کارت را کم‌رنگ و دلیل را نشان می‌دهد.
    override fun Run(locked: Boolean) {
        if (!alive()) return
        this.locked = locked
        binding.txtLocked.visibility = if (locked) View.VISIBLE else View.GONE
        binding.cardImport.isEnabled = !locked && !busy
        binding.cardImport.alpha = if (locked || busy) LOCKED_ALPHA else 1F
        //Export follows the same lock: no file is written while anything is unfinished
        //or unpaid.
        //خروجی همان قفل را دارد: تا چیزی تمام یا پرداخت‌نشده باشد فایلی ساخته نمی‌شود.
        binding.cardExport.isEnabled = !locked && !busy
        binding.cardExport.alpha = if (locked || busy) LOCKED_ALPHA else 1F
    }

    //Progress on, cards off while an operation runs.
    //هنگام اجرا: پیشرفت روشن و کارت‌ها غیرفعال.
    override fun SetBusy(busy: Boolean) {
        if (!alive()) return
        this.busy = busy
        binding.progressBackup.visibility = if (busy) View.VISIBLE else View.GONE
        binding.cardExport.isEnabled = !busy && !locked
        binding.cardExport.alpha = if (busy || locked) LOCKED_ALPHA else 1F
        binding.cardImport.isEnabled = !busy && !locked
        binding.cardImport.alpha = if (busy || locked) LOCKED_ALPHA else 1F
    }

    //Result chip: "N added, M rejected as duplicates".
    //چیپ نتیجه: «N تا افزوده شد، M تا به‌عنوان تکراری رد شد».
    override fun ShowImportResult(added: Int, skipped: Int) {
        if (!alive()) return
        binding.chipResult.text = getString(R.string.backup_import_result, added, skipped)
        binding.chipResult.visibility = View.VISIBLE

        //New factures are on screen now, so tell the invoice list to re-read itself.
        //فاکتورهای تازه حالا در صفحه‌اند، پس به لیست فاکتور گفته می‌شود خودش را دوباره بخواند.
        if (added > 0)
            parentFragmentManager.setFragmentResult(REQUEST_REFRESH, Bundle())
    }

    //Result chip after a successful export: how many factures were written.
    //چیپ نتیجه بعد از خروجی موفق: چند فاکتور نوشته شد.
    override fun ShowExportResult(count: Int) {
        if (!alive()) return
        binding.chipResult.text = getString(R.string.backup_export_result, count)
        binding.chipResult.visibility = View.VISIBLE
    }

    //The file brings operators this device does not have. Ask before importing them;
    //declining (button or back-press) cancels the whole restore and shows the error.
    //فایل اپراتورهایی می‌آورد که این دستگاه ندارد. قبل از وارد کردن پرسیده می‌شود؛
    //رد کردن (دکمه یا دکمهٔ بازگشت) کل بازیابی را لغو می‌کند و خطا را نشان می‌دهد.
    override fun ConfirmOperators(missing: List<OperatorItem>) {
        if (!alive()) return

        operatorAnswered = false
        val names = missing.joinToString("\n") { "• " + it.Operator }

        operatorDialog = MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.backup_operators_title)
            .setMessage(getString(R.string.backup_operators_message, names))
            .setPositiveButton(R.string.btn_yes) { _, _ ->
                operatorAnswered = true
                SetBusy(true)
                lifecycleScope.launch { presenter.OperatorsAnswer(true) }
            }
            .setNegativeButton(R.string.btn_no) { _, _ ->
                operatorAnswered = true
                lifecycleScope.launch { presenter.OperatorsAnswer(false) }
            }
            .setOnDismissListener {
                //Back-press counts as declining. If the sheet itself is dying, the flag
                //was already raised in onDestroyView and nothing is reported.
                //دکمهٔ بازگشت ردِ حساب می‌شود. اگر خودِ ورقه دارد می‌میرد، پرچم در
                //onDestroyView بالا رفته و چیزی گزارش نمی‌شود.
                if (!operatorAnswered) {
                    operatorAnswered = true
                    lifecycleScope.launch { presenter.OperatorsAnswer(false) }
                }
            }
            .show()
    }

    //Turn an error code into a Persian toast; a bad record also names its number.
    //تبدیل کد خطا به Toast فارسی؛ رکورد خراب شماره‌اش را هم نشان می‌دهد.
    override fun ShowError(error: BackupError, index: Int) {
        if (!alive()) return

        val message = when (error) {
            BackupError.NOT_JSON -> getString(R.string.backup_error_not_json)
            BackupError.NOT_OUR_FILE -> getString(R.string.backup_error_not_our_file)
            BackupError.UNSUPPORTED_VERSION -> getString(R.string.backup_error_version)
            BackupError.BAD_FACTURE -> getString(R.string.backup_error_record, index + 1)
            BackupError.READ_FAILED -> getString(R.string.backup_error_read)
            BackupError.WRITE_FAILED -> getString(R.string.backup_error_write)
            //Each refusal of a record names it AND tells the user to send the file to
            //support: a refused file is never saved half-broken, it is reviewed instead.
            //هر ردِ یک رکورد هم شمارهاش را می‌گوید و هم می‌گوید فایل را به پشتیبانی
            //بفرستید: فایلِ ردشده هرگز نیمه‌خراب ذخیره نمی‌شود، بلکه بررسی می‌شود.
            BackupError.BAD_DATE_TIME -> getString(R.string.backup_error_datetime, index + 1)
            BackupError.OPEN_FACTURE -> getString(R.string.backup_error_open, index + 1)
            BackupError.UNPAID_FACTURE -> getString(R.string.backup_error_unpaid, index + 1)
            BackupError.PRICE_TOO_HIGH -> getString(R.string.backup_error_price, index + 1)
            BackupError.PLAYER_COUNT_INVALID -> getString(R.string.backup_error_player_count, index + 1)
            BackupError.BAD_OPERATOR -> getString(R.string.backup_error_bad_operator, index + 1)
            //The operators dialog was declined, or the file needs operators that exist
            //nowhere: nothing was written.
            //دیالوگ اپراتورها رد شده، یا فایل اپراتورهایی را لازم دارد که هیچ‌جا نیستند:
            //چیزی نوشته نشده است.
            BackupError.OPERATORS_MISSING -> getString(R.string.backup_error_operators_missing)
            //A facture was opened while the import ran: nothing was written, so show the lock.
            //هنگام بازیابی فاکتور بازی باز شد: چیزی نوشته نشد، پس همان پیام قفل نشان داده می‌شود.
            BackupError.LOCKED -> {
                Run(true)
                getString(R.string.backup_locked)
            }
        }

        Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show()
    }

    //Detach from the presenter when the sheet is destroyed.
    //جدا شدن از پرزنتر هنگام از بین رفتن ورقه.
    override fun onDetach() {
        super.onDetach()
        if (::presenter.isInitialized) presenter.OnDetach()
    }

    companion object {
        //Shared dim for disabled/locked cards.
        //کم‌رنگی مشترک برای کارت‌های غیرفعال/قفل.
        private const val LOCKED_ALPHA = 0.45F

        //Result key BackupModel sends to FactureFragment after a successful import;
        //FactureFragment listens for it and calls RefreshFactures().
        //کلید نتیجه‌ای که BackupModel بعد از بازیابی موفق برای FactureFragment می‌فرستد؛
        //FactureFragment گوش می‌دهد و RefreshFactures() را صدا می‌زند.
        const val REQUEST_REFRESH = "request_refresh_factures"
    }
}
