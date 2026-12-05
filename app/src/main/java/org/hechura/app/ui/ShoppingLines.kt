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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.hechura.app.R
import org.hechura.app.domain.garmentOptions
import org.hechura.app.domain.mxnAmount
import org.hechura.app.model.ProductDto
import org.hechura.app.model.ShoppingItemDto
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
) {
    val options = garmentOptions(item.products)
    var open by rememberSaveable(item.slot, item.description) { mutableStateOf(startOpen) }
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        GarmentSilhouetteImage(
            garmentType = item.garmentType,
            label = item.displayDescription,
            modifier = Modifier.padding(end = 8.dp),
        )
        Column(Modifier.weight(1f)) {
        Text(item.displayDescription, color = HechuraColors.TextPrimary, fontSize = 14.sp)
        options.chosen?.let { chosen ->
            Text(
                productLine(chosen),
                color = HechuraColors.TextSecondary,
                fontFamily = FontFamily.Monospace,
                fontSize = 12.sp,
            )
        }
        if (options.others.isNotEmpty()) {
            Text(
                stringResource(
                    if (open) R.string.alternatives_hide else R.string.alternatives_show,
                    options.others.size,
                ),
                color = HechuraColors.Accent,
                fontSize = 13.sp,
                modifier = Modifier
                    .padding(top = 4.dp)
                    .clickable { open = !open },
            )
            if (open) {
                options.others.forEach { other ->
                    Text(
                        productLine(other),
                        color = HechuraColors.TextSecondary,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(top = 4.dp, start = 8.dp),
                    )
                }
            }
        }
        }
    }
}

private fun productLine(product: ProductDto): String {
    val store = product.store.takeIf { it.isNotBlank() }
    val price = "$${mxnAmount(product.price)} ${product.currency}"
    return listOfNotNull(product.title, store, price).joinToString(" · ")
}
