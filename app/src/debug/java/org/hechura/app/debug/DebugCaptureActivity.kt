package org.hechura.app.debug

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.io.File
import org.hechura.app.model.LookItem
import org.hechura.app.ui.CameraScreen
import org.hechura.app.ui.LooksPager
import org.hechura.app.ui.PhotoPreviewScreen
import org.hechura.app.ui.decodeCaptureJpeg
import org.hechura.app.ui.theme.HechuraColors
import org.hechura.app.ui.theme.HechuraTheme

/**
 * Opens the real capture UI on a debug build.
 *
 * `adb shell am start -n org.hechura.app/.debug.DebugCaptureActivity --es screen camera`
 *
 * `screen` is `camera`, `preview` (EXIF applied), `looks`, `before` (raw JPEG,
 * cropped the way the looks used to crop), or `before-preview`.
 */
class DebugCaptureActivity : ComponentActivity() {
    private val screen = mutableStateOf("preview")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val obsidian = Color.parseColor("#171412")
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(obsidian),
            navigationBarStyle = SystemBarStyle.dark(obsidian),
        )
        screen.value = intent.getStringExtra("screen") ?: "preview"
        val file = fixtureFile()
        setContent {
            val current by screen
            HechuraTheme {
                when (current) {
                    "camera" -> {
                        var shot by remember { mutableStateOf<Bitmap?>(null) }
                        val bitmap = shot
                        if (bitmap == null) {
                            CameraScreen(
                                onCapture = { shot = it },
                                onSaved = {},
                                showSaved = false,
                                onHelp = {},
                            )
                        } else {
                            PhotoPreviewScreen(
                                photo = bitmap,
                                uploading = false,
                                error = null,
                                hasUpload = false,
                                onRetake = { shot = null },
                                onUse = {},
                            )
                        }
                    }
                    "looks" -> LooksPager(
                        looks = listOf<LookItem?>(null),
                        originalUrl = "",
                        photo = decodeCaptureJpeg(file),
                        isSaved = { false },
                        onSave = { false },
                        onClose = { finish() },
                    )
                    "before" -> RawCrop(BitmapFactory.decodeFile(file.absolutePath))
                    "before-preview" -> {
                        val raw = BitmapFactory.decodeFile(file.absolutePath)
                        if (raw == null) {
                            Box(Modifier.fillMaxSize().background(HechuraColors.Bg))
                        } else {
                            PhotoPreviewScreen(raw, uploading = false, error = null, hasUpload = false, onRetake = {}, onUse = {})
                        }
                    }
                    else -> {
                        val upright = decodeCaptureJpeg(file)
                        if (upright == null) {
                            Box(Modifier.fillMaxSize().background(HechuraColors.Bg))
                        } else {
                            PhotoPreviewScreen(upright, uploading = false, error = null, hasUpload = false, onRetake = {}, onUse = {})
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        screen.value = intent.getStringExtra("screen") ?: screen.value
    }

    private fun fixtureFile(): File {
        val file = File(cacheDir, "sideways-body.jpg")
        assets.open("sideways_body.jpg").use { input ->
            file.outputStream().use { input.copyTo(it) }
        }
        return file
    }
}

@Composable
private fun RawCrop(bitmap: Bitmap?) {
    Box(Modifier.fillMaxSize().background(HechuraColors.Bg), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                Modifier
                    .width(300.dp)
                    .height(460.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(HechuraColors.Surface),
            ) {
                if (bitmap != null) {
                    Image(
                        bitmap.asImageBitmap(),
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                    )
                }
            }
            Text(
                "antes",
                color = HechuraColors.TextTertiary,
                fontFamily = FontFamily.Monospace,
                fontSize = 12.sp,
                modifier = Modifier.padding(top = 12.dp),
            )
        }
    }
}
