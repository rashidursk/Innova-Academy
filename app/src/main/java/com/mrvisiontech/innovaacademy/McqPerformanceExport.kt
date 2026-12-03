package com.mrvisiontech.innovaacademy

import android.content.Intent
import android.graphics.*
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.*
import java.util.Locale

@Composable internal fun McqPerformanceExport(history:List<Triple<String,String,Double>>,name:String){
 val ctx=LocalContext.current;val scope=rememberCoroutineScope()
 var pending by remember{mutableStateOf<Pair<String,List<Triple<String,String,Double>>>?>(null)}
 var busy by remember{mutableStateOf(false)};var status by remember{mutableStateOf("")};var saved by remember(name,history){mutableStateOf<Uri?>(null)}
 val launcher=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")){uri->
 val snapshot=pending;pending=null
 if(uri!=null&&snapshot!=null){busy=true;saved=null;scope.launch{try{withContext(Dispatchers.IO){
 val doc=PdfDocument();try{val pages=snapshot.second.chunked(14);pages.forEachIndexed{i,records->
 val page=doc.startPage(PdfDocument.PageInfo.Builder(595,842,i+1).create());val c=page.canvas;val p=Paint(Paint.ANTI_ALIAS_FLAG)
 fun line(s:String,x:Float,y:Float,size:Float,width:Float=531f){p.color=DocumentStyle.ink;p.textSize=size;val clean=s.replace('\n',' ').replace('\r',' ');p.textSize=size*minOf(1f,width/p.measureText(clean).coerceAtLeast(1f));c.drawText(clean,x,y,p)}
 c.drawColor(Color.WHITE);DocumentStyle.header(ctx,c,"MCQ PERFORMANCE REPORT",104f)
 line("Student: ${snapshot.first}",32f,135f,16f);line("Published results: ${snapshot.second.size} | Average: ${String.format(Locale.ROOT,"%.1f%%",snapshot.second.map{it.third}.average())}",32f,160f,13f)
 records.forEachIndexed{j,r->val y=195f+j*40f;line(r.second,32f,y,13f,400f);line(r.first,32f,y+15f,10f,400f);line(String.format(Locale.ROOT,"%.1f%%",r.third),470f,y,13f,90f)}
 line("Visible published MCQ results only; not a complete academic transcript.",32f,775f,10f);DocumentStyle.footer(c,"${i+1} / ${pages.size}");doc.finishPage(page)
 };ctx.contentResolver.openOutputStream(uri,"w")?.use{doc.writeTo(it)}?:error("No output stream")}finally{doc.close()}
 };saved=uri;status="Performance PDF Saved"}catch(e:CancellationException){throw e}catch(e:Exception){status="Export failed. Try again."}finally{busy=false}}}
 }
 TextButton(enabled=!busy&&pending==null&&history.isNotEmpty(),onClick={pending=name to history.toList();try{launcher.launch("INNOVA_MCQ_Performance.pdf")}catch(e:Exception){pending=null;status="Document picker unavailable"}}){Text("Save Performance PDF")}
 saved?.let{uri->TextButton(onClick={try{ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply{type="application/pdf";putExtra(Intent.EXTRA_STREAM,uri);clipData=android.content.ClipData.newRawUri("Performance Report",uri);addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)},"Share Report"))}catch(e:Exception){status="Share failed"}}){Text("Share Saved PDF")}}
 if(busy)LinearProgressIndicator();if(status.isNotBlank())Text(status)
}
