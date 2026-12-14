package com.nadojakga.app.data

import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 작품(질문지 답안)을 PDF 로 정리한다.
 * 휴대폰에 저장한 뒤 카카오톡/Gmail 로 보낼 때 쓴다.
 */
object WorkExport {

    enum class Kind { TITLE, META, SECTION, QUESTION, LABEL, BODY, EMPTY }

    data class Block(val kind: Kind, val text: String)

    private const val NOT_ANSWERED = "(작성하지 않음)"

    /** 작품 내용을 순서대로 늘어놓은 덩어리 목록. 글과 PDF 모두 이것으로 만든다 */
    fun blocks(title: String, author: String?, answers: Map<String, String>): List<Block> = buildList {
        add(Block(Kind.TITLE, title.ifBlank { "제목 없음" }))
        if (!author.isNullOrBlank()) add(Block(Kind.META, "작성자: $author"))
        add(Block(Kind.META, "만든 날: " + SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.KOREA).format(Date())))
        add(Block(Kind.META, "나도작가 - 소설 창작 준비단계 앱에서 작성한 이야기 구상입니다."))

        QuestionBook.sections.forEachIndexed { si, section ->
            add(Block(Kind.SECTION, "${si + 1}단계. ${section.title}"))
            section.questions.forEach { q ->
                add(Block(Kind.QUESTION, "${q.number}. ${q.title}"))
                fun answer(v: String?) = if (v.isNullOrBlank()) Block(Kind.EMPTY, NOT_ANSWERED) else Block(Kind.BODY, v.trim())
                when {
                    q.choices.isNotEmpty() -> {
                        add(Block(Kind.LABEL, "선택"))
                        add(answer(q.pickedText(answers[q.choiceKey])))
                        if (q.choiceDetailLabel != null) {
                            add(Block(Kind.LABEL, q.choiceDetailLabel))
                            add(answer(answers[q.detailKey]))
                        }
                    }
                    q.fields.isEmpty() -> add(answer(answers[q.id]))
                    else -> q.fields.forEach { f ->
                        add(Block(Kind.LABEL, f.label))
                        add(answer(answers[f.key]))
                    }
                }
            }
        }
    }

    /** 파일 이름에 쓸 수 없는 글자를 바꾼다 */
    fun fileName(title: String, ext: String): String {
        val base = title.trim().ifBlank { "나도작가" }.replace(Regex("[\\\\/:*?\"<>|\\n\\r\\t]"), "_").take(40)
        return "$base.$ext"
    }

    // ------------------------------- PDF -------------------------------

    private const val PAGE_W = 595 // A4 (pt)
    private const val PAGE_H = 842
    private const val MARGIN = 50f
    private val BLUE = Color.rgb(0x1E, 0x4F, 0xA3)
    private val TEXT = Color.rgb(0x1F, 0x24, 0x2E)
    private val SUB = Color.rgb(0x6B, 0x72, 0x80)
    private val LINE = Color.rgb(0xC9, 0xD6, 0xEE)

    private fun paint(size: Float, color: Int, bold: Boolean) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = size
        this.color = color
        typeface = Typeface.create(Typeface.DEFAULT, if (bold) Typeface.BOLD else Typeface.NORMAL)
    }

    /** 덩어리 종류별 (글꼴, 위 여백) */
    private fun style(kind: Kind): Pair<TextPaint, Float> = when (kind) {
        Kind.TITLE -> paint(20f, BLUE, true) to 0f
        Kind.META -> paint(9.5f, SUB, false) to 4f
        Kind.SECTION -> paint(14f, BLUE, true) to 22f
        Kind.QUESTION -> paint(11.5f, TEXT, true) to 14f
        Kind.LABEL -> paint(9.5f, BLUE, true) to 6f
        Kind.BODY -> paint(10.5f, TEXT, false) to 2f
        Kind.EMPTY -> paint(10.5f, SUB, false) to 2f
    }

    /** PDF 를 만들어 out 에 쓴다 (out 은 닫지 않는다) */
    fun writePdf(blocks: List<Block>, out: OutputStream) {
        val doc = PdfDocument()
        val contentW = (PAGE_W - MARGIN * 2).toInt()
        val bottom = PAGE_H - MARGIN - 14f // 아래쪽 쪽번호 자리
        val footerPaint = paint(8.5f, SUB, false)

        var pageNo = 0
        var page: PdfDocument.Page? = null
        var y = MARGIN

        fun finishPage() {
            page?.let {
                it.canvas.drawText("나도작가  -  $pageNo", MARGIN, PAGE_H - MARGIN + 6f, footerPaint)
                doc.finishPage(it)
            }
        }

        fun newPage() {
            finishPage()
            pageNo++
            page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageNo).create())
            y = MARGIN
        }

        newPage()
        blocks.forEach { b ->
            val (p, spaceBefore) = style(b.kind)
            val layout = StaticLayout.Builder.obtain(b.text, 0, b.text.length, p, contentW)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setLineSpacing(0f, 1.25f)
                .setIncludePad(false)
                .build()
            // 제목류는 바로 아래 내용과 떨어지지 않도록, 남은 자리가 적으면 다음 쪽에서 시작
            val keepWithNext = if (b.kind == Kind.SECTION || b.kind == Kind.QUESTION || b.kind == Kind.LABEL) 40f else 0f
            if (y > MARGIN) y += spaceBefore
            if (y + layout.getLineBottom(0) + keepWithNext > bottom) newPage()

            for (line in 0 until layout.lineCount) {
                val top = layout.getLineTop(line)
                val h = layout.getLineBottom(line) - top
                if (y + h > bottom) newPage()
                val start = layout.getLineStart(line)
                var end = layout.getLineEnd(line)
                while (end > start && (b.text[end - 1] == '\n' || b.text[end - 1] == '\r')) end--
                val baseline = y + (layout.getLineBaseline(line) - top)
                page!!.canvas.drawText(b.text, start, end, MARGIN, baseline, p)
                y += h
            }
            if (b.kind == Kind.SECTION || b.kind == Kind.TITLE) {
                val linePaint = Paint().apply { color = if (b.kind == Kind.TITLE) BLUE else LINE; strokeWidth = 1f }
                page!!.canvas.drawLine(MARGIN, y + 4f, PAGE_W - MARGIN, y + 4f, linePaint)
                y += 8f
            }
        }
        finishPage()
        doc.writeTo(out)
        doc.close()
    }
}
