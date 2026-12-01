package com.mrvisiontech.innovaacademy
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import kotlinx.coroutines.*
import org.json.*
import java.time.YearMonth
import java.util.UUID
import java.math.BigDecimal

@Composable fun FeesPanel(admin:Boolean,demo:Boolean,close:()->Unit,api:(String,String?)->String){
 val scope=rememberCoroutineScope(); var busy by remember{mutableStateOf(false)}; var msg by remember{mutableStateOf("")}; var students by remember{mutableStateOf(emptyList<JSONObject>())}; var rows by remember{mutableStateOf(emptyList<JSONObject>())}; var student by remember{mutableStateOf("")}; var period by remember{mutableStateOf(YearMonth.now().toString())}; var kind by remember{mutableStateOf("Monthly")}; var amount by remember{mutableStateOf("")}; var discount by remember{mutableStateOf("0")}; var charge by remember{mutableStateOf("")}; var payment by remember{mutableStateOf("")}; var method by remember{mutableStateOf("Cash")}; var paymentId by remember{mutableStateOf(UUID.randomUUID().toString())}; var pending by remember{mutableStateOf<JSONObject?>(null)}
 fun items(a:JSONArray)= (0 until a.length()).map{a.getJSONObject(it)}
 suspend fun call(n:String,d:JSONObject=JSONObject())=withContext(Dispatchers.IO){api("/rest/v1/rpc/$n",d.toString())}
 suspend fun refresh(){rows=items(JSONArray(call("fee_list")));if(admin)students=items(JSONArray(call("fee_students")))}
 fun task(action:suspend ()->Unit){busy=true;msg="";scope.launch{try{action()}catch(e:Exception){msg="Operation failed. Check connection, permissions and values. For an uncertain payment, retry the same request."}finally{busy=false}}}
 LaunchedEffect(Unit){if(!demo)task{refresh()}}
 HorizontalDivider();Text("Fees & Payments",style=MaterialTheme.typography.headlineSmall)
 if(demo)Text("Demo mode: cloud fees disabled")
 if(admin&&!demo){
 Text("Create Fee Charge")
 FeeChoice("Student",students.map{it.getString("id") to it.getString("name")},student,!busy){student=it;amount=students.first{r->r.getString("id")==it}.optString("monthly_fee")}
 FeeChoice("Type",listOf("Monthly","Admission").map{it to it},kind,!busy){kind=it}
 OutlinedTextField(period,{period=it},label={Text("Fee Month (YYYY-MM)")},enabled=!busy)
 OutlinedTextField(amount,{amount=it},label={Text("Amount (INR)")},enabled=!busy)
 OutlinedTextField(discount,{discount=it},label={Text("Discount / Scholarship")},enabled=!busy)
 Button(enabled=!busy&&student.isNotBlank()&&runCatching{YearMonth.parse(period);val a=BigDecimal(amount);val d=BigDecimal(discount);a>BigDecimal.ZERO&&d>=BigDecimal.ZERO&&d<=a&&a.scale()<=2&&d.scale()<=2}.getOrDefault(false),onClick={task{call("fee_create",JSONObject().put("p_student",student).put("p_period",YearMonth.parse(period).atDay(1).toString()).put("p_kind",kind).put("p_amount",amount).put("p_discount",discount));refresh();msg="Charge saved"}}){Text("Create Charge")}
 if(charge.isNotEmpty()||pending!=null){Text("Record Payment")
 OutlinedTextField(payment,{payment=it},label={Text("Payment Amount (INR)")},enabled=!busy&&pending==null)
 FeeChoice("Method",listOf("Cash","UPI","Bank").map{it to it},method,!busy&&pending==null){method=it}
 Button(enabled=!busy&&(pending!=null||runCatching{BigDecimal(payment)>BigDecimal.ZERO&&BigDecimal(payment).scale()<=2}.getOrDefault(false)),onClick={val data=pending?:JSONObject().put("p_id",paymentId).put("p_charge",charge).put("p_amount",payment).put("p_method",method);pending=data;task{call("fee_pay",data);pending=null;paymentId=UUID.randomUUID().toString();charge="";payment="";refresh();msg="Payment recorded"}}){Text(if(pending==null)"Record Payment" else "Retry same payment")}
 }
 }
 TextButton(enabled=!busy&&!demo,onClick={task{refresh()}}){Text("Refresh")}
 val totalDue=rows.fold(BigDecimal.ZERO){a,r->a+BigDecimal(r.optString("due","0"))};Text("Total outstanding: ₹$totalDue")
 rows.forEach{r->Card(Modifier.fillMaxWidth()){Column{Text("${r.optString("name")} • ${r.optString("period")} • ${r.optString("kind")}");Text("Fee ₹${r.optString("amount")} | Discount ₹${r.optString("discount")}");Text("Paid ₹${r.optString("paid")} | Due ₹${r.optString("due")}");if(admin&&BigDecimal(r.optString("due","0"))>BigDecimal.ZERO)TextButton(enabled=!busy&&pending==null,onClick={charge=r.getString("id");payment=r.optString("due")}){Text("Collect payment")};items(r.optJSONArray("payments")?:JSONArray()).forEach{p->Text("${p.optString("receipt")}\n₹${p.optString("amount")} • ${p.optString("method")} • ${p.optString("date")}");key(p.optString("receipt")){ReceiptExport(r,p)}}}}}
 if(busy)LinearProgressIndicator(Modifier.fillMaxWidth());if(msg.isNotBlank())Text(msg);OutlinedButton(enabled=!busy,onClick=close){Text("Close")}
}
@Composable private fun FeeChoice(label:String,items:List<Pair<String,String>>,selected:String,enabled:Boolean,choose:(String)->Unit){var open by remember{mutableStateOf(false)};Box{OutlinedButton(enabled=enabled,onClick={open=true}){Text("$label: ${items.firstOrNull{it.first==selected}?.second?:"Select"}")};DropdownMenu(open,{open=false}){items.forEach{item->DropdownMenuItem(text={Text(item.second)},onClick={choose(item.first);open=false})}}}}
