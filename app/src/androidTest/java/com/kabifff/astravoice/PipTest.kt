package com.kabifff.astravoice

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.kabifff.astravoice.features.PipMood
import com.kabifff.astravoice.ui.PipPicture
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class PipTest {
    @get:Rule val compose = createComposeRule()

    /** Every mood draws and describes itself to screen readers. */
    @Test fun drawsEveryMood() {
        compose.setContent {
            Column(Modifier.testTag("moods").background(Color(0xFF100D24)).padding(top = 60.dp)) {
                PipMood.entries.chunked(3).forEach { row -> Row { row.forEach { PipPicture(it, still = true, Modifier.padding(8.dp).size(104.dp)) } } }
            }
        }
        PipMood.entries.forEach { compose.onNodeWithContentDescription(it.description).assertExists() }
        val image = compose.onNodeWithTag("moods").captureToImage().asAndroidBitmap()
        val colors = buildSet { for (x in 0 until image.width step 7) for (y in 0 until image.height step 7) add(image.getPixel(x, y)) }
        assertTrue("nothing was drawn", colors.size > 3)
        val folder = InstrumentationRegistry.getArguments().getString("additionalTestOutputDir") ?: return
        File(folder).mkdirs()
        File(folder, "pip-moods.png").outputStream().use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
