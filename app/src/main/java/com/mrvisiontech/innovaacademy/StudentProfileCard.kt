package com.mrvisiontech.innovaacademy

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*
import org.json.JSONObject

@Composable
fun StudentProfileCard(student:JSONObject,demo:Boolean,busy:Boolean,api:(String,String?)->String,onBack:()->Unit,onEdit:()->Unit){
 val id=student.getString("id")
 var summary by remember(id){mutableStateOf<JSONObject?>(null)}
 var loading by remember(id){mutableStateOf(false)}
 var failed by remember(id){mutableStateOf(false)}
 var refresh by remember(id){mutableIntStateOf(0)}
 LaunchedEffect(id,demo,refresh){
  loading=true;failed=false;summary=null
  try{summary=if(demo) JSONObject("""{"present":12,"absent":2,"late":1,"leave":0,"account_status":"Demo","net_fee":1500,"paid_fee":1000,"due_fee":500,"exam_count":3,"exam_marks":240,"exam_full":300}""") else withContext(Dispatchers.IO){JSONObject(api("/rest/v1/rpc/admin_student_overview",JSONObject().put("p_id",id).toString()))}}
  catch(e:CancellationException){throw e}catch(e:Exception){failed=true}finally{loading=false}
 }
 fun value(k:String)=if(student.isNull(k)) "Not Set" else student.optString(k).ifBlank{"Not Set"}
 ElevatedCard(Modifier.fillMaxWidth()){Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
  ModuleIdentity(value("name"),value("student_code"),StudentAccent,student.optBoolean("active"))
  HorizontalDivider();ModuleSection("Academic Details")
  ModuleMetrics(listOf(Triple("Class",value("class_name"),StudentAccent),Triple("Batch",value("batch"),TeacherAccent)))
  Text("Admission Date: ${value("admission_date")}",style=MaterialTheme.typography.bodyMedium)
  HorizontalDivider();Text("Guardian & Contact",style=MaterialTheme.typography.titleMedium)
  Text("Guardian: ${value("guardian")}");Text("Phone: ${value("phone")}")
  HorizontalDivider();Text("Monthly Fee: ${studentMoney(value("monthly_fee"))}")
 }}
 OutlinedCard(Modifier.fillMaxWidth()){Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
  Text("Attendance Summary (All Recorded Sessions)",style=MaterialTheme.typography.titleMedium)
  if(loading) LinearProgressIndicator(Modifier.fillMaxWidth())
  else if(failed) Text("Summary unavailable. Check connection and student profile migration.")
  else summary?.let{r->
   val total=listOf("present","absent","late","leave").sumOf{r.optInt(it)}
   Text("Recorded Sessions: $total")
   ModuleMetrics(listOf(Triple("Present",r.optInt("present").toString(),AttendanceAccent),Triple("Absent",r.optInt("absent").toString(),GuardianAccent),Triple("Late",r.optInt("late").toString(),FeeAccent),Triple("Leave",r.optInt("leave").toString(),StudentAccent)))
   val attended=r.optInt("present")+r.optInt("late")
   if(total>0){Text("Attendance (Present + Late): ${attended*100/total}%");LinearProgressIndicator(progress={(attended.toFloat()/total).coerceIn(0f,1f)},modifier=Modifier.fillMaxWidth())}
   Text("Login Account: ${r.optString("account_status","Unknown")}")
  }
  TextButton(enabled=!loading,onClick={refresh++}){Text("Refresh Summary")}
 }}
 summary?.let{r->
  OutlinedCard(Modifier.fillMaxWidth()){Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
   ModuleSection("Fees Summary • All Recorded Charges")
   ModuleMetrics(listOf(Triple("Net Fees",studentMoney(r.optString("net_fee")),StudentAccent),Triple("Paid",studentMoney(r.optString("paid_fee")),AttendanceAccent),Triple("Due",studentMoney(r.optString("due_fee")),FeeAccent)))
  }}
  OutlinedCard(Modifier.fillMaxWidth()){Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
   ModuleSection("Academic Performance • Published Exams")
   val full=r.optLong("exam_full");val marks=r.optLong("exam_marks")
   Text("Marked Exams: ${r.optInt("exam_count")}")
   if(full>0){Text("Total Marks: $marks / $full");Text("Overall Score: ${marks*100/full}%");LinearProgressIndicator(progress={(marks.toFloat()/full).coerceIn(0f,1f)},modifier=Modifier.fillMaxWidth())}else Text("No Published Marks Yet")
  }}
 }
 PersonalDetails("student",id,demo,api,student)
 if(demo) Text("Sample Data Only")
 Button(enabled=!busy,onClick=onEdit){Text("Edit Student Profile")}
 OutlinedButton(enabled=!busy,onClick=onBack){Text("Back To Directory")}
}
