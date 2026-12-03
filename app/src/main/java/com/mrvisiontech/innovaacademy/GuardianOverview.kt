package com.mrvisiontech.innovaacademy

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*
import org.json.JSONArray
import java.util.Locale

@Composable
fun GuardianOverview(demo:Boolean,bn:Boolean,api:(String,String?)->String){
 fun tr(en:String,ba:String)=if(bn) ba else en
 var rows by remember(demo){mutableStateOf(JSONArray())}
 var selected by remember(demo){mutableStateOf("")}
 var loading by remember{mutableStateOf(true)}
 var failed by remember{mutableStateOf(false)}
 var reload by remember{mutableIntStateOf(0)}
 LaunchedEffect(demo,reload){
  loading=true; failed=false; rows=JSONArray()
  try {
   rows=if(demo) JSONArray("""[{"id":"a","name":"Sample Student A","class_name":"VIII","batch":"Morning","present":85,"absent":10,"late":5,"leave":0,"net_fee":6000,"paid_fee":5000,"due_fee":1000,"exam_count":3,"exam_marks":240,"exam_full":300,"homework":2,"materials":5},{"id":"b","name":"Sample Student B","class_name":"VI","batch":"Evening"}]""") else withContext(Dispatchers.IO){JSONArray(api("/rest/v1/rpc/my_guardian_overview","{}"))}
   if((0 until rows.length()).none{rows.getJSONObject(it).optString("id")==selected}) selected=rows.optJSONObject(0)?.optString("id").orEmpty()
  }catch(e:CancellationException){throw e}catch(e:Exception){failed=true}finally{loading=false}
 }
 Text(tr("My Children","আমার সন্তান"),style=MaterialTheme.typography.headlineSmall)
 if(demo) Text(tr("Sample Data","নমুনা তথ্য"))
 OutlinedButton(onClick={reload++},enabled=!loading){Text(tr("Refresh","রিফ্রেশ"))}
 if(loading){LinearProgressIndicator(Modifier.fillMaxWidth());return}
 if(failed){Text(tr("Unable To Load. Check Server And Migration.","তথ্য লোড হয়নি। সার্ভার ও মাইগ্রেশন পরীক্ষা করুন।"));return}
 if(rows.length()==0){Text(tr("No Linked Active Students","কোনো সংযুক্ত সক্রিয় ছাত্র নেই"));return}
 Text(tr("Select Child","সন্তান নির্বাচন করুন"),style=MaterialTheme.typography.titleMedium)
 for(i in 0 until rows.length()){
  val child=rows.getJSONObject(i); val id=child.optString("id")
  FilterChip(selected=selected==id,onClick={selected=id},label={Text(child.optString("name")+" • "+child.optString("class_name"))})
 }
 val r=(0 until rows.length()).map{rows.getJSONObject(it)}.firstOrNull{it.optString("id")==selected} ?: return
 fun money(k:String)="₹"+String.format(Locale.US,"%,.2f",r.optDouble(k,0.0))
 fun pct(n:Long,d:Long)=if(d>0) String.format(Locale.US,"%.1f%%",100.0*n/d) else "—"
 val present=r.optLong("present");val absent=r.optLong("absent");val late=r.optLong("late");val leave=r.optLong("leave")
 GuardianSection(r.optString("name"),listOf(tr("Class","শ্রেণি") to r.optString("class_name"),tr("Batch","ব্যাচ") to r.optString("batch")))
 GuardianSection(tr("Attendance Overview","উপস্থিতি"),listOf(tr("Present","উপস্থিত") to "$present",tr("Absent","অনুপস্থিত") to "$absent",tr("Late","দেরি") to "$late",tr("Leave","ছুটি") to "$leave",tr("Attendance Rate","উপস্থিতির হার") to pct(present+late,present+late+absent+leave)))
 GuardianSection(tr("Fees Overview","ফি"),listOf(tr("Net Fees","মোট ফি") to money("net_fee"),tr("Paid","জমা") to money("paid_fee"),tr("Outstanding","বকেয়া") to money("due_fee")))
 GuardianSection(tr("Academic Performance","পরীক্ষার ফল"),listOf(tr("Published Written Exams","প্রকাশিত লিখিত পরীক্ষা") to r.optLong("exam_count").toString(),tr("Marks","নম্বর") to "${r.optLong("exam_marks")} / ${r.optLong("exam_full")}",tr("Percentage","শতাংশ") to pct(r.optLong("exam_marks"),r.optLong("exam_full"))))
 GuardianSection(tr("Learning Resources","পাঠ্যসামগ্রী"),listOf(tr("Homework With Upcoming Deadlines","আসন্ন সময়সীমার বাড়ির কাজ") to r.optLong("homework").toString(),tr("Study Notes","পাঠ্য নোট") to r.optLong("materials").toString()))
}

@Composable private fun GuardianSection(title:String,items:List<Pair<String,String>>){
 OutlinedCard(Modifier.fillMaxWidth()){
  Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
   Text(title,style=MaterialTheme.typography.titleMedium,color=MaterialTheme.colorScheme.primary)
   HorizontalDivider()
   items.forEach{(label,value)->Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(12.dp)){Text(label,Modifier.weight(1f));Text(value,style=MaterialTheme.typography.titleSmall)}}
  }
 }
}
