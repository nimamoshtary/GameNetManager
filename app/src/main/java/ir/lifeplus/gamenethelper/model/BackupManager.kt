package ir.lifeplus.gamenethelper.model

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.InputStream
import java.text.SimpleDateFormat
import java.util.Locale

//Why an export/import failed; the view turns each code into a Persian message in strings.xml.
//دلیل شکست خروجی/بازیابی؛ هر کد در view به یک پیام فارسی در strings.xml تبدیل می‌شود.
enum class BackupError {
    //The picked file is not JSON at all.
    //فایل انتخابی اصلاً JSON نیست.
    NOT_JSON,
    //JSON, but not a GameNetHelper facture backup (wrong app/type header).
    //JSON هست ولی بکاپ فاکتور GameNetHelper نیست (هدر app/type اشتباه است).
    NOT_OUR_FILE,
    //A formatVersion this build does not know how to read.
    //نسخهٔ formatVersion که این بیلد نمی‌داند چطور بخواندش.
    UNSUPPORTED_VERSION,
    //One facture inside the file is missing a field or has a wrong type.
    //یک فاکتور داخل فایل فیلد کلیدی ندارد یا نوعش اشتباه است.
    BAD_FACTURE,
    //The file could not be read (or is unreasonably large).
    //فایل خوانده نشد (یا بیش از حد بزرگ است).
    READ_FAILED,
    //The destination file could not be written.
    //فایل مقصد نوشته نشد.
    WRITE_FAILED,
    //An open facture appeared while the import was running, so nothing was written.
    //هنگام بازیابی فاکتور بازی پیدا شد، پس هیچ‌چیزی نوشته نشد.
    LOCKED,
    //A date or time does not match the app's format (yyyy-MM-dd / HH:mm).
    //تاریخ یا ساعتی با قالب اپ (yyyy-MM-dd / HH:mm) هم‌خوان نیست.
    BAD_DATE_TIME,
    //A facture in the file has no end time, so it is still running.
    //فاکتوری داخل فایل پایان ندارد، یعنی هنوز در حال اجراست.
    OPEN_FACTURE,
    //A facture in the file is not fully paid (Price and PayedPrice differ).
    //فاکتوری داخل فایل کاملاً پرداخت نشده (Price با PayedPrice برابر نیست).
    UNPAID_FACTURE,
    //A facture's price is above the allowed maximum.
    //مبلغ یک فاکتور از سقف مجاز بیشتر است.
    PRICE_TOO_HIGH,
    //PlayerCount is outside the range allowed for the operator's model.
    //تعداد بازیکن خارج از بازهٔ مجاز مدل اپراتور است.
    PLAYER_COUNT_INVALID,
    //An operator record inside the file is missing a field or has a wrong value.
    //یک رکورد اپراتور داخل فایل فیلد کلیدی ندارد یا مقدارش اشتباه است.
    BAD_OPERATOR,
    //The operators the file needs do not exist on this device (or the user declined).
    //اپراتورهایی که فایل لازم دارد در این دستگاه نیستند (یا کاربر رد کرده است).
    OPERATORS_MISSING
}

//Result of parsing a backup file: the factures + operators, or why it was refused.
//نتیجهٔ پارس فایل بکاپ: فاکتورها و اپراتورها، یا دلیل رد شدن فایل.
sealed class ParseResult {
    data class Success(val factures: List<FactureItem>, val operators: List<OperatorItem>) : ParseResult()
    data class Failure(val error: BackupError, val index: Int = -1) : ParseResult()
}

//Result of reading ONE facture record: the row, or the exact rule it broke.
//نتیجهٔ خواندنِ یک رکورد فاکتور: خودِ ردیف، یا دقیقاً قاعده‌ای که شکسته است.
private sealed class RecordResult {
    data class Ok(val facture: FactureItem) : RecordResult()
    data class Bad(val error: BackupError) : RecordResult()
}

