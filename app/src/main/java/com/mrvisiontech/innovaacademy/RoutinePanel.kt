package com.mrvisiontech.innovaacademy
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import kotlinx.coroutines.*
import org.json.*
import java.time.LocalTime
import java.time.LocalDate
import java.time.ZoneId
import androidx.compose.ui.unit.dp

@Composable internal fun RoutinePanel(admin:Boolean,demo:Boolean,close:()->Unit,cache:DashboardCache?=null,host:String="",role:String="",token:String="",api:(String,String?)->String){
 val scope=rememberCoroutineScope(); var busy by remember{mutableStateOf(false)}; var msg by remember{mutableStateOf("")}; var options by remember{mutableStateOf(JSONObject())}; var rows by remember{mutableStateOf(emptyList<JSONObject>())}; var id by remember{mutableStateOf("")}; var batch by remember{mutableStateOf("")}; var teacher by remember{mutableStateOf("")}; var subject by remember{mutableStateOf("")}; var day by remember{mutableStateOf(1)}; var start by remember{mutableStateOf("09:00")}; var end by remember{mutableStateOf("10:00")}; var cancelled by remember{mutableStateOf(false)}; var today by remember{mutableStateOf(false)}
 var search by remember{mutableStateOf("")}; var filterDay by remember{mutableStateOf(0)}; var status by remember{mutableStateOf("All")}; var batchFilter by remember{mutableStateOf("")}
 val days=listOf("Monday","Tuesday","Wednesday","Thursday","Friday","Saturday","Sunday")
 fun items(a:JSONArray?)=if(a==null) emptyList() else (0 until a.length()).map{a.getJSONObject(it)}
 suspend fun call(name:String,data:JSONObject=JSONObject())=withContext(Dispatchers.IO){api("/rest/v1/rpc/$name",data.toString())}
 var cachedTime by remember { mutableStateOf<Long?>(null) }
 suspend fun refresh(){
  val eligible = !demo && (!admin)
  try {
   val result = JSONArray(call("routine_list"))
   rows=items(result); cachedTime=null
   if(eligible) withContext(Dispatchers.IO){cache?.save(host,role,token,JSONObject().put("rows",result),System.currentTimeMillis())}
  } catch(e:java.io.IOException){
   if(e is HttpFailure){if(eligible && e.status in listOf(401,403)){rows=emptyList();cachedTime=null;withContext(Dispatchers.IO){cache?.clear()}};throw e}
   if(!eligible || e !is java.net.UnknownHostException && e !is java.net.ConnectException && e !is java.net.SocketTimeoutException && e !is java.net.NoRouteToHostException) throw e
   val saved=withContext(Dispatchers.IO){cache?.read(host,role,token)} ?: throw e
   rows=items(saved.getJSONObject("metrics").getJSONArray("rows"));cachedTime=saved.getLong("time");return
  }
  if(admin)options=JSONObject(call("routine_options"))
 }
 fun task(action:suspend ()->Unit){if(busy)return;busy=true;msg="";scope.launch{try{action()}catch(e:CancellationException){throw e}catch(e:Exception){msg="Operation failed. Check permissions, schema and schedule conflicts."}finally{busy=false}}}
 LaunchedEffect(Unit){if(!demo)task{refresh()} else rows=(1..6).map{d->JSONObject().put("weekday",d).put("starts","09:00").put("ends","10:00").put("batch","Morning").put("subject",if(d%2==0)"English" else "Mathematics").put("teacher","Sample Teacher")}}
 ModuleBanner("Class Routine","Weekly Schedule • Classes • Teachers",RoutineAccent)
 cachedTime?.let { time -> Text("Offline copy • Last synced: ${java.text.DateFormat.getDateTimeInstance().format(java.util.Date(time))}",color=MaterialTheme.colorScheme.tertiary) }
 if(demo)Text("Demo mode: sample weekly routine")
 if(admin&&!demo){
 ModuleSection(if(id.isEmpty())"New Weekly Class" else "Edit Weekly Class")
 RoutineChoice("Batch",items(options.optJSONArray("batches")),batch,!busy){batch=it}
 RoutineChoice("Teacher",items(options.optJSONArray("teachers")),teacher,!busy){teacher=it}
 RoutineChoice("Subject",items(options.optJSONArray("subjects")),subject,!busy){subject=it}
 RoutineChoice("Day",days.mapIndexed{i,d->JSONObject().put("id",(i+1).toString()).put("name",d)},day.toString(),!busy){day=it.toInt()}
 Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){ScheduleTime("Start",start,!busy,Modifier.weight(1f)){start=it};ScheduleTime("End",end,!busy,Modifier.weight(1f)){end=it}}
 Row{Checkbox(cancelled,{cancelled=it},enabled=!busy);Text("Cancel Weekly Slot")}
 Button(enabled=!busy&&listOf(batch,teacher,subject).all{it.isNotBlank()}&&runCatching{LocalTime.parse(start)<LocalTime.parse(end)}.getOrDefault(false),onClick={task{call("save_routine",JSONObject().put("p_id",if(id.isEmpty())JSONObject.NULL else id).put("p_batch",batch).put("p_teacher",teacher).put("p_subject",subject).put("p_day",day).put("p_start",start).put("p_end",end).put("p_cancel",cancelled));refresh();id="";cancelled=false;msg="Routine saved"}}){Text("Save routine")}
 TextButton(enabled=!busy,onClick={id="";cancelled=false}){Text("New slot")}
 }
 val zone=ZoneId.of("Asia/Kolkata")
 var clock by remember{mutableStateOf(java.time.ZonedDateTime.now(zone))}
 val lifecycleOwner=androidx.lifecycle.compose.LocalLifecycleOwner.current
 var foreground by remember(lifecycleOwner){mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED))}
 DisposableEffect(lifecycleOwner){
  val observer=androidx.lifecycle.LifecycleEventObserver{_,_->foreground=lifecycleOwner.lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)}
  lifecycleOwner.lifecycle.addObserver(observer)
  onDispose{lifecycleOwner.lifecycle.removeObserver(observer)}
 }
 LaunchedEffect(foreground){if(foreground)while(isActive){clock=java.time.ZonedDateTime.now(zone);delay(30_000)}}
 val currentDay=clock.dayOfWeek.value
 val currentTime=clock.toLocalTime()
 fun timing(r:JSONObject):String {
  if(r.optBoolean("cancelled"))return "Cancelled"
  if(r.optInt("weekday")!=currentDay)return "Scheduled"
  val from=runCatching{LocalTime.parse(r.optString("starts"))}.getOrNull()?:return "Scheduled"
  val until=runCatching{LocalTime.parse(r.optString("ends"))}.getOrNull()?:return "Scheduled"
  return when {currentTime<from->"Upcoming";currentTime<until->"In Progress";else->"Time Elapsed"}
 }
 val accents=listOf(RoutineAccent,StudentAccent,TeacherAccent,AttendanceAccent,FeeAccent,McqAccent)
 var teacherFilter by remember{mutableStateOf("")}
 var subjectFilter by remember{mutableStateOf("")}

 val visible=rows.filter{r->(!today||r.optInt("weekday")==currentDay)&&(filterDay==0||r.optInt("weekday")==filterDay)&&(batchFilter.isEmpty()||r.optString("batch")==batchFilter)&&(teacherFilter.isEmpty()||r.optString("teacher")==teacherFilter)&&(subjectFilter.isEmpty()||r.optString("subject")==subjectFilter)&&(status=="All"||(status=="Cancelled")==r.optBoolean("cancelled"))&&listOf("batch","teacher","subject").any{r.optString(it).contains(search.trim(),ignoreCase=true)}}.sortedWith(compareBy<JSONObject>{it.optInt("weekday")}.thenBy{it.optString("starts")})
 ModuleSection("Weekly Overview")
 val nextClass=rows.filter{timing(it)=="Upcoming"}.minByOrNull{it.optString("starts")}
 nextClass?.let{r->OutlinedCard(Modifier.fillMaxWidth()){Column(Modifier.padding(10.dp)){Text("Next Class Today",style=MaterialTheme.typography.labelMedium);Text("${r.optString("starts").take(5)} • ${r.optString("subject")}",style=MaterialTheme.typography.titleMedium);Text(r.optString("batch"))}}}

 ModuleMetrics(listOf(Triple("Scheduled",rows.count{!it.optBoolean("cancelled")}.toString(),RoutineAccent),Triple("Cancelled",rows.count{it.optBoolean("cancelled")}.toString(),GuardianAccent),Triple("Today’s Classes",rows.count{it.optInt("weekday")==currentDay&&!it.optBoolean("cancelled")}.toString(),AttendanceAccent)))
 OutlinedTextField(search,{search=it},modifier=Modifier.fillMaxWidth(),label={Text("Search Batch, Subject or Teacher")},singleLine=true,shape=androidx.compose.foundation.shape.RoundedCornerShape(androidx.compose.ui.unit.Dp(12f)))
 Row{FilterChip(today,{today=!today;if(today)filterDay=0},label={Text("Today Only")});TextButton(enabled=!busy&&!demo,onClick={task{refresh()}}){Text("Refresh")}}
 RoutineChoice("Weekday",listOf(JSONObject().put("id","0").put("name","All Days"))+days.mapIndexed{i,d->JSONObject().put("id",(i+1).toString()).put("name",d)},filterDay.toString(),true){filterDay=it.toInt();today=false}
 RoutineChoice("Batch Filter",listOf(JSONObject().put("id","").put("name","All Batches"))+rows.map{it.optString("batch")}.distinct().sorted().map{JSONObject().put("id",it).put("name",it)},batchFilter,true){batchFilter=it}
 RoutineChoice("Teacher Filter",listOf(JSONObject().put("id","").put("name","All Teachers"))+rows.map{it.optString("teacher")}.filter{it.isNotBlank()}.distinct().sorted().map{JSONObject().put("id",it).put("name",it)},teacherFilter,true){teacherFilter=it}
 RoutineChoice("Subject Filter",listOf(JSONObject().put("id","").put("name","All Subjects"))+rows.map{it.optString("subject")}.filter{it.isNotBlank()}.distinct().sorted().map{JSONObject().put("id",it).put("name",it)},subjectFilter,true){subjectFilter=it}
 RoutineChoice("Status",listOf("All","Scheduled","Cancelled").map{JSONObject().put("id",it).put("name",it)},status,true){status=it}
 TextButton(onClick={search="";filterDay=0;today=false;status="All";batchFilter="";teacherFilter="";subjectFilter=""}){Text("Reset Filters")}
 Text("Showing ${visible.size} of ${rows.size} Weekly Slots")
 FinancialPdfExport("Weekly Routine",listOf("Filtered weekly slots • Asia/Kolkata"),visible.map{r->"${days.getOrElse(r.optInt("weekday")-1){"Unknown Day"}} | ${r.optString("starts").take(5)} – ${r.optString("ends").take(5)} | ${r.optString("subject")} | ${r.optString("batch")} | ${r.optString("teacher")} | ${if(r.optBoolean("cancelled")) "Cancelled" else "Scheduled"}"},busy,financial=false,recordLabel="Routine records")
 if(visible.isEmpty()&&!busy)Text("No Classes Match These Filters")
 visible.groupBy{it.optInt("weekday")}.forEach{(weekday,slots)->
 ModuleTag(days.getOrElse(weekday-1){"Unknown Day"},RoutineAccent)
 slots.forEach{r->Card(Modifier.fillMaxWidth()){Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(2.dp)){ModuleRecord(r.optString("subject"),"${r.optString("starts").take(5)} – ${r.optString("ends").take(5)}",accents[Math.floorMod(r.optString("subject").hashCode(),accents.size)]);Text("Batch: ${r.optString("batch")}");Text("Teacher: ${r.optString("teacher")}");if(r.optBoolean("cancelled"))Text("Cancelled",color=MaterialTheme.colorScheme.error) else Text(timing(r),color=if(timing(r)=="In Progress") MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary);if(admin&&!demo)TextButton(enabled=!busy,onClick={id=r.getString("id");batch=r.getString("batch_id");teacher=r.getString("teacher_id");subject=r.getString("subject_id");day=r.getInt("weekday");start=r.getString("starts");end=r.getString("ends");cancelled=r.getBoolean("cancelled")}){Text("Edit / Reschedule")}}}}
 }

 if(busy)LinearProgressIndicator(Modifier.fillMaxWidth());if(msg.isNotBlank())Text(msg);OutlinedButton(enabled=!busy,onClick=close){Text("Close")}
}
@Composable private fun RoutineChoice(label:String,items:List<JSONObject>,selected:String,enabled:Boolean,choose:(String)->Unit){var open by remember{mutableStateOf(false)};Box{OutlinedButton(enabled=enabled,onClick={open=true}){Text("$label: ${items.firstOrNull{it.optString("id")==selected}?.optString("name")?:"Select"}")};DropdownMenu(open,{open=false}){items.forEach{item->DropdownMenuItem(text={Text(item.optString("name"))},onClick={choose(item.getString("id"));open=false})}}}}
