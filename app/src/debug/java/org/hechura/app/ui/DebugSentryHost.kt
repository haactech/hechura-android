package org.hechura.app.ui

import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.sentry.Sentry
import org.hechura.app.BuildConfig
import org.hechura.app.R
import org.hechura.app.crash.sentryProbeReady
import org.hechura.app.ui.theme.HechuraColors
import org.hechura.app.ui.theme.SecondaryButton

/**
 * Debug-only Sentry probe. The release source set replaces this with an empty
 * composable, so the buttons and the test exception are not in the release APK.
 */
@Composable
fun DebugSentryHost() {
    val context = LocalContext.current
    var open by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf<String?>(null) }
    val missing = stringResource(R.string.sentry_debug_missing_dsn)
    val sent = stringResource(R.string.sentry_debug_sent)
    Column(
        Modifier
            .statusBarsPadding()
            .padding(12.dp)
            .fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            stringResource(R.string.sentry_debug_menu),
            color = HechuraColors.Brass,
            fontSize = 13.sp,
            modifier = Modifier
                .background(HechuraColors.Bg.copy(alpha = 0.85f))
                .clickable { open = !open }
                .padding(horizontal = 8.dp, vertical = 4.dp),
        )
        if (!open) return@Column
        Column(
            Modifier
                .background(HechuraColors.Surface)
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SecondaryButton(
                text = stringResource(R.string.sentry_debug_send),
                onClick = {
                    if (!sentryProbeReady(BuildConfig.SENTRY_DSN, Sentry.isEnabled())) {
                        notice = missing
                        Toast.makeText(context, missing, Toast.LENGTH_LONG).show()
                    } else {
                        Sentry.captureException(RuntimeException("Hechura Android Sentry test error")) { scope ->
                            scope.setTag("test", "true")
                        }
                        notice = sent
                        Toast.makeText(context, sent, Toast.LENGTH_LONG).show()
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            )
            SecondaryButton(
                text = stringResource(R.string.sentry_debug_crash),
                onClick = {
                    if (!sentryProbeReady(BuildConfig.SENTRY_DSN, Sentry.isEnabled())) {
                        notice = missing
                        Toast.makeText(context, missing, Toast.LENGTH_LONG).show()
                    } else {
                        Sentry.configureScope { scope -> scope.setTag("test", "true") }
                        Handler(Looper.getMainLooper()).post {
                            throw RuntimeException("Hechura Android Sentry uncaught test crash")
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            )
            Text(
                stringResource(R.string.sentry_debug_crash_hint),
                color = HechuraColors.TextTertiary,
                fontSize = 12.sp,
            )
            if (notice != null) {
                Text(notice!!, color = HechuraColors.TextSecondary, fontSize = 13.sp)
            }
        }
    }
}