//Builds and reads the facture backup file. Plain, human-readable JSON - no encryption,
//no third-party library (only the org.json that ships with Android).
//ساخت و خواندن فایل بکاپ فاکتورها. JSON متنی و قابل خواندن - بدون رمزگذاری و بدون
//کتابخانهٔ جانبی (فقط org.json که خودِ اندروید دارد).
//
//File shape:
//شکل فایل:
//  { "app":"GameNetHelper", "type":"factures-backup", "formatVersion":1,
//    "exportedAt":"...", "count":N, "factures":[ { ...one facture... }, ... ],
//    "operators":[ { ...one operator... }, ... ] }
//
//Import is a MERGE: a facture is inserted only when its content fingerprint is new,
//so running the same file twice adds nothing the second time and nothing is overwritten.
//بازیابی ادغامی است: فقط وقتی اثر انگشت محتوایی فاکتور تازه باشد درج می‌شود؛
//پس اجرای دوبارهٔ همان فایل چیزی اضافه نمی‌کند و هیچ‌چیز بازنویسی نمی‌شود.
//
//Only finished and fully paid factures are accepted on import, and the file carries the
//operators its factures reference so a fresh device can be set up from the file alone.
//هنگام بازیابی فقط فاکتورهای تمام‌شده و کاملاً پرداخت‌شده پذیرفته می‌شوند و فایل
//اپراتورهای فاکتورهایش را همراه دارد تا دستگاه خالی با خودِ فایل ساخته شود.
object BackupManager {

    //Header values that identify the file and its format version.
    //مقادیر هدر که فایل و نسخهٔ قالبش را مشخص می‌کنند.
    const val APP_NAME = "GameNetHelper"
    const val BACKUP_TYPE = "factures-backup"
    const val FORMAT_VERSION = 1

    //Highest price one facture may have - enforced at entry (AddNewFacture and FinishTime)
    //and at import, with the SAME number so an exported file always stays importable.
    //بیشینهٔ مبلغ یک فاکتور - هم هنگام ثبت (AddNewFacture و FinishTime) و هم هنگام
    //بازیابی، با همان عدد تا فایلِ خروجیِ خودِ اپ همیشه قابل بازیابی بماند.
    const val MAX_FACTURE_PRICE = 15_000_000

    //Allowed PlayerCount for an operator's model: a console has at most 4 controllers,
    //a board game seats 1..99 players. "کنسول"/"بردگیم" are stored data keys - never translate.
    //بازهٔ مجاز PlayerCount برای مدل اپراتور: کنسول حداکثر ۴ دسته، بردگیم ۱ تا ۹۹ بازیکن.
    //«کنسول»/«بردگیم» کلید دادهٔ ذخیره‌شده‌اند - ترجمه نشوند.
    fun playerRange(model: String): IntRange = if (model == "کنسول") 1..4 else 1..99

    //Refuse anything bigger than this many characters (~64 MB of UTF-8) so a broken or
    //hostile file cannot exhaust memory. A full year of factures is a few MB at most.
    //هر چیز بزرگ‌تر از این تعداد نویسه (حدود ۶۴ مگابایت UTF-8) رد می‌شود تا فایل خراب
    //یا مخرب نتواند حافظه را تمام کند. کل فاکتورهای یک سال در بدترین حالت چند مگابایت است.
    private const val MAX_CHARS = 16_000_000

    //------------------------------------------------------------- fingerprint --

    //Content fingerprint of a facture: the fields that make it "the same game session".
    //Payment fields (PayedPrice/Status/PayedDate/PayedTime/Note) and the local id are left
    //out on purpose: the same session imported from another device must be recognised.
    //اثر انگشت محتوایی فاکتور: فیلدهایی که «همان نشست بازی» را می‌سازند.
    //فیلدهای پرداخت (PayedPrice/Status/PayedDate/PayedTime/Note) و id محلی عمداً حذف شده‌اند:
    //همان نشستی که از دستگاه دیگری می‌آید باید شناخته شود.
    //It is built as a JSON object rather than a joined string, so a value that happens to
    //contain the delimiter can never fake a duplicate.
    //به‌جای رشتهٔ چسبانده‌شده، از شیء JSON ساخته می‌شود تا مقداری که اتفاقی جداکننده
    //داشته باشد هرگز نتواند تکراریِ کاذب بسازد.
    fun fingerprint(f: FactureItem): String = JSONObject()
        .put("date", f.CreateDate)
        .put("operator", f.Operator)
        .put("games", f.GamesName ?: "")
        .put("sub", f.Sub ?: "")
        .put("price", f.Price)
        .put("hours", f.PlayedTimeH)
        .put("players", f.PlayerCount)
        .put("names", f.Players ?: "")
        .put("start", f.StartTime)
        .toString()

    //------------------------------------------------------------------ export --

