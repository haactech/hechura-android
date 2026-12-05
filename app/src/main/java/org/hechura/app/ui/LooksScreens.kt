package org.hechura.app.ui

import android.content.Intent
import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import org.hechura.app.R
import org.hechura.app.domain.MerchantLink
import org.hechura.app.domain.mxnAmount
import org.hechura.app.domain.parseHexColor
import org.hechura.app.model.LookItem
import org.hechura.app.model.LookPoll
import org.hechura.app.model.ProductDto
import org.hechura.app.model.SavedLook
import org.hechura.app.model.StoreDto
import org.hechura.app.model.StyleIdeaDto
import org.hechura.app.model.garmentPlace
import org.hechura.app.model.lookPiecePlace
import org.hechura.app.model.storeAddress
import org.hechura.app.ui.theme.HechuraColors
import org.hechura.app.ui.theme.PrimaryButton
import org.hechura.app.ui.theme.SecondaryButton
import org.hechura.app.ui.theme.SectionLabel
import org.hechura.app.ui.theme.SurfaceCard
import org.hechura.app.ui.theme.TexturedBackground

@Composable
fun StylePreviewSheet(state: ConversationUiState, viewModel: ConversationViewModel) {
    val noneComment = stringResource(R.string.preview_none_comment)
    StylePreviewSheet(
        state = state,
        onClose = viewModel::closePreview,
        onToggleIdea = viewModel::toggleIdea,
        onComment = viewModel::updateComment,
        onSend = { viewModel.sendIdeaSelection() },
        onSendNone = { viewModel.sendIdeaSelection(ids = emptyList(), comment = noneComment) },
    )
}

