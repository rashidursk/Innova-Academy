package com.mrvisiontech.innovaacademy
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*
import org.json.*
import java.time.YearMonth
import java.math.BigDecimal

@Composable fun ReportsPanel(demo:Boolean,api:(String,String?)->String){
 val scope=rememberCoroutineScope(); var month by remember{mutableStateOf(YearMonth.now().toString())}; var loaded by remember{mutableStateOf("")}; var data by remember{mutableStateOf<JSONObject?>(null)}; var busy by remember{mutableStateOf(false)}; var error by remember{mutableStateOf("")}
 fun refresh(){val m=YearMonth.parse(month);busy=true;data=null;error="";scope.launch{try{data=if(demo) JSONObject("""{"students":248,"teachers":12,"batches":8,"present":94,"late":2,"absent":3,"leave":1,"charged":150000,"discount":5000,"paid":124000,"due":21000,"exams":4,"published":3}""") else withContext(Dispatchers.IO){JSONObject(api("/rest/v1/rpc/admin_month_report",JSONObject().put("p_month",m.atDay(1).toString()).toString()))};loaded=m.toString()}catch(e:CancellationException){throw e}catch(e:Exception){error="Report unavailable. Check connection and report migration."}finally{busy=false}}}
 LaunchedEffect(Unit){refresh()}
 Text("Dashboard & monthly reports",style=MaterialTheme.typography.headlineSmall)
 if(demo)Text("DEMO • Illustrative figures only")
 OutlinedTextField(month,{month=it},label={Text("Month (YYYY-MM)")},enabled=!busy,modifier=Modifier.fillMaxWidth())
 Button(enabled=!busy&&runCatching{YearMonth.parse(month)}.isSuccess,onClick={refresh()}){Text("Load report")}
 if(busy)LinearProgressIndicator(Modifier.fillMaxWidth());if(error.isNotEmpty())Text(error)
 data?.let{d->Text("Report: $loaded • Active directory totals are current")
 val metrics=listOf("Students" to "students","Teachers" to "teachers","Batches" to "batches","Fee charges ₹" to "charged","Discount ₹" to "discount","Paid against charges ₹" to "paid","Outstanding ₹" to "due","Exams" to "exams","Published exams" to "published")
 metrics.chunked(2).forEach{pair->Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){pair.forEach{(label,k)->Card(Modifier.weight(1f)){Column(Modifier.padding(12.dp)){Text(label);Text(d.optString(k),style=MaterialTheme.typography.titleLarge)}}};if(pair.size==1)Spacer(Modifier.weight(1f))}}
 Text("Attendance records",style=MaterialTheme.typography.titleMedium);val total=listOf("present","late","absent","leave").sumOf{d.optInt(it)};listOf("present","late","absent","leave").forEach{k->Text("${k.replaceFirstChar{it.uppercase()}}: ${d.optInt(k)}");LinearProgressIndicator(progress={if(total==0)0f else d.optInt(k).toFloat()/total},modifier=Modifier.fillMaxWidth())};if(total==0)Text("No attendance records")
 }
}
