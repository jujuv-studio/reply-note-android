package com.jujuv.replynote.ui

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream
import kotlin.math.cos
import kotlin.math.sin

/**
 * `뭐라 답하지` 시즌·이벤트 인사말 카드 생성기 (외부 라이브러리 0 · 외부 이미지 0).
 *
 * · 1080×1350px(4:5 — 메신저 이미지 공유에 최적) Bitmap을 Android 기본 Canvas API만으로 직접 렌더링합니다.
 * · 모든 장식(눈송이·별·해 호선·전통 문양·보케)은 코드가 그리는 벡터 도형이라 저작권 걱정이 없습니다.
 * · 본문은 StaticLayout 자동 줄바꿈 + 글자 크기 자동 축소로 안전 여백(140px) 안에 항상 들어갑니다.
 * · 공유: cacheDir/shared_cards/card.png 로 저장 → FileProvider URI → Intent.ACTION_SEND(image/png).
 *   (FileProvider 선언은 README_적용안내.md 의 매니페스트/ res/xml/file_paths.xml 안내를 참고하세요. 새 권한 0개)
 */
enum class GreetingTheme(
    val label: String,
    val defaultTitle: String,
    val defaultBody: String,
    val swatch: Int
) {
    CHRISTMAS(
        label = "크리스마스",
        defaultTitle = "Merry Christmas",
        defaultBody = "함께해 주셔서 감사해요.\n따뜻하고 행복한 크리스마스 보내세요.",
        swatch = 0xFF7A1828.toInt()
    ),
    NEW_YEAR(
        label = "신정·연말",
        defaultTitle = "Happy New Year",
        defaultBody = "새해에도 늘 건강하시고\n하고 싶은 일 모두 이루시길 바랍니다.",
        swatch = 0xFF1B3766.toInt()
    ),
    LUNAR_NEW_YEAR(
        label = "구정·설날",
        defaultTitle = "새해 복 많이 받으세요",
        defaultBody = "한 해 동안 베풀어 주신 마음\n잊지 않겠습니다.\n가정에 웃음꽃 가득하시길 바랍니다.",
        swatch = 0xFFEBDCC0.toInt()
    ),
    CELEBRATION(
        label = "감사·축하",
        defaultTitle = "Thank You",
        defaultBody = "늘 응원해 주셔서 감사합니다.\n좋은 일만 가득하시길 바랍니다.",
        swatch = 0xFFFFC4A2.toInt()
    );
}

object GreetingCardGenerator {

    const val CARD_WIDTH = 1080
    const val CARD_HEIGHT = 1350
    const val DEFAULT_FOOTER = "뭐라 답하지"
    const val SHARE_DIR = "shared_cards"
    const val SHARE_FILE_NAME = "card.png"

    /** AndroidManifest 의 android:authorities="${applicationId}.fileprovider" 와 짝을 이룹니다. */
    const val AUTHORITY_SUFFIX = ".fileprovider"

    private const val TITLE_TOP = 318f
    private const val ORNAMENT_Y = 206f
    private const val SENDER_BASELINE = 1014f
    private const val FOOTER_BASELINE = 1228f

