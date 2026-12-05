package org.hechura.app

import java.io.File
import java.time.Instant
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.double
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.hechura.app.data.IMAGE_FIELD
import org.hechura.app.data.IMAGE_FILE_NAME
import org.hechura.app.data.IMAGE_MIME
import org.hechura.app.data.SavedLooksStore
import org.hechura.app.data.buildMultipartBody
import org.hechura.app.data.imagePart
import org.hechura.app.domain.InviteCode
import org.hechura.app.domain.LimitKind
import org.hechura.app.domain.limitKind
import org.hechura.app.domain.mxnRangeLabel
import org.hechura.app.domain.parseHexColor
import org.hechura.app.json.HechuraJson
import org.hechura.app.model.BudgetBarComponent
import org.hechura.app.model.ChatRequest
import org.hechura.app.model.ChatResponse
import org.hechura.app.model.DeviceLocation
import org.hechura.app.model.InputMode
import org.hechura.app.model.LooksResponse
import org.hechura.app.model.ProductDto
import org.hechura.app.model.SavedLook
import org.hechura.app.model.SavedLookSource
import org.hechura.app.model.TextRole
import org.hechura.app.model.UIComponent
import org.hechura.app.model.UploadResponse
import org.hechura.app.model.mergeLooks
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LooksDecodingTest {
    private val looks = """
        "looks": [
          {"id": "look_1", "name": "Lino y olivo", "description": "d", "vibe": "v", "pieces": []},
          {"id": "look_2", "name": "Azul relajado", "description": "d", "vibe": "v", "pieces": []}
        ]
        """.trimIndent()

    @Test
    fun aReadyLookIsReadableWhileAnotherIsStillGenerating() {
        val response = decode(
            """
            {
              "session_id": "S1", "status": "partial", $looks,
              "look_results": [
                {"look_id": "look_1", "status": "ready", "final_image_url": "https://example.com/1.jpg",
                 "pieces": [{"slot": "upper_body", "category": "upper_body", "product_id": "p_1"}],
                 "generation_time_ms": 7000},
                {"look_id": "look_2", "status": "generating", "generation_time_ms": 0}
              ],
              "all_ready": false, "ready_count": 1, "total_count": 2
            }
            """.trimIndent(),
        )
        assertEquals(2, response.lookResults.size)
        assertEquals("ready", response.lookResults[0].status)
        assertEquals(1, response.lookResults[0].pieces.size)
        assertEquals("generating", response.lookResults[1].status)
        assertTrue(response.lookResults[1].pieces.isEmpty())
        assertFalse(response.allReady)

        val merged = mergeLooks(response)
        assertEquals("ready", merged[0].status)
        assertEquals("https://example.com/1.jpg", merged[0].finalImageUrl)
        assertEquals("generating", merged[1].status)
    }

    @Test
    fun looksThatHaveJustStartedAreReadable() {
        val response = decode(
            """
            {
              "session_id": "S1", "status": "generating", $looks,
              "look_results": [
                {"look_id": "look_1", "status": "generating", "generation_time_ms": 0},
                {"look_id": "look_2", "status": "generating", "generation_time_ms": 0}
              ],
              "all_ready": false, "ready_count": 0, "total_count": 2
            }
            """.trimIndent(),
        )
        assertTrue(response.lookResults.all { it.status == "generating" && it.pieces.isEmpty() })
    }

    private fun decode(json: String): LooksResponse = HechuraJson.decodeFromString(json)
}

class UploadResponseTest {
    @Test
    fun decodesSnakeCaseJson() {
        val response = HechuraJson.decodeFromString<UploadResponse>(
            """{"session_id": "abc-123", "url": "https://r2.example.com/outfits/abc.jpg"}""",
        )
        assertEquals("abc-123", response.sessionId)
        assertEquals("https://r2.example.com/outfits/abc.jpg", response.url)
    }

    @Test
    fun failsOnMissingFields() {
        val failed = runCatching {
            HechuraJson.decodeFromString<UploadResponse>("""{"session_id": "abc-123"}""")
        }
        assertTrue(failed.isFailure)
    }
}

