package be.rikdepeuter.bingel

import android.Manifest
import android.annotation.SuppressLint
import android.app.DownloadManager
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.SystemClock
import android.util.Log
import android.view.View
import android.webkit.CookieManager
import android.webkit.URLUtil
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.ProgressBar
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.core.view.isVisible

class MainActivity : AppCompatActivity() {

    private lateinit var webView: WebView
    private lateinit var progress: ProgressBar
    private lateinit var errorView: View

    private var filePathCallback: ValueCallback<Array<Uri>>? = null
    private var pendingDownload: PendingDownload? = null
    private var blockedDialog: AlertDialog? = null
    private var lastBackPress = 0L
    private var mainFrameFailed = false

    private val fileChooser =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            filePathCallback?.onReceiveValue(
                WebChromeClient.FileChooserParams.parseResult(result.resultCode, result.data)
            )
            filePathCallback = null
        }

    private val storagePermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            val download = pendingDownload
            pendingDownload = null
            if (granted && download != null) startDownload(download) else if (download != null) {
                toast(getString(R.string.download_failed))
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        webView = findViewById(R.id.webView)
        progress = findViewById(R.id.progress)
        errorView = findViewById(R.id.errorView)
        findViewById<Button>(R.id.retryButton).setOnClickListener { retry() }

        applyInsets()
        hideSystemBars()
        setupWebView()
        setupBackButton()

        if (savedInstanceState == null || webView.restoreState(savedInstanceState) == null) {
            webView.loadUrl(AllowedHosts.START_URL)
        }
    }

    /** Houd de inhoud weg van camera-uitsparingen; de systeembalken zelf zijn verborgen. */
    private fun applyInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.root)) { view, insets ->
            val cutout = insets.getInsets(
                WindowInsetsCompat.Type.displayCutout() or WindowInsetsCompat.Type.ime()
            )
            view.setPadding(cutout.left, cutout.top, cutout.right, cutout.bottom)
            insets
        }
    }

    private fun hideSystemBars() {
        WindowCompat.getInsetsController(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideSystemBars()
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun setupWebView() {
        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            @Suppress("DEPRECATION")
            databaseEnabled = true
            mediaPlaybackRequiresUserGesture = false
            loadWithOverviewMode = true
            useWideViewPort = true
            builtInZoomControls = false
            displayZoomControls = false
            setSupportMultipleWindows(false) // window.open / target=_blank in dezelfde WebView
            javaScriptCanOpenWindowsAutomatically = false
            allowFileAccess = false
            allowContentAccess = false
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            cacheMode = WebSettings.LOAD_DEFAULT
        }

        CookieManager.getInstance().apply {
            setAcceptCookie(true)
            setAcceptThirdPartyCookies(webView, true)
        }

        webView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(
                view: WebView,
                request: WebResourceRequest
            ): Boolean {
                // Iframes (captcha, ingesloten oefeningen) laten we met rust.
                if (!request.isForMainFrame) return false
                val url = request.url.toString()
                if (AllowedHosts.isAllowed(url)) return false
                Log.i(TAG, "Geblokkeerd: $url")
                showBlocked()
                return true
            }

            override fun onPageStarted(view: WebView, url: String?, favicon: Bitmap?) {
                mainFrameFailed = false
            }

            override fun onPageFinished(view: WebView, url: String?) {
                errorView.isVisible = mainFrameFailed
                CookieManager.getInstance().flush()
            }

            override fun onReceivedError(
                view: WebView,
                request: WebResourceRequest,
                error: WebResourceError
            ) {
                if (request.isForMainFrame) {
                    Log.w(TAG, "Laadfout ${error.errorCode}: ${error.description} (${request.url})")
                    mainFrameFailed = true
                    errorView.isVisible = true
                }
            }
        }

        webView.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView, newProgress: Int) {
                progress.progress = newProgress
                progress.isVisible = newProgress < 100
            }

            override fun onShowFileChooser(
                webView: WebView,
                callback: ValueCallback<Array<Uri>>,
                params: FileChooserParams
            ): Boolean {
                filePathCallback?.onReceiveValue(null)
                filePathCallback = callback
                return try {
                    fileChooser.launch(params.createIntent())
                    true
                } catch (e: Exception) {
                    Log.w(TAG, "Geen bestandskiezer", e)
                    filePathCallback = null
                    toast(getString(R.string.no_file_picker))
                    false
                }
            }
        }

        webView.setDownloadListener { url, userAgent, contentDisposition, mimeType, _ ->
            val download = PendingDownload(url, userAgent, contentDisposition, mimeType)
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q &&
                ContextCompat.checkSelfPermission(this, Manifest.permission.WRITE_EXTERNAL_STORAGE)
                != PackageManager.PERMISSION_GRANTED
            ) {
                pendingDownload = download
                storagePermission.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
            } else {
                startDownload(download)
            }
        }
    }

    private fun startDownload(d: PendingDownload) {
        val uri = d.url.toUri()
        if (uri.scheme != "http" && uri.scheme != "https") {
            // blob:/data:-URL's kan de DownloadManager niet ophalen.
            Log.w(TAG, "Download niet ondersteund: ${d.url.take(80)}")
            toast(getString(R.string.download_failed))
            return
        }
        try {
            val fileName = URLUtil.guessFileName(d.url, d.contentDisposition, d.mimeType)
            val request = DownloadManager.Request(uri).apply {
                setMimeType(d.mimeType)
                CookieManager.getInstance().getCookie(d.url)?.let { addRequestHeader("Cookie", it) }
                addRequestHeader("User-Agent", d.userAgent)
                setTitle(fileName)
                setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName)
            }
            getSystemService(DownloadManager::class.java).enqueue(request)
            toast(getString(R.string.download_started, fileName))
        } catch (e: Exception) {
            Log.w(TAG, "Download mislukt", e)
            toast(getString(R.string.download_failed))
        }
    }

    private fun showBlocked() {
        if (blockedDialog?.isShowing == true) return
        blockedDialog = AlertDialog.Builder(this)
            .setIcon(R.mipmap.ic_launcher)
            .setTitle(R.string.blocked_title)
            .setMessage(R.string.blocked_message)
            .setPositiveButton(R.string.ok, null)
            .show()
    }

    private fun setupBackButton() {
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                when {
                    errorView.isVisible && webView.canGoBack() -> {
                        errorView.isVisible = false
                        webView.goBack()
                    }
                    webView.canGoBack() -> webView.goBack()
                    SystemClock.elapsedRealtime() - lastBackPress < BACK_EXIT_WINDOW_MS -> finish()
                    else -> {
                        lastBackPress = SystemClock.elapsedRealtime()
                        toast(getString(R.string.press_back_again))
                    }
                }
            }
        })
    }

    private fun retry() {
        errorView.isVisible = false
        val current = webView.url
        if (current.isNullOrBlank() || current == "about:blank") {
            webView.loadUrl(AllowedHosts.START_URL)
        } else {
            webView.reload()
        }
    }

    private fun toast(text: String) = Toast.makeText(this, text, Toast.LENGTH_SHORT).show()

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        webView.saveState(outState)
    }

    override fun onResume() {
        super.onResume()
        webView.onResume()
    }

    override fun onPause() {
        webView.onPause()
        CookieManager.getInstance().flush()
        super.onPause()
    }

    override fun onDestroy() {
        blockedDialog?.dismiss()
        webView.destroy()
        super.onDestroy()
    }

    private data class PendingDownload(
        val url: String,
        val userAgent: String,
        val contentDisposition: String?,
        val mimeType: String?
    )

    private companion object {
        const val TAG = "BingelApp"
        const val BACK_EXIT_WINDOW_MS = 2000L
    }
}
