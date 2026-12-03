package org.hechura.app.ui

import android.content.Context
import org.hechura.app.R
import org.hechura.app.data.HechuraException
import org.hechura.app.domain.LimitKind
import org.hechura.app.domain.limitKind

fun Throwable.userFacing(context: Context, fallbackRes: Int): String {
    val server = this as? HechuraException.Server
    return when (server?.let { limitKind(it.status, it.body) }) {
        LimitKind.DAILY_SESSIONS -> context.getString(R.string.limit_daily_sessions)
        LimitKind.SPENDING -> context.getString(R.string.limit_spending)
        null -> context.getString(fallbackRes)
    }
}
