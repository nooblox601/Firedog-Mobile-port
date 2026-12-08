package com.example

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.webkit.ValueCallback
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import com.example.engine.BrowserWebViewPool
import com.example.ui.BrowserViewModel
import com.example.ui.FiredogApp

class MainActivity : ComponentActivity() {

    private val viewModel: BrowserViewModel by viewModels()
    private lateinit var webViewPool: BrowserWebViewPool
    private var pendingFilePathCallback: ValueCallback<Array<Uri>>? = null

    private val filePickerLauncher = registerForActivityResult(
        ActivityResultContracts.GetMultipleContents()
    ) { uris ->
        val callback = pendingFilePathCallback
        pendingFilePathCallback = null
        if (uris.isNotEmpty()) {
            callback?.onReceiveValue(uris.toTypedArray())
        } else {
            callback?.onReceiveValue(null)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        webViewPool = BrowserWebViewPool(this, viewModel)
        viewModel.attachWebViewPool(webViewPool)
        viewModel.fileChooserHandler = { callback, acceptTypes ->
            pendingFilePathCallback?.onReceiveValue(null)
            pendingFilePathCallback = callback
            val mime = acceptTypes?.firstOrNull()?.takeIf { it.isNotBlank() } ?: "*/*"
            filePickerLauncher.launch(mime)
            true
        }

        handleIncomingIntent(intent)

        setContent {
            FiredogApp(
                viewModel = viewModel,
                webViewPool = webViewPool
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent?.action == Intent.ACTION_VIEW) {
            val url = intent.dataString
            if (!url.isNullOrBlank() && (url.startsWith("http://") || url.startsWith("https://"))) {
                viewModel.openUrl(url, inNewTab = true)
            }
        }
    }

    override fun onDestroy() {
        pendingFilePathCallback?.onReceiveValue(null)
        pendingFilePathCallback = null
        viewModel.detachWebViewPool()
        webViewPool.destroyAll()
        super.onDestroy()
    }
}
