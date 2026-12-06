package com.mrvisiontech.innovaacademy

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
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

@Composable internal fun ProfileDocuments(kind:String,id:String){
 val storage=LocalProfileStorage.current ?: return
 if(kind !in listOf("student","teacher") || storage.token.isBlank()) return
 val prefix="$kind/${UUID.fromString(id)}"
 val bucket="/storage/v1/object/profile-documents"
 val context=LocalContext.current
 val scope=rememberCoroutineScope()
 var open by remember(kind,id,storage.token){mutableStateOf(false)}
 var busy by remember(kind,id,storage.token){mutableStateOf(false)}
 var message by remember(kind,id,storage.token){mutableStateOf("")}
 var names by remember(kind,id,storage.token){mutableStateOf(emptyList<String>())}
 var visibleLimit by remember(kind,id,storage.token){mutableIntStateOf(20)}
 var category by remember(kind,id,storage.token){mutableStateOf("certificate")}
 var deleting by remember(kind,id,storage.token){mutableStateOf<String?>(null)}
 var selected by remember(kind,id,storage.token){mutableStateOf<String?>(null)}
 var bytes by remember(kind,id,storage.token){mutableStateOf<ByteArray?>(null)}
 var bitmap by remember(kind,id,storage.token){mutableStateOf<Bitmap?>(null)}
 var page by remember(kind,id,storage.token){mutableStateOf(0)}
 var pages by remember(kind,id,storage.token){mutableStateOf(1)}
 fun task(action:suspend ()->Unit){if(busy)return;busy=true;message="";scope.launch{try{action()}catch(e:CancellationException){throw e}catch(e:Exception){message="Document operation failed. Check connection, file and permissions."}finally{busy=false}}}
 suspend fun refresh(){names=withContext(Dispatchers.IO){val result=mutableListOf<String>();var offset=0;while(true){val body=JSONObject().put("prefix",prefix).put("limit",100).put("offset",offset).put("sortBy",JSONObject().put("column","name").put("order","asc"));val rows=JSONArray(String(transfer(storage.host,storage.key,storage.token,"/storage/v1/object/list/profile-documents","POST",body.toString().toByteArray()),Charsets.UTF_8));for(i in 0 until rows.length()){val n=rows.getJSONObject(i).optString("name");if(n.matches(Regex("(certificate|identity|academic|other)-[0-9a-f-]{36}\\.(pdf|jpg|png)")))result.add(n)};if(rows.length()<100)break;offset+=100};result}}
 suspend fun render(data:ByteArray,name:String,index:Int){val result=withContext(Dispatchers.IO){if(name.endsWith(".pdf")){val file=File.createTempFile("private-profile-",".pdf",context.cacheDir);try{file.writeBytes(data);PdfRenderer(ParcelFileDescriptor.open(file,ParcelFileDescriptor.MODE_READ_ONLY)).use{r->r.openPage(index).use{p->val image=Bitmap.createBitmap(800,(800L*p.height/p.width).toInt().coerceIn(1,1400),Bitmap.Config.ARGB_8888);image.eraseColor(android.graphics.Color.WHITE);p.render(image,null,null,PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY);image to r.pageCount}}}finally{file.delete()}}else{val opts=BitmapFactory.Options().apply{inJustDecodeBounds=true};BitmapFactory.decodeByteArray(data,0,data.size,opts);opts.inSampleSize=previewSampleSize(opts.outWidth,opts.outHeight,1000);opts.inJustDecodeBounds=false;requireNotNull(BitmapFactory.decodeByteArray(data,0,data.size,opts)) to 1}};bitmap=result.first;pages=result.second;page=index}
 val picker=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri->if(uri!=null)task{val cat=category;withContext(Dispatchers.IO){val data=readStudyFile(context,uri);val mime=context.contentResolver.getType(uri);require(validProfileDocument(data,mime)){"Invalid file content"};val ext=when(mime){"application/pdf"->"pdf";"image/jpeg"->"jpg";"image/png"->"png";else->error("Unsupported file")};transfer(storage.host,storage.key,storage.token,"$bucket/$prefix/$cat-${UUID.randomUUID()}.$ext","POST",data,mime)};refresh();message="Document uploaded"}}
 val save=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")){uri->val data=bytes;if(uri!=null&&data!=null)task{withContext(Dispatchers.IO){requireNotNull(context.contentResolver.openOutputStream(uri)).use{it.write(data)}};message="Saved outside the private vault"}}
 OutlinedButton(onClick={open=!open;if(open){visibleLimit=20;task{refresh()}}else{names=emptyList();selected=null;bytes=null;bitmap=null;deleting=null}},enabled=!busy,modifier=Modifier.fillMaxWidth()){Text(if(open)"Hide Private Documents" else "Private Documents")}
 if(open){
 ModuleBanner("Document Gallery","${names.size} private documents",LibraryAccent)
 Text("Administrator only • PDF / JPEG / PNG • 10 MB per file",style=MaterialTheme.typography.bodySmall)
 listOf("certificate","identity","academic","other").chunked(2).forEach{group->Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){group.forEach{c->FilterChip(selected=category==c,onClick={category=c},label={Text(c.replaceFirstChar{it.uppercase()})},enabled=!busy)}}}
 Row{TextButton(enabled=!busy,onClick={picker.launch(arrayOf("application/pdf","image/jpeg","image/png"))}){Text("Upload")};TextButton(enabled=!busy,onClick={task{refresh()}}){Text("Refresh")}}
 if(busy)LinearProgressIndicator(Modifier.fillMaxWidth())
 if(message.isNotBlank())Text(message,style=MaterialTheme.typography.bodySmall)
 if(names.isEmpty()&&!busy)Text("No documents")
 names.take(visibleLimit).forEachIndexed{index,name->OutlinedCard(Modifier.fillMaxWidth()){Column(Modifier.padding(8.dp)){ModuleRecord("${name.substringBefore('-').replaceFirstChar{it.uppercase()}} ${index+1}",name.substringAfterLast('.').uppercase(),LibraryAccent);Row{TextButton(enabled=!busy,onClick={task{val data=withContext(Dispatchers.IO){transfer(storage.host,storage.key,storage.token,"/storage/v1/object/authenticated/profile-documents/$prefix/$name","GET")};render(data,name,0);bytes=data;selected=name}}){Text("Preview")};TextButton(enabled=!busy,onClick={deleting=name}){Text("Delete")}}}}}
 if(names.size>visibleLimit) TextButton(onClick={visibleLimit+=20},enabled=!busy){Text("Show more (${names.size-visibleLimit} remaining)")}
 }
 deleting?.let{name->AlertDialog(onDismissRequest={deleting=null},title={Text("Delete private document?")},text={Text("This permanently removes the stored document.")},confirmButton={TextButton(onClick={deleting=null;task{withContext(Dispatchers.IO){transfer(storage.host,storage.key,storage.token,"$bucket/$prefix/$name","DELETE")};refresh()}}){Text("Delete")}},dismissButton={TextButton(onClick={deleting=null}){Text("Cancel")}})}
 selected?.let{name->AlertDialog(onDismissRequest={if(!busy){selected=null;bytes=null;bitmap=null}},title={Text("Private Document")},text={Column{bitmap?.let{Image(it.asImageBitmap(),"Document preview",Modifier.fillMaxWidth().heightIn(max=360.dp))};Row{TextButton(enabled=!busy&&page>0,onClick={task{render(requireNotNull(bytes),name,page-1)}}){Text("Previous")};Text("${page+1}/$pages");TextButton(enabled=!busy&&page+1<pages,onClick={task{render(requireNotNull(bytes),name,page+1)}}){Text("Next")}};Text("Saving creates a copy outside private storage.",style=MaterialTheme.typography.bodySmall);TextButton(enabled=!busy,onClick={save.launch(name)}){Text("Save Copy")}}},confirmButton={TextButton(enabled=!busy,onClick={selected=null;bytes=null;bitmap=null}){Text("Close")}})}
}

internal fun validProfileDocument(data:ByteArray,mime:String?):Boolean {
 fun starts(vararg signature:Int)=data.size>=signature.size && signature.indices.all{(data[it].toInt() and 255)==signature[it]}
 return when(mime){
  "application/pdf"->starts(37,80,68,70,45)
  "image/jpeg"->starts(255,216,255)
  "image/png"->starts(137,80,78,71,13,10,26,10)
  else->false
 }
}
