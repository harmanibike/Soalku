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
    private lateinit var paperButton: Button
    private lateinit var marginButton: Button
    private var paperIndex = 0
    private var marginIndex = 1

    private val paperSizes = listOf(595 to 842, 595 to 935, 420 to 595) // A4, F4, A5 in points
    private val paperNames = listOf("A4", "F4", "A5")
    private val marginPoints = listOf(42, 56, 70) // 1.5 cm, 2 cm, 2.5 cm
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
        val (pageWidth, pageHeight) = paperSizes[paperIndex]
        val margin = marginPoints[marginIndex]
        val contentTop = margin + 30
        val contentBottom = pageHeight - margin - 30
        val paint = TextPaint(TextPaint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = if (paperIndex == 2) 10.5f else 11.5f
        }
        val headingPaint = TextPaint(TextPaint.ANTI_ALIAS_FLAG).apply {
            color = Color.DKGRAY
            textSize = 8.5f
        }
        val rulePaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.LTGRAY
            strokeWidth = 0.8f
            style = android.graphics.Paint.Style.STROKE
        }
        val footerPaint = TextPaint(TextPaint.ANTI_ALIAS_FLAG).apply {
            color = Color.DKGRAY
            textSize = 9f
            textAlign = android.graphics.Paint.Align.CENTER
        }
        val content = formattedText(source.ifBlank { "Tidak ada isi dokumen." })
        val textWidth = pageWidth - margin * 2
        val layout = StaticLayout.Builder.obtain(content, 0, content.length, paint, textWidth)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(3f, 1.08f)
            .setIncludePad(false)
            .build()

        var pageNumber = 1
        var page = document.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
        var y = contentTop

        fun decoratePage() {
            val canvas = page.canvas
            // Subtle page frame, header separator, and footer separator.
            canvas.drawRect(24f, 24f, pageWidth - 24f, pageHeight - 24f, rulePaint)
            canvas.drawText("SOALKU", margin.toFloat(), (margin - 12).toFloat(), headingPaint)
            canvas.drawLine(margin.toFloat(), (margin + 2).toFloat(),
                (pageWidth - margin).toFloat(), (margin + 2).toFloat(), rulePaint)
            canvas.drawLine(margin.toFloat(), (pageHeight - margin - 14).toFloat(),
                (pageWidth - margin).toFloat(), (pageHeight - margin - 14).toFloat(), rulePaint)
            canvas.drawText("Halaman $pageNumber", pageWidth / 2f,
                (pageHeight - margin + 5).toFloat(), footerPaint)
        }
        decoratePage()

        fun nextPage() {
            document.finishPage(page)
            pageNumber++
            page = document.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
            y = contentTop
            decoratePage()
        }

        // Draw one visual line at a time so a page break never cuts through a line.
        var line = 0
        while (line < layout.lineCount) {
            val lineHeight = maxOf(1, layout.getLineBottom(line) - layout.getLineTop(line))
            if (y + lineHeight > contentBottom && y > contentTop) nextPage()
            val lineStart = layout.getLineStart(line)
            val lineEnd = layout.getLineEnd(line)
            val lineText = content.subSequence(lineStart, lineEnd)
            val lineLayout = StaticLayout.Builder.obtain(lineText, 0, lineText.length, paint, textWidth)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setIncludePad(false)
                .setLineSpacing(0f, 1f)
                .build()
            page.canvas.save()
            page.canvas.translate(margin.toFloat(), y.toFloat())
            lineLayout.draw(page.canvas)
            page.canvas.restore()
            y += lineHeight + 2
            line++
        }

        document.finishPage(page)
        val output = java.io.ByteArrayOutputStream()
        document.writeTo(output)
        document.close()
        return output.toByteArray()
    }

    private fun renderFirstPage(source: String): Bitmap {
        val (pageWidth, pageHeight) = paperSizes[paperIndex]
        val scale = 2.0f
        val bitmap = Bitmap.createBitmap((pageWidth * scale).toInt(), (pageHeight * scale).toInt(), Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.WHITE)
        canvas.save()
        canvas.scale(scale, scale)

        val margin = marginPoints[marginIndex]
        val framePaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.LTGRAY
            style = android.graphics.Paint.Style.STROKE
            strokeWidth = 0.8f
        }
        val smallPaint = TextPaint(TextPaint.ANTI_ALIAS_FLAG).apply {
            color = Color.DKGRAY
            textSize = 8.5f
        }
        canvas.drawRect(24f, 24f, pageWidth - 24f, pageHeight - 24f, framePaint)
        canvas.drawText("SOALKU", margin.toFloat(), (margin - 12).toFloat(), smallPaint)
        canvas.drawLine(margin.toFloat(), (margin + 2).toFloat(), (pageWidth - margin).toFloat(), (margin + 2).toFloat(), framePaint)
        canvas.drawLine(margin.toFloat(), (pageHeight - margin - 14).toFloat(), (pageWidth - margin).toFloat(), (pageHeight - margin - 14).toFloat(), framePaint)

        val paint = TextPaint(TextPaint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = if (paperIndex == 2) 10.5f else 11.5f
        }
        val content = formattedText(source)
        val layout = StaticLayout.Builder.obtain(content, 0, content.length, paint, pageWidth - margin * 2)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(3f, 1.08f)
            .setIncludePad(false)
            .build()
        canvas.save()
        canvas.translate(margin.toFloat(), (margin + 30).toFloat())
        canvas.clipRect(0f, 0f, (pageWidth - margin * 2).toFloat(),
            (pageHeight - margin * 2 - 44).toFloat())
        layout.draw(canvas)
        canvas.restore()

        val footerPaint = TextPaint(TextPaint.ANTI_ALIAS_FLAG).apply {
            color = Color.DKGRAY
            textSize = 9f
            textAlign = android.graphics.Paint.Align.CENTER
        }
        canvas.drawText("Halaman 1", pageWidth / 2f, (pageHeight - margin + 5).toFloat(), footerPaint)
        canvas.restore()
        return bitmap
    }package id.harmanibike.soalku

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
    private lateinit var paperButton: Button
    private lateinit var marginButton: Button
    private var paperIndex = 0
    private var marginIndex = 1

    private val paperSizes = listOf(595 to 842, 595 to 935, 420 to 595) // A4, F4, A5 in points
    private val paperNames = listOf("A4", "F4", "A5")
    private val marginPoints = listOf(42, 56, 70) // 1.5 cm, 2 cm, 2.5 cm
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
        val (pageWidth, pageHeight) = paperSizes[paperIndex]
        val margin = marginPoints[marginIndex]
        val contentTop = margin + 30
        val contentBottom = pageHeight - margin - 30
        val paint = TextPaint(TextPaint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = if (paperIndex == 2) 10.5f else 11.5f
        }
        val headingPaint = TextPaint(TextPaint.ANTI_ALIAS_FLAG).apply {
            color = Color.DKGRAY
            textSize = 8.5f
        }
        val rulePaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.LTGRAY
            strokeWidth = 0.8f
            style = android.graphics.Paint.Style.STROKE
        }
        val footerPaint = TextPaint(TextPaint.ANTI_ALIAS_FLAG).apply {
            color = Color.DKGRAY
            textSize = 9f
            textAlign = android.graphics.Paint.Align.CENTER
        }
        val content = formattedText(source.ifBlank { "Tidak ada isi dokumen." })
        val textWidth = pageWidth - margin * 2
        val layout = StaticLayout.Builder.obtain(content, 0, content.length, paint, textWidth)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(3f, 1.08f)
            .setIncludePad(false)
            .build()

        var pageNumber = 1
        var page = document.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
        var y = contentTop

        fun decoratePage() {
            val canvas = page.canvas
            // Subtle page frame, header separator, and footer separator.
            canvas.drawRect(24f, 24f, pageWidth - 24f, pageHeight - 24f, rulePaint)
            canvas.drawText("SOALKU", margin.toFloat(), (margin - 12).toFloat(), headingPaint)
            canvas.drawLine(margin.toFloat(), (margin + 2).toFloat(),
                (pageWidth - margin).toFloat(), (margin + 2).toFloat(), rulePaint)
            canvas.drawLine(margin.toFloat(), (pageHeight - margin - 14).toFloat(),
                (pageWidth - margin).toFloat(), (pageHeight - margin - 14).toFloat(), rulePaint)
            canvas.drawText("Halaman $pageNumber", pageWidth / 2f,
                (pageHeight - margin + 5).toFloat(), footerPaint)
        }
        decoratePage()

        fun nextPage() {
            document.finishPage(page)
            pageNumber++
            page = document.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
            y = contentTop
            decoratePage()
        }

        // Draw one visual line at a time so a page break never cuts through a line.
        var line = 0
        while (line < layout.lineCount) {
            val lineHeight = maxOf(1, layout.getLineBottom(line) - layout.getLineTop(line))
            if (y + lineHeight > contentBottom && y > contentTop) nextPage()
            val lineStart = layout.getLineStart(line)
            val lineEnd = layout.getLineEnd(line)
            val lineText = content.subSequence(lineStart, lineEnd)
            val lineLayout = StaticLayout.Builder.obtain(lineText, 0, lineText.length, paint, textWidth)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setIncludePad(false)
                .setLineSpacing(0f, 1f)
                .build()
            page.canvas.save()
            page.canvas.translate(margin.toFloat(), y.toFloat())
            lineLayout.draw(page.canvas)
            page.canvas.restore()
            y += lineHeight + 2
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
