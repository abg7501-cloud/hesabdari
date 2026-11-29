package com.example.hesabdari

import android.app.AlertDialog
import android.content.ContentValues
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.graphics.Typeface
import android.os.Bundle
import android.text.InputType
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

class Db(c: AppCompatActivity) : SQLiteOpenHelper(c, "hesabdari.db", null, 3) {
    override fun onCreate(d: SQLiteDatabase) {
        d.execSQL("""CREATE TABLE contacts(
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            name TEXT NOT NULL,
            phone TEXT,
            address TEXT,
            kind TEXT
        )""")
        d.execSQL("""CREATE TABLE items(
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            name TEXT NOT NULL,
            code TEXT,
            buy INTEGER DEFAULT 0,
            sell INTEGER DEFAULT 0,
            stock REAL DEFAULT 0,
            unit TEXT DEFAULT 'عدد'
        )""")
        d.execSQL("""CREATE TABLE invoices(
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            kind TEXT,
            party TEXT,
            total INTEGER,
            created TEXT DEFAULT CURRENT_TIMESTAMP
        )""")
        d.execSQL("""CREATE TABLE invoice_lines(
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            invoice_id INTEGER,
            item_id INTEGER,
            item_name TEXT,
            qty REAL,
            price INTEGER,
            line_total INTEGER
        )""")
        d.execSQL("""CREATE TABLE cash(
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            kind TEXT,
            title TEXT,
            party TEXT,
            amount INTEGER,
            created TEXT DEFAULT CURRENT_TIMESTAMP
        )""")
        d.execSQL("""CREATE TABLE checks(
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            kind TEXT,
            party TEXT,
            number TEXT,
            amount INTEGER,
            due TEXT,
            status TEXT DEFAULT 'در انتظار'
        )""")
        d.execSQL("""CREATE TABLE installments(
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            title TEXT,
            amount INTEGER,
            due TEXT,
            status TEXT DEFAULT 'باز'
        )""")
    }

    override fun onUpgrade(d: SQLiteDatabase, old: Int, now: Int) {
        if (old < 2) {
            d.execSQL("""CREATE TABLE IF NOT EXISTS invoice_lines(
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                invoice_id INTEGER,
                item_id INTEGER,
                item_name TEXT,
                qty REAL,
                price INTEGER,
                line_total INTEGER
            )""")
            d.execSQL("""CREATE TABLE IF NOT EXISTS checks(
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                kind TEXT,
                party TEXT,
                number TEXT,
                amount INTEGER,
                due TEXT,
                status TEXT DEFAULT 'در انتظار'
            )""")
            d.execSQL("""CREATE TABLE IF NOT EXISTS installments(
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                title TEXT,
                amount INTEGER,
                due TEXT,
                status TEXT DEFAULT 'باز'
            )""")
        }
        if (old < 3) {
            // reserved for future schema changes
        }
    }
}

