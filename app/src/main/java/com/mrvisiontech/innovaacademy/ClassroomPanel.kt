package com.mrvisiontech.innovaacademy
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import kotlinx.coroutines.*
import org.json.*
import java.time.LocalDate

@Composable fun ClassroomPanel(kind:String,role:String,demo:Boolean,close:()->Unit,api:(String,String?)->String){
 val scope=rememberCoroutineScope(); val staff=role in listOf("admin","teacher")
 var busy by remember{mutableStateOf(false)}; var msg by remember{mutableStateOf("")}; var rows by remember{mutableStateOf(emptyList<JSONObject>())}; var options by remember{mutableStateOf(JSONObject())}
 var batch by remember{mutableStateOf("")}; var subject by remember{mutableStateOf("")}; var title by remember{mutableStateOf("")}; var body by remember{mutableStateOf("")}; var deadline by remember{mutableStateOf(LocalDate.now().plusDays(7).toString())}
 fun items(a:JSONArray?)=if(a==null) emptyList() else (0 until a.length()).map{a.getJSONObject(it)}
 suspend fun call(name:String,data:JSONObject=JSONObject())=withContext(Dispatchers.IO){api("/rest/v1/rpc/$name",data.toString())}
 suspend fun refresh(){rows=items(JSONArray(call("classroom_list",JSONObject().put("p_kind",kind))));if(staff)options=JSONObject(call("classroom_options"))}
 fun task(action:suspend ()->Unit){busy=true;msg="";scope.launch{try{action()}catch(e:Exception){msg="Operation failed. Check connection, permissions and deadline."}finally{busy=false}}}
 LaunchedEffect(Unit){if(!demo)task{refresh()}}
 HorizontalDivider();Text(kind,style=MaterialTheme.typography.headlineSmall)
 if(demo)Text("Demo mode: cloud classroom disabled")
 if(staff&&!demo){
 ClassroomChoice("Batch",items(options.optJSONArray("batches")),batch,!busy){batch=it}
 ClassroomChoice("Subject",items(options.optJSONArray("subjects")),subject,!busy){subject=it}
 OutlinedTextField(title,{title=it},label={Text("Title")},modifier=Modifier.fillMaxWidth())
 OutlinedTextField(body,{body=it},label={Text("Instructions / Notes")},modifier=Modifier.fillMaxWidth())
 if(kind=="Homework")OutlinedTextField(deadline,{deadline=it},label={Text("Deadline (YYYY-MM-DD)")})
 Button(enabled=!busy&&batch.isNotBlank()&&subject.isNotBlank()&&title.isNotBlank()&&body.isNotBlank()&&(kind!="Homework"||runCatching{LocalDate.parse(deadline)}.isSuccess),onClick={task{call("classroom_create",JSONObject().put("p_batch",batch).put("p_subject",subject).put("p_kind",kind).put("p_title",title.trim()).put("p_body",body.trim()).put("p_deadline",if(kind=="Homework")deadline else JSONObject.NULL));title="";body="";refresh();msg="Published"}}){Text("Publish")}
 }
 TextButton(enabled=!busy&&!demo,onClick={task{refresh()}}){Text("Refresh")}
 rows.forEach{r->key(r.getString("id")){Card(Modifier.fillMaxWidth()){Column{Text(r.optString("title"),style=MaterialTheme.typography.titleMedium);Text("${r.optString("batch")} • ${r.optString("subject")}");Text(r.optString("body"));if(kind=="Homework"){
 Text("Due: ${r.optString("deadline")}")
 items(r.optJSONArray("submissions")).forEach{s->key(s.getString("student_id")){
 val submitted=!s.isNull("answer");Text("${s.optString("name")}: ${if(submitted) "Submitted" else "Pending"}");if(submitted)Text(s.optString("answer"));if(!s.isNull("feedback"))Text("Feedback: ${s.optString("feedback")}")
 if(role=="student"){var answer by remember{mutableStateOf(if(submitted)s.optString("answer") else "")};OutlinedTextField(answer,{answer=it},label={Text("Your answer")});Button(enabled=!busy&&answer.isNotBlank(),onClick={task{call("classroom_submit",JSONObject().put("p_post",r.getString("id")).put("p_answer",answer.trim()));refresh();msg="Submitted"}}){Text("Submit answer")}}
 if(staff&&submitted){var feedback by remember{mutableStateOf(if(s.isNull("feedback"))"" else s.optString("feedback"))};OutlinedTextField(feedback,{feedback=it},label={Text("Feedback")});Button(enabled=!busy&&feedback.isNotBlank(),onClick={task{call("classroom_review",JSONObject().put("p_post",r.getString("id")).put("p_student",s.getString("student_id")).put("p_feedback",feedback));refresh();msg="Feedback saved"}}){Text("Save feedback")}}
 }}
 }}}}}
 if(busy)LinearProgressIndicator(Modifier.fillMaxWidth());if(msg.isNotBlank())Text(msg);OutlinedButton(enabled=!busy,onClick=close){Text("Close")}
}
@Composable private fun ClassroomChoice(label:String,items:List<JSONObject>,selected:String,enabled:Boolean,choose:(String)->Unit){var open by remember{mutableStateOf(false)};Box{OutlinedButton(enabled=enabled,onClick={open=true}){Text("$label: ${items.firstOrNull{it.optString("id")==selected}?.optString("name")?:"Select"}")};DropdownMenu(open,{open=false}){items.forEach{item->DropdownMenuItem(text={Text(item.optString("name"))},onClick={choose(item.getString("id"));open=false})}}}}
