package com.mrvisiontech.innovaacademy
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*
import org.json.*

@Composable fun NoticePanel(role:String,demo:Boolean,api:(String,String?)->String){
 val scope=rememberCoroutineScope(); val staff=role in listOf("admin","teacher")
 var rows by remember{mutableStateOf(emptyList<JSONObject>())}; var batches by remember{mutableStateOf(emptyList<JSONObject>())}
 var busy by remember{mutableStateOf(false)}; var msg by remember{mutableStateOf("")}; var batch by remember{mutableStateOf("")}; var title by remember{mutableStateOf("")}; var body by remember{mutableStateOf("")}; var urgent by remember{mutableStateOf(false)}; var menu by remember{mutableStateOf(false)}; var filter by remember{mutableStateOf("All")}
 fun items(a:JSONArray)=(0 until a.length()).map{a.getJSONObject(it)}
 suspend fun call(name:String,data:JSONObject=JSONObject())=withContext(Dispatchers.IO){api("/rest/v1/rpc/$name",data.toString())}
 suspend fun refresh(){rows=items(JSONArray(call("notice_list")));if(staff)batches=items(JSONArray(call("attendance_batches")))}
 fun task(action:suspend ()->Unit){busy=true;msg="";scope.launch{try{action()}catch(e:CancellationException){throw e}catch(e:Exception){msg="Operation failed. Check connection and permissions."}finally{busy=false}}}
 LaunchedEffect(Unit){if(!demo)task{refresh()}}
 Text("Notice Board",style=MaterialTheme.typography.headlineSmall)
 if(demo){Text("Demo mode • Sample notice");Card{Column(Modifier.padding(12.dp)){Text("Monthly examination",style=MaterialTheme.typography.titleMedium);Text("Please check the examination schedule.")}};return}
 if(staff){
 Box{OutlinedButton(enabled=!busy,onClick={menu=true}){Text(batches.firstOrNull{it.optString("id")==batch}?.optString("name")?:if(role=="admin")"All Academy" else "Select Batch")};DropdownMenu(menu,{menu=false}){if(role=="admin")DropdownMenuItem(text={Text("All Academy")},onClick={batch="";menu=false});batches.forEach{b->DropdownMenuItem(text={Text(b.optString("name"))},onClick={batch=b.getString("id");menu=false})}}}
 OutlinedTextField(title,{title=it},label={Text("Notice Title")},modifier=Modifier.fillMaxWidth());OutlinedTextField(body,{body=it},label={Text("Message")},modifier=Modifier.fillMaxWidth())
 Row{Checkbox(urgent,{urgent=it});Text("Urgent Notice",modifier=Modifier.padding(top=12.dp))}
 Button(enabled=!busy&&title.trim().length in 1..200&&body.trim().length in 1..10000&&(role=="admin"||batch.isNotBlank()),onClick={task{call("notice_create",JSONObject().put("p_batch",if(batch.isBlank())JSONObject.NULL else batch).put("p_title",title).put("p_body",body).put("p_urgent",urgent));title="";body="";urgent=false;refresh();msg="Published"}}){Text("Publish notice")}
 }
 Text("Unread: ${rows.count{!it.optBoolean("is_read")&&!it.optBoolean("archived")}}")
 Row(horizontalArrangement=Arrangement.spacedBy(4.dp)){listOf("All","Unread","History").forEach{f->FilterChip(selected=filter==f,onClick={filter=f},label={Text(f)})}}
 TextButton(enabled=!busy,onClick={task{refresh()}}){Text("Refresh")}
 rows.filter{when(filter){"History"->it.optBoolean("archived");"Unread"->!it.optBoolean("archived")&&!it.optBoolean("is_read");else->!it.optBoolean("archived")}}.forEach{r->key(r.getString("id")){Card(Modifier.fillMaxWidth()){Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){if(r.optBoolean("urgent"))Text("URGENT",color=MaterialTheme.colorScheme.error);Text(r.optString("title"),style=MaterialTheme.typography.titleMedium);Text(r.optString("batch")+" • "+r.optString("created_at").take(10));Text(r.optString("body"));Text(if(r.optBoolean("is_read"))"Read" else "Unread");if(!r.optBoolean("is_read"))TextButton(enabled=!busy,onClick={task{call("notice_read",JSONObject().put("p_id",r.getString("id")));refresh()}}){Text("Mark as Read")};if(r.optBoolean("can_archive")&&!r.optBoolean("archived"))TextButton(enabled=!busy,onClick={task{call("notice_archive",JSONObject().put("p_id",r.getString("id")));refresh()}}){Text("Archive")}}}}}
 if(busy)LinearProgressIndicator(Modifier.fillMaxWidth());if(msg.isNotBlank())Text(msg)
}
