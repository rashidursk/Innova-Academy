package com.mrvisiontech.innovaacademy
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*
import org.json.JSONArray

@Composable fun LinkedPanel(children:Boolean,demo:Boolean,bn:Boolean,api:(String,String?)->String){
 if(children){ GuardianOverview(demo,bn,api); return }
 fun tr(a:String,b:String)=if(bn)a else b
 var rows by remember { mutableStateOf(JSONArray()) }; var loading by remember { mutableStateOf(true) }; var failed by remember { mutableStateOf(false) }; var reload by remember { mutableIntStateOf(0) }
 LaunchedEffect(children,demo,reload){loading=true;failed=false;try { rows=if(demo) JSONArray(if(children) """[{"name":"Sample Student A","class_name":"VIII","batch":"Morning"},{"name":"Sample Student B","class_name":"VI","batch":"Evening"}]""" else """[{"name":"Morning A","session":"2026","timing":"08:00","subjects":"Mathematics"}]""") else withContext(Dispatchers.IO){JSONArray(api("/rest/v1/rpc/"+(if(children) "my_academy_children" else "my_academy_batches"),"{}"))} } catch(e:CancellationException){throw e} catch(e:Exception){failed=true} finally{loading=false} }
 Text(if(children)tr("আমার সন্তান","My Children") else tr("আমার ব্যাচ","My Batches"),style=MaterialTheme.typography.headlineSmall)
 if(demo) Text(tr("নমুনা তথ্য","Sample data"))
 OutlinedButton(onClick={reload++},enabled=!loading){Text(tr("রিফ্রেশ","Refresh"))}
 if(loading) LinearProgressIndicator(Modifier.fillMaxWidth()) else if(failed) Text(tr("তথ্য লোড হয়নি। সার্ভার ও মাইগ্রেশন পরীক্ষা করুন।","Unable to load. Check server and migration.")) else if(rows.length()==0) Text(tr("কোনো সংযুক্ত রেকর্ড নেই","No linked records")) else for(i in 0 until rows.length()){val r=rows.getJSONObject(i);OutlinedCard(Modifier.fillMaxWidth()){Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){Text(r.optString("name"),style=MaterialTheme.typography.titleMedium);if(children){Text(tr("শ্রেণি: ","Class: ")+r.optString("class_name"));Text(tr("ব্যাচ: ","Batch: ")+r.optString("batch"))}else{Text(tr("সেশন: ","Session: ")+r.optString("session"));Text(tr("সময়: ","Time: ")+r.optString("timing"));Text(tr("নির্ধারিত বিষয়: ","Assigned Subjects: ")+r.optString("subjects"))}}}}
}
