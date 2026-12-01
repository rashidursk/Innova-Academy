package com.mrvisiontech.innovaacademy
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*
import org.json.*
import java.time.LocalDate

@Composable fun ExamPanel(role:String,demo:Boolean,api:(String,String?)->String){
 val scope=rememberCoroutineScope(); val staff=role in listOf("admin","teacher")
 var busy by remember{mutableStateOf(false)}; var msg by remember{mutableStateOf("")}
 var rows by remember{mutableStateOf(emptyList<JSONObject>())}; var opts by remember{mutableStateOf(JSONObject())}
 var batch by remember{mutableStateOf("")}; var subject by remember{mutableStateOf("")}; var title by remember{mutableStateOf("")}; var day by remember{mutableStateOf(LocalDate.now().toString())}; var full by remember{mutableStateOf("100")}; var pass by remember{mutableStateOf("40")}
 fun items(a:JSONArray?)=if(a==null) emptyList() else (0 until a.length()).map{a.getJSONObject(it)}
 suspend fun call(n:String,d:JSONObject=JSONObject())=withContext(Dispatchers.IO){api("/rest/v1/rpc/$n",d.toString())}
 suspend fun refresh(){rows=items(JSONArray(call("exam_list")));if(role=="admin")opts=JSONObject(call("classroom_options"))}
 fun task(f:suspend ()->Unit){busy=true;msg="";scope.launch{try{f()}catch(e:Exception){msg="Operation failed. Check permissions, connection and roster."}finally{busy=false}}}
 LaunchedEffect(Unit){if(!demo)task{refresh()}else rows=listOf(JSONObject("""{"id":"demo","title":"Monthly Test","batch":"Class VIII","subject":"Mathematics","exam_day":"2026-12-01","full_marks":100,"pass_marks":40,"published":true,"roster":[{"id":"sample","name":"Sample Student","marks":84}]}"""))}
 Text(if(staff) "Exams & marks" else "Results",style=MaterialTheme.typography.headlineSmall)
 if(demo)Text("Sample result only • no cloud writes")
 if(role=="admin"&&!demo){
 ExamChoice("Batch",items(opts.optJSONArray("batches")),batch){batch=it};ExamChoice("Subject",items(opts.optJSONArray("subjects")),subject){subject=it}
 OutlinedTextField(title,{title=it},label={Text("Exam title")},modifier=Modifier.fillMaxWidth())
 OutlinedTextField(day,{day=it},label={Text("Exam date (YYYY-MM-DD)")})
 OutlinedTextField(full,{full=it},label={Text("Full marks")});OutlinedTextField(pass,{pass=it},label={Text("Pass marks")})
 val f=full.toIntOrNull()?:0;val p=pass.toIntOrNull()?:-1
 Button(enabled=!busy&&batch.isNotBlank()&&subject.isNotBlank()&&title.isNotBlank()&&f in 1..10000&&p in 0..f&&runCatching{LocalDate.parse(day)}.isSuccess,onClick={task{call("exam_create",JSONObject().put("p_batch",batch).put("p_subject",subject).put("p_title",title.trim()).put("p_day",day).put("p_full",f).put("p_pass",p));title="";refresh()}}){Text("Create exam")}
 }
 TextButton(enabled=!busy&&!demo,onClick={task{refresh()}}){Text("Refresh")}
 rows.forEach{r->key(r.getString("id")){Card(Modifier.fillMaxWidth()){Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
 val published=r.optBoolean("published");val max=r.getInt("full_marks");val minimum=r.getInt("pass_marks")
 Text(r.optString("title"),style=MaterialTheme.typography.titleLarge);Text("${r.optString("batch")} • ${r.optString("subject")}");Text("${r.optString("exam_day")} • Full: $max • Pass: $minimum");Text(if(published) "Published" else "Draft")
 items(r.optJSONArray("roster")).forEach{s->key(s.getString("id")){
 val mark=if(s.isNull("marks"))null else s.getInt("marks");Text(s.optString("name"));if(mark!=null){val pct=100.0*mark/max;val grade=when{mark<minimum->"F";pct>=90->"A+";pct>=80->"A";pct>=60->"B";else->"C"};Text("$mark / $max • ${if(mark>=minimum) "Pass" else "Fail"} • Grade $grade") }else Text("Not entered")
 if(staff&&!published&&!demo){var value by remember{mutableStateOf(mark?.toString()?:"")};OutlinedTextField(value,{value=it},label={Text("Marks")});Button(enabled=!busy&&(value.toIntOrNull()?:-1) in 0..max,onClick={task{call("exam_mark",JSONObject().put("p_exam",r.getString("id")).put("p_student",s.getString("id")).put("p_marks",value.toInt()));refresh()}}){Text("Save marks")}}
 }}
 if(role=="admin"&&!published&&!demo){var confirm by remember{mutableStateOf(false)};Button(enabled=!busy,onClick={confirm=true}){Text("Publish results")};if(confirm)AlertDialog(onDismissRequest={confirm=false},title={Text("Publish permanently?")},text={Text("All active roster marks must be entered. Published marks cannot be edited.")},confirmButton={TextButton(onClick={confirm=false;task{call("exam_publish",JSONObject().put("p_exam",r.getString("id")));refresh()}}){Text("Publish")}},dismissButton={TextButton(onClick={confirm=false}){Text("Cancel")}})}
 }}}}
 if(busy)LinearProgressIndicator(Modifier.fillMaxWidth());if(msg.isNotBlank())Text(msg)
}
@Composable private fun ExamChoice(label:String,items:List<JSONObject>,selected:String,choose:(String)->Unit){var open by remember{mutableStateOf(false)};Box{OutlinedButton(onClick={open=true}){Text("$label: ${items.firstOrNull{it.optString("id")==selected}?.optString("name")?:"Select"}")};DropdownMenu(open,{open=false}){items.forEach{item->DropdownMenuItem(text={Text(item.optString("name"))},onClick={choose(item.getString("id"));open=false})}}}}
