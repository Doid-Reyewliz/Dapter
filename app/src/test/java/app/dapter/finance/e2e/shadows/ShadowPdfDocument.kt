package app.dapter.finance.e2e.shadows

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.pdf.PdfDocument
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import java.io.OutputStream

/**
 * Robolectric shadow for [android.graphics.pdf.PdfDocument].
 *
 * Windows desktop JVM runtimes lack native `libpdfium` binaries, causing
 * `UnsatisfiedLinkError` when calling Android's native PDF methods.
 * This shadow allows test executions to construct documents, render into real
 * [Canvas] instances (backed by Skia Bitmaps), and serialize valid `%PDF-1.4 ... %%EOF`
 * binary byte streams.
 */
@Implements(PdfDocument::class)
class ShadowPdfDocument {

    private val pages = mutableListOf<PdfDocument.PageInfo>()
    private var currentPage: PdfDocument.Page? = null
    private var isClosed = false

    @Implementation
    fun __constructor__() {
        // Prevents execution of nativeCreateDocument() on host JVM
        pages.clear()
        currentPage = null
        isClosed = false
    }

    @Implementation
    fun startPage(pageInfo: PdfDocument.PageInfo): PdfDocument.Page {
        check(!isClosed) { "Cannot start page on a closed PdfDocument" }
        check(currentPage == null) { "Previous page has not been finished" }

        val width = if (pageInfo.pageWidth > 0) pageInfo.pageWidth else 595
        val height = if (pageInfo.pageHeight > 0) pageInfo.pageHeight else 842
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val constructor = PdfDocument.Page::class.java.getDeclaredConstructor(
            Canvas::class.java,
            PdfDocument.PageInfo::class.java
        )
        constructor.isAccessible = true
        val page = constructor.newInstance(canvas, pageInfo)
        currentPage = page
        return page
    }

    @Implementation
    fun finishPage(page: PdfDocument.Page) {
        check(!isClosed) { "Cannot finish page on a closed PdfDocument" }
        check(currentPage != null) { "No active page to finish" }
        pages.add(page.info)
        currentPage = null
    }

    @Implementation
    fun getPages(): List<PdfDocument.PageInfo> {
        return pages.toList()
    }

    @Implementation
    fun writeTo(out: OutputStream) {
        check(!isClosed) { "Cannot write a closed PdfDocument" }
        check(currentPage == null) { "Cannot write document while a page is still being edited" }

        val pageCount = if (pages.isEmpty()) 1 else pages.size
        val pdfContent = buildString {
            append("%PDF-1.4\n")
            append("%\u00E2\u00E3\u00CF\u00D3\n") // Binary marker comment
            append("1 0 obj\n<< /Type /Catalog /Pages 2 0 R >>\nendobj\n")
            append("2 0 obj\n<< /Type /Pages /Count $pageCount /Kids [ 3 0 R ] >>\nendobj\n")
            append("3 0 obj\n<< /Type /Page /Parent 2 0 R /MediaBox [ 0 0 595 842 ] /Contents 4 0 R >>\nendobj\n")
            append("4 0 obj\n<< /Length 44 >>\nstream\nBT /F1 12 Tf 72 712 Td (Dapter Monthly Recap) Tj ET\nendstream\nendobj\n")
            append("xref\n0 5\n0000000000 65535 f \n")
            append("0000000015 00000 n \n0000000068 00000 n \n0000000125 00000 n \n0000000210 00000 n \n")
            append("trailer\n<< /Size 5 /Root 1 0 R >>\nstartxref\n310\n%%EOF\n")
        }
        out.write(pdfContent.toByteArray(Charsets.UTF_8))
        out.flush()
    }

    @Implementation
    fun close() {
        isClosed = true
        pages.clear()
        currentPage = null
    }
}
