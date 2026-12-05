package org.hechura.app.ui

import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Face
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextOverflow
import coil.compose.SubcomposeAsyncImage
import kotlin.math.abs
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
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
                val summary = direction.brief?.summary?.takeIf { it.isNotBlank() } ?: state.message
                if (summary.isNotBlank()) {
                    Text(summary, color = HechuraColors.TextPrimary, fontSize = 16.sp)
                }
                direction.brief?.let { brief ->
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

            }
            Column(
                Modifier
                    .fillMaxWidth()
                    .background(HechuraColors.Bg)
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (state.isSendingSelection) {
                    androidx.compose.material3.LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    Text(stringResource(R.string.selection_working), color = HechuraColors.TextPrimary)
                } else {
                    state.previewError?.let { Text(it, color = HechuraColors.Danger) }
                    PrimaryButton(text = sendLabel, enabled = count > 0 || comment.isNotEmpty(), onClick = onSend)
                    SecondaryButton(text = stringResource(R.string.preview_none), onClick = onSendNone, modifier = Modifier.fillMaxWidth())
                }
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

@OptIn(ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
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
    if (looks.isEmpty()) return
    val pager = rememberPagerState { looks.size }
    val current = looks.getOrNull(pager.currentPage)
    val prefs = LocalContext.current.getSharedPreferences("mirror_hints", 0)
    val view = LocalView.current
    var previous by remember { mutableStateOf(pager.settledPage) }
    var arrows by remember { mutableStateOf(!prefs.getBoolean("swiped", false)) }
    var askHint by remember { mutableStateOf(false) }
    val canAsk = onAsk != null && looks.count { it?.status == "ready" } >= 2
    LaunchedEffect(canAsk) {
        if (canAsk && !prefs.getBoolean("ask_shown", false)) {
            askHint = true
            prefs.edit().putBoolean("ask_shown", true).apply()
            kotlinx.coroutines.delay(4500)
        }
        askHint = false
    }
    LaunchedEffect(pager.settledPage) {
        if (previous != pager.settledPage) {
            view.performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK)
            previous = pager.settledPage
            arrows = false
            prefs.edit().putBoolean("swiped", true).apply()
        }
    }
    var pieces by rememberSaveable { mutableStateOf(false) }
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
    val overlay = HechuraColors.Bg.copy(alpha = 0.85f)
    val controlsAlpha = if (pager.isScrollInProgress) 0.35f else 1f
    TexturedBackground {
        Box(Modifier.fillMaxSize()) {
            HorizontalPager(state = pager, key = { looks[it]?.id ?: "original" }) { page ->
                val look = looks[page]
                Box(Modifier.fillMaxSize().graphicsLayer {
                    val offset = pager.currentPage - page + pager.currentPageOffsetFraction
                    alpha = 1f - 0.35f * abs(offset).coerceAtMost(1f)
                    translationX = size.width * offset * 0.16f
                }, contentAlignment = Alignment.Center) {
                    val url = if (look == null) originalUrl else look.finalImageUrl
                    when {
                        look == null && photo != null -> Image(photo.asImageBitmap(), stringResource(R.string.mirror_original), Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                        !url.isNullOrBlank() -> SubcomposeAsyncImage(model = url, contentDescription = look?.name,
                            modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Fit,
                            loading = { Box(contentAlignment = Alignment.Center) { Text(stringResource(R.string.image_loading), color = HechuraColors.TextPrimary) } },
                            error = { Box(contentAlignment = Alignment.Center) { Text(stringResource(R.string.image_failed), color = HechuraColors.TextPrimary) } })
                        else -> Text(stringResource(if (look == null || look.status == "failed" || look.status == "ready") R.string.image_failed else R.string.mirror_generating), color = HechuraColors.TextPrimary)
                    }
                }
            }
            Row(Modifier.fillMaxWidth().graphicsLayer { alpha = controlsAlpha }.background(overlay), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onClose) { Icon(Icons.Filled.Close, stringResource(R.string.preview_close), tint = HechuraColors.TextPrimary) }
                Text(current?.name ?: stringResource(R.string.mirror_original), Modifier.weight(1f),
                    color = HechuraColors.TextPrimary, fontFamily = FontFamily.Serif, fontSize = 20.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (current?.status == "ready") {
                    val saved = isSaved(current)
                    IconButton(onClick = { onSave(current) }, enabled = !saved) {
                        Icon(if (saved) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder, stringResource(if (saved) R.string.mylooks_saved_label else R.string.mylooks_save_label), tint = HechuraColors.Accent)
                    }
                    if (!current.finalImageUrl.isNullOrBlank()) IconButton(onClick = { compare = current }) {
                        Icon(Icons.Filled.Face, stringResource(R.string.mirror_compare), tint = HechuraColors.TextPrimary)
                    }
                }
            }
            if (arrows && looks.size > 1) {
                if (pager.currentPage > 0) Text("‹", Modifier.align(Alignment.CenterStart).padding(12.dp), color = HechuraColors.TextSecondary, fontSize = 32.sp)
                if (pager.currentPage < looks.lastIndex) Text("›", Modifier.align(Alignment.CenterEnd).padding(12.dp), color = HechuraColors.TextSecondary, fontSize = 32.sp)
            }
            Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().graphicsLayer { alpha = controlsAlpha }.background(overlay).padding(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(looks.indices.joinToString(" ") { if (it == pager.currentPage) "●" else "○" },
                    color = HechuraColors.TextPrimary, modifier = Modifier.clearAndSetSemantics { contentDescription = "${pager.currentPage + 1} / ${looks.size}" })
                if (askHint && canAsk) Text(stringResource(R.string.ask_hint), color = HechuraColors.TextSecondary, fontSize = 13.sp)
                androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.Center) {
                    if (current?.pieces?.isNotEmpty() == true) MirrorButton(R.string.view_pieces, Icons.Filled.List) { pieces = true }
                    if (canAsk && onAsk != null) MirrorButton(R.string.poll_ask_button, Icons.Filled.Share, onAsk)
                    if (onRevise != null) MirrorButton(R.string.preview_revise, Icons.Filled.Edit, onRevise)
                }
            }
        }
    }
    if (pieces && current != null) {
        ModalBottomSheet(onDismissRequest = { pieces = false }, containerColor = HechuraColors.Bg) {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp)) {
                val missingPiece = stringResource(R.string.looks_piece_no_product)
                current.pieces.forEach { piece ->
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
            }
        }
    }
}

@Composable
private fun MirrorButton(label: Int, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    androidx.compose.material3.OutlinedButton(onClick = onClick, modifier = Modifier.padding(horizontal = 2.dp)) {
        Icon(icon, null, Modifier.size(16.dp), tint = HechuraColors.Accent)
        Text(stringResource(label), Modifier.padding(start = 5.dp), color = HechuraColors.TextPrimary)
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
