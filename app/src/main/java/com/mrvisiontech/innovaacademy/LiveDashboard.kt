package com.mrvisiontech.innovaacademy

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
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
 val online = rememberValidatedNetwork()
 val account = remember(token) { runCatching { JSONObject(String(android.util.Base64.decode(token.split(".")[1],android.util.Base64.URL_SAFE or android.util.Base64.NO_WRAP),Charsets.UTF_8)).getString("sub") }.getOrDefault(token) }
 var data by remember(role,host,account){mutableStateOf<JSONObject?>(null)}
 var cached by remember(role,host,account){mutableStateOf(false)}
 var busy by remember(role,host,account){mutableStateOf(true)}
 var failed by remember(role,host,account){mutableStateOf(false)}
 var refresh by remember{mutableIntStateOf(0)}
 val owner=LocalLifecycleOwner.current
 var foreground by remember(owner){mutableStateOf(owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))}
 var lastSync by remember(role,host,account){mutableStateOf<Long?>(null)}
 DisposableEffect(owner){
  val observer=LifecycleEventObserver{_,_->foreground=owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)}
  owner.lifecycle.addObserver(observer)
  onDispose{owner.lifecycle.removeObserver(observer)}
 }
 LaunchedEffect(role,host,token,refresh,foreground,online){
  if(!foreground || token.isBlank()){busy=false;return@LaunchedEffect}
  if(data==null){
   withContext(Dispatchers.IO){cache.read(host,role,token)}?.let { data=it.getJSONObject("metrics");lastSync=it.getLong("time");cached=true }
  }
  if(!online){busy=false;cached=data!=null;failed=false;return@LaunchedEffect}
  var failures=0
  while(isActive){
   busy=true;failed=false
   try{
    data=withContext(Dispatchers.IO){JSONObject(api("/rest/v1/rpc/academy_dashboard","{}"))}
    val now=System.currentTimeMillis()
    lastSync=now;cached=false;failures=0
    data?.let{metrics->withContext(Dispatchers.IO){cache.save(host,role,token,metrics,now)}}
   }catch(e:CancellationException){throw e}catch(e:Exception){
    failed=true;cached=data!=null;failures=(failures+1).coerceAtMost(4)
    if(e is HttpFailure && e.status in listOf(401,403)){data=null;lastSync=null;cached=false;withContext(Dispatchers.IO){cache.clear()};return@LaunchedEffect}
   }finally{busy=false}
   delay(if(failed) (30000L shl (failures-1).coerceAtLeast(0)).coerceAtMost(240000L) else 120000L)
  }
 }
 Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=androidx.compose.ui.Alignment.CenterVertically){Text(tr("লাইভ তথ্য","Live Overview"),style=MaterialTheme.typography.titleMedium);TextButton(onClick={refresh++},enabled=!busy&&foreground&&online){Text(tr("রিফ্রেশ","Refresh"))}}
 Text(if(online) tr("ইন্টারনেট সংযুক্ত","Online") else tr("অফলাইন — সংরক্ষিত তথ্য","Offline — saved data only"),style=MaterialTheme.typography.labelMedium,color=if(online) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)
 if(busy) LinearProgressIndicator(Modifier.fillMaxWidth())
 lastSync?.let{Text(tr("শেষ আপডেট: ","Last Synced: ")+DateFormat.getDateTimeInstance(DateFormat.SHORT,DateFormat.SHORT).format(Date(it)),style=MaterialTheme.typography.labelSmall)}
 if(cached) Text(tr("সংরক্ষিত তথ্য — লাইভ নয়","Cached data — not live"),color=MaterialTheme.colorScheme.tertiary)
 if(failed) AcademyStatus(tr("সংযোগ সমস্যা","Connection Problem"),tr("আপডেট ব্যর্থ। পূর্বের তথ্য পুরোনো হতে পারে।","Sync failed. Previous data may be outdated."),true,if(foreground&&!busy&&online) {{refresh++}} else null)
 data?.let{d->
  val total=listOf("present","late","absent","leave").sumOf{d.optLong(it)}
  val attendance=if(total==0L) "—" else "${((d.optLong("present")+d.optLong("late"))*100.0/total).toInt()}%"
  val metrics=when(role){
   "admin"->listOf(tr("ছাত্রছাত্রী","Students") to d.optString("students","—"),tr("শিক্ষক","Teachers") to d.optString("teachers","—"),tr("উপস্থিতি (মাস)","Attendance (Month)") to attendance,tr("মাসের ফি জমা","Monthly Fees Paid") to (d.optString("paid").toBigDecimalOrNull()?.setScale(2,java.math.RoundingMode.HALF_UP)?.toPlainString()?.let{"₹$it"} ?: "—"))
   "teacher"->listOf(tr("আমার ব্যাচ","My Batches") to d.optString("batches","—"),tr("আজকের ক্লাস","Classes Today") to d.optString("classes","—"))
   "guardian"->listOf(tr("আমার সন্তান","My Children") to d.optString("children","—"),tr("উপস্থিতি (মাস)","Attendance (Month)") to attendance,tr("অসম্পূর্ণ বাড়ির কাজ","Pending Homework") to d.optString("homework","—"))
   else->listOf(tr("উপস্থিতি (মাস)","Attendance (Month)") to attendance,tr("অসম্পূর্ণ বাড়ির কাজ","Pending Homework") to d.optString("homework","—"))
  }
  val accents=if(role=="admin") listOf(Color(0xFF2457B5),Color(0xFF6941C6),Color(0xFF16803C),Color(0xFFB45309)) else listOf(MaterialTheme.colorScheme.primary,rolePalette(role).end)
  metrics.chunked(2).forEachIndexed{rowIndex,pair->Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){pair.forEachIndexed{index,(label,value)->val accent=accents[(rowIndex*2+index)%accents.size];Card(Modifier.weight(1f),colors=CardDefaults.cardColors(containerColor=accent.copy(alpha=0.12f),contentColor=MaterialTheme.colorScheme.onSurface)){Column(Modifier.padding(10.dp),verticalArrangement=Arrangement.spacedBy(3.dp)){if(role=="admin"){ Box(Modifier.size(32.dp).background(accent,RoundedCornerShape(10.dp)),contentAlignment=androidx.compose.ui.Alignment.Center){Icon(when(rowIndex*2+index){0->Icons.Filled.School;1->Icons.Filled.Group;2->Icons.Filled.Assessment;else->Icons.Filled.AccountBalanceWallet},null,tint=Color.White,modifier=Modifier.size(20.dp))};Spacer(Modifier.height(2.dp)) } else { LinearProgressIndicator(progress={1f},modifier=Modifier.width(28.dp),color=accent,trackColor=accent) };Text(value,style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold);Text(label,style=MaterialTheme.typography.labelMedium)}}};if(pair.size==1)Spacer(Modifier.weight(1f))}}
 }
}
