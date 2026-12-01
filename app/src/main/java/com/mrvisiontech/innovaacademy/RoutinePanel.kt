package com.mrvisiontech.innovaacademy
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import kotlinx.coroutines.*
import org.json.*
import java.time.LocalTime
import java.time.LocalDate

@Composable fun RoutinePanel(admin:Boolean,demo:Boolean,close:()->Unit,api:(String,String?)->String){
 val scope=rememberCoroutineScope(); var busy by remember{mutableStateOf(false)}; var msg by remember{mutableStateOf("")}; var options by remember{mutableStateOf(JSONObject())}; var rows by remember{mutableStateOf(emptyList<JSONObject>())}; var id by remember{mutableStateOf("")}; var batch by remember{mutableStateOf("")}; var teacher by remember{mutableStateOf("")}; var subject by remember{mutableStateOf("")}; var day by remember{mutableStateOf(1)}; var start by remember{mutableStateOf("09:00")}; var end by remember{mutableStateOf("10:00")}; var cancelled by remember{mutableStateOf(false)}; var today by remember{mutableStateOf(false)}
 val days=listOf("Monday","Tuesday","Wednesday","Thursday","Friday","Saturday","Sunday")
 fun items(a:JSONArray?)=if(a==null) emptyList() else (0 until a.length()).map{a.getJSONObject(it)}
 suspend fun call(name:String,data:JSONObject=JSONObject())=withContext(Dispatchers.IO){api("/rest/v1/rpc/$name",data.toString())}
 suspend fun refresh(){rows=items(JSONArray(call("routine_list")));if(admin)options=JSONObject(call("routine_options"))}
 fun task(action:suspend ()->Unit){busy=true;msg="";scope.launch{try{action()}catch(e:Exception){msg="Operation failed. Check permissions, schema and schedule conflicts."}finally{busy=false}}}
 LaunchedEffect(Unit){if(!demo)task{refresh()} else rows=(1..6).map{d->JSONObject().put("weekday",d).put("starts","09:00").put("ends","10:00").put("batch","Morning").put("subject",if(d%2==0)"English" else "Mathematics").put("teacher","Sample Teacher")}}
 HorizontalDivider();Text("Class routine",style=MaterialTheme.typography.headlineSmall)
 if(demo)Text("Demo mode: sample weekly routine")
 if(admin&&!demo){
 Text(if(id.isEmpty())"New weekly class" else "Edit weekly class")
 RoutineChoice("Batch",items(options.optJSONArray("batches")),batch,!busy){batch=it}
 RoutineChoice("Teacher",items(options.optJSONArray("teachers")),teacher,!busy){teacher=it}
 RoutineChoice("Subject",items(options.optJSONArray("subjects")),subject,!busy){subject=it}
 RoutineChoice("Day",days.mapIndexed{i,d->JSONObject().put("id",(i+1).toString()).put("name",d)},day.toString(),!busy){day=it.toInt()}
 OutlinedTextField(start,{start=it},label={Text("Start (HH:mm)")},enabled=!busy);OutlinedTextField(end,{end=it},label={Text("End (HH:mm)")},enabled=!busy)
 Row{Checkbox(cancelled,{cancelled=it},enabled=!busy);Text("Cancel weekly slot")}
 Button(enabled=!busy&&listOf(batch,teacher,subject).all{it.isNotBlank()}&&runCatching{LocalTime.parse(start)<LocalTime.parse(end)}.getOrDefault(false),onClick={task{call("save_routine",JSONObject().put("p_id",if(id.isEmpty())JSONObject.NULL else id).put("p_batch",batch).put("p_teacher",teacher).put("p_subject",subject).put("p_day",day).put("p_start",start).put("p_end",end).put("p_cancel",cancelled));refresh();id="";cancelled=false;msg="Routine saved"}}){Text("Save routine")}
 TextButton(enabled=!busy,onClick={id="";cancelled=false}){Text("New slot")}
 }
 Row{FilterChip(today,{today=!today},label={Text("Today only")});TextButton(enabled=!busy&&!demo,onClick={task{refresh()}}){Text("Refresh")}}
 rows.filter{!today||it.optInt("weekday")==LocalDate.now().dayOfWeek.value}.forEach{r->Card(Modifier.fillMaxWidth()){Column{Text("${days[r.getInt("weekday")-1]} • ${r.optString("starts")}–${r.optString("ends")}");Text("${r.optString("batch")} • ${r.optString("subject")} • ${r.optString("teacher")}");if(r.optBoolean("cancelled"))Text("Cancelled");if(admin&&!demo)TextButton(enabled=!busy,onClick={id=r.getString("id");batch=r.getString("batch_id");teacher=r.getString("teacher_id");subject=r.getString("subject_id");day=r.getInt("weekday");start=r.getString("starts");end=r.getString("ends");cancelled=r.getBoolean("cancelled")}){Text("Edit / reschedule")}}}}
 if(busy)LinearProgressIndicator(Modifier.fillMaxWidth());if(msg.isNotBlank())Text(msg);OutlinedButton(enabled=!busy,onClick=close){Text("Close")}
}
@Composable private fun RoutineChoice(label:String,items:List<JSONObject>,selected:String,enabled:Boolean,choose:(String)->Unit){var open by remember{mutableStateOf(false)};Box{OutlinedButton(enabled=enabled,onClick={open=true}){Text("$label: ${items.firstOrNull{it.optString("id")==selected}?.optString("name")?:"Select"}")};DropdownMenu(open,{open=false}){items.forEach{item->DropdownMenuItem(text={Text(item.optString("name"))},onClick={choose(item.getString("id"));open=false})}}}}
