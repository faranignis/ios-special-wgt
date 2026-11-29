package com.ios26.widgets

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Bundle
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.io.File
import kotlin.math.max

/** Layar pengaturan: pilih & urutkan kartu, lokasi cuaca, catatan, foto. */
class MainActivity : Activity() {

    private lateinit var order: MutableList<Card>
    private lateinit var enabled: MutableSet<Card>
    private lateinit var listBox: LinearLayout

    private fun dp(v: Int): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), resources.displayMetrics).toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        order = Prefs.order(this).toMutableList()
        enabled = Prefs.enabledSet(this).toMutableSet()

        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.setPadding(dp(20), dp(48), dp(20), dp(32))

        root.addView(title("iOS 26 Widgets"))
        root.addView(body("Widget bertumpuk ala iOS 26. Tambahkan ke layar utama, lalu geser ke atas/bawah pada widget untuk berganti kartu."))

        root.addView(section("Tambah ke layar utama"))
        val row = LinearLayout(this)
        row.orientation = LinearLayout.HORIZONTAL
        row.addView(button("Widget kecil (2×2)") { pin(SmallProvider::class.java) }, weight())
        row.addView(button("Widget lebar (4×2)") { pin(WideProvider::class.java) }, weight())
        root.addView(row)
        root.addView(body("Jika tombol tidak memunculkan dialog, tekan lama layar utama → Widget → iOS 26 Widgets."))

        root.addView(section("Kartu dalam tumpukan"))
        listBox = LinearLayout(this)
        listBox.orientation = LinearLayout.VERTICAL
        root.addView(listBox)
        rebuildList()

        root.addView(section("Lokasi cuaca"))
        val city = EditText(this)
        city.setText(Prefs.city(this))
        city.setSingleLine(true)
        root.addView(city)
        root.addView(button("Cari & simpan kota") {
            val q = city.text.toString().trim()
            if (q.isEmpty()) return@button
            Toast.makeText(this, "Mencari…", Toast.LENGTH_SHORT).show()
            Thread {
                val r = WeatherRepo.geocode(q)
                runOnUiThread {
                    if (r == null) {
                        Toast.makeText(this, "Kota tidak ditemukan / tidak ada internet", Toast.LENGTH_LONG).show()
                    } else {
                        Prefs.setLocation(this, r.first, r.second, r.third)
                        city.setText(r.first)
                        Toast.makeText(this, "Lokasi: ${r.first}", Toast.LENGTH_SHORT).show()
                        Ticker.refreshAll(this)
                    }
                }
            }.start()
        })

        root.addView(section("Catatan"))
        val note = EditText(this)
        note.setText(Prefs.note(this))
        note.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
        note.minLines = 3
        note.gravity = Gravity.TOP
        note.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, st: Int, c: Int, a: Int) {}
            override fun onTextChanged(s: CharSequence?, st: Int, b: Int, c: Int) {}
            override fun afterTextChanged(s: Editable?) {
                Prefs.setNote(this@MainActivity, s?.toString() ?: "")
                Ticker.refreshAll(this@MainActivity)
            }
        })
        root.addView(note)

        root.addView(section("Foto"))
        root.addView(button("Pilih foto untuk kartu Foto") {
            val i = Intent(Intent.ACTION_OPEN_DOCUMENT)
            i.addCategory(Intent.CATEGORY_OPENABLE)
            i.type = "image/*"
            startActivityForResult(i, REQ_PHOTO)
        })

        val sv = ScrollView(this)
        sv.addView(root)
        setContentView(sv)
    }

    private fun weight() = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)

    private fun title(s: String) = TextView(this).apply {
        text = s; setTextSize(TypedValue.COMPLEX_UNIT_SP, 30f)
        typeface = android.graphics.Typeface.DEFAULT_BOLD
    }

    private fun body(s: String) = TextView(this).apply {
        text = s; setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f); alpha = 0.7f
        setPadding(0, dp(6), 0, dp(6))
    }

    private fun section(s: String) = TextView(this).apply {
        text = s; setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
        typeface = android.graphics.Typeface.DEFAULT_BOLD
        setPadding(0, dp(24), 0, dp(6))
    }

    private fun button(label: String, onClick: () -> Unit) = Button(this).apply {
        text = label
        isAllCaps = false
        setOnClickListener { onClick() }
    }

    private fun persist() {
        Prefs.save(this, order, enabled)
        Ticker.refreshAll(this)
        Ticker.schedule(this)
    }

    private fun rebuildList() {
        listBox.removeAllViews()
        for ((idx, card) in order.withIndex()) {
            val row = LinearLayout(this)
            row.orientation = LinearLayout.HORIZONTAL
            row.gravity = Gravity.CENTER_VERTICAL

            val cb = CheckBox(this)
            cb.text = card.label
            cb.isChecked = card in enabled
            cb.setOnCheckedChangeListener { _, on ->
                if (on) enabled.add(card) else enabled.remove(card)
                persist()
            }
            row.addView(cb, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))

            val up = button("▲") { move(idx, -1) }
            val down = button("▼") { move(idx, 1) }
            up.minWidth = 0; up.minimumWidth = 0
            down.minWidth = 0; down.minimumWidth = 0
            up.visibility = if (idx == 0) View.INVISIBLE else View.VISIBLE
            down.visibility = if (idx == order.size - 1) View.INVISIBLE else View.VISIBLE
            row.addView(up)
            row.addView(down)
            listBox.addView(row)
        }
    }

    private fun move(idx: Int, d: Int) {
        val j = idx + d
        if (j < 0 || j >= order.size) return
        val tmp = order[idx]; order[idx] = order[j]; order[j] = tmp
        persist()
        rebuildList()
    }

    private fun pin(cls: Class<*>) {
        val m = AppWidgetManager.getInstance(this)
        if (m.isRequestPinAppWidgetSupported) {
            m.requestPinAppWidget(ComponentName(this, cls), null, null)
        } else {
            Toast.makeText(this, "Launcher tidak mendukung — tekan lama layar utama → Widget", Toast.LENGTH_LONG).show()
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != REQ_PHOTO || resultCode != RESULT_OK) return
        val uri = data?.data ?: return
        try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            var sample = 1
            while (max(bounds.outWidth, bounds.outHeight) / sample > 1400) sample *= 2
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            val bmp = contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
            if (bmp != null) {
                File(filesDir, "photo.jpg").outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 90, it) }
                bmp.recycle()
                Ticker.refreshAll(this)
                Toast.makeText(this, "Foto disimpan", Toast.LENGTH_SHORT).show()
            }
        } catch (e: Exception) {
            Toast.makeText(this, "Gagal membaca foto", Toast.LENGTH_LONG).show()
        }
    }

    companion object {
        private const val REQ_PHOTO = 42
    }
}
