package com.gramm.app.core.icon

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.gramm.app.R

enum class AppIconVariant(
    val aliasClassName: String,
    @StringRes val titleRes: Int,
    @StringRes val subtitleRes: Int,
    @StringRes val whyFitsRes: Int,
    @DrawableRes val bgDrawableRes: Int,
    @DrawableRes val fgDrawableRes: Int
) {
    GRAPHITE(
        aliasClassName = "com.gramm.app.icon.GraphiteAlias",
        titleRes = R.string.icon_graphite_name,
        subtitleRes = R.string.icon_graphite_desc,
        whyFitsRes = R.string.icon_graphite_why,
        bgDrawableRes = R.drawable.ic_icon_graphite_bg,
        fgDrawableRes = R.drawable.ic_icon_graphite_fg
    ),
    OBSIDIAN(
        aliasClassName = "com.gramm.app.icon.ObsidianAlias",
        titleRes = R.string.icon_obsidian_name,
        subtitleRes = R.string.icon_obsidian_desc,
        whyFitsRes = R.string.icon_obsidian_why,
        bgDrawableRes = R.drawable.ic_icon_obsidian_bg,
        fgDrawableRes = R.drawable.ic_icon_obsidian_fg
    ),
    MIDNIGHT(
        aliasClassName = "com.gramm.app.icon.MidnightAlias",
        titleRes = R.string.icon_midnight_name,
        subtitleRes = R.string.icon_midnight_desc,
        whyFitsRes = R.string.icon_midnight_why,
        bgDrawableRes = R.drawable.ic_icon_midnight_bg,
        fgDrawableRes = R.drawable.ic_icon_midnight_fg
    ),
    SILVER(
        aliasClassName = "com.gramm.app.icon.SilverAlias",
        titleRes = R.string.icon_silver_name,
        subtitleRes = R.string.icon_silver_desc,
        whyFitsRes = R.string.icon_silver_why,
        bgDrawableRes = R.drawable.ic_icon_silver_bg,
        fgDrawableRes = R.drawable.ic_icon_silver_fg
    ),
    MINIMAL(
        aliasClassName = "com.gramm.app.icon.MinimalAlias",
        titleRes = R.string.icon_minimal_name,
        subtitleRes = R.string.icon_minimal_desc,
        whyFitsRes = R.string.icon_minimal_why,
        bgDrawableRes = R.drawable.ic_icon_minimal_bg,
        fgDrawableRes = R.drawable.ic_icon_minimal_fg
    ),
    SIGNATURE(
        aliasClassName = "com.gramm.app.icon.SignatureAlias",
        titleRes = R.string.icon_signature_name,
        subtitleRes = R.string.icon_signature_desc,
        whyFitsRes = R.string.icon_signature_why,
        bgDrawableRes = R.drawable.ic_icon_signature_bg,
        fgDrawableRes = R.drawable.ic_icon_signature_fg
    );

    companion object {
        fun fromNameOrDefault(name: String?): AppIconVariant =
            entries.firstOrNull { it.name == name } ?: GRAPHITE

        fun fromName(name: String?): AppIconVariant = fromNameOrDefault(name)
    }
}

/**
 * Switches the real Android launcher icon using manifest <activity-alias> components.
 * Enables the selected alias first, then disables all other aliases with DONT_KILL_APP
 * so the launcher updates smoothly without crashing the active session.
 */
object AppIconManager {

    @DrawableRes
    fun backgroundDrawableRes(variant: AppIconVariant): Int = variant.bgDrawableRes

    @DrawableRes
    fun foregroundDrawableRes(variant: AppIconVariant): Int = variant.fgDrawableRes

    fun applyIcon(context: Context, selected: AppIconVariant): Boolean {
        return runCatching {
            val pm = context.packageManager
            val pkg = context.packageName
            pm.setComponentEnabledSetting(
                ComponentName(pkg, selected.aliasClassName),
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                PackageManager.DONT_KILL_APP
            )
            AppIconVariant.entries.filter { it != selected }.forEach { other ->
                pm.setComponentEnabledSetting(
                    ComponentName(pkg, other.aliasClassName),
                    PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                    PackageManager.DONT_KILL_APP
                )
            }
            true
        }.getOrDefault(false)
    }

    fun getCurrentEnabledIcon(context: Context): AppIconVariant {
        val pm = context.packageManager
        val pkg = context.packageName
        return AppIconVariant.entries.firstOrNull { variant ->
            val state = runCatching {
                pm.getComponentEnabledSetting(ComponentName(pkg, variant.aliasClassName))
            }.getOrDefault(PackageManager.COMPONENT_ENABLED_STATE_DEFAULT)
            state == PackageManager.COMPONENT_ENABLED_STATE_ENABLED ||
                (state == PackageManager.COMPONENT_ENABLED_STATE_DEFAULT && variant == AppIconVariant.GRAPHITE)
        } ?: AppIconVariant.GRAPHITE
    }
}
