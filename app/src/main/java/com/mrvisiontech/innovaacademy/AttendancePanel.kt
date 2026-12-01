package com.mrvisiontech.innovaacademy
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*
import org.json.*
import java.time.LocalDate

@Composable fun AttendancePanel(entry:Boolean,demo:Boolean,close:()->Unit,api:(String,String?)->String){
 val scope=rememberCoroutineScope(); var busy by remember{mutableStateOf(false)};var message by remember{mutableStateOf("")};var day by remember{mutableStateOf(LocalDate.now().toString())};var batch by remember{mutableStateOf("")};var loadedDay by remember{mutableStateOf("")};var loadedBatch by remember{mutableStateOf("")};var batches by remember{mutableStateOf(emptyList<JSONObject>())};var rows by remember{mutableStateOf(emptyList<JSONObject>())};val marks=remember{mutableStateMapOf<String,String>()};val statuses=listOf("Present","Absent","Late","Leave")
 suspend fun rpc(name:String,data:JSONObject=JSONObject()):List<JSONObject> = withContext(Dispatchers.IO){val a=JSONArray(api("/rest/v1/rpc/$name",data.toString()));(0 until a.length()).map{a.getJSONObject(it)}}
 fun task(action:suspend ()->Unit){busy=true;message="";scope.launch{try{action()}catch(e:Exception){message="Operation failed. Check account links, permissions and schema."}finally{busy=false}}}
 LaunchedEffect(Unit){if(!demo)task{if(entry)batches=rpc("attendance_batches") else rows=rpc("attendance_history")}}
 HorizontalDivider();Text(if(entry)"Attendance Entry" else "Attendance History",style=MaterialTheme.typography.headlineSmall)
 if(demo)Text("Demo mode: cloud attendance disabled")
 if(entry){
 batches.forEach{b->Row{RadioButton(batch==b.optString("id"),{batch=b.optString("id");rows=emptyList();marks.clear()},enabled=!busy);Text(b.optString("name"))}}
 OutlinedTextField(day,{day=it;rows=emptyList();marks.clear()},label={Text("Date (YYYY-MM-DD)")},enabled=!busy)
 Button(enabled=!busy&&!demo&&batch.isNotBlank()&&runCatching{LocalDate.parse(day)<=LocalDate.now()}.getOrDefault(false),onClick={task{rows=emptyList();marks.clear();rows=rpc("attendance_roster",JSONObject().put("p_batch",batch).put("p_day",day));loadedDay=day;loadedBatch=batch;rows.forEach{marks[it.getString("id")]=it.optString("status")};if(rows.isEmpty())message="No allocated students"}}){Text("Load Roster")}
 if(rows.isNotEmpty()){
 TextButton(enabled=!busy,onClick={rows.forEach{marks[it.getString("id")]="Present"}}){Text("Mark All Present")}
 rows.forEach{r->val id=r.getString("id");Text(r.optString("name"));statuses.chunked(2).forEach{pair->Row{pair.forEach{s->FilterChip(selected=marks[id]==s,onClick={marks[id]=s},enabled=!busy,label={Text(s)})}}}}
 Button(enabled=!busy&&loadedDay==day&&loadedBatch==batch&&rows.all{marks[it.getString("id")] in statuses},onClick={val data=JSONArray();rows.forEach{data.put(JSONObject().put("id",it.getString("id")).put("status",marks[it.getString("id")]))};task{withContext(Dispatchers.IO){api("/rest/v1/rpc/save_attendance",JSONObject().put("p_batch",batch).put("p_day",day).put("p_rows",data).toString())};message="Attendance saved"}}){Text("Save Attendance")}
 }
 }else{TextButton(enabled=!busy&&!demo,onClick={task{rows=rpc("attendance_history")}}){Text("Refresh")};rows.forEach{r->Text("${r.optString("day")} • ${r.optString("name")} • ${r.optString("batch")} • ${r.optString("status")}")}}
 if(busy)LinearProgressIndicator(Modifier.fillMaxWidth());if(message.isNotBlank())Text(message);OutlinedButton(enabled=!busy,onClick=close){Text("Close")}
}