    //Serialise every facture and every operator into the pretty-printed backup JSON.
    //تبدیل همهٔ فاکتورها و همهٔ اپراتورها به JSON خوانای بکاپ.
    fun buildJson(factures: List<FactureItem>, operators: List<OperatorItem>, exportedAt: String): String {
        val root = JSONObject()
        root.put("app", APP_NAME)
        root.put("type", BACKUP_TYPE)
        root.put("formatVersion", FORMAT_VERSION)
        root.put("exportedAt", exportedAt)
        root.put("count", factures.size)

        val array = JSONArray()
        for (f in factures) array.put(factureToJson(f))
        root.put("factures", array)

        val ops = JSONArray()
        for (o in operators) ops.put(operatorToJson(o))
        root.put("operators", ops)

        //indent = 2 -> a file a human can open and read.
        //indent = 2 -> فایلی که انسان می‌تواند باز کند و بخواند.
        return root.toString(2)
    }

    //One facture -> one JSON object. Keys are kept in field order and nulls stay visible
    //as JSON null, so the file always has the same shape.
    //هر فاکتور -> یک شیء JSON. کلیدها به ترتیب فیلدها می‌نشینند و null ها به‌صورت
    //JSON null می‌مانند تا شکل فایل همیشه یکسان باشد.
    private fun factureToJson(f: FactureItem): JSONObject = JSONObject().apply {
        put("CreateDate", f.CreateDate)
        put("Operator", f.Operator)
        putNullable("GamesName", f.GamesName)
        putNullable("Sub", f.Sub)
        put("Price", f.Price)
        put("PlayedTimeH", f.PlayedTimeH)
        put("PlayerCount", f.PlayerCount)
        putNullable("Players", f.Players)
        put("StartTime", f.StartTime)
        putNullable("PausedTime", f.PausedTime)
        putNullable("EndTime", f.EndTime)
        putNullable("Note", f.Note)
        putNullable("PayedTime", f.PayedTime)
        putNullable("PayedDate", f.PayedDate)
        put("PayedPrice", f.PayedPrice)
        put("Status", f.Status)
    }

    //One operator -> one JSON object. The prices that do not apply to the model are written
    //as JSON null, so the shape of an operator entry is always the same.
    //هر اپراتور -> یک شیء JSON. قیمت‌هایی که به مدل مربوط نیستند به‌صورت JSON null
    //نوشته می‌شوند تا شکلِ یک رکورد اپراتور همیشه یکسان باشد.
    private fun operatorToJson(o: OperatorItem): JSONObject = JSONObject().apply {
        put("Operator", o.Operator)
        put("Model", o.Model)
        put("CountPlayer", o.CountPlayer ?: 0)
        putNullableInt("CostByCountPlayer", o.CostByCountPlayer)
        putNullableInt("CostConsoleSingelController", o.CostConsoleSingelController)
        putNullableInt("CostConsoleTwoController", o.CostConsoleTwoController)
        putNullableInt("CostConsoleThreeController", o.CostConsoleThreeController)
        putNullableInt("CostConsoleFourController", o.CostConsoleFourController)
    }

    //put(name, null) would DELETE the key, so nulls are written as JSONObject.NULL instead.
    //put(name, null) کلید را حذف می‌کند؛ پس null ها را به‌جایش JSONObject.NULL می‌نویسیم.
    private fun JSONObject.putNullable(name: String, value: String?) {
        put(name, value ?: JSONObject.NULL)
    }

    //Same rule for nullable Int prices.
    //همان قانون برای قیمت‌های Intِ صفرپذیر.
    private fun JSONObject.putNullableInt(name: String, value: Int?) {
        put(name, value ?: JSONObject.NULL)
    }

    //------------------------------------------------------------------- import --

    //Read a whole file with a hard size cap, so a broken or hostile file cannot exhaust
    //memory. Returns null when the cap is hit or the stream fails.
    //خواندن کل فایل با سقف اندازهٔ ثابت تا فایل خراب یا مخرب نتواند حافظه را تمام کند.
    //اگر سقف رد شود یا خواندن شکست بخورد null برمی‌گردد.
    fun readCapped(input: InputStream): String? {
        val reader = java.io.InputStreamReader(input, Charsets.UTF_8)
        val buffer = CharArray(8192)
        val builder = StringBuilder()
        var total = 0
        return try {
            while (true) {
                val read = reader.read(buffer)
                if (read <= 0) break
                total += read
                if (total > MAX_CHARS) return null
                builder.append(buffer, 0, read)
            }
            builder.toString()
        } catch (e: Exception) {
            null
        }
    }

