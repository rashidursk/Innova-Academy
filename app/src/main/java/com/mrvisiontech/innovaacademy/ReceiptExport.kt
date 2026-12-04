package com.mrvisiontech.innovaacademy

import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.ui.Alignment
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.math.RoundingMode
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private data class ReceiptDetails(val number:String,val student:String,val fee:String,val date:String,val method:String,val received:String,val charge:String,val discount:String,val paid:String,val due:String){
 companion object {
  fun from(c:JSONObject,p:JSONObject):ReceiptDetails {
   fun money(o:JSONObject,k:String)=o.optString(k).toBigDecimalOrNull()?.setScale(2,RoundingMode.HALF_UP)?.toPlainString()?:"—"
   val raw=p.optString("date")
   val date=runCatching{OffsetDateTime.parse(raw).atZoneSameInstant(ZoneId.of("Asia/Kolkata")).format(DateTimeFormatter.ofPattern("dd MMM yyyy, hh:mm a",Locale.ENGLISH))+" IST"}.getOrDefault(raw)
   return ReceiptDetails(p.optString("receipt"),c.optString("name"),c.optString("kind").let{if(it.equals("Monthly",true)) "Monthly Fee" else it}+" / "+runCatching{java.time.YearMonth.parse(c.optString("period").take(7)).format(DateTimeFormatter.ofPattern("MMMM yyyy",Locale.ENGLISH))}.getOrDefault(c.optString("period").take(7)),date,p.optString("method"),money(p,"amount"),money(c,"amount"),money(c,"discount"),money(c,"paid"),money(c,"due"))
  }
 }
 fun filename()=number.replace(Regex("[^A-Za-z0-9_-]"),"_").take(100).ifBlank{"receipt"}+".pdf"
}
private const val balanceNote="Charge totals and outstanding balance reflect the current ledger, not the balance at the time of this payment."

private fun drawReceipt(context:android.content.Context,c:Canvas,r:ReceiptDetails,contact:String){
 val p=Paint(Paint.ANTI_ALIAS_FLAG)
 val green=Color.rgb(0,92,75); val ink=Color.rgb(25,42,46); val muted=Color.rgb(77,94,99); val pale=Color.rgb(237,247,244)
 fun rect(x:Float,y:Float,w:Float,h:Float,color:Int){p.color=color;c.drawRect(x,y,x+w,y+h,p)}
 fun text(s:String,x:Float,y:Float,size:Float,color:Int=ink,bold:Boolean=false,width:Float=515f){
  p.color=color;p.typeface=if(bold)Typeface.create(Typeface.DEFAULT,Typeface.BOLD) else Typeface.DEFAULT;p.textSize=size
  val clean=s.replace('\n',' ').replace('\r',' ');p.textSize=size*minOf(1f,width/p.measureText(clean).coerceAtLeast(1f));c.drawText(clean,x,y,p)
 }
 c.drawColor(Color.WHITE)
 drawAcademyBrand(context,c,465f,12f,100f)
 text("INNOVA ACADEMY",32f,36f,24f,green,true,420f)
 text("Learn • Grow • Succeed",32f,54f,11f,muted)
 text("FEE PAYMENT RECEIPT",32f,75f,14f,ink,true)
 text(contact,32f,94f,10f,muted,width=425f)
 rect(32f,115f,531f,1f,green)
 text("Receipt: "+r.number,32f,132f,10f,ink,true)
 rect(32f,142f,531f,40f,pale)
 text("AMOUNT RECEIVED",42f,158f,10f,green,true)
 text("INR "+r.received,285f,170f,22f,green,true,265f)
 val details=listOf("Student" to r.student,"Fee / Month" to r.fee,"Payment Date" to r.date,"Payment Method" to r.method)
 details.forEachIndexed{i,(label,value)->val y=200f+i*20f;text(label,32f,y,11f,muted,width=145f);text(value,185f,y,12f,ink,true,378f);rect(32f,y+5f,531f,0.5f,Color.LTGRAY)}
 text("CURRENT FEE LEDGER",32f,282f,11f,green,true)
 val totals=listOf("Original Charge" to r.charge,"Discount" to r.discount,"Total Paid" to r.paid,"Outstanding Balance" to r.due)
 totals.forEachIndexed{i,(label,value)->val y=300f+i*18f;if(i==3)rect(32f,y-13f,531f,18f,pale);text(label,42f,y,11f,ink,i==3,260f);text("INR "+value,330f,y,12f,if(i==3)green else ink,true,220f)}
 text("Balance reflects current ledger, not the balance at payment time.",32f,372f,9f,muted)
 text("Computer-generated receipt • Thank You!",32f,396f,10f,ink,true)
 rect(420f,390f,143f,0.6f,muted)
 text("Authorized Signature",420f,404f,9f,muted)
 rect(32f,416f,531f,0.6f,green)
}

