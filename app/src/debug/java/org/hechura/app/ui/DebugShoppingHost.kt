package org.hechura.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.hechura.app.HechuraApplication
import org.hechura.app.R
import org.hechura.app.domain.AnalyticsEventName
import org.hechura.app.domain.MerchantLink
import org.hechura.app.domain.merchantLinkProps
import org.hechura.app.ui.theme.HechuraColors
import org.hechura.app.ui.theme.SectionLabel
import org.hechura.app.ui.theme.TexturedBackground

/**
 * Debug-only way to reach the shopping cards without a stylist session.
 * Store names on the cards without a link are sample data. Each button opens
 * the URL below, unchanged: a Liverpool product page, and a Google Shopping search.
 */
private const val DIRECT_PRODUCT_URL =
    "https://www.liverpool.com.mx/tienda/pdp/camisa-casual-de-lino-manga-corta-para-hombre/1192901471"
private const val GOOGLE_PRODUCT_URL =
    "https://www.google.com/search?tbm=shop&q=pantalon+de+lino"

@Composable
fun BoxScope.DebugShoppingHost() {
    var open by remember { mutableStateOf(false) }
    var shopping by remember { mutableStateOf(false) }
    if (shopping) {
        DebugShoppingScreen(onClose = { shopping = false })
    } else if (open) {
        androidx.compose.ui.window.Dialog(onDismissRequest = { open = false }) {
            Column(Modifier.background(HechuraColors.Bg).padding(16.dp)) {
                DebugSentryHost()
                org.hechura.app.ui.theme.SecondaryButton(stringResource(R.string.shopping_debug_open), onClick = { open = false; shopping = true })
            }
        }
    } else {
        androidx.compose.material3.IconButton(onClick = { open = true }, modifier = Modifier.align(Alignment.CenterEnd)) {
            Icon(androidx.compose.material.icons.Icons.Filled.Build, contentDescription = "Depuración", tint = HechuraColors.Brass)
        }
    }
}

@Composable
private fun DebugShoppingScreen(onClose: () -> Unit) {
    val context = LocalContext.current
    val onMerchantLink = remember(context) {
        { productId: String?, link: MerchantLink ->
            val app = context.applicationContext as HechuraApplication
            app.graph.analytics.track(
                name = AnalyticsEventName.MERCHANT_LINK_OPENED,
                props = merchantLinkProps(productId, link.kind),
            )
        }
    }
    TexturedBackground {
        Column(Modifier.fillMaxSize()) {
            Row(
                Modifier.fillMaxWidth().padding(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onClose) {
                    Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.preview_close), tint = HechuraColors.TextPrimary)
                }
                Text(
                    stringResource(R.string.shopping_debug_title),
                    color = HechuraColors.TextPrimary,
                    fontFamily = FontFamily.Serif,
                    fontSize = 22.sp,
                )
            }
            Column(
                Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(stringResource(R.string.shopping_debug_note), color = HechuraColors.TextSecondary, fontSize = 13.sp)
                SectionLabel(stringResource(R.string.shopping_debug_look))
                GarmentCard(
                    title = "Camisa de lino manga corta",
                    store = "Liverpool",
                    priceLabel = "$740 MXN",
                    imageUrl = null,
                    link = DIRECT_PRODUCT_URL,
                    place = null,
                    productId = "debug-camisa",
                    onMerchantLink = onMerchantLink,
                    detail = "Camisa beige, corte recto",
                )
                GarmentCard(
                    title = "Pantalón de vestir",
                    store = "Sears",
                    priceLabel = "$899 MXN",
                    imageUrl = null,
                    link = null,
                    place = "Av. Juárez 83, Centro Histórico, Ciudad de México",
                    productId = "debug-pantalon",
                    onMerchantLink = onMerchantLink,
                )
                GarmentCard(
                    title = "Cinturón",
                    store = null,
                    priceLabel = null,
                    imageUrl = null,
                    link = null,
                    place = null,
                    productId = null,
                    onMerchantLink = onMerchantLink,
                    unavailableNote = stringResource(R.string.looks_piece_no_product),
                )
                SectionLabel(stringResource(R.string.shopping_debug_card))
                GarmentCard(
                    title = "Pantalón de lino",
                    store = "Liverpool",
                    priceLabel = "$1,200 MXN",
                    imageUrl = null,
                    link = GOOGLE_PRODUCT_URL,
                    place = null,
                    productId = "debug-google",
                    onMerchantLink = onMerchantLink,
                    detail = "Esta muestra abre una búsqueda de Google Shopping",
                    distanceLabel = "450 m",
                )
            }
        }
    }
}