    //Parse the file text into factures + operators, or say exactly why it was refused.
    //پارس متن فایل به فاکتور و اپراتور، یا گفتن دقیقاً چرا رد شد.
    fun parse(text: String): ParseResult {

        val root = try {
            JSONObject(text)
        } catch (e: JSONException) {
            return ParseResult.Failure(BackupError.NOT_JSON)
        }

        if (root.optString("app") != APP_NAME || root.optString("type") != BACKUP_TYPE)
            return ParseResult.Failure(BackupError.NOT_OUR_FILE)

        //A newer format must be refused instead of being half-read.
        //نسخهٔ جدیدتر باید رد شود تا نیمه‌خوانده نشود.
        val version = root.opt("formatVersion")
        if (version !is Int || version != FORMAT_VERSION)
            return ParseResult.Failure(BackupError.UNSUPPORTED_VERSION)

        val array = root.opt("factures")
        if (array !is JSONArray) return ParseResult.Failure(BackupError.NOT_OUR_FILE)

        //The operators list rides along so another device can be set up from this file
        //alone; a file without it is not a backup of this format.
        //فهرست اپراتورها همراه فایل می‌آید تا فقط با همین فایل دستگاه دیگری راه‌اندازی
        //شود؛ فایل بدون آن، بکاپِ این قالب نیست.
        val opsArray = root.opt("operators")
        if (opsArray !is JSONArray) return ParseResult.Failure(BackupError.NOT_OUR_FILE)

        //Operators first (they are few), so a broken operator gets its own error code.
        //اول اپراتورها (تعدادشان کم است) تا اپراتور خراب کد خطای خودش را بگیرد.
        val operators = ArrayList<OperatorItem>(opsArray.length())
        val operatorNames = HashSet<String>()
        for (i in 0 until opsArray.length()) {
            val element = opsArray.opt(i)
            if (element !is JSONObject) return ParseResult.Failure(BackupError.BAD_OPERATOR, i)
            val operator = parseOperator(element)
                ?: return ParseResult.Failure(BackupError.BAD_OPERATOR, i)
            //The same name twice would create two rows with the same name.
            //تکرارِ یک نام دو ردیف با نام یکسان می‌سازد.
            if (!operatorNames.add(operator.Operator))
                return ParseResult.Failure(BackupError.BAD_OPERATOR, i)
            operators.add(operator)
        }

        val factures = ArrayList<FactureItem>(array.length())
        for (i in 0 until array.length()) {
            val element = array.opt(i)
            if (element !is JSONObject) return ParseResult.Failure(BackupError.BAD_FACTURE, i)
            when (val record = parseFacture(element)) {
                is RecordResult.Bad -> return ParseResult.Failure(record.error, i)
                is RecordResult.Ok -> factures.add(record.facture)
            }
        }

        return ParseResult.Success(factures, operators)
    }

