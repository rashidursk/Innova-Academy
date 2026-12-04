package com.mrvisiontech.innovaacademy
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*
import org.json.*
import java.time.OffsetDateTime
import android.os.SystemClock

@Composable fun McqPanel(role:String,demo:Boolean,api:(String,String?)->String){
 val scope=rememberCoroutineScope(); val staff=role in listOf("admin","teacher")
 var busy by remember{mutableStateOf(false)};var msg by remember{mutableStateOf("")}
 var rows by remember{mutableStateOf(emptyList<JSONObject>())};var opts by remember{mutableStateOf(JSONObject())}
 var batch by remember{mutableStateOf("")};var subject by remember{mutableStateOf("")};var title by remember{mutableStateOf("")};var starts by remember{mutableStateOf("")};var ends by remember{mutableStateOf("")}
 var penalty by remember{mutableStateOf("0")}
 var search by remember{mutableStateOf("")}; var status by remember{mutableStateOf("All")}; var limit by remember{mutableStateOf(10)}
 var questionIndex by remember{mutableStateOf(0)};var review by remember{mutableStateOf(false)}
 var active by remember{mutableStateOf("")};var questions by remember{mutableStateOf(emptyList<JSONObject>())};var deadline by remember{mutableStateOf(0L)};var seconds by remember{mutableStateOf(0L)}
 fun items(a:JSONArray?)=if(a==null) emptyList() else (0 until a.length()).map{a.getJSONObject(it)}
 suspend fun call(n:String,d:JSONObject=JSONObject())=withContext(Dispatchers.IO){api("/rest/v1/rpc/$n",d.toString())}
 suspend fun refresh(){rows=items(JSONArray(call("mcq_list")));if(staff)opts=JSONObject(call("classroom_options"))}
 fun task(f:suspend ()->Unit){if(busy)return;busy=true;msg="";scope.launch{try{f()}catch(e:CancellationException){throw e}catch(e:Exception){msg="Operation failed. Check schedule, permissions and connection."}finally{busy=false}}}
 fun load(o:JSONObject){questions=items(o.optJSONArray("questions"));deadline=SystemClock.elapsedRealtime()+o.optLong("seconds")*1000;seconds=o.optLong("seconds")}
 LaunchedEffect(Unit){if(!demo)task{refresh()}}
 LaunchedEffect(deadline){if(deadline>0){while(true){seconds=((deadline-SystemClock.elapsedRealtime())/1000).coerceAtLeast(0);if(SystemClock.elapsedRealtime()>=deadline)break;delay(250)};active="";deadline=0;review=false;msg="Time ended. Saved answers are finalized by server."}}
 ModuleBanner("Online MCQ","Online Assessment • Question Bank • Results",McqAccent)
 if(demo){Text("Live account required for online exams.");return}
 if(active.isNotEmpty()){
 ModuleTag("Remaining: ${seconds/60}:${(seconds%60).toString().padStart(2,'0')}",if(seconds<=60) GuardianAccent else McqAccent)
 ModuleMetrics(listOf(Triple("Questions",questions.size.toString(),McqAccent),Triple("Answered",questions.count{it.optInt("choice",-1)>=0}.toString(),AttendanceAccent),Triple("Unanswered",questions.count{it.optInt("choice",-1)<0}.toString(),ExamAccent)))
 Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){OutlinedButton(onClick={review=false},enabled=review){Text("Questions")};OutlinedButton(onClick={review=true},enabled=!review){Text("Review Answers")}}
 if(questions.isNotEmpty()) LinearProgressIndicator(progress=questions.count{it.optInt("choice",-1)>=0}.toFloat()/questions.size,modifier=Modifier.fillMaxWidth())
 if(review){questions.chunked(5).forEachIndexed{row,group->Row(horizontalArrangement=Arrangement.spacedBy(4.dp)){group.forEachIndexed{col,q->val n=row*5+col;OutlinedButton(onClick={questionIndex=n;review=false},colors=ButtonDefaults.outlinedButtonColors(containerColor=if(q.optInt("choice",-1)>=0) AttendanceAccent.copy(alpha=0.16f) else MaterialTheme.colorScheme.surface,contentColor=MaterialTheme.colorScheme.onSurface),modifier=Modifier.weight(1f),contentPadding=PaddingValues(2.dp)){Text("${n+1}${if(q.optInt("choice",-1)>=0) " ✓" else ""}")}}}}}
 else {questions.forEachIndexed{index,q->if(index==questionIndex)key(q.getString("id")){ModuleRecord("Question ${index+1}",q.getString("question"),McqAccent);val a=q.getJSONArray("options");for(i in 0 until a.length()){Row{RadioButton(selected=q.optInt("choice",-1)==i,enabled=!busy&&seconds>0,onClick={task{load(JSONObject(call("mcq_take",JSONObject().put("p_exam",active).put("p_action","answer").put("p_question",q.getString("id")).put("p_choice",i))))}});Text(a.getString(i),Modifier.weight(1f).padding(top=12.dp),style=MaterialTheme.typography.bodyLarge)}}}}
 Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){OutlinedButton(enabled=questionIndex>0&&!busy,onClick={questionIndex--}){Text("Previous")};OutlinedButton(enabled=questionIndex<questions.lastIndex&&!busy,onClick={questionIndex++}){Text("Next")}}}
 var confirm by remember{mutableStateOf(false)};Button(enabled=!busy&&seconds>0,onClick={confirm=true}){Text("Submit Exam")};if(confirm)AlertDialog(onDismissRequest={confirm=false},title={Text("Submit Final Answers?")},text={Text("Answered: ${questions.count{it.optInt("choice",-1)>=0}} / ${questions.size}. Unanswered questions will receive no marks.")},confirmButton={TextButton(onClick={confirm=false;task{call("mcq_take",JSONObject().put("p_exam",active).put("p_action","submit"));active="";deadline=0;review=false;refresh()}}){Text("Submit")}},dismissButton={TextButton(onClick={confirm=false}){Text("Cancel")}})
 }else{
 var createExpanded by remember { mutableStateOf(false) }
 if(staff) OutlinedButton(onClick={createExpanded=!createExpanded},modifier=Modifier.fillMaxWidth()){Text(if(createExpanded) "Hide MCQ Form" else "Create MCQ Exam")}
 if(staff&&createExpanded){McqChoice("Batch",items(opts.optJSONArray("batches")),batch){batch=it};McqChoice("Subject",items(opts.optJSONArray("subjects")),subject){subject=it};OutlinedTextField(title,{title=it},label={Text("Exam Title")},shape=androidx.compose.foundation.shape.RoundedCornerShape(androidx.compose.ui.unit.Dp(12f)));ScheduleDateTime("Start",starts,!busy){starts=it};ScheduleDateTime("End",ends,!busy){ends=it};OutlinedTextField(penalty,{penalty=it},label={Text("Negative Marks per Wrong Answer (0–1)")},shape=androidx.compose.foundation.shape.RoundedCornerShape(androidx.compose.ui.unit.Dp(12f)));Button(enabled=!busy&&(penalty.toDoubleOrNull()?.let{it in 0.0..1.0}==true)&&batch.isNotBlank()&&subject.isNotBlank()&&title.isNotBlank()&&runCatching{OffsetDateTime.parse(starts)<OffsetDateTime.parse(ends)}.getOrDefault(false),onClick={task{call("mcq_create_scored",JSONObject().put("p_batch",batch).put("p_subject",subject).put("p_title",title).put("p_starts",starts).put("p_ends",ends).put("p_penalty",penalty.toDouble()));refresh()}}){Text("Create MCQ Exam")}}
 TextButton(enabled=!busy,onClick={task{refresh()}}){Text("Refresh")}
 if(!staff){
 var selectedStudent by remember{mutableStateOf("")}
 val children=rows.filter{it.optBoolean("published")}.flatMap{items(it.optJSONArray("results"))}.filter{it.optString("student_id").isNotBlank()}.distinctBy{it.optString("student_id")}
 val selected=children.firstOrNull{it.optString("student_id")==selectedStudent}
 if(role=="guardian"&&children.isNotEmpty()){
 McqChoice("Student",listOf(JSONObject().put("id","").put("name","All Students"))+children.map{JSONObject().put("id",it.optString("student_id")).put("name",it.optString("name")+" • "+it.optString("student_id").take(8))},selectedStudent){selectedStudent=it}
 }
 val history=rows.filter{it.optBoolean("published")}.flatMap{exam->
 val total=exam.optInt("questions")
 if(total<=0) emptyList() else items(exam.optJSONArray("results")).filter{selectedStudent.isBlank()||it.optString("student_id")==selectedStudent}.map{result->Triple(exam.optString("subject"),exam.optString("title"),result.optDouble("score",0.0)*100.0/total)}
 }
 if(history.isNotEmpty()){
 Card(Modifier.fillMaxWidth()){Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
 Text("Published MCQ Performance",style=MaterialTheme.typography.titleLarge)
 Text(if(role=="guardian") selected?.optString("name")?:"Summary of all linked students' visible results" else "Your published exam results")
 fun fmt(value:Double)=String.format(java.util.Locale.ROOT,"%.1f%%",value)
 ModuleMetrics(listOf(Triple("Results",history.size.toString(),McqAccent),Triple("Average",fmt(history.map{it.third}.average()),AttendanceAccent)))
 Text("Highest: ${fmt(history.maxOf{it.third})} • Lowest: ${fmt(history.minOf{it.third})}")
 history.groupBy{it.first}.toSortedMap().forEach{(subjectName,records)->
 val average=records.map{it.third}.average()
 Text("$subjectName • ${fmt(average)} (${records.size} results)")
 LinearProgressIndicator(progress=(average/100).toFloat().coerceIn(0f,1f),modifier=Modifier.fillMaxWidth())
 }
 Text("Recent Results",style=MaterialTheme.typography.titleMedium)
 history.take(10).forEach{record->Text("${record.second} • ${fmt(record.third)}")}
 if(role!="guardian"||selected!=null) McqPerformanceExport(history,selected?.optString("name")?:children.singleOrNull()?.optString("name")?:"Student")
 }}
 }
 }
 ModuleMetrics(listOf(Triple("Exams",rows.size.toString(),McqAccent),Triple("Approved",rows.count{it.optBoolean("approved")&&!it.optBoolean("published")}.toString(),ExamAccent),Triple("Published",rows.count{it.optBoolean("published")}.toString(),AttendanceAccent)))
 OutlinedTextField(search,{search=it;limit=10},label={Text("Search Exams")},singleLine=true,modifier=Modifier.fillMaxWidth(),trailingIcon={if(search.isNotBlank())TextButton(onClick={search="";limit=10}){Text("Clear")}},shape=androidx.compose.foundation.shape.RoundedCornerShape(androidx.compose.ui.unit.Dp(12f)))
 McqChoice("Status",listOf("All","Draft","Approved","Published").filter{staff||it!="Draft"}.map{JSONObject().put("id",it).put("name",it)},status){status=it;limit=10}
 val filtered=rows.filter{r->val state=if(r.optBoolean("published")) "Published" else if(r.optBoolean("approved")) "Approved" else "Draft";val hay=listOf(r.optString("title"),r.optString("batch"),r.optString("subject")).joinToString(" ");(status=="All"||status==state)&&search.trim().split(Regex("\\s+")).all{hay.contains(it,ignoreCase=true)}}
 Text("Showing ${minOf(limit,filtered.size)} of ${filtered.size} Exams")
 if(filtered.isEmpty())Text("No Matching Exams")
 filtered.take(limit).forEach{r->key(r.getString("id")){Card(Modifier.fillMaxWidth()){Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
 val id=r.getString("id");val approved=r.optBoolean("approved");val published=r.optBoolean("published")
 ModuleRecord(r.optString("title"),"${r.optString("batch")} • ${r.optString("subject")}",McqAccent);Text("Start: ${displayPaymentDate(r.optString("starts"))}",style=MaterialTheme.typography.bodySmall);Text("End: ${displayPaymentDate(r.optString("ends"))}",style=MaterialTheme.typography.bodySmall);Text("${r.optInt("questions")} Questions");ModuleTag(if(published) "Published" else if(approved) "Approved" else "Draft",if(published||approved) AttendanceAccent else ExamAccent)
 if(staff&&!approved){var q by remember{mutableStateOf("")};val options=remember{mutableStateListOf("","","","")};var correct by remember{mutableStateOf(0)};OutlinedTextField(q,{q=it},label={Text("Question")},shape=androidx.compose.foundation.shape.RoundedCornerShape(androidx.compose.ui.unit.Dp(12f)));for(i in 0..3){Row{RadioButton(correct==i,{correct=i});OutlinedTextField(options[i],{options[i]=it},label={Text("Option ${i+1}")},modifier=Modifier.weight(1f),shape=androidx.compose.foundation.shape.RoundedCornerShape(androidx.compose.ui.unit.Dp(12f)))}};Button(enabled=!busy&&q.isNotBlank()&&options.all{it.isNotBlank()},onClick={task{call("mcq_manage",JSONObject().put("p_exam",id).put("p_action","add").put("p_question",q).put("p_options",JSONArray(options.toList())).put("p_correct",correct));q="";for(i in 0..3)options[i]="";refresh()}}){Text("Add Question")};items(r.optJSONArray("bank")).forEach{b->TextButton(enabled=!busy,onClick={task{call("mcq_manage",JSONObject().put("p_exam",id).put("p_action","reuse").put("p_bank",b.getString("id")));refresh()}}){Text("Reuse: ${b.optString("question")}")}}}
 if(role=="admin"&&!published){Button(enabled=!busy,onClick={task{call("mcq_manage",JSONObject().put("p_exam",id).put("p_action",if(approved)"publish" else "approve"));refresh()}}){Text(if(approved)"Publish After Exam" else "Approve Exam")}}
 if(role=="student"&&approved&&!published){Button(enabled=!busy,onClick={task{val o=JSONObject(call("mcq_take",JSONObject().put("p_exam",id).put("p_action","start")));questionIndex=0;review=false;load(o);active=id}}){Text("Start / Resume")}}
 items(r.optJSONArray("results")).forEach{result->
 val total=r.optInt("questions");val score=result.optDouble("score",0.0);val percent=if(total>0)score*100/total else 0.0
 val grade=when{percent>=90->"A+";percent>=80->"A";percent>=60->"B";percent>=40->"C";else->"D"}
 Text(result.optString("name"),style=MaterialTheme.typography.titleMedium)
 Text("Score: ${String.format(java.util.Locale.ROOT,"%.2f",score)} / $total • ${String.format(java.util.Locale.ROOT,"%.1f",percent)}% • Grade $grade")
 if(result.has("correct")&&result.has("incorrect")){val c=result.optInt("correct");val w=result.optInt("incorrect");Text("Correct: $c • Incorrect: $w • Unanswered: ${(total-c-w).coerceAtLeast(0)}")}
 LinearProgressIndicator(progress=(percent/100).toFloat().coerceIn(0f,1f),modifier=Modifier.fillMaxWidth())
 }
 }}}}
 if(filtered.size>limit) TextButton(onClick={limit+=10}){Text("Show More Exams")}
 }
 if(busy)LinearProgressIndicator(Modifier.fillMaxWidth());if(msg.isNotBlank())Text(msg)
}
@Composable private fun McqChoice(label:String,items:List<JSONObject>,selected:String,choose:(String)->Unit){var open by remember{mutableStateOf(false)};Box{OutlinedButton(onClick={open=true}){Text("$label: ${items.firstOrNull{it.optString("id")==selected}?.optString("name")?:"Select"}")};DropdownMenu(open,{open=false}){items.forEach{item->DropdownMenuItem(text={Text(item.optString("name"))},onClick={choose(item.getString("id"));open=false})}}}}
