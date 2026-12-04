package com.mrvisiontech.innovaacademy

import android.content.Intent
import android.graphics.*
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.*
import org.json.JSONObject

private data class MonthlySnapshot(val month:String,val demo:Boolean,val values:Map<String,String>)
private fun drawMonthly(context:android.content.Context,c:Canvas,r:MonthlySnapshot){
 val p=Paint(Paint.ANTI_ALIAS_FLAG)
 fun text(s:String,x:Float,y:Float,size:Float=12f,color:Int=DocumentStyle.ink,bold:Boolean=false,width:Float=500f){
  p.color=color;p.typeface=if(bold)Typeface.DEFAULT_BOLD else Typeface.DEFAULT;p.textSize=size
  p.textSize=size*minOf(1f,width/p.measureText(s).coerceAtLeast(1f));c.drawText(s,x,y,p)
 }
 fun rect(x:Float,y:Float,w:Float,h:Float,color:Int){p.color=color;c.drawRect(x,y,x+w,y+h,p)}
 fun section(title:String,y:Float,color:Int,rows:List<Pair<String,String>>){
  rect(32f,y,531f,26f,color);text(title,44f,y+18f,12f,Color.WHITE,true)
  rows.forEachIndexed{i,(label,value)->val top=y+26f+i*24f
   if(i%2==0)rect(32f,top,531f,24f,Color.rgb(241,246,249))
   text(label,44f,top+16f,width=330f);text(value,385f,top+16f,12f,DocumentStyle.ink,true,165f)
  }
 }
 fun v(k:String):String { val raw=r.values[k]?:"—"; return if(k in listOf("charged","discount","paid","due")) raw.toBigDecimalOrNull()?.let{String.format(java.util.Locale.ENGLISH,"%,.2f",it)}?:raw else raw }
 c.drawColor(Color.WHITE);DocumentStyle.header(context,c,if(r.demo)"MONTHLY REPORT - DEMO" else "MONTHLY PERFORMANCE REPORT",104f)
 text("Reporting Month: ${r.month}",32f,132f,16f,bold=true)
 text("Directory counts are current, not historical month-end totals.",32f,153f,10f,DocumentStyle.muted)
 section("ACADEMY OVERVIEW",170f,DocumentStyle.navy,listOf("Active Students" to v("students"),"Active Teachers" to v("teachers"),"Active Batches" to v("batches")))
 section("ATTENDANCE RECORDS",280f,DocumentStyle.teal,listOf("Present" to v("present"),"Late" to v("late"),"Absent" to v("absent"),"Leave" to v("leave")))
 section("FEE LEDGER (INR)",414f,Color.rgb(154,76,8),listOf("Charges" to v("charged"),"Discount" to v("discount"),"Paid Against Charges" to v("paid"),"Outstanding" to v("due")))
 section("EXAMINATION SUMMARY",548f,Color.rgb(81,69,181),listOf("Exams" to v("exams"),"Published Exams" to v("published")))
 text("Payments reflect all payments against charges for the selected month.",32f,654f,10f,DocumentStyle.muted)
 text("Attendance counts are records, not unique students.",32f,670f,10f,DocumentStyle.muted)
 val total=listOf("present","late","absent","leave").sumOf{r.values[it]?.toIntOrNull()?:0}
 if(total>0)text("Present or Late: "+String.format(java.util.Locale.ENGLISH,"%.1f%%",100.0*((r.values["present"]?.toIntOrNull()?:0)+(r.values["late"]?.toIntOrNull()?:0))/total),32f,688f,11f,DocumentStyle.ink,true)
 if(r.demo)text("DEMO DATA — NOT AN OFFICIAL REPORT",32f,708f,14f,Color.rgb(170,35,35),true)
 DocumentStyle.footer(c,"1 / 1")
}
@Composable internal fun MonthlyReportExport(data:JSONObject,month:String,demo:Boolean){
 val ctx=LocalContext.current;val scope=rememberCoroutineScope()
 var pending by remember{mutableStateOf<MonthlySnapshot?>(null)}
 var busy by remember{mutableStateOf(false)};var status by remember{mutableStateOf("")};var saved by remember{mutableStateOf<Uri?>(null)}
 val launcher=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")){uri->
  val snapshot=pending;pending=null
  if(uri!=null&&snapshot!=null){busy=true;status="";saved=null;scope.launch{
   try{withContext(Dispatchers.IO){val doc=PdfDocument();try{val page=doc.startPage(PdfDocument.PageInfo.Builder(595,842,1).create());drawMonthly(ctx,page.canvas,snapshot);doc.finishPage(page);ctx.contentResolver.openOutputStream(uri,"w")?.use{doc.writeTo(it)}?:error("No output stream")}finally{doc.close()}};saved=uri;status="Monthly Report PDF Saved"}
   catch(e:CancellationException){throw e}catch(e:Exception){status="PDF export failed. Try saving again."}finally{busy=false}
  }}
 }
 Button(enabled=!busy&&pending==null,onClick={
  val keys=listOf("students","teachers","batches","present","late","absent","leave","charged","discount","paid","due","exams","published")
  pending=MonthlySnapshot(month,demo,keys.associateWith{data.optString(it,"—")})
  try{launcher.launch((if(demo)"Sample_" else "")+"Monthly_Report_$month.pdf")}catch(e:Exception){pending=null;status="No document picker available"}
 }){Text("Save Monthly Report PDF")}
 saved?.let{uri->TextButton(enabled=!busy,onClick={try{val intent=Intent(Intent.ACTION_SEND).apply{type="application/pdf";putExtra(Intent.EXTRA_STREAM,uri);clipData=android.content.ClipData.newRawUri("Monthly Report",uri);addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)};ctx.startActivity(Intent.createChooser(intent,"Share Monthly Report"))}catch(e:Exception){status="Unable to share. Open the saved PDF from Files."}}){Text("Share Saved Report")}}
 if(busy)LinearProgressIndicator(Modifier.fillMaxWidth())
 if(status.isNotBlank())Text(status,style=MaterialTheme.typography.bodySmall)
}
