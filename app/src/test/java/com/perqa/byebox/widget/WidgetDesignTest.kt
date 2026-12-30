package com.perqa.byebox.widget

import android.app.Application
import android.content.Context
import android.content.res.Configuration
import android.graphics.*
import android.view.View
import android.widget.FrameLayout
import com.perqa.byebox.widget.WidgetKind.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Visual studies with fixed sample names and durations. No access to the user's profiles. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30, 35], application = Application::class, qualifiers = "ru-w412dp-h892dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WidgetDesignTest {
    @Test fun lightAndDark() {
        for (dark in listOf(false, true)) {
            val app = RuntimeEnvironment.getApplication()
            val config = Configuration(app.resources.configuration).apply {
                uiMode = if (dark) Configuration.UI_MODE_NIGHT_YES else Configuration.UI_MODE_NIGHT_NO
            }
            val ctx = app.createConfigurationContext(config)
            for (active in listOf(true, false)) Board(ctx, dark, active).render()
        }
    }

    private class Board(val ctx: Context, val dark: Boolean, val active: Boolean) {
        val scale = ctx.resources.displayMetrics.density
        val image = Bitmap.createBitmap((412*scale).toInt(), (836*scale).toInt(), Bitmap.Config.ARGB_8888)
        val canvas = Canvas(image).apply { scale(scale,scale) }
        val pen = Paint(Paint.ANTI_ALIAS_FLAG)
        fun rgb(day: String, night: String) = Color.parseColor(if (dark) night else day)
        fun rect(x: Int, y: Int, w: Int, h: Int, radius: Int, fill: Int) {
            pen.style = Paint.Style.FILL
            pen.color = fill
            canvas.drawRoundRect(x.toFloat(), y.toFloat(),(x+w).toFloat(),(y+h).toFloat(),
                radius.toFloat(),radius.toFloat(),pen)
        }
        fun type(text: String,x: Int, baseline: Int,size: Int,fill: Int,weight: Int=500,tracking: Float=-.02f) {
            pen.color=fill
            pen.style=Paint.Style.FILL
            pen.typeface=Typeface.create(Typeface.DEFAULT, weight, false)
            pen.textSize=size.toFloat()
            pen.letterSpacing=tracking
            canvas.drawText(text,x.toFloat(),baseline.toFloat(),pen)
        }
        fun caption(letter: String, label: String, y: Int, size: String) {
            val fg=rgb("#272342","#F6F0FF")
            val bg=rgb("#F7F2FF","#29253A")
            rect(24,y,23,23,8,fg)
            type(letter,30,y+17,14,bg,750)
            type(label,56,y+17,16,fg,650)
            pen.textAlign=Paint.Align.RIGHT
            type(size,386,y+16,13,fg,500)
            pen.textAlign=Paint.Align.LEFT
        }
        fun widget(kind: WidgetKind, x: Int, y: Int, width: Int, height: Int, wide: Boolean = false) {
            val remote = widgetViews(ctx, kind, previewState(ctx, active), wide, preview = true)
            val root = remote.apply(ctx, FrameLayout(ctx))
            fun exact(dp: Int) = View.MeasureSpec.makeMeasureSpec((dp * scale).toInt(), View.MeasureSpec.EXACTLY)
            root.measure(exact(width), exact(height))
            root.layout(0, 0, root.measuredWidth, root.measuredHeight)
            check(root.width > 0 && root.height > 0)
            canvas.save()
            canvas.translate(x.toFloat(), y.toFloat())
            canvas.scale(1 / scale, 1 / scale)
            root.draw(canvas)
            canvas.restore()
        }
        fun render() {
            pen.shader=LinearGradient(0f,0f,320f,836f,
                intArrayOf(rgb("#DED8F6","#1C1833"),rgb("#CAC2EC","#3A2C63"),rgb("#B8DCD8","#173C40")),
                null,Shader.TileMode.CLAMP)
            canvas.drawPaint(pen)
            pen.shader=null
            pen.color=rgb("#35FFFFFF","#16000000")
            canvas.drawCircle(449f,246f,265f,pen)
            pen.color=rgb("#229E86EF","#223F3275")
            canvas.drawCircle(20f,770f,290f,pen)
            caption("A","Пульт",22,"4 × 2")
            widget(PANEL, 24, 55, 364, 168)
            caption("B","Две плитки",247,"2 × 2")
            widget(VPN_CARD, 24, 280, 177, 168)
            widget(TG_CARD, 211, 280, 177, 168)
            caption("C","Острова",472,"4 × 1  и  2 × 1")
            widget(VPN_ISLAND, 24, 505, 364, 82)
            widget(TG_ISLAND, 24, 597, 178, 68)
            widget(PROFILE, 210, 597, 178, 68)
            caption("D","Мини",689,"1 × 1  и  2 × 1")
            widget(VPN_MINI, 24, 725, 74, 74)
            widget(TG_MINI, 115, 725, 74, 74)
            widget(TG_MINI, 206, 729, 182, 66, wide = true)
            val name=(if (dark) "dark" else "light") + (if (active) "" else "-off")
            val palette = if (android.os.Build.VERSION.SDK_INT >= 31) "" else "legacy-"
            val file=File("build/design/widgets-$palette$name.png")
            file.parentFile?.mkdirs()
            file.outputStream().use { image.compress(Bitmap.CompressFormat.PNG,100,it) }
        }
    }
}