    /**
     * 인사말 카드 한 장을 4:5 Bitmap 으로 렌더링합니다.
     *
     * @param theme      4가지 테마 (CHRISTMAS / NEW_YEAR / LUNAR_NEW_YEAR / CELEBRATION)
     * @param title      카드 제목 (비어 있으면 테마 기본 제목)
     * @param bodyText   본문 (비어 있으면 테마 기본 문구, 자동 줄바꿈)
     * @param senderName 보내는 사람 이름 (비어 있으면 생략)
     * @param footerBrand 하단 브랜드 문구
     * @param width      결과 Bitmap 너비 (기본 1080). 미리보기는 작게(예: 432) 호출하면 빠릅니다.
     * @param height     결과 Bitmap 높이 (기본 1350)
     */
    fun render(
        theme: GreetingTheme,
        title: String,
        bodyText: String,
        senderName: String,
        footerBrand: String = DEFAULT_FOOTER,
        width: Int = CARD_WIDTH,
        height: Int = CARD_HEIGHT
    ): Bitmap {
        val safeW = if (width > 0) width else CARD_WIDTH
        val safeH = if (height > 0) height else CARD_HEIGHT
        val bitmap = Bitmap.createBitmap(safeW, safeH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val scale = minOf(safeW / CARD_WIDTH.toFloat(), safeH / CARD_HEIGHT.toFloat())
        canvas.scale(scale, scale)
        canvas.translate((safeW / scale - CARD_WIDTH) / 2f, (safeH / scale - CARD_HEIGHT) / 2f)

        val palette = paletteOf(theme)
        drawBackground(canvas, theme)
        drawDecorations(canvas, theme)
        drawFrame(canvas, theme)
        drawTopOrnament(canvas, theme)
        drawTexts(canvas, theme, palette, title, bodyText, senderName, footerBrand)
        return bitmap
    }

    /**
     * Bitmap 을 cacheDir/shared_cards/card.png 로 저장하고 FileProvider URI 로 공유 시트를 엽니다.
     * @return 공유 시트를 열었으면 true, 실패하면 false (앱은 절대 크래시하지 않습니다)
     */
    fun shareBitmap(
        context: Context,
        bitmap: Bitmap,
        chooserTitle: String = "인사 카드 보내기"
    ): Boolean {
        return runCatching {
            val dir = File(context.cacheDir, SHARE_DIR)
            if (!dir.exists() && !dir.mkdirs()) return false
            val file = File(dir, SHARE_FILE_NAME)
            val saved = FileOutputStream(file).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            if (!saved) return false

            val authority = context.packageName + AUTHORITY_SUFFIX
            val uri: Uri = FileProvider.getUriForFile(context, authority, file)
            val send = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                clipData = ClipData.newUri(context.contentResolver, SHARE_FILE_NAME, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(send, chooserTitle).apply {
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(chooser)
            true
        }.getOrDefault(false)
    }

    // ───────────────────────────── 배경 ─────────────────────────────

    private fun drawBackground(canvas: Canvas, theme: GreetingTheme) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val full = RectF(0f, 0f, CARD_WIDTH.toFloat(), CARD_HEIGHT.toFloat())
        when (theme) {
            GreetingTheme.CHRISTMAS -> {
                paint.shader = LinearGradient(
                    0f, 0f, 0f, CARD_HEIGHT.toFloat(),
                    intArrayOf(0xFF6A1322.toInt(), 0xFF45101D.toInt(), 0xFF2B0810.toInt()),
                    floatArrayOf(0f, 0.55f, 1f),
                    Shader.TileMode.CLAMP
                )
                canvas.drawRect(full, paint)
                paint.shader = RadialGradient(
                    540f, 250f, 560f,
                    0x2EFFD68A, 0x00FFD68A,
                    Shader.TileMode.CLAMP
                )
                canvas.drawRect(full, paint)
            }
            GreetingTheme.NEW_YEAR -> {
                paint.shader = LinearGradient(
                    0f, 0f, 0f, CARD_HEIGHT.toFloat(),
                    intArrayOf(0xFF122A52.toInt(), 0xFF0A1A36.toInt(), 0xFF040B1A.toInt()),
                    floatArrayOf(0f, 0.5f, 1f),
                    Shader.TileMode.CLAMP
                )
                canvas.drawRect(full, paint)
            }
            GreetingTheme.LUNAR_NEW_YEAR -> {
                paint.shader = LinearGradient(
                    0f, 0f, 0f, CARD_HEIGHT.toFloat(),
                    intArrayOf(0xFFFDF8EC.toInt(), 0xFFF6EDDB.toInt(), 0xFFECDFC4.toInt()),
                    floatArrayOf(0f, 0.5f, 1f),
                    Shader.TileMode.CLAMP
                )
                canvas.drawRect(full, paint)
            }
            GreetingTheme.CELEBRATION -> {
                paint.shader = LinearGradient(
                    0f, 0f, 0f, CARD_HEIGHT.toFloat(),
                    intArrayOf(0xFFFFF8F0.toInt(), 0xFFFFE4D0.toInt(), 0xFFFFCFB8.toInt()),
                    floatArrayOf(0f, 0.55f, 1f),
                    Shader.TileMode.CLAMP
                )
                canvas.drawRect(full, paint)
            }
        }
    }

    // ───────────────────────────── 테마별 장식 ─────────────────────────────

    private fun drawDecorations(canvas: Canvas, theme: GreetingTheme) {
        when (theme) {
            GreetingTheme.CHRISTMAS -> drawChristmasDecorations(canvas)
            GreetingTheme.NEW_YEAR -> drawNewYearDecorations(canvas)
            GreetingTheme.LUNAR_NEW_YEAR -> drawLunarDecorations(canvas)
            GreetingTheme.CELEBRATION -> drawCelebrationDecorations(canvas)
        }
    }

    /** 딥 버건디 바탕에 은은한 눈송이 34개 (저채도·저투명, 글자 영역에서는 더 흐리게). */
    private fun drawChristmasDecorations(canvas: Canvas) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.style = Paint.Style.STROKE
        paint.strokeCap = Paint.Cap.ROUND
        val rnd = Lcg(20261225L)
        for (i in 0 until 34) {
            val cx = rnd.next() * CARD_WIDTH
            val cy = rnd.next() * CARD_HEIGHT
            val radius = 5f + rnd.next() * 15f
            val rotation = rnd.next() * 60f
            val baseAlpha = 0.07f + rnd.next() * 0.14f
            val inTextZone = cx > 150f && cx < 930f && cy > 300f && cy < 920f
            val alpha = (baseAlpha * (if (inTextZone) 0.5f else 1f) * 255f).toInt().coerceIn(0, 255)
            paint.color = 0xFFFFFFFF.toInt()
            paint.alpha = alpha
            paint.strokeWidth = 1.6f + radius * 0.14f
            drawSnowflake(canvas, paint, cx, cy, radius * 2.4f, rotation)
        }
    }

    /** 미드나잇 네이비 바탕에 별가루·반짝이·아래에서 떠오르는 해의 호선. */
    private fun drawNewYearDecorations(canvas: Canvas) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.style = Paint.Style.FILL

        // 작은 별가루
        val rnd = Lcg(20270101L)
        for (i in 0 until 46) {
            val cx = rnd.next() * CARD_WIDTH
            val cy = rnd.next() * 980f
            val r = 1.2f + rnd.next() * 2.2f
            val alpha = ((0.18f + rnd.next() * 0.62f) * 255f).toInt().coerceIn(0, 255)
            paint.color = 0xFFF8ECD0.toInt()
            paint.alpha = alpha
            canvas.drawCircle(cx, cy, r, paint)
        }

        // 네 갈래 반짝이
        paint.color = 0xFFF8E7BF.toInt()
        paint.alpha = 215
        val sparkles = arrayOf(
            floatArrayOf(168f, 318f, 16f), floatArrayOf(908f, 268f, 13f),
            floatArrayOf(148f, 648f, 12f), floatArrayOf(932f, 584f, 14f),
            floatArrayOf(252f, 148f, 11f), floatArrayOf(842f, 152f, 12f),
            floatArrayOf(292f, 962f, 9f), floatArrayOf(792f, 976f, 10f)
        )
        for (sp in sparkles) {
            canvas.drawPath(sparklePath(sp[0], sp[1], sp[2]), paint)
        }

        // 떠오르는 해 — 아래쪽 따뜻한 빛망울 + 동심원 호선
        paint.alpha = 255
        paint.shader = RadialGradient(540f, 1340f, 340f, 0x36F3DCA8.toInt(), 0x00F3DCA8, Shader.TileMode.CLAMP)
        canvas.drawCircle(540f, 1340f, 340f, paint)
        paint.shader = null
        paint.style = Paint.Style.STROKE
        paint.strokeCap = Paint.Cap.ROUND
        val radii = floatArrayOf(196f, 236f, 276f, 316f)
        val alphas = intArrayOf(64, 52, 40, 30)
        val widths = floatArrayOf(3.2f, 2.6f, 2.0f, 1.6f)
        for (i in radii.indices) {
            val r = radii[i]
            paint.color = 0xFFF1D9A3.toInt()
            paint.alpha = alphas[i]
            paint.strokeWidth = widths[i]
            canvas.drawArc(RectF(540f - r, 1350f - r, 540f + r, 1350f + r), 180f, 180f, false, paint)
        }
    }