class MultipartBodyTest {
    @Test
    fun multipartBodyContainsCorrectStructure() {
        val body = buildMultipartBody(
            boundary = "test-boundary-123",
            fieldName = "image",
            fileName = "outfit.jpg",
            mimeType = "image/jpeg",
            data = "fakejpeg".toByteArray(),
        )
        val text = body.toString(Charsets.UTF_8)
        assertTrue(text.contains("--test-boundary-123"))
        assertTrue(text.contains("Content-Disposition: form-data; name=\"image\"; filename=\"outfit.jpg\""))
        assertTrue(text.contains("Content-Type: image/jpeg"))
        assertTrue(text.contains("--test-boundary-123--"))
    }

    @Test
    fun multipartBodyContainsImageData() {
        val image = ByteArray(256) { 0xAB.toByte() }
        val body = buildMultipartBody("test-boundary", "image", "test.jpg", "image/jpeg", image)
        assertTrue(indexOf(body, image) >= 0)
    }

    @Test
    fun okHttpPartUsesTheContract() {
        val part = imagePart(byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte()))
        val disposition = part.headers?.get("Content-Disposition").orEmpty()
        assertTrue(disposition.contains("name=\"$IMAGE_FIELD\""))
        assertTrue(disposition.contains("filename=\"$IMAGE_FILE_NAME\""))
        assertEquals(IMAGE_MIME, part.body.contentType()?.toString())
    }

    private fun indexOf(haystack: ByteArray, needle: ByteArray): Int {
        if (needle.isEmpty()) return 0
        outer@ for (i in 0..haystack.size - needle.size) {
            for (j in needle.indices) {
                if (haystack[i + j] != needle[j]) continue@outer
            }
            return i
        }
        return -1
    }
}

class InviteAndLimitTest {
    @Test
    fun formattingMatchesTheClosedTestCode() {
        assertEquals("HECH7KQ2M9XA", InviteCode.normalized("hech 7kq2-m9xa"))
        assertEquals("HECH-7KQ2-M9XA", InviteCode.formatted("hech 7kq2-m9xa"))
        assertEquals("HECH-7KQ2-M9XA", InviteCode.formatted("HECH-7KQ2-M9XA"))
        assertTrue(InviteCode.isComplete("HECH-7KQ2-M9XA"))
        assertFalse(InviteCode.isComplete("HECH-7KQ2"))
        assertEquals("HECH-7KQ2", InviteCode.formatted("hech7kq2extra").take(9))
    }

    @Test
    fun limitMessagesOnlyForKnown429Bodies() {
        assertEquals(LimitKind.DAILY_SESSIONS, limitKind(429, "daily session limit reached"))
        assertEquals(LimitKind.SPENDING, limitKind(429, "spending limit"))
        assertNull(limitKind(429, "too many requests"))
        assertNull(limitKind(401, "daily session limit"))
        assertNull(limitKind(500, "spending limit"))
    }

    @Test
    fun priceRangeAndHexMatchTheIosHelpers() {
        assertEquals("\$700\u20131,200 MXN", mxnRangeLabel(700.0, 1200.0))
        assertEquals("\$500 MXN", mxnRangeLabel(500.0, 500.0))
        assertNull(mxnRangeLabel(null, null))
        assertTrue(mxnRangeLabel(300.0, null)!!.endsWith("\$300 MXN"))
        assertTrue(mxnRangeLabel(null, 1000.0)!!.endsWith("\$1,000 MXN"))

        val rgb = parseHexColor("#B87D4F")
        assertNotNull(rgb)
        assertEquals(184.0 / 255, rgb!!.red, 0.0001)
        assertNotNull(parseHexColor("FFFFFF"))
        assertNull(parseHexColor("#zzzzzz"))
        assertNull(parseHexColor(null))
    }
}

