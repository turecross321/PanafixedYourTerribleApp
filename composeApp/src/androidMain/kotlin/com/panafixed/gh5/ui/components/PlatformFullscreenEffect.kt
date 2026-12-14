package com.panafixed.gh5.ui.components

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import androidx.compose.runtime.Composable
import androidx.compose.ui.window.DialogProperties
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Composable
actual fun PlatformFullscreenEffect(enabled: Boolean) {
    val context = LocalContext.current
    val activity = context.findActivity()

    val dialogWindow = (LocalView.current.parent as? DialogWindowProvider)?.window
    DisposableEffect(activity, dialogWindow, enabled) {
        if (activity == null) {
            return@DisposableEffect onDispose {}
        }

        val window = dialogWindow ?: activity.window
        val insetsController = WindowCompat.getInsetsController(window, window.decorView)
        val previousOrientation = activity.requestedOrientation

        if (enabled) {
            activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR
            insetsController.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            insetsController.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            insetsController.show(WindowInsetsCompat.Type.systemBars())
        }

        onDispose {
            if (enabled) {
                activity.requestedOrientation =
                    if (previousOrientation == ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR) {
                        ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                    } else {
                        previousOrientation
                    }
                insetsController.show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }
}


internal actual fun fullscreenDialogProperties() = DialogProperties(
    usePlatformDefaultWidth = false,
    decorFitsSystemWindows = false
)
