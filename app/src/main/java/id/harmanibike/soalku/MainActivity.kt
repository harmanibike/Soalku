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
            text = "Tempel teks soal. Format *teks* otomatis menjadi tebal saat diekspor."
            textSize = 14f
            setTextColor(Color.DKGRAY)
            setPadding(0, 4, 0, 14)
        })
        editor = EditText(this).apply {
            hint = "Tempel atau ketik soal di sini…\n\nContoh:\n*UJIAN AKHIR SEMESTER*\n*Mata Pelajaran : IPS*\n\n1. Pertanyaan…\nA. Pilihan pertama"
            gravity = Gravity.TOP or Gravity.START
            textSize = 16f
            minLines = 12
            setPadding(14, 14, 14, 14)
            setBackgroundColor(Color.WHITE)
        }
        root.addView(editor, LinearLayout.LayoutParams(-1, 0, 1f))

        root.addView(actionButton("Ekspor PDF Lembar Soal") {
            chooseFile("application/pdf", "Soalku-Lembar-Soal.pdf", 100)
        })
        root.addView(actionButton("Ekspor PDF Kunci Jawaban") {
            if (answerKeyText(editor.text.toString()).isBlank()) {
                status.text = "Bagian KUNCI JAWABAN belum ditemukan."
            } else chooseFile("application/pdf", "Soalku-Kunci-Jawaban.pdf", 102)
        })
        root.addView(actionButton("Simpan PNG (halaman pertama soal)") {
            chooseFile("image/png", "Soalku-Halaman-1.png", 101)
        })
        root.addView(actionButton("Contoh teks soal") {
            editor.setText("*UJIAN AKHIR SEMESTER (UAS) GANJIL*\n*Mata Pelajaran : Ilmu Pengetahuan Sosial (IPS)*\n*Kelas : VII / 1*\n*Waktu : 90 Menit*\n\n*Nama : ..........................*\n*Kelas : ..........................*\n*No Absen : ......................*\n\n*A. PILIHAN GANDA - Pilih jawaban yang paling benar!*\n\n1. Ibu kota Indonesia adalah…\nA. Bandung\nB. Jakarta\nC. Surabaya\nD. Medan\n\n*B. ESSAY - Jawab dengan jelas dan lengkap!*\n\n2. Jelaskan manfaat menjaga kebersihan lingkungan!\n\n*KUNCI JAWABAN PILIHAN GANDA*\n1. B\n\n*KUNCI JAWABAN ESSAY SINGKAT*\n2. Menjaga lingkungan tetap bersih dan sehat.")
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

    @Deprecated("Uses the native Android document picker for a dependency-free build")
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
            status.text = when (requestCode) {
                100 -> "PDF lembar soal berhasil disimpan."
                102 -> "PDF kunci jawaban berhasil disimpan terpisah."
                else -> "PNG halaman pertama berhasil disimpan."
            }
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

    // Converts *text* into bold spans and removes the marker characters.
    private fun formattedText(source: String): SpannableString {
        val output = StringBuilder()
        val boldRanges = mutableListOf<IntRange>()
        var index = 0
        while (index < source.length) {
            if (source[index] == '*') {
                val close = source.indexOf('*', index + 1)
                if (close > index + 1) {
                    val start = output.length
                    output.append(source.substring(index + 1, close))
                    boldRanges.add(start until output.length)
                    index = close + 1
                    continue
                }
            }
            output.append(source[index])
            index++
        }
        return SpannableString(output.toString()).apply {
            boldRanges.forEach { range ->
                setSpan(StyleSpan(Typeface.BOLD), range.first, range.last + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
        }
    }

    private fun buildPdf(source: String): ByteArray {
        val document = PdfDocument()
        val pageWidth = 595
        val pageHeight = 842
        val margin = 48
        val paint = TextPaint(TextPaint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 12f
        }
        var pageNumber = 1
        var page = document.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
        var y = margin

        fun nextPage() {
            document.finishPage(page)
            pageNumber++
            page = document.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
            y = margin
        }

        val content = formattedText(source.ifBlank { "Tidak ada isi dokumen." })
        val layout = StaticLayout.Builder.obtain(content, 0, content.length, paint, pageWidth - margin * 2)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(2f, 1f)
            .build()

        // Keep the original line flow and bold formatting. Page breaks occur between rendered lines.
        var line = 0
        while (line < layout.lineCount) {
            if (y + layout.getLineBottom(line) - layout.getLineTop(line) > pageHeight - margin) nextPage()
            val lineTop = layout.getLineTop(line)
            val lineBottom = layout.getLineBottom(line)
            val lineText = content.subSequence(layout.getLineStart(line), layout.getLineEnd(line))
            val lineLayout = StaticLayout.Builder.obtain(lineText, 0, lineText.length, paint, pageWidth - margin * 2)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setIncludePad(false)
                .build()
            page.canvas.save()
            page.canvas.translate(margin.toFloat(), y.toFloat())
            lineLayout.draw(page.canvas)
            page.canvas.restore()
            y += maxOf(1, lineBottom - lineTop) + 2
            line++
        }
        document.finishPage(page)
        val output = java.io.ByteArrayOutputStream()
        document.writeTo(output)
        document.close()
        return output.toByteArray()
    }

    private fun renderFirstPage(source: String): Bitmap {
        val bitmap = Bitmap.createBitmap(1240, 1754, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.WHITE)
        val paint = TextPaint(TextPaint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 30f
        }
        val content = formattedText(source)
        val layout = StaticLayout.Builder.obtain(content, 0, content.length, paint, 1080)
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
