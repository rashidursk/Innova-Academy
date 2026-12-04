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
   return ReceiptDetails(p.optString("receipt"),c.optString("name"),c.optString("kind")+" / "+c.optString("period").take(7),date,p.optString("method"),money(p,"amount"),money(c,"amount"),money(c,"discount"),money(c,"paid"),money(c,"due"))
  }
 }
 fun filename()=number.replace(Regex("[^A-Za-z0-9_-]"),"_").take(100).ifBlank{"receipt"}+".pdf"
}
private const val balanceNote="Charge totals and outstanding balance reflect the current ledger, not the balance at the time of this payment."

private fun drawReceipt(context:android.content.Context,c:Canvas,r:ReceiptDetails){
 val p=Paint(Paint.ANTI_ALIAS_FLAG)
 val green=Color.rgb(0,92,75); val ink=Color.rgb(25,42,46); val muted=Color.rgb(77,94,99); val pale=Color.rgb(237,247,244)
 fun rect(x:Float,y:Float,w:Float,h:Float,color:Int){p.color=color;c.drawRect(x,y,x+w,y+h,p)}
 fun text(s:String,x:Float,y:Float,size:Float,color:Int=ink,bold:Boolean=false,width:Float=515f){
  p.color=color;p.typeface=if(bold)Typeface.create(Typeface.DEFAULT,Typeface.BOLD) else Typeface.DEFAULT;p.textSize=size
  val clean=s.replace('\n',' ').replace('\r',' ');p.textSize=size*minOf(1f,width/p.measureText(clean).coerceAtLeast(1f));c.drawText(clean,x,y,p)
 }
 c.drawColor(Color.WHITE)
 DocumentStyle.header(context,c,"FEE PAYMENT RECEIPT",112f)
 text("Learn • Grow • Succeed",32f,92f,10f,Color.WHITE)
 text("RECEIPT NUMBER",32f,140f,10f,muted,true)
 text(r.number,32f,161f,13f,ink,true)
 rect(32f,180f,531f,84f,pale)
 text("AMOUNT RECEIVED",48f,204f,11f,green,true)
 text("INR "+r.received,48f,240f,29f,green,true,495f)
 text("PAYMENT DETAILS",32f,296f,12f,green,true)
 val details=listOf("Student" to r.student,"Fee / Month" to r.fee,"Payment Date" to r.date,"Payment Method" to r.method)
 details.forEachIndexed{i,(label,value)->val y=322f+i*32f;text(label,32f,y,12f,muted,width=145f);text(value,185f,y,14f,ink,true,378f);rect(32f,y+10f,531f,0.6f,Color.LTGRAY)}
 text("CURRENT FEE LEDGER",32f,475f,12f,green,true)
 val totals=listOf("Original Charge" to r.charge,"Discount" to r.discount,"Total Paid" to r.paid,"Outstanding Balance" to r.due)
 totals.forEachIndexed{i,(label,value)->val y=505f+i*34f;if(i==3)rect(32f,y-22f,531f,32f,pale);text(label,42f,y,13f,ink,i==3,260f);text("INR "+value,330f,y,14f,if(i==3)green else ink,true,220f)}
 text("Charge totals and outstanding balance reflect the current ledger,",32f,650f,11f,muted)
 text("not the balance at the time of this payment.",32f,666f,11f,muted)
 rect(32f,700f,531f,1f,green)
 text("Computer-generated payment receipt",32f,724f,12f,ink,true)
 DocumentStyle.footer(c,"1 / 1")
}

