package com.mrvisiontech.innovaacademy
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*
import org.json.*
import java.time.YearMonth
import java.util.Locale

@Composable fun ReportsPanel(demo:Boolean,api:(String,String?)->String){
 val scope=rememberCoroutineScope(); var month by remember{mutableStateOf(YearMonth.now().toString())}; var loaded by remember{mutableStateOf("")}; var data by remember{mutableStateOf<JSONObject?>(null)}; var busy by remember{mutableStateOf(false)}; var error by remember{mutableStateOf("")}
 fun refresh(){val m=YearMonth.parse(month);busy=true;data=null;error="";scope.launch{try{data=if(demo) JSONObject("""{"students":248,"teachers":12,"batches":8,"present":94,"late":2,"absent":3,"leave":1,"charged":150000,"discount":5000,"paid":124000,"due":21000,"exams":4,"published":3}""") else withContext(Dispatchers.IO){JSONObject(api("/rest/v1/rpc/admin_month_report",JSONObject().put("p_month",m.atDay(1).toString()).toString()))};loaded=m.toString()}catch(e:CancellationException){throw e}catch(e:Exception){error="Report unavailable. Check connection and report migration."}finally{busy=false}}}
 LaunchedEffect(Unit){refresh()}
 ModuleBanner("Monthly Reports","Academy Performance • Attendance • Finance",ReportAccent)
 if(demo)Text("DEMO • Illustrative figures only")
 OutlinedTextField(month,{month=it},label={Text("Month (YYYY-MM)")},singleLine=true,isError=runCatching{YearMonth.parse(month)}.isFailure,enabled=!busy,modifier=Modifier.fillMaxWidth(),shape=androidx.compose.foundation.shape.RoundedCornerShape(androidx.compose.ui.unit.Dp(12f)))
 Row(horizontalArrangement=Arrangement.spacedBy(4.dp)){TextButton(enabled=!busy,onClick={month=YearMonth.now().toString();refresh()}){Text("This Month")};TextButton(enabled=!busy,onClick={month=YearMonth.now().minusMonths(1).toString();refresh()}){Text("Last Month")}}
 Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){OutlinedButton(enabled=!busy&&runCatching{YearMonth.parse(month)}.isSuccess,onClick={month=YearMonth.parse(month).minusMonths(1).toString();refresh()}){Text("Previous")};OutlinedButton(enabled=!busy&&runCatching{YearMonth.parse(month)}.isSuccess,onClick={month=YearMonth.parse(month).plusMonths(1).toString();refresh()}){Text("Next")}}
 Button(enabled=!busy&&runCatching{YearMonth.parse(month)}.isSuccess,onClick={refresh()}){Text("Load Report")}
 if(busy)LinearProgressIndicator(Modifier.fillMaxWidth());if(error.isNotEmpty())Text(error)
 data?.let{d->Text("Report: $loaded • Active directory totals are current")
 fun amount(k:String)=String.format(Locale.ENGLISH,"%,.2f",d.optDouble(k,0.0))
 val metrics=listOf("Students" to "students","Teachers" to "teachers","Batches" to "batches","Fee charges ₹" to "charged","Discount ₹" to "discount","Paid against charges ₹" to "paid","Outstanding ₹" to "due","Exams" to "exams","Published Exams" to "published")
 ModuleSection("Academy Overview")
 ModuleMetrics(metrics.take(3).map{(label,k)->Triple(label,d.optString(k),when(k){"students"->StudentAccent;"teachers"->AttendanceAccent;else->ExamAccent})})
 ModuleSection("Financial Summary")
 ModuleMetrics(metrics.drop(3).take(4).map{(label,k)->Triple(label,amount(k),when(k){"paid"->AttendanceAccent;"due"->GuardianAccent;"discount"->StudentAccent;else->FeeAccent})})
 val net=d.optDouble("charged",0.0)-d.optDouble("discount",0.0)
 val paid=d.optDouble("paid",0.0)
 if(net>0){val ratio=(paid/net).coerceIn(0.0,1.0);Text("Fee Recovery: "+String.format(Locale.ENGLISH,"%.1f%%",paid/net*100));LinearProgressIndicator(progress={ratio.toFloat()},modifier=Modifier.fillMaxWidth(),color=AttendanceAccent)}
 ModuleSection("Examination Summary")
 ModuleMetrics(metrics.takeLast(2).map{(label,k)->Triple(label,d.optString(k),ExamAccent)})
 ModuleSection("Attendance Records");val total=listOf("present","late","absent","leave").sumOf{d.optInt(it)};ModuleMetrics(listOf(Triple("Present",d.optString("present"),AttendanceAccent),Triple("Late",d.optString("late"),ExamAccent),Triple("Absent",d.optString("absent"),GuardianAccent),Triple("Leave",d.optString("leave"),StudentAccent)));listOf("present","late","absent","leave").forEach{k->Text("${k.replaceFirstChar{it.uppercase()}}: ${d.optInt(k)}");LinearProgressIndicator(progress={if(total==0)0f else d.optInt(k).toFloat()/total},modifier=Modifier.fillMaxWidth(),color=when(k){"present"->AttendanceAccent;"late"->ExamAccent;"absent"->GuardianAccent;else->StudentAccent})};if(total==0)Text("No attendance records") else Text("Present or Late: "+String.format(Locale.ENGLISH,"%.1f%%",100.0*(d.optInt("present")+d.optInt("late"))/total))
 key(loaded){MonthlyReportExport(d,loaded,demo)}
 }
}