@Composable
fun StylePreviewSheet(
    state: ConversationUiState,
    onClose: () -> Unit,
    onToggleIdea: (String) -> Unit,
    onComment: (String) -> Unit,
    onSend: () -> Unit,
    onSendNone: () -> Unit,
) {
    val direction = state.direction ?: return
    val from = stringResource(R.string.preview_price_from)
    val upTo = stringResource(R.string.preview_price_up_to)
    val selected = state.selectedIdeaIds
    val comment = state.previewComment.trim()
    val count = direction.ideas.count { it.id in selected }
    val sendLabel = when {
        count == 1 -> stringResource(R.string.preview_send_one)
        count > 1 -> stringResource(R.string.preview_send, count)
        comment.isNotEmpty() -> stringResource(R.string.preview_send_comment)
        else -> stringResource(R.string.preview_send_none)
    }
    TexturedBackground {
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onClose) {
                    Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.preview_close), tint = HechuraColors.TextPrimary)
                }
                Text(
                    stringResource(R.string.preview_title),
                    modifier = Modifier.weight(1f),
                    color = HechuraColors.TextPrimary,
                    fontFamily = FontFamily.Serif,
                    fontSize = 20.sp,
                )
            }
            Column(
                Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                if (state.message.isNotBlank()) {
                    Text(state.message, color = HechuraColors.TextPrimary, fontSize = 16.sp)
                }
                direction.brief?.let { brief ->
                    if (brief.summary.isNotBlank()) {
                        Text(brief.summary, color = HechuraColors.TextSecondary, fontSize = 14.sp)
                    }
                    if (brief.palette.isNotEmpty()) {
                        SectionLabel(stringResource(R.string.preview_palette))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            brief.palette.forEach { swatch ->
                                val rgb = parseHexColor(swatch.hex)
                                val color = if (rgb == null) HechuraColors.SurfaceRaised else Color(rgb.red.toFloat(), rgb.green.toFloat(), rgb.blue.toFloat())
                                Box(Modifier.size(36.dp).clip(RoundedCornerShape(4.dp)).background(color).border(1.dp, HechuraColors.Stroke, RoundedCornerShape(4.dp)))
                            }
                        }
                    }
                }
                SectionLabel(stringResource(R.string.preview_ideas_title))
                Text(stringResource(R.string.preview_ideas_hint), color = HechuraColors.TextSecondary, fontSize = 13.sp)
                direction.ideasBySlot.forEach { group ->
                    Text(slotTitle(group.slot), color = HechuraColors.TextPrimary, fontFamily = FontFamily.Serif, fontSize = 16.sp)
                    group.ideas.forEach { idea ->
                        IdeaCard(
                            idea = idea,
                            selected = idea.id in selected,
                            price = idea.priceRangeLabel(from, upTo),
                            onClick = { onToggleIdea(idea.id) },
                        )
                    }
                }
                SectionLabel(stringResource(R.string.preview_comment_title))
                TextField(
                    value = state.previewComment,
                    onValueChange = onComment,
                    placeholder = { Text(stringResource(R.string.preview_comment_placeholder), color = HechuraColors.TextTertiary) },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Default),
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = HechuraColors.Surface,
                        unfocusedContainerColor = HechuraColors.Surface,
                        focusedTextColor = HechuraColors.TextPrimary,
                        unfocusedTextColor = HechuraColors.TextPrimary,
                        cursorColor = HechuraColors.Accent,
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .border(1.dp, HechuraColors.Stroke, RoundedCornerShape(8.dp)),
                )
                if (state.previewError != null) {
                    Text(state.previewError, color = HechuraColors.Danger, fontSize = 13.sp)
                }
            }
            Column(
                Modifier
                    .fillMaxWidth()
                    .background(HechuraColors.Bg)
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PrimaryButton(
                    text = if (state.isSendingSelection) stringResource(R.string.invite_checking) else sendLabel,
                    enabled = (count > 0 || comment.isNotEmpty()) && !state.isSendingSelection,
                    onClick = onSend,
                )
                SecondaryButton(
                    text = stringResource(R.string.preview_none),
                    onClick = onSendNone,
                    enabled = !state.isSendingSelection,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun IdeaCard(idea: StyleIdeaDto, selected: Boolean, price: String?, onClick: () -> Unit) {
    Box(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) HechuraColors.AccentSoft else HechuraColors.Surface)
            .border(1.dp, if (selected) HechuraColors.Accent else HechuraColors.Stroke, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick),
    ) {
        Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            GarmentSilhouetteImage(garmentType = idea.garmentType, label = idea.garment)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(idea.garment, color = HechuraColors.TextPrimary, fontWeight = FontWeight.SemiBold)
            if (!idea.why.isNullOrBlank()) Text(idea.why, color = HechuraColors.TextSecondary, fontSize = 13.sp)
            if (price != null) {
                Text(price, color = HechuraColors.TextPrimary, fontFamily = FontFamily.Monospace, fontSize = 13.sp)
            }
            }
        }
    }
}

