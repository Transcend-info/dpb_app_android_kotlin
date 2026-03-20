package com.transcend.bcr.view

import android.content.Context
import android.graphics.*
import android.util.AttributeSet
import android.util.DisplayMetrics
import android.util.Log
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import com.transcend.bcr.R
import com.transcend.bcr.constant.AppConst
import com.transcend.bcr.home.DPBInfo
import kotlin.math.abs
import kotlin.math.ceil

class TrimVideoView(context: Context, attrs: AttributeSet) : View(context, attrs) {
    private val SLIDE_WIDTH   = 40
    private val CORNER_RADIUS = 10

    private var listener: TrimRangeListener? = null

    private val maskPaint        = Paint()
    private val selectRangePaint = Paint()
    private var arrowPaint       = Paint()
    private val timeTextPaint    = Paint()
    
    private var arrowRight: Bitmap? = null
    private var arrowLeft:  Bitmap? = null

    private var horizontalPadding = 0
    private var horizontalPadding2 = 0
    private var firstVisibleThumbnailTime = 0
    private var firstVisibleThumbnailLeft = 0
    private var thumbnailWidth = 0
    private var thumbnailHeight = 0
    private var frameSampleRate = 1
    private var videoLength = 0
    private var slideWidth = 0
    private var arrowWidth = 0
    private var maxTrimSecond = 30

    private val rectLeft    = Rect()
    private val rectRight   = Rect()
    private val boundTop    = Rect()
    private val boundBottom = Rect()
    private val boundLeft   = Rect()
    private val boundRight  = Rect()
    private val rectLeft2    = Rect()
    private val rectRight2   = Rect()
    var widthPerSecond = 0
    var startTimePos   = 0
    var endTimePos     = 0

    init {
        init()
    }

    private fun init() {
        val extraPadding = (DPBInfo.screen * 0.25).toInt() // 1/4 螢幕寬度

        var widthPerSecond = (DPBInfo.screen * 0.5).toInt()/3
        horizontalPadding = context.resources.getDimension(R.dimen.trim_video_view_padding).toInt()
        horizontalPadding2= (DPBInfo.screen * 0.25).toInt()
        thumbnailHeight   = context.resources.getDimension(R.dimen.trim_video_thumbnail_size).toInt()
        thumbnailWidth    = widthPerSecond
        slideWidth        = SLIDE_WIDTH

        maskPaint.color       = context.resources.getColor(R.color.trim_video_shadow)
        maskPaint.isAntiAlias = true
        maskPaint.alpha       = 150

        timeTextPaint.setARGB(255, 51, 51, 51)
        timeTextPaint.strokeWidth = 3f
        timeTextPaint.textSize    = 40f
        timeTextPaint.isAntiAlias = true
        timeTextPaint.color       = context.resources.getColor(R.color.colorWhite)
        timeTextPaint.textAlign   = Paint.Align.CENTER

        arrowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        arrowRight = BitmapFactory.decodeResource(resources, R.drawable.ic_cropbar_arrow_r_white)
        arrowLeft  = BitmapFactory.decodeResource(resources, R.drawable.ic_cropbar_arrow_l_white)
        arrowWidth = arrowRight?.width?: 16

        selectRangePaint.style = Paint.Style.FILL
        selectRangePaint.color = context.resources.getColor(R.color.c_01)

        startTimePos = (DPBInfo.screen * 0.25).toInt()
    }
    private var maxTrimWidth = 0
    private var trimRangeLeftLimit = 0
    private var trimRangeRightLimit = 0

    private fun initializeTrimRangeBounds() {
        maxTrimWidth = (measuredWidth * 0.50).toInt()
        trimRangeLeftLimit = DPBInfo.screen/4
        trimRangeRightLimit = measuredWidth - (DPBInfo.screen/4)

    }

    var initFinish = false
    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        super.onMeasure(widthMeasureSpec, heightMeasureSpec)
        initializeTrimRangeBounds()
        if(!initFinish){
            startTimePos = (DPBInfo.screen * 0.25).toInt()
            endTimePos = (DPBInfo.screen * 0.25).toInt()+(DPBInfo.screen * 0.5).toInt()
            initFinish = true
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        drawSlideUI(canvas)
        drawTimeText(canvas)
    }

