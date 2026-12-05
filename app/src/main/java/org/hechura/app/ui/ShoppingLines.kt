package org.hechura.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.hechura.app.R
import org.hechura.app.domain.MerchantLink
import org.hechura.app.domain.garmentOptions
import org.hechura.app.domain.mxnAmount
import org.hechura.app.model.ProductDto
import org.hechura.app.model.ShoppingItemDto
import org.hechura.app.model.StoreDto
import org.hechura.app.model.garmentPlace
import org.hechura.app.model.storeAddress
import org.hechura.app.ui.theme.HechuraColors

/**
 * One garment of the recommendation, plus the other listings already searched
 * for it. Opening them does not generate another look.
 */
@Composable
fun ShoppingItemLine(
    item: ShoppingItemDto,
    modifier: Modifier = Modifier,
    startOpen: Boolean = false,
    stores: List<StoreDto> = emptyList(),
    onMerchantLink: (productId: String?, link: MerchantLink) -> Unit = { _, _ -> },
) {
    val options = garmentOptions(item.products)
    var open by rememberSaveable(item.slot, item.description) { mutableStateOf(startOpen) }
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        GarmentSilhouetteImage(
            garmentType = item.garmentType,
            label = item.displayDescription,
            modifier = Modifier.padding(end = 8.dp),
        )
        Column(Modifier.weight(1f), verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)) {
            if (options.chosen == null) {
                Text(item.displayDescription, color = HechuraColors.TextPrimary, fontSize = 14.sp)
                Text(stringResource(R.string.shopping_no_product), color = HechuraColors.TextTertiary, fontSize = 12.sp)
            } else {
                ListingCard(options.chosen, item.displayDescription, stores, onMerchantLink)
            }
            if (options.others.isNotEmpty()) {
                Text(
                    stringResource(
                        if (open) R.string.alternatives_hide else R.string.alternatives_show,
                        options.others.size,
                    ),
                    color = HechuraColors.Accent,
                    fontSize = 13.sp,
                    modifier = Modifier.clickable { open = !open },
                )
                if (open) {
                    options.others.forEach { other ->
                        ListingCard(other, item.displayDescription, stores, onMerchantLink)
                    }
                }
            }
        }
    }
}

@Composable
private fun ListingCard(
    product: ProductDto,
    description: String,
    stores: List<StoreDto>,
    onMerchantLink: (productId: String?, link: MerchantLink) -> Unit,
) {
    val address = storeAddress(stores, product.nearbyStore?.placeId, product.store)
    GarmentCard(
        title = product.title.ifBlank { description },
        store = product.store,
        priceLabel = if (product.price > 0) "$${mxnAmount(product.price)} ${product.currency}" else null,
        imageUrl = product.imageUrl,
        link = product.link,
        zone = product.nearbyStore?.name?.takeUnless { it == product.store },
        place = garmentPlace(product.store, address, product.nearbyStore?.name),
        productId = product.id,
        onMerchantLink = onMerchantLink,
        detail = description.takeIf { it.isNotBlank() && !it.equals(product.title, ignoreCase = true) },
    )
}