private fun receiptHeight(width:Int,showLogo:Boolean)=if(width==595)842 else if(showLogo)310 else 258
private fun receiptPdf(context:android.content.Context,r:ReceiptDetails,width:Int,showLogo:Boolean=true,contact:String=""):ByteArray {
 val doc=PdfDocument()
 try {
  val page=doc.startPage(PdfDocument.PageInfo.Builder(width,receiptHeight(width,showLogo),1).create())
  if(width==595)drawReceipt(context,page.canvas,r,contact) else {
   val c=page.canvas; c.drawColor(Color.WHITE); val p=Paint(Paint.ANTI_ALIAS_FLAG).apply{color=Color.BLACK}
   val margin=9f; val available=width-2*margin
   val logoSize=if(width==164)43f else 50f
   val logo=android.graphics.BitmapFactory.decodeResource(context.resources,R.drawable.academy_receipt_mono)
   if(logo!=null){
    try { if(showLogo){ val left=(width-logoSize)/2f; c.drawBitmap(logo,null,android.graphics.RectF(left,8f,left+logoSize,8f+logoSize),Paint(Paint.FILTER_BITMAP_FLAG)) } } finally { logo.recycle() }
   }
   var y=if(showLogo)logoSize+20f else 16f
   fun line(value:String,bold:Boolean=false,size:Float=10f,center:Boolean=false){
    p.typeface=if(bold)Typeface.DEFAULT_BOLD else Typeface.DEFAULT;p.textSize=size
    val clean=value.replace('\n',' ').replace('\r',' ')
    p.textSize=size*minOf(1f,available/p.measureText(clean).coerceAtLeast(1f));c.drawText(clean,if(center)(width-p.measureText(clean))/2f else margin,y,p);y+=12f
   }
   line("INNOVA ACADEMY",true,12f,true);line("Learn • Grow • Succeed",false,8f,true);line("FEE PAYMENT RECEIPT",true,10f,true)
   line("Receipt: "+r.number.take(19),false,9f);line(r.number.drop(19),false,9f)
   line("Student: "+r.student,true);line(r.fee);line(r.date);line("Method: "+r.method)
   line("RECEIVED: INR "+r.received,true,12f);line("CURRENT LEDGER",true)
   line("Charge: INR "+r.charge);line("Discount: INR "+r.discount);line("Total Paid: INR "+r.paid);line("Due: INR "+r.due,true)
   line("Balance reflects current ledger.",false,8f);line("Thank You!",true,10f,true)
  }
  doc.finishPage(page);return java.io.ByteArrayOutputStream().use{doc.writeTo(it);it.toByteArray()}
 }finally{doc.close()}
}
private fun printReceipt(ctx:android.content.Context,bytes:ByteArray,width:Int,name:String,showLogo:Boolean){
 val manager=ctx.getSystemService(android.content.Context.PRINT_SERVICE) as android.print.PrintManager
 val adapter=object:android.print.PrintDocumentAdapter(){
  override fun onLayout(oldAttributes:android.print.PrintAttributes?,newAttributes:android.print.PrintAttributes?,signal:android.os.CancellationSignal,callback:LayoutResultCallback,extras:android.os.Bundle?){
   if(signal.isCanceled){callback.onLayoutCancelled();return}
   callback.onLayoutFinished(android.print.PrintDocumentInfo.Builder(name).setContentType(android.print.PrintDocumentInfo.CONTENT_TYPE_DOCUMENT).setPageCount(1).build(),oldAttributes!=newAttributes)
  }
  override fun onWrite(pages:Array<out android.print.PageRange>,destination:android.os.ParcelFileDescriptor,signal:android.os.CancellationSignal,callback:WriteResultCallback){
   try{if(signal.isCanceled){callback.onWriteCancelled();return};if(pages.none{it.start<=0&&it.end>=0}){callback.onWriteFinished(emptyArray());return};java.io.FileOutputStream(destination.fileDescriptor).use{it.write(bytes)};if(signal.isCanceled)callback.onWriteCancelled() else callback.onWriteFinished(arrayOf(android.print.PageRange(0,0)))}catch(e:Exception){callback.onWriteFailed("Unable to write receipt")}
  }
 }
 val media=if(width==595)android.print.PrintAttributes.MediaSize.ISO_A4 else android.print.PrintAttributes.MediaSize("receipt-$width",if(width==164)"58 mm receipt" else "80 mm receipt",if(width==164)2283 else 3150,(receiptHeight(width,showLogo)*1000/72))
 manager.print(name,adapter,android.print.PrintAttributes.Builder().setMediaSize(media).setMinMargins(android.print.PrintAttributes.Margins.NO_MARGINS).setColorMode(if(width==595)android.print.PrintAttributes.COLOR_MODE_COLOR else android.print.PrintAttributes.COLOR_MODE_MONOCHROME).build())
}
@Composable fun ReceiptExport(charge:JSONObject,payment:JSONObject,autoOpen:Boolean=false,contact:String="",onClose:(()->Unit)?=null){
 val ctx=LocalContext.current;val scope=rememberCoroutineScope();val receipt=ReceiptDetails.from(charge,payment)
 var preview by remember{mutableStateOf(autoOpen)};var width by remember{mutableStateOf(595)};var busy by remember{mutableStateOf(false)};var status by remember{mutableStateOf("")};var bitmap by remember{mutableStateOf<android.graphics.Bitmap?>(null)};var pdf by remember{mutableStateOf<ByteArray?>(null)};var zoom by remember{mutableStateOf(1f)};var pending by remember{mutableStateOf<ByteArray?>(null)}
 val receiptPrefs=remember{ctx.getSharedPreferences("thermal_printer",android.content.Context.MODE_PRIVATE)}
 var showLogo by remember{mutableStateOf(receiptPrefs.getBoolean("logo",true))}
 var thermal by remember{mutableStateOf(false)}
 fun close(){preview=false;bitmap=null;pdf=null;onClose?.invoke()}
 val launcher=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")){uri->val data=pending;pending=null;if(uri!=null&&data!=null){scope.launch{try{withContext(Dispatchers.IO){ctx.contentResolver.openOutputStream(uri,"w")?.use{it.write(data)}?:error("No stream")};status="PDF saved"}catch(e:CancellationException){throw e}catch(e:Exception){status="Save failed"}}}}
 LaunchedEffect(preview,width,receipt,showLogo,contact){if(preview){busy=true;bitmap=null;pdf=null;zoom=1f;status="";try{val result=withContext(Dispatchers.IO){val bytes=receiptPdf(ctx,receipt,width,showLogo,contact);val f=java.io.File.createTempFile("receipt-preview-",".pdf",ctx.cacheDir);try{f.writeBytes(bytes);android.graphics.pdf.PdfRenderer(android.os.ParcelFileDescriptor.open(f,android.os.ParcelFileDescriptor.MODE_READ_ONLY)).use{renderer->renderer.openPage(0).use{page->val scale=minOf((if(width==595) 1000.0 else 800.0)/page.width,2400.0/page.height);val b=android.graphics.Bitmap.createBitmap((page.width*scale).toInt().coerceAtLeast(1),(page.height*scale).toInt().coerceAtLeast(1),android.graphics.Bitmap.Config.ARGB_8888);b.eraseColor(Color.WHITE);page.render(b,null,null,android.graphics.pdf.PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY);bytes to b}}}finally{f.delete()}};pdf=result.first;bitmap=result.second}catch(e:CancellationException){throw e}catch(e:Exception){status="Unable to generate PDF"}finally{busy=false}}}
 if(!autoOpen)TextButton(onClick={preview=true}){Text("Open PDF Receipt")}
 if(preview)androidx.compose.ui.window.Dialog(onDismissRequest={close()},properties=androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth=false,decorFitsSystemWindows=true)){
  Surface(Modifier.fillMaxWidth().fillMaxHeight(0.92f).padding(4.dp),shape=MaterialTheme.shapes.large){Column(Modifier.fillMaxSize().padding(8.dp),verticalArrangement=Arrangement.spacedBy(2.dp)){
   Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text("Fee Receipt",style=MaterialTheme.typography.titleLarge);TextButton(onClick={close()}){Text("Close")}}
   Row(horizontalArrangement=Arrangement.spacedBy(5.dp)){listOf(595 to "A4",164 to "58 mm",227 to "80 mm").forEach{(w,label)->FilterChip(selected=width==w,onClick={width=w},label={Text(label)})}}
   if(width!=595)Row{Checkbox(checked=showLogo,onCheckedChange={showLogo=it;receiptPrefs.edit().putBoolean("logo",it).apply()});Text("Print Logo",Modifier.padding(top=12.dp))}
   Row(horizontalArrangement=Arrangement.spacedBy(4.dp)){TextButton(onClick={zoom=(zoom-0.25f).coerceAtLeast(1f)}){Text("Zoom −")};TextButton(onClick={zoom=(zoom+0.25f).coerceAtMost(3f)}){Text("Zoom +")};TextButton(onClick={zoom=1f}){Text("Fit Width")}}

   HorizontalDivider()
   Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceEvenly){
    TextButton(enabled=pdf!=null&&!busy,onClick={pdf?.let{pending=it;try{launcher.launch(receipt.filename())}catch(e:Exception){pending=null;status="Save unavailable"}}}){Icon(Icons.Filled.Save,contentDescription=null);Spacer(Modifier.width(4.dp));Text("Save PDF")}
    TextButton(enabled=pdf!=null&&!busy,onClick={val data=pdf?:return@TextButton;scope.launch{try{val uri=withContext(Dispatchers.IO){val dir=java.io.File(ctx.cacheDir,"receipt-share").apply{mkdirs()};dir.listFiles()?.filter{System.currentTimeMillis()-it.lastModified()>86400000L}?.forEach{it.delete()};val f=java.io.File.createTempFile("receipt-",".pdf",dir);f.writeBytes(data);androidx.core.content.FileProvider.getUriForFile(ctx,ctx.packageName+".study.camera",f)};ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply{type="application/pdf";putExtra(Intent.EXTRA_STREAM,uri);clipData=android.content.ClipData.newRawUri("Receipt",uri);addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)},"Share Receipt"))}catch(e:CancellationException){throw e}catch(e:Exception){status="Share failed"}}}){Icon(Icons.Filled.Share,contentDescription=null);Spacer(Modifier.width(4.dp));Text("Share PDF")}
    TextButton(enabled=pdf!=null&&!busy,onClick={try{pdf?.let{printReceipt(ctx,it,width,receipt.filename(),showLogo)}}catch(e:Exception){status="Print service unavailable"}}){Icon(Icons.Filled.Print,contentDescription=null);Spacer(Modifier.width(4.dp));Text("Print")}
   };if(width!=595)TextButton(enabled=pdf!=null&&!busy,onClick={thermal=true}){Icon(Icons.Filled.Bluetooth,contentDescription=null);Spacer(Modifier.width(4.dp));Text("Bluetooth Print")};if(thermal && pdf!=null && width!=595)ThermalPrintDialog(pdf!!,if(width==164)384 else 576){thermal=false};if(status.isNotBlank())Text(status,style=MaterialTheme.typography.bodySmall)
   HorizontalDivider()
   BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {val pageWidth=maxWidth*zoom;val b=bitmap;if(b!=null)Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).horizontalScroll(rememberScrollState())){androidx.compose.foundation.Image(b.asImageBitmap(),"PDF receipt",Modifier.width(pageWidth).aspectRatio(b.width.toFloat()/b.height).pointerInput(Unit){detectTransformGestures{_,_,factor,_->zoom=(zoom*factor).coerceIn(1f,3f)}})}else if(busy)CircularProgressIndicator()}
  }}
 }
}
