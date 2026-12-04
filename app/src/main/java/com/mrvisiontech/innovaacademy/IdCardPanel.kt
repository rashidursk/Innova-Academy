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

private fun makeCard(context:android.content.Context,r:JSONObject, teacher:Boolean, photo:Bitmap?):Bitmap {
 val b=Bitmap.createBitmap(1012,638,Bitmap.Config.ARGB_8888); val c=Canvas(b); val p=Paint(Paint.ANTI_ALIAS_FLAG)
 c.drawColor(Color.rgb(248,250,252)); val accent=if(teacher) Color.rgb(105,65,165) else Color.rgb(36,87,181); p.shader=android.graphics.LinearGradient(0f,0f,1012f,130f,accent,Color.rgb(0,95,76),android.graphics.Shader.TileMode.CLAMP); c.drawRect(0f,0f,1012f,130f,p); p.shader=null; p.color=accent; c.drawRect(0f,130f,1012f,140f,p); c.drawRect(0f,625f,1012f,638f,p)
 fun line(t:String,x:Float,y:Float,size:Float,max:Float,color:Int=Color.BLACK){p.color=color;p.textSize=size; val v=t.replace('\n',' '); c.drawText(v.take(160),x,y,p.apply { textSize=size*minOf(1f,max/measureText(v.take(160)).coerceAtLeast(1f)) })}
 p.typeface=android.graphics.Typeface.create("sans-serif",android.graphics.Typeface.BOLD);line("INNOVA ACADEMY",40f,65f,48f,810f,Color.WHITE);line(if(teacher) "TEACHER ID CARD" else "STUDENT ID CARD",40f,110f,28f,810f,Color.WHITE)
 p.color=Color.WHITE; c.drawRoundRect(870f,8f,998f,122f,16f,16f,p); drawAcademyBrand(context,c,880f,12f,106f)
 p.typeface=android.graphics.Typeface.DEFAULT; if(photo!=null){
 val scale=maxOf(210f/photo.width,240f/photo.height);val w=210f/scale;val h=240f/scale
 val left=((photo.width-w)/2).toInt();val top=((photo.height-h)/2).toInt()
 p.isFilterBitmap=true;c.drawBitmap(photo,android.graphics.Rect(left,top,(left+w).toInt().coerceAtMost(photo.width),(top+h).toInt().coerceAtMost(photo.height)),android.graphics.Rect(40,170,250,410),p)
 } else {p.color=Color.rgb(226,232,240);c.drawRoundRect(40f,170f,250f,410f,16f,16f,p);line("PHOTO",80f,300f,28f,150f)}
 val code=r.optString(if(teacher) "code" else "student_code")
 p.typeface=android.graphics.Typeface.DEFAULT_BOLD;line(r.optString("name"),280f,225f,44f,680f);p.typeface=android.graphics.Typeface.DEFAULT;line(if(teacher) "Subject: "+r.optString("subject") else "Class: "+r.optString("class_name"),280f,285f,32f,680f);line("Batch: "+r.optString("batch"),280f,335f,32f,680f);p.color=Color.rgb(226,232,240);c.drawRoundRect(30f,438f,738f,502f,12f,12f,p);line("ID: $code",45f,480f,28f,675f)
 val q=QRCodeWriter().encode("INNOVA:$code",BarcodeFormat.QR_CODE,210,210);p.color=Color.WHITE;c.drawRect(760f,380f,990f,610f,p);p.color=Color.BLACK
 for(y in 0 until q.height)for(x in 0 until q.width)if(q[x,y])c.drawRect(770f+x,390f+y,771f+x,391f+y,p)
 line("Academy identification • Not a government ID",40f,590f,23f,710f);return b
}
@Composable fun IdCardPanel(demo:Boolean,api:(String,String?)->String){
 val ctx=LocalContext.current;val scope=rememberCoroutineScope();var teacher by remember{mutableStateOf(false)};var rows by remember{mutableStateOf(emptyList<JSONObject>())};var selected by remember{mutableStateOf<JSONObject?>(null)};var photo by remember{mutableStateOf<Bitmap?>(null)};var query by remember{mutableStateOf("")};var status by remember{mutableStateOf("")};var busy by remember{mutableStateOf(false)};var saved by remember{mutableStateOf<android.net.Uri?>(null)}
 var page by remember{mutableIntStateOf(0)}
 val card=remember(selected,teacher,photo){selected?.let{makeCard(ctx,it,teacher,photo)}}
 LaunchedEffect(selected,teacher,photo){saved=null}
 val picker=rememberLauncherForActivityResult(ActivityResultContracts.GetContent()){uri->if(uri!=null){try{val opts=BitmapFactory.Options().apply{inJustDecodeBounds=true};ctx.contentResolver.openInputStream(uri)?.use{BitmapFactory.decodeStream(it,null,opts)};opts.inSampleSize=previewSampleSize(opts.outWidth,opts.outHeight,900);opts.inJustDecodeBounds=false;photo=ctx.contentResolver.openInputStream(uri)?.use{BitmapFactory.decodeStream(it,null,opts)}}catch(e:Exception){status="Photo could not be opened"}}}
 val png=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/png")){uri->if(uri!=null)try{ctx.contentResolver.openOutputStream(uri)?.use{check(card?.compress(Bitmap.CompressFormat.PNG,100,it)==true)}?:error("No output");status="PNG saved"}catch(e:Exception){status="Export failed"}}
 val pdf=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")){uri->if(uri!=null)try{val bitmap=card?:error("No card");val doc=PdfDocument();try{val page=doc.startPage(PdfDocument.PageInfo.Builder(243,153,1).create());page.canvas.drawBitmap(bitmap,null,android.graphics.Rect(0,0,243,153),null);doc.finishPage(page);ctx.contentResolver.openOutputStream(uri)?.use{doc.writeTo(it)}?:error("No output");saved=uri;status="PDF saved"}finally{doc.close()}}catch(e:Exception){status="Export failed"}}
 LaunchedEffect(teacher){selected=null;photo=null;rows=emptyList();busy=true;status="";try{rows=if(demo)listOf(JSONObject().put("name","Sample ${if(teacher) "Teacher" else "Student"}").put("code","DEMO-T").put("student_code","DEMO-S").put("class_name","VIII").put("subject","Mathematics").put("batch","A")) else withContext(Dispatchers.IO){val fields=if(teacher) "name,code,subject,batch" else "name,student_code,class_name,batch";val a=JSONArray(api("/rest/v1/${if(teacher) "teachers" else "admissions"}?select=$fields&active=eq.true&order=name.asc",null));(0 until a.length()).map{a.getJSONObject(it)}}}catch(e:CancellationException){throw e}catch(e:Exception){status="Unable to load records"}finally{busy=false}}
 ModuleBanner("ID Card Management","Student and teacher identification • PDF / PNG",if(teacher) TeacherAccent else StudentAccent);Row{FilterChip(!teacher,{teacher=false},{Text("Students")});Spacer(Modifier.width(8.dp));FilterChip(teacher,{teacher=true},{Text("Teachers")})}
 OutlinedTextField(query,{query=it},label={Text("Search Name, ID or Batch")},modifier=Modifier.fillMaxWidth(),shape=androidx.compose.foundation.shape.RoundedCornerShape(androidx.compose.ui.unit.Dp(12f)));if(busy)LinearProgressIndicator()
 val matching=remember(rows,query,teacher){rows.filter{studentRecordMatches(it,query,listOf("name","batch","class_name","subject",if(teacher) "code" else "student_code"))}}
 LaunchedEffect(query,teacher){page=0}
 val lastPage=(matching.size-1).coerceAtLeast(0)/20
 val currentPage=page.coerceIn(0,lastPage)
 Text("${matching.size} Matching Records",style=MaterialTheme.typography.labelLarge)
 if(matching.isEmpty()&&!busy) Text("No Matching Records")
 matching.drop(currentPage*20).take(20).forEach{r->TextButton(onClick={selected=r;photo=null}){Text(r.optString("name")+" • "+r.optString("batch")+" • "+shortDisplayId(r.optString(if(teacher) "code" else "student_code")))}}
 if(lastPage>0) Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){TextButton(enabled=currentPage>0,onClick={page=currentPage-1}){Text("Previous")};Text("${currentPage+1} / ${lastPage+1}",Modifier.padding(top=12.dp));TextButton(enabled=currentPage<lastPage,onClick={page=currentPage+1}){Text("Next")}}
 selected?.let{Text("Selected: ${it.optString("name")}",style=MaterialTheme.typography.titleMedium)}
 if(card!=null){ModuleSection("ID Card Preview");OutlinedCard(Modifier.fillMaxWidth()){Image(card.asImageBitmap(),"ID Card Preview",Modifier.fillMaxWidth().padding(6.dp))};Row{TextButton(onClick={picker.launch("image/*")}){Text("Choose Photo")};TextButton(onClick={photo=null}){Text("Remove Photo")}};Row{Button(onClick={png.launch("innova-id.png")}){Text("PNG")};Spacer(Modifier.width(8.dp));Button(onClick={pdf.launch("innova-id.pdf")}){Text("PDF")}}};saved?.let{uri->TextButton(onClick={try{val intent=android.content.Intent(android.content.Intent.ACTION_SEND).apply{type="application/pdf";putExtra(android.content.Intent.EXTRA_STREAM,uri);clipData=android.content.ClipData.newRawUri("Academy ID",uri);addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)};ctx.startActivity(android.content.Intent.createChooser(intent,"Share ID Card"))}catch(e:Exception){status="Share failed"}}){Text("Share Saved PDF")}};if(status.isNotBlank())Text(status)
}
