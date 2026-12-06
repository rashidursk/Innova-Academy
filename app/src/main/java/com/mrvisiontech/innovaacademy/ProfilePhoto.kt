package com.mrvisiontech.innovaacademy

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*
import org.json.JSONObject
import org.json.JSONArray
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File

internal data class ProfileStorage(val host:String,val key:String,val token:String)
internal val LocalProfileStorage = staticCompositionLocalOf<ProfileStorage?> { null }

internal fun decodeProfilePhoto(bytes:ByteArray):Bitmap {
 val opts=BitmapFactory.Options().apply{inJustDecodeBounds=true}
 BitmapFactory.decodeByteArray(bytes,0,bytes.size,opts)
 opts.inSampleSize=previewSampleSize(opts.outWidth,opts.outHeight,1200);opts.inJustDecodeBounds=false
 val raw=requireNotNull(BitmapFactory.decodeByteArray(bytes,0,bytes.size,opts))
 val orientation=runCatching{ExifInterface(ByteArrayInputStream(bytes)).getAttributeInt(ExifInterface.TAG_ORIENTATION,1)}.getOrDefault(1)
 val matrix=Matrix().apply{when(orientation){2->setScale(-1f,1f);3->setRotate(180f);4->setScale(1f,-1f);5->{setRotate(90f);postScale(-1f,1f)};6->setRotate(90f);7->{setRotate(-90f);postScale(-1f,1f)};8->setRotate(-90f);else->Unit}}
 val rotated=Bitmap.createBitmap(raw,0,0,raw.width,raw.height,matrix,true)
 if(rotated !== raw) raw.recycle()
 return rotated
}

private fun cropProfilePhoto(source:Bitmap, zoom:Float=1f, x:Float=0.5f, y:Float=0.5f):Bitmap {
 val side=(minOf(source.width,source.height)/zoom).toInt().coerceAtLeast(1)
 val left=((source.width-side)*x).toInt().coerceIn(0,source.width-side)
 val top=((source.height-side)*y).toInt().coerceIn(0,source.height-side)
 val crop=Bitmap.createBitmap(source,left,top,side,side)
 val size=minOf(720,side)
 val scaled=Bitmap.createScaledBitmap(crop,size,size,true)
 if(crop !== source && crop !== scaled) crop.recycle()
 return scaled
}

