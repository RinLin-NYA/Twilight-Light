package moe.asahinahotaru.twilight.light

import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application

fun main() = application {
    Window(
        onCloseRequest = ::exitApplication,
        title = "Twilight-Light",
    ) {
        App()
    }
}
