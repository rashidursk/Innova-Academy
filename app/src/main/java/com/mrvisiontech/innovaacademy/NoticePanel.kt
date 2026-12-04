package com.mrvisiontech.innovaacademy

import android.content.Intent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.*
import org.json.*
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable fun NoticePanel(role:String,demo:Boolean,api:(String,String?)->String){
 val scope=rememberCoroutineScope()
 val context=LocalContext.current
 val currentApi by rememberUpdatedState(api)
 val staff=role in listOf("admin","teacher")
 var rows by remember(role,demo){mutableStateOf(emptyList<JSONObject>())}
 var batches by remember(role,demo){mutableStateOf(emptyList<JSONObject>())}
 var busy by remember{mutableStateOf(false)}
 var msg by remember{mutableStateOf("")}
 var stale by remember{mutableStateOf(false)}
 var loaded by remember{mutableStateOf(false)}
 var batchesLoaded by remember(role,demo){mutableStateOf(false)}
 var batch by remember{mutableStateOf("")}
 var title by remember{mutableStateOf("")}
 var body by remember{mutableStateOf("")}
 var urgent by remember{mutableStateOf(false)}
 var menu by remember{mutableStateOf(false)}
 var filter by remember{mutableStateOf("All")}
 var search by remember{mutableStateOf("")}
 var composing by remember{mutableStateOf(false)}
 var confirmPublish by remember{mutableStateOf(false)}
 var archiveId by remember{mutableStateOf<String?>(null)}
 val owner=LocalLifecycleOwner.current
 var foreground by remember(owner){mutableStateOf(owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))}
 DisposableEffect(owner){
  val observer=LifecycleEventObserver{_,_->foreground=owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)}
  owner.lifecycle.addObserver(observer)
  onDispose{owner.lifecycle.removeObserver(observer)}
 }
 fun items(a:JSONArray)=(0 until a.length()).map{a.getJSONObject(it)}
 suspend fun call(name:String,data:JSONObject=JSONObject()):String{
  val request=currentApi
  return withContext(Dispatchers.IO){request("/rest/v1/rpc/$name",data.toString())}
 }
 suspend fun refresh(loadBatches:Boolean=false){
  try{rows=items(JSONArray(call("notice_list")));loaded=true;stale=false
   if(staff&&loadBatches){batches=items(JSONArray(call("attendance_batches")));batchesLoaded=true}
  }catch(e:CancellationException){throw e}catch(e:Exception){stale=true;throw e}
 }
 fun task(action:suspend ()->Unit){
  if(busy)return
  busy=true;msg=""
  scope.launch{try{action()}catch(e:CancellationException){throw e}catch(e:Exception){msg="Operation failed. Refresh before retrying any changes."}finally{busy=false}}
 }
 LaunchedEffect(role,demo,foreground){
  if(!demo&&foreground){
   var failures=0
   while(isActive){
    if(!busy){
     busy=true
     try{refresh(!batchesLoaded);failures=0}catch(e:CancellationException){throw e}catch(e:Exception){stale=true;failures=(failures+1).coerceAtMost(3)}finally{busy=false}
    }
    delay(if(failures==0) 90000L else (90000L * (1L shl failures)).coerceAtMost(300000L))
   }
  }
 }
 ModuleBanner("Notice Board","Announcements • Updates",NoticeAccent)
 if(demo){Text("Demo Mode • Sample Notice");Card{Column(Modifier.padding(12.dp)){Text("Monthly Examination",style=MaterialTheme.typography.titleMedium);Text("Please check the examination schedule.")}};return}
 val active=rows.filter{!it.optBoolean("archived")}
 Text("${active.size} Active • ${active.count{!it.optBoolean("is_read")}} Unread • ${active.count{it.optBoolean("urgent")}} Urgent • ${rows.size-active.size} History",style=MaterialTheme.typography.bodyMedium)
 Text("Counts reflect loaded notices",style=MaterialTheme.typography.labelSmall)
 if(staff){
  OutlinedButton(enabled=!busy,onClick={composing=!composing}){Text(if(composing)"Hide Composer" else "Create Notice")}
  if(composing){
   Box{OutlinedButton(enabled=!busy,onClick={menu=true}){Text(batches.firstOrNull{it.optString("id")==batch}?.optString("name")?:if(role=="admin")"All Academy" else "Select Batch")};DropdownMenu(menu,{menu=false}){if(role=="admin")DropdownMenuItem(text={Text("All Academy")},onClick={batch="";menu=false});batches.forEach{b->DropdownMenuItem(text={Text(b.optString("name"))},onClick={batch=b.getString("id");menu=false})}}}
   OutlinedTextField(title,{if(it.length<=200)title=it},label={Text("Notice Title")},modifier=Modifier.fillMaxWidth(),enabled=!busy,supportingText={Text("${title.length}/200")},shape=androidx.compose.foundation.shape.RoundedCornerShape(androidx.compose.ui.unit.Dp(12f)))
   OutlinedTextField(body,{if(it.length<=10000)body=it},label={Text("Message")},modifier=Modifier.fillMaxWidth(),enabled=!busy,minLines=3,supportingText={Text("${body.length}/10000")},shape=androidx.compose.foundation.shape.RoundedCornerShape(androidx.compose.ui.unit.Dp(12f)))
   Row{Checkbox(urgent,{urgent=it},enabled=!busy);Text("Urgent Notice",modifier=Modifier.padding(top=12.dp))}
   Button(enabled=!busy&&title.isNotBlank()&&body.isNotBlank()&&(role=="admin"||batch.isNotBlank()),onClick={confirmPublish=true}){Text("Publish Notice")}
  }
 }
 if(confirmPublish){AlertDialog(onDismissRequest={confirmPublish=false},title={Text("Publish Notice?")},text={Text("Send this ${if(urgent)"urgent " else ""}notice to ${batches.firstOrNull{it.optString("id")==batch}?.optString("name")?:"All Academy"}?")},confirmButton={TextButton(enabled=!busy,onClick={confirmPublish=false;task{call("notice_create",JSONObject().put("p_batch",if(batch.isBlank())JSONObject.NULL else batch).put("p_title",title.trim()).put("p_body",body.trim()).put("p_urgent",urgent));title="";body="";urgent=false;composing=false;refresh();msg="Published"}}){Text("Publish")}},dismissButton={TextButton(onClick={confirmPublish=false}){Text("Cancel")}})}
 archiveId?.let{id->AlertDialog(onDismissRequest={archiveId=null},title={Text("Archive Notice?")},text={Text("This notice will be removed from the active board.")},confirmButton={TextButton(enabled=!busy,onClick={archiveId=null;task{call("notice_archive",JSONObject().put("p_id",id));refresh();msg="Archived"}}){Text("Archive")}},dismissButton={TextButton(onClick={archiveId=null}){Text("Cancel")}})}
 OutlinedTextField(search,{search=it},label={Text("Search Title, Message or Batch")},singleLine=true,modifier=Modifier.fillMaxWidth(),shape=androidx.compose.foundation.shape.RoundedCornerShape(androidx.compose.ui.unit.Dp(12f)))
 Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)){listOf("All","Unread","Urgent","Read","History").forEach{f->FilterChip(selected=filter==f,onClick={filter=f},label={Text(f)})}}
 Row{TextButton(enabled=!busy,onClick={task{refresh(true)}}){Text("Refresh")};TextButton(onClick={filter="All";search=""}){Text("Reset")}}
 if(busy)LinearProgressIndicator(Modifier.fillMaxWidth())
 if(stale) AcademyStatus("Notice Sync Failed","Notices May Be Outdated.",true,if(!busy) {{task{refresh(true)}}} else null)
 if(msg.isNotBlank())Text(msg)
 val visible=rows.filter{r->
  val archived=r.optBoolean("archived")
  (when(filter){"History"->archived;"Unread"->!archived&&!r.optBoolean("is_read");"Urgent"->!archived&&r.optBoolean("urgent");"Read"->!archived&&r.optBoolean("is_read");else->!archived})&&listOf("title","body","batch").any{r.optString(it).contains(search.trim(),ignoreCase=true)}
 }.sortedWith(compareByDescending<JSONObject>{it.optBoolean("urgent")}.thenByDescending{runCatching{OffsetDateTime.parse(it.optString("created_at")).toInstant().toEpochMilli()}.getOrDefault(0L)})
 Text("Showing ${visible.size} ${if(visible.size==1) "Notice" else "Notices"}",style=MaterialTheme.typography.labelMedium)
 if(loaded&&visible.isEmpty()&&!busy&&!stale) AcademyStatus("No Notices Found","Try Another Search or Filter.",false)
 visible.forEach{r->key(r.getString("id")){
  var expanded by remember { mutableStateOf(false) }
  val isUrgent=r.optBoolean("urgent");val read=r.optBoolean("is_read")
  val date=runCatching{OffsetDateTime.parse(r.optString("created_at")).atZoneSameInstant(ZoneId.of("Asia/Kolkata")).format(DateTimeFormatter.ofPattern("dd MMM yyyy, hh:mm a",Locale.ENGLISH))+" IST"}.getOrElse{r.optString("created_at").take(10)}
  Card(Modifier.fillMaxWidth(),colors=CardDefaults.cardColors(containerColor=if(isUrgent)MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceVariant)){
   Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
    ModuleTag(listOfNotNull(if(isUrgent)"Urgent" else null,if(read)"Read" else "Unread",if(r.optBoolean("archived"))"Archived" else null).joinToString(" • "),if(isUrgent) NoticeAccent else if(read) SettingsAccent else StudentAccent)
    Text(r.optString("title"),style=MaterialTheme.typography.titleMedium)
    Text(r.optString("batch")+" • "+date,style=MaterialTheme.typography.bodySmall)
    HorizontalDivider()
    val noticeBody=r.optString("body")
    Text(noticeBody,maxLines=if(expanded) Int.MAX_VALUE else 4,overflow=TextOverflow.Ellipsis)
    Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(2.dp)){
    if(noticeBody.isNotBlank()) TextButton(onClick={expanded=!expanded}){Text(if(expanded)"Show Less" else "Read Full Notice")}
    if(staff && !r.optBoolean("archived")) TextButton(onClick={
     val share=Intent(Intent.ACTION_SEND).apply{type="text/plain";putExtra(Intent.EXTRA_TEXT,"INNOVA ACADEMY\n"+r.optString("title")+"\n"+noticeBody)}
     context.startActivity(Intent.createChooser(share,"Share Notice"))
    }){Text("Share Notice")}
    if(!read)TextButton(enabled=!busy,onClick={task{call("notice_read",JSONObject().put("p_id",r.getString("id")));refresh()}}){Text("Mark as Read")}
    if(r.optBoolean("can_archive")&&!r.optBoolean("archived"))TextButton(enabled=!busy,onClick={archiveId=r.getString("id")}){Text("Archive")}
    }
   }
  }
 }}
}