    private fun drawSlideUI(canvas: Canvas) {
        rectLeft.set(horizontalPadding2, horizontalPadding, startTimePos, horizontalPadding + thumbnailHeight)
        rectRight.set(endTimePos, horizontalPadding, width - horizontalPadding2, horizontalPadding + thumbnailHeight)

        rectLeft2.set(0, horizontalPadding, startTimePos, horizontalPadding + thumbnailHeight)
        rectRight2.set(endTimePos, horizontalPadding, width, horizontalPadding + thumbnailHeight)

        canvas.drawRect(rectLeft2, maskPaint)
        canvas.drawRect(rectRight2, maskPaint)

        boundTop.set(startTimePos - slideWidth/2  - CORNER_RADIUS , horizontalPadding - CORNER_RADIUS , endTimePos + slideWidth/2 + CORNER_RADIUS , horizontalPadding)
        boundBottom.set(startTimePos - slideWidth/2  - CORNER_RADIUS, horizontalPadding + thumbnailHeight , endTimePos+ slideWidth/2  + CORNER_RADIUS, horizontalPadding + thumbnailHeight + CORNER_RADIUS)
        boundLeft.set(startTimePos - slideWidth, horizontalPadding, startTimePos, horizontalPadding + thumbnailHeight)
        boundRight.set(endTimePos, horizontalPadding, endTimePos + slideWidth, horizontalPadding + thumbnailHeight)
        canvas.drawRect(boundTop, selectRangePaint)
        canvas.drawRect(boundBottom, selectRangePaint)
        canvas.drawRect(boundLeft, selectRangePaint)
        canvas.drawRect(boundRight, selectRangePaint)

        canvas.drawCircle((startTimePos - slideWidth/2  - CORNER_RADIUS).toFloat(), horizontalPadding.toFloat(), CORNER_RADIUS * 1.0f, selectRangePaint)
        canvas.drawCircle((startTimePos - slideWidth/2  - CORNER_RADIUS).toFloat(), (horizontalPadding + thumbnailHeight).toFloat(), CORNER_RADIUS * 1.0f, selectRangePaint)
        canvas.drawCircle((endTimePos + slideWidth/2  + CORNER_RADIUS).toFloat(), horizontalPadding.toFloat(), CORNER_RADIUS * 1.0f, selectRangePaint)
        canvas.drawCircle((endTimePos + slideWidth/2  + CORNER_RADIUS).toFloat(), (horizontalPadding + thumbnailHeight).toFloat(), CORNER_RADIUS * 1.0f, selectRangePaint)

        arrowLeft?.apply {
            canvas.drawBitmap(
                this,
                ((startTimePos - slideWidth/2 - arrowWidth/2)).toFloat(),
                ((horizontalPadding + thumbnailHeight/2 - arrowWidth/2)).toFloat(),
                arrowPaint
            )
        }
        arrowRight?.apply {
            canvas.drawBitmap(
                this,
                ((endTimePos + slideWidth/2 - arrowWidth/2)).toFloat(),
                ((horizontalPadding + thumbnailHeight/2 - arrowWidth/2)).toFloat(),
                arrowPaint
            )
        }
    }

