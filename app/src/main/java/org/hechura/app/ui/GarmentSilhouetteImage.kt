package org.hechura.app.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import org.hechura.app.R
import org.hechura.app.domain.GarmentSilhouette
import org.hechura.app.domain.garmentSilhouette
import org.hechura.app.ui.theme.HechuraColors

@Composable
fun GarmentSilhouetteImage(
    garmentType: String?,
    label: String,
    modifier: Modifier = Modifier,
) {
    val kind = garmentSilhouette(garmentType, label)
    Image(
        painter = painterResource(kind.drawable),
        contentDescription = stringResource(R.string.silhouette_content),
        colorFilter = ColorFilter.tint(HechuraColors.TextPrimary),
        modifier = modifier.size(width = 36.dp, height = 48.dp),
    )
}

private val GarmentSilhouette.drawable: Int
    get() = when (this) {
        GarmentSilhouette.STRAIGHT_PANTS -> R.drawable.ic_sil_straight_pants
        GarmentSilhouette.CHINO -> R.drawable.ic_sil_chino
        GarmentSilhouette.DRESS_PANTS -> R.drawable.ic_sil_dress_pants
        GarmentSilhouette.CARGO -> R.drawable.ic_sil_cargo
        GarmentSilhouette.JEANS -> R.drawable.ic_sil_jeans
        GarmentSilhouette.BOMBER -> R.drawable.ic_sil_bomber
        GarmentSilhouette.TRUCKER -> R.drawable.ic_sil_trucker
        GarmentSilhouette.BLAZER -> R.drawable.ic_sil_blazer
        GarmentSilhouette.OVERSHIRT -> R.drawable.ic_sil_overshirt
        GarmentSilhouette.POLO -> R.drawable.ic_sil_polo
        GarmentSilhouette.OXFORD -> R.drawable.ic_sil_oxford
        GarmentSilhouette.TEE -> R.drawable.ic_sil_tee
        GarmentSilhouette.GENERIC -> R.drawable.ic_sil_generic
    }
