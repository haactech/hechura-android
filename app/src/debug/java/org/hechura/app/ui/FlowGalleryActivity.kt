package org.hechura.app.ui

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.hechura.app.ui.theme.HechuraColors
import org.hechura.app.model.ColorSwatchDto
import org.hechura.app.model.LookItem
import org.hechura.app.model.ProductDto
import org.hechura.app.model.ShoppingItemDto
import org.hechura.app.model.StyleBriefDto
import org.hechura.app.model.StyleDirectionDto
import org.hechura.app.model.StyleIdeaDto
import org.hechura.app.ui.theme.HechuraTheme
import org.hechura.app.ui.theme.TexturedBackground

/**
 * Debug-only host for the recommendation and ideas screens. A live session
 * needs an invite code and the stylist API; this activity renders the same
 * composables with a fixed outfit so the flow can be reviewed on a device.
 *
 * adb shell am start -n org.hechura.app/.ui.FlowGalleryActivity --es screen recommendation
 * adb shell am start -n org.hechura.app/.ui.FlowGalleryActivity --es screen ideas
 * adb shell am start -n org.hechura.app/.ui.FlowGalleryActivity --es screen reuse
 */
class FlowGalleryActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val obsidian = Color.parseColor("#171412")
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(obsidian),
            navigationBarStyle = SystemBarStyle.dark(obsidian),
        )
        val screen = intent?.getStringExtra("screen")
        val startOnIdeas = screen == "ideas"
        setContent {
            var ideas by remember { mutableStateOf(startOnIdeas) }
            var reused by remember { mutableStateOf(false) }
            val state = galleryState(showIdeas = ideas)
            HechuraTheme {
                if (screen == "reuse") {
                    Box(Modifier.fillMaxSize()) {
                        CameraScreen(onCapture = {}, onSaved = {}, showSaved = false, onHelp = {})
                        LastPhotoPrompt(
                            onUse = { reused = true },
                            modifier = Modifier.align(Alignment.BottomCenter),
                        )
                        if (reused) {
                            Text(
                                "Sesión nueva con tu última foto",
                                color = HechuraColors.TextPrimary,
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .padding(top = 72.dp)
                                    .background(HechuraColors.Bg, RoundedCornerShape(8.dp))
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                            )
                        }
                    }
                } else if (ideas) {
                    StylePreviewSheet(
                        state = state,
                        onClose = { ideas = false },
                        onToggleIdea = {},
                        onComment = {},
                        onSend = {},
                        onSendNone = {},
                    )
                } else {
                    TexturedBackground {
                        FinishedPane(
                            state = state,
                            onSaved = {},
                            onOpenLooks = {},
                            onRevise = { ideas = true },
                        )
                    }
                }
            }
        }
    }
}

private fun galleryState(showIdeas: Boolean): ConversationUiState {
    val ideas = galleryIdeas()
    return ConversationUiState(
        phase = ConversationPhase.FINISHED,
        message = "Con lo que elegiste, armé un plan de lino y chino. El total cabe en tu presupuesto.",
        direction = StyleDirectionDto(
            brief = StyleBriefDto(
                summary = "Cortes rectos y tonos cálidos. El negro puro te apaga.",
                palette = listOf(ColorSwatchDto("Verde botella", "#3E5641")),
            ),
            ideas = ideas,
        ),
        selectedIdeaIds = setOf("idea_1", "idea_4", "idea_7"),
        previewComment = "algo más casual, sin colores tan fuertes",
        showPreview = showIdeas,
        lookPhase = LookPhase.READY,
        looks = listOf(
            LookItem("l1", "Lino cálido", "Camisa y chino", "fresco", "ready", null, null, emptyList()),
            LookItem("l2", "Saco suave", "Saco y playera", "formal", "ready", null, null, emptyList()),
        ),
        shoppingList = listOf(
            ShoppingItemDto(
                slot = "upper_body",
                description = "Camisa de lino verde botella",
                products = listOf(
                    product("p1", "Camisa de lino", 890.0, "Liverpool"),
                    product("p1b", "Camisa de lino manga larga", 760.0, "Zara"),
                    product("p1c", "Camisa de lino relaxed", 980.0, "Palacio de Hierro"),
                ),
            ),
            ShoppingItemDto(
                slot = "lower_body",
                description = "Chino recto beige",
                products = listOf(
                    product("p2", "Chino beige", 750.0, "Liverpool"),
                    product("p2b", "Chino de algodón", 690.0, "H&M"),
                    product("p2c", "Pantalón chino slim", 820.0, "C&A"),
                ),
            ),
            ShoppingItemDto(
                slot = "outerwear",
                description = "Saco de lino desestructurado",
                products = listOf(
                    product("p3", "Saco de lino", 1490.0, "Palacio de Hierro"),
                    product("p3b", "Saco desestructurado", 1320.0, "Zara"),
                    product("p3c", "Blazer de lino", 1680.0, "Liverpool"),
                ),
            ),
        ),
    )
}

private fun galleryIdeas(): List<StyleIdeaDto> {
    val rows = listOf(
        "upper_body" to listOf("Camisa de lino", "Polo de punto", "Camisa oxford"),
        "lower_body" to listOf("Chino recto", "Pantalón de vestir", "Jeans rectos"),
        "outerwear" to listOf("Saco de lino", "Chamarra bomber", "Sobrecamisa"),
    )
    return rows.flatMap { (slot, names) ->
        names.map { name ->
            StyleIdeaDto(
                id = "idea_${slot}_$name",
                slot = slot,
                garment = name,
                colors = listOf(ColorSwatchDto("Verde botella", "#3E5641")),
                why = "Te queda con la paleta cálida.",
                priceMinMxn = 600.0,
                priceMaxMxn = 1200.0,
            )
        }
    }.mapIndexed { index, idea -> idea.copy(id = "idea_${index + 1}") }
}

private fun product(id: String, title: String, price: Double, store: String = "Liverpool") = ProductDto(
    id = id,
    title = title,
    store = store,
    price = price,
    currency = "MXN",
)
