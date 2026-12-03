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

private data class FinancialSnapshot(val title:String,val summary:List<String>,val records:List<String>,val financial:Boolean,val recordLabel:String)
private fun writeFinancial(context:android.content.Context,doc:PdfDocument,s:FinancialSnapshot){
 val paint=Paint(Paint.ANTI_ALIAS_FLAG).apply{textSize=11f;color=DocumentStyle.ink}
 fun wrap(value:String):List<String>{
  val out=mutableListOf<String>();var remaining=value.replace('\n',' ').replace('\r',' ')
  while(remaining.isNotEmpty()){
   val count=paint.breakText(remaining,true,515f,null).coerceAtLeast(1)
   out.add(remaining.take(count));remaining=remaining.drop(count)
  };return out.ifEmpty{listOf("")}
 }
 val lines=(s.summary+listOf("Loaded records only • ${s.records.size} entries", if(s.financial) "Amounts in INR" else s.recordLabel, "")+s.records.flatMapIndexed{i,r->listOf("${i+1}. $r", "")}).flatMap{wrap(it)}
 val pages=lines.chunked(38)
 pages.forEachIndexed{i,part->
  val page=doc.startPage(PdfDocument.PageInfo.Builder(595,842,i+1).create());val c=page.canvas
  c.drawColor(Color.WHITE);DocumentStyle.header(context,c,s.title.uppercase(),104f)
  part.forEachIndexed{j,line->c.drawText(line,40f,132f+j*17f,paint)}
  DocumentStyle.footer(c,"${i+1} / ${pages.size}");doc.finishPage(page)
 }
}
@Composable internal fun FinancialPdfExport(title:String,summary:List<String>,records:List<String>,disabled:Boolean,financial:Boolean=true,recordLabel:String="Attendance records"){
 val ctx=LocalContext.current;val scope=rememberCoroutineScope()
 var pending by remember{mutableStateOf<FinancialSnapshot?>(null)}
 var busy by remember{mutableStateOf(false)};var message by remember{mutableStateOf("")};var saved by remember{mutableStateOf<Uri?>(null)}
 val launcher=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")){uri->
  val snapshot=pending;pending=null
  if(uri!=null&&snapshot!=null){busy=true;saved=null;message="";scope.launch{
   try{withContext(Dispatchers.IO){val doc=PdfDocument();try{writeFinancial(ctx,doc,snapshot);ctx.contentResolver.openOutputStream(uri,"w")?.use{doc.writeTo(it)}?:error("No output stream")}finally{doc.close()}};saved=uri;message="PDF saved"}
   catch(e:CancellationException){throw e}catch(e:Exception){message="PDF export failed"}finally{busy=false}
  }}
 }
 OutlinedButton(enabled=!disabled&&!busy&&pending==null&&records.isNotEmpty(),onClick={pending=FinancialSnapshot(title,summary.toList(),records.toList(),financial,recordLabel);try{launcher.launch(title.replace(' ','_')+".pdf")}catch(e:Exception){pending=null;message="Document picker unavailable"}}){Text("Save $title PDF")}
 saved?.let{uri->TextButton(enabled=!busy,onClick={try{ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply{type="application/pdf";putExtra(Intent.EXTRA_STREAM,uri);clipData=android.content.ClipData.newRawUri("Report",uri);addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)},"Share Report"))}catch(e:Exception){message="Open the saved PDF from Files to share"}}){Text("Share Saved PDF")}}
 if(busy)LinearProgressIndicator()
 if(message.isNotBlank())Text(message)
}
