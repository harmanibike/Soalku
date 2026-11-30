package id.harmanibike.soalku

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.os.Bundle
import android.text.Layout
import android.text.SpannableString
import android.text.Spanned
import android.text.StaticLayout
import android.text.TextPaint
import android.text.style.StyleSpan
import android.view.Gravity
import android.content.res.ColorStateList
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.google.android.material.textfield.TextInputLayout
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ImageView
import android.widget.TextView
import android.widget.ScrollView
import java.io.ByteArrayOutputStream
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class MainActivity : Activity() {
    private lateinit var editor: EditText
    private lateinit var status: TextView
    private lateinit var paperButton: MaterialButton
    private lateinit var marginButton: MaterialButton
    private var paperIndex = 0
    private var marginIndex = 1

    private val paperSizes = listOf(595 to 842, 595 to 935, 420 to 595)
    private val paperNames = listOf("A4", "F4", "A5")
    private val marginPoints = listOf(42, 56, 70)
    private val marginNames = listOf("1,5 cm", "2 cm", "2,5 cm")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(18), dp(20), dp(24))
            setBackgroundColor(Color.rgb(245, 247, 252))
        }

        page.addView(TextView(this).apply {
            text = "Soalku"
            textSize = 30f
            setTextColor(Color.rgb(29, 43, 78))
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
        })
        page.addView(TextView(this).apply {
            text = "Buat lembar ujian rapi dalam beberapa langkah."
            textSize = 14f
            setTextColor(Color.rgb(94, 104, 125))
            setPadding(0, dp(3), 0, dp(18))
        })

        val editorCard = MaterialCardView(this).apply {
            radius = dp(18).toFloat()
            cardElevation = dp(2).toFloat()
            strokeWidth = dp(1)
            strokeColor = Color.rgb(229, 233, 242)
            setCardBackgroundColor(Color.WHITE)
            useCompatPadding = true
        }
        val editorContent = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(12), dp(16), dp(14))
        }
        editorContent.addView(TextView(this).apply {
            text = "NASKAH SOAL"
            textSize = 12f
            letterSpacing = 0.08f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.rgb(82, 96, 130))
            setPadding(0, 0, 0, dp(8))
        })
        val inputLayout = TextInputLayout(this).apply {
            hint = "Tempel atau ketik soal di sini"
            boxBackgroundMode = TextInputLayout.BOX_BACKGROUND_OUTLINE
            setBoxCornerRadii(dp(12).toFloat(), dp(12).toFloat(), dp(12).toFloat(), dp(12).toFloat())
            setBoxStrokeColor(Color.rgb(49, 94, 251))
        }
        editor = EditText(this).apply {
            gravity = Gravity.TOP or Gravity.START
            textSize = 16f
            minLines = 11
            setPadding(dp(12), dp(12), dp(12), dp(12))
            setTextColor(Color.rgb(32, 39, 54))
            setHintTextColor(Color.rgb(145, 151, 165))
            background = null
        }
        inputLayout.addView(editor, LinearLayout.LayoutParams(-1, -2))
        editorContent.addView(inputLayout)
        editorCard.addView(editorContent)
        page.addView(editorCard, LinearLayout.LayoutParams(-1, -2))

        page.addView(sectionLabel("PENGATURAN HALAMAN"), LinearLayout.LayoutParams(-1, -2).apply {
            topMargin = dp(22)
            bottomMargin = dp(8)
        })
        val settingsRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
        }
        paperButton = actionButton("Ukuran kertas: A4", true) {
            paperIndex = (paperIndex + 1) % paperSizes.size
            paperButton.text = "Kertas: ${paperNames[paperIndex]}"
        }
        marginButton = actionButton("Margin: 2 cm", true) {
            marginIndex = (marginIndex + 1) % marginPoints.size
            marginButton.text = "Margin: ${marginNames[marginIndex]}"
        }
        settingsRow.addView(paperButton, LinearLayout.LayoutParams(0, dp(52), 1f).apply { marginEnd = dp(6) })
        settingsRow.addView(marginButton, LinearLayout.LayoutParams(0, dp(52), 1f).apply { marginStart = dp(6) })
        page.addView(settingsRow)

        page.addView(sectionLabel("PRATINJAU & EKSPOR"), LinearLayout.LayoutParams(-1, -2).apply {
            topMargin = dp(22)
            bottomMargin = dp(8)
        })
        page.addView(actionButton("Lihat pratinjau halaman", false) { showPreview() },
            LinearLayout.LayoutParams(-1, dp(52)).apply { bottomMargin = dp(8) })
        page.addView(actionButton("Ekspor PDF lembar soal", false) {
            chooseFile("application/pdf", "Soalku-Lembar-Soal.pdf", 100)
        }, LinearLayout.LayoutParams(-1, dp(52)).apply { bottomMargin = dp(8) })
        page.addView(actionButton("Ekspor PDF kunci jawaban", true) {
            if (answerKeyText(editor.text.toString()).isBlank()) status.text = "Bagian KUNCI JAWABAN belum ditemukan."
            else chooseFile("application/pdf", "Soalku-Kunci-Jawaban.pdf", 102)
        }, LinearLayout.LayoutParams(-1, dp(52)).apply { bottomMargin = dp(8) })
        page.addView(actionButton("Ekspor semua halaman ke PNG (ZIP)", true) {
            chooseFile("application/zip", "Soalku-Semua-Halaman.zip", 103)
        }, LinearLayout.LayoutParams(-1, dp(52)).apply { bottomMargin = dp(8) })
        page.addView(actionButton("Muat contoh teks soal", true) {
            editor.setText("*UJIAN AKHIR SEMESTER (UAS) GANJIL*\n*Mata Pelajaran : Ilmu Pengetahuan Sosial (IPS)*\n*Kelas : VII / 1*\n*Waktu : 90 Menit*\n\nNama : ..........................\nKelas : ..........................\nNo Absen : ......................\n\n*A. PILIHAN GANDA*\nPilihlah jawaban yang paling tepat.\n\n1. Ibu kota Indonesia adalah…\nA. Bandung\nB. Jakarta\nC. Surabaya\nD. Medan\n\n*KUNCI JAWABAN PILIHAN GANDA*\n1. B")
        }, LinearLayout.LayoutParams(-1, dp(48)).apply { topMargin = dp(8) })

        status = TextView(this).apply {
            text = "●  Offline  •  Diproses langsung di perangkat"
            textSize = 12f
            setTextColor(Color.rgb(104, 115, 137))
            gravity = Gravity.CENTER
            setPadding(0, dp(16), 0, 0)
        }
        page.addView(status)

        val scroll = ScrollView(this).apply {
            isFillViewport = true
            addView(page)
            setBackgroundColor(Color.rgb(245, 247, 252))
        }
        setContentView(scroll)
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density + 0.5f).toInt()

    private fun sectionLabel(label: String) = TextView(this).apply {
        text = label
        textSize = 12f
        letterSpacing = 0.08f
        typeface = Typeface.DEFAULT_BOLD
        setTextColor(Color.rgb(93, 105, 130))
    }


    private fun showPreview() {
        val source = studentText(editor.text.toString())
        if (source.isBlank()) {
            status.text = "Masukkan teks soal terlebih dahulu."
            return
        }

        val previewFile = java.io.File(cacheDir, "soalku-preview.pdf")
        val pageBitmaps = mutableListOf<Bitmap>()
        try {
            FileOutputStream(previewFile).use { it.write(buildPdf(source)) }
            ParcelFileDescriptor.open(previewFile, ParcelFileDescriptor.MODE_READ_ONLY).use { descriptor ->
                PdfRenderer(descriptor).use { renderer ->
                    for (pageIndex in 0 until renderer.pageCount) {
                        renderer.openPage(pageIndex).use { page ->
                            val bitmap = Bitmap.createBitmap(page.width, page.height, Bitmap.Config.ARGB_8888)
                            bitmap.eraseColor(Color.WHITE)
                            page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            pageBitmaps.add(bitmap)
                        }
                    }
                }
            }

            val preview = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(12, 12, 12, 12)
                setBackgroundColor(Color.rgb(232, 235, 240))
            }
            pageBitmaps.forEachIndexed { index, bitmap ->
                preview.addView(TextView(this).apply {
                    text = "HALAMAN ${index + 1} DARI ${pageBitmaps.size}"
                    textSize = 12f
                    typeface = Typeface.DEFAULT_BOLD
                    setTextColor(Color.DKGRAY)
                    setPadding(4, 12, 4, 8)
                })
                preview.addView(ImageView(this).apply {
                    setImageBitmap(bitmap)
                    adjustViewBounds = true
                    scaleType = ImageView.ScaleType.FIT_CENTER
                    setBackgroundColor(Color.WHITE)
                    elevation = 2f
                }, LinearLayout.LayoutParams(-1, -2).apply {
                    bottomMargin = 16
                })
            }
            val scroll = ScrollView(this).apply {
                isFillViewport = true
                addView(preview)
            }
            val dialog = AlertDialog.Builder(this)
                .setTitle("Pratinjau PDF • ${paperNames[paperIndex]} • Margin ${marginNames[marginIndex]}")
                .setView(scroll)
                .setPositiveButton("Kembali ke ekspor", null)
                .setNeutralButton("Tutup", null)
                .create()
            dialog.setOnDismissListener {
                pageBitmaps.forEach { if (!it.isRecycled) it.recycle() }
                previewFile.delete()
            }
            dialog.show()
        } catch (error: Exception) {
            pageBitmaps.forEach { if (!it.isRecycled) it.recycle() }
            previewFile.delete()
            status.text = "Pratinjau gagal dibuat: ${error.message}"
        }
    }

    private fun actionButton(label: String, outlined: Boolean = false, action: () -> Unit) =
        MaterialButton(this, null, if (outlined) com.google.android.material.R.attr.materialButtonOutlinedStyle else com.google.android.material.R.attr.materialButtonStyle).apply {
            text = label
            isAllCaps = false
            textSize = 14f
            cornerRadius = dp(14)
            insetTop = 0
            insetBottom = 0
            minHeight = dp(48)
            setPadding(dp(16), 0, dp(16), 0)
            if (outlined) {
                strokeWidth = dp(1)
                strokeColor = ColorStateList.valueOf(Color.rgb(208, 216, 235))
                setTextColor(Color.rgb(49, 76, 151))
            } else {
                backgroundTintList = ColorStateList.valueOf(Color.rgb(49, 94, 251))
                setTextColor(Color.WHITE)
            }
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
                    103 -> output.write(buildImagesZip(studentText(editor.text.toString())))
                }
            } ?: error("Tidak dapat membuka lokasi penyimpanan")
            status.text = when (requestCode) {
                102 -> "PDF kunci jawaban berhasil disimpan terpisah."
                101 -> "PNG halaman pertama berhasil disimpan."
                103 -> "Semua halaman berhasil diekspor sebagai PNG dalam ZIP."
                else -> "PDF lembar soal berhasil disimpan."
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


    private fun normalizeMathSymbols(text: String): String {
        var value = text
        value = value.replace("^{\\circ}", "°")
            .replace("^{2}", "²").replace("^{3}", "³")
            .replace("^2", "²").replace("^3", "³")
            .replace("\\circ", "°").replace("\\times", "×")
            .replace("\\div", "÷").replace("\\pm", "±")
            .replace("\\leq", "≤").replace("\\geq", "≥")
            .replace("\\neq", "≠").replace("\\approx", "≈")
            .replace("\\cdot", "·")
        value = value.replace(Regex("""\\frac\{([^{}]+)\}\{([^{}]+)\}""")) { m ->
            when (m.groupValues[1] + "/" + m.groupValues[2]) {
                "1/2" -> "½"; "1/4" -> "¼"; "3/4" -> "¾"
                else -> m.groupValues[1] + "/" + m.groupValues[2]
            }
        }
        return value
    }

    private fun formattedText(source: String): SpannableString {
        val normalized = normalizeMathSymbols(source)
        val out = StringBuilder()
        val ranges = mutableListOf<IntRange>()
        var i = 0
        while (i < normalized.length) {
            if (normalized[i] == '*') {
                val close = normalized.indexOf('*', i + 1)
                if (close > i + 1) {
                    val begin = out.length
                    out.append(normalized.substring(i + 1, close))
                    ranges.add(begin until out.length)
                    i = close + 1
                    continue
                }
            }
            out.append(normalized[i++])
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


    private fun buildImagesZip(source: String): ByteArray {
        val (w, h) = paperSizes[paperIndex]
        val margin = marginPoints[marginIndex]
        val (header, body) = splitDocument(source)
        val scale = 2f
        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = if (paperIndex == 2) 10f else 11f
        }
        val width = w - margin * 2
        val content = formattedText(body)
        val layout = StaticLayout.Builder.obtain(content, 0, content.length, paint, width)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL).setLineSpacing(2f, 1.05f).setIncludePad(false).build()
        val firstStart = margin + 30 + (if (header.isEmpty()) 0 else header.size * 18 + 18)
        val nextStart = margin + 30
        val bottom = h - margin - 32
        val rule = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.GRAY; strokeWidth = 0.7f }
        val brand = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.DKGRAY; textSize = 8f }
        val footer = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.DKGRAY; textSize = 8f; textAlign = Paint.Align.CENTER }
        val heading = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK; typeface = Typeface.DEFAULT_BOLD; textAlign = Paint.Align.CENTER }
        val zipBytes = ByteArrayOutputStream()
        ZipOutputStream(zipBytes).use { zip ->
            var pageNo = 1
            lateinit var bitmap: Bitmap
            lateinit var canvas: Canvas
            var y = firstStart
            fun beginPage(first: Boolean) {
                bitmap = Bitmap.createBitmap((w * scale).toInt(), (h * scale).toInt(), Bitmap.Config.ARGB_8888)
                canvas = Canvas(bitmap).apply { scale(scale, scale); drawColor(Color.WHITE) }
                canvas.drawText("SOALKU", margin.toFloat(), (margin - 12).toFloat(), brand)
                canvas.drawLine(margin.toFloat(), (margin + 2).toFloat(), (w - margin).toFloat(), (margin + 2).toFloat(), rule)
                if (first && header.isNotEmpty()) {
                    var hy = margin + 34f
                    header.forEachIndexed { index, raw ->
                        heading.textSize = if (index == 0) 14f else 11f
                        canvas.drawText(formattedText(raw).toString(), w / 2f, hy, heading)
                        hy += if (index == 0) 23f else 18f
                    }
                    canvas.drawLine(margin.toFloat(), hy + 2f, (w - margin).toFloat(), hy + 2f, rule)
                }
                canvas.drawLine(margin.toFloat(), (h - margin - 14).toFloat(), (w - margin).toFloat(), (h - margin - 14).toFloat(), rule)
                canvas.drawText("Halaman $pageNo", w / 2f, (h - margin + 5).toFloat(), footer)
            }
            fun savePage() {
                zip.putNextEntry(ZipEntry("Soalku-" + pageNo.toString().padStart(2, '0') + ".png"))
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, zip)
                zip.closeEntry()
                bitmap.recycle()
            }
            beginPage(true)
            for (line in 0 until layout.lineCount) {
                val lineHeight = maxOf(1, layout.getLineBottom(line) - layout.getLineTop(line))
                val startLimit = if (pageNo == 1) firstStart else nextStart
                if (y + lineHeight > bottom && y > startLimit) {
                    savePage()
                    pageNo++
                    y = nextStart
                    beginPage(false)
                }
                val start = layout.getLineStart(line)
                val end = layout.getLineEnd(line)
                val part = content.subSequence(start, end)
                val one = StaticLayout.Builder.obtain(part, 0, part.length, paint, width)
                    .setAlignment(Layout.Alignment.ALIGN_NORMAL).setIncludePad(false).build()
                canvas.save()
                canvas.translate(margin.toFloat(), y.toFloat())
                one.draw(canvas)
                canvas.restore()
                y += lineHeight + 2
            }
            savePage()
        }
        return zipBytes.toByteArray()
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
        val border = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.GRAY; strokeWidth = 0.7f }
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