class ChatRequestEncodingTest {
    @Test
    fun oneScreenSendsOccasionAndBudgetTogether() {
        val request = ChatRequest(
            type = "ui_action",
            values = mapOf("occasion" to "boda_dia", "budget" to "3500"),
        )
        val json = jsonObject(request)
        assertEquals("ui_action", json.string("type"))
        val values = json.getValue("values").jsonObject
        assertEquals("boda_dia", values.string("occasion"))
        assertEquals("3500", values.string("budget"))
        assertFalse(json.containsKey("component_id"))
        assertFalse(json.containsKey("value"))
    }

    @Test
    fun locationIsSentWithTheDeviceFields() {
        val request = ChatRequest(
            type = "button_response",
            optionId = "boda",
            location = DeviceLocation(19.4194, -99.1616, "Roma Norte, Ciudad de México"),
        )
        val json = jsonObject(request)
        val location = json.getValue("location").jsonObject
        assertEquals(19.4194, location.getValue("lat").jsonPrimitive.double, 0.00001)
        assertEquals(-99.1616, location.getValue("lng").jsonPrimitive.double, 0.00001)
        assertEquals("Roma Norte, Ciudad de México", location.string("label"))
        assertEquals("boda", json.string("option_id"))
    }

    @Test
    fun locationIsOmittedWhenUnknown() {
        val json = jsonObject(ChatRequest(type = "image", imageUrl = "https://x/y.jpg"))
        assertFalse(json.containsKey("location"))
        assertEquals("https://x/y.jpg", json.string("image_url"))
    }

    @Test
    fun uiActionRequestEncodesSnakeCase() {
        val json = jsonObject(ChatRequest(type = "ui_action", componentId = "budget", value = "2500"))
        assertEquals("ui_action", json.string("type"))
        assertEquals("budget", json.string("component_id"))
        assertEquals("2500", json.string("value"))
    }

    @Test
    fun ideaSelectionRequestEncodesSnakeCase() {
        val json = jsonObject(
            ChatRequest(
                type = "idea_selection",
                selectedIdeas = listOf("idea_1", "idea_3"),
                text = "más casual",
            ),
        )
        assertEquals("idea_selection", json.string("type"))
        assertEquals(listOf("idea_1", "idea_3"), json.getValue("selected_ideas").jsonArray.map { it.jsonPrimitive.content })
        assertEquals("más casual", json.string("text"))
        assertFalse(json.containsKey("image_url"))
    }

    private fun jsonObject(request: ChatRequest): JsonObject =
        HechuraJson.parseToJsonElement(HechuraJson.encodeToString(ChatRequest.serializer(), request)).jsonObject

    private fun JsonObject.string(key: String) = getValue(key).jsonPrimitive.content
}

class UiComponentDecodingTest {
    @Test
    fun decodesEnvelope() {
        val response = decode(response(ui = "[]", inputMode = "ui"))
        assertEquals(1, response.uiVersion)
        assertEquals("Hola en voz alta", response.speech)
        assertEquals(InputMode.UI, response.inputMode)
        assertEquals(emptyList<UIComponent>(), response.ui)
    }

    @Test
    fun missingUiIsNull() {
        val response = HechuraJson.decodeFromString<ChatResponse>(
            """{"session_id":"s","phase":"p","turn":1,"message":"m","input_mode":"none","is_final":false}""",
        )
        assertNull(response.ui)
        assertNull(response.speech)
    }

    @Test
    fun decodesText() {
        val ui = decodeUi("""[{"type":"text","role":"stylist","text":"Hola"},{"type":"text","role":"weird","text":"x"}]""")
        val a = (ui[0] as UIComponent.Text).component
        val b = (ui[1] as UIComponent.Text).component
        assertEquals(TextRole.STYLIST, a.role)
        assertEquals("Hola", a.text)
        assertEquals(TextRole.BODY, b.role)
    }

    @Test
    fun decodesChips() {
        val ui = decodeUi(
            """[{"type":"chips","id":"occasion","select":"single","allow_voice":true,"options":[{"id":"boda_dia","label":"Boda de día"}]}]""",
        )
        val chips = (ui[0] as UIComponent.Chips).component
        assertEquals("occasion", chips.id)
        assertEquals(true, chips.allowVoice)
        assertEquals("boda_dia", chips.options.first().id)
        assertEquals("chips:occasion", ui[0].id)
    }

