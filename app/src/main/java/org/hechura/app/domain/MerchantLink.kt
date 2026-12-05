package org.hechura.app.domain

import java.net.URI

/**
 * What kind of page a product link opens. Google Shopping is a search, not the
 * store's own page. The names match the iOS `link_kind` values the backend accepts.
 */
enum class MerchantLinkKind {
    DIRECT_STORE,
    GOOGLE,
    ;

    val wire: String
        get() = when (this) {
            DIRECT_STORE -> "direct_store"
            GOOGLE -> "google"
        }
}

data class MerchantLink(
    val url: String,
    val kind: MerchantLinkKind,
)

/**
 * An http(s) product URL, or null when the string is not a page we can open.
 * The host test matches iOS `isDirectStoreLink`: `google.com` and `*.google.com`
 * are Google Shopping. Anything else, including `google.com.mx`, is the store.
 */
fun merchantLink(raw: String?): MerchantLink? {
    val trimmed = raw?.trim().orEmpty()
    if (trimmed.isEmpty()) return null
    val uri = runCatching { URI(trimmed) }.getOrNull() ?: return null
    val scheme = uri.scheme?.lowercase() ?: return null
    if (scheme != "http" && scheme != "https") return null
    val host = uri.host?.lowercase()?.takeIf { it.isNotEmpty() } ?: return null
    val google = host == "google.com" || host.endsWith(".google.com")
    val kind = if (google) MerchantLinkKind.GOOGLE else MerchantLinkKind.DIRECT_STORE
    return MerchantLink(trimmed, kind)
}

/** Props for `merchant_link_opened`. A blank product id is omitted, never invented. */
fun merchantLinkProps(productId: String?, kind: MerchantLinkKind): Map<String, String> {
    val props = linkedMapOf("link_kind" to kind.wire)
    val id = productId?.trim().orEmpty()
    if (id.isNotEmpty() && id.none { it.isWhitespace() }) {
        props["product_id"] = id
    }
    return props
}
