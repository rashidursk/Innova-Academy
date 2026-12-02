package com.mrvisiontech.innovaacademy
import android.net.Uri
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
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
import org.json.*
import java.net.URL
import javax.net.ssl.HttpsURLConnection
import java.io.File
import java.util.UUID

private fun transfer(base:String,key:String,token:String,path:String,method:String,bytes:ByteArray?=null,mime:String="application/json"):ByteArray {
 val url=URL(base.trim().trimEnd('/')+path);require(url.protocol=="https" && url.host.matches(Regex("[a-zA-Z0-9-]+\\.supabase\\.co")) && url.port==-1 && url.userInfo==null)
 val c=url.openConnection() as HttpsURLConnection
 try { c.instanceFollowRedirects=false;c.useCaches=false;c.setRequestProperty("Cache-Control","no-store");c.connectTimeout=15000;c.readTimeout=30000;c.requestMethod=method;c.setRequestProperty("apikey",key);c.setRequestProperty("Authorization","Bearer $token");if(bytes!=null){c.doOutput=true;c.setRequestProperty("Content-Type",mime);c.outputStream.use{it.write(bytes)}};val status=c.responseCode;if(status !in 200..299)throw HttpFailure(status);return c.inputStream.use{input->val out=java.io.ByteArrayOutputStream();val buffer=ByteArray(8192);while(true){val n=input.read(buffer);if(n<0)break;require(out.size()+n<=10485760){"Document exceeds size limit"};out.write(buffer,0,n)};out.toByteArray()} } finally {c.disconnect()}
}
@Composable fun MaterialsPanel(role:String,demo:Boolean,base:String,key:String,token:String,api:(String,String?)->String){
 val context=LocalContext.current;val scope=rememberCoroutineScope();val staff=role in listOf("admin","teacher")
 var loaded by remember{mutableStateOf(false)};var rows by remember{mutableStateOf(emptyList<JSONObject>())};var batches by remember{mutableStateOf(emptyList<JSONObject>())};var subjects by remember{mutableStateOf(emptyList<JSONObject>())}
 var batch by remember{mutableStateOf("")};var subject by remember{mutableStateOf("")};var title by remember{mutableStateOf("")};var search by remember{mutableStateOf("")};var uri by remember{mutableStateOf<Uri?>(null)};var busy by remember{mutableStateOf(false)};var msg by remember{mutableStateOf("")};var preview by remember{mutableStateOf<Bitmap?>(null)};var selected by remember{mutableStateOf<JSONObject?>(null)};var page by remember{mutableStateOf(0)};var pages by remember{mutableStateOf(0)}
 fun items(a:JSONArray)=(0 until a.length()).map{a.getJSONObject(it)}
 suspend fun refresh(){withContext(Dispatchers.IO){val r=items(JSONArray(api("/rest/v1/rpc/study_list","{}")));val o=if(staff)JSONObject(api("/rest/v1/rpc/classroom_options","{}"))else JSONObject();Triple(r,items(o.optJSONArray("batches")?:JSONArray()),items(o.optJSONArray("subjects")?:JSONArray()))}.let{rows=it.first;batches=it.second;subjects=it.third;loaded=true}}
 fun task(action:suspend ()->Unit){if(busy)return;busy=true;msg="";scope.launch{try{action()}catch(e:CancellationException){throw e}catch(e:Exception){msg="Operation failed. "+safeRequestMessage(e,"Check file and permissions.")}finally{busy=false}}}
 val picker=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri=it}
 val save=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")){dest->val r=selected;if(dest!=null&&r!=null)task{withContext(Dispatchers.IO){val data=transfer(base,key,token,"/storage/v1/object/authenticated/study-materials/${r.getString("id")}","GET");context.contentResolver.openOutputStream(dest)!!.use{it.write(data)}};msg="Saved"}}
 suspend fun show(r:JSONObject,p:Int){val result=withContext(Dispatchers.IO){val data=transfer(base,key,token,"/storage/v1/object/authenticated/study-materials/${r.getString("id")}","GET");if(r.getString("mime")=="application/pdf"){val f=File.createTempFile("study",".pdf",context.cacheDir);try{f.writeBytes(data);PdfRenderer(ParcelFileDescriptor.open(f,ParcelFileDescriptor.MODE_READ_ONLY)).use{renderer->renderer.openPage(p).use{pg->val b=Bitmap.createBitmap(1000,(1000L*pg.height/pg.width).toInt().coerceIn(1,1800),Bitmap.Config.ARGB_8888);b.eraseColor(android.graphics.Color.WHITE);pg.render(b,null,null,PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY);Pair(b,renderer.pageCount)}}}finally{f.delete()}}else{val opts=BitmapFactory.Options().apply{inJustDecodeBounds=true};BitmapFactory.decodeByteArray(data,0,data.size,opts);opts.inSampleSize=maxOf(1,maxOf(opts.outWidth,opts.outHeight)/1200);opts.inJustDecodeBounds=false;Pair(requireNotNull(BitmapFactory.decodeByteArray(data,0,data.size,opts)),1)}};preview=result.first;pages=result.second;page=p;selected=r}
 LaunchedEffect(Unit){if(!demo)task{refresh()}}
 ModuleBanner("Document Library","PDF Notes • Images • Learning Resources",LibraryAccent)
 if(demo){Text("Demo: PDF notes and question papers. Sign in to access files.");return}
 if(staff){ModuleSection("Upload Document","PDF, JPEG or PNG • Up to 10 MB");MaterialChoice("Batch",batches,batch){batch=it};MaterialChoice("Subject",subjects,subject){subject=it};OutlinedTextField(title,{title=it},label={Text("Document Title")});OutlinedButton(onClick={picker.launch(arrayOf("application/pdf","image/jpeg","image/png"))}){Text(if(uri==null)"Choose PDF or Image" else "File selected")};Button(enabled=!busy&&uri!=null&&batch.isNotBlank()&&subject.isNotBlank()&&title.trim().length in 1..200,onClick={val u=uri!!;task{withContext(Dispatchers.IO){val mime=context.contentResolver.getType(u)?:error("Unknown file");require(mime in listOf("application/pdf","image/jpeg","image/png"));val data=context.contentResolver.openInputStream(u)!!.use{input->val out=java.io.ByteArrayOutputStream();val buf=ByteArray(8192);while(true){val n=input.read(buf);if(n<0)break;require(out.size()+n<=10485760);out.write(buf,0,n)};out.toByteArray()};require(data.isNotEmpty());val id=UUID.randomUUID().toString();val body=JSONObject().put("id",id).put("batch_id",batch).put("subject_id",subject).put("title",title.trim()).put("mime",mime);transfer(base,key,token,"/rest/v1/study_files","POST",body.toString().toByteArray());transfer(base,key,token,"/storage/v1/object/study-materials/$id","POST",data,mime)};uri=null;title="";refresh();msg="Uploaded"}}){Text("Upload • max 10 MB")}}
 ModuleMetrics(listOf(Triple("Documents",rows.size.toString(),LibraryAccent),Triple("PDF Files",rows.count{it.optString("mime")=="application/pdf"}.toString(),ExamAccent)))
 OutlinedTextField(search,{search=it},label={Text("Search Documents")},modifier=Modifier.fillMaxWidth(),singleLine=true);TextButton(enabled=!busy,onClick={task{refresh()}}){Text("Refresh")}
 val visible=rows.filter{it.optString("title").contains(search,true)||it.optString("subject").contains(search,true)}
 if(loaded&&!busy&&visible.isEmpty()&&msg.isBlank()) AcademyStatus("No Documents Found","Try Another Search or Refresh.",false)
 visible.forEach{r->Card(Modifier.fillMaxWidth()){Column(Modifier.padding(12.dp)){ModuleRecord(r.optString("title"),r.optString("batch")+" • "+r.optString("subject"),LibraryAccent);ModuleTag(if(r.optString("mime")=="application/pdf") "PDF" else "Image",LibraryAccent);Row{TextButton(enabled=!busy,onClick={task{show(r,0)}}){Text("Preview")};TextButton(enabled=!busy,onClick={selected=r;save.launch("study-${r.getString("id")}."+when(r.getString("mime")){"application/pdf"->"pdf";"image/png"->"png";else->"jpg"})}){Text("Download")}}}}}
 preview?.let{b->Image(b.asImageBitmap(),contentDescription="Document Preview",modifier=Modifier.fillMaxWidth());Row{TextButton(enabled=!busy&&page>0,onClick={task{show(selected!!,page-1)}}){Text("Previous")};Text("${page+1}/$pages");TextButton(enabled=!busy&&page+1<pages,onClick={task{show(selected!!,page+1)}}){Text("Next")};TextButton(onClick={preview=null}){Text("Close")}}}
 if(busy)LinearProgressIndicator(Modifier.fillMaxWidth());if(msg.isNotBlank()) AcademyStatus(if(msg.startsWith("Operation failed")) "Document Operation Failed" else "Document Library",msg,msg.startsWith("Operation failed"))
}
@Composable private fun MaterialChoice(label:String,rows:List<JSONObject>,value:String,change:(String)->Unit){var open by remember{mutableStateOf(false)};Box{OutlinedButton(onClick={open=true}){Text(rows.firstOrNull{it.optString("id")==value}?.optString("name")?:label)};DropdownMenu(open,{open=false}){rows.forEach{r->DropdownMenuItem(text={Text(r.optString("name"))},onClick={change(r.getString("id"));open=false})}}}}
