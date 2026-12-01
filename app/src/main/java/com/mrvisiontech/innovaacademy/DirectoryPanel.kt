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
fun DirectoryPanel(teacher:Boolean,demo:Boolean,close:()->Unit,api:(String,String?)->String){
 val kind=if(teacher) "teachers" else "guardians"
 val fields=if(teacher) listOf("name","phone","subject","batch") else listOf("name","phone","relationship")
 val values=remember { mutableStateListOf(*Array(fields.size){""}) }
 var records by remember { mutableStateOf(emptyList<JSONObject>()) }
 var students by remember { mutableStateOf(emptyList<JSONObject>()) }
 var links by remember { mutableStateOf(emptyList<JSONObject>()) }
 var editing by remember { mutableStateOf("") }; var form by remember { mutableStateOf(false) }; var active by remember { mutableStateOf(true) }
 var query by remember { mutableStateOf("") }; var linking by remember { mutableStateOf("") }; var studentQuery by remember { mutableStateOf("") }
 var busy by remember { mutableStateOf(false) }; var status by remember { mutableStateOf("") }
 val scope=rememberCoroutineScope()
 suspend fun fetch(path:String):List<JSONObject> = withContext(Dispatchers.IO){ val a=JSONArray(api(path,null)); (0 until a.length()).map{a.getJSONObject(it)} }
 suspend fun reload(){if(!demo){records=fetch("/rest/v1/$kind?select=*&order=name.asc");if(!teacher){students=fetch("/rest/v1/admissions?select=id,name,student_code&order=name.asc");links=fetch("/rest/v1/guardian_admissions?select=*")}}}
 fun runTask(action:suspend ()->Unit){busy=true;status="";scope.launch{try{action()}catch(e:Exception){status="Operation failed. Check login and database migration; refresh before retrying."}finally{busy=false}}}
 LaunchedEffect(Unit){runTask{reload()}}
 HorizontalDivider();Text(if(teacher) "Teacher directory" else "Guardian directory",style=MaterialTheme.typography.headlineSmall)
 if(demo) Text("Demo only • No cloud writes; links require cloud admission records")
 if(form){
 fields.forEachIndexed{i,k->OutlinedTextField(values[i],{values[i]=it},label={Text(k.replaceFirstChar{it.uppercase()})},enabled=!busy,modifier=Modifier.fillMaxWidth())}
 Row{Checkbox(active,{active=it},enabled=!busy);Text("Active record")}
 Button(enabled=!busy && values[0].isNotBlank(),onClick={val data=JSONObject();fields.forEachIndexed{i,k->data.put(k,values[i].trim())};data.put("active",active);val id=editing;runTask{
 if(demo){val old=records.find{it.optString("id")==id};data.put("id",if(id.isBlank()) UUID.randomUUID().toString() else id);data.put("code",old?.optString("code") ?: UUID.randomUUID().toString());records=records.filter{it.optString("id")!=id}+data}
 else {withContext(Dispatchers.IO){api("/rest/v1/rpc/save_directory",JSONObject().put("p_kind",kind).put("p_id",if(id.isBlank()) JSONObject.NULL else id).put("p_data",data).toString())};reload()};form=false;status="Saved"
 }}){Text("Save")};TextButton(enabled=!busy,onClick={form=false}){Text("Cancel")}
 }else if(linking.isNotBlank()){
 Text("Link admitted students");OutlinedTextField(studentQuery,{studentQuery=it},label={Text("Search student")})
 students.filter{it.optString("name").contains(studentQuery,true)||it.optString("student_code").contains(studentQuery,true)}.forEach{student->val sid=student.getString("id");val linked=links.any{it.optString("guardian_id")==linking&&it.optString("admission_id")==sid};Row{Checkbox(linked,{checked->val gid=linking;runTask{withContext(Dispatchers.IO){api("/rest/v1/rpc/set_guardian_link",JSONObject().put("p_guardian",gid).put("p_student",sid).put("p_link",checked).toString())};reload()}},enabled=!busy);Text(student.optString("name"))}}
 TextButton(enabled=!busy,onClick={linking=""}){Text("Back to directory")}
 }else{
 OutlinedTextField(query,{query=it},label={Text("Search name, code or phone")},modifier=Modifier.fillMaxWidth())
 Row{Button(enabled=!busy,onClick={editing="";values.indices.forEach{values[it]=""};active=true;form=true}){Text("Register")};TextButton(enabled=!busy,onClick={runTask{reload()}}){Text("Refresh")}}
 records.filter{r->(fields+"code").any{r.optString(it).contains(query,true)}}.forEach{r->ElevatedCard(modifier=Modifier.fillMaxWidth()){Column(Modifier.padding(12.dp)){Text(r.optString("name"),style=MaterialTheme.typography.titleMedium);Text(r.optString("code"));Text(r.optString("phone"));Text(if(r.optBoolean("active")) "Active" else "Inactive");TextButton(enabled=!busy,onClick={editing=r.getString("id");fields.forEachIndexed{i,k->values[i]=r.optString(k)};active=r.optBoolean("active");form=true}){Text("Edit profile")};if(!teacher&&!demo) TextButton(enabled=!busy,onClick={linking=r.getString("id")}){Text("Manage children")}}}}
 }
 if(busy) LinearProgressIndicator(Modifier.fillMaxWidth());if(status.isNotBlank()) Text(status);OutlinedButton(enabled=!busy,onClick=close){Text("Close directory")}
}
