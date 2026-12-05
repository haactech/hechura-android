package org.hechura.app.ui

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.browser.customtabs.CustomTabsIntent

/**
 * Opens the product page the API sent. A Custom Tab keeps the person in the app;
 * if this phone has no browser that supports tabs, the same URL opens in the browser.
 */
fun openMerchantUrl(context: Context, url: String) {
    val uri = Uri.parse(url)
    val tabs = CustomTabsIntent.Builder()
        .setShowTitle(true)
        .setShareState(CustomTabsIntent.SHARE_STATE_ON)
        .build()
    try {
        tabs.launchUrl(context, uri)
    } catch (_: ActivityNotFoundException) {
        val view = Intent(Intent.ACTION_VIEW, uri)
        if (context !is Activity) view.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(view)
    }
}
