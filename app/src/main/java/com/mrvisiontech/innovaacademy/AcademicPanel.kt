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
 val scope=rememberCoroutineScope()
 suspend fun fetch(t:String)=withContext(Dispatchers.IO){val a=JSONArray(api("/rest/v1/$t?select=*&order=name.asc",null));(0 until a.length()).map{a.getJSONObject(it)}}
 suspend fun reload(){if(!demo){rows=fetch(table);if(kind=="Batches") classes=fetch("academic_classes")}}
 fun task(action:suspend ()->Unit){busy=true;status="";scope.launch{try{action()}catch(e:Exception){status="Operation failed. Check database migration and refresh."}finally{busy=false}}}
 LaunchedEffect(Unit){task{reload()}}
 HorizontalDivider();Text(kind,style=MaterialTheme.typography.headlineSmall)
 if(demo) Text("Demo only • temporary records; class linking requires cloud")
 if(form){
 fields.forEachIndexed{i,f->OutlinedTextField(values[i],{values[i]=it},label={Text(f.replace('_',' '))},modifier=Modifier.fillMaxWidth(),enabled=!busy)}
 if(kind=="Batches"&&!demo){Text("Select class");classes.filter{it.optBoolean("active")||it.optString("id")==classId}.forEach{c->Row{RadioButton(classId==c.optString("id"),{classId=c.optString("id")},enabled=!busy);Text(c.optString("name"))}}}
 Row{Checkbox(active,{active=it},enabled=!busy);Text("Active")}
 val valid=values[0].isNotBlank() && (kind!="Batches" || ((demo||classId.isNotBlank()) && (values[3].toIntOrNull()?:0)>0 && values[4].toBigDecimalOrNull()?.let{it.signum()>=0 && it<=java.math.BigDecimal("9999999999.99")}==true && values[1].isNotBlank()))
 Button(enabled=valid&&!busy,onClick={val data=JSONObject();fields.forEachIndexed{i,f->data.put(f,values[i].trim())};data.put("active",active);if(kind=="Batches")data.put("class_id",classId);val id=editing;task{if(demo){data.put("id",id.ifBlank{UUID.randomUUID().toString()});rows=rows.filter{it.optString("id")!=id}+data}else{withContext(Dispatchers.IO){api("/rest/v1/rpc/save_academic",JSONObject().put("p_kind",table).put("p_id",if(id.isBlank())JSONObject.NULL else id).put("p_data",data).toString())};reload()};form=false;status="Saved"}}){Text("Save")}
 TextButton(enabled=!busy,onClick={form=false}){Text("Cancel")}
 }else{
 OutlinedTextField(query,{query=it},label={Text("Search")},modifier=Modifier.fillMaxWidth())
 Row{Button(enabled=!busy,onClick={editing="";classId="";values.indices.forEach{values[it]=""};active=true;form=true}){Text("Add")};TextButton(enabled=!busy,onClick={task{reload()}}){Text("Refresh")}}
 rows.filter{it.optString("name").contains(query,true)}.forEach{r->ElevatedCard(Modifier.fillMaxWidth()){Column(Modifier.padding(12.dp)){Text(r.optString("name"));Text(if(r.optBoolean("active"))"Active" else "Inactive");if(kind=="Batches"){Text(r.optString("code"));Text("${r.optString("session")} • ${r.optString("timing")}");Text("Capacity: ${r.optString("capacity")} • Fee: ${r.optString("monthly_fee")}")};TextButton(enabled=!busy,onClick={editing=r.getString("id");classId=r.optString("class_id");fields.forEachIndexed{i,f->values[i]=r.optString(f)};active=r.optBoolean("active");form=true}){Text("Edit")}}}}
 }
 if(busy)LinearProgressIndicator(Modifier.fillMaxWidth());if(status.isNotBlank())Text(status);OutlinedButton(enabled=!busy,onClick=close){Text("Close")}
}
