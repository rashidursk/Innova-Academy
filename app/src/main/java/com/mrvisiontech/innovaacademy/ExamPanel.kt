package com.mrvisiontech.innovaacademy
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*
import org.json.*
import java.time.LocalDate
import java.time.ZoneId

@Composable fun ExamPanel(role:String,demo:Boolean,api:(String,String?)->String){
 val scope=rememberCoroutineScope(); val staff=role in listOf("admin","teacher")
 var busy by remember{mutableStateOf(false)}; var msg by remember{mutableStateOf("")}
 var rows by remember{mutableStateOf(emptyList<JSONObject>())}; var opts by remember{mutableStateOf(JSONObject())}
 var batch by remember{mutableStateOf("")}; var subject by remember{mutableStateOf("")}; var title by remember{mutableStateOf("")}; var day by remember{mutableStateOf(LocalDate.now(ZoneId.of("Asia/Kolkata")).toString())}; var full by remember{mutableStateOf("100")}; var pass by remember{mutableStateOf("40")}
 var search by remember{mutableStateOf("")}; var status by remember{mutableStateOf("All")}; var batchFilter by remember{mutableStateOf("")}; var studentSearch by remember{mutableStateOf("")}
 fun items(a:JSONArray?)=if(a==null) emptyList() else (0 until a.length()).map{a.getJSONObject(it)}
 suspend fun call(n:String,d:JSONObject=JSONObject())=withContext(Dispatchers.IO){api("/rest/v1/rpc/$n",d.toString())}
 suspend fun refresh(){rows=items(JSONArray(call("exam_list")));if(role=="admin")opts=JSONObject(call("classroom_options"))}
 fun task(f:suspend ()->Unit){if(busy)return;busy=true;msg="";scope.launch{try{f()}catch(e:CancellationException){throw e}catch(e:Exception){msg="Operation failed. Check permissions, connection and roster."}finally{busy=false}}}
 LaunchedEffect(Unit){if(!demo)task{refresh()}else rows=listOf(JSONObject("""{"id":"demo","title":"Monthly Test","batch":"Class VIII","subject":"Mathematics","exam_day":"2026-12-01","full_marks":100,"pass_marks":40,"published":true,"roster":[{"id":"sample","name":"Sample Student","marks":84}]}"""))}
 ModuleBanner(if(staff) "Exams & Marks" else "Results","Assessment • Marks • Report Cards",ExamAccent)
 if(demo)Text("Sample result only • no cloud writes")
 var createExpanded by remember { mutableStateOf(false) }
 if(role=="admin"&&!demo) OutlinedButton(onClick={createExpanded=!createExpanded},modifier=Modifier.fillMaxWidth()){Text(if(createExpanded) "Hide Examination Form" else "Create Examination")}
 if(role=="admin"&&!demo&&createExpanded){
 ModuleSection("Create Examination","Select the class and assessment details")
 ExamChoice("Batch",items(opts.optJSONArray("batches")),batch){batch=it};ExamChoice("Subject",items(opts.optJSONArray("subjects")),subject){subject=it}
 OutlinedTextField(title,{title=it},label={Text("Exam Title")},modifier=Modifier.fillMaxWidth(),shape=androidx.compose.foundation.shape.RoundedCornerShape(androidx.compose.ui.unit.Dp(12f)))
 ScheduleDate("Exam Date",day,!busy){day=it}
 Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(androidx.compose.ui.unit.Dp(8f))){OutlinedTextField(full,{full=it},modifier=Modifier.weight(1f),label={Text("Full Marks")},keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Number),shape=androidx.compose.foundation.shape.RoundedCornerShape(androidx.compose.ui.unit.Dp(12f)));OutlinedTextField(pass,{pass=it},modifier=Modifier.weight(1f),label={Text("Pass Marks")},keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Number),shape=androidx.compose.foundation.shape.RoundedCornerShape(androidx.compose.ui.unit.Dp(12f)))}
 val f=full.toIntOrNull()?:0;val p=pass.toIntOrNull()?:-1
 Button(enabled=!busy&&batch.isNotBlank()&&subject.isNotBlank()&&title.isNotBlank()&&f in 1..10000&&p in 0..f&&runCatching{LocalDate.parse(day)}.isSuccess,onClick={task{call("exam_create",JSONObject().put("p_batch",batch).put("p_subject",subject).put("p_title",title.trim()).put("p_day",day).put("p_full",f).put("p_pass",p));title="";refresh()}}){Text("Create Exam")}
 }
 TextButton(enabled=!busy&&!demo,onClick={task{refresh()}}){Text("Refresh")}
 val visible=rows.filter{r->(status=="All"||(status=="Published")==r.optBoolean("published"))&&(batchFilter.isEmpty()||r.optString("batch")==batchFilter)&&search.trim().split(Regex("\\s+")).all{term->listOf("title","batch","subject").any{r.optString(it).contains(term,ignoreCase=true)}}}.sortedByDescending{it.optString("exam_day")}
 ModuleSection("Examination Overview")
 ModuleMetrics(listOf(Triple("Total Exams",rows.size.toString(),ExamAccent),Triple("Published",rows.count{it.optBoolean("published")}.toString(),AttendanceAccent)) + if(staff) listOf(Triple("Draft",rows.count{!it.optBoolean("published")}.toString(),TeacherAccent)) else emptyList())
 OutlinedTextField(search,{search=it},label={Text("Search Exam, Batch or Subject")},singleLine=true,modifier=Modifier.fillMaxWidth(),shape=androidx.compose.foundation.shape.RoundedCornerShape(androidx.compose.ui.unit.Dp(12f)))
 if(staff){
 Row(horizontalArrangement=Arrangement.spacedBy(4.dp)){listOf("All","Draft","Published").forEach{v->FilterChip(status==v,{status=v},label={Text(v)})}}
 ExamChoice("Batch Filter",listOf(JSONObject().put("id","").put("name","All Batches"))+rows.map{it.optString("batch")}.distinct().sorted().map{JSONObject().put("id",it).put("name",it)},batchFilter){batchFilter=it}
 OutlinedTextField(studentSearch,{studentSearch=it},label={Text("Search Student Marks")},singleLine=true,modifier=Modifier.fillMaxWidth(),shape=androidx.compose.foundation.shape.RoundedCornerShape(androidx.compose.ui.unit.Dp(12f)))
 }
 TextButton(onClick={search="";status="All";batchFilter="";studentSearch=""}){Text("Reset Filters")}
 if(staff) ExamAnalytics(visible.filter{it.optBoolean("published")})
 Text("Showing ${visible.size} of ${rows.size} Exams")
 if(visible.isEmpty()&&!busy)Text("No Exams Match These Filters")
 visible.forEach{r->key(r.getString("id")){Card(Modifier.fillMaxWidth()){Column(Modifier.padding(10.dp),verticalArrangement=Arrangement.spacedBy(5.dp)){
 val published=r.optBoolean("published");val max=r.getInt("full_marks");val minimum=r.getInt("pass_marks")
 ModuleRecord(r.optString("title"),"${r.optString("batch")} • ${r.optString("subject")}",ExamAccent);Text("${r.optString("exam_day")} • Full: $max • Pass: $minimum");ModuleTag(if(published) "Published" else "Draft",if(published) AttendanceAccent else ExamAccent)
 val roster=items(r.optJSONArray("roster"));val entered=roster.count{!it.isNull("marks")}
 if(staff){Text("Marks Entered: $entered / ${roster.size}");if(roster.isNotEmpty())LinearProgressIndicator(progress={entered.toFloat()/roster.size},modifier=Modifier.fillMaxWidth());if(published)Text("Passed: ${roster.count{!it.isNull("marks")&&it.optInt("marks")>=minimum}} • Failed: ${roster.count{!it.isNull("marks")&&it.optInt("marks")<minimum}}")}
 roster.filter{it.optString("name").contains(studentSearch.trim(),ignoreCase=true)}.forEach{s->key(s.getString("id")){
 val mark=if(s.isNull("marks"))null else s.getInt("marks");Text(s.optString("name"));if(mark!=null){val pct=if(max>0) 100.0*mark/max else 0.0;val grade=when{mark<minimum->"F";pct>=90->"A+";pct>=80->"A";pct>=60->"B";else->"C"};Text("$mark / $max • ${String.format(java.util.Locale.ROOT,"%.1f",pct)}% • ${if(mark>=minimum) "Pass" else "Fail"} • Grade $grade") }else Text("Not entered")
 if(published&&mark!=null)ReportCardExport(rows,s,r.optString("batch"),demo)
 if(staff&&!published&&!demo){var value by remember(mark){mutableStateOf(mark?.toString()?:"")};OutlinedTextField(value,{value=it},label={Text("Marks")},singleLine=true,keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Number),shape=androidx.compose.foundation.shape.RoundedCornerShape(androidx.compose.ui.unit.Dp(12f)));Button(enabled=!busy&&(value.toIntOrNull()?:-1) in 0..max,onClick={task{call("exam_mark",JSONObject().put("p_exam",r.getString("id")).put("p_student",s.getString("id")).put("p_marks",value.toInt()));refresh()}}){Text("Save Marks")}}
 }}
 if(role=="admin"&&!published&&!demo){var confirm by remember{mutableStateOf(false)};Button(enabled=!busy&&roster.isNotEmpty()&&entered==roster.size,onClick={confirm=true}){Text("Publish Results")};if(confirm)AlertDialog(onDismissRequest={confirm=false},title={Text("Publish Permanently?")},text={Text("All active roster marks must be entered. Published marks cannot be edited.")},confirmButton={TextButton(onClick={confirm=false;task{call("exam_publish",JSONObject().put("p_exam",r.getString("id")));refresh()}}){Text("Publish")}},dismissButton={TextButton(onClick={confirm=false}){Text("Cancel")}})}
 }}}}
 if(busy)LinearProgressIndicator(Modifier.fillMaxWidth());if(msg.isNotBlank())Text(msg)
}
@Composable private fun ExamChoice(label:String,items:List<JSONObject>,selected:String,choose:(String)->Unit){var open by remember{mutableStateOf(false)};Box{OutlinedButton(onClick={open=true}){Text("$label: ${items.firstOrNull{it.optString("id")==selected}?.optString("name")?:"Select"}")};DropdownMenu(open,{open=false}){items.forEach{item->DropdownMenuItem(text={Text(item.optString("name"))},onClick={choose(item.getString("id"));open=false})}}}}

