package id.harmanibike.soalku

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.Bundle
import android.text.Layout
import android.text.SpannableString
import android.text.Spanned
import android.text.StaticLayout
import android.text.TextPaint
import android.text.style.StyleSpan
import android.view.Gravity
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import java.io.ByteArrayOutputStream

class MainActivity : Activity() {
    private lateinit var editor: EditText
    private lateinit var status: TextView
    private lateinit var paperButton: Button
    private lateinit var marginButton: Button
    private var paperIndex = 0
    private var marginIndex = 1

    private val paperSizes = listOf(595 to 842, 595 to 935, 420 to 595)
    private val paperNames = listOf("A4", "F4", "A5")
    private val marginPoints = listOf(42, 56, 70)
    private val marginNames = listOf("1,5 cm", "2 cm", "2,5 cm")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(20, 22, 20, 16)
            setBackgroundColor(Color.rgb(245, 247, 251))
        }
        root.addView(TextView(this).apply {
            text = "Soalku"
            textSize = 28f
            setTextColor(Color.rgb(25, 35, 55))
            typeface = Typeface.DEFAULT_BOLD
        })
        root.addView(TextView(this).apply {
            text = "Tempel teks soal. Teks di antara *tanda bintang* akan dicetak tebal."
            textSize = 14f
            setTextColor(Color.DKGRAY)
            setPadding(0, 4, 0, 12)
        })
        editor = EditText(this).apply {
            hint = "Tempel atau ketik soal di sini…"
            gravity = Gravity.TOP or Gravity.START
            textSize = 16f
            minLines = 10
            setPadding(14, 14, 14, 14)
            setBackgroundColor(Color.WHITE)
        }
        root.addView(editor, LinearLayout.LayoutParams(-1, 0, 1f))
        paperButton = actionButton("Ukuran kertas: A4") {
            paperIndex = (paperIndex + 1) % paperSizes.size
            paperButton.text = "Ukuran kertas: ${paperNames[paperIndex]}"
        }
        marginButton = actionButton("Margin: 2 cm") {
            marginIndex = (marginIndex + 1) % marginPoints.size
            marginButton.text = "Margin: ${marginNames[marginIndex]}"
        }
        root.addView(paperButton)
        root.addView(marginButton)
        root.addView(actionButton("Ekspor PDF Lembar Soal") {
            chooseFile("application/pdf", "Soalku-Lembar-Soal.pdf", 100)
        })
        root.addView(actionButton("Ekspor PDF Kunci Jawaban") {
            if (answerKeyText(editor.text.toString()).isBlank()) status.text = "Bagian KUNCI JAWABAN belum ditemukan."
            else chooseFile("application/pdf", "Soalku-Kunci-Jawaban.pdf", 102)
        })
        root.addView(actionButton("Simpan PNG (halaman pertama soal)") {
            chooseFile("image/png", "Soalku-Halaman-1.png", 101)
        })
        root.addView(actionButton("Contoh teks soal") {
            editor.setText("*UJIAN AKHIR SEMESTER (UAS) GANJIL*\n*Mata Pelajaran : Ilmu Pengetahuan Sosial (IPS)*\n*Kelas : VII / 1*\n*Waktu : 90 Menit*\n\nNama : ..........................\nKelas : ..........................\nNo Absen : ......................\n\n*A. PILIHAN GANDA*\nPilihlah jawaban yang paling tepat.\n\n1. Ibu kota Indonesia adalah…\nA. Bandung\nB. Jakarta\nC. Surabaya\nD. Medan\n\n*KUNCI JAWABAN PILIHAN GANDA*\n1. B")
        })
        status = TextView(this).apply {
            text = "Offline • Diproses langsung di perangkat"
            textSize = 12f
            setTextColor(Color.GRAY)
            setPadding(2, 8, 2, 0)
        }
        root.addView(status)
        setContentView(root)
    }

    private fun actionButton(label: String, action: () -> Unit) = Button(this).apply {
        text = label
        isAllCaps = false
        setOnClickListener { action() }
    }

    private fun chooseFile(mime: String, name: String, requestCode: Int) {
        if (editor.text.toString().isBlank()) {
            status.text = "Masukkan teks terlebih dahulu."
            return
        }
        val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = mime
            putExtra(Intent.EXTRA_TITLE, name)
        }
        startActivityForResult(intent, requestCode)
    }

    @Deprecated("Uses the native Android document picker")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode != RESULT_OK || data?.data == null) return
        runCatching {
            contentResolver.openOutputStream(data.data!!)?.use { output ->
                when (requestCode) {
                    100 -> output.write(buildPdf(studentText(editor.text.toString())))
                    102 -> output.write(buildPdf(answerKeyText(editor.text.toString())))
                    101 -> {
                        val bitmap = renderFirstPage(studentText(editor.text.toString()))
                        bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)
                        bitmap.recycle()
                    }
                }
            } ?: error("Tidak dapat membuka lokasi penyimpanan")
            status.text = if (requestCode == 102) "PDF kunci jawaban berhasil disimpan terpisah."
                else if (requestCode == 101) "PNG halaman pertama berhasil disimpan."
                else "PDF lembar soal berhasil disimpan."
        }.onFailure { status.text = "Gagal menyimpan: ${it.message}" }
    }

    private fun answerKeyStart(source: String): Int {
        val regex = Regex("(?im)^\\s*\\*?\\s*KUNCI\\s+JAWABAN\\b.*$")
        return regex.find(source)?.range?.first ?: -1
    }

    private fun studentText(source: String): String {
        val split = answerKeyStart(source)
        return (if (split >= 0) source.substring(0, split) else source).trim()
    }

    private fun answerKeyText(source: String): String {
        val split = answerKeyStart(source)
        return if (split >= 0) source.substring(split).trim() else ""
    }

    private fun formattedText(source: String): SpannableString {
        val out = StringBuilder()
        val ranges = mutableListOf<IntRange>()
        var i = 0
        while (i < source.length) {
            if (source[i] == '*') {
                val close = source.indexOf('*', i + 1)
                if (close > i + 1) {
                    val begin = out.length
                    out.append(source.substring(i + 1, close))
                    ranges.add(begin until out.length)
                    i = close + 1
                    continue
                }
            }
            out.append(source[i++])
        }
        return SpannableString(out.toString()).apply {
            ranges.forEach { setSpan(StyleSpan(Typeface.BOLD), it.first, it.last + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE) }
        }
    }

    private fun splitDocument(source: String): Pair<List<String>, String> {
        val lines = source.lines()
        val header = mutableListOf<String>()
        var index = 0
        while (index < lines.size && lines[index].isNotBlank() && header.size < 5) {
            header.add(lines[index])
            index++
        }
        while (index < lines.size && lines[index].isBlank()) index++
        return header to lines.drop(index).joinToString("\n")
    }

    private fun buildPdf(source: String): ByteArray {
        val doc = PdfDocument()
        val (w, h) = paperSizes[paperIndex]
        val margin = marginPoints[marginIndex]
        val (header, body) = splitDocument(source)
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = if (paperIndex == 2) 10f else 11f
        }
        val headerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 12f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val smallPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.DKGRAY
            textSize = 8f
        }
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.GRAY
            style = Paint.Style.STROKE
            strokeWidth = 0.7f
        }
        val footerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.DKGRAY
            textSize = 8f
            textAlign = Paint.Align.CENTER
        }
        val width = w - margin * 2
        val layout = StaticLayout.Builder.obtain(formattedText(body), 0, formattedText(body).length, bodyPaint, width)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL).setLineSpacing(2f, 1.05f).setIncludePad(false).build()
        val headerHeight = if (header.isEmpty()) 0 else header.size * 18 + 18
        val top = margin + 30 + headerHeight
        val bottom = h - margin - 32
        var pageNo = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(w, h, pageNo).create())
        var y = top

        fun decorate(first: Boolean) {
            val c = page.canvas
            c.drawColor(Color.WHITE)
            c.drawRect(24f, 24f, (w - 24).toFloat(), (h - 24).toFloat(), linePaint)
            c.drawText("SOALKU", margin.toFloat(), (margin - 12).toFloat(), smallPaint)
            c.drawLine(margin.toFloat(), (margin + 2).toFloat(), (w - margin).toFloat(), (margin + 2).toFloat(), linePaint)
            if (first && header.isNotEmpty()) {
                var hy = margin + 34f
                header.forEachIndexed { idx, raw ->
                    val clean = formattedText(raw).toString()
                    headerPaint.textSize = if (idx == 0) 14f else 11f
                    c.drawText(clean, w / 2f, hy, headerPaint)
                    hy += if (idx == 0) 23f else 18f
                }
                c.drawLine(margin.toFloat(), (hy + 2), (w - margin).toFloat(), (hy + 2), linePaint)
            }
            c.drawLine(margin.toFloat(), (h - margin - 14).toFloat(), (w - margin).toFloat(), (h - margin - 14).toFloat(), linePaint)
            c.drawText("Halaman $pageNo", w / 2f, (h - margin + 5).toFloat(), footerPaint)
        }
        decorate(true)
        var line = 0
        while (line < layout.lineCount) {
            val lineHeight = maxOf(1, layout.getLineBottom(line) - layout.getLineTop(line))
            if (y + lineHeight > bottom && y > top) {
                doc.finishPage(page)
                pageNo++
                page = doc.startPage(PdfDocument.PageInfo.Builder(w, h, pageNo).create())
                y = margin + 30
                decorate(false)
            }
            val start = layout.getLineStart(line)
            val end = layout.getLineEnd(line)
            val part = formattedText(body).subSequence(start, end)
            val one = StaticLayout.Builder.obtain(part, 0, part.length, bodyPaint, width)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL).setIncludePad(false).build()
            page.canvas.save()
            page.canvas.translate(margin.toFloat(), y.toFloat())
            one.draw(page.canvas)
            page.canvas.restore()
            y += lineHeight + 2
            line++
        }
        doc.finishPage(page)
        val bytes = ByteArrayOutputStream()
        doc.writeTo(bytes)
        doc.close()
        return bytes.toByteArray()
    }

    private fun renderFirstPage(source: String): Bitmap {
        val (w, h) = paperSizes[paperIndex]
        val scale = 2f
        val bitmap = Bitmap.createBitmap((w * scale).toInt(), (h * scale).toInt(), Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.scale(scale, scale)
        canvas.drawColor(Color.WHITE)
        val margin = marginPoints[marginIndex]
        val (header, body) = splitDocument(source)
        val border = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.GRAY; style = Paint.Style.STROKE; strokeWidth = 0.7f }
        canvas.drawRect(24f, 24f, (w - 24).toFloat(), (h - 24).toFloat(), border)
        val brand = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.DKGRAY; textSize = 8f }
        canvas.drawText("SOALKU", margin.toFloat(), (margin - 12).toFloat(), brand)
        canvas.drawLine(margin.toFloat(), (margin + 2).toFloat(), (w - margin).toFloat(), (margin + 2).toFloat(), border)
        val hp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK; textAlign = Paint.Align.CENTER; typeface = Typeface.DEFAULT_BOLD }
        var y = margin + 34f
        header.forEachIndexed { idx, raw ->
            hp.textSize = if (idx == 0) 14f else 11f
            canvas.drawText(formattedText(raw).toString(), w / 2f, y, hp)
            y += if (idx == 0) 23f else 18f
        }
        canvas.drawLine(margin.toFloat(), y + 2, (w - margin).toFloat(), y + 2, border)
        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK; textSize = if (paperIndex == 2) 10f else 11f }
        val content = formattedText(body)
        val layout = StaticLayout.Builder.obtain(content, 0, content.length, paint, w - margin * 2)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL).setLineSpacing(2f, 1.05f).setIncludePad(false).build()
        canvas.save()
        canvas.translate(margin.toFloat(), y + 22f)
        canvas.clipRect(0f, 0f, (w - margin * 2).toFloat(), (h - margin * 2 - 60).toFloat())
        layout.draw(canvas)
        canvas.restore()
        val fp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.DKGRAY; textSize = 8f; textAlign = Paint.Align.CENTER }
        canvas.drawLine(margin.toFloat(), (h - margin - 14).toFloat(), (w - margin).toFloat(), (h - margin - 14).toFloat(), border)
        canvas.drawText("Halaman 1", w / 2f, (h - margin + 5).toFloat(), fp)
        return bitmap
    }
}
