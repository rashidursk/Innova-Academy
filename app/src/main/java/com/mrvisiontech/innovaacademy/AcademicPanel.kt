package com.mrvisiontech.innovaacademy
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*
import org.json.*
import java.util.UUID

@Composable
fun AcademicPanel(kind:String,demo:Boolean,close:()->Unit,api:(String,String?)->String){
 val table=when(kind){"Classes"->"academic_classes";"Subjects"->"academic_subjects";else->"academic_batches"}
 val fields=if(kind=="Batches") listOf("name","session","timing","capacity","monthly_fee") else listOf("name")
 val values=remember { mutableStateListOf(*Array(fields.size){""}) }
 var rows by remember { mutableStateOf(emptyList<JSONObject>()) };var classes by remember { mutableStateOf(emptyList<JSONObject>()) }
 var classId by remember { mutableStateOf("") };var editing by remember { mutableStateOf("") };var form by remember { mutableStateOf(false) };var active by remember { mutableStateOf(true) };var busy by remember { mutableStateOf(false) };var status by remember { mutableStateOf("") };var query by remember { mutableStateOf("") }
 var statusFilter by remember { mutableStateOf("All") }
 var classFilter by remember { mutableStateOf("") }
 var sessionFilter by remember { mutableStateOf("All") }
 var sort by remember { mutableStateOf("Name A–Z") }
 var promotion by remember { mutableStateOf(false) }
 var discard by remember { mutableStateOf(false) }
 val scope=rememberCoroutineScope()
 fun className(id:String)=classes.firstOrNull{it.optString("id")==id}?.optString("name").orEmpty()
 val visible=rows.filter{r->
  (listOf("name","code","session","timing").any{r.optString(it).contains(query.trim(),true)} || className(r.optString("class_id")).contains(query.trim(),true)) &&
  (statusFilter=="All" || r.optBoolean("active")== (statusFilter=="Active")) &&
  (kind!="Batches" || ((classFilter.isBlank() || r.optString("class_id")==classFilter) && (sessionFilter=="All" || r.optString("session")==sessionFilter)))
 }.let{list->when(sort){"Name Z–A"->list.sortedByDescending{it.optString("name").lowercase()};"Capacity"->list.sortedByDescending{it.optInt("capacity")};"Monthly Fee"->list.sortedByDescending{it.optDouble("monthly_fee",0.0)};else->list.sortedBy{it.optString("name").lowercase()}}}
 if(discard) AlertDialog(onDismissRequest={discard=false},title={Text("Discard Changes?")},text={Text("Unsaved changes will be lost.")},confirmButton={TextButton(onClick={discard=false;form=false}){Text("Discard")}},dismissButton={TextButton(onClick={discard=false}){Text("Keep Editing")}})
 suspend fun fetch(t:String)=withContext(Dispatchers.IO){val a=JSONArray(api("/rest/v1/$t?select=*&order=name.asc",null));(0 until a.length()).map{a.getJSONObject(it)}}
 suspend fun reload(){if(!demo){val loaded=fetch(table);val linked=if(kind=="Batches")fetch("academic_classes") else emptyList();rows=loaded;classes=linked}}
 fun task(action:suspend ()->Unit){if(busy)return;busy=true;status="";scope.launch{try{action()}catch(e:CancellationException){throw e}catch(e:Exception){status="Operation failed. Check database migration and refresh."}finally{busy=false}}}
 LaunchedEffect(Unit){task{reload()}}
 if(promotion){SessionPromotion(rows,api){promotion=false};return}
 ModuleBanner(kind,"Academic Management",when(kind){"Classes"->StudentAccent;"Subjects"->TeacherAccent;else->RoutineAccent})
 if(kind=="Batches" && !demo && !form) OutlinedButton(enabled=!busy,onClick={promotion=true}){Text("Session Promotion")}
 if(demo) Text("Demo only • temporary records; class linking requires cloud")
 if(form){
 if(kind=="Batches" && editing.isBlank()) Text("Create a separate batch for a new academic session. Existing student links and records are not copied.",style=MaterialTheme.typography.bodySmall)
 fields.forEachIndexed{i,f->OutlinedTextField(values[i],{values[i]=it},label={Text(f.replace('_',' ').replaceFirstChar{it.uppercase()})},modifier=Modifier.fillMaxWidth(),enabled=!busy,shape=androidx.compose.foundation.shape.RoundedCornerShape(androidx.compose.ui.unit.Dp(12f)))}
 if(kind=="Batches" && editing.isBlank()) {
 val sessions=rows.map{it.optString("session")}.filter{it.isNotBlank()}.distinct().sortedDescending()
 if(sessions.isNotEmpty()) AcademyChoice("Existing Session",values[1],sessions,!busy){values[1]=it}
 }
 if(kind=="Batches"&&!demo){Text("Select Class");classes.filter{it.optBoolean("active")||it.optString("id")==classId}.forEach{c->Row{RadioButton(classId==c.optString("id"),{classId=c.optString("id")},enabled=!busy);Text(c.optString("name"))}}}
 Row{Checkbox(active,{active=it},enabled=!busy);Text("Active")}
 val valid=values[0].isNotBlank() && (kind!="Batches" || ((demo||classId.isNotBlank()) && (values[3].toIntOrNull()?:0)>0 && values[4].toBigDecimalOrNull()?.let{it.signum()>=0 && it<=java.math.BigDecimal("9999999999.99")}==true && values[1].isNotBlank()))
 Button(enabled=valid&&!busy,onClick={val data=JSONObject();fields.forEachIndexed{i,f->data.put(f,values[i].trim())};data.put("active",active);if(kind=="Batches")data.put("class_id",classId);val id=editing;task{if(demo){data.put("id",id.ifBlank{UUID.randomUUID().toString()});rows=rows.filter{it.optString("id")!=id}+data}else{withContext(Dispatchers.IO){api("/rest/v1/rpc/save_academic",JSONObject().put("p_kind",table).put("p_id",if(id.isBlank())JSONObject.NULL else id).put("p_data",data).toString())};reload()};form=false;status="Saved"}}){Text("Save")}
 TextButton(enabled=!busy,onClick={discard=true}){Text("Cancel")}
 }else{
 ElevatedCard(Modifier.fillMaxWidth()){Column(Modifier.padding(12.dp)){
 Text("Loaded ${kind}: ${rows.size}",style=MaterialTheme.typography.titleMedium)
 Text("Active: ${rows.count{it.optBoolean("active")}} • Inactive: ${rows.count{!it.optBoolean("active")}}")
 if(kind=="Batches") {
 Text("Academic Sessions: ${rows.map{it.optString("session")}.filter{it.isNotBlank()}.distinct().size}")
 Text("Selected Session: $sessionFilter")
 Text("Matching Batches: ${visible.size} • Active: ${visible.count{it.optBoolean("active")}}")
 }
 if(kind=="Batches")Text("Total Listed Capacity: ${rows.filter{it.optBoolean("active")}.sumOf{it.optInt("capacity").toLong()}}")
 }}
 OutlinedTextField(query,{query=it},label={Text("Search $kind")},modifier=Modifier.fillMaxWidth(),singleLine=true,shape=androidx.compose.foundation.shape.RoundedCornerShape(androidx.compose.ui.unit.Dp(12f)))
 AcademyChoice("Status",statusFilter,listOf("All","Active","Inactive"),!busy){statusFilter=it}
 if(kind=="Batches"){
  if(!demo)Box(Modifier.fillMaxWidth()){
   var expanded by remember{mutableStateOf(false)}
   OutlinedButton(onClick={expanded=true},enabled=!busy,modifier=Modifier.fillMaxWidth()){Text("Class: ${if(classFilter.isBlank()) "All" else className(classFilter).ifBlank{"Unknown"}}")}
   DropdownMenu(expanded,{expanded=false}){DropdownMenuItem(text={Text("All")},onClick={classFilter="";expanded=false});classes.forEach{c->DropdownMenuItem(text={Text(c.optString("name"))},onClick={classFilter=c.optString("id");expanded=false})}}
  }
  AcademyChoice("Session",sessionFilter,listOf("All")+rows.map{it.optString("session")}.filter{it.isNotBlank()&&it!="All"}.distinct().sorted(),!busy){sessionFilter=it}
 }
 AcademyChoice("Sort",sort,if(kind=="Batches")listOf("Name A–Z","Name Z–A","Capacity","Monthly Fee") else listOf("Name A–Z","Name Z–A"),!busy){sort=it}
 TextButton(enabled=!busy,onClick={query="";statusFilter="All";classFilter="";sessionFilter="All";sort="Name A–Z"}){Text("Reset Filters")}
 Text("Showing ${visible.size} of ${rows.size}")
 if(visible.isEmpty()&&!busy)Text("No Matching Records")
 Row{Button(enabled=!busy,onClick={editing="";classId="";values.indices.forEach{values[it]=""};active=true;form=true}){Text("Add")};TextButton(enabled=!busy,onClick={task{reload()}}){Text("Refresh")}}
 visible.forEach{r->ElevatedCard(Modifier.fillMaxWidth()){Column(Modifier.padding(12.dp)){ModuleIdentity(r.optString("name"),"",RoutineAccent,r.optBoolean("active"));if(kind=="Batches"){Text("Class: ${className(r.optString("class_id")).ifBlank{if(demo)"Demo" else "Unknown"}}") ;Text(r.optString("code"));Text("${r.optString("session")} • ${r.optString("timing")}");Text("Capacity: ${r.optString("capacity")} • Fee: ${r.optString("monthly_fee")}")};TextButton(enabled=!busy,onClick={editing=r.getString("id");classId=r.optString("class_id");fields.forEachIndexed{i,f->values[i]=r.optString(f)};active=r.optBoolean("active");form=true}){Text("Edit")}
 if(kind=="Batches") TextButton(enabled=!busy,onClick={
 editing="";classId=r.optString("class_id");fields.forEachIndexed{i,f->values[i]=if(f=="session") "" else r.optString(f)};active=true;form=true
 }){Text("Copy to New Session")}
 }}}
 }
 if(busy)LinearProgressIndicator(Modifier.fillMaxWidth());if(status.isNotBlank())Text(status);OutlinedButton(enabled=!busy,onClick={if(form)discard=true else close()}){Text("Close")}
}
