package com.mrvisiontech.innovaacademy
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import kotlinx.coroutines.*
import org.json.*

@Composable internal fun SessionPromotion(batches:List<JSONObject>,api:(String,String?)->String,close:()->Unit){
 var source by remember{mutableStateOf("")};var target by remember{mutableStateOf("")}
 var roster by remember{mutableStateOf(emptyList<JSONObject>())};val selected=remember{mutableStateListOf<String>()}
 var busy by remember{mutableStateOf(false)};var confirm by remember{mutableStateOf(false)};var status by remember{mutableStateOf("")}
 val scope=rememberCoroutineScope()
 fun label(b:JSONObject)="${b.optString("name")} • ${b.optString("session")} • ${b.optString("code")}"
 val src=batches.firstOrNull{it.optString("id")==source}
 val targets=batches.filter{src!=null && it.optBoolean("active") && it.optString("session")!=src.optString("session")}
 fun task(action:suspend ()->Unit){busy=true;status="";scope.launch{try{action()}catch(e:CancellationException){throw e}catch(e:Exception){status="Operation failed. Check migration, capacity and connection."}finally{busy=false}}}
 Text("Session Promotion",style=MaterialTheme.typography.headlineSmall)
 Text("Adds selected students to a new session batch. Old memberships and records remain.")
 AcademyChoice("Source Batch",src?.let{label(it)}.orEmpty(),batches.map{label(it)},!busy){v->source=batches.first{label(it)==v}.optString("id");target="";roster=emptyList();selected.clear();task{val a=withContext(Dispatchers.IO){JSONArray(api("/rest/v1/rpc/session_promotion_roster",JSONObject().put("p_batch",source).toString()))};roster=(0 until a.length()).map{a.getJSONObject(it)}}}
 AcademyChoice("Target Batch",targets.firstOrNull{it.optString("id")==target}?.let{label(it)}.orEmpty(),targets.map{label(it)},!busy){v->target=targets.first{label(it)==v}.optString("id")}
 Text("Active Students: ${roster.size} • Selected: ${selected.size}")
 Row{TextButton(enabled=!busy,onClick={selected.clear();selected.addAll(roster.map{it.optString("id")})}){Text("Select All")};TextButton(enabled=!busy,onClick={selected.clear()}){Text("Clear")}}
 roster.forEach{r->val id=r.optString("id");Row{Checkbox(id in selected,{if(it)selected.add(id) else selected.remove(id)},enabled=!busy);Text(r.optString("name"))}}
 Button(enabled=!busy && target.isNotBlank() && selected.isNotEmpty(),onClick={confirm=true}){Text("Promote Selected")}
 if(confirm)AlertDialog(onDismissRequest={confirm=false},title={Text("Confirm Promotion")},text={Text("Add ${selected.size} students to the selected batch? Previous memberships remain.")},confirmButton={TextButton(onClick={confirm=false;val data=JSONObject().put("p_source",source).put("p_target",target).put("p_students",JSONArray(selected.toList()));task{val result=withContext(Dispatchers.IO){api("/rest/v1/rpc/session_promote",data.toString())};status="New memberships: $result";selected.clear()}}){Text("Confirm")}},dismissButton={TextButton(onClick={confirm=false}){Text("Cancel")}})
 if(busy)LinearProgressIndicator(Modifier.fillMaxWidth());if(status.isNotBlank())Text(status)
 OutlinedButton(enabled=!busy,onClick=close){Text("Close")}
}
