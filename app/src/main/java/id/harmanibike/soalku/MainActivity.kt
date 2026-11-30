package id.harmanibike.soalku

import android.app.Activity
import android.graphics.*
import android.graphics.pdf.PdfDocument
import android.os.Bundle
import android.view.ViewGroup
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import kotlin.math.max

class MainActivity : Activity() {
    private lateinit var editor: EditText
    private lateinit var status: TextView
    private var pendingExport = "pdf"

    private val createPdf = registerForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        if (uri != null) runCatching {
            contentResolver.openOutputStream(uri)?.use { it.write(buildPdf()) }
            status.text = "PDF berhasil disimpan."
        }.onFailure { status.text = "Gagal menyimpan PDF: ${it.message}" }
    }
    private val createImage = registerForActivityResult(ActivityResultContracts.CreateDocument("image/png")) { uri ->
        if (uri != null) runCatching {
            val bitmap = renderPage(questions(editor.text.toString()).firstOrNull() ?: editor.text.toString(), 1)
            contentResolver.openOutputStream(uri)?.use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            bitmap.recycle()
            status.text = "Gambar halaman pertama berhasil disimpan."
        }.onFailure { status.text = "Gagal menyimpan gambar: ${it.message}" }
    }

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
            text = "Tempel teks soal dari ChatGPT, Gemini, atau sumber lainnya."
            textSize = 14f
            setTextColor(Color.DKGRAY)
            setPadding(0, 4, 0, 14)
        })
        editor = EditText(this).apply {
            hint = "Tempel atau ketik soal di sini…\n\nContoh:\n1. Ibu kota Indonesia adalah…\nA. Bandung\nB. Jakarta\nC. Surabaya"
            gravity = android.view.Gravity.TOP or android.view.Gravity.START
            textSize = 16f
            minLines = 12
            setPadding(14, 14, 14, 14)
            setBackgroundColor(Color.WHITE)
        }
        root.addView(editor, LinearLayout.LayoutParams(-1, 0, 1f))
        val actions = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, 12, 0, 4) }
        actions.addView(actionButton("Ekspor PDF") { createPdf.launch("Soalku.pdf") }, LinearLayout.LayoutParams(0, -2, 1f))
        actions.addView(actionButton("Simpan PNG") { createImage.launch("Soalku.png") }, LinearLayout.LayoutParams(0, -2, 1f))
        root.addView(actions)
        root.addView(actionButton("Contoh teks soal") {
            editor.setText("LATIHAN SOAL\nMata Pelajaran: __________________\nNama: __________________________\n\n1. Ibu kota Indonesia adalah…\nA. Bandung\nB. Jakarta\nC. Surabaya\nD. Medan\n\n2. Hasil dari 5 × 4 adalah…\nA. 10\nB. 15\nC. 20\nD. 25\n\n3. Jelaskan manfaat menjaga kebersihan lingkungan!")
        })
        status = TextView(this).apply {
            text = "Offline • Teks diproses langsung di perangkat"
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

    private fun questions(text: String): List<String> {
        val normalized = text.replace("\r\n", "\n").trim()
        if (normalized.isBlank()) return emptyList()
        val lines = normalized.lines()
        val starts = lines.indices.filter { lines[it].trim().matches(Regex("^(Soal\\s*)?\\d+[.)、:]\\s*.*", RegexOption.IGNORE_CASE)) }
        if (starts.isEmpty()) return listOf(normalized)
        val prefix = lines.take(starts.first()).joinToString("\n").trim()
        val blocks = starts.mapIndexed { index, start ->
            val end = starts.getOrNull(index + 1) ?: lines.size
            lines.subList(start, end).joinToString("\n").trim()
        }.filter { it.isNotBlank() }
        return (listOf(prefix).filter { it.isNotBlank() } + blocks)
    }

    private fun buildPdf(): ByteArray {
        val doc = PdfDocument()
        val pageW = 595
        val pageH = 842
        val margin = 48
        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK; textSize = 12f }
        val heading = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK; textSize = 17f; typeface = Typeface.DEFAULT_BOLD }
        var pageNo = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageNo).create())
        var y = margin
        fun newPage() {
            doc.finishPage(page)
            pageNo++
            page = doc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageNo).create())
            y = margin
        }
        val title = editor.text.toString().lineSequence().firstOrNull()?.takeIf { it.length < 90 } ?: "LATIHAN SOAL"
        y = drawText(page.canvas, title, margin, y, pageW - margin * 2, heading) + 22
        val blocks = questions(editor.text.toString()).ifEmpty { listOf("Belum ada teks soal.") }
        blocks.forEach { block ->
            val layout = StaticLayout.Builder.obtain(block, 0, block.length, paint, pageW - margin * 2)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL).setLineSpacing(2f, 1f).build()
            if (y + layout.height > pageH - margin) newPage()
            page.canvas.save()
            page.canvas.translate(margin.toFloat(), y.toFloat())
            layout.draw(page.canvas)
            page.canvas.restore()
            y += layout.height + 18
        }
        doc.finishPage(page)
        val out = java.io.ByteArrayOutputStream()
        doc.writeTo(out)
        doc.close()
        return out.toByteArray()
    }

    private fun drawText(canvas: Canvas, text: String, x: Int, y: Int, width: Int, paint: TextPaint): Int {
        val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, width).setAlignment(Layout.Alignment.ALIGN_NORMAL).build()
        canvas.save(); canvas.translate(x.toFloat(), y.toFloat()); layout.draw(canvas); canvas.restore()
        return y + layout.height
    }

    private fun renderPage(text: String, pageNo: Int): Bitmap {
        val bitmap = Bitmap.createBitmap(1240, 1754, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.WHITE)
        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK; textSize = 30f }
        val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, 1080)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL).setLineSpacing(8f, 1f).build()
        canvas.save(); canvas.translate(80f, 100f); layout.draw(canvas); canvas.restore()
        return bitmap
    }
}
