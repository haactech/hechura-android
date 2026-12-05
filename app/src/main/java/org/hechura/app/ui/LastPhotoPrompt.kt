package org.hechura.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.hechura.app.R
import org.hechura.app.domain.LAST_PHOTO_RETENTION_DAYS
import org.hechura.app.ui.theme.HechuraColors
import org.hechura.app.ui.theme.SecondaryButton

/**
 * Sits above the shutter and the front-camera switch, so the tilt guide,
 * the lens button, and the shutter stay usable.
 */
@Composable
fun LastPhotoPrompt(onUse: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier
            .navigationBarsPadding()
            .padding(start = 92.dp, end = 20.dp, bottom = 156.dp)
            .background(HechuraColors.Bg.copy(alpha = 0.86f), RoundedCornerShape(8.dp))
            .padding(12.dp),
    ) {
        Text(
            stringResource(R.string.last_photo_privacy, LAST_PHOTO_RETENTION_DAYS),
            color = HechuraColors.TextPrimary,
            fontSize = 12.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp),
        )
        SecondaryButton(
            text = stringResource(R.string.last_photo_use),
            onClick = onUse,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
