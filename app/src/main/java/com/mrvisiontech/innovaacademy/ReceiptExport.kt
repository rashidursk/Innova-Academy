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

private fun drawReceipt(c:Canvas,r:ReceiptDetails){
 val p=Paint(Paint.ANTI_ALIAS_FLAG)
 val green=Color.rgb(0,92,75); val ink=Color.rgb(25,42,46); val muted=Color.rgb(77,94,99); val pale=Color.rgb(237,247,244)
 fun rect(x:Float,y:Float,w:Float,h:Float,color:Int){p.color=color;c.drawRect(x,y,x+w,y+h,p)}
 fun text(s:String,x:Float,y:Float,size:Float,color:Int=ink,bold:Boolean=false,width:Float=515f){
  p.color=color;p.typeface=if(bold)Typeface.create(Typeface.DEFAULT,Typeface.BOLD) else Typeface.DEFAULT;p.textSize=size
  val clean=s.replace('\n',' ').replace('\r',' ');p.textSize=size*minOf(1f,width/p.measureText(clean).coerceAtLeast(1f));c.drawText(clean,x,y,p)
 }
 c.drawColor(Color.WHITE)
 rect(0f,0f,595f,112f,green)
 text("INNOVA ACADEMY",32f,43f,27f,Color.WHITE,true)
 text("FEE PAYMENT RECEIPT",32f,76f,15f,Color.WHITE)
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
 text("INNOVA ACADEMY  |  MR VisionTech",32f,749f,11f,muted)
 text("1 / 1",520f,804f,10f,muted,width=43f)
}

@Composable fun ReceiptExport(charge:JSONObject,payment:JSONObject){
 val ctx=LocalContext.current;val scope=rememberCoroutineScope()
 val receipt=ReceiptDetails.from(charge,payment)
 var preview by remember{mutableStateOf(false)}
 var busy by remember{mutableStateOf(false)}
 var status by remember{mutableStateOf("")}
 var savedUri by remember{mutableStateOf<Uri?>(null)}
 var pending by remember{mutableStateOf<ReceiptDetails?>(null)}
 val launcher=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")){uri->
  val snapshot=pending;pending=null
  if(uri!=null&&snapshot!=null){busy=true;status="";savedUri=null;scope.launch{
   try{withContext(Dispatchers.IO){val doc=PdfDocument();try{val page=doc.startPage(PdfDocument.PageInfo.Builder(595,842,1).create());drawReceipt(page.canvas,snapshot);doc.finishPage(page);ctx.contentResolver.openOutputStream(uri,"w")?.use{doc.writeTo(it)}?:error("No output stream")}finally{doc.close()}};savedUri=uri;status="PDF receipt saved"}
   catch(e:CancellationException){throw e}catch(e:Exception){status="Receipt export failed. Try saving again."}finally{busy=false}
  }}
 }
 fun save(){pending=receipt;try{launcher.launch(receipt.filename())}catch(e:Exception){pending=null;status="No document picker available"}}
 TextButton(enabled=!busy,onClick={preview=true}){Text("View Receipt")}
 TextButton(enabled=!busy&&pending==null,onClick={save()}){Text("Save PDF Receipt")}
 savedUri?.let{uri->TextButton(enabled=!busy,onClick={try{val intent=Intent(Intent.ACTION_SEND).apply{type="application/pdf";putExtra(Intent.EXTRA_STREAM,uri);clipData=android.content.ClipData.newRawUri("Receipt",uri);addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)};ctx.startActivity(Intent.createChooser(intent,"Share Payment Receipt"))}catch(e:Exception){status="Unable to share. Open the saved PDF from Files."}}){Text("Share Saved PDF")}}
 if(busy)LinearProgressIndicator(Modifier.fillMaxWidth())
 if(status.isNotBlank())Text(status,style=MaterialTheme.typography.bodySmall)
 if(preview)AlertDialog(onDismissRequest={preview=false},title={Text("Payment Receipt")},text={Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)){
  Text("INNOVA ACADEMY",style=MaterialTheme.typography.titleLarge)
  Text(receipt.number,style=MaterialTheme.typography.bodySmall)
  Card(colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.primaryContainer)){Column(Modifier.fillMaxWidth().padding(16.dp)){Text("Amount Received");Text("₹${receipt.received}",style=MaterialTheme.typography.headlineMedium)}}
  listOf("Student" to receipt.student,"Fee / Month" to receipt.fee,"Payment Date" to receipt.date,"Method" to receipt.method).forEach{(k,v)->Text("$k: $v")}
  HorizontalDivider();Text("Current Fee Ledger",style=MaterialTheme.typography.titleMedium)
  listOf("Original Charge" to receipt.charge,"Discount" to receipt.discount,"Total Paid" to receipt.paid,"Outstanding" to receipt.due).forEach{(k,v)->Text("$k: ₹$v")}
  Text(balanceNote,style=MaterialTheme.typography.bodySmall)
 }},confirmButton={TextButton(enabled=!busy&&pending==null,onClick={preview=false;save()}){Text("Save PDF")}},dismissButton={TextButton(onClick={preview=false}){Text("Close")}})
}