    @Test
    fun decodesSlider() {
        val ui = decodeUi(
            """[{"type":"slider","id":"budget","label":"Presupuesto","min":500,"max":10000,"step":100,"default":2500,"unit":"MXN","profile_field":"budget_mxn"}]""",
        )
        val slider = (ui[0] as UIComponent.Slider).component
        assertEquals(500.0, slider.min, 0.0)
        assertEquals(10000.0, slider.max, 0.0)
        assertEquals(100.0, slider.step)
        assertEquals(2500.0, slider.defaultValue)
        assertEquals("MXN", slider.unit)
        assertEquals("budget_mxn", slider.profileField)
    }

    @Test
    fun decodesPalette() {
        val ui = decodeUi(
            """[{"type":"palette","swatches":[{"hex":"#1F2A44","name":"Azul marino"}],"avoid":[{"hex":"#000000","name":"Negro"}],"note":"Nota"}]""",
        )
        val palette = (ui[0] as UIComponent.Palette).component
        assertEquals("#1F2A44", palette.swatches.first().hex)
        assertEquals("Negro", palette.avoid?.first()?.name)
        assertEquals("Nota", palette.note)
    }

    @Test
    fun decodesSteps() {
        val ui = decodeUi(
            """[{"type":"steps","items":[{"title":"Saco","detail":"Azul","product_ids":["p_1"]},{"title":"Cinturón"}]}]""",
        )
        val steps = (ui[0] as UIComponent.Steps).component
        assertEquals(2, steps.items.size)
        assertEquals(listOf("p_1"), steps.items[0].productIds)
        assertNull(steps.items[1].detail)
    }

    @Test
    fun decodesProductCard() {
        val ui = decodeUi(
            """[{"type":"product_card","product_id":"p_1","title":"Camisa","price_mxn":740,"store":"H&M","image_url":"https://x/y.jpg","link":"https://x","nearby":{"name":"H&M Reforma","distance_m":450}}]""",
        )
        val card = (ui[0] as UIComponent.ProductCard).component
        assertEquals("p_1", card.productId)
        assertEquals(740.0, card.priceMxn)
        assertEquals("H&M", card.store)
        assertEquals("H&M Reforma", card.nearby?.name)
        assertEquals(450.0, card.nearby?.distanceM)
    }

    @Test
    fun decodesBudgetBar() {
        val ui = decodeUi("""[{"type":"budget_bar","total_mxn":2247,"budget_mxn":2500,"label":"Total aproximado"}]""")
        val bar = (ui[0] as UIComponent.BudgetBar).component
        assertEquals(2247.0, bar.totalMxn, 0.0)
        assertEquals(2500.0, bar.budgetMxn)
        assertEquals("Total aproximado", bar.label)
    }

    @Test
    fun unknownTypeIsTolerated() {
        val ui = decodeUi("""[{"type":"hologram","foo":1},{"type":"text","role":"body","text":"ok"}]""")
        assertEquals(2, ui.size)
        assertEquals("hologram", (ui[0] as UIComponent.Unknown).type)
    }

    @Test
    fun malformedElementDoesNotDropTheOthers() {
        val ui = decodeUi(
            """
            [{"type":"text","role":"body","text":"a"},
             {"type":"slider","id":"budget"},
             "garbage",
             {"no_type":true},
             {"type":"budget_bar","total_mxn":10}]
            """.trimIndent(),
        )
        assertEquals(2, ui.size)
        assertTrue(ui[0] is UIComponent.Text)
        assertTrue(ui[1] is UIComponent.BudgetBar)
    }

    private fun decodeUi(ui: String): List<UIComponent> = decode(response(ui)).ui!!

    private fun decode(json: String) = HechuraJson.decodeFromString<ChatResponse>(json)

