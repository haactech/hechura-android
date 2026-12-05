package org.hechura.app.ui

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import org.hechura.app.HechuraApplication
import org.hechura.app.R
import org.hechura.app.model.*
import org.hechura.app.ui.theme.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

private data class HomeLook(val name: String, val image: String?, val session: String, val shareUrl: String?)

@Composable
internal fun LooksHome(saved: List<SavedLook>, root: RootViewModel) {
    val context = LocalContext.current
    val recent by root.recommendations.collectAsState()
    var pollSession by rememberSaveable { mutableStateOf<String?>(null) }
    val poll = pollSession
    if (poll != null) {
        HomePoll(poll) { pollSession = null }
        return
    }
    TexturedBackground {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(R.string.home_title), color = HechuraColors.TextPrimary, fontSize = 28.sp, fontFamily = FontFamily.Serif)
            PrimaryButton(stringResource(R.string.home_new), root::newLook)
            if (root.canReuseLastPhoto) SecondaryButton(stringResource(R.string.home_reuse), root::useLastPhoto)
            if (recent != null) {
                SecondaryButton(stringResource(R.string.home_continue), root::resumeRecommendation)
            }
            val generated = recent?.let { last ->
                last.looks?.let(::mergeLooks).orEmpty().filter { it.status == "ready" }.map {
                    HomeLook(it.name, it.finalImageUrl, last.sessionId, it.finalImageUrl)
                }
            }.orEmpty()
            val recentImages = generated + saved.map { HomeLook(it.name, it.coverImageUrl, it.sessionId, it.finalImageUrl) }
            recentImages.distinctBy { it.name to it.session }.take(4).forEach { (name, image, session, shareUrl) ->
                SurfaceCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (image != null) AsyncImage(image, name, Modifier.fillMaxWidth().height(180.dp), contentScale = ContentScale.Fit)
                        Text(name, color = HechuraColors.TextPrimary, fontFamily = FontFamily.Serif, fontSize = 20.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SecondaryButton(stringResource(R.string.poll_ask_button), { pollSession = session })
                            SecondaryButton(stringResource(R.string.poll_share), {
                                val intent = Intent(Intent.ACTION_SEND).setType("text/plain")
                                    .putExtra(Intent.EXTRA_TEXT, listOfNotNull(name, shareUrl).joinToString("\n"))
                                context.startActivity(Intent.createChooser(intent, null))
                            })
                        }
                    }
                }
            }
            if (saved.isNotEmpty()) SecondaryButton(stringResource(R.string.home_all), root::openSaved)
            val pending = saved.flatMap { look -> look.products.filter { it.id !in look.purchased }.map { look to it } }
            if (pending.isNotEmpty()) {
                SectionLabel(stringResource(R.string.home_pending))
                pending.forEach { (look, product) ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(false, onCheckedChange = { root.togglePurchase(look.id, product.id) })
                        Text(product.title, color = HechuraColors.TextPrimary)
                    }
                }
            }
        }
    }
}

@Composable
private fun HomePoll(session: String, close: () -> Unit) {
    val client = (LocalContext.current.applicationContext as HechuraApplication).graph.client
    val scope = rememberCoroutineScope()
    var looks by remember { mutableStateOf(emptyList<LookItem>()) }
    var polls by remember { mutableStateOf(emptyList<LookPoll>()) }
    var loading by remember { mutableStateOf(true) }
    var creating by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var reload by remember { mutableIntStateOf(0) }
    val failed = stringResource(R.string.poll_error_create)
    val loadFailed = stringResource(R.string.poll_load_failed)
    BackHandler(onBack = close)
    LaunchedEffect(session, reload) {
        loading = true
        error = null
        try {
            looks = mergeLooks(client.looks(session)).filter { it.status == "ready" }
            polls = client.polls(session)
        } catch (e: CancellationException) { throw e }
        catch (_: Exception) { error = loadFailed }
        finally { loading = false }
    }
    if (loading || looks.size < 2 || error == loadFailed) {
        TexturedBackground {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (loading) CircularProgressIndicator() else {
                    Text(error ?: stringResource(R.string.poll_need_two), color = HechuraColors.TextPrimary)
                    SecondaryButton(stringResource(R.string.error_retry), { reload++ })
                }
                SecondaryButton(stringResource(R.string.preview_close), close)
            }
        }
    } else AskPollScreen(looks, polls, error, creating, { ids ->
        if (!creating) {
            creating = true
            scope.launch {
                try {
                    val new = client.createPoll(session, ids)
                    polls = listOf(new) + polls.filter { it.id != new.id }
                    error = null
                } catch (e: CancellationException) { throw e }
                catch (_: Exception) { error = failed }
                finally { creating = false }
            }
        }
    }, { reload++ }, close)
}
