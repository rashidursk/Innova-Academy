package com.mrvisiontech.innovaacademy

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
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
 var editing by remember { mutableStateOf("") }
 var query by remember { mutableStateOf("") }
 var status by remember { mutableStateOf("") }
 var busy by remember { mutableStateOf(false) }
 val fields=listOf("name","guardian","phone","class_name","batch","admission_date","monthly_fee")
 val labels=listOf("Student name","Guardian name","Phone","Class","Batch","Admission date (YYYY-MM-DD)","Monthly fee (₹)")
 val values=remember { mutableStateListOf("","","","","",LocalDate.now().toString(),"0") }
 var active by remember { mutableStateOf(true) }
 fun reset(){ editing=""; listOf("","","","","",LocalDate.now().toString(),"0").forEachIndexed { i,v->values[i]=v };active=true }
 suspend fun reload(){ if(!demo){ val raw=withContext(Dispatchers.IO){api("/rest/v1/admissions?select=*&order=name.asc",null)}; val a=JSONArray(raw); records=(0 until a.length()).map{a.getJSONObject(it)} } }
 LaunchedEffect(Unit){busy=true;try{reload()}catch(e:Exception){status="Unable to load admissions. Check migration and login."}finally{busy=false}}
 HorizontalDivider()
 Text(if(form) "Student admission" else "Student directory",style=MaterialTheme.typography.headlineSmall)
 if(demo) Text("Demo only • Records disappear when this panel closes")
 if(form){
  fields.forEachIndexed { i,_ -> if(i==5) AcademyDateField(values[i],!busy){values[i]=it} else if(demo && i in 3..4) AcademyChoice(labels[i],values[i],if(i==3) listOf("VI","VII","VIII","IX","X") else listOf("Morning","Evening"),!busy){values[i]=it} else OutlinedTextField(values[i],{values[i]=it},label={Text(labels[i])},singleLine=true,modifier=Modifier.fillMaxWidth(),enabled=!busy) }
  Row { Checkbox(active,{active=it},enabled=!busy);Text("Active student") }
  Button(enabled=!busy,onClick={
   val fee=values[6].toBigDecimalOrNull();val date=runCatching{LocalDate.parse(values[5])}.getOrNull()
   if(values[0].isBlank() || fee==null || fee.signum()<0 || fee>java.math.BigDecimal("9999999999.99") || date==null){status="Enter a name, valid date and non-negative fee."}
   else {val data=JSONObject();fields.forEachIndexed{i,k->data.put(k,values[i].trim())};data.put("active",active);val id=editing;busy=true;scope.launch {try{
    if(demo){val old=records.find{it.optString("id")==id};data.put("id",if(id.isBlank()) UUID.randomUUID().toString() else id);data.put("student_code",old?.optString("student_code") ?: ("IA-"+UUID.randomUUID().toString()));records=records.filter{it.optString("id")!=id}+data}
    else {withContext(Dispatchers.IO){if(id.isBlank()) api("/rest/v1/admissions",data.toString()) else api("/rest/v1/rpc/update_admission",JSONObject().put("p_id",id).put("p_data",data).toString())};reload()};reset();form=false;status="Saved"
   }catch(e:Exception){status="Save or refresh failed. Reload directory before retrying."}finally{busy=false}}}
  }){Text("Save student")}
  TextButton(enabled=!busy,onClick={reset();form=false}){Text("Student directory")}
 }else{
  OutlinedTextField(query,{query=it},label={Text("Search name, ID, class or phone")},modifier=Modifier.fillMaxWidth())
  Button(enabled=!busy,onClick={reset();form=true}){Text("New admission")}
  records.filter{r->listOf("name","student_code","class_name","batch","phone").any{r.optString(it).contains(query,true)}}.forEach{r->
   ElevatedCard(modifier=Modifier.fillMaxWidth()){Column(Modifier.padding(12.dp)){
    Text(r.optString("name"),style=MaterialTheme.typography.titleMedium);Text(r.optString("student_code"));Text("Class: ${r.optString("class_name")} • Batch: ${r.optString("batch")}");Text("Fee: ₹${r.optString("monthly_fee")} • ${if(r.optBoolean("active")) "Active" else "Inactive"}")
    TextButton(enabled=!busy,onClick={editing=r.getString("id");fields.forEachIndexed{i,k->values[i]=r.optString(k)};active=r.optBoolean("active");form=true}){Text("View / Edit profile")}
   }}
  }
 }
 if(busy) LinearProgressIndicator(Modifier.fillMaxWidth())
 if(status.isNotBlank()) Text(status)
 OutlinedButton(enabled=!busy,onClick=close){Text("Close student module")}
}
