package com.mrvisiontech.innovaacademy

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*
import org.json.JSONObject
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.text.DateFormat
import java.util.Date

@Composable internal fun LiveDashboard(role:String,bn:Boolean,token:String,host:String,cache:DashboardCache,api:(String,String?)->String){
 fun tr(b:String,e:String)=if(bn)b else e
 var data by remember(role){mutableStateOf<JSONObject?>(null)}
 var cached by remember(role,host){mutableStateOf(false)}
 var busy by remember(role){mutableStateOf(true)}
 var failed by remember(role){mutableStateOf(false)}
 var refresh by remember{mutableIntStateOf(0)}
 val owner=LocalLifecycleOwner.current
 var foreground by remember(owner){mutableStateOf(owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))}
 var lastSync by remember(role){mutableStateOf<Long?>(null)}
 DisposableEffect(owner){
  val observer=LifecycleEventObserver{_,_->foreground=owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)}
  owner.lifecycle.addObserver(observer)
  onDispose{owner.lifecycle.removeObserver(observer)}
 }
 LaunchedEffect(role,token,refresh,foreground){
  if(!foreground || token.isBlank()){busy=false;return@LaunchedEffect}
  if(data==null){
   cache.read(host,role,token)?.let { data=it.getJSONObject("metrics");lastSync=it.getLong("time");cached=true }
  }
  while(isActive){
   busy=true;failed=false
   try{
    data=withContext(Dispatchers.IO){JSONObject(api("/rest/v1/rpc/academy_dashboard","{}"))}
    val now=System.currentTimeMillis()
    lastSync=now;cached=false
    data?.let{cache.save(host,role,token,it,now)}
   }catch(e:CancellationException){throw e}catch(e:Exception){failed=true}finally{busy=false}
   delay(if(failed) 30000L else 60000L)
  }
 }
 Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text(tr("লাইভ তথ্য","Live Overview"),style=MaterialTheme.typography.titleMedium);TextButton(onClick={refresh++},enabled=!busy&&foreground){Text(tr("রিফ্রেশ","Refresh"))}}
 if(busy) LinearProgressIndicator(Modifier.fillMaxWidth())
 lastSync?.let{Text(tr("শেষ আপডেট: ","Last Synced: ")+DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(it)),style=MaterialTheme.typography.labelSmall)}
 if(cached) Text(tr("সংরক্ষিত তথ্য — লাইভ নয়","Cached data — not live"),color=MaterialTheme.colorScheme.tertiary)
 if(failed) Text(tr("আপডেট ব্যর্থ। পূর্বের তথ্য পুরোনো হতে পারে।","Sync failed. Previous data may be outdated."),color=MaterialTheme.colorScheme.error)
 data?.let{d->
  val total=listOf("present","late","absent","leave").sumOf{d.optLong(it)}
  val attendance=if(total==0L) "—" else "${((d.optLong("present")+d.optLong("late"))*100.0/total).toInt()}%"
  val metrics=when(role){
   "admin"->listOf(tr("ছাত্রছাত্রী","Students") to d.optString("students","—"),tr("শিক্ষক","Teachers") to d.optString("teachers","—"),tr("উপস্থিতি (মাস)","Attendance (Month)") to attendance,tr("মাসের ফি জমা","Paid Against Monthly Charges") to "₹${d.optString("paid","—")}")
   "teacher"->listOf(tr("আমার ব্যাচ","My Batches") to d.optString("batches","—"),tr("আজকের ক্লাস","Classes Today") to d.optString("classes","—"))
   "guardian"->listOf(tr("আমার সন্তান","My Children") to d.optString("children","—"),tr("উপস্থিতি (মাস)","Attendance (Month)") to attendance,tr("অসম্পূর্ণ বাড়ির কাজ","Pending Homework") to d.optString("homework","—"))
   else->listOf(tr("উপস্থিতি (মাস)","Attendance (Month)") to attendance,tr("অসম্পূর্ণ বাড়ির কাজ","Pending Homework") to d.optString("homework","—"))
  }
  metrics.chunked(2).forEach{pair->Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){pair.forEach{(label,value)->OutlinedCard(Modifier.weight(1f)){Column(Modifier.padding(12.dp)){Text(value,style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold);Text(label,style=MaterialTheme.typography.labelMedium)}}};if(pair.size==1)Spacer(Modifier.weight(1f))}}
 }
}