    //One JSON object -> FactureItem, or the exact rule the record broke.
    //CreateDate, Operator and StartTime have no default in the table, so they are required;
    //everything else falls back to the same defaults the table uses.
    //یک شیء JSON -> FactureItem، یا دقیقاً قاعده‌ای که رکورد شکسته است.
    //CreateDate و Operator و StartTime در جدول پیش‌فرض ندارند، پس الزامی‌اند؛
    //بقیه همان پیش‌فرض‌های خودِ جدول را می‌گیرند.
    private fun parseFacture(o: JSONObject): RecordResult {

        val createDate = o.optString("CreateDate", "")
        val operator = o.optString("Operator", "")
        val startTime = o.optString("StartTime", "")
        if (createDate.isEmpty() || operator.isEmpty() || startTime.isEmpty())
            return RecordResult.Bad(BackupError.BAD_FACTURE)

        //Format layer first: the app reads these strings with fixed formats, so a value
        //that does not match is refused here while the file can still be explained -
        //never saved half-broken.
        //اول لایهٔ قالب: اپ این رشته‌ها را با قالب ثابت می‌خواند؛ مقدارِ هم‌خوان نباشد
        //همین‌جا رد می‌شود، آن‌هم جایی که هنوز می‌توان فایل را توضیح داد - هرگز
        //نیمه‌خراب ذخیره نمی‌شود.
        if (!validDate(createDate)) return RecordResult.Bad(BackupError.BAD_DATE_TIME)
        if (!validTime(startTime)) return RecordResult.Bad(BackupError.BAD_DATE_TIME)

        //A facture without an end time is still running; importing it would lock the
        //backup on this device forever (there is no way to delete a facture).
        //فاکتور بدون زمان پایان هنوز در حال اجراست؛ وارد کردنش بازیابی را روی این
        //دستگاه برای همیشه قفل می‌کند (حذف فاکتوری در کار نیست).
        val endTime = o.nullableString("EndTime")
        if (endTime == null) return RecordResult.Bad(BackupError.OPEN_FACTURE)
        if (!validTime(endTime)) return RecordResult.Bad(BackupError.BAD_DATE_TIME)

        //Payment stamps are write-only today, but they must still be well-formed.
        //مهرهای پرداخت فعلاً فقط نوشته می‌شوند، ولی باید درست‌شکل باشند.
        val payedTime = o.nullableString("PayedTime")
        if (payedTime != null && !validTime(payedTime)) return RecordResult.Bad(BackupError.BAD_DATE_TIME)
        val payedDate = o.nullableString("PayedDate")
        if (payedDate != null && !validDate(payedDate)) return RecordResult.Bad(BackupError.BAD_DATE_TIME)

        //PausedTime holds epoch milliseconds (StartPauseFacture) and ReplayPausedFacture
        //reads it with toLong(); a non-numeric value would crash the resume button.
        //PausedTime میلی‌ثانیهٔ epoch دارد (StartPauseFacture) و ReplayPausedFacture با
        //toLong() می‌خواندش؛ مقدار غیرعددی دکمهٔ ادامه را می‌شکند.
        val pausedTime = o.nullableString("PausedTime")
        if (pausedTime != null && pausedTime.toLongOrNull() == null)
            return RecordResult.Bad(BackupError.BAD_DATE_TIME)

        //PlayedTimeH is read by the app with toDouble(); a non-numeric value would crash
        //later, so it is rejected here where the problem can still be explained.
        //PlayedTimeH را اپ با toDouble() می‌خواند؛ مقدار غیرعددی بعداً کرش می‌دهد،
        //پس همین‌جا رد می‌شود جایی که هنوز می‌توان مشکل را توضیح داد.
        //toDoubleOrNull() also accepts "NaN"/"Infinity"/"1e999": those parse fine but
        //poison the weekly totals, so they are refused here too.
        //toDoubleOrNull() مقادیر «NaN»/«Infinity»/«1e999» را هم می‌پذیرد: قابل‌تحلیل‌اند
        //ولی جمع هفتگی را خراب می‌کنند، پس همین‌جا رد می‌شوند.
        val playedTimeH = o.optString("PlayedTimeH", "0")
        if (playedTimeH.toDoubleOrNull()?.isFinite() != true) return RecordResult.Bad(BackupError.BAD_FACTURE)

        val price = o.optInt("Price", 0)
        val playerCount = o.optInt("PlayerCount", 1)
        val payedPrice = o.optInt("PayedPrice", 0)
        if (price < 0 || payedPrice < 0) return RecordResult.Bad(BackupError.BAD_FACTURE)
        if (playerCount < 1) return RecordResult.Bad(BackupError.PLAYER_COUNT_INVALID)

        //Restoration contract: nothing unreasonably expensive, everything fully paid.
        //A single broken record refuses the WHOLE file - nothing half-healthy is saved.
        //قرارداد بازیابی: هیچ‌چیز غیرمنطقی گران نباشد، همه کاملاً پرداخت شده باشند.
        //یک رکورد خراب کلِ فایل را رد می‌کند - هیچ‌چیز نیمه‌سالم ذخیره نمی‌شود.
        if (price > MAX_FACTURE_PRICE) return RecordResult.Bad(BackupError.PRICE_TOO_HIGH)
        if (payedPrice != price) return RecordResult.Bad(BackupError.UNPAID_FACTURE)

        return RecordResult.Ok(
            FactureItem(
                //A fresh auto id; the file's own id (if any) is never reused.
                //id تازهٔ خودکار؛ شناسهٔ داخل فایل (اگر باشد) هرگز استفاده نمی‌شود.
                id = null,
                CreateDate = createDate,
                Operator = operator,
                GamesName = o.nullableString("GamesName"),
                Sub = o.nullableString("Sub"),
                Price = price,
                PlayedTimeH = playedTimeH,
                PlayerCount = playerCount,
                Players = o.nullableString("Players"),
                StartTime = startTime,
                PausedTime = pausedTime,
                EndTime = endTime,
                Note = o.nullableString("Note"),
                PayedTime = payedTime,
                PayedDate = payedDate,
                PayedPrice = payedPrice,
                Status = o.optBoolean("Status", false)
            )
        )
    }