@Composable internal fun ProfilePhoto(kind:String,id:String){
 val storage=LocalProfileStorage.current ?: return
 val context=LocalContext.current;val scope=rememberCoroutineScope()
 if(kind !in listOf("student","teacher") || storage.token.isBlank()) return
 val path="$kind/${java.util.UUID.fromString(id)}.jpg"
 val base="/storage/v1/object/profile-photos/$path"
 var photo by remember(kind,id,storage.token){mutableStateOf<Bitmap?>(null)}
 var pending by remember(kind,id,storage.token){mutableStateOf<Bitmap?>(null)}
 var zoom by remember(pending){mutableStateOf(1f)}
 var cropX by remember(pending){mutableStateOf(0.5f)}
 var cropY by remember(pending){mutableStateOf(0.5f)}
 var rotation by remember(pending){mutableStateOf(0)}
 val oriented=remember(pending,rotation){pending?.let{if(rotation==0)it else Bitmap.createBitmap(it,0,0,it.width,it.height,Matrix().apply{setRotate(rotation.toFloat())},true)}}
 val preview by produceState<Bitmap?>(null,oriented,zoom,cropX,cropY){
  value=null
  val source=oriented ?: return@produceState
  delay(90)
  value=withContext(Dispatchers.Default){cropProfilePhoto(source,zoom,cropX,cropY)}
 }
 var busy by remember{mutableStateOf(false)};var msg by remember{mutableStateOf("")}
 var confirm by remember{mutableStateOf(false)}
 var capture by androidx.compose.runtime.saveable.rememberSaveable{mutableStateOf<String?>(null)}
 suspend fun refresh(){
  val result=withContext(Dispatchers.IO){
   val source=loadPrivateProfilePhoto(storage,kind,id)
   source?.let{val cropped=cropProfilePhoto(it);if(cropped !== it)it.recycle();cropped}
  };photo=result
 }
 fun task(action:suspend ()->Unit){if(busy)return;busy=true;msg="";scope.launch{try{action()}catch(e:CancellationException){throw e}catch(e:Exception){msg="Photo operation failed. Check connection and photo migration."}finally{busy=false}}}
 val picker=rememberLauncherForActivityResult(ActivityResultContracts.GetContent()){uri->if(uri!=null)task{pending=withContext(Dispatchers.IO){decodeProfilePhoto(readStudyFile(context,uri))}}}
 val camera=rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()){ok->val f=capture?.let{File(it)};capture=null;if(f!=null){if(ok)task{try{pending=withContext(Dispatchers.IO){decodeProfilePhoto(f.inputStream().use{readBoundedBytes(it,10485760)})}}finally{f.delete()}}else f.delete()}}
 LaunchedEffect(kind,id,storage.token){task{refresh()}}
 Column(Modifier.fillMaxWidth(),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(4.dp)){
  Text("Profile Photo",style=MaterialTheme.typography.titleMedium)
  (preview?:photo)?.let{Image(it.asImageBitmap(),"Profile photo",Modifier.size(132.dp).clip(CircleShape))} ?: Text("No Photo",style=MaterialTheme.typography.bodySmall)
  if(busy) LinearProgressIndicator(Modifier.fillMaxWidth())
  Row{TextButton(enabled=!busy,onClick={picker.launch("image/*")}){Text("Gallery")};TextButton(enabled=!busy,onClick={try{val f=File.createTempFile("profile-",".jpg",File(context.cacheDir,"study-camera").apply{mkdirs()});capture=f.absolutePath;camera.launch(androidx.core.content.FileProvider.getUriForFile(context,context.packageName+".study.camera",f))}catch(e:Exception){capture?.let{File(it).delete()};capture=null;msg="Camera unavailable"}}){Text("Camera")};TextButton(enabled=!busy&&photo!=null&&pending==null,onClick={confirm=true}){Text("Remove")}}
  if(pending!=null){
  Text("Adjust Profile Photo",style=MaterialTheme.typography.titleSmall)
  pending?.let{Image(it.asImageBitmap(),"Original photo",Modifier.size(100.dp),contentScale=androidx.compose.ui.layout.ContentScale.Fit)}
  Text("Zoom",style=MaterialTheme.typography.bodySmall)
  Slider(value=zoom,onValueChange={zoom=it},valueRange=1f..3f,enabled=!busy)
  Text("Horizontal position",style=MaterialTheme.typography.bodySmall)
  Slider(value=cropX,onValueChange={cropX=it},enabled=!busy)
  Text("Vertical position",style=MaterialTheme.typography.bodySmall)
  Slider(value=cropY,onValueChange={cropY=it},enabled=!busy)
  Row{TextButton(enabled=!busy,onClick={rotation=(rotation+270)%360}){Text("Rotate Left")};TextButton(enabled=!busy,onClick={rotation=(rotation+90)%360}){Text("Rotate Right")};TextButton(enabled=!busy,onClick={rotation=0;zoom=1f;cropX=0.5f;cropY=0.5f}){Text("Reset")}}
  Text("Square crop preview above",style=MaterialTheme.typography.bodySmall);Row{Button(enabled=!busy&&preview!=null,onClick={val source=oriented ?: return@Button;val z=zoom;val x=cropX;val y=cropY;task{withContext(Dispatchers.IO){val selected=cropProfilePhoto(source,z,x,y);val bytes=ByteArrayOutputStream().use{out->check(selected.compress(Bitmap.CompressFormat.JPEG,85,out));out.toByteArray()};if(selected !== source)selected.recycle();transfer(storage.host,storage.key,storage.token,base,"POST",bytes,"image/jpeg",upsert=true)};pending=null;refresh();msg="Photo saved"}}){Text("Save Photo")};TextButton(enabled=!busy,onClick={pending=null}){Text("Cancel")}}}
  TextButton(enabled=!busy,onClick={task{refresh()}}){Text("Refresh Photo")}
  if(msg.isNotBlank()) Text(msg,style=MaterialTheme.typography.bodySmall)
 }
 if(confirm) AlertDialog(onDismissRequest={confirm=false},title={Text("Remove Profile Photo?")},text={Text("The stored photo will be permanently removed.")},confirmButton={TextButton(onClick={confirm=false;task{withContext(Dispatchers.IO){transfer(storage.host,storage.key,storage.token,base,"DELETE")};photo=null;refresh();msg="Photo removed"}}){Text("Remove")}},dismissButton={TextButton(onClick={confirm=false}){Text("Cancel")}})
}

// Direct authenticated read avoids an extra storage listing for existing photos.
internal fun loadPrivateProfilePhoto(storage:ProfileStorage,kind:String,id:String):Bitmap? {
 require(kind in listOf("student","teacher"))
 val safeId=java.util.UUID.fromString(id).toString()
 return try {
  decodeProfilePhoto(transfer(storage.host,storage.key,storage.token,"/storage/v1/object/authenticated/profile-photos/$kind/$safeId.jpg","GET"))
 } catch(e:HttpFailure){
  if(e.status==404) null else if(e.status==400){
   // Some Storage deployments return 400 for a missing object. Confirm via listing.
   val query=JSONObject().put("prefix",kind).put("search","$safeId.jpg").put("limit",10)
   val rows=JSONArray(String(transfer(storage.host,storage.key,storage.token,"/storage/v1/object/list/profile-photos","POST",query.toString().toByteArray()),Charsets.UTF_8))
   if((0 until rows.length()).none{rows.getJSONObject(it).optString("name")=="$safeId.jpg"}) null else throw e
  } else throw e
 }
}
