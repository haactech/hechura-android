package org.hechura.app

import org.hechura.app.domain.MerchantLinkKind
import org.hechura.app.domain.merchantLink
import org.hechura.app.domain.merchantLinkProps
import org.hechura.app.model.NearbyStoreRef
import org.hechura.app.model.ProductDto
import org.hechura.app.model.StoreDto
import org.hechura.app.model.garmentPlace
import org.hechura.app.model.lookPiecePlace
import org.hechura.app.model.storeAddress
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class MerchantLinkTest {
    @Test
    fun httpLinksOpenAndGoogleHostsAreNotTheStore() {
        assertEquals(MerchantLinkKind.DIRECT_STORE, merchantLink("https://www.liverpool.com.mx/tienda/pdp/camisa/1")?.kind)
        assertEquals(MerchantLinkKind.DIRECT_STORE, merchantLink(" http://hm.com/p/1 ")?.kind)
        assertEquals("http://hm.com/p/1", merchantLink(" http://hm.com/p/1 ")?.url)
        assertEquals(MerchantLinkKind.GOOGLE, merchantLink("https://www.google.com/search?tbm=shop&q=camisa")?.kind)
        assertEquals(MerchantLinkKind.GOOGLE, merchantLink("https://shopping.google.com/product/1")?.kind)
        assertEquals(MerchantLinkKind.GOOGLE, merchantLink("https://GOOGLE.COM/shopping")?.kind)
        // Same host rule as iOS: a country Google host is not "*.google.com".
        assertEquals(MerchantLinkKind.DIRECT_STORE, merchantLink("https://www.google.com.mx/search?tbm=shop&q=camisa")?.kind)
    }

    @Test
    fun anythingThatIsNotAnHttpPageStaysClosed() {
        assertNull(merchantLink(null))
        assertNull(merchantLink("  "))
        assertNull(merchantLink("javascript:alert(1)"))
        assertNull(merchantLink("ftp://tienda.example/p"))
        assertNull(merchantLink("www.hm.com/p"))
        assertNull(merchantLink("https://"))
        assertNull(merchantLink("https:///sin-host"))
    }

    @Test
    fun eventPropsCarryTheLinkKindAndSkipABlankProduct() {
        assertEquals(
            mapOf("link_kind" to "direct_store", "product_id" to "p_1"),
            merchantLinkProps(" p_1 ", MerchantLinkKind.DIRECT_STORE),
        )
        val google = merchantLinkProps(" ", MerchantLinkKind.GOOGLE)
        assertEquals("google", google["link_kind"])
        assertFalse(google.containsKey("product_id"))
        assertFalse(merchantLinkProps("has space", MerchantLinkKind.DIRECT_STORE).containsKey("product_id"))
    }

    @Test
    fun addressComesFromTheMatchingStoreOnly() {
        val stores = listOf(
            store("hm-reforma", "H&M Reforma", "Av. Reforma 222"),
            store("sears", "Sears Centro", "Av. Juárez 83"),
        )
        assertEquals("Av. Reforma 222", storeAddress(stores, "hm-reforma", "H&M"))
        assertEquals("Av. Juárez 83", storeAddress(stores, null, "sears centro"))
        assertEquals("Av. Reforma 222", storeAddress(stores, "missing-id", "H&M Reforma"))
        assertNull(storeAddress(stores, "missing-id", "Liverpool"))
        assertNull(storeAddress(emptyList(), "hm-reforma", "H&M Reforma"))
        val blank = store("blank", "Sin calle", "  ")
        assertNull(storeAddress(stores + blank, "blank", "Sin calle"))
    }

    @Test
    fun placeUsesTheStreetThenABranchAndNeverRepeatsTheBrand() {
        assertEquals("Av. Juárez 83", garmentPlace("Sears", "Av. Juárez 83", "Sears Centro"))
        assertEquals("H&M Reforma", garmentPlace("H&M", null, "H&M Reforma"))
        assertNull(garmentPlace("H&M", null, "H&M"))
        assertNull(garmentPlace("  ", "  ", null))
    }

    @Test
    fun lookPiecePlaceJoinsTheProductAndDoesNotInventAStore() {
        val product = ProductDto(
            id = "p1",
            title = "Camisa",
            store = "H&M",
            price = 740.0,
            currency = "MXN",
            nearbyStore = NearbyStoreRef(placeId = "hm-reforma", name = "H&M Reforma", distanceM = 450),
        )
        val stores = listOf(store("hm-reforma", "H&M Reforma", "Av. Reforma 222"))
        assertEquals("Av. Reforma 222", lookPiecePlace("p1", null, listOf(product), stores))
        assertEquals("H&M Reforma", lookPiecePlace("p1", "H&M", listOf(product), emptyList()))
        assertNull(lookPiecePlace("missing", null, listOf(product), stores))
        assertNull(lookPiecePlace(null, null, emptyList(), emptyList()))
    }

    private fun store(id: String, name: String, address: String) = StoreDto(
        placeId = id,
        name = name,
        address = address,
        lat = 19.43,
        lng = -99.13,
        distanceM = 400,
    )
}
