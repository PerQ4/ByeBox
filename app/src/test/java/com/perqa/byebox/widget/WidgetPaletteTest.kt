package com.perqa.byebox.widget

import android.app.Application
import android.content.res.Configuration
import android.os.Build
import android.widget.FrameLayout
import android.widget.TextView
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.ColorUtils
import com.perqa.byebox.R
import com.perqa.byebox.theme.systemColorScheme
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [30, 33, 35])
class WidgetPaletteTest {
    @Test fun remoteViewsUseComposeSystemColorsInBothModes() {
        val app = RuntimeEnvironment.getApplication()
        val differences = mutableListOf<String>()
        for (dark in listOf(false, true)) {
            val ctx = app.createConfigurationContext(Configuration(app.resources.configuration).apply {
                uiMode = if (dark) Configuration.UI_MODE_NIGHT_YES else Configuration.UI_MODE_NIGHT_NO
            })
            val scheme = systemColorScheme(ctx, dark)
            val colors = mapOf(
                R.color.widget_primary to scheme.primary,
                R.color.widget_on_primary to scheme.onPrimary,
                R.color.widget_primary_container to scheme.primaryContainer,
                R.color.widget_on_primary_container to scheme.onPrimaryContainer,
                R.color.widget_secondary to scheme.secondary,
                R.color.widget_on_secondary to scheme.onSecondary,
                R.color.widget_secondary_container to scheme.secondaryContainer,
                R.color.widget_on_secondary_container to scheme.onSecondaryContainer,
                R.color.widget_on_surface to scheme.onSurface,
                R.color.widget_on_surface_variant to scheme.onSurfaceVariant,
                R.color.widget_surface_container to scheme.surfaceContainer,
                R.color.widget_surface_container_highest to scheme.surfaceContainerHighest
            )
            for ((id, expected) in colors) {
                val actual = ctx.getColor(id)
                // Android 12–13 provide stepped tones instead of the interpolated Compose surfaces.
                val stepped = Build.VERSION.SDK_INT in 31..33 &&
                    (id == R.color.widget_surface_container || id == R.color.widget_surface_container_highest)
                if (stepped) {
                    check(ColorUtils.calculateContrast(actual, expected.toArgb()) < 1.15)
                } else if (actual != expected.toArgb()) {
                    differences += "dark=$dark ${ctx.resources.getResourceEntryName(id)} " +
                        "%08X expected %08X".format(actual, expected.toArgb())
                }
            }
        }
        check(differences.isEmpty()) { differences.joinToString("\n") }
    }

    @Test fun textAndIconsContrastWithTheirContainers() {
        val app = RuntimeEnvironment.getApplication()
        val pairs = listOf(
            R.color.widget_primary to R.color.widget_on_primary,
            R.color.widget_primary_container to R.color.widget_on_primary_container,
            R.color.widget_secondary to R.color.widget_on_secondary,
            R.color.widget_secondary_container to R.color.widget_on_secondary_container,
            R.color.widget_surface_container to R.color.widget_on_surface,
            R.color.widget_surface_container to R.color.widget_on_surface_variant,
            R.color.widget_surface_container to R.color.widget_primary,
            R.color.widget_surface_container_highest to R.color.widget_on_surface_variant
        )
        for (dark in listOf(false, true)) {
            val ctx = app.createConfigurationContext(Configuration(app.resources.configuration).apply {
                uiMode = if (dark) Configuration.UI_MODE_NIGHT_YES else Configuration.UI_MODE_NIGHT_NO
            })
            for ((bg, fg) in pairs) {
                val ratio = ColorUtils.calculateContrast(ctx.getColor(fg), ctx.getColor(bg))
                check(ratio >= 4.5) { "dark=$dark ${ctx.resources.getResourceEntryName(fg)} contrast $ratio" }
            }
        }
    }

    @Test fun cardTitleStatusAndClockRecolorTogetherOnReuse() {
        val app = RuntimeEnvironment.getApplication()
        for (kind in listOf(WidgetKind.VPN_CARD, WidgetKind.TG_CARD)) {
            val root = widgetViews(app, kind, previewState(app, false)).apply(app, FrameLayout(app))
            for (active in listOf(true, false, true)) {
                widgetViews(app, kind, previewState(app, active)).reapply(app, root)
                val color = when {
                    !active -> R.color.widget_on_surface
                    kind.telegram -> R.color.widget_on_secondary_container
                    else -> R.color.widget_on_primary_container
                }
                for (id in listOf(R.id.widget_label, R.id.widget_headline, R.id.widget_clock)) {
                    check(root.findViewById<TextView>(id).currentTextColor == app.getColor(color))
                }
            }
        }
    }
}
