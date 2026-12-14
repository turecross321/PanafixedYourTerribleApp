package com.panafixed.gh5

import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import java.io.File

fun main() {
    Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
        System.err.println("Uncaught exception on thread ${thread.name}:")
        throwable.printStackTrace()
        runCatching {
            File("panafixed-crash.log").writeText(
                "Thread: ${thread.name}\n${throwable.stackTraceToString()}"
            )
        }
    }

    application {
        Window(
            onCloseRequest = ::exitApplication,
            title = "PanaFixed · Lumix GH5",
            state = rememberWindowState(width = 1100.dp, height = 760.dp)
        ) {
            PanaFixedApp()
        }
    }
}