    private fun response(ui: String, inputMode: String = "buttons") = """
        {"session_id":"s1","phase":"discovery","turn":1,"message":"Hola","input_mode":"$inputMode",
         "options":[],"is_final":false,"ui_version":1,"speech":"Hola en voz alta","ui":$ui}
        """.trimIndent()
}

class StyleDirectionDecodingTest {
    @Test
    fun decodesRealPreviewResponse() {
        val response = HechuraJson.decodeFromString<ChatResponse>(realPreview)
        assertEquals(InputMode.PREVIEW, response.inputMode)
        assertEquals("preview", response.phase)
        assertFalse(response.isFinal)
        val direction = response.direction!!
        assertEquals(1, direction.round)
        assertNotNull(direction.createdAt)
        val brief = direction.brief!!
        assertTrue(brief.summary.isNotEmpty())
        assertNull(brief.colorSeason)
        assertEquals(5, brief.palette.size)
        assertEquals("Verde botella", brief.palette.first().name)
        assertEquals(2, brief.avoid.size)
        assertFalse(brief.avoid.first().why.isNullOrEmpty())
        assertFalse(brief.silhouette.isNullOrEmpty())
        assertEquals(listOf("idea_1", "idea_2", "idea_3", "idea_4", "idea_5"), direction.ideas.map { it.id })
        val first = direction.ideas[0]
        assertEquals("upper_body", first.slot)
        assertEquals(listOf("lino"), first.textures)
        assertEquals("recta, sin ajustar", first.fit)
        assertEquals(700.0, first.priceMinMxn)
        assertEquals(1200.0, first.priceMaxMxn)
        assertEquals("Etsy", first.reference!!.store)
        assertTrue(first.reference.thumbnail!!.startsWith("https://"))
        assertNull(direction.ideas[4].reference)
    }

    @Test
    fun ideasAreGroupedBySlot() {
        val groups = HechuraJson.decodeFromString<ChatResponse>(realPreview).direction!!.ideasBySlot
        assertEquals(listOf("upper_body", "lower_body", "accessory"), groups.map { it.slot })
        assertEquals(listOf("idea_1", "idea_2"), groups[0].ideas.map { it.id })
        assertEquals(listOf("idea_4", "idea_5"), groups[2].ideas.map { it.id })
    }

    @Test
    fun echoedSelectionAndCommentSurviveThePreview() {
        val json = """
            {"session_id":"s","phase":"preview","turn":4,"message":"Elige","input_mode":"preview","is_final":false,
             "direction":{"ideas":[{"id":"idea_1","slot":"upper_body","garment":"Polo"}],
              "selected":["idea_1"],"rejected":["idea_2"],"feedback":"más casual","round":2}}
            """.trimIndent()
        val direction = HechuraJson.decodeFromString<ChatResponse>(json).direction!!
        assertEquals(listOf("idea_1"), direction.selected)
        assertEquals(listOf("idea_2"), direction.rejected)
        assertEquals("más casual", direction.feedback)
        assertEquals(2, direction.round)
    }

    @Test
    fun garmentTypeIsTheFixedFieldForTheSilhouette() {
        val json = """
            {"session_id":"s","phase":"preview","turn":3,"message":"Elige","input_mode":"preview","is_final":false,
             "direction":{"ideas":[{"id":"idea_1","slot":"lower_body","garment":"Pantalón","garment_type":"chino"}]}}
            """.trimIndent()
        val idea = HechuraJson.decodeFromString<ChatResponse>(json).direction!!.ideas.single()
        assertEquals("chino", idea.garmentType)
        val item = HechuraJson.decodeFromString<org.hechura.app.model.ShoppingItemDto>(
            """{"slot":"outerwear","description":"Saco","garment_type":"blazer","products":[]}""",
        )
        assertEquals("blazer", item.garmentType)
    }

    @Test
    fun outfitRowsComeInShirtPantsJacketOrder() {
        val groups = HechuraJson.decodeFromString<ChatResponse>(nineIdeas()).direction!!.ideasBySlot
        assertEquals(listOf("upper_body", "lower_body", "outerwear"), groups.map { it.slot })
        assertEquals(listOf(3, 3, 3), groups.map { it.ideas.size })
        assertEquals(listOf("idea_7", "idea_8", "idea_9"), groups[2].ideas.map { it.id })
    }

