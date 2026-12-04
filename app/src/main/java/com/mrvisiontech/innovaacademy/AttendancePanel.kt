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
 val scope=rememberCoroutineScope()
 var busy by remember{mutableStateOf(false)}; var message by remember{mutableStateOf("")}
 var day by remember{mutableStateOf(LocalDate.now().toString())}; var batch by remember{mutableStateOf("")}
 var loadedDay by remember{mutableStateOf("")}; var loadedBatch by remember{mutableStateOf("")}
 var batches by remember{mutableStateOf(emptyList<JSONObject>())}; var rows by remember{mutableStateOf(emptyList<JSONObject>())}
 val marks=remember{mutableStateMapOf<String,String>()}; val original=remember{mutableStateMapOf<String,String>()}
 val statuses=listOf("Present","Absent","Late","Leave")
 var search by remember{mutableStateOf("")}; var filter by remember{mutableStateOf("All")}; var historyBatch by remember{mutableStateOf("All")}; var historyDay by remember{mutableStateOf("")}
 var fromDay by remember{mutableStateOf("")}; var toDay by remember{mutableStateOf("")}
 var historySort by remember{mutableStateOf("Newest First")}
 var pageLimit by remember { mutableStateOf(25) }
 var confirm by remember{mutableStateOf<(() -> Unit)?>(null)}
 LaunchedEffect(search,filter,historyBatch,historyDay,fromDay,toDay,historySort,loadedDay,loadedBatch,rows){pageLimit=25}
 val dirty=entry && marks.toMap()!=original.toMap()
 fun change(action:()->Unit){if(dirty)confirm=action else action()}
 fun clearRoster(){rows=emptyList();marks.clear();original.clear();loadedDay="";loadedBatch="";search="";filter="All"}
 suspend fun rpc(name:String,data:JSONObject=JSONObject()):List<JSONObject> = withContext(Dispatchers.IO){val a=JSONArray(api("/rest/v1/rpc/$name",data.toString()));(0 until a.length()).map{a.getJSONObject(it)}}
 fun task(action:suspend ()->Unit){if(busy)return;busy=true;message="";scope.launch{try{action()}catch(e:CancellationException){throw e}catch(e:Exception){message="Operation failed. Check connection, account links, permissions and schema."}finally{busy=false}}}
 fun refresh(){task{if(entry)batches=rpc("attendance_batches") else rows=rpc("attendance_history")}}
 LaunchedEffect(Unit){if(!demo)refresh()}
 ModuleBanner(if(entry)"Attendance Entry" else "Attendance History","Daily Records • Student Attendance",AttendanceAccent)
 if(demo)Text("Demo mode: cloud attendance disabled")
 TextButton(enabled=!busy&&!demo,onClick={refresh()}){Text("Refresh ${if(entry) "Batches" else "History"}")}
 if(entry){
 if(batches.isEmpty()&&!busy)Text("No allocated batches")
 ModuleSection("Select Batch & Date")
 ModulePicker("Batch",batches.map{it.optString("id") to it.optString("name")},batch,!busy){id->if(batch!=id)change{batch=id;clearRoster()}}
 ScheduleDate("Attendance Date",day,!busy){value->if(value!=day)change{day=value;clearRoster()}}
 Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){TextButton(enabled=!busy,onClick={change{day=LocalDate.now().toString();clearRoster()}}){Text("Today")};TextButton(enabled=!busy,onClick={change{day=LocalDate.now().minusDays(1).toString();clearRoster()}}){Text("Yesterday")}}
 val validDay=runCatching{LocalDate.parse(day)<=LocalDate.now()}.getOrDefault(false)
 if(!validDay)Text("Enter a valid date, not in the future",color=MaterialTheme.colorScheme.error)
 Button(enabled=!busy&&!demo&&batch.isNotBlank()&&validDay,onClick={change{task{val fetched=rpc("attendance_roster",JSONObject().put("p_batch",batch).put("p_day",day));clearRoster();rows=fetched;loadedDay=day;loadedBatch=batch;rows.forEach{val id=it.getString("id");val status=it.optString("status");marks[id]=status;original[id]=status};if(rows.isEmpty())message="No allocated students"}}}){Text("Load Roster")}
 }
 if(rows.isNotEmpty()){
 val rangeValid=(fromDay.isBlank()||runCatching{LocalDate.parse(fromDay)}.isSuccess)&&(toDay.isBlank()||runCatching{LocalDate.parse(toDay)}.isSuccess)&&(fromDay.isBlank()||toDay.isBlank()||fromDay<=toDay)
 val matched=rows.filter{r->val status=if(entry)marks[r.getString("id")].orEmpty() else r.optString("status");(filter=="All"||filter==status||(filter=="Unmarked"&&status !in statuses))&&(search.trim().split(Regex("\\s+")).all{term->(r.optString("name")+" "+r.optString("batch")).contains(term,true)})&&(entry||((rangeValid&&(fromDay.isBlank()||r.optString("day")>=fromDay)&&(toDay.isBlank()||r.optString("day")<=toDay))&&(historyBatch=="All"||r.optString("batch")==historyBatch)&&(historyDay.isBlank()||r.optString("day").startsWith(historyDay.trim()))))}
 val visible=if(entry)matched else when(historySort){"Oldest First"->matched.sortedBy{it.optString("day")};"Student Name"->matched.sortedBy{it.optString("name").lowercase()};else->matched.sortedByDescending{it.optString("day")}}
 val summary=if(entry)rows.map{marks[it.getString("id")].orEmpty()} else visible.map{it.optString("status")}
 Card(Modifier.fillMaxWidth()){Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(4.dp)){
 Text(if(entry)"Roster Summary" else "Filtered History Summary",style=MaterialTheme.typography.titleMedium)
 Text("Total: ${summary.size}")
 ModuleMetrics(listOf(Triple("Present",summary.count{it=="Present"}.toString(),AttendanceAccent),Triple("Absent",summary.count{it=="Absent"}.toString(),GuardianAccent),Triple("Late",summary.count{it=="Late"}.toString(),FeeAccent),Triple("Leave",summary.count{it=="Leave"}.toString(),StudentAccent)))
 if(entry){Text("Unmarked: ${summary.count{it !in statuses}}");LinearProgressIndicator(progress={summary.count{it in statuses}.toFloat()/summary.size.coerceAtLeast(1)},modifier=Modifier.fillMaxWidth())}
 }}
 OutlinedTextField(search,{search=it},label={Text("Search Student")},singleLine=true,modifier=Modifier.fillMaxWidth(),enabled=!busy,shape=androidx.compose.foundation.shape.RoundedCornerShape(androidx.compose.ui.unit.Dp(12f)))
 (listOf("All")+statuses+if(entry)listOf("Unmarked") else emptyList()).chunked(3).forEach{pair->Row(horizontalArrangement=Arrangement.spacedBy(4.dp)){pair.forEach{s->FilterChip(selected=filter==s,onClick={filter=s},enabled=!busy,label={Text(s)})}}}
 if(!entry){
 OutlinedTextField(fromDay,{fromDay=it},label={Text("From Date (YYYY-MM-DD)")},singleLine=true,modifier=Modifier.fillMaxWidth(),shape=androidx.compose.foundation.shape.RoundedCornerShape(androidx.compose.ui.unit.Dp(12f)))
 OutlinedTextField(toDay,{toDay=it},label={Text("To Date (YYYY-MM-DD)")},singleLine=true,modifier=Modifier.fillMaxWidth(),shape=androidx.compose.foundation.shape.RoundedCornerShape(androidx.compose.ui.unit.Dp(12f)))
 if(!rangeValid)Text("Invalid Date Range",color=MaterialTheme.colorScheme.error)
 OutlinedTextField(historyDay,{historyDay=it},label={Text("Date / Month (YYYY-MM-DD / YYYY-MM)")},singleLine=true,modifier=Modifier.fillMaxWidth(),enabled=!busy,shape=androidx.compose.foundation.shape.RoundedCornerShape(androidx.compose.ui.unit.Dp(12f)))
 Row(horizontalArrangement=Arrangement.spacedBy(4.dp)){TextButton(onClick={historyDay=LocalDate.now().toString()}){Text("Today")};TextButton(onClick={historyDay=LocalDate.now().minusDays(1).toString()}){Text("Yesterday")};TextButton(onClick={historyDay=LocalDate.now().toString().take(7)}){Text("This Month")}}
 ModulePicker("Batch",(listOf("All")+rows.map{it.optString("batch")}.distinct().sorted()).map{it to it},historyBatch,!busy){historyBatch=it}
 ModulePicker("Sort By",listOf("Newest First","Oldest First","Student Name").map{it to it},historySort,!busy){historySort=it}
 Text("Latest ${rows.size} available records (server limit: 1,000)")
 }
 TextButton(enabled=!busy,onClick={search="";filter="All";historyDay="";historyBatch="All";historySort="Newest First";fromDay="";toDay=""}){Text("Reset Filters")}
 if(entry){
 TextButton(enabled=!busy,onClick={rows.forEach{val id=it.getString("id");if(marks[id] !in statuses)marks[id]="Present"}}){Text("Mark Unmarked Present")}
 TextButton(enabled=!busy,onClick={confirm={rows.forEach{marks[it.getString("id")]="Present"}}}){Text("Mark All Present")}
 TextButton(enabled=!busy,onClick={confirm={rows.forEach{marks[it.getString("id")]="Absent"}}}){Text("Mark All Absent")}
 Text("Bulk actions apply to the entire loaded roster, including hidden students.",style=MaterialTheme.typography.bodySmall)
 if(dirty)Text("Unsaved Changes",color=MaterialTheme.colorScheme.primary)
 }
 if(!entry){
 AttendanceAnalytics(visible)
 AttendanceMonthCalendar(visible)
 AttendanceReportTools(visible,busy||demo)
 }
 Text("Showing ${minOf(pageLimit,visible.size)} of ${visible.size} matching records (${rows.size} loaded)")
 if(visible.isEmpty())Text("No matching records")
 visible.take(pageLimit).forEach{r->Card(Modifier.fillMaxWidth()){Column(Modifier.padding(10.dp)){
 ModuleRecord(r.optString("name"),if(entry) "Attendance Status" else r.optString("batch"),AttendanceAccent)
 if(entry){val id=r.getString("id");statuses.chunked(2).forEach{pair->Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){pair.forEach{s->FilterChip(selected=marks[id]==s,onClick={marks[id]=s},enabled=!busy,label={Text(s)},colors=FilterChipDefaults.filterChipColors(selectedContainerColor=when(s){"Present"->AttendanceAccent;"Absent"->GuardianAccent;"Late"->FeeAccent;else->StudentAccent},selectedLabelColor=androidx.compose.ui.graphics.Color.White))}}}}else {Text(r.optString("day"),style=MaterialTheme.typography.bodySmall);val s=r.optString("status");ModuleTag(s,when(s){"Present"->AttendanceAccent;"Absent"->GuardianAccent;"Late"->FeeAccent;else->StudentAccent})}
 }}}
 if(visible.size>pageLimit)TextButton(onClick={pageLimit+=25}){Text("Show 25 More")}
 if(entry)Button(enabled=!busy&&dirty&&loadedDay==day&&loadedBatch==batch&&rows.all{marks[it.getString("id")] in statuses},onClick={val data=JSONArray();rows.forEach{data.put(JSONObject().put("id",it.getString("id")).put("status",marks[it.getString("id")]))};task{withContext(Dispatchers.IO){api("/rest/v1/rpc/save_attendance",JSONObject().put("p_batch",batch).put("p_day",day).put("p_rows",data).toString())};original.clear();original.putAll(marks);message="Attendance saved"}}){Text("Save Attendance")}
 }else if(!entry&&!busy&&!demo)Text("No attendance records available")
 if(busy)LinearProgressIndicator(Modifier.fillMaxWidth());if(message.isNotBlank())Text(message)
 OutlinedButton(enabled=!busy,onClick={change(close)}){Text("Close")}
 confirm?.let{action->AlertDialog(onDismissRequest={confirm=null},title={Text("Confirm Change")},text={Text("This action may replace unsaved attendance marks. Continue?")},confirmButton={TextButton(onClick={confirm=null;action()}){Text("Continue")}},dismissButton={TextButton(onClick={confirm=null}){Text("Cancel")}})}
}