class MainActivity : AppCompatActivity() {
    private lateinit var db: Db
    private lateinit var body: LinearLayout
    private val dark = 0xFF19372D.toInt()
    private val bg = 0xFFF4F7F5.toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        db = Db(this)
        window.decorView.layoutDirection = View.LAYOUT_DIRECTION_RTL
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(16, 24, 16, 12)
            setBackgroundColor(bg)
        }
        root.addView(txt("حسابداری حرفه‌ای من", 24, true))
        root.addView(txt("نسخه آفلاین • واحد پول: ریال", 13, false))
        body = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        root.addView(
            ScrollView(this).apply { addView(body) },
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
        )
        setContentView(root)
        home()
    }

    private fun txt(s: String, size: Int = 15, bold: Boolean = false) = TextView(this).apply {
        text = s
        textSize = size.toFloat()
        setTextColor(dark)
        setPadding(6, 10, 6, 10)
        if (bold) setTypeface(null, Typeface.BOLD)
    }

    private fun sectionTitle(s: String) = txt(s, 20, true)

    private fun btn(s: String, f: () -> Unit) {
        body.addView(
            Button(this).apply {
                text = s
                isAllCaps = false
                textSize = 14f
                setOnClickListener { f() }
            },
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = 6 }
        )
    }

    private fun field(hint: String, inputType: Int = InputType.TYPE_CLASS_TEXT) =
        EditText(this).apply {
            this.hint = hint
            textSize = 16f
            this.inputType = inputType
            setPadding(12, 14, 12, 14)
        }

    private fun ask(
        title: String,
        hints: List<String>,
        inputTypes: List<Int>? = null,
        done: (List<String>) -> Unit
    ) {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(20, 8, 20, 8)
        }
        val inputs = hints.mapIndexed { i, h ->
            val t = inputTypes?.getOrNull(i) ?: InputType.TYPE_CLASS_TEXT
            field(h, t).also { box.addView(it) }
        }
        AlertDialog.Builder(this)
            .setTitle(title)
            .setView(box)
            .setPositiveButton("ذخیره") { _, _ ->
                done(inputs.map { it.text.toString().trim() })
            }
            .setNegativeButton("انصراف", null)
            .show()
    }

    private fun toast(s: String) =
        Toast.makeText(this, s, Toast.LENGTH_LONG).show()

    private fun confirm(title: String, msg: String, onYes: () -> Unit) {
        AlertDialog.Builder(this)
            .setTitle(title)
            .setMessage(msg)
            .setPositiveButton("بله") { _, _ -> onYes() }
            .setNegativeButton("خیر", null)
            .show()
    }

    // ───────────────────────── Home ─────────────────────────
    private fun home() {
        body.removeAllViews()
        body.addView(sectionTitle("داشبورد"))
        val d = db.readableDatabase
        fun sum(q: String): Long =
            d.rawQuery(q, null).use { if (it.moveToFirst()) it.getLong(0) else 0L }

        val itemCount = sum("SELECT COUNT(*) FROM items")
        val contactCount = sum("SELECT COUNT(*) FROM contacts")
        val invoiceCount = sum("SELECT COUNT(*) FROM invoices")
        val stockSum = sum("SELECT CAST(COALESCE(SUM(stock),0) AS INTEGER) FROM items")
        val openChecks = sum("SELECT COUNT(*) FROM checks WHERE status='در انتظار'")
        val openInstall = sum("SELECT COUNT(*) FROM installments WHERE status='باز'")

        body.addView(txt("کالا: $itemCount   |   مخاطب: $contactCount   |   فاکتور: $invoiceCount"))
        body.addView(txt("مجموع موجودی (تعداد): $stockSum"))
        body.addView(txt("چک در انتظار: $openChecks   |   قسط باز: $openInstall"))

        btn("مدیریت کالا و انبار", ::items)
        btn("مخاطبین و طرف‌حساب‌ها", ::contacts)
        btn("فاکتور خرید") { invoice("خرید") }
        btn("فاکتور فروش") { invoice("فروش") }
        btn("درآمد و هزینه", ::cash)
        btn("چک‌ها", ::checks)
        btn("اقساط", ::installments)
        btn("گزارش‌های مالی", ::reports)
        btn("لیست فاکتورها", ::invoiceList)
        btn("پشتیبان‌گیری و راهنما", ::backupInfo)
    }

    // ───────────────────────── Items ─────────────────────────
    private fun items() {
        body.removeAllViews()
        body.addView(sectionTitle("کالاها و موجودی"))

        btn("افزودن کالا") {
            ask(
                "کالای جدید",
                listOf("نام کالا", "کد کالا", "قیمت خرید به ریال", "قیمت فروش به ریال", "موجودی اولیه", "واحد"),
                listOf(
                    InputType.TYPE_CLASS_TEXT,
                    InputType.TYPE_CLASS_TEXT,
                    InputType.TYPE_CLASS_NUMBER,
                    InputType.TYPE_CLASS_NUMBER,
                    InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL,
                    InputType.TYPE_CLASS_TEXT
                )
            ) { v ->
                if (v[0].isBlank()) {
                    toast("نام کالا الزامی است")
                    return@ask
                }
                val buy = v[2].toLongOrNull() ?: 0L
                val sell = v[3].toLongOrNull() ?: 0L
                val stock = v[4].toDoubleOrNull() ?: 0.0
                if (buy < 0 || sell < 0 || stock < 0 || !stock.isFinite()) {
                    toast("مقادیر عددی نامعتبر است")
                    return@ask
                }
                db.writableDatabase.execSQL(
                    "INSERT INTO items(name,code,buy,sell,stock,unit) VALUES(?,?,?,?,?,?)",
                    arrayOf(v[0], v[1], buy, sell, stock, v[5].ifBlank { "عدد" })
                )
                toast("کالا ثبت شد")
                items()
            }
        }

        val c = db.readableDatabase.rawQuery(
            "SELECT id,name,code,buy,sell,stock,unit FROM items ORDER BY name", null
        )
        if (!c.moveToFirst()) {
            body.addView(txt("هنوز کالایی ثبت نشده است."))
        } else {
            do {
                val id = c.getLong(0)
                val name = c.getString(1)
                val code = c.getString(2) ?: "-"
                val buy = c.getLong(3)
                val sell = c.getLong(4)
                val stock = c.getDouble(5)
                val unit = c.getString(6) ?: "عدد"
                val row = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(8, 6, 8, 6)
                    setBackgroundColor(0xFFFFFFFF.toInt())
                }
                row.addView(txt("$name  (کد: $code)", 15, true))
                row.addView(txt("موجودی: $stock $unit  |  خرید: $buy  |  فروش: $sell ریال"))
                val actions = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
                actions.addView(Button(this).apply {
                    text = "حذف"
                    isAllCaps = false
                    textSize = 12f
                    setOnClickListener {
                        confirm("حذف کالا", "آیا «$name» حذف شود؟ (در صورت استفاده در فاکتور، ردیف‌ها باقی می‌مانند)") {
                            db.writableDatabase.execSQL("DELETE FROM items WHERE id=?", arrayOf(id))
                            toast("حذف شد")
                            items()
                        }
                    }
                })
                row.addView(actions)
                body.addView(row, LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = 8 })
            } while (c.moveToNext())
        }
        c.close()
        btn("بازگشت", ::home)
    }

    // ───────────────────────── Contacts ─────────────────────────
    private fun contacts() {
        body.removeAllViews()
        body.addView(sectionTitle("مخاطبین"))

        btn("افزودن مخاطب") {
            ask(
                "مخاطب جدید",
                listOf("نام شخص یا شرکت", "شماره تماس", "نشانی", "نوع: مشتری / فروشنده / هر دو")
            ) { v ->
                if (v[0].isBlank()) {
                    toast("نام الزامی است")
                    return@ask
                }
                db.writableDatabase.execSQL(
                    "INSERT INTO contacts(name,phone,address,kind) VALUES(?,?,?,?)",
                    v.toTypedArray()
                )
                toast("مخاطب ثبت شد")
                contacts()
            }
        }

        val search = field("جستجوی نام")
        body.addView(search)
        val listBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        body.addView(listBox)

        fun refreshList(term: String) {
            listBox.removeAllViews()
            val c = db.readableDatabase.rawQuery(
                "SELECT id,name,phone,address,kind FROM contacts WHERE name LIKE ? ORDER BY name",
                arrayOf("%$term%")
            )
            if (!c.moveToFirst()) {
                listBox.addView(txt(if (term.isBlank()) "هنوز مخاطبی ثبت نشده." else "نتیجه‌ای یافت نشد."))
            } else {
                do {
                    val id = c.getLong(0)
                    val name = c.getString(1)
                    val phone = c.getString(2) ?: ""
                    val address = c.getString(3) ?: ""
                    val kind = c.getString(4) ?: ""
                    val row = LinearLayout(this).apply {
                        orientation = LinearLayout.VERTICAL
                        setPadding(8, 6, 8, 6)
                        setBackgroundColor(0xFFFFFFFF.toInt())
                    }
                    row.addView(txt(name, 15, true))
                    row.addView(txt("تلفن: $phone  |  $kind"))
                    if (address.isNotBlank()) row.addView(txt("نشانی: $address", 13))
                    row.addView(Button(this).apply {
                        text = "حذف"
                        isAllCaps = false
                        textSize = 12f
                        setOnClickListener {
                            confirm("حذف مخاطب", "آیا «$name» حذف شود؟") {
                                db.writableDatabase.execSQL("DELETE FROM contacts WHERE id=?", arrayOf(id))
                                toast("حذف شد")
                                refreshList(search.text.toString())
                            }
                        }
                    })
                    listBox.addView(row, LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { bottomMargin = 8 })
                } while (c.moveToNext())
            }
            c.close()
        }

        btn("جستجو") { refreshList(search.text.toString()) }
        refreshList("")
        btn("بازگشت", ::home)
    }

    // ───────────────────────── Invoice ─────────────────────────
    private data class InvoiceLine(
        val itemId: Long,
        val name: String,
        val qty: Double,
        val price: Long
    ) {
        val total: Long
            get() {
                val t = qty * price
                return if (t.isFinite() && t <= Long.MAX_VALUE) t.toLong() else 0L
            }
    }

    private fun invoice(kind: String) {
        val d = db.writableDatabase
        val available = mutableListOf<Triple<Long, String, Double>>()
        d.rawQuery("SELECT id,name,stock FROM items ORDER BY name", null).use { c ->
            while (c.moveToNext()) {
                available.add(Triple(c.getLong(0), c.getString(1), c.getDouble(2)))
            }
        }
        if (available.isEmpty()) {
            AlertDialog.Builder(this)
                .setMessage("ابتدا حداقل یک کالا ثبت کنید.")
                .setPositiveButton("باشه", null)
                .show()
            return
        }

        ask("فاکتور $kind", listOf("نام خریدار / فروشنده")) { partyList ->
            val party = partyList[0]
            if (party.isBlank()) {
                toast("نام طرف حساب الزامی است")
                return@ask
            }
            val checked = BooleanArray(available.size)
            AlertDialog.Builder(this)
                .setTitle("انتخاب کالاها (چند انتخابی)")
                .setMultiChoiceItems(
                    available.map { it.second }.toTypedArray(),
                    checked
                ) { _, which, isChecked -> checked[which] = isChecked }
                .setPositiveButton("ادامه") { _, _ ->
                    val selected = available.indices.filter { checked[it] }.map { available[it] }
                    if (selected.isEmpty()) {
                        toast("حداقل یک کالا انتخاب کنید")
                        return@setPositiveButton
                    }
                    val lines = mutableListOf<InvoiceLine>()
                    fun enterLine(index: Int) {
                        if (index >= selected.size) {
                            val total = lines.sumOf { it.total }
                            if (total <= 0) {
                                toast("مبلغ فاکتور معتبر نیست")
                                return
                            }
                            d.beginTransaction()
                            try {
                                val header = ContentValues().apply {
                                    put("kind", kind)
                                    put("party", party)
                                    put("total", total)
                                }
                                val invoiceId = d.insertOrThrow("invoices", null, header)
                                for (line in lines) {
                                    val values = ContentValues().apply {
                                        put("invoice_id", invoiceId)
                                        put("item_id", line.itemId)
                                        put("item_name", line.name)
                                        put("qty", line.qty)
                                        put("price", line.price)
                                        put("line_total", line.total)
                                    }
                                    d.insertOrThrow("invoice_lines", null, values)
                                    val delta = if (kind == "خرید") line.qty else -line.qty
                                    d.execSQL(
                                        "UPDATE items SET stock = stock + ? WHERE id = ?",
                                        arrayOf(delta, line.itemId)
                                    )
                                }
                                d.setTransactionSuccessful()
                                toast("فاکتور $kind با ${lines.size} قلم ثبت شد\nمبلغ: $total ریال")
                            } catch (e: Exception) {
                                toast("ثبت فاکتور انجام نشد: ${e.message ?: "خطای نامشخص"}")
                            } finally {
                                d.endTransaction()
                            }
                            home()
                            return
                        }
                        val item = selected[index]
                        val defaultPrice = d.rawQuery(
                            "SELECT ${if (kind == "خرید") "buy" else "sell"} FROM items WHERE id=?",
                            arrayOf(item.first.toString())
                        ).use { c -> if (c.moveToFirst()) c.getLong(0).toString() else "0" }

                        ask(
                            "ردیف ${index + 1}: ${item.second}",
                            listOf(
                                "تعداد (موجودی فعلی: ${item.third})",
                                "قیمت واحد به ریال (پیشنهادی: $defaultPrice)"
                            ),
                            listOf(
                                InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL,
                                InputType.TYPE_CLASS_NUMBER
                            )
                        ) { v ->
                            val qty = v[0].toDoubleOrNull() ?: 0.0
                            val price = v[1].toLongOrNull() ?: -1L
                            val lineTotal = qty * price.toDouble()
                            if (!qty.isFinite() || qty <= 0 || price < 0 ||
                                !lineTotal.isFinite() || lineTotal > Long.MAX_VALUE.toDouble()
                            ) {
                                toast("تعداد و قیمت را درست وارد کنید")
                                return@ask
                            }
                            if (kind == "فروش" && qty > item.third + 1e-9) {
                                toast("موجودی «${item.second}» کافی نیست")
                                return@ask
                            }
                            lines.add(InvoiceLine(item.first, item.second, qty, price))
                            enterLine(index + 1)
                        }
                    }
                    enterLine(0)
                }
                .setNegativeButton("انصراف", null)
                .show()
        }
    }

    // ───────────────────────── Cash ─────────────────────────
    private fun cash() {
        body.removeAllViews()
        body.addView(sectionTitle("درآمد و هزینه"))

        btn("ثبت درآمد یا هزینه") {
            AlertDialog.Builder(this)
                .setTitle("نوع تراکنش")
                .setItems(arrayOf("درآمد", "هزینه")) { _, i ->
                    val kind = if (i == 0) "درآمد" else "هزینه"
                    ask(
                        "ثبت $kind",
                        listOf("شرح", "نام طرف حساب (اختیاری)", "مبلغ به ریال"),
                        listOf(
                            InputType.TYPE_CLASS_TEXT,
                            InputType.TYPE_CLASS_TEXT,
                            InputType.TYPE_CLASS_NUMBER
                        )
                    ) { v ->
                        val amount = v[2].toLongOrNull() ?: 0L
                        if (v[0].isBlank() || amount <= 0) {
                            toast("شرح و مبلغ معتبر الزامی است")
                            return@ask
                        }
                        db.writableDatabase.execSQL(
                            "INSERT INTO cash(kind,title,party,amount) VALUES(?,?,?,?)",
                            arrayOf(kind, v[0], v[1], amount)
                        )
                        toast("$kind ثبت شد")
                        cash()
                    }
                }
                .show()
        }

        val c = db.readableDatabase.rawQuery(
            "SELECT id,kind,title,party,amount,created FROM cash ORDER BY id DESC LIMIT 50", null
        )
        if (!c.moveToFirst()) {
            body.addView(txt("هنوز تراکنشی ثبت نشده است."))
        } else {
            body.addView(txt("۵۰ مورد اخیر:", 14, true))
            do {
                val id = c.getLong(0)
                val kind = c.getString(1)
                val title = c.getString(2)
                val party = c.getString(3) ?: ""
                val amount = c.getLong(4)
                val created = c.getString(5) ?: ""
                val row = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(8, 6, 8, 6)
                    setBackgroundColor(0xFFFFFFFF.toInt())
                }
                row.addView(txt("$kind — $title", 15, true))
                row.addView(txt("$amount ریال  |  $party  |  $created", 13))
                row.addView(Button(this).apply {
                    text = "حذف"
                    isAllCaps = false
                    textSize = 12f
                    setOnClickListener {
                        confirm("حذف تراکنش", "آیا این تراکنش حذف شود؟") {
                            db.writableDatabase.execSQL("DELETE FROM cash WHERE id=?", arrayOf(id))
                            toast("حذف شد")
                            cash()
                        }
                    }
                })
                body.addView(row, LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = 8 })
            } while (c.moveToNext())
        }
        c.close()
        btn("بازگشت", ::home)
    }

    // ───────────────────────── Checks ─────────────────────────
    private fun checks() {
        body.removeAllViews()
        body.addView(sectionTitle("چک‌ها"))

        btn("ثبت چک") {
            ask(
                "چک جدید",
                listOf("دریافتی یا پرداختی", "نام طرف حساب", "شماره چک", "مبلغ به ریال", "تاریخ سررسید"),
                listOf(
                    InputType.TYPE_CLASS_TEXT,
                    InputType.TYPE_CLASS_TEXT,
                    InputType.TYPE_CLASS_TEXT,
                    InputType.TYPE_CLASS_NUMBER,
                    InputType.TYPE_CLASS_TEXT
                )
            ) { v ->
                val amount = v[3].toLongOrNull() ?: 0L
                if (v[0].isBlank() || v[1].isBlank() || amount <= 0) {
                    toast("نوع، طرف حساب و مبلغ معتبر الزامی است")
                    return@ask
                }
                db.writableDatabase.execSQL(
                    "INSERT INTO checks(kind,party,number,amount,due) VALUES(?,?,?,?,?)",
                    arrayOf(v[0], v[1], v[2], amount, v[4])
                )
                toast("چک ثبت شد")
                checks()
            }
        }

        val c = db.readableDatabase.rawQuery(
            "SELECT id,kind,party,number,amount,due,status FROM checks ORDER BY id DESC", null
        )
        if (!c.moveToFirst()) {
            body.addView(txt("چکی ثبت نشده است."))
        } else {
            do {
                val id = c.getLong(0)
                val kind = c.getString(1)
                val party = c.getString(2)
                val number = c.getString(3) ?: ""
                val amount = c.getLong(4)
                val due = c.getString(5) ?: ""
                val status = c.getString(6) ?: "در انتظار"
                val row = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(8, 6, 8, 6)
                    setBackgroundColor(0xFFFFFFFF.toInt())
                }
                row.addView(txt("$kind | $party", 15, true))
                row.addView(txt("شماره: $number  |  $amount ریال  |  سررسید: $due"))
                row.addView(txt("وضعیت: $status", 14, true))
                val actions = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
                if (status == "در انتظار") {
                    actions.addView(Button(this).apply {
                        text = "تسویه"
                        isAllCaps = false
                        textSize = 12f
                        setOnClickListener {
                            db.writableDatabase.execSQL(
                                "UPDATE checks SET status='تسویه شده' WHERE id=?",
                                arrayOf(id)
                            )
                            toast("وضعیت به تسویه شده تغییر کرد")
                            checks()
                        }
                    })
                }
                actions.addView(Button(this).apply {
                    text = "حذف"
                    isAllCaps = false
                    textSize = 12f
                    setOnClickListener {
                        confirm("حذف چک", "آیا این چک حذف شود؟") {
                            db.writableDatabase.execSQL("DELETE FROM checks WHERE id=?", arrayOf(id))
                            toast("حذف شد")
                            checks()
                        }
                    }
                })
                row.addView(actions)
                body.addView(row, LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = 8 })
            } while (c.moveToNext())
        }
        c.close()
        btn("بازگشت", ::home)
    }

    // ───────────────────────── Installments ─────────────────────────
    private fun installments() {
        body.removeAllViews()
        body.addView(sectionTitle("اقساط"))

        btn("ثبت قسط") {
            ask(
                "قسط جدید",
                listOf("عنوان / طرف حساب", "مبلغ به ریال", "تاریخ سررسید"),
                listOf(
                    InputType.TYPE_CLASS_TEXT,
                    InputType.TYPE_CLASS_NUMBER,
                    InputType.TYPE_CLASS_TEXT
                )
            ) { v ->
                val amount = v[1].toLongOrNull() ?: 0L
                if (v[0].isBlank() || amount <= 0) {
                    toast("عنوان و مبلغ معتبر الزامی است")
                    return@ask
                }
                db.writableDatabase.execSQL(
                    "INSERT INTO installments(title,amount,due) VALUES(?,?,?)",
                    arrayOf(v[0], amount, v[2])
                )
                toast("قسط ثبت شد")
                installments()
            }
        }

        val c = db.readableDatabase.rawQuery(
            "SELECT id,title,amount,due,status FROM installments ORDER BY due", null
        )
        if (!c.moveToFirst()) {
            body.addView(txt("قسطی ثبت نشده است."))
        } else {
            do {
                val id = c.getLong(0)
                val title = c.getString(1)
                val amount = c.getLong(2)
                val due = c.getString(3) ?: ""
                val status = c.getString(4) ?: "باز"
                val row = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(8, 6, 8, 6)
                    setBackgroundColor(0xFFFFFFFF.toInt())
                }
                row.addView(txt(title, 15, true))
                row.addView(txt("$amount ریال  |  سررسید: $due  |  $status"))
                val actions = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
                if (status == "باز") {
                    actions.addView(Button(this).apply {
                        text = "پرداخت شد"
                        isAllCaps = false
                        textSize = 12f
                        setOnClickListener {
                            db.writableDatabase.execSQL(
                                "UPDATE installments SET status='پرداخت شده' WHERE id=?",
                                arrayOf(id)
                            )
                            toast("وضعیت به پرداخت شده تغییر کرد")
                            installments()
                        }
                    })
                }
                actions.addView(Button(this).apply {
                    text = "حذف"
                    isAllCaps = false
                    textSize = 12f
                    setOnClickListener {
                        confirm("حذف قسط", "آیا این قسط حذف شود؟") {
                            db.writableDatabase.execSQL(
                                "DELETE FROM installments WHERE id=?",
                                arrayOf(id)
                            )
                            toast("حذف شد")
                            installments()
                        }
                    }
                })
                row.addView(actions)
                body.addView(row, LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = 8 })
            } while (c.moveToNext())
        }
        c.close()
        btn("بازگشت", ::home)
    }

    // ───────────────────────── Reports ─────────────────────────
    private fun reports() {
        body.removeAllViews()
        body.addView(sectionTitle("گزارش مالی"))
        val d = db.readableDatabase
        fun total(q: String) =
            d.rawQuery(q, null).use { if (it.moveToFirst()) it.getLong(0) else 0L }

        val inc = total("SELECT COALESCE(SUM(amount),0) FROM cash WHERE kind='درآمد'")
        val exp = total("SELECT COALESCE(SUM(amount),0) FROM cash WHERE kind='هزینه'")
        val buy = total("SELECT COALESCE(SUM(total),0) FROM invoices WHERE kind='خرید'")
        val sell = total("SELECT COALESCE(SUM(total),0) FROM invoices WHERE kind='فروش'")
        val openCheckAmount = total("SELECT COALESCE(SUM(amount),0) FROM checks WHERE status='در انتظار'")
        val openInstallAmount = total("SELECT COALESCE(SUM(amount),0) FROM installments WHERE status='باز'")

        body.addView(txt("درآمد ثبت‌شده: $inc ریال", 15, true))
        body.addView(txt("هزینه ثبت‌شده: $exp ریال", 15, true))
        body.addView(txt("مانده درآمد − هزینه: ${inc - exp} ریال"))
        body.addView(txt("──────────────"))
        body.addView(txt("مجموع فاکتور خرید: $buy ریال"))
        body.addView(txt("مجموع فاکتور فروش: $sell ریال"))
        body.addView(txt("تفاوت فروش − خرید: ${sell - buy} ریال"))
        body.addView(txt("──────────────"))
        body.addView(txt("جمع چک‌های در انتظار: $openCheckAmount ریال"))
        body.addView(txt("جمع اقساط باز: $openInstallAmount ریال"))
        body.addView(txt("──────────────"))
        body.addView(
            txt(
                "توجه: این گزارش ساده است و سود واقعی کالا با روش بهای تمام‌شده محاسبه نمی‌شود. " +
                    "برای استفاده مالی واقعی، محاسبات را با دقت بررسی کنید.",
                13
            )
        )
        btn("بازگشت", ::home)
    }

    // ───────────────────────── Invoice list ─────────────────────────
    private fun invoiceList() {
        body.removeAllViews()
        body.addView(sectionTitle("لیست فاکتورها"))

        val c = db.readableDatabase.rawQuery(
            """SELECT i.id, i.kind, i.party, i.total, i.created,
                      (SELECT COUNT(*) FROM invoice_lines l WHERE l.invoice_id = i.id)
               FROM invoices i ORDER BY i.id DESC LIMIT 100""",
            null
        )
        if (!c.moveToFirst()) {
            body.addView(txt("فاکتوری ثبت نشده است."))
        } else {
            do {
                val id = c.getLong(0)
                val kind = c.getString(1)
                val party = c.getString(2)
                val total = c.getLong(3)
                val created = c.getString(4) ?: ""
                val lineCount = c.getInt(5)
                val row = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(8, 6, 8, 6)
                    setBackgroundColor(0xFFFFFFFF.toInt())
                }
                row.addView(txt("فاکتور $kind #$id — $party", 15, true))
                row.addView(txt("$total ریال  |  $lineCount قلم  |  $created", 13))
                row.addView(Button(this).apply {
                    text = "مشاهده ردیف‌ها"
                    isAllCaps = false
                    textSize = 12f
                    setOnClickListener { showInvoiceLines(id, kind, party) }
                })
                body.addView(row, LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = 8 })
            } while (c.moveToNext())
        }
        c.close()
        btn("بازگشت", ::home)
    }

    private fun showInvoiceLines(invoiceId: Long, kind: String, party: String) {
        body.removeAllViews()
        body.addView(sectionTitle("فاکتور $kind — $party"))
        val c = db.readableDatabase.rawQuery(
            "SELECT item_name, qty, price, line_total FROM invoice_lines WHERE invoice_id=? ORDER BY id",
            arrayOf(invoiceId.toString())
        )
        var sum = 0L
        if (!c.moveToFirst()) {
            body.addView(txt("ردیفی یافت نشد."))
        } else {
            do {
                val name = c.getString(0)
                val qty = c.getDouble(1)
                val price = c.getLong(2)
                val lineTotal = c.getLong(3)
                sum += lineTotal
                body.addView(txt("$name  ×  $qty  @ $price = $lineTotal ریال"))
            } while (c.moveToNext())
            body.addView(txt("جمع: $sum ریال", 16, true))
        }
        c.close()
        btn("بازگشت به لیست فاکتورها", ::invoiceList)
        btn("بازگشت به داشبورد", ::home)
    }

    // ───────────────────────── Backup / Help ─────────────────────────
    private fun backupInfo() {
        AlertDialog.Builder(this)
            .setTitle("پشتیبان‌گیری و راهنما")
            .setMessage(
                "اطلاعات در پایگاه‌داده محلی برنامه (hesabdari.db) ذخیره می‌شوند.\n\n" +
                    "• این نسخه ابزار درون‌برنامه‌ای خروجی/بازیابی فایل ندارد.\n" +
                    "• قبل از حذف برنامه یا پاک کردن داده‌ها، از اطلاعات مهم خود نسخهٔ پشتیبان بگیرید " +
                    "(از طریق Android Studio یا ابزارهای پشتیبان‌گیری سیستم).\n" +
                    "• این برنامه آزمایشی است و برای حسابداری رسمی و مالی واقعی تأیید نشده است.\n" +
                    "• نسخه فعلی: 1.1.0 (دیباگ)"
            )
            .setPositiveButton("متوجه شدم", null)
            .show()
    }
}