    private fun drawTimeText(canvas: Canvas) {
        val startTime  = getStartTime()
        val endTime    = getEndTime()
        val timeLength = Math.min(endTime-startTime, maxTrimSecond)

        if (endTime - startTime > 0) {
            canvas.drawText(convertSecondsToTime(startTime),
                startTimePos.toFloat(), (horizontalPadding * 2/3).toFloat(), timeTextPaint)
        }

        canvas.drawText(convertSecondsToTime(endTime),
            endTimePos.toFloat(), (horizontalPadding * 2/3).toFloat(), timeTextPaint)

        if (endTime-startTime > 0) {
            canvas.drawText(timeLength.toString(),
                (startTimePos.toFloat() + endTimePos.toFloat())/2, (horizontalPadding + thumbnailHeight/2).toFloat(), timeTextPaint)
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.action) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> {
                val y = event.y.toInt()
                if (y > thumbnailHeight + horizontalPadding + 100 || y < horizontalPadding) return true
                if (!handleTouch(event)) {
                    return super.onTouchEvent(event)
                }
            }
            MotionEvent.ACTION_UP -> {}
        }
        return true
    }

    private fun handleTouch(event: MotionEvent): Boolean {
        val x = event.x.toInt()

        val minRangeWidth = getWidthBySecond(frameSampleRate)

        if (x in (startTimePos - getTouchRange())..(startTimePos + getTouchRange())) {
            val newStartPos = x.coerceAtLeast(trimRangeLeftLimit) // 不超过左边界
                .coerceAtMost(endTimePos - minRangeWidth)         // 不超过右滑块
            startTimePos = newStartPos

            if (endTimePos - startTimePos > maxTrimWidth) {
                startTimePos = endTimePos - maxTrimWidth
            }

            invalidate()
            listener?.onStartTimeChanged(getStartTime())
            return true
        }

        if (x in (endTimePos - getTouchRange())..(endTimePos + getTouchRange())) {
            val newEndPos = x.coerceAtLeast(startTimePos + minRangeWidth).coerceAtMost(trimRangeRightLimit)                         // 不超过右边界
            endTimePos = newEndPos
            if (endTimePos - startTimePos > maxTrimWidth) {
                endTimePos = startTimePos + maxTrimWidth
            }
            listener?.onEndTimeChanged(getEndTime())
            invalidate()
            return true
        }

        return false
    }

    private fun getTouchRange(): Int {
        return (SLIDE_WIDTH * 1.5).toInt()
    }

    private fun getWidthBySecond(second: Int): Int {
        return second * widthPerSecond
    }

    fun setListener(listener: TrimRangeListener?) {
        this.listener = listener
    }

    fun setFrameSampleRate(rate: Int) {
        frameSampleRate = rate
        widthPerSecond = thumbnailWidth / frameSampleRate
        if (videoLength != 0 && (getWidthBySecond(videoLength) + horizontalPadding) < endTimePos) {
//            endTimePos = getWidthBySecond(videoLength) + horizontalPadding
        }
    }

    fun setMaxTrimLength(length: Int) {
        maxTrimSecond = length
    }

    fun setVideoLength(lengthMs: Long) {
        videoLength = (lengthMs / 1000).toInt()
    }

    private fun convertSecondsToTime(seconds: Int): String {
        var timeStr: String
        var hour: Int
        var minute: Int
        var second: Int
        if (seconds <= 0) return AppConst.INIT_VIDEO_TIME else {
            minute = seconds / 60
            if (minute < 60) {
                second = seconds % 60
                timeStr = unitFormat(minute) + ":" + unitFormat(second)
            } else {
                hour = minute / 60
                if (hour > 99) return "99:59:59"
                minute %= 60
                second = (seconds - hour * 3600 - minute * 60)
                timeStr = unitFormat(hour) + ":" + unitFormat(minute) + ":" + unitFormat(second)
            }
        }
        return timeStr
    }

    private fun unitFormat(i: Int): String? {
        return if (i in 0..9) "0$i" else "" + i
    }

    fun getStartTime(): Int {
        val offset = startTimePos - horizontalPadding2
        val left = abs(firstVisibleThumbnailLeft)
        return firstVisibleThumbnailTime + ceil(((offset + left) / widthPerSecond).toDouble()).toInt()
    }

    fun getEndTime(): Int {
        val offset = endTimePos - horizontalPadding2
        val left = abs(firstVisibleThumbnailLeft)
        return Math.min(firstVisibleThumbnailTime + ceil(((offset + left) / widthPerSecond).toDouble()).toInt(), videoLength)
    }

    fun setTrimRange(time: Int) {
        val expectedEndTimePos = startTimePos + getWidthBySecond(time)
        val rightBoundPos = measuredWidth - horizontalPadding
        if(expectedEndTimePos>trimRangeRightLimit){
            endTimePos = trimRangeRightLimit
            startTimePos = endTimePos - getWidthBySecond(time)
        }else{
            endTimePos = if (expectedEndTimePos < rightBoundPos) {
                expectedEndTimePos
            } else {
                Math.min(rightBoundPos, horizontalPadding + getWidthBySecond(videoLength))
            }
        }
        invalidate()
    }

    interface TrimRangeListener {
        fun onStartTimeChanged(time: Int)
        fun onEndTimeChanged(time: Int)
        fun onTimeChanged(startTime: Int, endTime: Int)
    }
}