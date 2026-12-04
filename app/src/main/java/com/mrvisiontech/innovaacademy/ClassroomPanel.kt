package com.mrvisiontech.innovaacademy
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import java.time.ZoneId
import kotlinx.coroutines.*
import org.json.*
import java.time.LocalDate

@Composable internal fun ClassroomPanel(kind:String,role:String,demo:Boolean,close:()->Unit,cache:DashboardCache?=null,host:String="",token:String="",publicKey:String="",api:(String,String?)->String){
 val dbKind=if(kind=="Study Materials") "Study materials" else kind
 val accent=if(kind=="Homework") Color(0xFF5145B5) else Color(0xFF007C91)
 val scope=rememberCoroutineScope(); val staff=role in listOf("admin","teacher")
 var busy by remember{mutableStateOf(false)}; var msg by remember{mutableStateOf("")}; var rows by remember{mutableStateOf(emptyList<JSONObject>())}; var options by remember{mutableStateOf(JSONObject())}
 var batch by remember{mutableStateOf("")}; var subject by remember{mutableStateOf("")}; var title by remember{mutableStateOf("")}; var body by remember{mutableStateOf("")}; var deadline by remember{mutableStateOf(LocalDate.now(ZoneId.of("Asia/Kolkata")).plusDays(7).toString())}
 var search by remember{mutableStateOf("")}; var filter by remember{mutableStateOf("All")}
 var batchFilter by remember { mutableStateOf("All") }; var subjectFilter by remember { mutableStateOf("All") }; var page by remember { mutableStateOf(0) }; var sort by remember { mutableStateOf("Deadline First") }
 var editing by remember{mutableStateOf<JSONObject?>(null)}; var deleting by remember{mutableStateOf<JSONObject?>(null)}
 var editTitle by remember{mutableStateOf("")}; var editBody by remember{mutableStateOf("")}
 val today=LocalDate.now(ZoneId.of("Asia/Kolkata"))
 fun due(r:JSONObject)=runCatching{LocalDate.parse(r.optString("deadline"))}.getOrNull()
 fun items(a:JSONArray?)=if(a==null) emptyList() else (0 until a.length()).map{a.getJSONObject(it)}
 suspend fun call(name:String,data:JSONObject=JSONObject())=withContext(Dispatchers.IO){api("/rest/v1/rpc/$name",data.toString())}
 var cachedTime by remember { mutableStateOf<Long?>(null) }
 suspend fun refresh(){
  val eligible = !demo && (!staff && kind=="Study Materials")
  try {
   val result = JSONArray(call("classroom_list",JSONObject().put("p_kind",dbKind)))
   rows=items(result); cachedTime=null
   if(eligible) withContext(Dispatchers.IO){cache?.save(host,role,token,JSONObject().put("rows",result),System.currentTimeMillis())}
  } catch(e:java.io.IOException){
   if(e is HttpFailure){if(eligible && e.status in listOf(401,403)){rows=emptyList();cachedTime=null;withContext(Dispatchers.IO){cache?.clear()}};throw e}
   if(!eligible || e !is java.net.UnknownHostException && e !is java.net.ConnectException && e !is java.net.SocketTimeoutException && e !is java.net.NoRouteToHostException) throw e
   val saved=withContext(Dispatchers.IO){cache?.read(host,role,token)} ?: throw e
   rows=items(saved.getJSONObject("metrics").getJSONArray("rows"));cachedTime=saved.getLong("time");return
  }
  if(staff)options=JSONObject(call("classroom_options"))
 }
 fun task(action:suspend ()->Unit){if(busy)return;busy=true;msg="";scope.launch{try{action()}catch(e:CancellationException){throw e}catch(e:HttpFailure){msg=when(e.status){401->"Session expired. Sign in again.";403->"Access denied. Check your batch and subject permissions.";400->"Server rejected the request. Check the selected batch, subject and input.";else->"Server request failed (HTTP ${e.status}). Try again."}}catch(e:Exception){msg=safeRequestMessage(e,"Check connection and input.")}finally{busy=false}}}
 LaunchedEffect(Unit){if(!demo)task{refresh()}}
 ModuleBanner(kind,"${rows.size} Published • Classroom Resources",accent)
 cachedTime?.let { time -> Text("Offline copy • Last synced: ${java.text.DateFormat.getDateTimeInstance().format(java.util.Date(time))}",color=MaterialTheme.colorScheme.tertiary) }
 if(demo)Text("Demo mode: cloud classroom disabled")
 var createExpanded by remember { mutableStateOf(false) }
 if(staff&&!demo){
 OutlinedButton(onClick={createExpanded=!createExpanded},modifier=Modifier.fillMaxWidth()){Text(if(createExpanded) "Hide Creation Form" else "Create New") }
 if(createExpanded) Card(Modifier.fillMaxWidth(),colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.surfaceVariant)){Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){Text("Create New",style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold)
 ClassroomChoice("Batch",items(options.optJSONArray("batches")),batch,!busy){batch=it}
 ClassroomChoice("Subject",items(options.optJSONArray("subjects")),subject,!busy){subject=it}
 OutlinedTextField(title,{title=it},label={Text("Title")},modifier=Modifier.fillMaxWidth(),shape=androidx.compose.foundation.shape.RoundedCornerShape(androidx.compose.ui.unit.Dp(12f)))
 OutlinedTextField(body,{body=it},label={Text("Instructions / Notes")},modifier=Modifier.fillMaxWidth(),shape=androidx.compose.foundation.shape.RoundedCornerShape(androidx.compose.ui.unit.Dp(12f)))
 if(kind=="Homework"){
 ScheduleDate("Deadline",deadline,!busy){deadline=it}
 if(runCatching{LocalDate.parse(deadline)<today}.getOrDefault(true)) Text("Choose Today or a Future Date",color=MaterialTheme.colorScheme.error)
 Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){TextButton(onClick={deadline=today.toString()}){Text("Today")};TextButton(onClick={deadline=today.plusDays(7).toString()}){Text("Next Week")}}
 }
 Button(modifier=Modifier.fillMaxWidth(),colors=ButtonDefaults.buttonColors(containerColor=accent,contentColor=Color.White),enabled=!busy&&batch.isNotBlank()&&subject.isNotBlank()&&title.isNotBlank()&&title.length<=200&&body.isNotBlank()&&body.length<=20000&&(kind!="Homework"||runCatching{LocalDate.parse(deadline)>=today}.getOrDefault(false)),onClick={task{call("classroom_create",JSONObject().put("p_batch",batch).put("p_subject",subject).put("p_kind",dbKind).put("p_title",title.trim()).put("p_body",body.trim()).put("p_deadline",if(kind=="Homework")deadline else JSONObject.NULL));title="";body="";refresh();msg="Published"}}){Text("Publish")}
 }}
 }
 TextButton(enabled=!busy&&!demo,onClick={task{refresh()}}){Text("Refresh")}
 if(!demo){
 if(kind=="Homework"){
 val overdue=rows.count{due(it)?.isBefore(today)==true}
 val allSubmissions=rows.flatMap{items(it.optJSONArray("submissions"))}
 val pending=allSubmissions.count{it.isNull("answer")}
 val submitted=allSubmissions.count{!it.isNull("answer")}
 val reviewed=allSubmissions.count{!it.isNull("answer")&&!it.isNull("feedback")}
 ModuleMetrics(listOf(Triple("Pending",pending.toString(),GuardianAccent),Triple("Submitted",submitted.toString(),McqAccent),Triple("Reviewed",reviewed.toString(),accent)))
 ModuleMetrics(listOf(Triple("Assignments",rows.size.toString(),McqAccent),Triple("Past Deadline",overdue.toString(),GuardianAccent)))
 }
 OutlinedTextField(search,{search=it},label={Text("Search Title, Batch or Subject")},singleLine=true,modifier=Modifier.fillMaxWidth(),shape=androidx.compose.foundation.shape.RoundedCornerShape(androidx.compose.ui.unit.Dp(12f)))
 if(kind=="Homework"){
 AcademyChoice("Batch",batchFilter,listOf("All")+rows.map{it.optString("batch")}.filter{it.isNotBlank()&&it!="All"}.distinct().sorted(),!busy){batchFilter=it}
 AcademyChoice("Subject",subjectFilter,listOf("All")+rows.map{it.optString("subject")}.filter{it.isNotBlank()&&it!="All"}.distinct().sorted(),!busy){subjectFilter=it}
 AcademyChoice("Sort",sort,listOf("Deadline First","Latest Deadline","Title A–Z"),!busy){sort=it}
 TextButton(onClick={search="";filter="All";batchFilter="All";subjectFilter="All";sort="Deadline First";page=0}){Text("Reset Filters")}
 listOf(listOf("All","Upcoming","Past Due"),listOf("Pending","Completed","Reviewed")).forEach{group->Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){group.forEach{f->FilterChip(selected=filter==f,onClick={filter=f},label={Text(f)})}}}
 }
 }
 val visible=rows.filter{r->search.trim().split(Regex("\\s+")).all{word->listOf("title","batch","subject").any{r.optString(it).contains(word,ignoreCase=true)}} && (kind!="Homework" || ((batchFilter=="All"||r.optString("batch")==batchFilter)&&(subjectFilter=="All"||r.optString("subject")==subjectFilter))) && (kind!="Homework" || when(filter){"Upcoming"->due(r)?.let{!it.isBefore(today)}==true;"Past Due"->due(r)?.isBefore(today)==true;"Pending"->items(r.optJSONArray("submissions")).any{it.isNull("answer")};"Completed"->items(r.optJSONArray("submissions")).let{it.isNotEmpty()&&it.all{entry->!entry.isNull("answer")}};"Reviewed"->items(r.optJSONArray("submissions")).any{!it.isNull("answer")&&!it.isNull("feedback")};else->true})}.let{list->if(kind=="Homework")when(sort){"Latest Deadline"->list.sortedByDescending{due(it)?:LocalDate.MIN};"Title A–Z"->list.sortedBy{it.optString("title").lowercase()};else->list.sortedBy{due(it)?:LocalDate.MAX}}else list}
 if(!busy&&!demo&&visible.isEmpty())Card(Modifier.fillMaxWidth()){Column(Modifier.padding(20.dp)){Text("No Matching Records",style=MaterialTheme.typography.titleMedium);Text("Published content will appear here.")}}
 LaunchedEffect(search,filter,batchFilter,subjectFilter,sort){page=0}
 val lastPage=((visible.size-1).coerceAtLeast(0))/10
 val currentPage=page.coerceIn(0,lastPage)
 if(kind=="Homework" && visible.isNotEmpty()){Text("Showing ${currentPage*10+1}–${minOf((currentPage+1)*10,visible.size)} of ${visible.size}");Row{TextButton(enabled=currentPage>0,onClick={page=currentPage-1}){Text("Previous")};TextButton(enabled=currentPage<lastPage,onClick={page=currentPage+1}){Text("Next")}}}
 (if(kind=="Homework")visible.drop(currentPage*10).take(10) else visible).forEach{r->key(r.getString("id")){Card(Modifier.fillMaxWidth()){Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){ModuleRecord(r.optString("title"),"${r.optString("batch")} • ${r.optString("subject")}",accent);Text(r.optString("body"));if(staff && !demo && dbKind=="Study materials") { Row { TextButton(enabled=!busy,onClick={editTitle=r.optString("title");editBody=r.optString("body");editing=r}){Text("Edit Note")};TextButton(enabled=!busy,onClick={deleting=r}){Text("Delete Note",color=MaterialTheme.colorScheme.error)} } };if(kind=="Homework"){
 Text("Due: ${r.optString("deadline")}",color=if(due(r)?.isBefore(today)==true)MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
 if(!demo) HomeworkFiles(r.getString("id"),"assignment",staff,host,publicKey,token,api)
 val submissions=items(r.optJSONArray("submissions")); val completed=submissions.count{!it.isNull("answer")}
 if(submissions.isNotEmpty()){Text("Submitted: $completed / ${submissions.size}");LinearProgressIndicator(progress={completed.toFloat()/submissions.size},modifier=Modifier.fillMaxWidth(),color=accent)}
 items(r.optJSONArray("submissions")).forEach{s->key(s.getString("student_id")){
 if(!demo) HomeworkFiles(r.getString("id"),s.getString("student_id"),role=="student" && due(r)?.let{!it.isBefore(today)}==true,host,publicKey,token,api)
 val submitted=!s.isNull("answer");Text("${s.optString("name")}: ${if(submitted && !s.isNull("feedback")) "Reviewed" else if(submitted) "Submitted" else if(due(r)?.isBefore(today)==true) "Missed Deadline" else "Pending"}");if(submitted){Text(s.optString("answer"));if(!s.isNull("submitted_at"))Text("Submitted: ${displayPaymentDate(s.optString("submitted_at"))}");if(!s.isNull("marks"))Text("Marks: ${s.optInt("marks")} / 100")};if(!s.isNull("feedback"))Text("Feedback: ${s.optString("feedback")}")
 if(role=="student" && due(r)?.let{!it.isBefore(today)}==true){var answer by remember{mutableStateOf(if(submitted)s.optString("answer") else "")};OutlinedTextField(answer,{answer=it},label={Text("Your Answer")},supportingText={Text("${answer.length} / 20000")},isError=answer.length>20000,modifier=Modifier.fillMaxWidth(),shape=androidx.compose.foundation.shape.RoundedCornerShape(androidx.compose.ui.unit.Dp(12f)));if(submitted&&!s.isNull("feedback"))Text("Resubmitting clears previous feedback and marks.",color=MaterialTheme.colorScheme.tertiary);Button(enabled=!busy&&answer.isNotBlank()&&answer.length<=20000,onClick={task{call("classroom_submit",JSONObject().put("p_post",r.getString("id")).put("p_answer",answer.trim()));refresh();msg="Submitted"}}){Text(if(submitted) "Resubmit Answer" else "Submit Answer")}}
 if(staff&&submitted){var marks by remember{mutableStateOf(if(s.isNull("marks")) "" else s.optString("marks"))};OutlinedTextField(marks,{marks=it},label={Text("Marks (0–100)")},keyboardOptions=androidx.compose.foundation.text.KeyboardOptions(keyboardType=androidx.compose.ui.text.input.KeyboardType.Number),singleLine=true,isError=marks.isNotEmpty() && marks.toIntOrNull()?.let{it in 0..100}!=true,modifier=Modifier.fillMaxWidth(),shape=androidx.compose.foundation.shape.RoundedCornerShape(androidx.compose.ui.unit.Dp(12f)));var feedback by remember{mutableStateOf(if(s.isNull("feedback"))"" else s.optString("feedback"))};OutlinedTextField(feedback,{feedback=it},label={Text("Feedback")},supportingText={Text("${feedback.length} / 4000")},isError=feedback.length>4000,modifier=Modifier.fillMaxWidth(),shape=androidx.compose.foundation.shape.RoundedCornerShape(androidx.compose.ui.unit.Dp(12f)));Button(enabled=!busy&&feedback.isNotBlank()&&feedback.length<=4000&&marks.toIntOrNull()?.let{it in 0..100}==true,onClick={task{call("classroom_evaluate",JSONObject().put("p_post",r.getString("id")).put("p_student",s.getString("student_id")).put("p_feedback",feedback).put("p_marks",marks.toInt()));refresh();msg="Feedback saved"}}){Text("Save Evaluation")}}
 }}
 }}}}}
 editing?.let { r -> AlertDialog(onDismissRequest={editing=null},title={Text("Edit Study Material")},text={Column { OutlinedTextField(editTitle,{editTitle=it},label={Text("Title")},shape=androidx.compose.foundation.shape.RoundedCornerShape(androidx.compose.ui.unit.Dp(12f)));OutlinedTextField(editBody,{editBody=it},label={Text("Notes")},shape=androidx.compose.foundation.shape.RoundedCornerShape(androidx.compose.ui.unit.Dp(12f))) }},confirmButton={TextButton(enabled=!busy&&editTitle.isNotBlank()&&editTitle.length<=200&&editBody.isNotBlank()&&editBody.length<=20000,onClick={val t=editTitle.trim();val b=editBody.trim();editing=null;task{call("study_note_edit",JSONObject().put("p_id",r.getString("id")).put("p_title",t).put("p_body",b));refresh();msg="Note updated"}}){Text("Save")}},dismissButton={TextButton(onClick={editing=null}){Text("Cancel")}}) }
 deleting?.let { r -> AlertDialog(onDismissRequest={deleting=null},title={Text("Delete Study Material?")},text={Text("This permanently deletes the note. Notes with linked documents cannot be deleted.")},confirmButton={TextButton(enabled=!busy,onClick={deleting=null;task{try{call("study_note_delete",JSONObject().put("p_id",r.getString("id")));refresh();msg="Note deleted"}catch(e:HttpFailure){if(e.status==409)msg="Cannot delete a note with linked records." else throw e}}}){Text("Delete",color=MaterialTheme.colorScheme.error)}},dismissButton={TextButton(onClick={deleting=null}){Text("Cancel")}}) }
 if(busy)LinearProgressIndicator(Modifier.fillMaxWidth());if(msg.isNotBlank())Card(Modifier.fillMaxWidth(),colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.secondaryContainer)){Text(msg,Modifier.padding(14.dp),color=MaterialTheme.colorScheme.onSecondaryContainer)};OutlinedButton(enabled=!busy,onClick=close){Text("Close")}
}
@Composable private fun ClassroomChoice(label:String,items:List<JSONObject>,selected:String,enabled:Boolean,choose:(String)->Unit){var open by remember{mutableStateOf(false)};Box{OutlinedButton(enabled=enabled,onClick={open=true}){Text("$label: ${items.firstOrNull{it.optString("id")==selected}?.optString("name")?:"Select"}")};DropdownMenu(open,{open=false}){items.forEach{item->DropdownMenuItem(text={Text(item.optString("name"))},onClick={choose(item.getString("id"));open=false})}}}}