    //One JSON object -> OperatorItem, or null when a key field is missing/wrong.
    //یک شیء JSON -> OperatorItem، یا null وقتی فیلد کلیدی غایب/اشتباه است.
    private fun parseOperator(o: JSONObject): OperatorItem? {

        val name = o.optString("Operator", "")
        val model = o.optString("Model", "")
        if (name.isEmpty()) return null

        //Model is a stored data key: only the two values the app itself writes count.
        //Model کلید ذخیره‌شدهٔ داده است: فقط دو مقداری که خودِ اپ می‌نویسد پذیرفته است.
        if (model != "بردگیم" && model != "کنسول") return null

        val countPlayer = o.optInt("CountPlayer", 0)
        if (countPlayer < 0) return null

        //CostCalculatorByOperator reads the applicable price with !!, so an operator
        //imported without it would crash the NEXT facture created on it. The price that
        //belongs to the model must therefore be present and non-negative.
        //CostCalculatorByOperator قیمتِ مربوط را با !! می‌خواند؛ اپراتوری که بدون آن
        //وارد شود فاکتور بعدیِ خودش را می‌شکند. پس قیمتِ متعلق به مدل باید حتماً
        //موجود و نامنفی باشد.
        val boardPrice = o.nullableInt("CostByCountPlayer")
        val consolePrices = listOf(
            o.nullableInt("CostConsoleSingelController"),
            o.nullableInt("CostConsoleTwoController"),
            o.nullableInt("CostConsoleThreeController"),
            o.nullableInt("CostConsoleFourController")
        )

        return if (model == "بردگیم") {
            if (boardPrice == null || boardPrice < 0) null
            else OperatorItem(
                Operator = name,
                Model = model,
                CountPlayer = countPlayer,
                CostByCountPlayer = boardPrice
            )
        } else {
            if (consolePrices.any { it == null || it < 0 }) null
            else OperatorItem(
                Operator = name,
                Model = model,
                CountPlayer = countPlayer,
                CostConsoleSingelController = consolePrices[0],
                CostConsoleTwoController = consolePrices[1],
                CostConsoleThreeController = consolePrices[2],
                CostConsoleFourController = consolePrices[3]
            )
        }
    }

    //Two-layer date check: the shape with a regex, then the real value with a non-lenient
    //parser, so both "2026-13-45" and "2026-1-5" are refused while "2026-01-05" passes.
    //چک دو لایه‌ای تاریخ: اول شکل با regex، بعد مقدار واقعی با پارسرِ سخت‌گیر تا هم
    //«2026-13-45» و هم «2026-1-5» رد شوند ولی «2026-01-05» پذیرفته شود.
    private fun validDate(value: String): Boolean {
        if (!Regex("""\d{4}-\d{2}-\d{2}""").matches(value)) return false
        return try {
            SimpleDateFormat("yyyy-MM-dd", Locale("en", "IR")).apply { isLenient = false }.parse(value) != null
        } catch (e: Exception) {
            false
        }
    }

    //Same two layers for HH:mm, so "25:00" and "9:5" are refused.
    //همان دو لایه برای HH:mm، تا «25:00» و «9:5» رد شوند.
    private fun validTime(value: String): Boolean {
        if (!Regex("""\d{2}:\d{2}""").matches(value)) return false
        return try {
            SimpleDateFormat("HH:mm", Locale("en", "IR")).apply { isLenient = false }.parse(value) != null
        } catch (e: Exception) {
            false
        }
    }

    //String field that may be missing or JSON null -> Kotlin null.
    //رشته‌ای که ممکن است غایب یا JSON null باشد -> null در Kotlin.
    private fun JSONObject.nullableString(name: String): String? {
        if (!has(name)) return null
        val value = opt(name)
        return if (value == null || value === JSONObject.NULL) null else value.toString()
    }

    //Int field that may be missing or JSON null -> Kotlin null; a value of the wrong type
    //(string, decimal, object) also becomes null so the caller can refuse the record.
    //عدد Int که ممکن است غایب یا JSON null باشد -> null در Kotlin؛ مقدارِ نوعِ اشتباه
    //(رشته، اعشار، شیء) هم null می‌شود تا خواننده بتواند رکورد را رد کند.
    private fun JSONObject.nullableInt(name: String): Int? {
        if (!has(name)) return null
        val value = opt(name)
        if (value == null || value === JSONObject.NULL) return null
        return if (value is Int) value else null
    }
}
