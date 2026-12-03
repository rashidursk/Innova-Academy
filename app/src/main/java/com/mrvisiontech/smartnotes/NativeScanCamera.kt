package com.mrvisiontech.smartnotes

import android.app.Dialog
import android.graphics.*
import android.view.*
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.camera.core.*
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import java.util.concurrent.Executors

class NativeScanCamera(private val host: AppCompatActivity, private val captured:(Bitmap)->Unit): Dialog(host, android.R.style.Theme_Material_NoActionBar) {
 private val worker=Executors.newSingleThreadExecutor()
 private var provider:ProcessCameraProvider?=null
 private var capture:ImageCapture?=null
 private var analysis:ImageAnalysis?=null
 private var camera:androidx.camera.core.Camera?=null
 private var busy=false
 private var count=0
 private var autoCapture=false
 private var stableSince=0L
 private var previousCorners:FloatArray?=null
 private var armed=true
 private var missingSince=0L
 private var last=0L
 private val main=ContextCompat.getMainExecutor(host)
 private val preview=PreviewView(host).apply {scaleType=PreviewView.ScaleType.FILL_CENTER;implementationMode=PreviewView.ImplementationMode.COMPATIBLE}
 private val status=TextView(host).apply {setTextColor(Color.WHITE);gravity=Gravity.CENTER;text="Find document"}
 private val outline=object:View(host){
  var corners:FloatArray?=null;var ratio=1f
  private val pen=Paint(Paint.ANTI_ALIAS_FLAG).apply {color=0xff22cc88.toInt();strokeWidth=5f;style=Paint.Style.STROKE}
  override fun onDraw(c:Canvas){super.onDraw(c);val p=corners?:return;val w=maxOf(width.toFloat(),height*ratio);val h=w/ratio;val x=(width-w)/2;val y=(height-h)/2;val path=Path();for(i in 0..3){val a=x+p[i*2]*w;val b=y+p[i*2+1]*h;if(i==0)path.moveTo(a,b)else path.lineTo(a,b)};path.close();c.drawPath(path,pen)}
 }
 override fun onCreate(state:android.os.Bundle?){super.onCreate(state);window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE);val root=FrameLayout(host);root.addView(preview,FrameLayout.LayoutParams(-1,-1));root.addView(outline,FrameLayout.LayoutParams(-1,-1));fun dp(n:Int):Int { return (n*host.resources.displayMetrics.density).toInt() }
 val controls=LinearLayout(host).apply{orientation=LinearLayout.VERTICAL;setPadding(dp(12),dp(8),dp(12),dp(8));background=android.graphics.drawable.GradientDrawable().apply{setColor(0xdd142c36.toInt());cornerRadius=dp(22).toFloat()}};controls.addView(status);controls.addView(Switch(host).apply {text="Auto capture";setTextColor(Color.WHITE);setOnCheckedChangeListener { _, enabled -> autoCapture=enabled;stableSince=0L;previousCorners=null;armed=true;missingSince=0L } });val row=LinearLayout(host).apply{gravity=Gravity.CENTER};fun action(label:String,color:Int,run:()->Unit){row.addView(com.google.android.material.button.MaterialButton(host).apply{text=label;setTextColor(Color.WHITE);backgroundTintList=android.content.res.ColorStateList.valueOf(color);cornerRadius=dp(24);setOnClickListener{run()}},LinearLayout.LayoutParams(0,dp(64),1f).apply{setMargins(dp(3),0,dp(3),0)})};action("Flash",0xff34556b.toInt()){camera?.let{if(it.cameraInfo.hasFlashUnit())it.cameraControl.enableTorch(it.cameraInfo.torchState.value!=TorchState.ON)}};action("Capture",0xff00796b.toInt()){take()};action("Done",0xff34556b.toInt()){dismiss()};controls.addView(row);root.addView(controls,FrameLayout.LayoutParams(-1,-2,Gravity.BOTTOM).apply{setMargins(dp(12),0,dp(12),dp(12))});setContentView(root);window?.setLayout(-1,-1);window?.statusBarColor=0xff142c36.toInt();window?.navigationBarColor=0xff142c36.toInt();androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(root){v,i->val bars=i.getInsets(androidx.core.view.WindowInsetsCompat.Type.systemBars() or androidx.core.view.WindowInsetsCompat.Type.displayCutout());v.setPadding(bars.left,bars.top,bars.right,bars.bottom);i};androidx.core.view.ViewCompat.requestApplyInsets(root);val future=ProcessCameraProvider.getInstance(host);future.addListener({if(isShowing){try{provider=future.get();val p=Preview.Builder().build().also{it.setSurfaceProvider(preview.surfaceProvider)};capture=ImageCapture.Builder().setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY).build();analysis=ImageAnalysis.Builder().setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST).setTargetResolution(android.util.Size(640,480)).build().also{it.setAnalyzer(worker){image->analyze(image)}};camera=provider!!.bindToLifecycle(host,CameraSelector.DEFAULT_BACK_CAMERA,p,capture!!,analysis!!)}catch(e:Exception){status.text="Camera unavailable: ${e.message}"}}},main)}
 private fun analyze(image:ImageProxy){try{val now=android.os.SystemClock.elapsedRealtime();if(now-last<300)return;last=now;val plane=image.planes[0];val w=image.width;val h=image.height;val step=maxOf(1,maxOf(w,h)/320);val sw=w/step;val sh=h/step;val pixels=IntArray(sw*sh);val buf=plane.buffer;for(y in 0 until sh)for(x in 0 until sw){val v=buf.get(y*step*plane.rowStride+x*step*plane.pixelStride).toInt() and 255;pixels[y*sw+x]=Color.rgb(v,v,v)};val raw=Bitmap.createBitmap(pixels,sw,sh,Bitmap.Config.ARGB_8888);val b=Bitmap.createBitmap(raw,0,0,sw,sh,Matrix().apply{postRotate(image.imageInfo.rotationDegrees.toFloat())},true);try{val p=SmartCrop.detect(b);val ratio=b.width.toFloat()/b.height;val normalized=p?.mapIndexed{i,v->v/(if(i%2==0)b.width else b.height)}?.toFloatArray();main.execute{if(isShowing){outline.corners=normalized;outline.ratio=ratio;outline.invalidate();if(!busy){status.text=if(p==null)"Find document · $count pages" else "Document detected · $count pages";updateAutoCapture(normalized)}}}}finally{if(b!==raw)b.recycle();raw.recycle()}}catch(_:Exception){}finally{image.close()}}
 private fun updateAutoCapture(corners:FloatArray?){
  if(!autoCapture || busy)return
  val now=android.os.SystemClock.elapsedRealtime()
  if(corners==null){previousCorners=null;stableSince=0L;if(missingSince==0L)missingSince=now;if(now-missingSince>=700)armed=true;return}
  missingSince=0L
  val prev=previousCorners
  previousCorners=corners.copyOf()
  if(!armed){status.text="Move document away for next page · $count pages";return}
  if(prev==null || corners.indices.any { kotlin.math.abs(corners[it]-prev[it])>0.018f }){stableSince=now;return}
  if(stableSince==0L)stableSince=now
  if(now-stableSince>=1100){armed=false;stableSince=0L;take()}else status.text="Hold steady · $count pages"
 }
 private fun take(){val c=capture?:return;if(busy)return;busy=true;if(autoCapture){armed=false;stableSince=0L};status.text="Capturing…";c.targetRotation=preview.display?.rotation?:Surface.ROTATION_0;c.takePicture(worker,object:ImageCapture.OnImageCapturedCallback(){override fun onCaptureSuccess(image:ImageProxy){try{val buf=image.planes[0].buffer;val bytes=ByteArray(buf.remaining());buf.get(bytes);val opts=BitmapFactory.Options().apply{inJustDecodeBounds=true};BitmapFactory.decodeByteArray(bytes,0,bytes.size,opts);var sample=1;while(maxOf(opts.outWidth,opts.outHeight)/sample>4096)sample*=2;val raw=BitmapFactory.decodeByteArray(bytes,0,bytes.size,BitmapFactory.Options().apply{inSampleSize=sample})?:error("Invalid image");val b=Bitmap.createBitmap(raw,0,0,raw.width,raw.height,Matrix().apply{postRotate(image.imageInfo.rotationDegrees.toFloat())},true);if(b!==raw)raw.recycle();main.execute{busy=false;if(isShowing){count++;captured(b);status.text="$count pages captured"}else b.recycle()}}catch(e:Exception){main.execute{busy=false;status.text="Capture failed"}}finally{image.close()}};override fun onError(exception:ImageCaptureException){main.execute{busy=false;status.text="Capture failed"}}})}
 override fun onStop(){analysis?.clearAnalyzer();provider?.unbindAll();worker.shutdown();super.onStop()}
}
