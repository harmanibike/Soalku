package id.harmanibike.soalku

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.Bundle
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.view.Gravity
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView

class MainActivity : Activity() {
    private lateinit var editor: EditText
    private lateinit var status: TextView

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
            gravity = Gravity.TOP or Gravity.START
            textSize = 16f
            minLines = 12
            setPadding(14, 14, 14, 14)
            setBackgroundColor(Color.WHITE)
        }
        root.addView(editor, LinearLayout.LayoutParams(-1, 0, 1f))
        val actions = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, 12, 0, 4)
        }
        actions.addView(actionButton("Ekspor PDF") { chooseFile("application/pdf", "Soalku.pdf", 100) },
            LinearLayout.LayoutParams(0, -2, 1f))
        actions.addView(actionButton("Simpan PNG") { chooseFile("image/png", "Soalku.png", 101) },
            LinearLayout.LayoutParams(0, -2, 1f))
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

    private fun chooseFile(mime: String, name: String, requestCode: Int) {
        if (editor.text.toString().isBlank()) {
            status.text = "Masukkan teks soal terlebih dahulu."
            return
        }
        val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = mime
            putExtra(Intent.EXTRA_TITLE, name)
        }
        startActivityForResult(intent, requestCode)
    }

    @Deprecated("Kept for compatibility with the lightweight Android framework-only build")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode != RESULT_OK || data?.data == null) return
        runCatching {
            contentResolver.openOutputStream(data.data!!)?.use { output ->
                if (requestCode == 100) output.write(buildPdf())
                if (requestCode == 101) {
                    val bitmap = renderFirstPage()
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)
                    bitmap.recycle()
                }
            } ?: error("Tidak dapat membuka lokasi penyimpanan")
            status.text = if (requestCode == 100) "PDF berhasil disimpan." else "PNG halaman pertama berhasil disimpan."
        }.onFailure { status.text = "Gagal menyimpan: ${it.message}" }
    }

    private fun splitQuestions(source: String): List<String> {
        val normalized = source.replace("\r\n", "\n").trim()
        if (normalized.isBlank()) return emptyList()
        val lines = normalized.lines()
        val starts = lines.indices.filter {
            lines[it].trim().matches(Regex("^(Soal\\s*)?\\d+[.)、:]\\s*.*", RegexOption.IGNORE_CASE))
        }
        if (starts.isEmpty()) return listOf(normalized)
        val prefix = lines.take(starts.first()).joinToString("\n").trim()
        val blocks = starts.mapIndexed { index, start ->
            val end = starts.getOrNull(index + 1) ?: lines.size
            lines.subList(start, end).joinToString("\n").trim()
        }.filter { it.isNotBlank() }
        return listOf(prefix).filter { it.isNotBlank() } + blocks
    }

    private fun buildPdf(): ByteArray {
        val document = PdfDocument()
        val pageWidth = 595
        val pageHeight = 842
        val margin = 48
        val bodyPaint = TextPaint(TextPaint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 12f
        }
        val titlePaint = TextPaint(TextPaint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 17f
            typeface = Typeface.DEFAULT_BOLD
        }
        var pageNumber = 1
        var page = document.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
        var y = margin

        fun startNextPage() {
            document.finishPage(page)
            pageNumber++
            page = document.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
            y = margin
        }

        val blocks = splitQuestions(editor.text.toString()).ifEmpty { listOf("Belum ada teks soal.") }
        blocks.forEachIndexed { index, block ->
            val paint = if (index == 0 && block.length < 90 && splitQuestions(editor.text.toString()).size > 1) titlePaint else bodyPaint
            val layout = StaticLayout.Builder.obtain(block, 0, block.length, paint, pageWidth - margin * 2)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setLineSpacing(2f, 1f)
                .build()
            if (y + layout.height > pageHeight - margin && y > margin) startNextPage()
            page.canvas.save()
            page.canvas.translate(margin.toFloat(), y.toFloat())
            layout.draw(page.canvas)
            page.canvas.restore()
            y += layout.height + 18
        }
        document.finishPage(page)
        val output = java.io.ByteArrayOutputStream()
        document.writeTo(output)
        document.close()
        return output.toByteArray()
    }

    private fun renderFirstPage(): Bitmap {
        val bitmap = Bitmap.createBitmap(1240, 1754, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.WHITE)
        val paint = TextPaint(TextPaint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 30f
        }
        val text = splitQuestions(editor.text.toString()).joinToString("\n\n")
        val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, 1080)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(8f, 1f)
            .build()
        canvas.save()
        canvas.translate(80f, 100f)
        layout.draw(canvas)
        canvas.restore()
        return bitmap
    }
}
