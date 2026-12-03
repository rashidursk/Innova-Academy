package com.mrvisiontech.smartnotes

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import org.opencv.android.OpenCVLoader
import org.opencv.android.Utils
import org.opencv.core.*
import org.opencv.imgproc.Imgproc
import kotlin.math.*

/** Local, bounded-resolution document detector. Low-confidence proposals are editor-only. */
object SmartCrop {
 private val loaded by lazy { try { OpenCVLoader.initLocal() } catch (_: LinkageError) { false } catch (_: Exception) { false } }
 private data class Candidate(val p:Array<Point>,val score:Double,val automatic:Boolean)
 fun detect(b:Bitmap):FloatArray? = find(b,false)
 fun suggest(b:Bitmap):FloatArray? = find(b,true)
 private fun find(b:Bitmap,allowProposal:Boolean):FloatArray? {
  if(!loaded || b.width<30 || b.height<30)return null
  val mats=ArrayList<Mat>()
  fun mat():Mat=Mat().also{mats.add(it)}
  fun kernel(x:Int,y:Int):Mat=Imgproc.getStructuringElement(Imgproc.MORPH_RECT,Size(x.toDouble(),y.toDouble())).also{mats.add(it)}
  val scale=min(1.0,760.0/max(b.width,b.height)); val w=max(1,(b.width*scale).roundToInt());val h=max(1,(b.height*scale).roundToInt())
  val small=Bitmap.createScaledBitmap(b,w,h,true)
  try {
   val rgba=mat();val gray=mat();val blur=mat();Utils.bitmapToMat(small,rgba);Imgproc.cvtColor(rgba,gray,Imgproc.COLOR_RGBA2GRAY);Imgproc.GaussianBlur(gray,blur,Size(5.0,5.0),0.0)
   val pixels=ByteArray(w*h);blur.get(0,0,pixels)
   fun sample(x:Double,y:Double):Double=(pixels[y.roundToInt().coerceIn(0,h-1)*w+x.roundToInt().coerceIn(0,w-1)].toInt() and 255).toDouble()
   val unit=min(w,h)/550.0
   fun sz(n:Int)=max(3,(n*unit).roundToInt() or 1)
   val radius=max(2.0,4*unit)
   fun edge(a:Point,c:Point,positive:Boolean):Pair<Double,Double> {
    val dx=c.x-a.x;val dy=c.y-a.y;val len=hypot(dx,dy);if(len<10)return 0.0 to 0.0
    val nx=-dy/len;val ny=dx/len;var hits=0;var total=0.0
    for(i in 0 until 25){val t=.12+.76*i/24;val x=a.x+dx*t;val y=a.y+dy*t
     val d=sample(x+nx*radius,y+ny*radius)-sample(x-nx*radius,y-ny*radius)
     val v=if(positive)max(0.0,d) else abs(d);if(v>8)hits++;total+=min(v,30.0)/30
    };return total/25 to hits/25.0
   }
   fun area(p:Array<Point>):Double=abs((0..3).sumOf{ i->val j=(i+1)%4;p[i].x*p[j].y-p[i].y*p[j].x })/2
   fun valid(p:Array<Point>):Boolean {
    if(p.any{it.x<2 || it.y<2 || it.x>w-3 || it.y>h-3})return false
    val f=area(p)/(w*h);if(f !in 0.07..0.94)return false
    return (0..3).all{i->val a=p[i];val c=p[(i+1)%4];val d=p[(i+2)%4];(c.x-a.x)*(d.y-c.y)-(c.y-a.y)*(d.x-c.x)>w*h*.004}
   }
   fun ordered(points:Array<Point>):Array<Point>{val cx=points.map{it.x}.average();val cy=points.map{it.y}.average();val q=points.sortedBy{atan2(it.y-cy,it.x-cx)};val start=q.indices.minByOrNull{q[it].x/w+q[it].y/h}?:0;return Array(4){q[(start+it)%4]}}
   // Text morphology finds printed content even when white paper sits on white paper.
   val bg=mat();val dark=mat();val text=mat();val bright=mat();val labels=mat();val stats=mat();val centers=mat()
   Imgproc.morphologyEx(gray,bg,Imgproc.MORPH_CLOSE,kernel(sz(15),sz(15)));Core.subtract(bg,gray,dark)
   Imgproc.threshold(dark,text,30.0,255.0,Imgproc.THRESH_BINARY);Imgproc.threshold(bg,bright,195.0,255.0,Imgproc.THRESH_BINARY);Core.bitwise_and(text,bright,text)
   val n=Imgproc.connectedComponentsWithStats(text,labels,stats,centers,8,CvType.CV_32S)
   val keep=BooleanArray(n);for(i in 1 until n){val a=IntArray(5);stats.get(i,0,a);keep[i]=a[2] in 1..max(2,(26*unit).roundToInt()) && a[3] in max(1,(2*unit).roundToInt())..max(3,(15*unit).roundToInt()) && a[4] in max(2,(3*unit*unit).roundToInt())..max(8,(150*unit*unit).roundToInt())}
   val ids=IntArray(w*h);labels.get(0,0,ids);val mask=ByteArray(w*h){if(keep[ids[it]])(-1).toByte() else 0};val glyphs=mat();glyphs.create(h,w,CvType.CV_8UC1);glyphs.put(0,0,mask)
   val joined=mat();Imgproc.morphologyEx(glyphs,joined,Imgproc.MORPH_CLOSE,kernel(sz(25),sz(9)))
   fun contours(input:Mat,mode:Int,visit:(MatOfPoint)->Unit){val list=ArrayList<MatOfPoint>();val hierarchy=Mat();try{Imgproc.findContours(input,list,hierarchy,mode,Imgproc.CHAIN_APPROX_SIMPLE);for(c in list)visit(c)}finally{list.forEach{it.release()};hierarchy.release()}}
   var textBox:Rect?=null;var textScore=0.0
   contours(joined,Imgproc.RETR_EXTERNAL){c->val r=Imgproc.boundingRect(c);val f=r.area()/(w*h);val center= hypot((r.x+r.width/2.0)/w-.5,(r.y+r.height/2.0)/h-.5);val score=f*(1-center);if(f>.065 && r.width>w*.20 && r.height>h*.13 && center<.30 && score>textScore){textBox=r;textScore=score}}
   val r=textBox
   var best:Candidate?=null
   fun offer(p:Array<Point>,score:Double,auto:Boolean){if(valid(p) && (auto || allowProposal) && (best==null || score>best!!.score))best=Candidate(p,score,auto)}
   // Closed contours at different exposures; do not select a frame-sized background.
   val edges=mat();val closed=mat();val binary=mat();val ck=kernel(5,5)
   fun evaluate(input:Mat){contours(input,Imgproc.RETR_LIST){c->
    if(Imgproc.contourArea(c)<w*h*.065)return@contours
    val f=MatOfPoint2f(*c.toArray());val approx=MatOfPoint2f();try{
     val peri=Imgproc.arcLength(f,true)
     for(eps in listOf(.015,.025,.04)){
      Imgproc.approxPolyDP(f,approx,peri*eps,true);val a=approx.toArray();if(a.size!=4)continue;val p=ordered(a);if(!valid(p))continue
      val fraction=area(p)/(w*h);val cx=p.map{it.x}.average();val cy=p.map{it.y}.average();val center=hypot(cx/w-.5,cy/h-.5)
      if(center>.32)continue
      val support=(0..3).map{edge(p[it],p[(it+1)%4],false).second};val weak=support.minOrNull()?:0.0;val mean=support.average()
      val light=(1..5).flatMap{iy->(1..5).map{ix->val u=ix/6.0;val v=iy/6.0;sample((1-v)*(p[0].x*(1-u)+p[1].x*u)+v*(p[3].x*(1-u)+p[2].x*u),(1-v)*(p[0].y*(1-u)+p[1].y*u)+v*(p[3].y*(1-u)+p[2].y*u))}}.average()
      if(light<135 || weak<.32 || mean<.55)continue
      if(r!=null){val x=r.x+r.width/2.0;val y=r.y+r.height/2.0;val contains=(0..3).all{ i->val aa=p[i];val bb=p[(i+1)%4];(bb.x-aa.x)*(y-aa.y)-(bb.y-aa.y)*(x-aa.x)>0 };if(!contains || area(p)<r.area()*.85 || area(p)>r.area()*2.7)continue}
      offer(p,1.1+weak+mean*.6+fraction*.25-center*.5,weak>=.40 && mean>=.60)
     }
    }finally{f.release();approx.release()}
   }}
   for(t in listOf(24.0,48.0,72.0)){Imgproc.Canny(blur,edges,t,t*2.5);Imgproc.morphologyEx(edges,closed,Imgproc.MORPH_CLOSE,ck);evaluate(closed)}
   for(t in listOf(0.0,160.0,205.0,235.0)){Imgproc.threshold(blur,binary,t,255.0,if(t==0.0)Imgproc.THRESH_BINARY or Imgproc.THRESH_OTSU else Imgproc.THRESH_BINARY);evaluate(binary)}
   // Content-guided side search for a book or document with partly invisible edges.
   if(r!=null){
    data class Side(val a:Point,val b:Point,val support:Double,val score:Double)
    val sides=ArrayList<Side>();val x0=r.x.toDouble();val y0=r.y.toDouble();val x1=x0+r.width;val y1=y0+r.height
    for(k in 0..3){var winner:Side?=null;val span=if(k%2==0)r.height else r.width;val target=span*.075
     val maxOff=max(5,(span*.16).roundToInt());val step=max(1,unit.roundToInt());val maxTilt=max(3,(min(w,h)*.025).roundToInt());val tiltStep=max(2,maxTilt/3)
     for(off in max(2,(span*.015).roundToInt())..maxOff step step)for(tilt in -maxTilt..maxTilt step tiltStep){
      val t=tilt/2.0;val o=off.toDouble();val ab=when(k){0->Point(x0,y0-o-t) to Point(x1,y0-o+t);1->Point(x1+o-t,y0) to Point(x1+o+t,y1);2->Point(x1,y1+o+t) to Point(x0,y1+o-t);else->Point(x0-o+t,y1) to Point(x0-o-t,y0)}
      if(listOf(ab.first,ab.second).any{it.x<radius || it.y<radius || it.x>=w-radius || it.y>=h-radius})continue
      val e=edge(ab.first,ab.second,true);val score=e.first+e.second*.4-abs(off-target)/span*2.0
      if(winner==null || score>winner.score)winner=Side(ab.first,ab.second,e.second,score)
     }; if(winner!=null)sides.add(winner)
    }
    if(sides.size==4){
     fun intersect(a:Side,b:Side):Point {val dx=a.b.x-a.a.x;val dy=a.b.y-a.a.y;val ex=b.b.x-b.a.x;val ey=b.b.y-b.a.y;val det=dx*ey-dy*ex;if(abs(det)<1e-6)return Point(-1.0,-1.0);val t=((b.a.x-a.a.x)*ey-(b.a.y-a.a.y)*ex)/det;return Point(a.a.x+t*dx,a.a.y+t*dy)}
     val p=Array(4){intersect(sides[(it+3)%4],sides[it])};val supports=sides.map{it.support};val weak=supports.minOrNull()?:0.0;val mean=supports.average();val verified=supports.count{it>=.28}
     if(verified>=2 && mean>=.30){val auto=weak>=.28 && mean>=.55;offer(p,if(auto)1.65+mean*.5+weak*.2 else .5+mean,auto)}
    }
   }
   return best?.p?.flatMap{listOf((it.x*b.width/w).toFloat(),(it.y*b.height/h).toFloat())}?.toFloatArray()
  } catch(e:Exception){android.util.Log.w("SmartCrop","Detection failed",e);return null} catch(e:LinkageError){return null}
  finally{mats.asReversed().forEach{it.release()};if(small!==b)small.recycle()}
 }
 private fun validCrop(p:FloatArray,b:Bitmap):Boolean=p.size==8 && (0..3).all{i->val j=(i+1)%4;val k=(i+2)%4;(p[2*j]-p[2*i])*(p[2*k+1]-p[2*j+1])-(p[2*j+1]-p[2*i+1])*(p[2*k]-p[2*j])>b.width.toFloat()*b.height*.002f}
 fun crop(b:Bitmap,p:FloatArray):Bitmap {require(validCrop(p,b));fun dist(i:Int,j:Int)=hypot(p[2*i]-p[2*j],p[2*i+1]-p[2*j+1])
 val w=max(dist(0,1),dist(2,3));val h=max(dist(0,3),dist(1,2));val s=min(1f,4096f/max(w,h));val ow=max(1,(w*s).toInt());val oh=max(1,(h*s).toInt());val m=Matrix();require(m.setPolyToPoly(p,0,floatArrayOf(0f,0f,ow.toFloat(),0f,ow.toFloat(),oh.toFloat(),0f,oh.toFloat()),0,4));return Bitmap.createBitmap(ow,oh,Bitmap.Config.ARGB_8888).also{Canvas(it).apply{drawColor(Color.WHITE);drawBitmap(b,m,Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))}} }
}
