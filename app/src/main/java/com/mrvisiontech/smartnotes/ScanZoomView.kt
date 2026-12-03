package com.mrvisiontech.smartnotes

import android.content.Context
import android.graphics.Matrix
import android.graphics.RectF
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import androidx.appcompat.widget.AppCompatImageView

/** Display-only zoom; never modifies the source bitmap. */
class ScanZoomView(context: Context): AppCompatImageView(context) {
    var onPageSwipe: ((Int)->Unit)? = null
    private val transform = Matrix()
    private var zoom = 1f
    private var dx = 0f
    private var dy = 0f
    private fun base(): RectF {
        val d = drawable ?: return RectF()
        if (width <= 0 || height <= 0 || d.intrinsicWidth <= 0 || d.intrinsicHeight <= 0) return RectF()
        val fit = minOf(width.toFloat()/d.intrinsicWidth, height.toFloat()/d.intrinsicHeight)
        val w = d.intrinsicWidth * fit
        val h = d.intrinsicHeight * fit
        return RectF((width-w)/2,(height-h)/2,(width+w)/2,(height+h)/2)
    }
    private fun render() {
        val d = drawable ?: return
        val r = base()
        if (r.isEmpty) return
        val w = r.width()*zoom; val h = r.height()*zoom
        dx = if(w <= width) (width-w)/2 else dx.coerceIn(width-w,0f)
        dy = if(h <= height) (height-h)/2 else dy.coerceIn(height-h,0f)
        transform.setRectToRect(RectF(0f,0f,d.intrinsicWidth.toFloat(),d.intrinsicHeight.toFloat()),RectF(dx,dy,dx+w,dy+h),Matrix.ScaleToFit.FILL)
        imageMatrix = transform
    }
    private fun zoomTo(next: Float,x: Float,y: Float) {
        val z = next.coerceIn(1f,5f); val ratio = z/zoom
        dx = x-(x-dx)*ratio; dy = y-(y-dy)*ratio; zoom=z; render()
    }
    private val pinch = ScaleGestureDetector(context,object: ScaleGestureDetector.SimpleOnScaleGestureListener(){
        override fun onScale(detector: ScaleGestureDetector): Boolean { zoomTo(zoom*detector.scaleFactor,detector.focusX,detector.focusY); return true }
    })
    private val gestures = GestureDetector(context,object: GestureDetector.SimpleOnGestureListener(){
        override fun onDown(e: MotionEvent)=true
        override fun onFling(e1: MotionEvent?, e2: MotionEvent, velocityX: Float, velocityY: Float): Boolean { if(e1!=null && zoom<=1.01f && kotlin.math.abs(e2.x-e1.x)>60 && kotlin.math.abs(e2.x-e1.x)>kotlin.math.abs(e2.y-e1.y)*1.5f){onPageSwipe?.invoke(if(e2.x<e1.x)1 else -1);return true};return false }
        override fun onDoubleTap(e: MotionEvent): Boolean { zoomTo(if(zoom>1.01f) 1f else 2f,e.x,e.y); return true }
        override fun onSingleTapConfirmed(e: MotionEvent): Boolean { performClick(); return true }
        override fun onScroll(e1: MotionEvent?,e2: MotionEvent,distanceX: Float,distanceY: Float): Boolean {
            if(zoom>1.01f && !pinch.isInProgress){dx-=distanceX;dy-=distanceY;render();return true};return false
        }
    })
    init { scaleType=ScaleType.MATRIX; isClickable=true; contentDescription="Scan preview. Double tap to zoom; pinch to resize." }
    override fun onSizeChanged(w:Int,h:Int,oldw:Int,oldh:Int){super.onSizeChanged(w,h,oldw,oldh);render()}
    override fun setImageBitmap(bm: android.graphics.Bitmap?) { super.setImageBitmap(bm); post { render() } }
    override fun onTouchEvent(event: MotionEvent): Boolean {
        if(event.pointerCount>1 || zoom>1.01f) parent?.requestDisallowInterceptTouchEvent(true)
        pinch.onTouchEvent(event); gestures.onTouchEvent(event)
        if(event.actionMasked==MotionEvent.ACTION_UP || event.actionMasked==MotionEvent.ACTION_CANCEL) parent?.requestDisallowInterceptTouchEvent(false)
        return true
    }
    override fun performClick(): Boolean = super.performClick()
}
