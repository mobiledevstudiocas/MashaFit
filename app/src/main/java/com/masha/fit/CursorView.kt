package com.masha.fit

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.Context
import android.graphics.*
import android.util.AttributeSet
import android.view.View
import androidx.core.content.ContextCompat

@SuppressLint("ClickableViewAccessibility")
class CursorView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    // Основные краски для рисования
    private val cursorPaint = Paint().apply {
        color = Color.RED
        style = Paint.Style.FILL
        isAntiAlias = true
        alpha = 220
    }

    private val ringPaint = Paint().apply {
        color = Color.RED
        style = Paint.Style.STROKE
        strokeWidth = 4f
        isAntiAlias = true
        alpha = 120
    }

    private val arrowPaint = Paint().apply {
        color = Color.RED
        style = Paint.Style.FILL
        isAntiAlias = true
        alpha = 220
    }

    private val shadowPaint = Paint().apply {
        color = Color.BLACK
        style = Paint.Style.FILL
        isAntiAlias = true
        alpha = 80
        setShadowLayer(5f, 2f, 2f, Color.BLACK)
    }

    // Поля для позиции и состояния
    var cursorX = 0f
        private set
    var cursorY = 0f
        private set
    private var ringRadius = 0f
    private var isClickAnimating = false
    private var arrowPath = Path()
    private var shadowPath = Path()

    // Конфигурация
    private var cursorSize = 20f // Размер стрелки
    private var showShadow = true // Показывать тень
    private var cursorColor = Color.RED

    // Аниматоры
    private val clickAnimator = ValueAnimator.ofFloat(0f, 50f).apply {
        duration = 300
    }

    private val pulseAnimator = ValueAnimator.ofFloat(0.7f, 1f).apply {
        duration = 1000
        repeatCount = ValueAnimator.INFINITE
        repeatMode = ValueAnimator.REVERSE
    }

    init {
        setBackgroundColor(Color.TRANSPARENT)
        setLayerType(LAYER_TYPE_HARDWARE, null)

        // Включаем тень
        setLayerType(LAYER_TYPE_SOFTWARE, shadowPaint)

        // Запускаем пульсацию курсора
        startPulseAnimation()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        cursorX = w / 2f
        cursorY = h / 2f
        updateArrowPath()
    }

    private fun updateArrowPath() {
        arrowPath.reset()
        shadowPath.reset()

        // Основная стрелка (треугольник, направленный вверх)

        // Вершина стрелки
        val topX = cursorX
        val topY = cursorY - cursorSize

        // Левая точка основания
        val leftX = cursorX - cursorSize / 1.5f
        val leftY = cursorY + cursorSize / 2

        // Правая точка основания
        val rightX = cursorX + cursorSize / 1.5f
        val rightY = cursorY + cursorSize / 2

        // Строим стрелку
        arrowPath.moveTo(topX, topY)
        arrowPath.lineTo(leftX, leftY)
        arrowPath.lineTo(rightX, rightY)
        arrowPath.close()

        // Добавляем "тело" стрелки (прямоугольник от основания)
        val bodyWidth = cursorSize / 3f
        arrowPath.addRect(
            cursorX - bodyWidth / 2,
            leftY,
            cursorX + bodyWidth / 2,
            leftY + cursorSize / 2,
            Path.Direction.CW
        )

        // Тень (смещенная версия)
        if (showShadow) {
            shadowPath.moveTo(topX + 2, topY + 2)
            shadowPath.lineTo(leftX + 2, leftY + 2)
            shadowPath.lineTo(rightX + 2, rightY + 2)
            shadowPath.close()

            shadowPath.addRect(
                cursorX - bodyWidth / 2 + 2,
                leftY + 2,
                cursorX + bodyWidth / 2 + 2,
                leftY + cursorSize / 2 + 2,
                Path.Direction.CW
            )
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        // Обновляем путь стрелки
        updateArrowPath()

        // Рисуем тень (если включена)
        if (showShadow) {
            canvas.drawPath(shadowPath, shadowPaint)
        }

        // Рисуем анимацию клика (расходящиеся круги)
        if (isClickAnimating) {
            ringPaint.alpha = (120 * (1 - ringRadius / 50)).toInt()
            canvas.drawCircle(cursorX, cursorY, ringRadius, ringPaint)
        }

        // Рисуем основную стрелку
        canvas.drawPath(arrowPath, arrowPaint)

        // Добавляем акцент в центре стрелки
        cursorPaint.alpha = 255
        canvas.drawCircle(cursorX, cursorY, 4f, cursorPaint)

        // Добавляем обводку для лучшей видимости
        arrowPaint.style = Paint.Style.STROKE
        arrowPaint.strokeWidth = 2f
        arrowPaint.color = Color.WHITE
        arrowPaint.alpha = 180
        canvas.drawPath(arrowPath, arrowPaint)

        // Возвращаем стили к исходным
        arrowPaint.style = Paint.Style.FILL
        arrowPaint.color = cursorColor
        arrowPaint.alpha = 220
    }

    // Основные методы управления

    fun move(dx: Int, dy: Int) {
        cursorX = (cursorX + dx).coerceIn(0f, width.toFloat())
        cursorY = (cursorY + dy).coerceIn(0f, height.toFloat())
        invalidate()
    }

    fun setPosition(x: Float, y: Float) {
        cursorX = x.coerceIn(0f, width.toFloat())
        cursorY = y.coerceIn(0f, height.toFloat())
        invalidate()
    }

    fun performClickAnimation() {
        if (isClickAnimating) return

        isClickAnimating = true
        ringRadius = 0f

        clickAnimator.removeAllListeners()
        clickAnimator.addUpdateListener {
            ringRadius = it.animatedValue as Float
            invalidate()
        }

        clickAnimator.addListener(object : android.animation.Animator.AnimatorListener {
            override fun onAnimationStart(animation: android.animation.Animator) {}

            override fun onAnimationEnd(animation: android.animation.Animator) {
                isClickAnimating = false
                ringRadius = 0f
                invalidate()
            }

            override fun onAnimationCancel(animation: android.animation.Animator) {
                isClickAnimating = false
                ringRadius = 0f
                invalidate()
            }

            override fun onAnimationRepeat(animation: android.animation.Animator) {}
        })

        clickAnimator.start()
    }

    private fun startPulseAnimation() {
        pulseAnimator.removeAllListeners()
        pulseAnimator.addUpdateListener {
            val scale = it.animatedValue as Float
            cursorSize = 20f * scale
            invalidate()
        }
        pulseAnimator.start()
    }

    fun stopPulseAnimation() {
        pulseAnimator.cancel()
        cursorSize = 20f
        invalidate()
    }

    fun resumePulseAnimation() {
        if (!pulseAnimator.isRunning) {
            pulseAnimator.start()
        }
    }

    // Методы конфигурации

    fun setCursorColor(color: Int) {
        cursorColor = color
        cursorPaint.color = color
        ringPaint.color = color
        arrowPaint.color = color
        invalidate()
    }

    fun setCursorSize(size: Float) {
        cursorSize = size
        invalidate()
    }

    fun setShowShadow(show: Boolean) {
        showShadow = show
        invalidate()
    }

    fun setRingColor(color: Int) {
        ringPaint.color = color
        invalidate()
    }

    fun setRingAlpha(alpha: Int) {
        ringPaint.alpha = alpha
        invalidate()
    }

    fun setCursorAlpha(alpha: Int) {
        arrowPaint.alpha = alpha
        cursorPaint.alpha = alpha
        invalidate()
    }

    // Информационные методы

    fun getCurrentPosition(): Pair<Float, Float> = Pair(cursorX, cursorY)

    fun isAnimating(): Boolean = isClickAnimating

    fun isPulsing(): Boolean = pulseAnimator.isRunning

    fun isNearEdge(edgeThreshold: Int = 100): Edge {
        return when {
            cursorX <= edgeThreshold -> Edge.LEFT
            cursorX >= width - edgeThreshold -> Edge.RIGHT
            cursorY <= edgeThreshold -> Edge.TOP
            cursorY >= height - edgeThreshold -> Edge.BOTTOM
            else -> Edge.NONE
        }
    }

    fun getCursorBounds(): RectF {
        return RectF(
            cursorX - cursorSize,
            cursorY - cursorSize,
            cursorX + cursorSize,
            cursorY + cursorSize
        )
    }

    fun isPointInsideCursor(x: Float, y: Float): Boolean {
        val bounds = getCursorBounds()
        return bounds.contains(x, y)
    }

    fun showTemporaryMessage(message: String) {
        // Можно добавить отображение временного сообщения у курсора
        // (например, при клике или наведении)
    }

    // Методы видимости

    fun show() {
        visibility = VISIBLE
    }

    fun hide() {
        visibility = INVISIBLE
    }

    fun toggleVisibility() {
        visibility = if (visibility == VISIBLE) INVISIBLE else VISIBLE
    }

    fun setCursorVisible(visible: Boolean) {
        visibility = if (visible) VISIBLE else INVISIBLE
    }

    // Методы сброса

    fun resetToCenter() {
        cursorX = width / 2f
        cursorY = height / 2f
        invalidate()
    }

    fun resetColor() {
        setCursorColor(Color.RED)
    }

    fun resetSize() {
        cursorSize = 20f
        invalidate()
    }

    // Статические методы для создания курсора с разными стилями

    companion object {
        fun createDefaultCursor(context: Context): CursorView {
            return CursorView(context).apply {
                setCursorColor(Color.RED)
            }
        }

        fun createBlueCursor(context: Context): CursorView {
            return CursorView(context).apply {
                setCursorColor(Color.BLUE)
            }
        }

        fun createGreenCursor(context: Context): CursorView {
            return CursorView(context).apply {
                setCursorColor(Color.GREEN)
            }
        }

        fun createLargeCursor(context: Context): CursorView {
            return CursorView(context).apply {
                setCursorSize(30f)
            }
        }

        fun createTransparentCursor(context: Context): CursorView {
            return CursorView(context).apply {
                setCursorAlpha(150)
                setRingAlpha(80)
            }
        }
    }

    enum class Edge {
        LEFT, RIGHT, TOP, BOTTOM, NONE
    }

    // Очистка ресурсов
    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        clickAnimator.cancel()
        pulseAnimator.cancel()
    }
}