package com.paceblock.app.platform

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import com.paceblock.app.diagnostics.DiagnosticCategory
import com.paceblock.app.diagnostics.DiagnosticLevel
import com.paceblock.app.diagnostics.DiagnosticsBridge
import com.paceblock.app.model.VisualTheme

/**
 * Maps PaceBlock's 4 Dune visual variants (2 worlds x Light/Dark) to their
 * corresponding `<activity-alias>` launcher icon components.
 */
enum class LauncherIconVariant(val aliasClassName: String) {
    ARRAKIS_DAY("com.paceblock.app.LauncherArrakisDay"),
    ARRAKIS_DUSK("com.paceblock.app.LauncherArrakisDusk"),
    GIEDI_DARK("com.paceblock.app.LauncherGiediDark"),
    GIEDI_LIGHT("com.paceblock.app.LauncherGiediLight");

    companion object {
        fun from(visualTheme: VisualTheme, isLight: Boolean): LauncherIconVariant = when (visualTheme) {
            VisualTheme.DESERT_HORIZON -> if (isLight) ARRAKIS_DAY else ARRAKIS_DUSK
            VisualTheme.GIEDI_PRIME -> if (isLight) GIEDI_LIGHT else GIEDI_DARK
        }
    }
}

object LauncherIconManager {
    /**
     * Switches the enabled launcher `<activity-alias>` to match the active theme without
     * killing the running process. Intended to be called in `Activity.onStop()` when not
     * rotating so theme selection stays instant and flicker-free.
     *
     * @return `true` if the launcher icon component state changed, `false` if already active or failed.
     */
    fun syncLauncherIcon(
        context: Context,
        visualTheme: VisualTheme,
        isLight: Boolean
    ): Boolean {
        val target = LauncherIconVariant.from(visualTheme, isLight)
        val pm = context.applicationContext.packageManager
        val pkg = context.packageName

        return try {
            val targetComp = ComponentName(pkg, target.aliasClassName)
            val currentState = pm.getComponentEnabledSetting(targetComp)
            val alreadyTargetEnabled = currentState == PackageManager.COMPONENT_ENABLED_STATE_ENABLED ||
                (currentState == PackageManager.COMPONENT_ENABLED_STATE_DEFAULT &&
                    target == LauncherIconVariant.ARRAKIS_DAY)

            val anyOtherEnabled = LauncherIconVariant.entries.any { variant ->
                if (variant == target) return@any false
                val state = pm.getComponentEnabledSetting(ComponentName(pkg, variant.aliasClassName))
                state == PackageManager.COMPONENT_ENABLED_STATE_ENABLED ||
                    (state == PackageManager.COMPONENT_ENABLED_STATE_DEFAULT &&
                        variant == LauncherIconVariant.ARRAKIS_DAY)
            }

            if (alreadyTargetEnabled && !anyOtherEnabled) {
                return false
            }

            // Enable target FIRST so there is never a moment with zero launcher aliases.
            pm.setComponentEnabledSetting(
                targetComp,
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                PackageManager.DONT_KILL_APP
            )
            for (variant in LauncherIconVariant.entries) {
                if (variant == target) continue
                pm.setComponentEnabledSetting(
                    ComponentName(pkg, variant.aliasClassName),
                    PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                    PackageManager.DONT_KILL_APP
                )
            }

            DiagnosticsBridge.recorder?.record(
                category = DiagnosticCategory.LIFECYCLE,
                event = "launcher_icon_sync",
                detail = "variant=${target.name}"
            )
            true
        } catch (t: Throwable) {
            DiagnosticsBridge.recorder?.record(
                category = DiagnosticCategory.LIFECYCLE,
                event = "launcher_icon_sync_error",
                detail = "${t.javaClass.simpleName}: ${t.message}",
                level = DiagnosticLevel.WARN
            )
            false
        }
    }
}
