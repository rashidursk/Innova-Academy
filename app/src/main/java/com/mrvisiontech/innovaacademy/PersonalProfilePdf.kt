package com.mrvisiontech.innovaacademy

import android.content.Context
import android.content.Intent
import android.graphics.*
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*
import org.json.JSONObject
import org.json.JSONArray
import java.io.File
import java.io.ByteArrayOutputStream

private fun profilePdf(ctx:Context,title:String,rows:List<Pair<String,String>>,photo:Bitmap?):ByteArray {
 val doc=PdfDocument()
 try {
  val p=Paint(Paint.ANTI_ALIAS_FLAG).apply{textSize=11f;color=DocumentStyle.ink}
  val lines=rows.flatMap{(label,value)->
   var rest="$label: ${value.ifBlank{"Not provided"}}".replace('\n',' ').replace('\r',' ')
   buildList{while(rest.isNotEmpty()){val count=p.breakText(rest,true,510f,null).coerceAtLeast(1);add(rest.take(count));rest=rest.drop(count)}}
  }
  val pages=lines.chunked(30)
  pages.forEachIndexed{i,part->
   val page=doc.startPage(PdfDocument.PageInfo.Builder(595,842,i+1).create());val c=page.canvas
   c.drawColor(Color.WHITE);DocumentStyle.header(ctx,c,title,104f)
   if(i==0 && photo!=null)c.drawBitmap(photo,null,RectF(463f,115f,543f,195f),p)
   p.color=DocumentStyle.muted;p.textSize=11f;c.drawText("CONFIDENTIAL • Authorized use only",40f,135f,p)
   p.color=DocumentStyle.ink
   part.forEachIndexed{j,line->c.drawText(line,40f,220f+j*18f,p)}
   DocumentStyle.footer(c,"${i+1} / ${pages.size}");doc.finishPage(page)
  }
  return ByteArrayOutputStream().use{doc.writeTo(it);it.toByteArray()}
 }finally{doc.close()}
}

@Composable internal fun PersonalProfilePdf(kind:String,id:String,record:JSONObject,fields:List<Pair<String,String>>,details:JSONObject,disabled:Boolean){
 val storage=LocalProfileStorage.current ?: return
 if(kind !in listOf("student","teacher") || storage.token.isBlank()) return
 val ctx=LocalContext.current;val scope=rememberCoroutineScope()
 var busy by remember(kind,id,storage.token){mutableStateOf(false)}
 var message by remember(kind,id,storage.token){mutableStateOf("")}
 var pdf by remember(kind,id,storage.token){mutableStateOf<ByteArray?>(null)}
 var pending by remember(kind,id,storage.token){mutableStateOf<ByteArray?>(null)}
 var bitmap by remember(kind,id,storage.token){mutableStateOf<Bitmap?>(null)}
 var index by remember(kind,id,storage.token){mutableIntStateOf(0)}
 var count by remember(kind,id,storage.token){mutableIntStateOf(1)}
 var saved by remember(kind,id,storage.token){mutableStateOf<Uri?>(null)}
 fun task(action:suspend ()->Unit){if(busy)return;busy=true;message="";scope.launch{try{action()}catch(e:CancellationException){throw e}catch(e:Exception){message="Profile PDF operation failed. Check connection and permissions."}finally{busy=false}}}
 suspend fun render(data:ByteArray,pageIndex:Int){val result=withContext(Dispatchers.IO){val f=File.createTempFile("profile-preview-",".pdf",ctx.cacheDir);try{f.writeBytes(data);PdfRenderer(ParcelFileDescriptor.open(f,ParcelFileDescriptor.MODE_READ_ONLY)).use{r->r.openPage(pageIndex).use{p->val b=Bitmap.createBitmap(900,(900L*p.height/p.width).toInt(),Bitmap.Config.ARGB_8888);b.eraseColor(Color.WHITE);p.render(b,null,null,PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY);b to r.pageCount}}}finally{f.delete()}};bitmap=result.first;count=result.second;index=pageIndex}
 val save=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")){uri->val data=pending;pending=null;if(uri!=null&&data!=null)task{withContext(Dispatchers.IO){requireNotNull(ctx.contentResolver.openOutputStream(uri,"w")).use{it.write(data)}};saved=uri;message="PDF saved outside private storage"}}
 OutlinedButton(modifier=Modifier.fillMaxWidth(),enabled=!busy&&!disabled,onClick={task{
  val basic=if(kind=="student")listOf("name" to "Full Name","student_code" to "Student Code","class_name" to "Class","batch" to "Batch","guardian" to "Guardian","phone" to "Phone","admission_date" to "Admission Date") else listOf("name" to "Full Name","code" to "Teacher Code","phone" to "Phone","subject" to "Subject","batch" to "Batch")
  fun value(obj:JSONObject,k:String)=if(obj.isNull(k)) "" else obj.optString(k)
  val rows=basic.map{(k,l)->l to value(record,k)}+fields.map{(k,l)->l to value(details,k)}
  val data=withContext(Dispatchers.IO){
   val photo=loadPrivateProfilePhoto(storage,kind,id)
   try{profilePdf(ctx,if(kind=="student")"STUDENT PROFILE" else "TEACHER PROFILE",rows,photo)}finally{photo?.recycle()}
  };render(data,0);saved=null;pdf=data
 }}){Text("Preview Profile PDF")}
 if(busy)LinearProgressIndicator(Modifier.fillMaxWidth())
 if(message.isNotBlank())Text(message,style=MaterialTheme.typography.bodySmall)
 pdf?.let{data->AlertDialog(onDismissRequest={if(!busy&&pending==null){pdf=null;bitmap=null;saved=null}},title={Text("Confidential Profile PDF")},text={Column{
  bitmap?.let{Image(it.asImageBitmap(),"Profile PDF preview",Modifier.fillMaxWidth().heightIn(max=350.dp))}
  Row{TextButton(enabled=!busy&&index>0,onClick={task{render(data,index-1)}}){Text("Previous")};Text("${index+1}/$count");TextButton(enabled=!busy&&index+1<count,onClick={task{render(data,index+1)}}){Text("Next")}}
  Text("Save or share only with authorized recipients. Exported copies are outside academy access controls.",style=MaterialTheme.typography.bodySmall)
  TextButton(enabled=!busy&&pending==null,onClick={pending=data;try{save.launch("${kind}_profile.pdf")}catch(e:Exception){pending=null;message="Save unavailable"}}){Text("Save PDF")}
  saved?.let{uri->TextButton(enabled=!busy,onClick={try{ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply{type="application/pdf";putExtra(Intent.EXTRA_STREAM,uri);clipData=android.content.ClipData.newRawUri("Profile",uri);addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)},"Share private profile"))}catch(e:Exception){message="Share unavailable"}}){Text("Share Saved PDF")};TextButton(onClick={try{ctx.startActivity(Intent(Intent.ACTION_VIEW).apply{setDataAndType(uri,"application/pdf");addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)})}catch(e:Exception){message="Open PDF in Files to print"}}){Text("Open Saved PDF / Print via Viewer")}}
  if(busy)LinearProgressIndicator();if(message.isNotBlank())Text(message)
 }},confirmButton={TextButton(enabled=!busy&&pending==null,onClick={pdf=null;bitmap=null;saved=null}){Text("Close")}})}
}