@Composable
fun LooksPager(
    looks: List<LookItem?>,
    originalUrl: String,
    photo: Bitmap?,
    isSaved: (LookItem) -> Boolean,
    onSave: (LookItem) -> Boolean,
    onClose: () -> Unit,
    onAsk: (() -> Unit)? = null,
    onRevise: (() -> Unit)? = null,
    stores: List<StoreDto> = emptyList(),
    products: List<ProductDto> = emptyList(),
    onMerchantLink: (productId: String?, link: MerchantLink) -> Unit = { _, _ -> },
) {
    var compare by remember { mutableStateOf<LookItem?>(null) }
    val comparing = compare
    if (comparing != null) {
        BeforeAfterScreen(
            beforeUrl = originalUrl,
            afterUrl = comparing.finalImageUrl,
            beforeBitmap = photo,
            onClose = { compare = null },
        )
        return
    }
    TexturedBackground {
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onClose) {
                    Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.preview_close), tint = HechuraColors.TextPrimary)
                }
                if (onRevise != null) {
                    Text(
                        stringResource(R.string.preview_revise),
                        color = HechuraColors.Accent,
                        modifier = Modifier.padding(end = 12.dp).clickable(onClick = onRevise),
                    )
                }
                if (onAsk != null) {
                    Text(
                        stringResource(R.string.poll_ask_button),
                        color = HechuraColors.Accent,
                        modifier = Modifier.padding(end = 12.dp).clickable(onClick = onAsk),
                    )
                }
                Text(
                    stringResource(R.string.mirror_title),
                    color = HechuraColors.TextPrimary,
                    fontFamily = FontFamily.Serif,
                    fontSize = 20.sp,
                )
            }
            Row(
                Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                looks.forEach { look ->
                    key(look?.id ?: "original") {
                    Column(
                        Modifier
                            .width(300.dp)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState())
                            .padding(bottom = 16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .height(460.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(HechuraColors.Surface),
                        ) {
                            val url = look?.finalImageUrl ?: originalUrl
                            if (look == null && photo != null) {
                                Image(photo.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                            } else if (url.isNotBlank()) {
                                AsyncImage(model = url, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                            }
                            if (look != null && look.finalImageUrl == null) {
                                Text(
                                    stringResource(R.string.mirror_generating),
                                    color = HechuraColors.TextSecondary,
                                    modifier = Modifier.align(Alignment.Center).padding(16.dp),
                                )
                            }
                        }
                        Text(
                            look?.name ?: stringResource(R.string.mirror_original),
                            color = HechuraColors.TextPrimary,
                            fontFamily = FontFamily.Serif,
                            fontSize = 18.sp,
                            modifier = Modifier.padding(top = 12.dp),
                        )
                        if (look != null) {
                            Text(look.vibe, color = HechuraColors.TextTertiary, fontSize = 13.sp, modifier = Modifier.padding(bottom = 8.dp))
                            val missingPiece = stringResource(R.string.looks_piece_no_product)
                            look.pieces.forEach { piece ->
                                GarmentCard(
                                    title = piece.productName ?: piece.slotDescription,
                                    store = piece.store,
                                    priceLabel = piece.price?.takeIf { it > 0 }?.let { "$${mxnAmount(it)} MXN" },
                                    imageUrl = piece.productImageUrl,
                                    link = piece.productLink,
                                    place = lookPiecePlace(piece.productId, piece.store, products, stores),
                                    productId = piece.productId,
                                    onMerchantLink = onMerchantLink,
                                    detail = piece.slotDescription.takeIf {
                                        !piece.productName.isNullOrBlank() && !it.equals(piece.productName, ignoreCase = true)
                                    },
                                    unavailableNote = missingPiece,
                                    modifier = Modifier.padding(top = 8.dp),
                                )
                            }
                            if (look.status == "ready" && !look.finalImageUrl.isNullOrBlank()) {
                                Text(
                                    stringResource(R.string.mirror_compare),
                                    color = HechuraColors.Accent,
                                    modifier = Modifier.padding(top = 8.dp).clickable { compare = look },
                                )
                            }
                            if (look.status == "ready") {
                                val saved = isSaved(look)
                                Row(
                                    Modifier.clickable(enabled = !saved) { onSave(look) }.padding(top = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        if (saved) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                                        contentDescription = stringResource(if (saved) R.string.mylooks_saved_label else R.string.mylooks_save_label),
                                        tint = HechuraColors.Accent,
                                    )
                                    Text(
                                        stringResource(if (saved) R.string.mylooks_saved_label else R.string.mylooks_save_label),
                                        color = HechuraColors.TextPrimary,
                                        modifier = Modifier.padding(start = 8.dp),
                                    )
                                }
                            }
                        }
                    }
                    }
                }
            }
        }
    }
}

