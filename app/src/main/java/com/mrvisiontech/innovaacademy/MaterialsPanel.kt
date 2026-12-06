package com.mrvisiontech.innovaacademy
import android.net.Uri
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clipToBounds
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

internal fun transfer(base:String,key:String,token:String,path:String,method:String,bytes:ByteArray?=null,mime:String="application/json",upsert:Boolean=false):ByteArray {
 val url=URL(base.trim().trimEnd('/')+path);require(url.protocol=="https" && url.host.matches(Regex("[a-zA-Z0-9-]+\\.supabase\\.co")) && url.port==-1 && url.userInfo==null)
 val c=url.openConnection() as HttpsURLConnection
 try { c.instanceFollowRedirects=false;c.useCaches=false;c.setRequestProperty("Cache-Control","no-store");c.connectTimeout=15000;c.readTimeout=30000;c.requestMethod=method;c.setRequestProperty("apikey",key);c.setRequestProperty("Authorization","Bearer $token");if(upsert)c.setRequestProperty("x-upsert","true");if(bytes!=null){c.doOutput=true;c.setRequestProperty("Content-Type",mime);c.outputStream.use{it.write(bytes)}};val status=c.responseCode;if(status !in 200..299)throw HttpFailure(status);return c.inputStream.use{input->val out=java.io.ByteArrayOutputStream();val buffer=ByteArray(8192);while(true){val n=input.read(buffer);if(n<0)break;require(out.size()+n<=10485760){"Document exceeds size limit"};out.write(buffer,0,n)};out.toByteArray()} } finally {c.disconnect()}
}
private data class StudyLocalInfo(val name:String,val size:Long?)
private fun localInfo(context:android.content.Context,u:Uri):StudyLocalInfo {
 if(u.scheme=="file") { val f=File(requireNotNull(u.path));return StudyLocalInfo(f.name,f.length()) }
 return context.contentResolver.query(u,arrayOf(android.provider.OpenableColumns.DISPLAY_NAME,android.provider.OpenableColumns.SIZE),null,null,null)?.use{c->
  if(c.moveToFirst()) StudyLocalInfo(c.getString(0)?:"Document",if(c.isNull(1))null else c.getLong(1)) else StudyLocalInfo("Document",null)
 } ?: StudyLocalInfo("Document",null)
}
private fun studySize(n:Long?):String=when {n==null->"Size unknown";n>=1048576->String.format(java.util.Locale.ROOT,"%.2f MB",n/1048576.0);else->String.format(java.util.Locale.ROOT,"%.1f KB",n/1024.0)}
internal fun readStudyFile(context:android.content.Context,u:Uri):ByteArray=requireNotNull(context.contentResolver.openInputStream(u)){"Cannot open document"}.use{input->val out=java.io.ByteArrayOutputStream();val buf=ByteArray(8192);while(true){val n=input.read(buf);if(n<0)break;require(out.size()+n<=10485760){"File exceeds 10 MB"};out.write(buf,0,n)};out.toByteArray().also{require(it.isNotEmpty())}}
@Composable fun MaterialsPanel(role:String,demo:Boolean,base:String,key:String,token:String,api:(String,String?)->String){
 val context=LocalContext.current;val scope=rememberCoroutineScope();val staff=role in listOf("admin","teacher")
 var loaded by remember{mutableStateOf(false)};var rows by remember{mutableStateOf(emptyList<JSONObject>())};var batches by remember{mutableStateOf(emptyList<JSONObject>())};var subjects by remember{mutableStateOf(emptyList<JSONObject>())}
 var createNote by remember{mutableStateOf(false)};var noteBody by remember{mutableStateOf("")};var pendingNote by remember{mutableStateOf("")};var notes by remember{mutableStateOf(emptyList<JSONObject>())};var post by remember{mutableStateOf("")};var batch by remember{mutableStateOf("")};var subject by remember{mutableStateOf("")};var title by remember{mutableStateOf("")};var search by remember{mutableStateOf("")};var uris by remember{mutableStateOf(emptyList<Uri>())};var progress by remember{mutableStateOf("")};var completed by remember{mutableStateOf(0)};var total by remember{mutableStateOf(1)};var busy by remember{mutableStateOf(false)};var msg by remember{mutableStateOf("")};var preview by remember{mutableStateOf<Bitmap?>(null)};var selected by remember{mutableStateOf<JSONObject?>(null)};var page by remember{mutableStateOf(0)};var pages by remember{mutableStateOf(0)}
 var previewBytes by remember { mutableStateOf<ByteArray?>(null) }; var previewId by remember { mutableStateOf("") }
 var librarySubject by remember { mutableStateOf("") }; var libraryBatch by remember { mutableStateOf("") }; var librarySort by remember { mutableStateOf("Recent") }; var libraryLimit by remember { mutableStateOf(20) }; var fileFilter by remember { mutableStateOf("All") }; var manageable by remember{mutableStateOf(emptySet<String>())}
 var editing by remember{mutableStateOf<JSONObject?>(null)};var rename by remember{mutableStateOf("")};var deleting by remember{mutableStateOf<JSONObject?>(null)}
 fun items(a:JSONArray)=(0 until a.length()).map{a.getJSONObject(it)}
 suspend fun refresh(){withContext(Dispatchers.IO){val r=items(JSONArray(api("/rest/v1/rpc/study_linked_list","{}")));val o=if(staff)JSONObject(api("/rest/v1/rpc/classroom_options","{}"))else JSONObject();Triple(r,items(o.optJSONArray("batches")?:JSONArray()),items(o.optJSONArray("subjects")?:JSONArray()))}.let{rows=it.first;batches=it.second;subjects=it.third;loaded=true};if(staff)manageable=withContext(Dispatchers.IO){val a=JSONArray(api("/rest/v1/rpc/study_manageable_ids","{}"));(0 until a.length()).map{a.getString(it)}.toSet()};if(staff)notes=withContext(Dispatchers.IO){items(JSONArray(api("/rest/v1/rpc/classroom_list",JSONObject().put("p_kind","Study materials").toString())))}}
 fun task(action:suspend ()->Unit){if(busy)return;busy=true;msg="";scope.launch{try{action()}catch(e:CancellationException){throw e}catch(e:Exception){msg="Operation failed. "+safeRequestMessage(e,"Check file and permissions.")}finally{busy=false}}}
 var localMeta by remember{mutableStateOf(emptyMap<Uri,StudyLocalInfo>())}
 var localPreview by remember{mutableStateOf<Bitmap?>(null)}
 var localPreviewName by remember{mutableStateOf("")}
 LaunchedEffect(uris){val snapshot=uris;localMeta=withContext(Dispatchers.IO){snapshot.associateWith{u->runCatching{localInfo(context,u)}.getOrDefault(StudyLocalInfo("Document",null))}}}
 val picker=rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()){val previous=uris;val combined=(previous+it).distinct();uris=combined.take(10);if(combined.size>10)msg="Maximum 10 files" else if(combined.size<previous.size+it.size)msg="Duplicate selection ignored"}

 var capturePath by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf<String?>(null) }
 val camera=rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()){ok->
  val f=capturePath?.let{File(it)};capturePath=null
  if(f!=null){if(ok && f.length() in 1L..10485760L && uris.size<10){uris=uris+Uri.fromFile(f)}else{f.delete();if(ok)msg="Photo exceeds 10 MB or queue is full"}}
 }

 val save=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")){dest->val r=selected;if(dest!=null&&r!=null)task{withContext(Dispatchers.IO){val data=previewBytes?.takeIf{previewId==r.getString("id")} ?: transfer(base,key,token,"/storage/v1/object/authenticated/study-materials/${r.getString("id")}","GET");requireNotNull(context.contentResolver.openOutputStream(dest)){"Cannot open destination"}.use{it.write(data)}};msg="Saved"}}
 suspend fun shareDocument(r:JSONObject){
  val mime=r.getString("mime"); val id=UUID.fromString(r.getString("id")).toString()
  val ext=when(mime){"application/pdf"->"pdf";"image/png"->"png";"image/jpeg"->"jpg";else->error("Unsupported file type")}
  val file=withContext(Dispatchers.IO){
   val dir=File(context.cacheDir,"study-share").apply{mkdirs()}
   dir.listFiles()?.filter{System.currentTimeMillis()-it.lastModified()>3600000L}?.forEach{it.delete()}
   val data=previewBytes?.takeIf{previewId==id} ?: transfer(base,key,token,"/storage/v1/object/authenticated/study-materials/$id","GET")
   File.createTempFile("study-",".$ext",dir).apply{writeBytes(data)}
  }
  val uri=androidx.core.content.FileProvider.getUriForFile(context,context.packageName+".study.camera",file)
  val intent=android.content.Intent(android.content.Intent.ACTION_SEND).apply{type=mime;putExtra(android.content.Intent.EXTRA_STREAM,uri);clipData=android.content.ClipData.newRawUri("Study document",uri);addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)}
  context.startActivity(android.content.Intent.createChooser(intent,"Share Document"))
 }
 suspend fun show(r:JSONObject,p:Int){val id=r.getString("id"); val cached=previewBytes?.takeIf{previewId==id}; val data=withContext(Dispatchers.IO){cached ?: transfer(base,key,token,"/storage/v1/object/authenticated/study-materials/$id","GET")}; val result=withContext(Dispatchers.IO){if(r.getString("mime")=="application/pdf"){val f=File.createTempFile("study",".pdf",context.cacheDir);try{f.writeBytes(data);PdfRenderer(ParcelFileDescriptor.open(f,ParcelFileDescriptor.MODE_READ_ONLY)).use{renderer->renderer.openPage(p).use{pg->val b=Bitmap.createBitmap(1000,(1000L*pg.height/pg.width).toInt().coerceIn(1,1800),Bitmap.Config.ARGB_8888);b.eraseColor(android.graphics.Color.WHITE);pg.render(b,null,null,PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY);Pair(b,renderer.pageCount)}}}finally{f.delete()}}else{val opts=BitmapFactory.Options().apply{inJustDecodeBounds=true};BitmapFactory.decodeByteArray(data,0,data.size,opts);opts.inSampleSize=previewSampleSize(opts.outWidth,opts.outHeight,1200);opts.inJustDecodeBounds=false;Pair(requireNotNull(BitmapFactory.decodeByteArray(data,0,data.size,opts)),1)}};previewBytes=data;previewId=id;preview=result.first;pages=result.second;page=p;selected=r}
 LaunchedEffect(Unit){if(!demo)task{refresh()}}
 ModuleBanner("Document Library","PDF Notes • Images • Learning Resources",LibraryAccent)
 if(demo){Text("Demo: PDF notes and question papers. Sign in to access files.");return}
 var uploadExpanded by remember { mutableStateOf(false) }
 if(staff){
 OutlinedButton(onClick={uploadExpanded=!uploadExpanded},enabled=!busy,modifier=Modifier.fillMaxWidth()){Text(if(uploadExpanded) "Hide Upload Form" else "Upload Documents") }
 if(uploadExpanded || uris.isNotEmpty() || pendingNote.isNotBlank() || progress.isNotBlank()){
 ModuleSection("Upload Documents","PDF, JPEG or PNG • Up to 10 MB each • Maximum 10 files")
 MaterialChoice("Batch",batches,batch){if(!busy&&pendingNote.isBlank()){batch=it;post=""}};MaterialChoice("Subject",subjects,subject){if(!busy&&pendingNote.isBlank()){subject=it;post=""}}
 val batchName=batches.firstOrNull{it.optString("id")==batch}?.optString("name")
 val subjectName=subjects.firstOrNull{it.optString("id")==subject}?.optString("name")
 val matchingNotes=notes.filter{it.optString("batch")==batchName&&it.optString("subject")==subjectName}.map{JSONObject().put("id",it.getString("id")).put("name",it.optString("title"))}
 MaterialChoice("Link to Published Note (Optional)",listOf(JSONObject().put("id","").put("name","No linked note"))+matchingNotes,post){if(!busy&&!createNote)post=it}
 Row(verticalAlignment=Alignment.CenterVertically){Checkbox(checked=createNote,onCheckedChange={if(!busy && pendingNote.isBlank()){createNote=it;post=""}},enabled=!busy&&pendingNote.isBlank());Text("Publish new note with attachments")}
 if(createNote) OutlinedTextField(noteBody,{noteBody=it},enabled=!busy&&pendingNote.isBlank(),label={Text("Notes / Instructions")},modifier=Modifier.fillMaxWidth(),shape=androidx.compose.foundation.shape.RoundedCornerShape(androidx.compose.ui.unit.Dp(12f)))
 if(pendingNote.isNotBlank()) Text("Note published. Retry remaining attachments without creating another note.")
 OutlinedTextField(title,{title=it},enabled=!busy,label={Text("Document Title")},modifier=Modifier.fillMaxWidth(),shape=androidx.compose.foundation.shape.RoundedCornerShape(androidx.compose.ui.unit.Dp(12f)))
 OutlinedButton(enabled=!busy,onClick={picker.launch(arrayOf("application/pdf","image/jpeg","image/png"))}){Text("Add PDF or Images (${uris.size}/10)")}
 OutlinedButton(enabled=!busy&&uris.size<10,onClick={try{val dir=File(context.cacheDir,"study-camera").apply{mkdirs()};val f=File.createTempFile("capture-",".jpg",dir);capturePath=f.absolutePath;camera.launch(androidx.core.content.FileProvider.getUriForFile(context,context.packageName+".study.camera",f))}catch(e:Exception){capturePath?.let{File(it).delete()};capturePath=null;msg="Camera unavailable"}}){Text("Capture Photo")}
 uris.forEach{u->key(u.toString()){Card(Modifier.fillMaxWidth()){Column(Modifier.padding(10.dp)){Text(localMeta[u]?.name?:"Document");Text(studySize(localMeta[u]?.size),style=MaterialTheme.typography.bodySmall);Row{TextButton(enabled=!busy,onClick={task{val result=withContext(Dispatchers.IO){val data=readStudyFile(context,u);val mime=if(u.scheme=="file")"image/jpeg" else context.contentResolver.getType(u);if(mime=="application/pdf"){val f=File.createTempFile("local-study-",".pdf",context.cacheDir);try{f.writeBytes(data);PdfRenderer(ParcelFileDescriptor.open(f,ParcelFileDescriptor.MODE_READ_ONLY)).use{r->r.openPage(0).use{pg->Bitmap.createBitmap(900,(900L*pg.height/pg.width).toInt().coerceIn(1,1500),Bitmap.Config.ARGB_8888).apply{eraseColor(android.graphics.Color.WHITE);pg.render(this,null,null,PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)}}}}finally{f.delete()}}else{val o=BitmapFactory.Options().apply{inJustDecodeBounds=true};BitmapFactory.decodeByteArray(data,0,data.size,o);o.inSampleSize=previewSampleSize(o.outWidth,o.outHeight,1500);o.inJustDecodeBounds=false;requireNotNull(BitmapFactory.decodeByteArray(data,0,data.size,o))}};localPreviewName=localMeta[u]?.name?:"Document";localPreview=result}}){Text("Preview")};TextButton(enabled=!busy,onClick={uris=uris-u;if(u.scheme=="file")u.path?.let{File(it).delete()}}){Text("Remove")}}}}}}
 localPreview?.let{bitmap->AlertDialog(onDismissRequest={localPreview=null},title={Text(localPreviewName)},text={Image(bitmap.asImageBitmap(),contentDescription="Attachment preview (first page for PDF)",modifier=Modifier.fillMaxWidth().heightIn(max=420.dp))},confirmButton={TextButton(onClick={localPreview=null}){Text("Close")}})}

 Button(modifier=Modifier.fillMaxWidth(),enabled=!busy&&uris.isNotEmpty()&&uris.none{(localMeta[it]?.size?:0L)>10485760L}&&batch.isNotBlank()&&subject.isNotBlank()&&title.trim().length in 1..180&&(!createNote||noteBody.trim().length in 1..20000),onClick={val queue=uris.toList();val chosenBatch=batch;val chosenSubject=subject;val chosenTitle=title.trim();var chosenPost=post;task{withContext(Dispatchers.IO){val hashes=mutableSetOf<String>();queue.forEach{u->val data=readStudyFile(context,u);val hash=java.security.MessageDigest.getInstance("SHA-256").digest(data).joinToString(""){"%02x".format(it)};require(hashes.add(hash)){"Duplicate file content in queue"}}};if(createNote){if(pendingNote.isBlank()){val result=withContext(Dispatchers.IO){api("/rest/v1/rpc/study_publish_note",JSONObject().put("p_batch",chosenBatch).put("p_subject",chosenSubject).put("p_title",chosenTitle).put("p_body",noteBody.trim()).toString())};pendingNote=UUID.fromString(result.trim().trim('"')).toString()};chosenPost=pendingNote};completed=0;total=queue.size;try{queue.forEachIndexed{index,u->progress="Uploading ${index+1} of ${queue.size}";withContext(Dispatchers.IO){val mime=if(u.scheme=="file") "image/jpeg" else context.contentResolver.getType(u)?:error("Unknown file");require(mime in listOf("application/pdf","image/jpeg","image/png"));val data=readStudyFile(context,u);val id=UUID.randomUUID().toString();val body=JSONObject().put("id",id).put("batch_id",chosenBatch).put("subject_id",chosenSubject).put("title",if(queue.size==1)chosenTitle else "$chosenTitle (${index+1}/${queue.size})").put("mime",mime).put("post_id",if(chosenPost.isBlank()) JSONObject.NULL else chosenPost);transfer(base,key,token,"/rest/v1/study_files","POST",body.toString().toByteArray());try{transfer(base,key,token,"/storage/v1/object/study-materials/$id","POST",data,mime)}catch(e:Exception){if(e is CancellationException)throw e;runCatching{api("/rest/v1/rpc/study_document_cleanup",JSONObject().put("p_id",id).toString())};throw e}};uris=uris-u;completed++;if(u.scheme=="file")u.path?.let{File(it).delete()}};title="";pendingNote="";noteBody="";createNote=false;refresh();msg="All documents uploaded"}finally{progress=""}}}){Text(if(createNote) "Publish Note & ${uris.size} Attachments" else "Upload ${uris.size} Documents")}
 if(progress.isNotBlank()){Text("$progress • ${completed*100/total}% completed");LinearProgressIndicator(progress={completed.toFloat()/total},modifier=Modifier.fillMaxWidth())}
 }
 }

 ModuleMetrics(listOf(Triple("Documents",rows.size.toString(),LibraryAccent),Triple("PDF Files",rows.count{it.optString("mime")=="application/pdf"}.toString(),ExamAccent)))
 OutlinedTextField(search,{search=it},label={Text("Search Documents")},modifier=Modifier.fillMaxWidth(),singleLine=true,trailingIcon={if(search.isNotEmpty()) TextButton(onClick={search=""}){Text("Clear")}},shape=androidx.compose.foundation.shape.RoundedCornerShape(androidx.compose.ui.unit.Dp(12f)));TextButton(enabled=!busy,onClick={task{refresh()}}){Text("Refresh Library")}
 Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){listOf("All","PDF","Images","Linked").forEach{f->FilterChip(selected=fileFilter==f,onClick={fileFilter=f},label={Text(f)})}}
 val librarySubjects=remember(rows){rows.map{it.optString("subject")}.filter{it.isNotBlank()}.distinct().sorted()}
 val libraryBatches=remember(rows){rows.map{it.optString("batch")}.filter{it.isNotBlank()}.distinct().sorted()}
 LibraryFilter("Subject",librarySubjects,librarySubject){librarySubject=it}
 LibraryFilter("Batch",libraryBatches,libraryBatch){libraryBatch=it}
 Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){FilterChip(selected=librarySort=="Recent",onClick={librarySort="Recent"},label={Text("Recent")});FilterChip(selected=librarySort=="Title",onClick={librarySort="Title"},label={Text("Title A–Z")});TextButton(onClick={search="";librarySubject="";libraryBatch="";fileFilter="All";librarySort="Recent"}){Text("Reset")}}
 LaunchedEffect(search,librarySubject,libraryBatch,fileFilter,librarySort){libraryLimit=20}
 val visible=remember(rows,search,librarySubject,libraryBatch,fileFilter,librarySort){
  val terms=search.trim().split(Regex("\\s+")).filter{it.isNotBlank()}
  val filtered=rows.filter{r->(librarySubject.isBlank()||r.optString("subject")==librarySubject)&&(libraryBatch.isBlank()||r.optString("batch")==libraryBatch)&&terms.all{term->listOf("title","subject","batch","post_title").any{r.optString(it).contains(term,true)}}&&when(fileFilter){"PDF"->r.optString("mime")=="application/pdf";"Images"->r.optString("mime").startsWith("image/");"Linked"->!r.isNull("post_title");else->true}}
  if(librarySort=="Title")filtered.sortedBy{it.optString("title").lowercase(java.util.Locale.ROOT)} else filtered
 }
 Text("${visible.size} of ${rows.size} Documents • Showing ${minOf(libraryLimit,visible.size)}",style=MaterialTheme.typography.bodySmall)
 if(libraryLimit>20) TextButton(onClick={libraryLimit=20}){Text("Show Less")}
 if(loaded&&!busy&&visible.isEmpty()&&msg.isBlank()) AcademyStatus("No Documents Found","Try Another Search or Refresh.",false)
 visible.take(libraryLimit).forEach{r->Card(Modifier.fillMaxWidth()){Column(Modifier.padding(10.dp),verticalArrangement=Arrangement.spacedBy(4.dp)){ModuleRecord(r.optString("title"),r.optString("batch")+" • "+r.optString("subject"),LibraryAccent);if(!r.isNull("post_title"))Text("Linked Note: "+r.optString("post_title"));ModuleTag(if(r.optString("mime")=="application/pdf") "PDF" else "Image",LibraryAccent);Row{TextButton(enabled=!busy,onClick={task{show(r,0)}}){Text("Preview")};TextButton(enabled=!busy,onClick={selected=r;save.launch("study-${r.getString("id")}."+when(r.getString("mime")){"application/pdf"->"pdf";"image/png"->"png";else->"jpg"})}){Text("Download")};TextButton(enabled=!busy,onClick={task{shareDocument(r)}}){Text("Share")}};if(r.optString("id") in manageable){Row{TextButton(enabled=!busy,onClick={editing=r;rename=r.optString("title")}){Text("Rename")};TextButton(enabled=!busy,onClick={deleting=r}){Text("Delete")}}}}}}
 if(visible.size>libraryLimit)OutlinedButton(onClick={libraryLimit+=20},modifier=Modifier.fillMaxWidth()){Text("Show More (${minOf(libraryLimit,visible.size)} of ${visible.size})")}
 if(rows.size>=200)Text("Showing up to 200 recent accessible documents.",style=MaterialTheme.typography.bodySmall)
 editing?.let{r->AlertDialog(onDismissRequest={editing=null},title={Text("Rename Document")},text={OutlinedTextField(rename,{rename=it},label={Text("Document Title")},shape=androidx.compose.foundation.shape.RoundedCornerShape(androidx.compose.ui.unit.Dp(12f)))},confirmButton={TextButton(enabled=rename.trim().length in 1..200&&!busy,onClick={val name=rename.trim();editing=null;task{withContext(Dispatchers.IO){api("/rest/v1/rpc/study_document_rename",JSONObject().put("p_id",r.getString("id")).put("p_title",name).toString())};refresh();msg="Document renamed"}}){Text("Save")}},dismissButton={TextButton(onClick={editing=null}){Text("Cancel")}})}
 deleting?.let{r->AlertDialog(onDismissRequest={deleting=null},title={Text("Delete Document?")},text={Text("Permanently remove ${r.optString("title")}? The linked note will remain.")},confirmButton={TextButton(enabled=!busy,onClick={deleting=null;task{withContext(Dispatchers.IO){val id=r.getString("id");transfer(base,key,token,"/storage/v1/object/study-materials/$id","DELETE");api("/rest/v1/rpc/study_document_cleanup",JSONObject().put("p_id",id).toString())};if(selected?.optString("id")==r.optString("id")){preview=null;selected=null;previewBytes=null;previewId=""};refresh();msg="Document deleted"}}){Text("Delete")}},dismissButton={TextButton(onClick={deleting=null}){Text("Cancel")}})}
 preview?.let{b->
  fun closePreview(){preview=null;previewBytes=null;previewId=""}
  Dialog(onDismissRequest={if(!busy)closePreview()},properties=DialogProperties(usePlatformDefaultWidth=false)){
   Surface(Modifier.fillMaxSize(),color=MaterialTheme.colorScheme.surface){
    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(12.dp)){
     Text(selected?.optString("title") ?: "Document Preview",style=MaterialTheme.typography.titleLarge)
     var zoom by remember(b){mutableStateOf(1f)};var offset by remember(b){mutableStateOf(Offset.Zero)}
     Box(Modifier.weight(1f).fillMaxWidth().clipToBounds().pointerInput(b){detectTransformGestures{_,pan,z,_->zoom=(zoom*z).coerceIn(1f,5f);offset=if(zoom==1f)Offset.Zero else Offset((offset.x+pan.x).coerceIn(-size.width*(zoom-1),size.width*(zoom-1)),(offset.y+pan.y).coerceIn(-size.height*(zoom-1),size.height*(zoom-1))) }},contentAlignment=Alignment.Center){
      Image(b.asImageBitmap(),contentDescription="Document Preview",modifier=Modifier.fillMaxSize().graphicsLayer(scaleX=zoom,scaleY=zoom,translationX=offset.x,translationY=offset.y))
     }
     if(busy)LinearProgressIndicator(Modifier.fillMaxWidth())
     if(msg.isNotBlank())Text(msg,color=MaterialTheme.colorScheme.error)
     Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically){
      TextButton(enabled=!busy&&page>0,onClick={selected?.let{r->task{show(r,page-1)}}}){Text("Previous")}
      Text("${page+1} / $pages")
      TextButton(enabled=!busy&&page+1<pages,onClick={selected?.let{r->task{show(r,page+1)}}}){Text("Next")}
     }
     Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){
      TextButton(onClick={zoom=1f;offset=Offset.Zero}){Text("Reset Zoom")}
      TextButton(enabled=!busy,onClick={selected?.let{r->task{shareDocument(r)}}}){Text("Share")}
      TextButton(enabled=!busy,onClick={closePreview()}){Text("Close")}
     }
    }
   }
  }
 }
 if(busy)LinearProgressIndicator(Modifier.fillMaxWidth());if(msg.isNotBlank()) AcademyStatus(if(msg.startsWith("Operation failed")) "Document Operation Failed" else "Document Library",msg,msg.startsWith("Operation failed"))
}
@Composable private fun MaterialChoice(label:String,rows:List<JSONObject>,value:String,change:(String)->Unit){var open by remember{mutableStateOf(false)};Box{OutlinedButton(onClick={open=true}){Text(rows.firstOrNull{it.optString("id")==value}?.optString("name")?:label)};DropdownMenu(open,{open=false}){rows.forEach{r->DropdownMenuItem(text={Text(r.optString("name"))},onClick={change(r.getString("id"));open=false})}}}}

@Composable private fun LibraryFilter(label:String,options:List<String>,value:String,change:(String)->Unit){
 var open by remember{mutableStateOf(false)}
 Box(Modifier.fillMaxWidth()){
  OutlinedButton(onClick={open=true},modifier=Modifier.fillMaxWidth()){Text(if(value.isBlank()) "All $label" else "$label: $value",maxLines=1)}
  DropdownMenu(expanded=open,onDismissRequest={open=false}){
   DropdownMenuItem(text={Text("All $label")},onClick={change("");open=false})
   options.forEach{option->DropdownMenuItem(text={Text(option)},onClick={change(option);open=false})}
  }
 }
}