    /** 한지 아이보리 바탕에 한지 섬유결·전통 코너 문양·연홍 낙관. */
    private fun drawLunarDecorations(canvas: Canvas) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.style = Paint.Style.STROKE
        paint.strokeCap = Paint.Cap.ROUND
        val rnd = Lcg(20260217L)
        for (i in 0 until 60) {
            val x = rnd.next() * CARD_WIDTH
            val y = rnd.next() * CARD_HEIGHT
            val len = 24f + rnd.next() * 80f
            val angle = (rnd.next() - 0.5f) * 0.36f
            val alpha = ((0.03f + rnd.next() * 0.05f) * 255f).toInt().coerceIn(0, 255)
            paint.color = 0xFF7A5A3C.toInt()
            paint.alpha = alpha
            paint.strokeWidth = 1f + rnd.next() * 0.8f
            canvas.drawLine(x, y, x + cos(angle) * len, y + sin(angle) * len, paint)
        }

        drawLunarCorner(canvas, 64f, 64f, 1f, 1f)
        drawLunarCorner(canvas, 1016f, 64f, -1f, 1f)
        drawLunarCorner(canvas, 64f, 1286f, 1f, -1f)
        drawLunarCorner(canvas, 1016f, 1286f, -1f, -1f)

        drawSeal(canvas, 862f, 1112f)
    }

    /** 웜 피치/크림 바탕에 부드러운 보케 빛망울과 작은 색종이 점. */
    private fun drawCelebrationDecorations(canvas: Canvas) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val rnd = Lcg(20260505L)
        val bokehColors = intArrayOf(0x66FFFFFF, 0x55FFB58E.toInt(), 0x44FFD89B.toInt(), 0x44FFC4C4.toInt())
        for (i in 0 until 16) {
            val cx = rnd.next() * CARD_WIDTH
            val cy = rnd.next() * CARD_HEIGHT
            val r = 44f + rnd.next() * 120f
            val base = bokehColors[i % bokehColors.size]
            paint.shader = RadialGradient(cx, cy, r, base, base and 0x00FFFFFF, Shader.TileMode.CLAMP)
            canvas.drawCircle(cx, cy, r, paint)
        }
        paint.shader = null

        paint.style = Paint.Style.FILL
        val dotColors = intArrayOf(0x77C9704F.toInt(), 0x99D8A45C.toInt(), 0x66E0897A.toInt())
        for (i in 0 until 28) {
            val cx = rnd.next() * CARD_WIDTH
            val cy = rnd.next() * CARD_HEIGHT
            val r = 3f + rnd.next() * 5f
            paint.color = dotColors[i % dotColors.size]
            canvas.drawCircle(cx, cy, r, paint)
        }

        paint.color = 0xCCFFFFFF.toInt()
        val sparkles = arrayOf(
            floatArrayOf(180f, 300f, 12f), floatArrayOf(890f, 248f, 10f),
            floatArrayOf(150f, 720f, 10f), floatArrayOf(930f, 660f, 11f),
            floatArrayOf(300f, 988f, 8f), floatArrayOf(786f, 1002f, 9f)
        )
        for (sp in sparkles) {
            canvas.drawPath(sparklePath(sp[0], sp[1], sp[2]), paint)
        }
    }

    // ───────────────────────────── 테두리 ─────────────────────────────

    private fun drawFrame(canvas: Canvas, theme: GreetingTheme) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.style = Paint.Style.STROKE
        when (theme) {
            GreetingTheme.CHRISTMAS -> {
                paint.color = 0xD9E9C97E.toInt()
                paint.strokeWidth = 3.5f
                canvas.drawRoundRect(RectF(48f, 48f, 1032f, 1302f), 30f, 30f, paint)
                paint.color = 0x66E9C97E
                paint.strokeWidth = 1.5f
                canvas.drawRoundRect(RectF(70f, 70f, 1010f, 1280f), 18f, 18f, paint)

                paint.color = 0x99E9C97E.toInt()
                paint.strokeWidth = 2f
                paint.strokeCap = Paint.Cap.ROUND
                val r = 70f
                canvas.drawArc(RectF(70f, 70f, 70f + r, 70f + r), 0f, 90f, false, paint)
                canvas.drawArc(RectF(1010f - r, 70f, 1010f, 70f + r), 90f, 90f, false, paint)
                canvas.drawArc(RectF(1010f - r, 1280f - r, 1010f, 1280f), 180f, 90f, false, paint)
                canvas.drawArc(RectF(70f, 1280f - r, 70f + r, 1280f), 270f, 90f, false, paint)

                paint.style = Paint.Style.FILL
                paint.color = 0xFFE9C97E.toInt()
                val corners = arrayOf(
                    floatArrayOf(70f, 70f), floatArrayOf(1010f, 70f),
                    floatArrayOf(1010f, 1280f), floatArrayOf(70f, 1280f)
                )
                for (c in corners) canvas.drawPath(diamondPath(c[0], c[1], 8f), paint)
            }
            GreetingTheme.NEW_YEAR -> {
                paint.color = 0xCCF1D9A3.toInt()
                paint.strokeWidth = 2.6f
                canvas.drawRoundRect(RectF(46f, 46f, 1034f, 1304f), 10f, 10f, paint)
                paint.color = 0x66F1D9A3
                paint.strokeWidth = 1.2f
                canvas.drawRoundRect(RectF(66f, 66f, 1014f, 1284f), 5f, 5f, paint)

                paint.style = Paint.Style.FILL
                paint.color = 0xFFF1D9A3.toInt()
                val corners = arrayOf(
                    floatArrayOf(66f, 66f), floatArrayOf(1014f, 66f),
                    floatArrayOf(1014f, 1284f), floatArrayOf(66f, 1284f)
                )
                for (c in corners) canvas.drawPath(diamondPath(c[0], c[1], 7f), paint)
            }
            GreetingTheme.LUNAR_NEW_YEAR -> {
                paint.color = 0x99B28A45.toInt()
                paint.strokeWidth = 2.4f
                canvas.drawRoundRect(RectF(46f, 46f, 1034f, 1304f), 6f, 6f, paint)
                paint.color = 0x88C4473A.toInt()
                paint.strokeWidth = 1.3f
                canvas.drawRoundRect(RectF(64f, 64f, 1016f, 1286f), 3f, 3f, paint)
            }
            GreetingTheme.CELEBRATION -> {
                paint.color = 0x99C9704F.toInt()
                paint.strokeWidth = 3.2f
                canvas.drawRoundRect(RectF(46f, 46f, 1034f, 1304f), 48f, 48f, paint)
                paint.color = 0x66D8A45C.toInt()
                paint.strokeWidth = 1.4f
                canvas.drawRoundRect(RectF(68f, 68f, 1012f, 1282f), 34f, 34f, paint)
            }
        }
    }

    // ───────────────────────────── 상단 장식 ─────────────────────────────

    private fun drawTopOrnament(canvas: Canvas, theme: GreetingTheme) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val cx = 540f
        val cy = ORNAMENT_Y
        when (theme) {
            GreetingTheme.CHRISTMAS -> {
                paint.style = Paint.Style.FILL
                paint.shader = RadialGradient(cx, cy, 96f, 0x66FFE3A0, 0x00FFE3A0, Shader.TileMode.CLAMP)
                canvas.drawCircle(cx, cy, 96f, paint)
                paint.shader = null
                paint.color = 0xFFF4D88E.toInt()
                canvas.drawPath(starPath(cx, cy, 42f, 18f), paint)

                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 1.6f
                paint.strokeCap = Paint.Cap.ROUND
                paint.color = 0x88E9C97E.toInt()
                canvas.drawLine(cx - 380f, cy, cx - 116f, cy, paint)
                canvas.drawLine(cx + 116f, cy, cx + 380f, cy, paint)

                paint.style = Paint.Style.FILL
                paint.color = 0xFFF4D88E.toInt()
                canvas.drawPath(sparklePath(cx - 236f, cy, 9f), paint)
                canvas.drawPath(sparklePath(cx + 236f, cy, 9f), paint)
                canvas.drawPath(diamondPath(cx - 380f, cy, 5f), paint)
                canvas.drawPath(diamondPath(cx + 380f, cy, 5f), paint)
            }
            GreetingTheme.NEW_YEAR -> {
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 1.6f
                paint.color = 0x99F1D9A3.toInt()
                canvas.drawCircle(cx, cy, 30f, paint)

                paint.style = Paint.Style.FILL
                paint.color = 0xFFF8E7BF.toInt()
                canvas.drawPath(sparklePath(cx, cy, 22f), paint)
                val d = 52f
                canvas.drawCircle(cx - d, cy, 3.5f, paint)
                canvas.drawCircle(cx + d, cy, 3.5f, paint)
                canvas.drawCircle(cx, cy - d, 3.5f, paint)
                canvas.drawCircle(cx, cy + d, 3.5f, paint)

                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 1.5f
                paint.color = 0x99F1D9A3.toInt()
                canvas.drawLine(cx - 380f, cy, cx - 104f, cy, paint)
                canvas.drawLine(cx + 104f, cy, cx + 380f, cy, paint)

                paint.style = Paint.Style.FILL
                canvas.drawPath(diamondPath(cx - 380f, cy, 5f), paint)
                canvas.drawPath(diamondPath(cx + 380f, cy, 5f), paint)
            }
            GreetingTheme.LUNAR_NEW_YEAR -> {
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 1.8f
                paint.strokeCap = Paint.Cap.ROUND
                paint.color = 0xCCB28A45.toInt()
                canvas.drawLine(cx - 370f, cy, cx - 40f, cy, paint)
                canvas.drawLine(cx + 40f, cy, cx + 370f, cy, paint)

                paint.style = Paint.Style.FILL
                paint.color = 0xFFC4473A.toInt()
                canvas.drawPath(diamondPath(cx, cy, 15f), paint)
                paint.color = 0xFFFDF8EC.toInt()
                canvas.drawPath(diamondPath(cx, cy, 6f), paint)
                paint.color = 0xFFB28A45.toInt()
                canvas.drawCircle(cx - 30f, cy, 3.5f, paint)
                canvas.drawCircle(cx + 30f, cy, 3.5f, paint)
                canvas.drawPath(diamondPath(cx - 370f, cy, 5f), paint)
                canvas.drawPath(diamondPath(cx + 370f, cy, 5f), paint)
            }
            GreetingTheme.CELEBRATION -> {
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 2.6f
                paint.color = 0xD9C9704F.toInt()
                canvas.drawCircle(cx, cy, 22f, paint)

                paint.strokeWidth = 3.4f
                paint.strokeCap = Paint.Cap.ROUND
                for (i in 0 until 8) {
                    val a = Math.toRadians(i * 45.0)
                    val dx = cos(a).toFloat()
                    val dy = sin(a).toFloat()
                    paint.color = if (i % 2 == 0) 0xFFC9704F.toInt() else 0xFFD8A45C.toInt()
                    canvas.drawLine(cx + dx * 32f, cy + dy * 32f, cx + dx * 46f, cy + dy * 46f, paint)
                }

                paint.style = Paint.Style.FILL
                paint.color = 0xFFD8A45C.toInt()
                canvas.drawCircle(cx, cy, 6f, paint)

                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 1.6f
                paint.color = 0x99C9704F.toInt()
                canvas.drawLine(cx - 370f, cy, cx - 70f, cy, paint)
                canvas.drawLine(cx + 70f, cy, cx + 370f, cy, paint)

                paint.style = Paint.Style.FILL
                canvas.drawCircle(cx - 370f, cy, 3.5f, paint)
                canvas.drawCircle(cx + 370f, cy, 3.5f, paint)
            }
        }
    }

    // ───────────────────────────── 전통 코너 문양 · 낙관 ─────────────────────────────

    /** 안쪽 모서리(x, y)에서 카드 안쪽(dirX, dirY)으로 뻗는 3겹 ㄱ자 문양. */
    private fun drawLunarCorner(canvas: Canvas, x: Float, y: Float, dirX: Float, dirY: Float) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val offsets = floatArrayOf(24f, 44f, 64f)
        val colors = intArrayOf(0xCCC4473A.toInt(), 0xCCB28A45.toInt(), 0x99C4473A.toInt())
        val widths = floatArrayOf(2.6f, 1.9f, 1.5f)
        for (i in offsets.indices) {
            val o = offsets[i]
            val arm = 98f - i * 10f
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = widths[i]
            paint.strokeJoin = Paint.Join.MITER
            paint.color = colors[i]
            val path = Path()
            path.moveTo(x + dirX * o, y + dirY * (o + arm))
            path.lineTo(x + dirX * o, y + dirY * o)
            path.lineTo(x + dirX * (o + arm), y + dirY * o)
            canvas.drawPath(path, paint)

            paint.style = Paint.Style.FILL
            canvas.drawPath(diamondPath(x + dirX * (o + 7f), y + dirY * (o + 7f), 7.5f - i), paint)
            canvas.drawCircle(x + dirX * (o + arm), y + dirY * o, 2.8f, paint)
        }
    }

    private fun drawSeal(canvas: Canvas, cx: Float, cy: Float) {
        val half = 41f
        val rect = RectF(cx - half, cy - half, cx + half, cy + half)
        val fill = Paint(Paint.ANTI_ALIAS_FLAG)
        fill.color = 0xE0C4473A.toInt()
        canvas.drawRoundRect(rect, 10f, 10f, fill)

        val line = Paint(Paint.ANTI_ALIAS_FLAG)
        line.style = Paint.Style.STROKE
        line.strokeWidth = 1.6f
        line.color = 0xCCFCF3E3.toInt()
        canvas.drawRoundRect(RectF(rect.left + 6f, rect.top + 6f, rect.right - 6f, rect.bottom - 6f), 6f, 6f, line)

        val text = TextPaint(Paint.ANTI_ALIAS_FLAG)
        text.typeface = Typeface.create("serif", Typeface.BOLD)
        text.textSize = 46f
        text.color = 0xFFFCF3E3.toInt()
        text.textAlign = Paint.Align.CENTER
        val bounds = Rect()
        text.getTextBounds("福", 0, 1, bounds)
        canvas.drawText("福", cx, cy - (bounds.top + bounds.bottom) / 2f, text)
    }

    // ───────────────────────────── 글자 ─────────────────────────────

    private fun drawTexts(
        canvas: Canvas,
        theme: GreetingTheme,
        palette: Palette,
        title: String,
        bodyText: String,
        senderName: String,
        footerBrand: String
    ) {
        val titleText = title.trim().ifEmpty { theme.defaultTitle }
        val body = bodyText.trim().ifEmpty { theme.defaultBody }
        val centerX = CARD_WIDTH / 2f
        val serifBold = Typeface.create("serif", Typeface.BOLD)
        val serifRegular = Typeface.create("serif", Typeface.NORMAL)
        val sans = Typeface.create("sans-serif", Typeface.NORMAL)

        // 제목 — 세리프, 2줄까지 자동 축소
        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG)
        titlePaint.color = palette.title
        titlePaint.typeface = serifBold
        titlePaint.letterSpacing = if (theme == GreetingTheme.LUNAR_NEW_YEAR) 0.03f else 0.015f
        val titleStart = when (theme) {
            GreetingTheme.LUNAR_NEW_YEAR -> 84f
            GreetingTheme.CHRISTMAS -> 98f
            GreetingTheme.NEW_YEAR -> 96f
            GreetingTheme.CELEBRATION -> 100f
        }
        val titleLayout = layoutFitted(
            text = titleText,
            paint = titlePaint,
            width = 860,
            maxHeight = 230,
            startSize = titleStart,
            minSize = 52f,
            lineMult = 1.12f,
            maxLines = 2
        )
        drawLayoutCentered(canvas, titleLayout, centerX, TITLE_TOP)

        // 구분선
        val dividerY = TITLE_TOP + titleLayout.height + 40f
        drawDivider(canvas, theme, palette, dividerY)

        // 본문 — 산세리프, 자동 줄바꿈 + 8줄·300px 안으로 자동 축소
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG)
        bodyPaint.color = palette.body
        bodyPaint.typeface = sans
        bodyPaint.letterSpacing = 0.01f
        val bodyLayout = layoutFitted(
            text = body,
            paint = bodyPaint,
            width = 800,
            maxHeight = 300,
            startSize = 42f,
            minSize = 28f,
            lineMult = 1.55f,
            maxLines = 8
        )
        drawLayoutCentered(canvas, bodyLayout, centerX, dividerY + 44f)

        // 보내는 사람
        val who = senderName.trim()
        if (who.isNotEmpty()) {
            val senderText = if (who.endsWith("드림") || who.endsWith("올림")) who else "$who 드림"
            val senderPaint = TextPaint(Paint.ANTI_ALIAS_FLAG)
            senderPaint.color = palette.sender
            senderPaint.typeface = serifRegular
            senderPaint.letterSpacing = 0.08f
            senderPaint.textAlign = Paint.Align.CENTER
            var size = 40f
            senderPaint.textSize = size
            while (size > 26f && senderPaint.measureText(senderText) > 800f) {
                size -= 2f
                senderPaint.textSize = size
            }
            val rule = Paint(Paint.ANTI_ALIAS_FLAG)
            rule.color = palette.divider
            rule.alpha = 120
            rule.strokeWidth = 1.4f
            canvas.drawLine(centerX - 34f, SENDER_BASELINE - 62f, centerX + 34f, SENDER_BASELINE - 62f, rule)
            canvas.drawText(senderText, centerX, SENDER_BASELINE, senderPaint)
        }

        // 하단 브랜드 문구
        val brand = footerBrand.trim()
        if (brand.isNotEmpty()) {
            val footerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG)
            footerPaint.color = palette.footer
            footerPaint.alpha = 200
            footerPaint.typeface = sans
            footerPaint.letterSpacing = 0.24f
            footerPaint.textAlign = Paint.Align.CENTER
            footerPaint.textSize = 25f
            canvas.drawText(brand, centerX, FOOTER_BASELINE, footerPaint)

            val dot = Paint(Paint.ANTI_ALIAS_FLAG)
            dot.color = palette.divider
            dot.alpha = 150
            canvas.drawCircle(centerX - 20f, FOOTER_BASELINE - 42f, 2.8f, dot)
            canvas.drawCircle(centerX, FOOTER_BASELINE - 42f, 2.8f, dot)
            canvas.drawCircle(centerX + 20f, FOOTER_BASELINE - 42f, 2.8f, dot)
        }
    }

    private fun drawDivider(canvas: Canvas, theme: GreetingTheme, palette: Palette, y: Float) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val cx = 540f
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 1.5f
        paint.strokeCap = Paint.Cap.ROUND
        paint.color = palette.divider
        paint.alpha = if (theme == GreetingTheme.LUNAR_NEW_YEAR || theme == GreetingTheme.CELEBRATION) 150 else 190
        canvas.drawLine(cx - 230f, y, cx - 30f, y, paint)
        canvas.drawLine(cx + 30f, y, cx + 230f, y, paint)

        paint.style = Paint.Style.FILL
        paint.alpha = 255
        canvas.drawPath(diamondPath(cx, y, 9f), paint)
        canvas.drawCircle(cx - 30f, y, 2.5f, paint)
        canvas.drawCircle(cx + 30f, y, 2.5f, paint)
    }

    private fun layoutFitted(
        text: String,
        paint: TextPaint,
        width: Int,
        maxHeight: Int,
        startSize: Float,
        minSize: Float,
        lineMult: Float,
        maxLines: Int
    ): StaticLayout {
        var size = startSize
        var layout = buildLayout(text, paint, width, size, lineMult)
        while (size > minSize && (layout.height > maxHeight || layout.lineCount > maxLines)) {
            size -= 2f
            layout = buildLayout(text, paint, width, size, lineMult)
        }
        return layout
    }

    private fun buildLayout(
        text: String,
        paint: TextPaint,
        width: Int,
        size: Float,
        lineMult: Float
    ): StaticLayout {
        paint.textSize = size
        return StaticLayout.Builder
            .obtain(text, 0, text.length, paint, width)
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setLineSpacing(0f, lineMult)
            .setIncludePad(false)
            .build()
    }

    private fun drawLayoutCentered(canvas: Canvas, layout: StaticLayout, centerX: Float, topY: Float) {
        canvas.save()
        canvas.translate(centerX - layout.width / 2f, topY)
        layout.draw(canvas)
        canvas.restore()
    }

    // ───────────────────────────── 도형 헬퍼 ─────────────────────────────

    private fun starPath(cx: Float, cy: Float, outerR: Float, innerR: Float): Path {
        val path = Path()
        for (i in 0 until 10) {
            val r = if (i % 2 == 0) outerR else innerR
            val a = Math.toRadians(-90.0 + i * 36.0)
            val x = cx + cos(a).toFloat() * r
            val y = cy + sin(a).toFloat() * r
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        return path
    }

    private fun sparklePath(cx: Float, cy: Float, r: Float): Path {
        val path = Path()
        val inner = r * 0.26f
        for (i in 0 until 8) {
            val rr = if (i % 2 == 0) r else inner
            val a = Math.toRadians(-90.0 + i * 45.0)
            val x = cx + cos(a).toFloat() * rr
            val y = cy + sin(a).toFloat() * rr
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        return path
    }

    private fun diamondPath(cx: Float, cy: Float, r: Float): Path {
        val path = Path()
        path.moveTo(cx, cy - r)
        path.lineTo(cx + r, cy)
        path.lineTo(cx, cy + r)
        path.lineTo(cx - r, cy)
        path.close()
        return path
    }

    /** 눈송이 한 송이는 하나의 Path 로 그려서 겹치는 부분이 두 번 합성되지 않게 합니다(균일한 투명도). */
    private fun drawSnowflake(
        canvas: Canvas,
        paint: Paint,
        cx: Float,
        cy: Float,
        arm: Float,
        rotationDeg: Float
    ) {
        val path = Path()
        for (i in 0 until 6) {
            val angle = Math.toRadians((rotationDeg + i * 60f).toDouble())
            val dx = cos(angle).toFloat()
            val dy = sin(angle).toFloat()
            path.moveTo(cx, cy)
            path.lineTo(cx + dx * arm, cy + dy * arm)
            val bx = cx + dx * arm * 0.62f
            val by = cy + dy * arm * 0.62f
            for (sign in intArrayOf(-1, 1)) {
                val branch = angle + sign * 0.64
                path.moveTo(bx, by)
                path.lineTo(
                    bx + cos(branch).toFloat() * arm * 0.32f,
                    by + sin(branch).toFloat() * arm * 0.32f
                )
            }
        }
        canvas.drawPath(path, paint)
    }

    /** 32비트 선형 합동 난수 — 같은 씨앗이면 눈송이·보케 위치가 항상 같습니다(미리보기와 동일). */
    private class Lcg(seed: Long) {
        private var state: Int = (seed and 0x7FFFFFFFL).toInt()
        fun next(): Float {
            state = ((state.toLong() * 1103515245L + 12345L) and 0x7FFFFFFFL).toInt()
            return ((state shr 8) and 0xFFFFFF) / 16777216f
        }
    }

    private class Palette(
        val title: Int,
        val body: Int,
        val sender: Int,
        val footer: Int,
        val divider: Int
    )

    private fun paletteOf(theme: GreetingTheme): Palette = when (theme) {
        GreetingTheme.CHRISTMAS -> Palette(
            title = 0xFFF7E4B8.toInt(),
            body = 0xFFF2E8DA.toInt(),
            sender = 0xFFEBCB85.toInt(),
            footer = 0xFFD9BE8C.toInt(),
            divider = 0xFFE9C97E.toInt()
        )
        GreetingTheme.NEW_YEAR -> Palette(
            title = 0xFFF9EBC8.toInt(),
            body = 0xFFE9E5DD.toInt(),
            sender = 0xFFF1D9A3.toInt(),
            footer = 0xFFC9D1E0.toInt(),
            divider = 0xFFF1D9A3.toInt()
        )
        GreetingTheme.LUNAR_NEW_YEAR -> Palette(
            title = 0xFF3A2A22.toInt(),
            body = 0xFF54423A.toInt(),
            sender = 0xFFC4473A.toInt(),
            footer = 0xFF8C7A66.toInt(),
            divider = 0xFFC4473A.toInt()
        )
        GreetingTheme.CELEBRATION -> Palette(
            title = 0xFF4A2A22.toInt(),
            body = 0xFF5B3B31.toInt(),
            sender = 0xFFB45E40.toInt(),
            footer = 0xFF8E6C58.toInt(),
            divider = 0xFFC9704F.toInt()
        )
    }
}