    @Test
    fun partialPayloadNeverBreaksTheChat() {
        val json = """
            {"session_id":"s","phase":"preview","turn":1,"message":"Hola","input_mode":"preview","is_final":false,
             "direction":{
               "brief":{"palette":[{"name":"Azul"},{"name":"Gris","hex":""}]},
               "ideas":[
                 {"id":"idea_1","slot":"outerwear","garment":"Chamarra"},
                 {"slot":"lower_body"},
                 {"id":"idea_2","slot":"upper_body","garment":"Playera","colors":[{"name":"Blanco"}],
                  "price_min_mxn":"barato","reference":{"title":"sin precio"}}
               ]
             }}
            """.trimIndent()
        val direction = HechuraJson.decodeFromString<ChatResponse>(json).direction!!
        assertEquals(1, direction.round)
        assertEquals("", direction.brief?.summary)
        assertTrue(direction.brief!!.palette.all { it.rgb == null })
        assertEquals(listOf("idea_1", "idea_2"), direction.ideas.map { it.id })
        assertNull(direction.ideas[1].priceMinMxn)
        assertNull(direction.ideas[1].reference)
        assertEquals(listOf("upper_body", "outerwear"), direction.ideasBySlot.map { it.slot })
    }

    private fun nineIdeas(): String {
        val rows = listOf(
            "upper_body" to listOf("Camisa oxford", "Camisa de lino", "Polo de punto"),
            "lower_body" to listOf("Chino recto", "Pantalón de lino", "Chino slim"),
            "outerwear" to listOf("Blazer de punto", "Chamarra de mezclilla", "Saco de lino"),
        )
        val ideas = mutableListOf<String>()
        rows.forEach { (slot, garments) ->
            garments.forEach { garment ->
                val id = "idea_${ideas.size + 1}"
                ideas += """{"id":"$id","slot":"$slot","garment":"$garment","colors":[{"name":"Azul marino","hex":"#1F2A44"}],"textures":["algodón"],"why":"Te favorece","price_min_mxn":500,"price_max_mxn":900}"""
            }
        }
        return """{"session_id":"s","phase":"preview","turn":3,"message":"Elige","input_mode":"preview","options":[],"is_final":false,"direction":{"brief":{"summary":"Tonos fríos.","palette":[{"name":"Azul marino","hex":"#1F2A44"}]},"ideas":[${ideas.joinToString(",")}],"round":1}}"""
    }
}

class SavedLooksStoreTest {
    @Test
    fun addReplacesSameNameAndKeepsPurchasesNewestFirst() {
        val dir = File(createTempDir(), "looks")
        val store = SavedLooksStore(dir)
        store.add(sample("s1", "Lino", purchased = setOf("p1")))
        store.add(sample("s1", "Olivo"))
        store.add(sample("s1", "Lino", purchased = setOf("p2")))
        assertEquals(listOf("Lino", "Olivo"), store.looks.value.map { it.name })
        assertEquals(setOf("p1", "p2"), store.looks.value.first().purchased)
        assertTrue(store.isSaved("s1", "Lino"))

        val reloaded = SavedLooksStore(dir)
        assertEquals(listOf("Lino", "Olivo"), reloaded.looks.value.map { it.name })
        assertEquals(setOf("p1", "p2"), reloaded.looks.value.first().purchased)

        reloaded.remove(reloaded.looks.value.first().id)
        assertEquals(listOf("Olivo"), reloaded.looks.value.map { it.name })
    }

    private fun sample(sessionId: String, name: String, purchased: Set<String> = emptySet()) = SavedLook(
        sessionId = sessionId,
        savedAt = Instant.parse("2026-10-12T19:54:25Z"),
        name = name,
        description = name,
        pieces = emptyList(),
        products = listOf(
            ProductDto(id = "p1", title = "Camisa", store = "H&M", price = 100.0, currency = "MXN"),
        ),
        stores = emptyList(),
        totalMxn = 100.0,
        purchased = purchased,
        source = SavedLookSource.LOOK,
    )