@Composable
fun SavedLooksScreen(
    looks: List<SavedLook>,
    onClose: () -> Unit,
    onDelete: (String) -> Unit,
    onMerchantLink: (sessionId: String?, productId: String?, link: MerchantLink) -> Unit,
) {
    TexturedBackground {
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onClose) {
                    Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.preview_close), tint = HechuraColors.TextPrimary)
                }
                Text(stringResource(R.string.shopping_title), color = HechuraColors.TextPrimary, fontFamily = FontFamily.Serif, fontSize = 22.sp)
            }
            if (looks.isEmpty()) {
                Text(
                    stringResource(R.string.shopping_empty),
                    color = HechuraColors.TextSecondary,
                    modifier = Modifier.padding(20.dp),
                )
            } else {
                Column(
                    Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    looks.forEach { look ->
                        SurfaceCard(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(12.dp)) {
                                look.coverImageUrl?.let { url ->
                                    AsyncImage(
                                        model = url,
                                        contentDescription = null,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(180.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(HechuraColors.Surface),
                                        contentScale = ContentScale.Fit,
                                    )
                                }
                                Text(look.name, color = HechuraColors.TextPrimary, fontFamily = FontFamily.Serif, fontSize = 18.sp, modifier = Modifier.padding(top = 8.dp))
                                if (look.description.isNotBlank()) {
                                    Text(look.description, color = HechuraColors.TextSecondary, fontSize = 13.sp)
                                }
                                if (look.totalMxn > 0) {
                                    Text(
                                        "${stringResource(R.string.shopping_total)} · $${mxnAmount(look.totalMxn)} MXN",
                                        color = HechuraColors.TextPrimary,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 13.sp,
                                        modifier = Modifier.padding(top = 4.dp, bottom = 8.dp),
                                    )
                                }
                                look.products.forEach { product ->
                                    val address = storeAddress(look.stores, product.nearbyStore?.placeId, product.store)
                                    GarmentCard(
                                        title = product.title,
                                        store = product.store,
                                        priceLabel = if (product.price > 0) "$${mxnAmount(product.price)} ${product.currency}" else null,
                                        imageUrl = product.imageUrl,
                                        link = product.link,
                                        place = garmentPlace(product.store, address, product.nearbyStore?.name),
                                        productId = product.id,
                                        onMerchantLink = { id, merchant -> onMerchantLink(look.sessionId, id, merchant) },
                                        modifier = Modifier.padding(top = 8.dp),
                                    )
                                }
                                val noProduct = stringResource(R.string.shopping_no_product)
                                look.missing.forEach { name ->
                                    Text(name, color = HechuraColors.TextPrimary, fontSize = 14.sp, modifier = Modifier.padding(top = 8.dp))
                                    Text(noProduct, color = HechuraColors.TextTertiary, fontSize = 12.sp)
                                }
                                Text(
                                    stringResource(R.string.mylooks_delete),
                                    color = HechuraColors.Danger,
                                    modifier = Modifier.padding(top = 8.dp).clickable { onDelete(look.id) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AskPollScreen(
    looks: List<LookItem>,
    polls: List<LookPoll>,
    error: String?,
    creating: Boolean,
    onCreate: (List<String>) -> Unit,
    onRefresh: () -> Unit,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    var picked by remember { mutableStateOf(setOf<String>()) }
    TexturedBackground {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onClose) {
                    Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.preview_close), tint = HechuraColors.TextPrimary)
                }
                Text(stringResource(R.string.poll_title), color = HechuraColors.TextPrimary, fontFamily = FontFamily.Serif, fontSize = 22.sp)
            }
            Text(stringResource(R.string.poll_intro), color = HechuraColors.TextSecondary, modifier = Modifier.padding(vertical = 12.dp))
            Text(stringResource(R.string.poll_pick_two), color = HechuraColors.TextTertiary, fontSize = 12.sp)
            looks.forEach { look ->
                val on = look.id in picked
                Text(
                    look.name,
                    color = if (on) HechuraColors.Accent else HechuraColors.TextPrimary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp)
                        .clickable {
                            picked = when {
                                on -> picked - look.id
                                picked.size < 2 -> picked + look.id
                                else -> picked
                            }
                        },
                )
            }
            PrimaryButton(
                text = stringResource(if (creating) R.string.poll_creating else R.string.poll_create),
                enabled = picked.size == 2 && !creating,
                onClick = { onCreate(picked.toList()) },
                modifier = Modifier.padding(top = 8.dp),
            )
            if (error != null) {
                Text(error, color = HechuraColors.Danger, modifier = Modifier.padding(top = 8.dp))
            }
            polls.forEach { poll ->
                Text(poll.url, color = HechuraColors.TextPrimary, modifier = Modifier.padding(top = 16.dp))
                val leader = poll.leader
                Text(
                    if (leader == null) stringResource(R.string.poll_no_votes) else stringResource(R.string.poll_votes, poll.totalVotes),
                    color = HechuraColors.TextSecondary,
                    fontSize = 13.sp,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(top = 8.dp)) {
                    SecondaryButton(text = stringResource(R.string.poll_share), onClick = {
                        val send = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, context.getString(R.string.poll_share_message) + " " + poll.url)
                        }
                        context.startActivity(Intent.createChooser(send, null))
                    })
                    SecondaryButton(text = stringResource(R.string.poll_results), onClick = onRefresh)
                }
            }
        }
    }
}

