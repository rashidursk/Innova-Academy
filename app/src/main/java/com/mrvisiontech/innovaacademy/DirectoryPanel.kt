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
import java.util.UUID

@Composable
fun DirectoryPanel(teacher:Boolean,demo:Boolean,close:()->Unit,api:(String,String?)->String){
 val kind=if(teacher) "teachers" else "guardians"
 val fields=if(teacher) listOf("name","phone","subject","batch") else listOf("name","phone","relationship")
 val values=remember { mutableStateListOf(*Array(fields.size){""}) }
 var records by remember { mutableStateOf(emptyList<JSONObject>()) }
 var students by remember { mutableStateOf(emptyList<JSONObject>()) }
 var links by remember { mutableStateOf(emptyList<JSONObject>()) }
 var editing by remember { mutableStateOf("") }; var form by remember { mutableStateOf(false) }; var active by remember { mutableStateOf(true) }
 var query by remember { mutableStateOf("") }; var linking by remember { mutableStateOf("") }; var studentQuery by remember { mutableStateOf("") }
 var showDirectoryFilters by remember { mutableStateOf(false) }
 var teacherStatus by remember { mutableStateOf("All") }
 var teacherSubject by remember { mutableStateOf("All") }
 var teacherBatch by remember { mutableStateOf("All") }
 var guardianRelationship by remember { mutableStateOf("All") }
 var guardianLinkFilter by remember { mutableStateOf("All") }
 var teacherSort by remember { mutableStateOf("Name A-Z") }
 var profile by remember { mutableStateOf<JSONObject?>(null) }
 var overview by remember { mutableStateOf<JSONObject?>(null) }
 var overviewError by remember { mutableStateOf(false) }
 var page by remember { mutableStateOf(0) }
 var childPage by remember { mutableStateOf(0) }
 val childCounts=remember(links){links.groupingBy{it.optString("guardian_id")}.eachCount()}
 val profileId=profile?.optString("id").orEmpty()
 LaunchedEffect(profileId,teacher,demo){
 overview=null;overviewError=false
 if(teacher && !demo && profileId.isNotBlank()){
 try{overview=withContext(Dispatchers.IO){JSONObject(api("/rest/v1/rpc/admin_teacher_overview",JSONObject().put("p_id",profileId).toString()))}}
 catch(e:CancellationException){throw e}
 catch(e:Exception){overviewError=true}
 }
 }
 var discard by remember { mutableStateOf(false) }
 var original by remember { mutableStateOf(emptyList<String>()) }
 var originalActive by remember { mutableStateOf(true) }
 var busy by remember { mutableStateOf(false) }; var status by remember { mutableStateOf("") }
 val scope=rememberCoroutineScope()
 suspend fun fetch(path:String):List<JSONObject> = withContext(Dispatchers.IO){ val a=JSONArray(api(path,null)); (0 until a.length()).map{a.getJSONObject(it)} }
 suspend fun reload(){if(!demo){records=fetch("/rest/v1/$kind?select=*&order=name.asc");if(!teacher){students=fetch("/rest/v1/admissions?select=id,name,student_code&order=name.asc");links=fetch("/rest/v1/guardian_admissions?select=*")}}}
 fun runTask(action:suspend ()->Unit){busy=true;status="";scope.launch{try{action()}catch(e:CancellationException){throw e}catch(e:Exception){status="Operation failed. Check login and database migration; refresh before retrying."}finally{busy=false}}}
 LaunchedEffect(Unit){runTask{reload()}}
 val accent=if(teacher) TeacherAccent else GuardianAccent
 ModuleBanner(if(teacher) "Teacher Directory" else "Guardian Directory",if(teacher) "Staff • Subjects • Batches" else "Family • Contact • Linked Students",accent)
 if(demo) Text("Demo only • No cloud writes; links require cloud admission records")
 if(discard) AlertDialog(onDismissRequest={discard=false},title={Text("Discard Changes?")},text={Text("Unsaved changes will be lost.")},confirmButton={TextButton(onClick={discard=false;form=false}){Text("Discard")}},dismissButton={TextButton(onClick={discard=false}){Text("Keep Editing")}})
 fun cancelForm(){if(values.toList()!=original || active!=originalActive) discard=true else form=false}
 if(form){
 ModuleSection(if(editing.isBlank()) "New Registration" else "Edit Profile")
 fields.forEachIndexed{i,k->OutlinedTextField(values[i],{values[i]=it},label={Text(k.replaceFirstChar{it.uppercase()})},enabled=!busy,keyboardOptions=KeyboardOptions(keyboardType=if(k=="phone") KeyboardType.Phone else KeyboardType.Text),modifier=Modifier.fillMaxWidth(),shape=androidx.compose.foundation.shape.RoundedCornerShape(androidx.compose.ui.unit.Dp(12f)))}
 Row{Checkbox(active,{active=it},enabled=!busy);Text("Active Record")}
 Button(enabled=!busy && values[0].isNotBlank(),onClick={val data=JSONObject();fields.forEachIndexed{i,k->data.put(k,values[i].trim())};data.put("active",active);val id=editing;runTask{
 if(demo){val old=records.find{it.optString("id")==id};data.put("id",if(id.isBlank()) UUID.randomUUID().toString() else id);data.put("code",old?.optString("code") ?: UUID.randomUUID().toString());records=records.filter{it.optString("id")!=id}+data}
 else {withContext(Dispatchers.IO){api("/rest/v1/rpc/save_directory",JSONObject().put("p_kind",kind).put("p_id",if(id.isBlank()) JSONObject.NULL else id).put("p_data",data).toString())};reload()};form=false;status="Saved"
 }}){Text("Save")};TextButton(enabled=!busy,onClick={cancelForm()}){Text("Cancel")}
 }else if(profile!=null){
 val r=profile!!
 ElevatedCard(Modifier.fillMaxWidth()){Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
 ModuleIdentity(r.optString("name"),r.optString("code"),accent,r.optBoolean("active"))
 Text("${if(teacher) "Teacher" else "Guardian"} Code: ${r.optString("code")}")
 Text("Phone: ${r.optString("phone").ifBlank{"Not Provided"}}")
 if(teacher){
 Text("Subject: ${r.optString("subject").ifBlank{"Not Assigned"}}")
 Text("Batch: ${r.optString("batch").ifBlank{"Not Assigned"}}")
 if(!demo){
 ModuleSection("Teaching Overview")
 val o=overview
 if(overviewError) Text("Overview unavailable. Check migration and reopen profile.")
 else if(o==null) LinearProgressIndicator(Modifier.fillMaxWidth())
 else {
 fun names(k:String):String {val a=o.optJSONArray(k) ?: JSONArray();return (0 until a.length()).map{a.optString(it)}.joinToString(", ").ifBlank{"Not Assigned"}}
 ModuleMetrics(listOf(Triple("Students",o.optString("students"),accent),Triple("Weekly Classes",o.optString("weekly_classes"),AttendanceAccent)))
 Text("Assigned Subjects: ${names("subjects")}")
 Text("Assigned Batches: ${names("batches")}")
 Text("Attendance Records Entered: ${o.optString("attendance_records")}")
 Text("Linked Account: ${o.optString("account_status")}")
 }
 }

 }else{
 Text("Relationship: ${r.optString("relationship").ifBlank{"Not Provided"}}")
 val childIds=links.filter{it.optString("guardian_id")==r.optString("id")}.map{it.optString("admission_id")}.toSet()
 ModuleMetrics(listOf(Triple("Loaded Linked Children",childIds.size.toString(),accent)))
 students.filter{it.optString("id") in childIds}.forEach{child->OutlinedCard(Modifier.fillMaxWidth()){Column(Modifier.padding(10.dp)){Text(child.optString("name"),style=MaterialTheme.typography.titleSmall);Text(child.optString("student_code"),style=MaterialTheme.typography.bodySmall)}}}
 if(!demo) TextButton(enabled=!busy,onClick={linking=r.getString("id");studentQuery="";profile=null}){Text("Manage Children")}
 }
 Text(if(r.optBoolean("active")) "Active Record" else "Inactive Record")
 TextButton(enabled=!busy,onClick={editing=r.getString("id");fields.forEachIndexed{i,k->values[i]=r.optString(k)};active=r.optBoolean("active");original=values.toList();originalActive=active;profile=null;form=true}){Text("Edit Profile")}
 }}
 if(teacher) PersonalDetails("teacher",r.getString("id"),demo,api,r)
 TextButton(onClick={profile=null}){Text("Back to Directory")}
 }else if(linking.isNotBlank()){
 Text("Link Admitted Students");Text("Guardian: ${records.find{it.optString("id")==linking}?.optString("name") ?: ""}");Text("Loaded Linked Children: ${links.count{it.optString("guardian_id")==linking}}") ;OutlinedTextField(studentQuery,{studentQuery=it},label={Text("Search Student")},shape=androidx.compose.foundation.shape.RoundedCornerShape(androidx.compose.ui.unit.Dp(12f)))
 val matchingChildren=remember(students,studentQuery){students.filter{student->studentQuery.trim().split(Regex("\\s+")).all{word->listOf("name","student_code").any{student.optString(it).contains(word,true)}}}}
 LaunchedEffect(studentQuery,linking){childPage=0}
 val childPages=maxOf(1,(matchingChildren.size+19)/20)
 val cp=childPage.coerceIn(0,childPages-1)
 Text("${matchingChildren.size} Matching Students")
 if(childPages>1) Row{TextButton(enabled=cp>0,onClick={childPage=cp-1}){Text("Previous")};Text("${cp+1} / $childPages");TextButton(enabled=cp+1<childPages,onClick={childPage=cp+1}){Text("Next")}}
 matchingChildren.drop(cp*20).take(20).forEach{student->val sid=student.getString("id");val linked=links.any{it.optString("guardian_id")==linking&&it.optString("admission_id")==sid};Row{Checkbox(linked,{checked->val gid=linking;runTask{withContext(Dispatchers.IO){api("/rest/v1/rpc/set_guardian_link",JSONObject().put("p_guardian",gid).put("p_student",sid).put("p_link",checked).toString())};reload()}},enabled=!busy);Text("${student.optString("name")} • ${student.optString("student_code")}")}}
 TextButton(enabled=!busy,onClick={linking="";studentQuery=""}){Text("Back to Directory")}
 }else{
 if(teacher){
 ModuleMetrics(listOf(Triple("Loaded Teachers",records.size.toString(),accent),Triple("Active",records.count{it.optBoolean("active")}.toString(),AttendanceAccent),Triple("Inactive",records.count{!it.optBoolean("active")}.toString(),GuardianAccent)))
 TextButton(onClick={showDirectoryFilters=!showDirectoryFilters}){Text(if(showDirectoryFilters) "Hide Filters" else "Show Filters")}
 Text("Status: $teacherStatus • Sort: $teacherSort",style=MaterialTheme.typography.bodySmall)
 if(showDirectoryFilters){
 AcademyChoice("Status",teacherStatus,listOf("All","Active","Inactive"),!busy){teacherStatus=it}
 AcademyChoice("Subject",teacherSubject,listOf("All")+records.map{it.optString("subject")}.filter{it.isNotBlank()&&it!="All"}.distinct().sorted(),!busy){teacherSubject=it}
 AcademyChoice("Batch",teacherBatch,listOf("All")+records.map{it.optString("batch")}.filter{it.isNotBlank()&&it!="All"}.distinct().sorted(),!busy){teacherBatch=it}
 AcademyChoice("Sort",teacherSort,listOf("Name A-Z","Name Z-A"),!busy){teacherSort=it}
 TextButton(onClick={query="";teacherStatus="All";teacherSubject="All";teacherBatch="All";teacherSort="Name A-Z"}){Text("Reset Filters")}
 }
 }
 if(!teacher){
 ModuleMetrics(listOf(Triple("Loaded Guardians",records.size.toString(),accent),Triple("Active",records.count{it.optBoolean("active")}.toString(),AttendanceAccent),Triple("Inactive",records.count{!it.optBoolean("active")}.toString(),FeeAccent)))
 TextButton(onClick={showDirectoryFilters=!showDirectoryFilters}){Text(if(showDirectoryFilters) "Hide Filters" else "Show Filters")}
 Text("Status: $teacherStatus • Sort: $teacherSort",style=MaterialTheme.typography.bodySmall)
 if(showDirectoryFilters){
 AcademyChoice("Status",teacherStatus,listOf("All","Active","Inactive"),!busy){teacherStatus=it}
 AcademyChoice("Relationship",guardianRelationship,listOf("All")+records.map{it.optString("relationship")}.filter{it.isNotBlank()&&it!="All"}.distinct().sorted(),!busy){guardianRelationship=it}
 if(!demo) AcademyChoice("Children",guardianLinkFilter,listOf("All","Linked","Not Linked"),!busy){guardianLinkFilter=it}
 AcademyChoice("Sort",teacherSort,listOf("Name A-Z","Name Z-A"),!busy){teacherSort=it}
 TextButton(onClick={query="";teacherStatus="All";guardianRelationship="All";guardianLinkFilter="All";teacherSort="Name A-Z"}){Text("Reset Filters")}
 }
 }
 OutlinedTextField(query,{query=it},singleLine=true,trailingIcon={if(query.isNotEmpty()) TextButton(onClick={query=""}){Text("Clear")}},label={Text(if(teacher) "Search Name, Code, Phone, Subject or Batch" else "Search Name, Code, Phone or Relationship")},modifier=Modifier.fillMaxWidth(),shape=androidx.compose.foundation.shape.RoundedCornerShape(androidx.compose.ui.unit.Dp(12f)))
 Row{Button(enabled=!busy,onClick={editing="";values.indices.forEach{values[it]=""};active=true;original=values.toList();originalActive=active;form=true}){Text("Register")};TextButton(enabled=!busy,onClick={runTask{reload()}}){Text("Refresh")}}
 val matching=records.filter{r->
 val hasChildren=(childCounts[r.optString("id")] ?: 0)>0
 query.trim().split(Regex("\\s+")).all{word->(fields+"code").any{r.optString(it).contains(word,true)}} &&
 (teacherStatus=="All" || r.optBoolean("active")== (teacherStatus=="Active")) &&
 (if(teacher) (teacherSubject=="All" || r.optString("subject")==teacherSubject) && (teacherBatch=="All" || r.optString("batch")==teacherBatch)
 else (guardianRelationship=="All" || r.optString("relationship")==guardianRelationship) && (guardianLinkFilter=="All" || hasChildren==(guardianLinkFilter=="Linked")))
 }
 val visible=if(teacherSort=="Name Z-A") matching.sortedByDescending{it.optString("name").lowercase()} else matching.sortedBy{it.optString("name").lowercase()}
 Text("Showing ${visible.size} ${if(teacher) "Teachers" else "Guardians"}");if(visible.isEmpty()&&!busy) Text("No matching records.")
 val pageCount=maxOf(1,(visible.size+24)/25)
 LaunchedEffect(query,teacherStatus,teacherSubject,teacherBatch,teacherSort,guardianRelationship,guardianLinkFilter){page=0}
 val currentPage=page.coerceIn(0,pageCount-1)
 if(pageCount>1) Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){TextButton(enabled=currentPage>0,onClick={page=currentPage-1}){Text("Previous")};Text("${currentPage+1} / $pageCount");TextButton(enabled=currentPage+1<pageCount,onClick={page=currentPage+1}){Text("Next")}}
 visible.drop(currentPage*25).take(25).forEach{r->ElevatedCard(modifier=Modifier.fillMaxWidth()){Column(Modifier.padding(9.dp)){ModuleIdentity(r.optString("name"),r.optString("code"),accent,r.optBoolean("active"));Text(r.optString("phone"));if(teacher){Text("Subject: ${r.optString("subject")}");Text("Batch: ${r.optString("batch")}");}else{Text("Relationship: ${r.optString("relationship")}");Text("Loaded Linked Children: ${childCounts[r.optString("id")] ?: 0}")};TextButton(enabled=!busy,onClick={profile=r}){Text("View Profile")};Text(if(r.optBoolean("active")) "Active" else "Inactive");TextButton(enabled=!busy,onClick={editing=r.getString("id");fields.forEachIndexed{i,k->values[i]=r.optString(k)};active=r.optBoolean("active");original=values.toList();originalActive=active;form=true}){Text("Edit Profile")};if(!teacher&&!demo) TextButton(enabled=!busy,onClick={linking=r.getString("id");studentQuery=""}){Text("Manage Children")}}}}
 }
 if(busy) LinearProgressIndicator(Modifier.fillMaxWidth());if(status.isNotBlank()) Text(status);OutlinedButton(enabled=!busy,onClick={if(form) cancelForm() else close()}){Text("Close Directory")}
}