    private fun createTempDir(): File = kotlin.io.path.createTempDirectory("hechura").toFile()
}

private val realPreview = """
{
 "session_id": "prev_37a9503f3fe5",
 "phase": "preview",
 "turn": 3,
 "message": "Con ${'$'}2,000, te propongo prendas clave.",
 "input_mode": "preview",
 "options": [],
 "is_final": false,
 "location_known": false,
 "direction": {
  "brief": {
   "summary": "Por tu silueta natural y tu tono Deep Autumn, los cortes fluidos te van.",
   "palette": [
    {"name": "Verde botella", "hex": "#3E5641"},
    {"name": "Caramelo", "hex": "#B87D4F"},
    {"name": "Mostaza oscuro", "hex": "#D4A017"},
    {"name": "Terracota", "hex": "#CC6B49"},
    {"name": "Beige cálido", "hex": "#D4C4A6"}
   ],
   "avoid": [
    {"name": "Negro puro", "hex": "#000000", "why": "Apaga tu tono cálido y profundo"},
    {"name": "Blanco frío", "hex": "#FFFFFF", "why": "Puede verse demasiado contrastante con tu piel"}
   ],
   "silhouette": "Cortes rectos o ligeramente estructurados, pero nunca ajustados."
  },
  "ideas": [
   {
    "id": "idea_1",
    "slot": "upper_body",
    "garment": "Camisa de lino manga larga",
    "colors": [{"name": "Verde botella", "hex": "#3E5641"}],
    "textures": ["lino"],
    "fit": "recta, sin ajustar",
    "why": "El lino es fresco.",
    "price_min_mxn": 700,
    "price_max_mxn": 1200,
    "reference": {
     "id": "p_61b3d6ea8c87",
     "title": "Camisa de lino verde botella",
     "store": "Etsy",
     "price": 1172.73,
     "currency": "MXN",
     "link": "https://www.etsy.com/listing/1",
     "thumbnail": "https://encrypted-tbn3.gstatic.com/shopping?q=tbn:example",
     "source_id": "5891231585818357234",
     "rating": 4.6,
     "reviews": 1
    }
   },
   {
    "id": "idea_2",
    "slot": "upper_body",
    "garment": "Polo de algodón orgánico",
    "colors": [{"name": "Terracota", "hex": "#CC6B49"}],
    "textures": ["algodón orgánico"],
    "fit": "slim sin ajustar",
    "why": "Un polo en estos tonos.",
    "price_min_mxn": 500,
    "price_max_mxn": 900
   },
   {
    "id": "idea_3",
    "slot": "lower_body",
    "garment": "Chinos de algodón",
    "colors": [{"name": "Beige cálido", "hex": "#D4C4A6"}],
    "textures": ["algodón grueso"],
    "fit": "recto",
    "why": "Los chinos en beige.",
    "price_min_mxn": 600,
    "price_max_mxn": 1000
   },
   {
    "id": "idea_4",
    "slot": "accessory",
    "garment": "Cinturón de cuero",
    "colors": [{"name": "Caramelo", "hex": "#B87D4F"}],
    "textures": ["cuero liso"],
    "fit": "estándar",
    "why": "Un cinturón en tono caramelo.",
    "price_min_mxn": 300,
    "price_max_mxn": 600
   },
   {
    "id": "idea_5",
    "slot": "accessory",
    "garment": "Reloj minimalista",
    "colors": [{"name": "Plateado", "hex": "#A8A9AD"}],
    "textures": ["metal"],
    "fit": "estándar",
    "why": "Un reloj con correa de cuero.",
    "price_min_mxn": 500,
    "price_max_mxn": 1000
   }
  ],
  "round": 1,
  "created_at": "2026-10-12T19:54:25.201833-06:00"
 }
}
""".trimIndent()
