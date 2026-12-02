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
import kotlinx.coroutines.*
import org.json.JSONObject
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale

private data class ReportEntry(val title:String,val subject:String,val day:String,val full:Int,val pass:Int,val marks:Int){
 val grade get()=when{marks<pass->"F";100.0*marks/full>=90->"A+";100.0*marks/full>=80->"A";100.0*marks/full>=60->"B";else->"C"}
 val result get()=if(marks>=pass) "Pass" else "Fail"
}
private data class ReportSnapshot(val name:String,val batch:String,val entries:List<ReportEntry>,val demo:Boolean,val date:String)
private fun snapshot(rows:List<JSONObject>,student:JSONObject,batch:String,demo:Boolean):ReportSnapshot{
 val id=student.getString("id")
 val entries=rows.filter{it.optBoolean("published")&&it.optString("batch")==batch}.mapNotNull{r->
  val roster=r.optJSONArray("roster")?:return@mapNotNull null
  val s=(0 until roster.length()).mapNotNull{roster.optJSONObject(it)}.firstOrNull{it.optString("id")==id}?:return@mapNotNull null
  val full=r.optInt("full_marks");val pass=r.optInt("pass_marks",-1);val mark=s.optInt("marks",-1)
  if(full<=0||pass !in 0..full||mark !in 0..full) null else ReportEntry(r.optString("title"),r.optString("subject"),r.optString("exam_day"),full,pass,mark)
 }.sortedWith(compareBy<ReportEntry>{it.day}.thenBy{it.subject}.thenBy{it.title})
 return ReportSnapshot(student.optString("name"),batch,entries,demo,LocalDate.now(ZoneId.of("Asia/Kolkata")).toString())
}
private fun drawReport(c:Canvas,r:ReportSnapshot,entries:List<ReportEntry>,page:Int,total:Int){
 val p=Paint(Paint.ANTI_ALIAS_FLAG);val green=Color.rgb(0,92,75);val ink=Color.rgb(25,42,46);val muted=Color.rgb(77,94,99);val pale=Color.rgb(237,247,244)
 fun rect(x:Float,y:Float,w:Float,h:Float,color:Int){p.color=color;c.drawRect(x,y,x+w,y+h,p)}
 fun text(s:String,x:Float,y:Float,size:Float,width:Float=531f,color:Int=ink,bold:Boolean=false){
  p.color=color;p.typeface=if(bold)Typeface.DEFAULT_BOLD else Typeface.DEFAULT;p.textSize=size
  val clean=s.replace('\n',' ').replace('\r',' ');p.textSize=size*minOf(1f,width/p.measureText(clean).coerceAtLeast(1f));c.drawText(clean,x,y,p)
 }
 c.drawColor(Color.WHITE);rect(0f,0f,595f,104f,green)
 text("INNOVA ACADEMY",32f,42f,27f,color=Color.WHITE,bold=true)
 text(if(r.demo) "SAMPLE REPORT CARD - DEMO" else "ACADEMIC REPORT CARD",32f,76f,16f,color=Color.WHITE)
 text("Student: ${r.name}",32f,135f,16f,bold=true);text("Batch: ${r.batch}",32f,158f,13f);text("Generated: ${r.date} (IST)",32f,181f,11f,color=muted)
 text("Published results available in this session: ${r.entries.size}",32f,202f,11f,color=muted)
 rect(32f,216f,531f,30f,green)
 listOf(Triple("Exam / Subject",40f,220f),Triple("Marks",275f,70f),Triple("Pass",353f,48f),Triple("Grade",409f,55f),Triple("Result",475f,80f)).forEach{(s,x,w)->text(s,x,235f,11f,w,Color.WHITE,true)}
 entries.forEachIndexed{i,e->val y=246f+i*44f;if(i%2==0)rect(32f,y,531f,44f,pale)
  text(e.title,40f,y+15f,12f,225f,bold=true);text("${e.subject} | ${e.day}",40f,y+31f,10f,225f,muted)
  text("${e.marks}/${e.full}",275f,y+23f,12f,70f);text(e.pass.toString(),353f,y+23f,12f,48f);text(e.grade,409f,y+23f,12f,55f,bold=true);text(e.result,475f,y+23f,12f,80f,if(e.result=="Pass")green else Color.rgb(170,35,35),true)
 }
 val passed=r.entries.count{it.result=="Pass"};rect(32f,702f,531f,37f,pale)
 text("Results: ${r.entries.size}  |  Passed: $passed  |  Failed: ${r.entries.size-passed}",42f,725f,13f,511f,green,true)
 text("Published, accessible marks only. Not a complete transcript or final grade.",32f,760f,10f,color=muted)
 text("Computer-generated report | MR VisionTech",32f,785f,11f,color=muted);text("$page / $total",510f,805f,10f,53f,muted)
}
@Composable fun ReportCardExport(rows:List<JSONObject>,student:JSONObject,batch:String,demo:Boolean){
 val ctx=LocalContext.current;val scope=rememberCoroutineScope();val report=snapshot(rows,student,batch,demo)
 var preview by remember{mutableStateOf(false)};var busy by remember{mutableStateOf(false)};var status by remember{mutableStateOf("")};var pending by remember{mutableStateOf<ReportSnapshot?>(null)};var saved by remember{mutableStateOf<Uri?>(null)}
 val launcher=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")){uri->
  val r=pending;pending=null
  if(uri!=null&&r!=null){busy=true;status="";saved=null;scope.launch{
   try{withContext(Dispatchers.IO){val doc=PdfDocument();try{val pages=r.entries.chunked(10);pages.forEachIndexed{i,entries->val page=doc.startPage(PdfDocument.PageInfo.Builder(595,842,i+1).create());drawReport(page.canvas,r,entries,i+1,pages.size);doc.finishPage(page)};ctx.contentResolver.openOutputStream(uri,"w")?.use{doc.writeTo(it)}?:error("No output stream")}finally{doc.close()}};saved=uri;status="Report Card PDF Saved"}
   catch(e:CancellationException){throw e}catch(e:Exception){status="Report export failed. Try again."}finally{busy=false}
  }}
 }
 if(report.entries.isEmpty())return
 fun save(){pending=report;try{launcher.launch((if(demo)"Sample_" else "")+"Report_Card_"+report.name.replace(Regex("[^A-Za-z0-9_-]"),"_").take(70)+".pdf")}catch(e:Exception){pending=null;status="No document picker available"}}
 TextButton(enabled=!busy&&pending==null,onClick={preview=true}){Text("View Report Card")}
 if(preview)AlertDialog(onDismissRequest={preview=false},title={Text(if(demo)"Sample Report Card" else "Report Card")},text={Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)){
  Text(report.name,style=MaterialTheme.typography.titleLarge);Text(report.batch);Text("Published Results: ${report.entries.size}")
  report.entries.forEach{e->HorizontalDivider();Text(e.title,style=MaterialTheme.typography.titleMedium);Text("${e.subject} • ${e.day}");Text("${e.marks}/${e.full} • Grade ${e.grade} • ${e.result}")}
  Text("Available published results only; not a complete transcript.",style=MaterialTheme.typography.bodySmall)
 }},confirmButton={TextButton(enabled=!busy&&pending==null,onClick={preview=false;save()}){Text("Save PDF")}},dismissButton={TextButton(onClick={preview=false}){Text("Close")}})
 saved?.let{uri->TextButton(enabled=!busy,onClick={try{val intent=Intent(Intent.ACTION_SEND).apply{type="application/pdf";putExtra(Intent.EXTRA_STREAM,uri);clipData=android.content.ClipData.newRawUri("Report Card",uri);addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)};ctx.startActivity(Intent.createChooser(intent,"Share Report Card"))}catch(e:Exception){status="Unable to share. Open the saved PDF from Files."}}){Text("Share Saved Report")}}
 if(busy)LinearProgressIndicator(Modifier.fillMaxWidth());if(status.isNotBlank())Text(status,style=MaterialTheme.typography.bodySmall)
}
