package org.hechura.app.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import org.hechura.app.R
import org.hechura.app.domain.MerchantLink
import org.hechura.app.domain.merchantLink
import org.hechura.app.ui.theme.HechuraColors
import org.hechura.app.ui.theme.PrimaryButton
import org.hechura.app.ui.theme.SurfaceCard

/**
 * One garment: which store it is, and either "Ver en tienda" or where to find it
 * when the product has no page. The button and the row both open the real URL.
 */
@Composable
fun GarmentCard(
    title: String,
    store: String?,
    priceLabel: String?,
    imageUrl: String?,
    link: String?,
    place: String?,
    productId: String?,
    onMerchantLink: (productId: String?, link: MerchantLink) -> Unit,
    modifier: Modifier = Modifier,
    detail: String? = null,
    distanceLabel: String? = null,
    unavailableNote: String? = null,
    zone: String? = null,
) {
    val context = LocalContext.current
    val merchant = merchantLink(link)
    val shop = store?.trim().orEmpty()
    val where = place?.trim()?.takeIf { it.isNotEmpty() && !it.equals(shop, ignoreCase = true) }
    var showAddress by androidx.compose.runtime.remember(where) { androidx.compose.runtime.mutableStateOf(false) }
    val openStore = stringResource(R.string.shopping_view_in_store)
    val open = {
        val page = merchant
        if (page != null) {
            onMerchantLink(productId, page)
            openMerchantUrl(context, page.url)
        }
    }
    SurfaceCard(modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (merchant != null) {
                            Modifier.clickable(onClickLabel = openStore, onClick = open)
                        } else {
                            Modifier
                        },
                    ),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AsyncImage(
                    model = imageUrl,
                    contentDescription = title,
                    modifier = Modifier
                        .size(64.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(HechuraColors.SurfaceRaised),
                    contentScale = ContentScale.Crop,
                )
                Column(Modifier.padding(start = 12.dp).weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(title, maxLines = 2, overflow = TextOverflow.Ellipsis, color = HechuraColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    if (!detail.isNullOrBlank() && !detail.equals(title, ignoreCase = true)) {
                        Text(detail, color = HechuraColors.TextSecondary, fontSize = 12.sp, maxLines = 2)
                    }
                    if (!priceLabel.isNullOrBlank()) {
                        Text(
                            priceLabel,
                            color = HechuraColors.TextPrimary,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp,
                        )
                    }
                    if (merchant != null && shop.isNotEmpty()) {
                        Text(
                            shop, maxLines = 2, overflow = TextOverflow.Ellipsis,
                            color = HechuraColors.TextSecondary,
                            fontSize = 13.sp,
                        )
                    }
                    if (!distanceLabel.isNullOrBlank()) {
                        Text(
                            distanceLabel,
                            color = HechuraColors.Accent,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.sp,
                        )
                    }
                }
            }
            if (where != null) {
                androidx.compose.material3.TextButton(onClick = { showAddress = !showAddress }) {
                    Text(if (showAddress) where else zone ?: stringResource(R.string.shop_address), color = HechuraColors.Accent)
                }
            }
            if (merchant != null) {
                PrimaryButton(text = openStore, onClick = open)
            } else {
                val fallback = when {

                    shop.isNotEmpty() -> stringResource(R.string.shopping_available_store, shop)
                    where != null -> null
                    else -> unavailableNote
                }
                if (!fallback.isNullOrBlank()) {
                    Text(fallback, color = HechuraColors.TextSecondary, fontSize = 13.sp)
                }
            }
        }
    }
}
