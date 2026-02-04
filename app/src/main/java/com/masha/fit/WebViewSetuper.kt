package com.masha.fit

import android.annotation.SuppressLint
import android.content.pm.ActivityInfo
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.appcompat.app.AppCompatActivity

@SuppressLint("StaticFieldLeak")
object WebViewSetuper {

    var customView: View? = null
    private var customViewCallback: WebChromeClient.CustomViewCallback? = null
    private var originalSystemUiVisibility: Int = 0
    private var originalOrientation: Int = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
    private var isRedirectingBack = false
    var onPageLoaded: (() -> Unit)? = null
    var isLoaded: Boolean = false
        private set
    var cursorView: CursorView? = null
    var onFullscreenClosed: (() -> Unit)? = null

    fun addWebViewClient(webView: WebView) {
        val cookieManager = CookieManager.getInstance()
        cookieManager.setAcceptCookie(true)
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.LOLLIPOP) {
            cookieManager.setAcceptThirdPartyCookies(webView, true)
        }

        webView.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
                cookieManager.flush()
                if (!isRedirectingBack && url != null) {
                    HistoryInterface.push(url)
                }
                isRedirectingBack = false
                isLoaded = true
                onPageLoaded?.invoke()
            }

            // Позволяем DPAD событиям проходить через WebView для курсора
            override fun shouldOverrideKeyEvent(view: WebView?, event: KeyEvent?): Boolean {
                return when (event?.keyCode) {
                    KeyEvent.KEYCODE_DPAD_LEFT,
                    KeyEvent.KEYCODE_DPAD_RIGHT,
                    KeyEvent.KEYCODE_DPAD_UP,
                    KeyEvent.KEYCODE_DPAD_DOWN,
                    KeyEvent.KEYCODE_DPAD_CENTER,
                    KeyEvent.KEYCODE_ENTER,
                    KeyEvent.KEYCODE_BUTTON_A,
                    KeyEvent.KEYCODE_BUTTON_SELECT -> {
                        // Эти кнопки обрабатываются в MainActivity для курсора
                        false
                    }
                    else -> super.shouldOverrideKeyEvent(view, event)
                }
            }

            // Улучшенная обработка ссылок
            override fun shouldOverrideUrlLoading(
                view: WebView?,
                request: android.webkit.WebResourceRequest?
            ): Boolean {
                return false // Всегда загружать в WebView
            }
        }

        // Настройка WebChromeClient для полноэкранного видео
        webView.webChromeClient = object : WebChromeClient() {
            override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                if (customView != null) {
                    callback?.onCustomViewHidden()
                    return
                }

                customView = view
                originalSystemUiVisibility = (webView.context as AppCompatActivity)
                    .window.decorView.systemUiVisibility
                originalOrientation = (webView.context as AppCompatActivity).requestedOrientation
                customViewCallback = callback

                val decorView = (webView.context as AppCompatActivity).window.decorView as ViewGroup
                decorView.addView(
                    customView, FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                )
                customView?.isFocusable = true
                customView?.isFocusableInTouchMode = true
                customView?.requestFocus()

                // 2. Работа с курсором
                cursorView?.let { cursor ->
                    // Удаляем курсор из старого родителя (важно!), чтобы не упасть с ошибкой
                    (cursor.parent as? ViewGroup)?.removeView(cursor)

                    // Добавляем его в DecorView ПОВЕРХ видео
                    decorView.addView(cursor)

                    // Принудительно поднимаем на самый верхний слой Z-оси
                    cursor.bringToFront()

                    // Важно для TV: курсор не должен забирать фокус, иначе плеер не будет слушаться пульта
                    cursor.isFocusable = false
                    cursor.isClickable = false
                }

                (webView.context as AppCompatActivity).window.decorView.systemUiVisibility =
                    View.SYSTEM_UI_FLAG_FULLSCREEN or
                            View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
                            View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY

                (webView.context as AppCompatActivity).requestedOrientation =
                    ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE

                cursorView?.let { cursor ->
                    val parent = cursor.parent as? ViewGroup
                    parent?.removeView(cursor)

                    // Добавляем в самый верх
                    decorView.addView(cursor)
                    cursor.bringToFront()

                    // Важно: даем плееру фокус, иначе кнопки пульта могут не работать
                    customView?.requestFocus()
                }
            }

            override fun onHideCustomView() {
                println("log_wdgt: hide")
                if (customView == null) return

                val decorView = (webView.context as AppCompatActivity).window.decorView as ViewGroup
                decorView.removeView(customView)
                (webView.context as AppCompatActivity).window.decorView.systemUiVisibility =
                    originalSystemUiVisibility
                (webView.context as AppCompatActivity).requestedOrientation = originalOrientation

                customView = null
                // 2. Возвращаем курсор на место (например, в ваш основной Layout)
                cursorView?.let { cursor ->
                    decorView.removeView(cursor)
                    // Замените 'mainBinding.root' на ваш контейнер, где курсор живет обычно
                    // mainBinding.yourMainContainer.addView(cursor)
                }
                customViewCallback?.onCustomViewHidden()
                customViewCallback = null

                onFullscreenClosed?.invoke()
            }
        }
    }

    // Функция для включения плавного скролла
    fun enableSmoothScrolling(webView: WebView) {
        webView.settings.apply {
            // Включаем плавный скролл
            builtInZoomControls = false
            displayZoomControls = false
            setSupportZoom(false)

            // Для лучшей производительности скролла
            cacheMode = WebSettings.LOAD_DEFAULT
            loadWithOverviewMode = true
            useWideViewPort = true

            // Оптимизации для скролла
            setLayoutAlgorithm(WebSettings.LayoutAlgorithm.NORMAL)
            javaScriptCanOpenWindowsAutomatically = false
            loadsImagesAutomatically = true
            blockNetworkImage = false
            blockNetworkLoads = false

            // Кэширование для плавного скролла
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.LOLLIPOP) {
                mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
            }

            // Включаем аппаратное ускорение
            webView.setLayerType(View.LAYER_TYPE_HARDWARE, null)
        }

        // Отключаем стандартные скроллбары (они мешают курсору)
        webView.isVerticalScrollBarEnabled = false
        webView.isHorizontalScrollBarEnabled = false

        // Включаем сглаживание для WebView
        webView.setLayerType(View.LAYER_TYPE_HARDWARE, null)
    }

    // Функция для скролла WebView
    fun scrollWebView(webView: WebView, dx: Int, dy: Int): Boolean {
        return try {
            // Пытаемся скроллить WebView
            webView.scrollBy(dx, dy)
            true
        } catch (e: Exception) {
            false
        }
    }

    // Проверка, можно ли скроллить дальше
    fun canScrollVertically(webView: WebView, direction: Int): Boolean {
        return webView.canScrollVertically(direction)
    }

    fun canScrollHorizontally(webView: WebView, direction: Int): Boolean {
        return webView.canScrollHorizontally(direction)
    }

    // Получение текущей позиции скролла
    fun getScrollPosition(webView: WebView): Pair<Int, Int> {
        return Pair(webView.scrollX, webView.scrollY)
    }

    // Прокрутка к определенной позиции
    fun scrollToPosition(webView: WebView, x: Int, y: Int) {
        webView.scrollTo(x, y)
    }

    // Прокрутка к элементу по ID (через JavaScript)
    fun scrollToElementById(webView: WebView, elementId: String) {
        val js = """
            var element = document.getElementById('$elementId');
            if (element) {
                element.scrollIntoView({behavior: 'smooth', block: 'center'});
            }
        """.trimIndent()
        webView.evaluateJavascript(js, null)
    }

    // Прокрутка к элементу по классу
    fun scrollToElementByClass(webView: WebView, className: String) {
        val js = """
            var elements = document.getElementsByClassName('$className');
            if (elements.length > 0) {
                elements[0].scrollIntoView({behavior: 'smooth', block: 'center'});
            }
        """.trimIndent()
        webView.evaluateJavascript(js, null)
    }

    // Включение/выключение перетаскивания для скролла
    fun setWebViewScrollingEnabled(webView: WebView, enabled: Boolean) {
        webView.settings.apply {
            // Настройки для управления скроллом
            if (enabled) {
                // Включаем скролл
                webView.isHorizontalScrollBarEnabled = false
                webView.isVerticalScrollBarEnabled = false
            } else {
                // Отключаем скролл (но оставляем возможность програмного скролла)
                webView.isHorizontalScrollBarEnabled = false
                webView.isVerticalScrollBarEnabled = false
            }
        }
    }

    // JavaScript для определения размеров контента
    fun getContentDimensions(webView: WebView, callback: (width: Int, height: Int) -> Unit) {
        val js = """
            (function() {
                return {
                    width: document.documentElement.scrollWidth,
                    height: document.documentElement.scrollHeight
                };
            })()
        """.trimIndent()

        webView.evaluateJavascript(js) { result ->
            try {
                // Парсим результат JSON
                val json = result.removeSurrounding("\"")
                if (json.contains("width") && json.contains("height")) {
                    val width = Regex("""width":(\d+)""").find(json)?.groupValues?.get(1)?.toInt() ?: 0
                    val height = Regex("""height":(\d+)""").find(json)?.groupValues?.get(1)?.toInt() ?: 0
                    callback(width, height)
                }
            } catch (e: Exception) {
                callback(0, 0)
            }
        }
    }

    // Проверка, находится ли элемент в области видимости
    fun isElementInViewport(webView: WebView, elementId: String, callback: (isVisible: Boolean) -> Unit) {
        val js = """
            (function() {
                var element = document.getElementById('$elementId');
                if (!element) return false;
                
                var rect = element.getBoundingClientRect();
                var windowHeight = window.innerHeight || document.documentElement.clientHeight;
                var windowWidth = window.innerWidth || document.documentElement.clientWidth;
                
                return (
                    rect.top >= 0 &&
                    rect.left >= 0 &&
                    rect.bottom <= windowHeight &&
                    rect.right <= windowWidth
                );
            })()
        """.trimIndent()

        webView.evaluateJavascript(js) { result ->
            val isVisible = result == "true"
            callback(isVisible)
        }
    }

    // Фокус на элементе
    fun focusElement(webView: WebView, elementId: String) {
        val js = """
            var element = document.getElementById('$elementId');
            if (element) {
                element.focus();
                element.scrollIntoView({behavior: 'smooth', block: 'center'});
            }
        """.trimIndent()
        webView.evaluateJavascript(js, null)
    }

    // Восстановление состояния скролла
    fun saveScrollState(webView: WebView): Pair<Int, Int> {
        return Pair(webView.scrollX, webView.scrollY)
    }

    fun restoreScrollState(webView: WebView, state: Pair<Int, Int>) {
        webView.scrollTo(state.first, state.second)
    }
}