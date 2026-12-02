package com.mrvisiontech.innovaacademy

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Color
import android.graphics.pdf.PdfDocument
import android.graphics.BitmapFactory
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
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import kotlinx.coroutines.*
import org.json.*

private fun makeCard(r:JSONObject, teacher:Boolean, photo:Bitmap?):Bitmap {
 val b=Bitmap.createBitmap(1012,638,Bitmap.Config.ARGB_8888); val c=Canvas(b); val p=Paint(Paint.ANTI_ALIAS_FLAG)
 c.drawColor(Color.rgb(248,250,252)); val accent=if(teacher) Color.rgb(105,65,165) else Color.rgb(36,87,181); p.shader=android.graphics.LinearGradient(0f,0f,1012f,130f,accent,Color.rgb(0,95,76),android.graphics.Shader.TileMode.CLAMP); c.drawRect(0f,0f,1012f,130f,p); p.shader=null; p.color=accent; c.drawRect(0f,130f,1012f,140f,p); c.drawRect(0f,625f,1012f,638f,p)
 fun line(t:String,x:Float,y:Float,size:Float,max:Float,color:Int=Color.BLACK){p.color=color;p.textSize=size; val v=t.replace('\n',' '); c.drawText(v.take(160),x,y,p.apply { textSize=size*minOf(1f,max/measureText(v.take(160)).coerceAtLeast(1f)) })}
 line("INNOVA ACADEMY",40f,65f,48f,930f,Color.WHITE);line(if(teacher) "TEACHER ID CARD" else "STUDENT ID CARD",40f,110f,28f,930f,Color.WHITE)
 if(photo!=null)c.drawBitmap(photo,null,android.graphics.Rect(40,170,250,410),p) else {p.color=Color.LTGRAY;c.drawRect(40f,170f,250f,410f,p);line("PHOTO",80f,300f,28f,150f)}
 val code=r.optString(if(teacher) "code" else "student_code")
 line(r.optString("name"),280f,225f,44f,680f);line(if(teacher) "Subject: "+r.optString("subject") else "Class: "+r.optString("class_name"),280f,285f,32f,680f);line("Batch: "+r.optString("batch"),280f,335f,32f,680f);line("ID: $code",40f,480f,28f,700f)
 val q=QRCodeWriter().encode("INNOVA:$code",BarcodeFormat.QR_CODE,210,210);p.color=Color.WHITE;c.drawRect(760f,380f,990f,610f,p);p.color=Color.BLACK
 for(y in 0 until q.height)for(x in 0 until q.width)if(q[x,y])c.drawRect(770f+x,390f+y,771f+x,391f+y,p)
 line("Academy identification • Not a government ID",40f,590f,23f,710f);return b
}
@Composable fun IdCardPanel(demo:Boolean,api:(String,String?)->String){
 val ctx=LocalContext.current;val scope=rememberCoroutineScope();var teacher by remember{mutableStateOf(false)};var rows by remember{mutableStateOf(emptyList<JSONObject>())};var selected by remember{mutableStateOf<JSONObject?>(null)};var photo by remember{mutableStateOf<Bitmap?>(null)};var query by remember{mutableStateOf("")};var status by remember{mutableStateOf("")};var busy by remember{mutableStateOf(false)}
 val card=remember(selected,teacher,photo){selected?.let{makeCard(it,teacher,photo)}}
 val picker=rememberLauncherForActivityResult(ActivityResultContracts.GetContent()){uri->if(uri!=null){try{val opts=BitmapFactory.Options().apply{inJustDecodeBounds=true};ctx.contentResolver.openInputStream(uri)?.use{BitmapFactory.decodeStream(it,null,opts)};opts.inSampleSize=maxOf(1,maxOf(opts.outWidth,opts.outHeight)/600);opts.inJustDecodeBounds=false;photo=ctx.contentResolver.openInputStream(uri)?.use{BitmapFactory.decodeStream(it,null,opts)}}catch(e:Exception){status="Photo could not be opened"}}}
 val png=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/png")){uri->if(uri!=null)try{ctx.contentResolver.openOutputStream(uri)?.use{check(card?.compress(Bitmap.CompressFormat.PNG,100,it)==true)}?:error("No output");status="PNG saved"}catch(e:Exception){status="Export failed"}}
 val pdf=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")){uri->if(uri!=null)try{val bitmap=card?:error("No card");val doc=PdfDocument();try{val page=doc.startPage(PdfDocument.PageInfo.Builder(243,153,1).create());page.canvas.drawBitmap(bitmap,null,android.graphics.Rect(0,0,243,153),null);doc.finishPage(page);ctx.contentResolver.openOutputStream(uri)?.use{doc.writeTo(it)}?:error("No output");status="PDF saved"}finally{doc.close()}}catch(e:Exception){status="Export failed"}}
 LaunchedEffect(teacher){selected=null;photo=null;rows=emptyList();busy=true;status="";try{rows=if(demo)listOf(JSONObject().put("name","Sample ${if(teacher) "Teacher" else "Student"}").put("code","DEMO-T").put("student_code","DEMO-S").put("class_name","VIII").put("subject","Mathematics").put("batch","A")) else withContext(Dispatchers.IO){val fields=if(teacher) "name,code,subject,batch" else "name,student_code,class_name,batch";val a=JSONArray(api("/rest/v1/${if(teacher) "teachers" else "admissions"}?select=$fields&active=eq.true&order=name.asc",null));(0 until a.length()).map{a.getJSONObject(it)}}}catch(e:CancellationException){throw e}catch(e:Exception){status="Unable to load records"}finally{busy=false}}
 ModuleBanner("ID Card Management","Student and teacher identification • PDF / PNG",if(teacher) TeacherAccent else StudentAccent);Row{FilterChip(!teacher,{teacher=false},{Text("Students")});Spacer(Modifier.width(8.dp));FilterChip(teacher,{teacher=true},{Text("Teachers")})}
 OutlinedTextField(query,{query=it},label={Text("Search Name or Batch")},modifier=Modifier.fillMaxWidth());if(busy)LinearProgressIndicator()
 rows.filter{it.optString("name").contains(query,true)||it.optString("batch").contains(query,true)}.forEach{r->TextButton(onClick={selected=r;photo=null}){Text(r.optString("name")+" • "+r.optString("batch"))}}
 if(card!=null){ModuleSection("ID Card Preview");OutlinedCard(Modifier.fillMaxWidth()){Image(card.asImageBitmap(),"ID Card Preview",Modifier.fillMaxWidth().padding(6.dp))};Row{TextButton(onClick={picker.launch("image/*")}){Text("Choose Photo")};TextButton(onClick={photo=null}){Text("Remove Photo")}};Row{Button(onClick={png.launch("innova-id.png")}){Text("PNG")};Spacer(Modifier.width(8.dp));Button(onClick={pdf.launch("innova-id.pdf")}){Text("PDF")}}};if(status.isNotBlank())Text(status)
}
