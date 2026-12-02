package com.mrvisiontech.innovaacademy
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*
import org.json.*
import java.util.UUID

@Composable fun AccountPanel(demo:Boolean,api:(String,String?)->String){
 val actions=linkedMapOf("profile" to "Create / Activate Profile", "link" to "Link Login to Record", "student_batch" to "Student Batch", "teacher_batch" to "Teacher Batch", "teacher_subject" to "Teacher Subject", "guardian_child" to "Guardian Child")
 var action by remember { mutableStateOf("profile") }; var role by remember { mutableStateOf("student") }; var a by remember { mutableStateOf("") }; var b by remember { mutableStateOf("") }; var active by remember { mutableStateOf(true) }; var busy by remember { mutableStateOf(false) }; var status by remember { mutableStateOf("") }
 val scope=rememberCoroutineScope()
 fun uuid(s:String)=runCatching{UUID.fromString(s.trim()).toString()==s.trim().lowercase()}.getOrDefault(false)
 ModuleBanner("Account & Allocation Management","Manage existing account links and allocations",SettingsAccent)
 Text("Advanced Manual Linking: use existing Auth and directory UUIDs. Use Create Login Account above for new invitations.")
 actions.forEach{(k,v)->OutlinedCard(Modifier.fillMaxWidth()){Row(Modifier.padding(horizontal=8.dp),verticalAlignment=Alignment.CenterVertically){RadioButton(action==k,{action=k;a="";b="";status=""},enabled=!busy);Text(v)}}}
 if(action in listOf("profile","link")) listOf("student","teacher","guardian").forEach{r->Row{RadioButton(role==r,{role=r},enabled=!busy);Text(r.replaceFirstChar{it.uppercase()})}}
 OutlinedTextField(a,{a=it},label={Text(when(action){"profile","link"->"Authentication User UUID";"student_batch"->"Student Record UUID";"guardian_child"->"Guardian Record UUID";else->"Teacher Record UUID"})},modifier=Modifier.fillMaxWidth(),enabled=!busy,singleLine=true)
 if(action!="profile") OutlinedTextField(b,{b=it},label={Text(when(action){"link"->"Directory Record UUID";"guardian_child"->"Student Record UUID";"teacher_subject"->"Subject UUID";else->"Batch UUID"})},modifier=Modifier.fillMaxWidth(),enabled=!busy,singleLine=true)
 if(action=="profile") Row{Checkbox(active,{active=it},enabled=!busy);Text("Active Account")}
 if(demo) Text("Demo only: no cloud changes allowed")
 Button(modifier=Modifier.fillMaxWidth(),enabled=!busy&&uuid(a)&&(action=="profile"||uuid(b)),onClick={if(demo){status="Demo validation passed; nothing saved"}else{val data=JSONObject().put("p_action",action).put("p_a",a.trim()).put("p_b",if(action=="profile") JSONObject.NULL else b.trim()).put("p_role",role).put("p_active",active).toString();busy=true;scope.launch{try{withContext(Dispatchers.IO){api("/rest/v1/rpc/manage_academy",data)};status="Saved"}catch(e:Exception){status="Operation failed. Check IDs, permissions and migration."}finally{busy=false}}}}){Text("Apply")}
 if(busy) LinearProgressIndicator(Modifier.fillMaxWidth());if(status.isNotBlank()) Text(status)
}