private fun receiptHeight(width:Int)=if(width==595)842 else 420
private fun receiptPdf(context:android.content.Context,r:ReceiptDetails,width:Int,showLogo:Boolean=true):ByteArray {
 val doc=PdfDocument()
 try {
  val page=doc.startPage(PdfDocument.PageInfo.Builder(width,receiptHeight(width),1).create())
  if(width==595)drawReceipt(context,page.canvas,r) else {
   val c=page.canvas; c.drawColor(Color.WHITE); val p=Paint(Paint.ANTI_ALIAS_FLAG).apply{color=Color.BLACK}
   val margin=9f; val available=width-2*margin
   val logoSize=if(width==164)72f else 84f
   val logo=android.graphics.BitmapFactory.decodeResource(context.resources,R.drawable.academy_receipt_mono)
   if(logo!=null){
    try { if(showLogo){ val left=(width-logoSize)/2f; c.drawBitmap(logo,null,android.graphics.RectF(left,8f,left+logoSize,8f+logoSize),Paint(Paint.FILTER_BITMAP_FLAG)) } } finally { logo.recycle() }
   }
   var y=if(showLogo)logoSize+23f else 23f
   fun line(value:String,bold:Boolean=false,size:Float=10f){
    p.typeface=if(bold)Typeface.DEFAULT_BOLD else Typeface.DEFAULT;p.textSize=size
    val clean=value.replace('\n',' ').replace('\r',' ')
    p.textSize=size*minOf(1f,available/p.measureText(clean).coerceAtLeast(1f));c.drawText(clean,margin,y,p);y+=15f
   }
   line("INNOVA ACADEMY",true,14f);line("Learn • Grow • Succeed",false,9f);line("FEE PAYMENT RECEIPT",true);line("Receipt No.");line(r.number.take(20));line(r.number.drop(20));line("Student: "+r.student,true);line("Fee: "+r.fee);line(r.date);line("Method: "+r.method);line("RECEIVED: INR "+r.received,true,13f);line("CURRENT LEDGER",true);line("Charge: INR "+r.charge);line("Discount: INR "+r.discount);line("Total paid: INR "+r.paid);line("Due: INR "+r.due,true);line("Balance reflects current ledger.");line("Computer-generated receipt")
  }
  doc.finishPage(page);return java.io.ByteArrayOutputStream().use{doc.writeTo(it);it.toByteArray()}
 }finally{doc.close()}
}
private fun printReceipt(ctx:android.content.Context,bytes:ByteArray,width:Int,name:String){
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
 val media=if(width==595)android.print.PrintAttributes.MediaSize.ISO_A4 else android.print.PrintAttributes.MediaSize("receipt-$width",if(width==164)"58 mm receipt" else "80 mm receipt",if(width==164)2283 else 3150,5833)
 manager.print(name,adapter,android.print.PrintAttributes.Builder().setMediaSize(media).setMinMargins(android.print.PrintAttributes.Margins.NO_MARGINS).setColorMode(if(width==595)android.print.PrintAttributes.COLOR_MODE_COLOR else android.print.PrintAttributes.COLOR_MODE_MONOCHROME).build())
}
@Composable fun ReceiptExport(charge:JSONObject,payment:JSONObject,autoOpen:Boolean=false,onClose:(()->Unit)?=null){
 val ctx=LocalContext.current;val scope=rememberCoroutineScope();val receipt=ReceiptDetails.from(charge,payment)
 var preview by remember{mutableStateOf(autoOpen)};var width by remember{mutableStateOf(595)};var busy by remember{mutableStateOf(false)};var status by remember{mutableStateOf("")};var bitmap by remember{mutableStateOf<android.graphics.Bitmap?>(null)};var pdf by remember{mutableStateOf<ByteArray?>(null)};var zoom by remember{mutableStateOf(1f)};var pending by remember{mutableStateOf<ByteArray?>(null)}
 val receiptPrefs=remember{ctx.getSharedPreferences("thermal_printer",android.content.Context.MODE_PRIVATE)}
 var showLogo by remember{mutableStateOf(receiptPrefs.getBoolean("logo",true))}
 var thermal by remember{mutableStateOf(false)}
 fun close(){preview=false;bitmap=null;pdf=null;onClose?.invoke()}
 val launcher=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")){uri->val data=pending;pending=null;if(uri!=null&&data!=null){scope.launch{try{withContext(Dispatchers.IO){ctx.contentResolver.openOutputStream(uri,"w")?.use{it.write(data)}?:error("No stream")};status="PDF saved"}catch(e:CancellationException){throw e}catch(e:Exception){status="Save failed"}}}}
 LaunchedEffect(preview,width,receipt,showLogo){if(preview){busy=true;bitmap=null;pdf=null;zoom=1f;status="";try{val result=withContext(Dispatchers.IO){val bytes=receiptPdf(ctx,receipt,width,showLogo);val f=java.io.File.createTempFile("receipt-preview-",".pdf",ctx.cacheDir);try{f.writeBytes(bytes);android.graphics.pdf.PdfRenderer(android.os.ParcelFileDescriptor.open(f,android.os.ParcelFileDescriptor.MODE_READ_ONLY)).use{renderer->renderer.openPage(0).use{page->val b=android.graphics.Bitmap.createBitmap(1000,(1000L*page.height/page.width).toInt(),android.graphics.Bitmap.Config.ARGB_8888);b.eraseColor(Color.WHITE);page.render(b,null,null,android.graphics.pdf.PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY);bytes to b}}}finally{f.delete()}};pdf=result.first;bitmap=result.second}catch(e:CancellationException){throw e}catch(e:Exception){status="Unable to generate PDF"}finally{busy=false}}}
 if(!autoOpen)TextButton(onClick={preview=true}){Text("Open PDF Receipt")}
 if(preview)androidx.compose.ui.window.Dialog(onDismissRequest={close()},properties=androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth=false)){
  Surface(Modifier.fillMaxWidth().fillMaxHeight(0.94f).padding(8.dp),shape=MaterialTheme.shapes.large){Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
   Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text("Fee Receipt",style=MaterialTheme.typography.titleLarge);TextButton(onClick={close()}){Text("Close")}}
   Row(horizontalArrangement=Arrangement.spacedBy(5.dp)){listOf(595 to "A4",164 to "58 mm",227 to "80 mm").forEach{(w,label)->FilterChip(selected=width==w,onClick={width=w},label={Text(label)})}}
   if(width!=595)Row{Checkbox(checked=showLogo,onCheckedChange={showLogo=it;receiptPrefs.edit().putBoolean("logo",it).apply()});Text("Thermal Receipt Logo",Modifier.padding(top=12.dp))}
   Row(horizontalArrangement=Arrangement.spacedBy(4.dp)){TextButton(onClick={zoom=(zoom-0.25f).coerceAtLeast(1f)}){Text("Zoom −")};TextButton(onClick={zoom=(zoom+0.25f).coerceAtMost(3f)}){Text("Zoom +")}}
   BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {val pageWidth=maxWidth*zoom;val b=bitmap;if(b!=null)Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).horizontalScroll(rememberScrollState())){androidx.compose.foundation.Image(b.asImageBitmap(),"PDF receipt",Modifier.width(pageWidth).aspectRatio(b.width.toFloat()/b.height))}else if(busy)CircularProgressIndicator()}
   Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceEvenly){
    TextButton(enabled=pdf!=null&&!busy,onClick={pdf?.let{pending=it;try{launcher.launch(receipt.filename())}catch(e:Exception){pending=null;status="Save unavailable"}}}){Text("Save PDF")}
    TextButton(enabled=pdf!=null&&!busy,onClick={val data=pdf?:return@TextButton;scope.launch{try{val uri=withContext(Dispatchers.IO){val dir=java.io.File(ctx.cacheDir,"receipt-share").apply{mkdirs()};dir.listFiles()?.filter{System.currentTimeMillis()-it.lastModified()>86400000L}?.forEach{it.delete()};val f=java.io.File.createTempFile("receipt-",".pdf",dir);f.writeBytes(data);androidx.core.content.FileProvider.getUriForFile(ctx,ctx.packageName+".study.camera",f)};ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply{type="application/pdf";putExtra(Intent.EXTRA_STREAM,uri);clipData=android.content.ClipData.newRawUri("Receipt",uri);addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)},"Share Receipt"))}catch(e:CancellationException){throw e}catch(e:Exception){status="Share failed"}}}){Text("Share")}
    TextButton(enabled=pdf!=null&&!busy,onClick={try{pdf?.let{printReceipt(ctx,it,width,receipt.filename())}}catch(e:Exception){status="Print service unavailable"}}){Text("Print")}
   };if(width!=595)TextButton(enabled=pdf!=null&&!busy,onClick={thermal=true}){Text("Bluetooth Print")};if(thermal && pdf!=null && width!=595)ThermalPrintDialog(pdf!!,if(width==164)384 else 576){thermal=false};if(status.isNotBlank())Text(status,style=MaterialTheme.typography.bodySmall)
  }}
 }
}
