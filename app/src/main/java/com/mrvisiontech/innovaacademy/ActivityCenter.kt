package com.mrvisiontech.innovaacademy

import androidx.compose.foundation.layout.*
import androidx.compose.ui.platform.LocalContext
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.Manifest
import android.os.Build
import android.app.NotificationManager
import android.app.NotificationChannel
import android.app.Notification
import android.app.PendingIntent
import android.content.Intent
import android.content.Context
import android.content.pm.PackageManager
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.math.BigDecimal
import java.time.LocalDate
import java.time.ZoneId
import java.text.DateFormat
import java.util.Date

private data class ActivityItem(val title:String,val detail:String,val target:String,val accent:Color,val noticeId:String?=null,val important:Boolean=false)

@Composable internal fun ActivityCenter(role:String,bn:Boolean,demo:Boolean,open:(String)->Unit,api:(String,String?)->String){
 fun tr(b:String,e:String)=if(bn)b else e
 val context=LocalContext.current
 val prefs=remember(context){context.getSharedPreferences("activity_notifications",Context.MODE_PRIVATE)}
 var alerts by remember {mutableStateOf(prefs.getBoolean("enabled",false))}
 val scope=rememberCoroutineScope()
 val online=rememberValidatedNetwork()
 var marking by remember(role,demo){mutableStateOf(false)}
 var markError by remember(role,demo){mutableStateOf(false)}
 var unreadCount by remember(role,demo){mutableStateOf<Int?>(null)}
 var urgentCount by remember(role,demo){mutableIntStateOf(0)}
 var expanded by remember(role,demo){mutableStateOf(false)}
 val learner=role in listOf("student","guardian")
 val currentApi by rememberUpdatedState(api)
 var entries by remember(role,demo){mutableStateOf(emptyList<ActivityItem>())}
 var errors by remember(role,demo){mutableIntStateOf(0)}
 var busy by remember(role,demo){mutableStateOf(!demo)}
 var synced by remember(role,demo){mutableStateOf<Long?>(null)}
 var refresh by remember(role,demo){mutableIntStateOf(0)}
 LaunchedEffect(role,demo,refresh,online,bn){
  if(demo)return@LaunchedEffect
  if(!online){busy=false;return@LaunchedEffect}
  busy=true
  unreadCount=null;urgentCount=0
  val next=mutableListOf<ActivityItem>()
  var failures=0
  suspend fun source(name:String,body:String="{}",read:(String)->Unit){
   try{val request=currentApi;val raw=withContext(Dispatchers.IO){request("/rest/v1/rpc/$name",body)};read(raw)}
   catch(e:CancellationException){throw e}catch(e:Exception){failures++}
  }
  fun rows(raw:String):List<JSONObject>{val a=JSONArray(raw);return (0 until a.length()).map{a.getJSONObject(it)}}
  val today=LocalDate.now(ZoneId.of("Asia/Kolkata"))
  source("notice_list"){raw->
   val unread=rows(raw).filter{!it.optBoolean("archived")&&!it.optBoolean("is_read")}
   val urgent=unread.count{it.optBoolean("urgent")}
   unreadCount=unread.size;urgentCount=urgent
   unread.sortedByDescending{it.optBoolean("urgent")}.take(5).forEach{r->next.add(ActivityItem(r.optString("title"),if(r.optBoolean("urgent"))tr("জরুরি বিজ্ঞপ্তি","Important Notice") else tr("নতুন বিজ্ঞপ্তি","New Notice"),"Notices",Color(0xFFAD235F),r.getString("id"),r.optBoolean("urgent")))}

  }
  source("exam_list"){raw->
   val upcoming=rows(raw).mapNotNull{r->runCatching{LocalDate.parse(r.getString("exam_day"))}.getOrNull()?.let{r to it}}.filter{(_,day)->!day.isBefore(today)&&!day.isAfter(today.plusDays(7))}.sortedBy{it.second}
   val detail=upcoming.firstOrNull()?.let{(r,day)->"${upcoming.size} • ${r.optString("title")} • $day"}?:tr("আগামী ৭ দিনে নেই","None in the next 7 days")
   next.add(ActivityItem(tr("আসন্ন পরীক্ষা","Upcoming Exams"),detail,when(role){"admin"->"Exams";"teacher"->"Marks Entry";else->"Results"},Color(0xFF925D0A)))
  }
  if(learner){
   source("academy_dashboard"){raw->val d=JSONObject(raw);next.add(ActivityItem(tr("অসম্পূর্ণ বাড়ির কাজ","Pending Homework"),d.getLong("homework").toString(),"Homework",Color(0xFF5145B5)))}
   source("classroom_list",JSONObject().put("p_kind","Homework").toString()){raw->
    val upcoming=rows(raw).mapNotNull{r->
     val day=runCatching{LocalDate.parse(r.optString("deadline"))}.getOrNull()
     val submissions=r.optJSONArray("submissions")
     val pending=submissions!=null && (0 until submissions.length()).any{i->val sub=submissions.optJSONObject(i);sub!=null && sub.isNull("answer") && sub.isNull("submitted_at")}
     if(day!=null && pending && !day.isBefore(today) && !day.isAfter(today.plusDays(7))) r to day else null
    }.sortedBy{it.second}
    if(upcoming.isNotEmpty())next.add(ActivityItem(tr("বাড়ির কাজের সময়সীমা","Homework Deadlines"),"${upcoming.size} • ${upcoming.first().first.optString("title")} • ${upcoming.first().second}","Homework",Color(0xFF5145B5)))
   }
   source("fee_list"){raw->val due=rows(raw).map{it.getString("due").toBigDecimal()}.filter{it>BigDecimal.ZERO};val total=due.fold(BigDecimal.ZERO){a,b->a+b};next.add(ActivityItem(tr("বকেয়া ফি","Outstanding Fees"),"₹${total.toPlainString()} • ${due.size} ${tr("বকেয়া","Open Charges")}","Fees",Color(0xFF9A4C08)))}
  }
  entries=next.toList();errors=failures;synced=System.currentTimeMillis();busy=false
  if(refresh>0 && alerts && failures==0 && next.isNotEmpty()) {
   if(Build.VERSION.SDK_INT<33 || context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)==PackageManager.PERMISSION_GRANTED){
    val manager=context.getSystemService(NotificationManager::class.java)
    manager.createNotificationChannel(NotificationChannel("academy_activity","Academy Activity",NotificationManager.IMPORTANCE_DEFAULT))
    val intent=PendingIntent.getActivity(context,0,Intent(context,MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    val notification=Notification.Builder(context,"academy_activity").setSmallIcon(android.R.drawable.ic_dialog_info).setContentTitle("INNOVA ACADEMY").setContentText(tr("অ্যাক্টিভিটি সেন্টার আপডেট হয়েছে","Activity Center Updated")).setContentIntent(intent).setAutoCancel(true).setVisibility(Notification.VISIBILITY_SECRET).build()
    runCatching { manager.notify(186,notification) }
   }
  }
 }
 val shown=if(demo) listOf(ActivityItem(tr("অপঠিত বিজ্ঞপ্তি","Unread Notices"),"3 • 1 ${tr("জরুরি","Urgent")}","Notices",Color(0xFFAD235F)),ActivityItem(tr("আসন্ন পরীক্ষা","Upcoming Exams"),"2",when(role){"admin"->"Exams";"teacher"->"Marks Entry";else->"Results"},Color(0xFF925D0A)))+(if(learner)listOf(ActivityItem(tr("অসম্পূর্ণ বাড়ির কাজ","Pending Homework"),"2","Homework",Color(0xFF5145B5)),ActivityItem(tr("বকেয়া ফি","Outstanding Fees"),"₹500","Fees",Color(0xFF9A4C08)))else emptyList()) else entries
 Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=androidx.compose.ui.Alignment.CenterVertically){
  Row(verticalAlignment=androidx.compose.ui.Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
   Text(tr("অ্যাক্টিভিটি সেন্টার","Activity Center"),style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.Bold)
   (if(demo)3 else unreadCount)?.let{count->if(count>0)Badge{Text(count.toString())}}
  }
  if(!demo)TextButton(onClick={refresh++},enabled=!busy&&!marking&&online){Text(tr("রিফ্রেশ","Refresh"))}
 }
 if(demo)Text(tr("নমুনা তথ্য","Demo Data"),style=MaterialTheme.typography.labelSmall)
 if(!demo&&!online)Text(tr("অফলাইন — আগের তথ্য","Offline — previous information"),color=MaterialTheme.colorScheme.error)
 if(busy||marking)LinearProgressIndicator(Modifier.fillMaxWidth())
 if(errors>0||markError)Text(tr("কিছু তথ্য আপডেট হয়নি। আবার রিফ্রেশ করুন।","Some information could not be updated. Refresh to retry."),color=MaterialTheme.colorScheme.error)
 synced?.let{Text(tr("শেষ চেষ্টা: ","Last Checked: ")+DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(it)),style=MaterialTheme.typography.labelSmall)}
 if(!demo && unreadCount!=null) TextButton(onClick={open("Notices")}){Text("${unreadCount} ${tr("অপঠিত","Unread Notices")} • $urgentCount ${tr("জরুরি","Urgent")}")}
 val visible=if(expanded)shown else shown.take(4)
 visible.forEach{item->
  Card(modifier=Modifier.fillMaxWidth(),colors=CardDefaults.cardColors(containerColor=item.accent.copy(alpha=.12f),contentColor=MaterialTheme.colorScheme.onSurface)){
   Row(Modifier.padding(8.dp),horizontalArrangement=Arrangement.spacedBy(8.dp),verticalAlignment=androidx.compose.ui.Alignment.CenterVertically){
    Surface(color=item.accent,shape=MaterialTheme.shapes.small,modifier=Modifier.width(4.dp).height(36.dp)){}
    Column(Modifier.weight(1f)){
     if(item.important)Text(tr("জরুরি","Important"),color=MaterialTheme.colorScheme.error,style=MaterialTheme.typography.labelSmall)
     Text(item.title,fontWeight=FontWeight.SemiBold);Text(item.detail,style=MaterialTheme.typography.bodySmall)
     item.noticeId?.let{id->TextButton(enabled=online&&!busy&&!marking,onClick={
      marking=true;markError=false
      scope.launch{try{
       val request=currentApi
       withContext(Dispatchers.IO){request("/rest/v1/rpc/notice_read",JSONObject().put("p_id",id).toString())}
       entries=entries.filterNot{it.noticeId==id};refresh++
      }catch(e:CancellationException){throw e}catch(e:Exception){markError=true}finally{marking=false}}
     }){Text(tr("পড়া হয়েছে","Mark as Read"))}}
    }
    TextButton(onClick={open(item.target)}){Text(tr("খুলুন","Open"))}
   }
  }
 }
 if(shown.size>4)TextButton(onClick={expanded=!expanded}){Text(if(expanded)tr("কম দেখান","Show Less") else tr("সব দেখুন","Show All")+" (${shown.size})")}

 Text(tr("লোড হওয়া তথ্যের ভিত্তিতে; পরীক্ষার দৃশ্যমানতা অ্যাকাউন্টের অনুমতি অনুযায়ী।","Based on loaded records; exam visibility follows account permissions."),style=MaterialTheme.typography.labelSmall)
}

@Composable internal fun NotificationPreferences(bn:Boolean){
 fun tr(b:String,e:String)=if(bn)b else e
 val context=LocalContext.current
 val prefs=remember(context){context.getSharedPreferences("activity_notifications",Context.MODE_PRIVATE)}
 var alerts by remember {mutableStateOf(prefs.getBoolean("enabled",false))}
 val permission=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()){ granted ->
  alerts=granted; prefs.edit().putBoolean("enabled",granted).apply()
 }
 run {
  Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){
   Column(Modifier.weight(1f)){Text(tr("নোটিফিকেশন","Notifications"));Text(tr("ম্যানুয়াল রিফ্রেশের পরে","After Manual Refresh"),style=MaterialTheme.typography.labelSmall)}
   Switch(checked=alerts,onCheckedChange={enabled->
    if(enabled && Build.VERSION.SDK_INT>=33 && context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED) permission.launch(Manifest.permission.POST_NOTIFICATIONS)
    else {alerts=enabled;prefs.edit().putBoolean("enabled",enabled).apply();if(!enabled)context.getSystemService(NotificationManager::class.java).cancel(186)}
   })
  }
 }
}
