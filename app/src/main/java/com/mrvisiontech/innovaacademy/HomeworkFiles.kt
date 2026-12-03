package com.mrvisiontech.innovaacademy
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.*
import org.json.*
import java.util.UUID
import android.net.Uri
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import java.io.File
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.draw.clipToBounds

@Composable internal fun HomeworkFiles(post:String,owner:String,write:Boolean,host:String,key:String,token:String,api:(String,String?)->String){
 val context=LocalContext.current; val scope=rememberCoroutineScope()
 var expanded by remember{mutableStateOf(false)}; var busy by remember{mutableStateOf(false)}; var msg by remember{mutableStateOf("")}; var files by remember{mutableStateOf(emptyList<String>())}; var exporting by remember{mutableStateOf("")}
 suspend fun refresh(){val a=withContext(Dispatchers.IO){JSONArray(api("/rest/v1/rpc/homework_file_list",JSONObject().put("p_post",post).put("p_owner",owner).toString()))};files=(0 until a.length()).map{a.getString(it)}}
 fun task(action:suspend ()->Unit){if(busy)return;busy=true;msg="";scope.launch{try{action()}catch(e:CancellationException){throw e}catch(e:Exception){msg=safeRequestMessage(e,"Check file and permissions.")}finally{busy=false}}}
 var queue by remember(post,owner){mutableStateOf(emptyList<Uri>())}
 var capture by remember(post,owner){mutableStateOf<String?>(null)}
 var preview by remember(post,owner){mutableStateOf<Bitmap?>(null)}
 var previewPath by remember(post,owner){mutableStateOf("")}
 var previewBytes by remember(post,owner,host,token){mutableStateOf<ByteArray?>(null)}
 fun closePreview(){preview=null;previewBytes=null;previewPath=""}
 var page by remember{mutableStateOf(0)};var pages by remember{mutableStateOf(1)}
 var deleting by remember{mutableStateOf<String?>(null)}
 suspend fun show(path:String,index:Int){
  val cached=previewBytes?.takeIf{previewPath==path}
  val data=withContext(Dispatchers.IO){cached ?: transfer(host,key,token,"/storage/v1/object/authenticated/homework-files/$path","GET")}
  val result=withContext(Dispatchers.IO){
   if(path.endsWith(".pdf")){val f=File.createTempFile("study-homework-",".pdf",context.cacheDir);try{f.writeBytes(data);PdfRenderer(ParcelFileDescriptor.open(f,ParcelFileDescriptor.MODE_READ_ONLY)).use{r->r.openPage(index).use{pg->val b=Bitmap.createBitmap(1000,(1000L*pg.height/pg.width).toInt().coerceIn(1,1800),Bitmap.Config.ARGB_8888);b.eraseColor(android.graphics.Color.WHITE);pg.render(b,null,null,PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY);Pair(b,r.pageCount)}}}finally{f.delete()}}
   else{val o=BitmapFactory.Options().apply{inJustDecodeBounds=true};BitmapFactory.decodeByteArray(data,0,data.size,o);o.inSampleSize=previewSampleSize(o.outWidth,o.outHeight,1600);o.inJustDecodeBounds=false;Pair(requireNotNull(BitmapFactory.decodeByteArray(data,0,data.size,o)),1)}
  };previewBytes=data.takeIf{path.endsWith(".pdf")};preview=result.first;pages=result.second;page=index;previewPath=path
 }
 val picker=rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()){uris->queue=(queue+uris).distinct().take(10)}
 val camera=rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()){ok->val path=capture;capture=null;if(path!=null){if(ok&&queue.size<10)queue=queue+Uri.fromFile(File(path)) else File(path).delete()}}
 fun upload(){task{while(queue.isNotEmpty()){val uri=queue.first();withContext(Dispatchers.IO){val mime=if(uri.scheme=="file")"image/jpeg" else context.contentResolver.getType(uri);val ext=when(mime){"application/pdf"->"pdf";"image/jpeg"->"jpg";"image/png"->"png";else->error("Unsupported file")};val bytes=readStudyFile(context,uri);transfer(host,key,token,"/storage/v1/object/homework-files/$post/$owner/${UUID.randomUUID()}.$ext","POST",bytes,requireNotNull(mime))};queue=queue.drop(1);if(uri.scheme=="file")uri.path?.let{File(it).delete()}};refresh();msg="Attachments uploaded"}}
 val save=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")){uri->val path=exporting;exporting="";if(uri!=null&&path.isNotBlank())task{withContext(Dispatchers.IO){val bytes=transfer(host,key,token,"/storage/v1/object/authenticated/homework-files/$path","GET");requireNotNull(context.contentResolver.openOutputStream(uri)).use{it.write(bytes)}};msg="Document saved"}}
 TextButton(enabled=!busy,onClick={expanded=!expanded;if(expanded)task{refresh()}}){Text(if(expanded) "Hide Attachments" else if(owner=="assignment") "Homework Attachments" else "Submission Attachments")}
 if(expanded){
  if(busy)LinearProgressIndicator()
  if(write){
   OutlinedButton(enabled=!busy&&queue.size<10,onClick={picker.launch(arrayOf("application/pdf","image/jpeg","image/png"))}){Text("Select PDF / Images (10 MB each)")}
   OutlinedButton(enabled=!busy&&queue.size<10,onClick={try{val f=File.createTempFile("capture-",".jpg",File(context.cacheDir,"study-camera").apply{mkdirs()});capture=f.absolutePath;camera.launch(androidx.core.content.FileProvider.getUriForFile(context,context.packageName+".study.camera",f))}catch(e:Exception){capture?.let{File(it).delete()};capture=null;msg="Camera unavailable"}}){Text("Capture Photo")}
   if(queue.isNotEmpty()){Text("${queue.size} files waiting");Button(enabled=!busy,onClick={upload()}){Text("Upload / Retry")};TextButton(enabled=!busy,onClick={queue.filter{it.scheme=="file"}.forEach{it.path?.let{p->File(p).delete()}};queue=emptyList()}){Text("Clear Selection")}}
  }
  TextButton(enabled=!busy,onClick={task{refresh()}}){Text("Refresh Attachments")}
  files.forEachIndexed{i,path->androidx.compose.runtime.key(path){Text("Attachment ${i+1} (${path.substringAfterLast('.').uppercase()})");Row{TextButton(enabled=!busy,onClick={task{show(path,0)}}){Text("Preview")};TextButton(enabled=!busy&&exporting.isEmpty(),onClick={exporting=path;save.launch("Homework-${i+1}.${path.substringAfterLast('.')}")}){Text("Save")};if(write)TextButton(enabled=!busy,onClick={deleting=path}){Text("Delete")}}}}
  if(files.isEmpty()&&!busy)Text("No Attachments");if(msg.isNotEmpty())Text(msg)
 }
 deleting?.let{path->AlertDialog(onDismissRequest={deleting=null},title={Text("Delete Attachment?")},text={Text("This file will be permanently removed.")},confirmButton={TextButton(onClick={deleting=null;task{withContext(Dispatchers.IO){transfer(host,key,token,"/storage/v1/object/homework-files/$path","DELETE")};refresh();msg="Attachment deleted"}}){Text("Delete")}},dismissButton={TextButton(onClick={deleting=null}){Text("Cancel")}})}
 preview?.let{bitmap->var zoom by remember(previewPath,page){mutableStateOf(1f)};AlertDialog(onDismissRequest={if(!busy)closePreview()},title={Text("Document Preview")},text={Column{Image(bitmap.asImageBitmap(),"Attachment preview",Modifier.fillMaxWidth().height(320.dp).clipToBounds().pointerInput(Unit){detectTransformGestures{_,_,z,_->zoom=(zoom*z).coerceIn(1f,4f)}}.graphicsLayer(scaleX=zoom,scaleY=zoom));if(pages>1)Row{TextButton(enabled=!busy&&page>0,onClick={task{show(previewPath,page-1)}}){Text("Previous")};Text("${page+1}/$pages");TextButton(enabled=!busy&&page+1<pages,onClick={task{show(previewPath,page+1)}}){Text("Next")}};if(busy)LinearProgressIndicator();if(msg.isNotEmpty())Text(msg)}},confirmButton={TextButton(enabled=!busy,onClick={closePreview()}){Text("Close")}})}
}