@Composable
private fun BeforeAfterScreen(
    beforeUrl: String,
    afterUrl: String?,
    beforeBitmap: Bitmap?,
    onClose: () -> Unit,
) {
    var sideBySide by remember { mutableStateOf(true) }
    var fraction by remember { mutableFloatStateOf(0.5f) }
    TexturedBackground {
        Column(Modifier.fillMaxSize().padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onClose) {
                    Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.tryon_done), tint = HechuraColors.TextPrimary)
                }
                Text(stringResource(R.string.mirror_compare), color = HechuraColors.TextPrimary, fontFamily = FontFamily.Serif, fontSize = 20.sp)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 12.dp)) {
                Text(
                    stringResource(R.string.tryon_mode_side),
                    color = if (sideBySide) HechuraColors.Accent else HechuraColors.TextSecondary,
                    modifier = Modifier.clickable { sideBySide = true },
                )
                Text(
                    stringResource(R.string.tryon_mode_slider),
                    color = if (!sideBySide) HechuraColors.Accent else HechuraColors.TextSecondary,
                    modifier = Modifier.clickable { sideBySide = false },
                )
            }
            if (sideBySide) {
                Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.tryon_before), color = HechuraColors.TextSecondary, fontSize = 12.sp)
                        PhotoFill(beforeUrl, beforeBitmap, Modifier.weight(1f).fillMaxWidth())
                    }
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.tryon_after), color = HechuraColors.TextSecondary, fontSize = 12.sp)
                        PhotoFill(afterUrl, null, Modifier.weight(1f).fillMaxWidth())
                    }
                }
            } else {
                Text(stringResource(R.string.tryon_before), color = HechuraColors.TextSecondary, fontSize = 12.sp)
                Slider(value = fraction, onValueChange = { fraction = it.coerceIn(0.02f, 0.98f) })
                PhotoFill(if (fraction < 0.5f) beforeUrl else afterUrl, if (fraction < 0.5f) beforeBitmap else null, Modifier.weight(1f).fillMaxWidth())
            }
        }
    }
}

@Composable
private fun PhotoFill(url: String?, bitmap: Bitmap?, modifier: Modifier) {
    Box(modifier.clip(RoundedCornerShape(12.dp)).background(HechuraColors.Surface)) {
        when {
            bitmap != null -> Image(bitmap.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
            !url.isNullOrBlank() -> AsyncImage(model = url, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
        }
    }
}

@Composable
private fun slotTitle(slot: String): String = when (slot) {
    "upper_body" -> stringResource(R.string.preview_row_upper_body)
    "lower_body" -> stringResource(R.string.preview_row_lower_body)
    "outerwear" -> stringResource(R.string.preview_row_outerwear)
    "accessory" -> stringResource(R.string.preview_slot_accessories)
    "footwear" -> stringResource(R.string.slot_footwear)
    else -> slot.replace('_', ' ')
}
