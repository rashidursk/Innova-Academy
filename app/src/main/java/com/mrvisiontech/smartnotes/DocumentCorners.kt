package com.mrvisiontech.smartnotes

import android.content.Context
import android.graphics.*
import android.view.MotionEvent
import android.view.View
import kotlin.math.*

class DocumentCorners(context: Context, private val bitmap: Bitmap): View(context) {
 private val corners = FloatArray(8)
 private val bounds = RectF()
 private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
 private var active = -1
 init { reset() }
 fun reset(){ val w=bitmap.width.toFloat(); val h=bitmap.height.toFloat(); floatArrayOf(0f,0f,w,0f,w,h,0f,h).copyInto(corners); invalidate() }
 fun detect():Boolean {
  val found=SmartCrop.suggest(bitmap) ?: return false
  found.copyInto(corners); invalidate(); return true
 }
 private fun valid(p:FloatArray):Boolean = (0..3).all { i -> val j=(i+1)%4; val k=(i+2)%4; val ax=p[2*j]-p[2*i];val ay=p[2*j+1]-p[2*i+1];val bx=p[2*k]-p[2*j];val by=p[2*k+1]-p[2*j+1]; ax*by-ay*bx>bitmap.width.toFloat()*bitmap.height*0.002f }
 override fun onDraw(canvas:Canvas){ super.onDraw(canvas); val s=min(width.toFloat()/bitmap.width,height.toFloat()/bitmap.height)*0.92f; val w=bitmap.width*s; val h=bitmap.height*s; bounds.set((width-w)/2,(height-h)/2,(width+w)/2,(height+h)/2); paint.color=Color.WHITE;paint.style=Paint.Style.FILL; canvas.drawBitmap(bitmap,null,bounds,paint); val path=Path(); for(i in 0..3){val x=bounds.left+corners[2*i]*s;val y=bounds.top+corners[2*i+1]*s;if(i==0)path.moveTo(x,y)else path.lineTo(x,y)};path.close();paint.color=0xff00bfa5.toInt();paint.style=Paint.Style.STROKE;paint.strokeWidth=3f;canvas.drawPath(path,paint);paint.style=Paint.Style.FILL;for(i in 0..3)canvas.drawCircle(bounds.left+corners[2*i]*s,bounds.top+corners[2*i+1]*s,12f,paint); if(active>=0){ val cx=(corners[2*active]).toInt().coerceIn(0,bitmap.width-1); val cy=(corners[2*active+1]).toInt().coerceIn(0,bitmap.height-1); val r=max(8,min(bitmap.width,bitmap.height)/18); val src=Rect(max(0,cx-r),max(0,cy-r),min(bitmap.width,cx+r+1),min(bitmap.height,cy+r+1)); val size=min(width,height)*0.30f; val left=if(active==0 || active==3) width-size-8f else 8f; val dst=RectF(left,8f,left+size,8f+size); canvas.drawBitmap(bitmap,src,dst,paint); paint.color=Color.GREEN; paint.style=Paint.Style.STROKE; canvas.drawRect(dst,paint); val mx=dst.left+(cx-src.left)*dst.width()/src.width(); val my=dst.top+(cy-src.top)*dst.height()/src.height(); canvas.drawLine(mx-10,my,mx+10,my,paint); canvas.drawLine(mx,my-10,mx,my+10,paint); paint.style=Paint.Style.FILL } }
 override fun onTouchEvent(e:MotionEvent):Boolean { if(bounds.width()<=0)return false; val x=((e.x-bounds.left)/bounds.width()*bitmap.width).coerceIn(0f,bitmap.width.toFloat());val y=((e.y-bounds.top)/bounds.height()*bitmap.height).coerceIn(0f,bitmap.height.toFloat());when(e.actionMasked){MotionEvent.ACTION_DOWN->{active=(0..3).minByOrNull { hypot(corners[2*it]-x,corners[2*it+1]-y) } ?: -1;parent.requestDisallowInterceptTouchEvent(true)};MotionEvent.ACTION_MOVE->{if(active>=0){corners[2*active]=x;corners[2*active+1]=y;invalidate()}};MotionEvent.ACTION_UP,MotionEvent.ACTION_CANCEL->{active=-1;parent.requestDisallowInterceptTouchEvent(false);performClick()}};return true }
 override fun performClick():Boolean {super.performClick();return true}
 fun correct():Bitmap { require(valid(corners)){"Corners must form a convex document outline"};
 fun distance(a:Int,b:Int)=hypot(corners[2*a]-corners[2*b],corners[2*a+1]-corners[2*b+1])
 val w=max(distance(0,1),distance(3,2));val h=max(distance(0,3),distance(1,2));val s=min(1f,4096f/max(w,h));val ow=max(1,(w*s).toInt());val oh=max(1,(h*s).toInt());val matrix=Matrix();require(matrix.setPolyToPoly(corners,0,floatArrayOf(0f,0f,ow.toFloat(),0f,ow.toFloat(),oh.toFloat(),0f,oh.toFloat()),0,4));return Bitmap.createBitmap(ow,oh,Bitmap.Config.ARGB_8888).also { val c=Canvas(it);c.drawColor(Color.WHITE);c.drawBitmap(bitmap,matrix,Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)) } }
}
