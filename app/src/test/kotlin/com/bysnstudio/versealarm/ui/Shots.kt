package com.bysnstudio.versealarm.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.activity.ComponentActivity
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import java.io.File

/** Renders a screen to app/build/screenshots, to look at by hand. */
fun AndroidComposeTestRule<*, ComponentActivity>.show(dark: Boolean = false, content: @Composable () -> Unit) =
    setContent { VerseAlarmTheme(dark) { Surface { content() } } }

fun AndroidComposeTestRule<*, ComponentActivity>.shot(name: String) {
    waitForIdle()
    val root = activity.window.decorView.findViewById<View>(android.R.id.content)
    val image = Bitmap.createBitmap(root.width, root.height, Bitmap.Config.ARGB_8888)
    runOnIdle { root.draw(Canvas(image)) }
    val file = File(System.getProperty("screenshotDir")!!, "$name.png").apply { parentFile!!.mkdirs() }
    file.outputStream().use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }
}
