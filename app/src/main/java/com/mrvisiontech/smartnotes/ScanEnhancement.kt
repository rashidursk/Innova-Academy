package com.mrvisiontech.smartnotes

import android.graphics.Bitmap
import kotlin.math.*

/** Local illumination estimate from bright pixels in a coarse grid. */
object ScanEnhancement {
 fun apply(source: Bitmap, mode: Int, intensity: Int = 100): Bitmap {
  if(intensity<=0) return source.copy(Bitmap.Config.ARGB_8888, false)
  val w=source.width; val h=source.height
  val step=maxOf(16, maxOf(w,h)/80)
  val cols=(w-1)/step+1; val rows=(h-1)/step+1
  val hist=Array(cols*rows){IntArray(256)}
  val red=FloatArray(hist.size); val green=FloatArray(hist.size); val blue=FloatArray(hist.size); val count=IntArray(hist.size)
  val line=IntArray(w)
  fun lum(p:Int)=((p shr 16 and 255)*77+(p shr 8 and 255)*150+(p and 255)*29) shr 8
  for(y in 0 until h step 2){ source.getPixels(line,0,w,0,y,w,1); for(x in 0 until w step 2) hist[(y/step)*cols+x/step][lum(line[x])]++ }
  val raw=FloatArray(hist.size){i -> val a=hist[i]; val target=(a.sum()*0.15).toInt().coerceAtLeast(1); var n=0; var v=255; while(v>0){n+=a[v];if(n>=target)break;v--}; maxOf(45,v).toFloat() }
  // Reject dark tiles dominated by ink using a local upper-quartile estimate.
  val paper=FloatArray(raw.size){i ->
   val x=i%cols; val y=i/cols; val neighbors=ArrayList<Float>(9)
   for(yy in maxOf(0,y-1)..minOf(rows-1,y+1)) for(xx in maxOf(0,x-1)..minOf(cols-1,x+1)) neighbors.add(raw[yy*cols+xx])
   neighbors.sort(); val upper=neighbors[(neighbors.size-1)*3/4]
   maxOf(raw[i], upper-18f)
  }
  val bg=FloatArray(raw.size){i -> val x=i%cols;val y=i/cols;var sum=0f;var n=0;for(yy in maxOf(0,y-1)..minOf(rows-1,y+1))for(xx in maxOf(0,x-1)..minOf(cols-1,x+1)){sum+=paper[yy*cols+xx];n++};sum/n }
  // Estimate paper chroma only from bright, nearly neutral samples.
  for(y in 0 until h step 3){source.getPixels(line,0,w,0,y,w,1);for(x in 0 until w step 3){
   val p=line[x];val i=(y/step)*cols+x/step;val r=p shr 16 and 255;val g=p shr 8 and 255;val b=p and 255
   if(lum(p)>=raw[i]-12 && maxOf(r,g,b)-minOf(r,g,b)<55){red[i]+=r;green[i]+=g;blue[i]+=b;count[i]++}
  }}
  fun chroma(a:FloatArray):FloatArray=FloatArray(a.size){i->
   val x=i%cols;val y=i/cols;var sum=0f;var n=0
   for(yy in maxOf(0,y-1)..minOf(rows-1,y+1))for(xx in maxOf(0,x-1)..minOf(cols-1,x+1)){val j=yy*cols+xx;sum+=a[j]-(red[j]*77+green[j]*150+blue[j]*29)/256f;n+=count[j]}
   if(n==0)0f else (sum/n).coerceIn(-24f,24f)
  }
  val cr=chroma(red);val cg=chroma(green);val cb=chroma(blue)
  val out=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888)
  val strengthMix=intensity.coerceIn(0,100)/100f
  fun clip(v:Float)=v.roundToInt().coerceIn(0,255)
  for(y in 0 until h){
   source.getPixels(line,0,w,0,y,w,1)
   val gy=(y.toFloat()/step-0.5f).coerceIn(0f,(rows-1).toFloat());val y0=gy.toInt();val y1=minOf(rows-1,y0+1);val fy=gy-y0
   for(x in 0 until w){
    val gx=(x.toFloat()/step-0.5f).coerceIn(0f,(cols-1).toFloat());val x0=gx.toInt();val x1=minOf(cols-1,x0+1);val fx=gx-x0
    val b=(bg[y0*cols+x0]*(1-fx)+bg[y0*cols+x1]*fx)*(1-fy)+(bg[y1*cols+x0]*(1-fx)+bg[y1*cols+x1]*fx)*fy
    val p=line[x];val l=lum(p)
    fun interp(a:FloatArray)= (a[y0*cols+x0]*(1-fx)+a[y0*cols+x1]*fx)*(1-fy)+(a[y1*cols+x0]*(1-fx)+a[y1*cols+x1]*fx)*fy
    val normalized=(l*250f/b.coerceAtLeast(45f)).coerceIn(0f,255f)
    // Continuous tone curve avoids a visible jump at the paper threshold.
    val clean=when {
     normalized>=245f -> 255f
     normalized>=195f -> 190f+(normalized-195f)*1.3f
     else -> normalized*(0.88f+0.09435897f*normalized/195f)
    }
    val v=when(mode){2->if(normalized<178f) 0f else 255f;3->l.toFloat();4->(clean-15f)*1.12f;5->normalized;else->clean}
    val color=mode==0 || mode==1 || mode==5
    val gain=if(mode==5) 0.65f else 1f
    val target=if(mode==5) l+(v-l)*gain else v
    val sat=if(mode==1) 1.15f else 1f
    val r0=clip(target+if(color)((p shr 16 and 255)-l-interp(cr))*sat else 0f)
    val g0=clip(target+if(color)((p shr 8 and 255)-l-interp(cg))*sat else 0f)
    val bl0=clip(target+if(color)((p and 255)-l-interp(cb))*sat else 0f)
    val mix=strengthMix; val r=clip((p shr 16 and 255)*(1-mix)+r0*mix); val g=clip((p shr 8 and 255)*(1-mix)+g0*mix); val bl=clip((p and 255)*(1-mix)+bl0*mix)
    line[x]=0xff000000.toInt() or (r shl 16) or (g shl 8) or bl
   };out.setPixels(line,0,w,0,y,w,1)
  }
  // Edge-aware smoothing of low-amplitude luminance noise, using only three rows.
  // Skip binary and grayscale modes; do not blur high-contrast text edges.
  if(mode==0 || mode==1 || mode==4 || mode==5){
   val prev=IntArray(w); val cur=IntArray(w); val next=IntArray(w); val dest=IntArray(w)
   val strength=intensity.coerceIn(0,100)/100f
   if(w>2 && h>2){
    out.getPixels(prev,0,w,0,0,w,1); out.getPixels(cur,0,w,0,1,w,1)
    for(y in 1 until h-1){
     out.getPixels(next,0,w,0,y+1,w,1); cur.copyInto(dest)
     for(x in 1 until w-1){
      val p=cur[x]; val l=lum(p)
      val a=lum(prev[x]); val b=lum(next[x]); val c=lum(cur[x-1]); val d=lum(cur[x+1])
      if(maxOf(abs(a-l),abs(b-l),abs(c-l),abs(d-l))<=12){
       val delta=((a+b+c+d)/4f-l)*0.45f*strength
       dest[x]=0xff000000.toInt() or (clip((p shr 16 and 255)+delta) shl 16) or (clip((p shr 8 and 255)+delta) shl 8) or clip((p and 255)+delta)
      }
     }
     out.setPixels(dest,0,w,0,y,w,1); cur.copyInto(prev); next.copyInto(cur)
    }
   }
  }
  // Mild luminance-only unsharp mask; preserve flat areas and strong edges.
  if(mode==0 || mode==1 || mode==4){
   val prev=IntArray(w);val cur=IntArray(w);val next=IntArray(w);val dest=IntArray(w)
   if(h>2 && w>2){out.getPixels(prev,0,w,0,0,w,1);out.getPixels(cur,0,w,0,1,w,1)
    for(y in 1 until h-1){out.getPixels(next,0,w,0,y+1,w,1);cur.copyInto(dest)
     for(x in 1 until w-1){val p=cur[x];val l=lum(p);val detail=l-(lum(prev[x])+lum(next[x])+lum(cur[x-1])+lum(cur[x+1]))/4f
      val d=if(abs(detail)<5f)0f else (detail*0.32f).coerceIn(-18f,18f)*intensity.coerceIn(0,100)/100f
      dest[x]=0xff000000.toInt() or (clip((p shr 16 and 255)+d) shl 16) or (clip((p shr 8 and 255)+d) shl 8) or clip((p and 255)+d)
     };out.setPixels(dest,0,w,0,y,w,1);cur.copyInto(prev);next.copyInto(cur)
    }
   }
  };return out
 }
}
