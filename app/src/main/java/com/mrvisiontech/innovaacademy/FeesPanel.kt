package com.mrvisiontech.innovaacademy
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*
import org.json.*
import java.time.YearMonth
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.Instant
import java.util.UUID
import java.math.BigDecimal

@Composable fun FeesPanel(admin:Boolean,demo:Boolean,close:()->Unit,api:(String,String?)->String){
 val scope=rememberCoroutineScope(); var busy by remember{mutableStateOf(false)}; var msg by remember{mutableStateOf("")}; var students by remember{mutableStateOf(emptyList<JSONObject>())}; var rows by remember{mutableStateOf(emptyList<JSONObject>())}; var student by remember{mutableStateOf("")}; var period by remember{mutableStateOf(YearMonth.now().toString())}; var kind by remember{mutableStateOf("Monthly")}; var amount by remember{mutableStateOf("")}; var discount by remember{mutableStateOf("0")}; var charge by remember{mutableStateOf("")}; var payment by remember{mutableStateOf("")}; var method by remember{mutableStateOf("Cash")}; var paymentId by remember{mutableStateOf(UUID.randomUUID().toString())}; var pending by remember{mutableStateOf<JSONObject?>(null)}
 var search by remember{mutableStateOf("")}; var monthFilter by remember{mutableStateOf("")}; var statusFilter by remember{mutableStateOf("All")}; var kindFilter by remember{mutableStateOf("All")}; var confirmPayment by remember{mutableStateOf<JSONObject?>(null)}
 var historyMode by remember{mutableStateOf(false)}; var historyMonth by remember{mutableStateOf("")}; var historyMethod by remember{mutableStateOf("All")}; var receiptSearch by remember{mutableStateOf("")}; var sortDue by remember{mutableStateOf(false)}; var dueOnly by remember{mutableStateOf(false)}
 var newReceipt by remember{mutableStateOf<Pair<JSONObject,JSONObject>?>(null)}
 var ledgerLimit by remember{mutableStateOf(25)}; var historyLimit by remember{mutableStateOf(25)}
 var historySort by remember{mutableStateOf("Newest First")}
 var receiptContact by remember{mutableStateOf("")}
 LaunchedEffect(demo){if(!demo)try{val row=withContext(Dispatchers.IO){JSONArray(api("/rest/v1/academy_settings?select=address,phone&id=eq.1",null)).getJSONObject(0)};receiptContact=listOf(row.optString("address"),row.optString("phone")).filter{it.isNotBlank()}.joinToString(" | ")}catch(e:CancellationException){throw e}catch(_:Exception){receiptContact=""}}
 val context=androidx.compose.ui.platform.LocalContext.current
 var pastDueOnly by remember{mutableStateOf(false)}
 fun money(r:JSONObject,k:String)=r.optString(k,"0").toBigDecimalOrNull()?:BigDecimal.ZERO
 fun formatted(value:BigDecimal)="₹"+value.setScale(2,java.math.RoundingMode.HALF_UP).toPlainString()
 fun pastDue(r:JSONObject)=money(r,"due")>BigDecimal.ZERO && runCatching{YearMonth.parse(r.optString("period").take(7))<YearMonth.now(ZoneId.of("Asia/Kolkata"))}.getOrDefault(false)
 var analytics by remember{mutableStateOf(false)}
 fun paymentInstant(p:JSONObject)=runCatching{OffsetDateTime.parse(p.optString("date")).toInstant()}.getOrNull()
 fun paymentMonth(p:JSONObject)=paymentInstant(p)?.atZone(ZoneId.of("Asia/Kolkata"))?.let{YearMonth.from(it).toString()}
 fun status(r:JSONObject)=when{money(r,"due")<=BigDecimal.ZERO->"Paid";money(r,"paid")>BigDecimal.ZERO->"Partial";else->"Unpaid"}
 fun items(a:JSONArray)= (0 until a.length()).map{a.getJSONObject(it)}
 suspend fun call(n:String,d:JSONObject=JSONObject())=withContext(Dispatchers.IO){api("/rest/v1/rpc/$n",d.toString())}
 suspend fun refresh(){rows=items(JSONArray(call("fee_list")));if(admin)students=items(JSONArray(call("fee_students")))}
 fun task(action:suspend ()->Unit){if(busy)return;busy=true;msg="";scope.launch{try{action()}catch(e:CancellationException){throw e}catch(e:Exception){msg="Operation failed. Check connection, permissions and values. For an uncertain payment, retry the same request."}finally{busy=false}}}
 LaunchedEffect(Unit){if(!demo)task{refresh()}}
 ModuleBanner("Fees & Payments","Fee Ledger • Collection • Receipts",FeeAccent)
 if(demo)Text("Demo mode: cloud fees disabled")
 val validMonth=monthFilter.isBlank()||runCatching{YearMonth.parse(monthFilter.trim())}.isSuccess
 val scoped=remember(rows,monthFilter,kindFilter,search){rows.filter{r->(monthFilter.isBlank()||r.optString("period").take(7)==monthFilter.trim())&&(kindFilter=="All"||r.optString("kind")==kindFilter)&&search.trim().split(Regex("\\s+")).all{r.optString("name").contains(it,true)}}}
 val filtered=remember(scoped,statusFilter,dueOnly,pastDueOnly){scoped.filter{(statusFilter=="All"||status(it)==statusFilter)&&(!dueOnly||money(it,"due")>BigDecimal.ZERO)&&(!pastDueOnly||pastDue(it))}}
 val visible=remember(filtered,sortDue){if(sortDue)filtered.sortedByDescending{money(it,"due")} else filtered}
 LaunchedEffect(search,monthFilter,statusFilter,kindFilter,dueOnly,pastDueOnly,sortDue){ledgerLimit=25}
 LaunchedEffect(receiptSearch,historyMonth,historyMethod,historySort){historyLimit=25}
 val historyMatches=rows.flatMap{r->items(r.optJSONArray("payments")?:JSONArray()).map{p->r to p}}.filter{(r,p)->(historyMonth.isBlank()||paymentMonth(p)==historyMonth.trim())&&(historyMethod=="All"||p.optString("method")==historyMethod)&& (r.optString("name").contains(receiptSearch.trim(),true)||p.optString("receipt").contains(receiptSearch.trim(),true))}.let{it}
 val history=when(historySort){"Oldest First"->historyMatches.sortedBy{paymentInstant(it.second)?:Instant.MIN};"Highest Amount"->historyMatches.sortedByDescending{money(it.second,"amount")};"Student Name"->historyMatches.sortedBy{it.first.optString("name").lowercase()};else->historyMatches.sortedByDescending{paymentInstant(it.second)?:Instant.MIN}}
 Row{TextButton(onClick={historyMode=false}){Text(if(!historyMode)"• Fee Ledger" else "Fee Ledger")};TextButton(enabled=pending==null&&charge.isEmpty()&&!busy,onClick={historyMode=true}){Text(if(historyMode)"• Payment History" else "Payment History")}}
 if(admin&&!demo){
 val currentMonth=YearMonth.now(ZoneId.of("Asia/Kolkata")).toString()
 val collected=remember(rows,currentMonth){rows.flatMap{r->items(r.optJSONArray("payments")?:JSONArray())}.filter{paymentMonth(it)==currentMonth}}
 val monthCharges=remember(rows,currentMonth){rows.filter{it.optString("period").take(7)==currentMonth}}
 Card(Modifier.fillMaxWidth()){Column(Modifier.padding(10.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
 Text("Monthly Accounts • $currentMonth",style=MaterialTheme.typography.titleMedium)
 ModuleMetrics(listOf(Triple("Collected This Month",formatted(collected.fold(BigDecimal.ZERO){a,p->a+money(p,"amount")}),AttendanceAccent),Triple("Current Fee Dues",formatted(monthCharges.fold(BigDecimal.ZERO){a,r->a+money(r,"due")}),FeeAccent)))
 Text("${collected.size} Payments • ${monthCharges.count{money(it,"due")>BigDecimal.ZERO}} Outstanding Charges",style=MaterialTheme.typography.bodySmall)
 Text("Collection by payment date (IST); dues by fee month. Loaded records only.",style=MaterialTheme.typography.bodySmall)
 Row{TextButton(enabled=!busy&&pending==null&&charge.isEmpty(),onClick={historyMonth=currentMonth;historyMode=true}){Text("Collections")};TextButton(enabled=!busy&&pending==null&&charge.isEmpty(),onClick={monthFilter=currentMonth;statusFilter="All";kindFilter="All";search="";dueOnly=true;pastDueOnly=false;historyMode=false}){Text("Monthly Dues")}}
 }}
 }
 if(admin){TextButton(enabled=!busy,onClick={analytics=!analytics}){Text(if(analytics) "Hide Financial Analytics" else "Financial Analytics")}}
 if(admin&&analytics){
 val allPayments=rows.flatMap{r->items(r.optJSONArray("payments")?:JSONArray())}
 val current=YearMonth.now(ZoneId.of("Asia/Kolkata"))
 val months=(0L..5L).map{current.minusMonths(it).toString()}.reversed()
 val monthly=months.map{m->m to allPayments.filter{paymentMonth(it)==m}.fold(BigDecimal.ZERO){a,p->a+money(p,"amount")}}
 val peak=monthly.maxOfOrNull{it.second}?:BigDecimal.ZERO
 Card(Modifier.fillMaxWidth()){Column(Modifier.padding(10.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
 Text("Financial Analytics",style=MaterialTheme.typography.titleLarge)
 Text("Loaded Records • Payment Dates in IST",style=MaterialTheme.typography.bodySmall)
 ModuleMetrics(listOf(Triple("Total Collection","₹${allPayments.fold(BigDecimal.ZERO){a,p->a+money(p,"amount")}}",AttendanceAccent),Triple("Outstanding","₹${rows.fold(BigDecimal.ZERO){a,r->a+money(r,"due")}}",FeeAccent)))
 Text("Last Six Months",style=MaterialTheme.typography.titleMedium)
 monthly.forEach{(m,total)->
 Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text(m);Text("₹$total")}
 LinearProgressIndicator(progress={if(peak.signum()>0)(total.toDouble()/peak.toDouble()).toFloat().coerceIn(0f,1f) else 0f},modifier=Modifier.fillMaxWidth())
 }
 Text("Payment Methods • This Month",style=MaterialTheme.typography.titleMedium)
 val thisMonth=allPayments.filter{paymentMonth(it)==current.toString()}
 listOf("Cash","UPI","Bank").forEach{m->val matching=thisMonth.filter{it.optString("method")==m};Text("$m: ₹${matching.fold(BigDecimal.ZERO){a,p->a+money(p,"amount")}} (${matching.size} Payments)")}
 Text("Highest Outstanding Charges",style=MaterialTheme.typography.titleMedium)
 rows.filter{money(it,"due")>BigDecimal.ZERO}.sortedByDescending{money(it,"due")}.take(10).forEach{r->Text("${r.optString("name")} • ${r.optString("period")} • ₹${money(r,"due")}")}
 }}
 }
 if(historyMode){
 Text("Payment History",style=MaterialTheme.typography.titleMedium)
 OutlinedTextField(receiptSearch,{receiptSearch=it},label={Text("Student or Receipt Number")},singleLine=true,modifier=Modifier.fillMaxWidth(),shape=androidx.compose.foundation.shape.RoundedCornerShape(androidx.compose.ui.unit.Dp(12f)))
 OutlinedTextField(historyMonth,{historyMonth=it},label={Text("Payment Month (YYYY-MM, IST)")},singleLine=true,isError=historyMonth.isNotBlank()&&runCatching{YearMonth.parse(historyMonth.trim())}.isFailure,modifier=Modifier.fillMaxWidth(),shape=androidx.compose.foundation.shape.RoundedCornerShape(androidx.compose.ui.unit.Dp(12f)))
 Row{TextButton(onClick={historyMonth=YearMonth.now(ZoneId.of("Asia/Kolkata")).toString()}){Text("This Month")};TextButton(onClick={historyMonth=YearMonth.now(ZoneId.of("Asia/Kolkata")).minusMonths(1).toString()}){Text("Last Month")}}
 FeeChoice("Payment Method",listOf("All","Cash","UPI","Bank").map{it to it},historyMethod,!busy){historyMethod=it}
 FeeChoice("Sort By",listOf("Newest First","Oldest First","Highest Amount","Student Name").map{it to it},historySort,!busy){historySort=it}
 TextButton(onClick={historyMonth="";historyMethod="All";receiptSearch="";historySort="Newest First"}){Text("Reset History Filters")}
 Text("${history.size} payments • Received ₹${history.fold(BigDecimal.ZERO){a,p->a+money(p.second,"amount")}}")
 Text("By payment date; loaded records only",style=MaterialTheme.typography.bodySmall)
 if(!demo) FinancialPdfExport("Payment History", listOf("Payment Month: ${historyMonth.ifBlank{"All"}} • Method: $historyMethod", "Search: ${receiptSearch.ifBlank{"All"}}", "Received: INR ${history.fold(BigDecimal.ZERO){a,p->a+money(p.second,"amount")}}") + history.groupBy{it.second.optString("method")}.map{(m,ps)->"$m: INR ${ps.fold(BigDecimal.ZERO){a,p->a+money(p.second,"amount")}}"}, history.map{(r,p)->listOf(r.optString("name"),p.optString("receipt"),p.optString("date"),p.optString("method"),"INR ${money(p,"amount")}").joinToString(" | ")},busy,recordLabel="Payment records")
 if(history.isEmpty()&&!busy&&!demo)Text("No matching payments")
 history.take(historyLimit).forEach{(r,p)->key(p.optString("receipt")){Card(Modifier.fillMaxWidth()){Column(Modifier.padding(12.dp)){ModuleRecord(r.optString("name"),p.optString("receipt"),FeeAccent);ModuleTag(p.optString("method"),AttendanceAccent);Text("Fee Month: ${r.optString("period")}");Text("${p.optString("receipt")} • ₹${p.optString("amount")}");Text("${p.optString("method")} • ${p.optString("date")}");ReceiptExport(r,p,contact=receiptContact)}}}}
 if(history.size>historyLimit)TextButton(onClick={historyLimit+=25}){Text("Show More Payments (${history.size-historyLimit} remaining)")}
 }else{
 Card(Modifier.fillMaxWidth()){Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(4.dp)){
 Text("Fee Overview",style=MaterialTheme.typography.titleMedium)
 ModuleMetrics(listOf(Triple("Charges",formatted(scoped.fold(BigDecimal.ZERO){a,r->a+money(r,"amount")}),StudentAccent),Triple("Discount",formatted(scoped.fold(BigDecimal.ZERO){a,r->a+money(r,"discount")}),TeacherAccent),Triple("Received",formatted(scoped.fold(BigDecimal.ZERO){a,r->a+money(r,"paid")}),AttendanceAccent),Triple("Outstanding",formatted(scoped.fold(BigDecimal.ZERO){a,r->a+money(r,"due")}),FeeAccent)))
 Text("Previous Month Dues: ₹${scoped.filter{pastDue(it)}.fold(BigDecimal.ZERO){a,r->a+money(r,"due")}}")
 ModuleMetrics(listOf(Triple("Paid",scoped.count{status(it)=="Paid"}.toString(),AttendanceAccent),Triple("Partial",scoped.count{status(it)=="Partial"}.toString(),FeeAccent),Triple("Unpaid",scoped.count{status(it)=="Unpaid"}.toString(),GuardianAccent)))
 Text("Totals by fee month, not payment date; loaded records only",style=MaterialTheme.typography.bodySmall)
 }}
 OutlinedTextField(search,{search=it},label={Text("Search Student")},singleLine=true,modifier=Modifier.fillMaxWidth(),enabled=!busy,shape=androidx.compose.foundation.shape.RoundedCornerShape(androidx.compose.ui.unit.Dp(12f)))
 OutlinedTextField(monthFilter,{monthFilter=it},label={Text("Fee Month (YYYY-MM)")},singleLine=true,isError=!validMonth,modifier=Modifier.fillMaxWidth(),enabled=!busy,shape=androidx.compose.foundation.shape.RoundedCornerShape(androidx.compose.ui.unit.Dp(12f)))
 Row{TextButton(enabled=!busy,onClick={monthFilter=YearMonth.now().toString()}){Text("This Month")};TextButton(enabled=!busy,onClick={monthFilter=YearMonth.now().minusMonths(1).toString()}){Text("Last Month")}}
 FeeChoice("Fee Type",listOf("All","Monthly","Admission").map{it to it},kindFilter,!busy){kindFilter=it}
 FeeChoice("Payment Status",listOf("All","Paid","Partial","Unpaid").map{it to it},statusFilter,!busy){statusFilter=it}
 Row{FilterChip(selected=dueOnly,onClick={dueOnly=!dueOnly},label={Text("Due Only")});Spacer(Modifier.width(8.dp));FilterChip(selected=sortDue,onClick={sortDue=!sortDue},label={Text("Highest Due")})}
 FilterChip(selected=pastDueOnly,onClick={pastDueOnly=!pastDueOnly},label={Text("Previous Month Dues")})
 TextButton(enabled=!busy,onClick={search="";monthFilter="";statusFilter="All";kindFilter="All";dueOnly=false;sortDue=false;pastDueOnly=false}){Text("Reset Filters")}

 if(admin&&!demo){
 ModuleSection("Create Fee Charge","Select a student and enter the fee details")
 FeeChoice("Student",students.map{it.getString("id") to it.getString("name")},student,!busy){student=it;amount=students.first{r->r.getString("id")==it}.optString("monthly_fee")}
 FeeChoice("Type",listOf("Monthly","Admission").map{it to it},kind,!busy){kind=it}
 OutlinedTextField(period,{period=it},label={Text("Fee Month (YYYY-MM)")},enabled=!busy,singleLine=true,modifier=Modifier.fillMaxWidth(),shape=androidx.compose.foundation.shape.RoundedCornerShape(androidx.compose.ui.unit.Dp(12f)))
 OutlinedTextField(amount,{amount=it},label={Text("Amount (INR)")},enabled=!busy,singleLine=true,modifier=Modifier.fillMaxWidth(),keyboardOptions=androidx.compose.foundation.text.KeyboardOptions(keyboardType=androidx.compose.ui.text.input.KeyboardType.Decimal),shape=androidx.compose.foundation.shape.RoundedCornerShape(androidx.compose.ui.unit.Dp(12f)))
 OutlinedTextField(discount,{discount=it},label={Text("Discount / Scholarship")},enabled=!busy,singleLine=true,modifier=Modifier.fillMaxWidth(),keyboardOptions=androidx.compose.foundation.text.KeyboardOptions(keyboardType=androidx.compose.ui.text.input.KeyboardType.Decimal),shape=androidx.compose.foundation.shape.RoundedCornerShape(androidx.compose.ui.unit.Dp(12f)))
 Button(enabled=!busy&&student.isNotBlank()&&runCatching{YearMonth.parse(period);val a=BigDecimal(amount);val d=BigDecimal(discount);a>BigDecimal.ZERO&&d>=BigDecimal.ZERO&&d<=a&&a.scale()<=2&&d.scale()<=2}.getOrDefault(false),onClick={task{call("fee_create",JSONObject().put("p_student",student).put("p_period",YearMonth.parse(period).atDay(1).toString()).put("p_kind",kind).put("p_amount",amount).put("p_discount",discount));refresh();msg="Charge saved"}}){Text("Create Charge")}
 if(charge.isNotEmpty()||pending!=null){ModuleSection("Record Payment","Review the outstanding balance before collecting")
 val selectedCharge=rows.firstOrNull{it.optString("id")==charge}
 val due=selectedCharge?.let{money(it,"due")}?:BigDecimal.ZERO
 Text("${selectedCharge?.optString("name").orEmpty()} • Outstanding ₹$due")
 val validPayment=runCatching{val p=BigDecimal(payment);p>BigDecimal.ZERO&&p<=due&&p.scale()<=2}.getOrDefault(false)
 if(pending==null&&!validPayment)Text("Enter a positive amount no greater than the outstanding balance",color=MaterialTheme.colorScheme.error)
 Row(horizontalArrangement=Arrangement.spacedBy(4.dp)){
 TextButton(enabled=!busy&&pending==null,onClick={payment=due.toPlainString()}){Text("Pay Full Balance")}
 TextButton(enabled=!busy&&pending==null,onClick={charge="";payment=""}){Text("Cancel Collection")}
 }

 OutlinedTextField(payment,{payment=it},label={Text("Payment Amount (INR)")},enabled=!busy&&pending==null,singleLine=true,modifier=Modifier.fillMaxWidth(),keyboardOptions=androidx.compose.foundation.text.KeyboardOptions(keyboardType=androidx.compose.ui.text.input.KeyboardType.Decimal),shape=androidx.compose.foundation.shape.RoundedCornerShape(androidx.compose.ui.unit.Dp(12f)))
 FeeChoice("Method",listOf("Cash","UPI","Bank").map{it to it},method,!busy&&pending==null){method=it}
 Button(enabled=!busy&&(pending!=null||validPayment),onClick={confirmPayment=pending?:JSONObject().put("p_id",paymentId).put("p_charge",charge).put("p_amount",payment).put("p_method",method)}){Text(if(pending==null)"Review Payment" else "Retry Same Payment")}
 if(pending!=null)Text("Payment result uncertain. Retry the same request before leaving this screen.",color=MaterialTheme.colorScheme.error)
 confirmPayment?.let{data->AlertDialog(onDismissRequest={confirmPayment=null},title={Text("Confirm Payment")},text={Text("Collect ₹${data.optString("p_amount")} via ${data.optString("p_method")}?")},confirmButton={TextButton(onClick={confirmPayment=null;pending=data;task{call("fee_pay",data);pending=null;paymentId=UUID.randomUUID().toString();charge="";payment="";try{refresh();val match=rows.flatMap{r->items(r.optJSONArray("payments")?:JSONArray()).map{p->r to p}}.firstOrNull{it.second.optString("receipt").equals("IA-"+data.optString("p_id"),true)};newReceipt=match;msg="Payment recorded"}catch(e:CancellationException){throw e}catch(e:Exception){msg="Payment recorded. Refresh to see the updated balance."}}}){Text("Confirm")}},dismissButton={TextButton(onClick={confirmPayment=null}){Text("Cancel")}})}
 }
 }

 Text("Showing ${minOf(visible.size,ledgerLimit)} of ${visible.size} matching charges (${rows.size} loaded)")
 if(!demo) FinancialPdfExport("Fee Ledger",listOf("Fee Month: ${monthFilter.ifBlank{"All"}} • Type: $kindFilter • Status: $statusFilter","Search: ${search.ifBlank{"All"}} • Due Only: $dueOnly • Previous Dues: $pastDueOnly","Charges: INR ${visible.fold(BigDecimal.ZERO){a,r->a+money(r,"amount")}}","Discount / Scholarship: INR ${visible.fold(BigDecimal.ZERO){a,r->a+money(r,"discount")}}","Received: INR ${visible.fold(BigDecimal.ZERO){a,r->a+money(r,"paid")}}","Outstanding: INR ${visible.fold(BigDecimal.ZERO){a,r->a+money(r,"due")}}"),visible.map{r->"${r.optString("name")} | ${r.optString("period")} | ${r.optString("kind")} | Fee ${money(r,"amount")} | Discount ${money(r,"discount")} | Paid ${money(r,"paid")} | Due ${money(r,"due")}"},busy,recordLabel="Fee charges")
 if(visible.isEmpty()&&!busy&&!demo)Text("No matching fee charges")
 visible.take(ledgerLimit).forEach{r->Card(Modifier.fillMaxWidth()){Column(Modifier.padding(12.dp)){ModuleTag(status(r),when(status(r)){"Paid"->AttendanceAccent;"Partial"->FeeAccent;else->GuardianAccent});if(pastDue(r))Text("Previous Month Due",color=MaterialTheme.colorScheme.error);Text("${r.optString("name")} • ${r.optString("period")} • ${r.optString("kind")}");Text("Fee ${formatted(money(r,"amount"))} | Discount ${formatted(money(r,"discount"))}");Text("Paid ${formatted(money(r,"paid"))} | Due ${formatted(money(r,"due"))}");if(admin&&money(r,"due")>BigDecimal.ZERO)TextButton(onClick={val clipboard=context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager;clipboard.setPrimaryClip(android.content.ClipData.newPlainText("Fee reminder","INNOVA ACADEMY: Fee reminder for ${r.optString("name")}, ${r.optString("period").take(7)}. Outstanding balance: ₹${money(r,"due")}. Please contact the academy for payment."));msg="Reminder copied"}){Text("Copy Fee Reminder")};if(admin&&money(r,"due")>BigDecimal.ZERO)TextButton(enabled=!busy&&pending==null,onClick={charge=r.getString("id");payment=r.optString("due")}){Text("Collect payment")};items(r.optJSONArray("payments")?:JSONArray()).forEach{p->Text("${shortDisplayId(p.optString("receipt"))}\n${formatted(money(p,"amount"))} • ${p.optString("method")} • ${displayPaymentDate(p.optString("date"))}",style=MaterialTheme.typography.bodySmall);key(p.optString("receipt")){ReceiptExport(r,p,contact=receiptContact)}}}}}
 if(visible.size>ledgerLimit)TextButton(onClick={ledgerLimit+=25}){Text("Show More Charges (${visible.size-ledgerLimit} remaining)")}
 }
 newReceipt?.let{(r,p)->ReceiptExport(r,p,true,receiptContact){newReceipt=null}}
 TextButton(enabled=!busy&&!demo,onClick={task{refresh()}}){Text("Refresh")}
 if(busy)LinearProgressIndicator(Modifier.fillMaxWidth());if(msg.isNotBlank())Text(msg);OutlinedButton(enabled=!busy&&pending==null,onClick=close){Text("Close")}
}
@Composable private fun FeeChoice(label:String,items:List<Pair<String,String>>,selected:String,enabled:Boolean,choose:(String)->Unit){ModulePicker(label,items,selected,enabled,choose)}
