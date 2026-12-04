package com.mrvisiontech.innovaacademy

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Close
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.json.JSONObject
import org.json.JSONArray
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.util.UUID

@Composable
fun AdmissionPanel(demo:Boolean, initialForm:Boolean, close:()->Unit, api:(String,String?)->String) {
 val scope=rememberCoroutineScope()
 var records by remember { mutableStateOf(if(demo) listOf(JSONObject().put("id","demo-1").put("name","Sample Student").put("student_code","IA-DEMO-01").put("guardian","Sample Guardian").put("phone","").put("class_name","VIII").put("batch","Morning").put("admission_date",LocalDate.now().toString()).put("monthly_fee","500").put("active",true)) else emptyList()) }
 var form by remember { mutableStateOf(initialForm) }
 var profileId by remember { mutableStateOf("") }
 var editing by remember { mutableStateOf("") }
 var query by remember { mutableStateOf("") }
 var filter by remember { mutableStateOf("All Students") }
 var classFilter by remember { mutableStateOf("All Classes") }
 var batchFilter by remember { mutableStateOf("All Batches") }
 var page by remember { mutableIntStateOf(0) }
 var compact by remember { mutableStateOf(false) }
 var showFilters by remember { mutableStateOf(false) }
 var sort by remember { mutableStateOf("Name A–Z") }
 var confirm by remember { mutableStateOf(false) }
 var status by remember { mutableStateOf("") }
 var busy by remember { mutableStateOf(false) }
 val fields=listOf("name","guardian","phone","class_name","batch","admission_date","monthly_fee")
 val labels=listOf("Student Name","Guardian Name","Phone","Class","Batch","Admission Date (YYYY-MM-DD)","Monthly fee (₹)")
 val values=remember { mutableStateListOf("","","","","",LocalDate.now().toString(),"0") }
 var active by remember { mutableStateOf(true) }
 fun reset(){ editing="";profileId=""; listOf("","","","","",LocalDate.now().toString(),"0").forEachIndexed { i,v->values[i]=v };active=true }
 suspend fun reload(){ if(!demo){ val raw=withContext(Dispatchers.IO){api("/rest/v1/admissions?select=*&order=name.asc",null)}; val a=JSONArray(raw); records=(0 until a.length()).map{a.getJSONObject(it)} } }
 LaunchedEffect(Unit){busy=true;try{reload()}catch(e:Exception){status="Unable to load admissions. Check migration and login."}finally{busy=false}}
 ModuleBanner(if(form) { if(editing.isBlank()) "New Student Admission" else "Edit Student Profile" } else if(profileId.isNotBlank()) "Student Profile" else "Student Directory", "Admissions • Academic Records",StudentAccent)
 if(confirm) AlertDialog(onDismissRequest={confirm=false},title={Text("Discard Changes?")},text={Text("Unsaved admission details will be lost.")},confirmButton={TextButton(onClick={confirm=false;reset();form=false}){Text("Discard")}},dismissButton={TextButton(onClick={confirm=false}){Text("Continue Editing")}})
 if(demo) Text("Demo only • Records disappear when this panel closes")
 if(form){
  fields.forEachIndexed { i,_ -> if(i==0) ModuleSection("Personal Details"); if(i==3) ModuleSection("Academic Details"); if(i==6) ModuleSection("Fee & Status"); if(i==5) AcademyDateField(values[i],!busy){values[i]=it} else if(demo && i in 3..4) AcademyChoice(labels[i],values[i],if(i==3) listOf("VI","VII","VIII","IX","X") else listOf("Morning","Evening"),!busy){values[i]=it} else OutlinedTextField(values[i],{values[i]=it},label={Text(labels[i])},singleLine=true,modifier=Modifier.fillMaxWidth(),enabled=!busy,shape=androidx.compose.foundation.shape.RoundedCornerShape(androidx.compose.ui.unit.Dp(12f))) }
  Row { Checkbox(active,{active=it},enabled=!busy);Text("Active Student") }
  Button(enabled=!busy,onClick={
   val fee=values[6].toBigDecimalOrNull();val date=runCatching{LocalDate.parse(values[5])}.getOrNull()
   if(values[0].isBlank() || fee==null || fee.signum()<0 || fee.stripTrailingZeros().scale()>2 || fee>java.math.BigDecimal("9999999999.99") || date==null){status="Enter a name, valid date and non-negative fee (maximum two decimal places)."}
   else {val data=JSONObject();fields.forEachIndexed{i,k->data.put(k,values[i].trim())};data.put("active",active);val id=editing;busy=true;scope.launch {try{
    if(demo){val old=records.find{it.optString("id")==id};data.put("id",if(id.isBlank()) UUID.randomUUID().toString() else id);data.put("student_code",old?.optString("student_code") ?: ("IA-"+UUID.randomUUID().toString()));records=records.filter{it.optString("id")!=id}+data}
    else {withContext(Dispatchers.IO){if(id.isBlank()) api("/rest/v1/admissions",data.toString()) else api("/rest/v1/rpc/update_admission",JSONObject().put("p_id",id).put("p_data",data).toString())};reload()};reset();form=false;status="Saved"
   }catch(e:Exception){status="Save or refresh failed. Reload directory before retrying."}finally{busy=false}}}
  }){Text("Save Student")}
  TextButton(enabled=!busy,onClick={confirm=true}){Text("Student Directory")}
 }else if(profileId.isNotBlank()){
  val student=records.find{it.optString("id")==profileId}
  if(student==null){Text("Student record unavailable");TextButton(onClick={profileId=""}){Text("Back To Directory")}}
  else StudentProfileCard(student,demo,busy,api,onBack={profileId=""},onEdit={editing=student.getString("id");fields.forEachIndexed{i,k->values[i]=student.optString(k)};active=student.optBoolean("active");form=true})
 }else{
  val visible=remember(records,query,filter,classFilter,batchFilter,sort){records.filter{r->studentRecordMatches(r,query,listOf("name","student_code","guardian","class_name","batch","phone")) && (filter=="All Students" || r.optBoolean("active")== (filter=="Active Students")) && (classFilter=="All Classes" || r.optString("class_name")==classFilter) && (batchFilter=="All Batches" || r.optString("batch")==batchFilter)}.let{items->when(sort){"Newest Admission"->items.sortedByDescending{it.optString("admission_date")};"Oldest Admission"->items.sortedBy{it.optString("admission_date")};"Name Z–A"->items.sortedByDescending{it.optString("name").lowercase()};"Student ID"->items.sortedBy{it.optString("student_code")};else->items.sortedBy{it.optString("name").lowercase()}}}}
  ModuleMetrics(listOf(Triple("Loaded Students",records.size.toString(),StudentAccent),Triple("Active",records.count{it.optBoolean("active")}.toString(),AttendanceAccent),Triple("Inactive",records.count{!it.optBoolean("active")}.toString(),GuardianAccent)))
  OutlinedTextField(query,{query=it},label={Text("Search Name, ID, Class or Phone")},modifier=Modifier.fillMaxWidth(),singleLine=true,leadingIcon={Icon(Icons.Filled.Search,null)},trailingIcon={if(query.isNotEmpty()) IconButton(onClick={query=""}){Icon(Icons.Filled.Close,"Clear Search")}},shape=androidx.compose.foundation.shape.RoundedCornerShape(androidx.compose.ui.unit.Dp(12f)))
  TextButton(onClick={showFilters=!showFilters}){Text(if(showFilters) "Hide Filters" else "Show Filters") }
  Text("$filter • $classFilter • $batchFilter",style=MaterialTheme.typography.bodySmall)
  if(showFilters){
  AcademyChoice("Status",filter,listOf("All Students","Active Students","Inactive Students"),!busy){filter=it}
  AcademyChoice("Class",classFilter,(listOf("All Classes")+records.map{it.optString("class_name")}.filter{it.isNotBlank()}.distinct().sorted()+classFilter).distinct(),!busy){classFilter=it;batchFilter="All Batches"}
  AcademyChoice("Batch",batchFilter,(listOf("All Batches")+records.filter{classFilter=="All Classes" || it.optString("class_name")==classFilter}.map{it.optString("batch")}.filter{it.isNotBlank()}.distinct().sorted()+batchFilter).distinct(),!busy){batchFilter=it}
  AcademyChoice("Sort By",sort,listOf("Name A–Z","Name Z–A","Student ID","Newest Admission","Oldest Admission"),!busy){sort=it}
  }
  Row { TextButton(enabled=!busy,onClick={query="";filter="All Students";classFilter="All Classes";batchFilter="All Batches";sort="Name A–Z"}){Text("Clear Filters")};TextButton(enabled=!busy,onClick={busy=true;status="";scope.launch{try{reload()}catch(e:Exception){status="Unable to refresh admissions."}finally{busy=false}}}){Text("Refresh")} }
  Button(enabled=!busy,onClick={reset();form=true}){Text("New Admission")}
  Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){FilterChip(selected=!compact,onClick={compact=false},label={Text("Cards")});FilterChip(selected=compact,onClick={compact=true},label={Text("Compact List")})}
  Text("Showing ${visible.size} of ${records.size} loaded students")
  if(visible.isEmpty()&&!busy) Text("No Matching Students")
  LaunchedEffect(query,filter,classFilter,batchFilter,sort){page=0}
  val lastPage=((visible.size-1).coerceAtLeast(0))/25
  val currentPage=page.coerceIn(0,lastPage)
  Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
   TextButton(enabled=currentPage>0,onClick={page=currentPage-1}){Text("Previous")}
   Text("Page ${currentPage+1} / ${lastPage+1}",modifier=Modifier.padding(top=12.dp))
   TextButton(enabled=currentPage<lastPage,onClick={page=currentPage+1}){Text("Next")}
  }
  visible.drop(currentPage*25).take(25).forEach{r->
   ElevatedCard(modifier=Modifier.fillMaxWidth()){Column(Modifier.padding(9.dp)){
    ModuleIdentity(r.optString("name"),r.optString("student_code"),StudentAccent,r.optBoolean("active"));if(!compact){Text("Admission Date: ${r.optString("admission_date")}");Text("Guardian: ${r.optString("guardian")} • Phone: ${r.optString("phone")}");Text("Class: ${r.optString("class_name")} • Batch: ${r.optString("batch")}");Text("Fee: ${displayMoney(r.optString("monthly_fee"))}",style=MaterialTheme.typography.bodyMedium)}
    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){TextButton(enabled=!busy,onClick={profileId=r.getString("id")}){Text("View Profile")};TextButton(enabled=!busy,onClick={editing=r.getString("id");fields.forEachIndexed{i,k->values[i]=r.optString(k)};active=r.optBoolean("active");form=true}){Text("Edit")}}
   }}
  }
 }
 if(busy) LinearProgressIndicator(Modifier.fillMaxWidth())
 if(status.isNotBlank()) Text(status)
 OutlinedButton(enabled=!busy,onClick=close){Text("Close Student Module")}
}
