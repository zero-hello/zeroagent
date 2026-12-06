package me.rerere.zeroagent.ui.activity

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import me.rerere.zeroagent.RouteActivity
import me.rerere.zeroagent.data.google.ConnectorRegistry
import org.koin.android.ext.android.inject

class GoogleConnectorRedirectActivity : ComponentActivity() {
    private val registry: ConnectorRegistry by inject()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val callback = intent.data
        if (intent.action != Intent.ACTION_VIEW || callback == null) {
            finish()
            return
        }
        lifecycleScope.launch {
            try {
                if (registry.finish(callback)) {
                    startActivity(Intent(this@GoogleConnectorRedirectActivity, RouteActivity::class.java).apply {
                        addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                        putExtra(EXTRA_OPEN_SETTINGS, true)
                    })
                }
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                registry.reportFailure()
            } finally {
                finish()
            }
        }
    }

    companion object {
        const val EXTRA_OPEN_SETTINGS = "open_google_connectors"
    }
}
