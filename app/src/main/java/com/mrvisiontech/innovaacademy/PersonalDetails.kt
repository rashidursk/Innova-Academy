package com.mrvisiontech.innovaacademy

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*
import org.json.JSONObject
import java.time.LocalDate

@Composable
fun PersonalDetails(kind:String,id:String,demo:Boolean,api:(String,String?)->String, record:JSONObject){
 val accent=if(kind=="student") StudentAccent else TeacherAccent
 val fields=remember(kind){listOf("dob" to "Date of Birth (YYYY-MM-DD)","gender" to "Gender","email" to "Personal Email","emergency_contact" to "Emergency Contact","present_address" to "Present Address","permanent_address" to "Permanent Address") + if(kind=="student") listOf("father_name" to "Father's Name","mother_name" to "Mother's Name","school_name" to "School Name","roll_number" to "Roll Number","academic_session" to "Academic Session") else listOf("qualification" to "Qualification","experience" to "Teaching Experience","specialization" to "Specialization","joining_date" to "Joining Date (YYYY-MM-DD)")}
 var opened by remember(kind,id,LocalProfileStorage.current?.token){mutableStateOf(false)}
 var missingOnly by remember(kind,id,LocalProfileStorage.current?.token){mutableStateOf(false)}
 var editing by remember(kind,id,LocalProfileStorage.current?.token){mutableStateOf(false)}
 var busy by remember(kind,id,LocalProfileStorage.current?.token){mutableStateOf(false)}
 var error by remember(kind,id,LocalProfileStorage.current?.token){mutableStateOf("")}
 var data by remember(kind,id,LocalProfileStorage.current?.token){mutableStateOf<JSONObject?>(null)}
 val draft=remember(kind,id,LocalProfileStorage.current?.token){mutableStateMapOf<String,String>()}
 val scope=rememberCoroutineScope()
 suspend fun requestDetails(payload:JSONObject?=null):JSONObject=withContext(Dispatchers.IO){
  val body=JSONObject().put("p_kind",kind).put("p_id",id)
  if(payload!=null) body.put("p_data",payload)
  JSONObject(api("/rest/v1/rpc/admin_personal_details",body.toString()))
 }
 fun load(){busy=true;error="";scope.launch{try{data=if(demo) JSONObject() else requestDetails()}catch(e:CancellationException){throw e}catch(e:Exception){error="Unable to load details. Check migration and connection."}finally{busy=false}}}
 OutlinedCard(Modifier.fillMaxWidth()){
  Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
   ModuleBanner(if(kind=="student") "Student Profile" else "Teacher Profile",record.optString("name").ifBlank{"Personal Information"},accent)
   Text("Private • Administrator access only",style=MaterialTheme.typography.bodySmall)
   TextButton(enabled=!busy,onClick={opened=!opened;if(opened) load() else {data=null;draft.clear();editing=false;error=""}}){Text(if(opened) "Hide Personal Details" else "View Personal Details")}
   if(opened){
    if(!demo) key(kind,id){ ProfilePhoto(kind,id) }
    if(busy) LinearProgressIndicator(Modifier.fillMaxWidth())
    if(error.isNotBlank()) Text(error,color=MaterialTheme.colorScheme.error)
    val current=data
    if(current==null && !busy) TextButton(onClick={load()}){Text("Retry")}
    if(current!=null){
     val visibleFields=fields.filter{!missingOnly || current.isNull(it.first) || current.optString(it.first).isBlank()}.map{it.first}.toSet()
     val filled=fields.count{!current.isNull(it.first)&&current.optString(it.first).isNotBlank()}
     Text("Profile Completion • ${filled*100/fields.size}% ($filled / ${fields.size})",style=MaterialTheme.typography.labelLarge)
     Text("${fields.size-filled} fields not added",style=MaterialTheme.typography.bodySmall)
     Row { Checkbox(checked=missingOnly,onCheckedChange={missingOnly=it}); Text("Show missing information only",modifier=Modifier.padding(top=14.dp)) }
     LinearProgressIndicator(progress={filled.toFloat()/fields.size},modifier=Modifier.fillMaxWidth(),color=accent)
     ProfileInfoSection("Personal Information",accent,fields.take(2),current,visibleFields)
     ProfileInfoSection("Contact & Address",RoutineAccent,fields.drop(2).take(4),current,visibleFields)
     if(kind=="student"){
      ProfileInfoSection("Family Information",GuardianAccent,fields.drop(6).take(2),current,visibleFields)
      ProfileInfoSection("Academic Information",AttendanceAccent,fields.drop(8),current,visibleFields)
     }else ProfileInfoSection("Professional Information",AttendanceAccent,fields.drop(6),current,visibleFields)
     Button(modifier=Modifier.fillMaxWidth(),colors=ButtonDefaults.buttonColors(containerColor=accent,contentColor=Color.White),enabled=!busy && !demo,onClick={draft.clear();fields.forEach{draft[it.first]=if(current.isNull(it.first)) "" else current.optString(it.first)};error="";editing=true}){Text("Add / Edit Personal Details")}
     if(!demo) PersonalProfilePdf(kind,id,record,fields,current,busy)
    }
    if(!demo) key(kind,id){ ProfileDocuments(kind,id) }
   }
  }
 }
 if(editing) AlertDialog(onDismissRequest={if(!busy) editing=false},title={Text("Edit Personal Details")},text={
  Column(Modifier.heightIn(max=420.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)){
   fields.forEach{(key,label)->OutlinedTextField(value=draft[key].orEmpty(),onValueChange={draft[key]=it.take(1000)},label={Text(label)},enabled=!busy,modifier=Modifier.fillMaxWidth())}
   if(error.isNotBlank()) Text(error,color=MaterialTheme.colorScheme.error)
  }
 },confirmButton={TextButton(enabled=!busy,onClick={
  val invalid=fields.any{(key,_)->val value=draft[key].orEmpty().trim();key in listOf("dob","joining_date") && value.isNotEmpty() && runCatching{LocalDate.parse(value)}.isFailure}
  val futureDob=runCatching{LocalDate.parse(draft["dob"].orEmpty().trim()).isAfter(LocalDate.now())}.getOrDefault(false)
  val email=draft["email"].orEmpty().trim()
  if(invalid){error="Enter valid dates in YYYY-MM-DD format."}else if(futureDob){error="Date of birth cannot be in the future."}else if(email.isNotEmpty() && !android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()){error="Enter a valid email address."}else{
   val payload=JSONObject();fields.forEach{payload.put(it.first,draft[it.first].orEmpty().trim())};busy=true;error=""
   scope.launch{try{data=requestDetails(payload);editing=false}catch(e:CancellationException){throw e}catch(e:Exception){error="Save failed. Check connection and migration."}finally{busy=false}}
  }
 }){Text("Save")}},dismissButton={TextButton(enabled=!busy,onClick={editing=false;error=""}){Text("Cancel")}})
}

@Composable private fun ProfileInfoSection(title:String,accent:Color,fields:List<Pair<String,String>>,data:JSONObject,visibleFields:Set<String>){
 val shown=fields.filter{it.first in visibleFields}
 if(shown.isEmpty()) return
 Card(Modifier.fillMaxWidth(),colors=CardDefaults.cardColors(containerColor=androidx.compose.ui.graphics.lerp(MaterialTheme.colorScheme.surface,accent,0.08f))){
  Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
   ModuleTag(title,accent)
   shown.forEachIndexed{index,(key,label)->
    if(index>0) HorizontalDivider(color=MaterialTheme.colorScheme.outlineVariant.copy(alpha=0.5f))
    Column(verticalArrangement=Arrangement.spacedBy(2.dp)){
     Text(label.substringBefore(" ("),style=MaterialTheme.typography.labelMedium,color=MaterialTheme.colorScheme.onSurfaceVariant)
     val value=if(data.isNull(key)) "" else data.optString(key)
     Text(value.ifBlank{"Not added"},style=MaterialTheme.typography.bodyMedium,fontWeight=if(value.isBlank()) FontWeight.Normal else FontWeight.Medium)
    }
   }
  }
 }
}
