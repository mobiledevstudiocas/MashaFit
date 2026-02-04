package com.masha.fit

import android.Manifest
import android.R.attr.height
import android.R.attr.width
import android.annotation.SuppressLint
import android.app.Activity
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.webkit.CookieManager
import android.webkit.WebView
import android.widget.FrameLayout
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {

    private lateinit var webView: WebView
    private lateinit var parentLayout: FrameLayout
    private var cursorView: CursorView? = null
    private val cursorSpeed = 30
    private val scrollSpeed = 40
    private val edgeThreshold = 80
    private val URL = "https://lk.masha.fit/pl/teach/control/lesson/view?id=254696590&editMode=0" // TODO убрать это

    private val handler = Handler(Looper.getMainLooper())
    private var autoScrollRunnable: Runnable? = null
    private var isAutoScrolling = false
    private var lastScrollDirection: ScrollDirection = ScrollDirection.NONE
    private var lastDpadDirection: ScrollDirection = ScrollDirection.NONE

    var enableCursorControl = true

    private val hasDpadOrRemote: Boolean by lazy {
        resources.configuration.navigation == android.content.res.Configuration.NAVIGATION_DPAD ||
                resources.configuration.navigation == android.content.res.Configuration.NAVIGATION_TRACKBALL ||
                packageManager.hasSystemFeature("android.hardware.type.television") ||
                packageManager.hasSystemFeature("android.software.leanback") ||
                isRemoteControlConnected()
    }

    @SuppressLint("SetJavaScriptEnabled", "ClickableViewAccessibility")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        requestedOrientation = if (hasDpadOrRemote) {
            ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
        } else {
            ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        }

        parentLayout = FrameLayout(this)
        setContentView(parentLayout)

        checkAndRequestNotificationPermission(this)

        webView = createWebView()
        parentLayout.addView(
            webView,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )

        if (enableCursorControl && hasDpadOrRemote) {
            addCursorView()
        }

        createNotificationChannel()
        webView.loadUrl(URL)

        WebViewSetuper.onPageLoaded = {
            onWebViewPageLoaded()
        }

        WebViewSetuper.onFullscreenClosed = { addCursorView() }
    }

    private fun addCursorView() {
        cursorView = CursorView(this).apply {
            setPosition(width / 2f, height / 2f)

            setOnTouchListener { _, event ->
                when (event.action) {
                    MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> {
                        setPosition(event.x, event.y)
                        handleTouchScroll(event.x, event.y)
                        true
                    }
                    MotionEvent.ACTION_UP -> {
                        stopAutoScroll()
                        performClickAnimation()
                        simulateWebViewClick()
                        true
                    }
                    else -> false
                }
            }
        }

        parentLayout.addView(
            cursorView,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )
        cursorView?.bringToFront()

        WebViewSetuper.cursorView = cursorView
    }

    private fun handleTouchScroll(x: Float, y: Float) {
        when {
            x <= edgeThreshold -> startAutoScroll(ScrollDirection.LEFT)
            x >= width - edgeThreshold -> startAutoScroll(ScrollDirection.RIGHT)
            y <= edgeThreshold -> startAutoScroll(ScrollDirection.UP)
            y >= height - edgeThreshold -> startAutoScroll(ScrollDirection.DOWN)
            else -> stopAutoScroll()
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun createWebView(): WebView {
        val webView = WebView(this)

        val settings = webView.settings
        settings.javaScriptEnabled = true
        settings.domStorageEnabled = true
        settings.databaseEnabled = true
        settings.cacheMode = android.webkit.WebSettings.LOAD_DEFAULT
        settings.setSupportZoom(false)
        settings.loadWithOverviewMode = true
        settings.useWideViewPort = true
        settings.textZoom = 100
        settings.builtInZoomControls = false
        settings.displayZoomControls = false
        settings.mediaPlaybackRequiresUserGesture = false

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            settings.mixedContentMode = android.webkit.WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
        }

        webView.setLayerType(View.LAYER_TYPE_HARDWARE, null)
        WebViewSetuper.addWebViewClient(webView)
        WebViewSetuper.enableSmoothScrolling(webView)

        return webView
    }

    private fun onWebViewPageLoaded() {
        // Страница загружена
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (enableCursorControl && cursorView != null) {
            when (event.keyCode) {
                KeyEvent.KEYCODE_DPAD_LEFT -> {
                    handleDpadEvent(event, ScrollDirection.LEFT)
                    return true
                }
                KeyEvent.KEYCODE_DPAD_RIGHT -> {
                    handleDpadEvent(event, ScrollDirection.RIGHT)
                    return true
                }
                KeyEvent.KEYCODE_DPAD_UP -> {
                    handleDpadEvent(event, ScrollDirection.UP)
                    return true
                }
                KeyEvent.KEYCODE_DPAD_DOWN -> {
                    handleDpadEvent(event, ScrollDirection.DOWN)
                    return true
                }
                KeyEvent.KEYCODE_DPAD_CENTER,
                KeyEvent.KEYCODE_ENTER,
                KeyEvent.KEYCODE_BUTTON_A,
                KeyEvent.KEYCODE_BUTTON_SELECT -> {
                    if (event.action == KeyEvent.ACTION_DOWN) {
                        cursorView?.performClickAnimation()
                        simulateWebViewClick()
                        return true
                    }
                }
                KeyEvent.KEYCODE_BACK -> {
                    if (event.action == KeyEvent.ACTION_DOWN) {
                        return handleBackPressed()
                    }
                }
            }
        }

        return (WebViewSetuper.customView ?: webView).dispatchKeyEvent(event) || super.dispatchKeyEvent(event)
    }

    private fun handleDpadEvent(event: KeyEvent, direction: ScrollDirection) {
        when (event.action) {
            KeyEvent.ACTION_DOWN -> {
                // Запоминаем направление нажатия
                lastDpadDirection = direction

                // Двигаем курсор
                moveCursor(direction)

                // Останавливаем любую текущую автопрокрутку
                stopAutoScroll()

                // Запускаем автопрокрутку, если курсор у края И мы движемся В СТОРОНУ края
                checkAutoScrollForDirection(direction)
            }
            KeyEvent.ACTION_UP -> {
                // Останавливаем автопрокрутку при отпускании кнопки
                stopAutoScroll()
                lastDpadDirection = ScrollDirection.NONE
            }
            KeyEvent.ACTION_MULTIPLE -> {
                // При удержании кнопки продолжаем движение
                moveCursor(direction)
                checkAutoScrollForDirection(direction)
            }
        }
    }

    private fun moveCursor(direction: ScrollDirection) {
        when (direction) {
            ScrollDirection.LEFT -> cursorView?.move(-cursorSpeed, 0)
            ScrollDirection.RIGHT -> cursorView?.move(cursorSpeed, 0)
            ScrollDirection.UP -> cursorView?.move(0, -cursorSpeed)
            ScrollDirection.DOWN -> cursorView?.move(0, cursorSpeed)
            ScrollDirection.NONE -> {}
        }
    }

    private fun checkAutoScrollForDirection(direction: ScrollDirection) {
        val edge = cursorView?.isNearEdge(edgeThreshold) ?: CursorView.Edge.NONE

        // Автопрокрутка запускается только если:
        // 1. Курсор у края
        // 2. Мы движемся В СТОРОНУ этого края
        val shouldScroll = when (edge) {
            CursorView.Edge.LEFT -> direction == ScrollDirection.LEFT
            CursorView.Edge.RIGHT -> direction == ScrollDirection.RIGHT
            CursorView.Edge.TOP -> direction == ScrollDirection.UP
            CursorView.Edge.BOTTOM -> direction == ScrollDirection.DOWN
            CursorView.Edge.NONE -> false
        }

        if (shouldScroll) {
            startAutoScroll(direction)
        } else {
            stopAutoScroll()
        }
    }

    private fun startAutoScroll(direction: ScrollDirection) {
        if (isAutoScrolling && lastScrollDirection == direction) return

        isAutoScrolling = true
        lastScrollDirection = direction

        autoScrollRunnable?.let { handler.removeCallbacks(it) }
        autoScrollRunnable = object : Runnable {
            override fun run() {
                if (!isAutoScrolling) return

                // Проверяем, можно ли еще скроллить в этом направлении
                val canScroll = when (direction) {
                    ScrollDirection.LEFT -> WebViewSetuper.canScrollHorizontally(webView, -1)
                    ScrollDirection.RIGHT -> WebViewSetuper.canScrollHorizontally(webView, 1)
                    ScrollDirection.UP -> WebViewSetuper.canScrollVertically(webView, -1)
                    ScrollDirection.DOWN -> WebViewSetuper.canScrollVertically(webView, 1)
                    ScrollDirection.NONE -> false
                }

                if (canScroll) {
                    // Скроллим WebView
                    when (direction) {
                        ScrollDirection.LEFT -> WebViewSetuper.scrollWebView(webView, -scrollSpeed, 0)
                        ScrollDirection.RIGHT -> WebViewSetuper.scrollWebView(webView, scrollSpeed, 0)
                        ScrollDirection.UP -> WebViewSetuper.scrollWebView(webView, 0, -scrollSpeed)
                        ScrollDirection.DOWN -> WebViewSetuper.scrollWebView(webView, 0, scrollSpeed)
                        ScrollDirection.NONE -> {}
                    }

                    // Двигаем курсор вместе со скроллом (чтобы он оставался у края)
                    when (direction) {
                        ScrollDirection.LEFT -> cursorView?.move(-scrollSpeed, 0)
                        ScrollDirection.RIGHT -> cursorView?.move(scrollSpeed, 0)
                        ScrollDirection.UP -> cursorView?.move(0, -scrollSpeed)
                        ScrollDirection.DOWN -> cursorView?.move(0, scrollSpeed)
                        ScrollDirection.NONE -> {}
                    }

                    // Продолжаем скролл
                    handler.postDelayed(this, 50)
                } else {
                    // Больше нельзя скроллить - останавливаем
                    stopAutoScroll()
                }
            }
        }

        autoScrollRunnable?.let { handler.post(it) }
    }

    private fun stopAutoScroll() {
        isAutoScrolling = false
        lastScrollDirection = ScrollDirection.NONE
        autoScrollRunnable?.let { handler.removeCallbacks(it) }
        autoScrollRunnable = null
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun simulateWebViewClick() {
        val (x, y) = cursorView?.getCurrentPosition() ?: return

        if (cursorView?.isAnimating() == true) {
            cursorView?.postDelayed({
                performActualClick(x, y)
            }, 150)
        } else {
            performActualClick(x, y)
        }
    }

    private fun performActualClick(x: Float, y: Float) {
        val downTime = System.currentTimeMillis()
        val eventTime = System.currentTimeMillis() + 100

        val downEvent = MotionEvent.obtain(
            downTime,
            downTime,
            MotionEvent.ACTION_DOWN,
            x,
            y,
            0
        )

        val upEvent = MotionEvent.obtain(
            downTime,
            eventTime,
            MotionEvent.ACTION_UP,
            x,
            y,
            0
        )

        (WebViewSetuper.customView ?: webView).dispatchTouchEvent(downEvent)
        (WebViewSetuper.customView ?: webView).dispatchTouchEvent(upEvent)

        downEvent.recycle()
        upEvent.recycle()
    }

    private fun handleBackPressed(): Boolean {
        if (WebViewSetuper.customView != null) {
            println("log_wdgt: go back")
            webView.webChromeClient?.onHideCustomView()
            return true
        }
        if (HistoryInterface.size() > 1) {
            HistoryInterface.pop()
            val url = HistoryInterface.peek()
            if (url != null) {
                webView.loadUrl(url)
                return true
            }
        }

        if (webView.canGoBack()) {
            println("log_wdgt: can back")
            webView.goBack()
            return true
        } else {
            println("log_wdgt: no can back")
            //finish()
            return true
        }
    }

    override fun onBackPressed() {
        println("log_wdgt: back")
        stopAutoScroll()
        handleBackPressed()
    }

    override fun onPause() {
        super.onPause()
        stopAutoScroll()
        webView.onPause()
    }

    override fun onResume() {
        super.onResume()
        webView.onResume()
    }

    override fun onDestroy() {
        super.onDestroy()
        stopAutoScroll()
        webView.destroy()
        CookieManager.getInstance().flush()
    }

    private fun checkAndRequestNotificationPermission(activity: Activity) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val permissionState = ContextCompat.checkSelfPermission(
                activity,
                Manifest.permission.POST_NOTIFICATIONS
            )
            if (permissionState != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(
                    activity,
                    arrayOf(Manifest.permission.POST_NOTIFICATIONS),
                    101
                )
            }
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                "web_notifications",
                "Web Messages",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Уведомления из веб-приложения"
                enableLights(true)
                enableVibration(true)
            }

            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }
    }

    private fun isRemoteControlConnected(): Boolean {
        return try {
            val inputManager = getSystemService(android.hardware.input.InputManager::class.java)
            val inputDevices = inputManager?.inputDeviceIds ?: intArrayOf()
            inputDevices.any { id ->
                val device = inputManager.getInputDevice(id)
                device != null && (
                        device.sources and android.view.InputDevice.SOURCE_DPAD != 0 ||
                                device.sources and android.view.InputDevice.SOURCE_GAMEPAD != 0 ||
                                device.sources and android.view.InputDevice.SOURCE_JOYSTICK != 0
                        )
            }
        } catch (e: Exception) {
            false
        }
    }

    companion object {
        const val REQUEST_NOTIFICATION_PERMISSION = 101
    }
}

// Новый enum для направления скролла
enum class ScrollDirection {
    LEFT, RIGHT, UP, DOWN, NONE
}