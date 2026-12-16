package com.owake.alarm.ui.settings

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import androidx.annotation.DrawableRes
import com.owake.alarm.R
import com.owake.alarm.data.AppIconStyle

data class AppIconOption(
    val style: AppIconStyle,
    val shortName: String,
    val displayName: String,
    val isDark: Boolean,
    val aliasClassName: String,
    @DrawableRes val previewRes: Int,
)

object AppIconManager {
    val options: List<AppIconOption> = listOf(
        AppIconOption(
            style = AppIconStyle.CORAL_LIGHT,
            shortName = "Coral",
            displayName = "Dawn Coral · Light",
            isDark = false,
            aliasClassName = "com.owake.alarm.LauncherIconCoralLight",
            previewRes = R.drawable.icon_preview_coral_light,
        ),
        AppIconOption(
            style = AppIconStyle.PRISM_LIGHT,
            shortName = "Prism",
            displayName = "Mind Prism · Light",
            isDark = false,
            aliasClassName = "com.owake.alarm.LauncherIconPrismLight",
            previewRes = R.drawable.icon_preview_prism_light,
        ),
        AppIconOption(
            style = AppIconStyle.AQUA_LIGHT,
            shortName = "Aqua",
            displayName = "OSee Aqua · Light",
            isDark = false,
            aliasClassName = "com.owake.alarm.LauncherIconAquaLight",
            previewRes = R.drawable.icon_preview_aqua_light,
        ),
        AppIconOption(
            style = AppIconStyle.DUAL_LIGHT,
            shortName = "Dual",
            displayName = "Dual Glass · Light",
            isDark = false,
            aliasClassName = "com.owake.alarm.LauncherIconDualLight",
            previewRes = R.drawable.icon_preview_dual_light,
        ),
        AppIconOption(
            style = AppIconStyle.CORAL_DARK,
            shortName = "Coral",
            displayName = "Dawn Coral · Dark",
            isDark = true,
            aliasClassName = "com.owake.alarm.LauncherIconCoralDark",
            previewRes = R.drawable.icon_preview_coral_dark,
        ),
        AppIconOption(
            style = AppIconStyle.PRISM_DARK,
            shortName = "Prism",
            displayName = "Mind Prism · Dark",
            isDark = true,
            aliasClassName = "com.owake.alarm.LauncherIconPrismDark",
            previewRes = R.drawable.icon_preview_prism_dark,
        ),
        AppIconOption(
            style = AppIconStyle.AQUA_DARK,
            shortName = "Aqua",
            displayName = "OSee Aqua · Dark",
            isDark = true,
            aliasClassName = "com.owake.alarm.LauncherIconAquaDark",
            previewRes = R.drawable.icon_preview_aqua_dark,
        ),
        AppIconOption(
            style = AppIconStyle.DUAL_DARK,
            shortName = "Dual",
            displayName = "Dual Glass · Dark",
            isDark = true,
            aliasClassName = "com.owake.alarm.LauncherIconDualDark",
            previewRes = R.drawable.icon_preview_dual_dark,
        ),
    )

    fun optionFor(style: AppIconStyle): AppIconOption =
        options.firstOrNull { it.style == style } ?: options.first()

    /**
     * Switches the active launcher activity-alias cleanly: enables the target alias first
     * so there is never a moment with zero launcher entries, then disables all other aliases.
     */
    fun applyIcon(context: Context, style: AppIconStyle) {
        val pm = context.packageManager
        val pkg = context.packageName
        val target = optionFor(style)

        // Enable target first
        pm.setComponentEnabledSetting(
            ComponentName(pkg, target.aliasClassName),
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
            PackageManager.DONT_KILL_APP,
        )

        // Disable all other aliases
        for (opt in options) {
            if (opt.style != target.style) {
                pm.setComponentEnabledSetting(
                    ComponentName(pkg, opt.aliasClassName),
                    PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                    PackageManager.DONT_KILL_APP,
                )
            }
        }
    }
}