@Composable private fun ExamAnalytics(exams:List<JSONObject>){
 var expanded by remember{mutableStateOf(false)}
 OutlinedButton(onClick={expanded=!expanded},modifier=Modifier.fillMaxWidth()){Text(if(expanded) "Hide Result Analytics" else "Show Result Analytics")}
 if(!expanded)return
 val results=remember(exams){exams.mapNotNull{e->
 val full=e.optInt("full_marks");val roster=e.optJSONArray("roster")?:JSONArray()
 val marks=(0 until roster.length()).map{roster.getJSONObject(it)}.filter{!it.isNull("marks")&&it.optInt("marks",-1) in 0..full}
 if(full<=0||marks.isEmpty())null else Triple(e,full,marks)
 }}
 ModuleSection("Published Result Analytics","Based on filtered exams and available marks")
 if(results.isEmpty()){Text("No Published Marks Available");return}
 val total=results.sumOf{it.third.size};val passed=results.sumOf{(e,_,m)->m.count{it.optInt("marks")>=e.optInt("pass_marks")}}
 ModuleMetrics(listOf(Triple("Results",total.toString(),ExamAccent),Triple("Passed",passed.toString(),AttendanceAccent),Triple("Failed",(total-passed).toString(),TeacherAccent)))
 results.groupBy{it.first.optString("subject")}.toSortedMap().forEach{(subject,group)->
 val obtained=group.sumOf{it.third.sumOf{m->m.optInt("marks").toLong()}};val possible=group.sumOf{it.second.toLong()*it.third.size}
 val rate=obtained.toDouble()/possible
 Text("$subject • ${String.format(java.util.Locale.ROOT,"%.1f",rate*100)}%")
 LinearProgressIndicator(progress={rate.toFloat().coerceIn(0f,1f)},modifier=Modifier.fillMaxWidth())
 }
 results.forEach{(e,full,marks)->
 Card(Modifier.fillMaxWidth()){Column(Modifier.padding(10.dp),verticalArrangement=Arrangement.spacedBy(5.dp)){
 Text(e.optString("title"),style=MaterialTheme.typography.titleMedium)
 Text("${e.optString("batch")} • ${e.optString("subject")}")
 val average=marks.map{it.optInt("marks")}.average()
 Text("Highest: ${marks.maxOf{it.optInt("marks")}} / $full • Average: ${String.format(java.util.Locale.ROOT,"%.1f",average)}")
 Text("Below Pass Marks: ${marks.count{it.optInt("marks")<e.optInt("pass_marks")}}")
 Text("Merit List • Top 10 Available Results",style=MaterialTheme.typography.titleSmall)
 val sorted=marks.sortedByDescending{it.optInt("marks")}
 sorted.take(10).forEach{m->val rank=1+sorted.count{it.optInt("marks")>m.optInt("marks")};Text("$rank. ${m.optString("name")} — ${m.optInt("marks")} / $full")}
 }}
 }
}
