package com.mrvisiontech.innovaacademy

import android.os.Bundle
import androidx.core.view.WindowCompat
import androidx.compose.ui.platform.LocalView
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.BackHandler
import android.util.Base64
import androidx.compose.foundation.layout.*
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.foundation.ScrollState
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONObject
import java.net.URL
import javax.net.ssl.HttpsURLConnection
import kotlin.concurrent.thread

internal class HttpFailure(val status:Int): java.io.IOException("HTTP $status")
private class SessionRejected: Exception()

class MainActivity : ComponentActivity() {
 override fun onCreate(savedInstanceState: Bundle?) { super.onCreate(savedInstanceState); if(android.os.Build.VERSION.SDK_INT >= 33) setRecentsScreenshotEnabled(false); setContent { Academy() }; thread(name="academy-cache-cleanup") { cleanupStudyTemporaryFiles(cacheDir) } }
 private val prefs by lazy { getSharedPreferences("academy_config", MODE_PRIVATE) }
 @Composable fun Academy() {
  var bn by rememberSaveable { mutableStateOf(prefs.getBoolean("bn",true)) }; var theme by rememberSaveable { mutableStateOf(prefs.getString("theme","System") ?: "System") }; var demoPicker by remember { mutableStateOf(false) }; var config by rememberSaveable { mutableStateOf(false) }; var showPassword by remember { mutableStateOf(false) }; var about by remember { mutableStateOf(false) }; var role by remember { mutableStateOf("") }; var demo by remember { mutableStateOf(false) }
  var endpoint by remember { mutableStateOf(prefs.getString("endpoint", "https://prozuwkcrfnbyodpfvhr.supabase.co").orEmpty().ifBlank { "https://prozuwkcrfnbyodpfvhr.supabase.co" }) }; var key by remember { mutableStateOf(prefs.getString("key", "").orEmpty().ifBlank { BuildConfig.ACADEMY_PUBLIC_KEY }) }; var email by remember { mutableStateOf("") }; var password by remember { mutableStateOf("") }; var error by remember { mutableStateOf("") }; var busy by remember { mutableStateOf(false) }; var selected by remember { mutableStateOf("") }
  var signOutConfirm by remember(role) { mutableStateOf(false) }
  var cacheConfirm by remember(role) { mutableStateOf(false) }
  var securityMessage by remember(role) { mutableStateOf("") }
  var changePassword by remember(role) { mutableStateOf(false) }
  var recoveryMode by remember { mutableStateOf("") }
  var accessToken by remember { mutableStateOf("") }
  val vault = remember { SessionVault(this) }
  val dashboardCache = remember { DashboardCache(this) }
  val routineCache = remember { DashboardCache(this, "routine") }
  val notesCache = remember { DashboardCache(this, "notes") }
  var restoring by remember { mutableStateOf(true) }
  var introFinished by rememberSaveable { mutableStateOf(false) }
  var displayName by remember(role,demo,accessToken) { mutableStateOf("") }
  LaunchedEffect(role,demo,accessToken,endpoint,key) {
   if(role.isEmpty() || demo || accessToken.isBlank()) return@LaunchedEffect
   try {
    displayName=kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
     val uid=java.util.UUID.fromString(JSONObject(String(Base64.decode(accessToken.split(".")[1],Base64.URL_SAFE or Base64.NO_WRAP),Charsets.UTF_8)).getString("sub")).toString()
     org.json.JSONArray(request("${endpoint.trim().trimEnd('/')}/rest/v1/profiles?select=display_name&id=eq.$uid&active=eq.true",key.trim(),accessToken,null)).optJSONObject(0)?.optString("display_name").orEmpty().trim()
    }
   } catch(e:kotlinx.coroutines.CancellationException){throw e} catch(e:Exception){displayName=""}
  }

  var refreshWarning by remember { mutableStateOf("") }
  LaunchedEffect(role, demo, accessToken) {
   if(role.isEmpty() || demo || accessToken.isBlank()) return@LaunchedEffect
   val current = accessToken
   val host = endpoint.trim().trimEnd('/')
   val api = key.trim()
   val expiry = runCatching {
    JSONObject(String(Base64.decode(current.split(".")[1], Base64.URL_SAFE or Base64.NO_WRAP), Charsets.UTF_8)).getLong("exp") * 1000L
   }.getOrDefault(System.currentTimeMillis() + 60000L)
   while (expiry - System.currentTimeMillis() > 120000L) {
    kotlinx.coroutines.delay((expiry - System.currentTimeMillis() - 120000L).coerceIn(1000L, 3600000L))
   }
   kotlinx.coroutines.delay(1000L)
   var retryDelay=30000L
   while(true) {
    try {
     val updated = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
      val saved = vault.read() ?: throw SessionRejected()
      if(saved.getString("host") != host) throw SessionRejected()
      val old = saved.getString("refresh_token")
      val auth = try { JSONObject(request("$host/auth/v1/token?grant_type=refresh_token",api,null,JSONObject().put("refresh_token",old).toString())) }
      catch(ex: HttpFailure) { if(ex.status == 400 || ex.status == 401 || ex.status == 403) throw SessionRejected(); throw ex }
      val token = auth.getString("access_token")
      if(!vault.rotate(host,old,auth.getString("refresh_token"))) throw SessionRejected()
      val uid = java.util.UUID.fromString(auth.getJSONObject("user").getString("id")).toString()
      val profiles = org.json.JSONArray(request("$host/rest/v1/profiles?select=role,active&active=eq.true&id=eq.$uid",api,token,null))
      if(profiles.length()==0) throw SessionRejected()
      val nextRole=profiles.getJSONObject(0).getString("role")
      if(nextRole !in listOf("admin","teacher","student","guardian")) throw SessionRejected()
      Pair(token,nextRole)
     }
     if(role != updated.second) { selected=""; dashboardCache.clear(); routineCache.clear(); notesCache.clear() }
     role=updated.second; accessToken=updated.first; refreshWarning=""
     break
    } catch(ex: kotlinx.coroutines.CancellationException) { throw ex }
      catch(ex: SessionRejected) { vault.clear(); dashboardCache.clear(); routineCache.clear(); notesCache.clear(); accessToken=""; role=""; selected=""; refreshWarning=""; error="Session ended. Please sign in again."; break }
      catch(ex: Exception) { refreshWarning="Session refresh unavailable. Retrying…"; kotlinx.coroutines.delay(retryDelay); retryDelay=(retryDelay*2).coerceAtMost(240000L) }
   }
  }
  LaunchedEffect(Unit) {
   val saved = vault.read()
   if(saved != null) {
    try {
     val result = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
      val host=endpoint.trim().trimEnd('/'); val api=key.trim()
      if(saved.getString("host")!=host) throw SessionRejected()
      val auth=JSONObject(request("$host/auth/v1/token?grant_type=refresh_token",api,null,JSONObject().put("refresh_token",saved.getString("refresh_token")).toString()))
      val token=auth.getString("access_token")
      if(!vault.rotate(host,saved.getString("refresh_token"),auth.getString("refresh_token"))) throw SessionRejected()
      val uid=java.util.UUID.fromString(auth.getJSONObject("user").getString("id")).toString()
      val profiles=org.json.JSONArray(request("$host/rest/v1/profiles?select=role,active&active=eq.true&id=eq.$uid",api,token,null))
      if(profiles.length()==0) throw SessionRejected()
      val profile=profiles.getJSONObject(0).getString("role")
      if(profile !in listOf("admin","teacher","student","guardian")) throw SessionRejected()
      Triple(token,profile,auth.getJSONObject("user").optString("email"))
     }
     accessToken=result.first; role=result.second; email=result.third
    } catch(ex: kotlinx.coroutines.CancellationException) { throw ex } catch(ex: Exception) { if(ex is SessionRejected || (ex is HttpFailure && ex.status in listOf(400,401,403))) vault.clear(); dashboardCache.clear(); routineCache.clear(); notesCache.clear(); error="Session unavailable. Please sign in again or reopen the app to retry." }
   }
   restoring=false
  }
  var confirmExit by remember { mutableStateOf(false) }
  var tab by rememberSaveable { mutableStateOf("Home") }
  var moduleSearch by remember(role,demo) { mutableStateOf("") }
  var recentModules by remember(role,demo) { mutableStateOf(emptyList<String>()) }
  BackHandler { when { confirmExit -> confirmExit=false; about -> about=false; demoPicker -> demoPicker=false; recoveryMode.isNotEmpty() -> recoveryMode=""; selected.isNotEmpty() -> selected=""; config -> config=false; tab=="Modules" && moduleSearch.isNotBlank() -> moduleSearch=""; tab!="Home" -> tab="Home"; else -> confirmExit=true } }
  fun tr(a:String,b:String)=if(bn) a else b
  LaunchedEffect(bn,theme){prefs.edit().putBoolean("bn",bn).putString("theme",theme).apply()}
  fun label(m:String)=if(!bn)m else mapOf("Home" to "হোম","Modules" to "মডিউল","Notices" to "বিজ্ঞপ্তি","Profile" to "প্রোফাইল","Class Routine" to "ক্লাস রুটিন","Attendance" to "উপস্থিতি","Homework" to "বাড়ির কাজ","Study Materials" to "পাঠ্যসামগ্রী","Document Library" to "ডকুমেন্ট লাইব্রেরি","Results" to "ফলাফল","Online MCQ" to "অনলাইন পরীক্ষা","Fees" to "ফি","My Batches" to "আমার ব্যাচ","My Children" to "আমার সন্তান","Attendance Entry" to "উপস্থিতি নথিভুক্ত","Marks Entry" to "নম্বর এন্ট্রি","Teacher Feedback" to "শিক্ষকের মতামত","Admissions" to "ভর্তি","Students" to "ছাত্রছাত্রী","Teachers" to "শিক্ষক","Guardians" to "অভিভাবক","Classes" to "শ্রেণি","Subjects" to "বিষয়","Batches" to "ব্যাচ","Reports" to "রিপোর্ট","ID Cards" to "পরিচয়পত্র","Accounts" to "অ্যাকাউন্ট","Academy Settings" to "প্রতিষ্ঠানের সেটিংস","Exams" to "পরীক্ষা","admin" to "প্রশাসক","student" to "ছাত্র","teacher" to "শিক্ষক","guardian" to "অভিভাবক")[m] ?: m
  val menus = mapOf("student" to listOf("Class Routine","Attendance","Homework","Study Materials","Document Library","Results","Online MCQ","Fees"),"teacher" to listOf("Class Routine","My Batches","Attendance Entry","Homework","Marks Entry","Online MCQ","Study Materials","Document Library"),"guardian" to listOf("Class Routine","My Children","Attendance","Results","Online MCQ","Fees","Homework","Study Materials","Document Library","Teacher Feedback"),"admin" to listOf("Class Routine","Admissions","Students","Teachers","Guardians","Classes","Subjects","Batches","Attendance Entry","Attendance","Fees","Homework","Study Materials","Document Library","Reports","ID Cards","Notices","Accounts","Academy Settings","Exams","Online MCQ"))
  val searchableModules=menus[role].orEmpty()
  LaunchedEffect(role,demo,selected) {
   if(selected in searchableModules) recentModules=(listOf(selected)+recentModules).distinct().take(4)
  }
  val searchTerms=moduleSearch.trim().split(Regex("\\s+")).filter{it.isNotBlank()}
  val matchingModules=searchableModules.filter { m ->
   val aliases=when(m){"Students"->"student directory pupil name id ছাত্র শিক্ষার্থী";"Fees"->"payment receipt dues টাকা রসিদ বেতন";"Admissions"->"enrollment ভর্তি";"Class Routine"->"schedule timetable সময়সূচি";"Document Library"->"pdf files documents ফাইল";"Online MCQ"->"quiz test পরীক্ষা";else->""}
   val haystack="$m ${label(m)} $aliases"
   searchTerms.all{haystack.contains(it,true)}
  }
  val defaultQuick=when(role){"admin"->listOf("Admissions","Attendance Entry","Fees","Notices","Exams","Reports");"teacher"->listOf("Class Routine","Attendance Entry","Homework","Marks Entry");"guardian"->listOf("Attendance","Results","Fees","Homework");else->listOf("Class Routine","Homework","Results","Online MCQ")}
  val quickOptions=(menus[role].orEmpty().filter{it!="Teacher Feedback"}+"Notices").distinct()
  val prefScope="dashboard_${role}_${if(demo) "demo" else "live"}"
  var dashboardLayout by remember(prefScope){mutableStateOf(prefs.getString("${prefScope}_layout","Compact") ?: "Compact")}
  var showActivity by remember(prefScope){mutableStateOf(prefs.getBoolean("${prefScope}_activity",true))}
  var showWelcome by remember(prefScope){mutableStateOf(prefs.getBoolean("${prefScope}_welcome",true))}
  var quick by remember(prefScope){mutableStateOf(prefs.getString("${prefScope}_quick",null)?.split("|")?.filter{it in quickOptions}?.distinct()?.take(8) ?: defaultQuick)}
  val palette=rolePalette(role)
  LaunchedEffect(prefScope,dashboardLayout,showActivity,showWelcome,quick){if(role.isNotEmpty())prefs.edit().putString("${prefScope}_layout",dashboardLayout).putBoolean("${prefScope}_activity",showActivity).putBoolean("${prefScope}_welcome",showWelcome).putString("${prefScope}_quick",quick.joinToString("|")).apply()}
  val dark = theme=="Dark" || (theme=="System" && isSystemInDarkTheme())
  val view=LocalView.current
  val tabScroll = remember(role, demo) { mutableMapOf<String, ScrollState>() }
  val pageAlpha = remember(role, selected, tab) { Animatable(if(role.isEmpty()) 1f else 0.85f) }
  LaunchedEffect(pageAlpha) { pageAlpha.animateTo(1f, tween(150)) }
  SideEffect { WindowCompat.getInsetsController(window,view).isAppearanceLightStatusBars=!dark; WindowCompat.getInsetsController(window,view).isAppearanceLightNavigationBars=!dark }
  MaterialTheme(typography=Typography(titleMedium=androidx.compose.ui.text.TextStyle(fontSize=16.sp,lineHeight=23.sp,fontWeight=FontWeight.SemiBold),bodyMedium=androidx.compose.ui.text.TextStyle(fontSize=14.sp,lineHeight=21.sp),labelSmall=androidx.compose.ui.text.TextStyle(fontSize=11.sp,lineHeight=16.sp)), shapes=Shapes(small=RoundedCornerShape(10.dp),medium=RoundedCornerShape(16.dp),large=RoundedCornerShape(22.dp)), colorScheme=if(dark) darkColorScheme(primary=palette.dark,onPrimary=Color(0xFF171717),primaryContainer=palette.primary,onPrimaryContainer=Color.White,secondaryContainer=palette.primary,onSecondaryContainer=Color.White,surfaceContainer=palette.dark.copy(alpha=0.12f).compositeOver(Color(0xFF141414)),background=Color(0xFF101715),surface=Color(0xFF141C19)) else lightColorScheme(primary=palette.primary,onPrimary=Color.White,primaryContainer=palette.light,onPrimaryContainer=Color(0xFF17231E),secondaryContainer=palette.light,onSecondaryContainer=palette.primary,background=palette.light.copy(alpha=0.35f).compositeOver(Color.White),surface=palette.light.copy(alpha=0.25f).compositeOver(Color.White),surfaceContainer=palette.light)) {
   if(!introFinished) { AcademyAnimatedIntro { introFinished=true }; return@MaterialTheme }
   if(restoring) { AcademySessionLoader(tr("সেশন পুনরুদ্ধার হচ্ছে…","Restoring Session…"), dark); return@MaterialTheme }
   Surface(modifier=Modifier.fillMaxSize()) { Column(Modifier.safeDrawingPadding()) {
    Row(Modifier.fillMaxWidth().padding(horizontal=16.dp,vertical=4.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)){ AcademyBrand(Modifier.size(44.dp)); Column(Modifier.weight(1f)){Text("INNOVA ACADEMY",style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.Bold);Text("Learn • Grow • Succeed",style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant)}; TextButton(onClick={bn=!bn}){Text(if(bn) "EN" else "বাংলা")} }
    key(role,selected,tab) { val scroll = if(role.isNotEmpty() && selected.isEmpty()) remember { tabScroll.getOrPut(tab) { ScrollState(0) } } else rememberScrollState(); Column(Modifier.weight(1f).fillMaxWidth().clipToBounds().graphicsLayer { alpha=pageAlpha.value }.padding(horizontal=16.dp).verticalScroll(scroll).padding(vertical=4.dp),verticalArrangement=Arrangement.spacedBy(6.dp)) {

    
    if(role.isEmpty() && config) Row(horizontalArrangement=Arrangement.spacedBy(4.dp)) { listOf("System","Light","Dark").forEach { t -> FilterChip(selected=theme==t,onClick={theme=t},label={Text(t)}) } }
    if(confirmExit) AlertDialog(onDismissRequest={confirmExit=false},title={Text(tr("অ্যাপ বন্ধ করবেন?","Exit App?"))},text={Text(tr("আপনি কি অ্যাপ থেকে বের হতে চান?","Do you want to close INNOVA ACADEMY?"))},confirmButton={TextButton(onClick={finish()}){Text(tr("বের হন","Exit"))}},dismissButton={TextButton(onClick={confirmExit=false}){Text(tr("বাতিল","Cancel"))}})
    if(about) AlertDialog(onDismissRequest={about=false},title={Text("INNOVA ACADEMY")},text={Column(verticalArrangement=Arrangement.spacedBy(12.dp)){Box(Modifier.fillMaxWidth().background(Brush.linearGradient(listOf(Color(0xFF075985),Color(0xFF006B54))),RoundedCornerShape(20.dp)).padding(20.dp)){Column{AcademyBrand(Modifier.size(88.dp));Text("INNOVA ACADEMY",color=Color.White,fontWeight=FontWeight.Bold);Text("Version ${BuildConfig.VERSION_NAME}",color=Color.White)}};Text("Coaching Management & Learning Platform");HorizontalDivider();Text("Developed by MR VisionTech",fontWeight=FontWeight.Bold);Text("Learn • Grow • Succeed")}},confirmButton={TextButton(onClick={about=false}){Text("OK")}})
    if(role.isEmpty()) {
     Column(Modifier.fillMaxWidth().background(Brush.linearGradient(listOf(Color(0xFF075985),Color(0xFF006B54))),RoundedCornerShape(20.dp)).padding(12.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(6.dp)) {
      Box(Modifier.background(Color.White,RoundedCornerShape(14.dp)).padding(6.dp)){AcademyBrand(Modifier.size(72.dp))}
      Text(tr("স্বাগতম","Welcome Back"),style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.Bold,color=Color.White)
      Text(tr("আপনার অ্যাকাউন্টে প্রবেশ করুন","Sign in to your academy account"),style=MaterialTheme.typography.bodyMedium,color=Color.White)
     }
     Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.End){TextButton(onClick={config=!config}){Icon(Icons.Filled.Settings,null,modifier=Modifier.size(18.dp));Spacer(Modifier.width(6.dp));Text(if(config) tr("সেটিংস বন্ধ করুন","Hide Setup") else tr("সার্ভার সেটআপ","Server Setup"))}}
     if(config) {
     OutlinedTextField(endpoint,{endpoint=it},label={Text("Supabase Project URL")},singleLine=true,modifier=Modifier.fillMaxWidth(),shape=androidx.compose.foundation.shape.RoundedCornerShape(androidx.compose.ui.unit.Dp(12f)))
     OutlinedTextField(key,{key=it},label={Text("Publishable / Anon Key")},singleLine=true,modifier=Modifier.fillMaxWidth(),shape=androidx.compose.foundation.shape.RoundedCornerShape(androidx.compose.ui.unit.Dp(12f)))
     TextButton(onClick={if(Regex("https://[a-zA-Z0-9-]+\\.supabase\\.co").matches(endpoint.trim().trimEnd('/')) && validPublicKey(key.trim())){prefs.edit().putString("endpoint",endpoint.trim().trimEnd('/')).putString("key",key.trim()).apply();config=false}else error="Invalid server configuration"}){Text("Save Configuration")}
     }
     OutlinedTextField(email,{email=it},label={Text(tr("ইমেইল","Email"))},leadingIcon={Icon(Icons.Filled.Email,null)},singleLine=true,modifier=Modifier.fillMaxWidth(),shape=androidx.compose.foundation.shape.RoundedCornerShape(androidx.compose.ui.unit.Dp(12f)))
     OutlinedTextField(password,{password=it},label={Text(tr("পাসওয়ার্ড","Password"))},leadingIcon={Icon(Icons.Filled.Lock,null)},visualTransformation=if(showPassword) VisualTransformation.None else PasswordVisualTransformation(),trailingIcon={IconButton(onClick={showPassword=!showPassword}){Icon(if(showPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,if(showPassword) "Hide Password" else "Show Password")}},singleLine=true,modifier=Modifier.fillMaxWidth(),shape=androidx.compose.foundation.shape.RoundedCornerShape(androidx.compose.ui.unit.Dp(12f)))
     Button(enabled=!busy && email.isNotBlank() && password.isNotBlank() && endpoint.isNotBlank() && key.isNotBlank(),onClick={busy=true;error="";val host=endpoint.trim().trimEnd('/');val api=key.trim();val e=email.trim();val p=password;thread { try {
      require(Regex("https://[a-zA-Z0-9-]+\\.supabase\\.co").matches(host)); require(validPublicKey(api))
      val auth=request("$host/auth/v1/token?grant_type=password",api,null,JSONObject().put("email",e).put("password",p).toString())
      val token=JSONObject(auth).getString("access_token")
      val uid=java.util.UUID.fromString(JSONObject(auth).getJSONObject("user").getString("id")).toString()
      val profile=org.json.JSONArray(request("$host/rest/v1/profiles?select=role,active&active=eq.true&id=eq.$uid",api,token,null)).getJSONObject(0).getString("role")
      require(profile in menus.keys); vault.save(host,JSONObject(auth).getString("refresh_token")); runOnUiThread {prefs.edit().putString("endpoint",host).putString("key",api).apply();accessToken=token;role=profile;demo=false;password="";busy=false}
     } catch(ex:Exception){runOnUiThread{error=safeRequestMessage(ex,"Check configuration, credentials and assigned profile.");busy=false}} }},modifier=Modifier.fillMaxWidth()){Text(if(busy) "Connecting…" else tr("লগইন","Sign In"))}
     Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){
      TextButton(enabled=!busy,onClick={recoveryMode="recovery"}){Text(tr("পাসওয়ার্ড ভুলে গেছেন?","Forgot Password?"))}
      TextButton(enabled=!busy,onClick={recoveryMode="invite"}){Text(tr("অ্যাকাউন্ট চালু করুন","Activate Account"))}
     }
     if(recoveryMode.isNotEmpty()) RecoveryDialog(email,recoveryMode=="invite",{path,token,body,method -> kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO){ request(endpoint.trim().trimEnd('/')+path,key.trim(),token,body,method) } },{recoveryMode=""})
     if(busy) AcademyLoading(tr("সংযোগ হচ্ছে…","Connecting…"))
     if(error.isNotEmpty()) AcademyStatus(tr("লগইন ও সংযোগ","Sign In & Connection"),error,true)
     HorizontalDivider()
     OutlinedButton(enabled=!busy,onClick={demoPicker=true},modifier=Modifier.fillMaxWidth()){Icon(Icons.Filled.PlayArrow,null);Text(tr("নমুনা মোড","Explore Demo"))}
     if(demoPicker) AlertDialog(onDismissRequest={demoPicker=false},title={Text(tr("নমুনা অ্যাকাউন্ট","Demo Account"))},text={Column {Text(tr("বাস্তব তথ্য নয়","No Real Data"));menus.keys.forEach { r -> TextButton(onClick={demoPicker=false;role=r;demo=true;password=""},modifier=Modifier.fillMaxWidth()){Text(r.replaceFirstChar{it.uppercase()})} }}},confirmButton={TextButton(onClick={demoPicker=false}){Text(tr("বাতিল","Cancel"))}})

    } else {
     if(!demo && refreshWarning.isNotEmpty()) AcademyStatus("Session Sync",refreshWarning,true)
     if(selected.isEmpty() && tab!="Profile" && tab!="Notices") {
     Row(Modifier.fillMaxWidth().background(Brush.horizontalGradient(listOf(palette.primary,palette.end)),RoundedCornerShape(16.dp)).padding(12.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)){ Icon(moduleIcon(tab),null,tint=Color.White,modifier=Modifier.size(26.dp)); Text(if(tab=="Home") label(role).replaceFirstChar{it.uppercase()}+tr(" ড্যাশবোর্ড"," Dashboard") else tr("সকল মডিউল","All Modules"),style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.Bold,color=Color.White,modifier=Modifier.weight(1f)) }
     if(tab=="Home") {
      if(showWelcome) Row(Modifier.fillMaxWidth().background(Brush.linearGradient(listOf(palette.primary,palette.end)),RoundedCornerShape(18.dp)).padding(12.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
       Icon(moduleIcon(when(role){"admin"->"Accounts";"teacher"->"Teachers";"guardian"->"Guardians";else->"Students"}),null,tint=Color.White,modifier=Modifier.size(32.dp))
       Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(2.dp)) {
        Text(tr("স্বাগতম","Welcome Back"),color=Color.White,style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.Bold)
        Text(if(demo) tr("নমুনা মোড • বাস্তব তথ্য নয়","Demo Mode • No Real Data") else displayName.ifBlank{email},color=Color.White,style=MaterialTheme.typography.bodyMedium)
       }
      }
      if(demo) { val stats=when(role){"admin"->listOf("Students" to "248","Teachers" to "12","Attendance" to "94%","Collection" to "₹1,24,000");"teacher"->listOf("Batches" to "3","Classes Today" to "2");"guardian"->listOf("Children" to "1","Attendance" to "94%");else->listOf("Attendance" to "94%","Homework Due" to "2")}; stats.chunked(2).forEach { pair -> Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){pair.forEach { (label,value) -> val accent=if(role=="admin") moduleAccent(label) else MaterialTheme.colorScheme.primary; OutlinedCard(Modifier.weight(1f),colors=CardDefaults.outlinedCardColors(containerColor=accent.copy(alpha=if(dark) 0.23f else 0.12f))){Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(4.dp)){Icon(moduleIcon(label),null,tint=if(role=="admin" && dark) Color.White else accent);Text(value,style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold);Text(label,style=MaterialTheme.typography.labelMedium)}}} } }; Text("Illustrative Sample Figures",style=MaterialTheme.typography.labelSmall) }
      if(!demo) LiveDashboard(role,bn,accessToken,endpoint.trim().trimEnd('/'),dashboardCache) { path,body -> request(endpoint.trim().trimEnd('/')+path,key.trim(),accessToken,body) }
      if(showActivity) ActivityCenter(role,bn,demo,{selected=it}) { path,body -> request(endpoint.trim().trimEnd('/')+path,key.trim(),accessToken,body) }
      Text(tr("দ্রুত কাজ","Quick Actions"),style=MaterialTheme.typography.titleMedium)
     }

     if(tab=="Home") OutlinedButton(onClick={moduleSearch="";tab="Modules"},modifier=Modifier.fillMaxWidth()){Icon(Icons.Filled.Search,null);Spacer(Modifier.width(8.dp));Text(tr("মডিউল খুঁজুন","Search Modules"))}
     if(tab=="Modules") OutlinedTextField(moduleSearch,{moduleSearch=it},modifier=Modifier.fillMaxWidth(),singleLine=true,shape=RoundedCornerShape(16.dp),label={Text(tr("মডিউল খুঁজুন","Search Modules"))},leadingIcon={Icon(Icons.Filled.Search,null)},trailingIcon={if(moduleSearch.isNotEmpty()) IconButton(onClick={moduleSearch=""}){Icon(Icons.Filled.Close,tr("খোঁজ মুছুন","Clear Search"))}})
     if(tab=="Modules" && moduleSearch.isBlank() && recentModules.isNotEmpty()) {
      Text(tr("সম্প্রতি ব্যবহৃত","Recent Modules"),style=MaterialTheme.typography.titleMedium)
      recentModules.filter{it in searchableModules}.forEach { m ->
       OutlinedButton(onClick={selected=m},modifier=Modifier.fillMaxWidth(),contentPadding=PaddingValues(horizontal=12.dp,vertical=6.dp)){Icon(moduleIcon(m),null,modifier=Modifier.size(18.dp));Spacer(Modifier.width(8.dp));Text(label(m),modifier=Modifier.weight(1f))}
      }
     }
     if(tab=="Modules" && moduleSearch.isNotBlank()) Text(tr("ফলাফল: ","Results: ")+matchingModules.size,style=MaterialTheme.typography.labelMedium)
     val visible=if(tab=="Home") quick else matchingModules
     if(visible.isEmpty()) AcademyStatus(tr("কোনো মডিউল নেই","No Modules"),if(tab=="Home") tr("প্রোফাইল থেকে দ্রুত কাজ নির্বাচন করুন","Choose Quick Actions in Profile") else tr("অন্য শব্দ দিয়ে খুঁজুন","Try Another Search"),false)
     val groups=if(tab=="Home") listOf("" to visible) else listOf(
       tr("মানুষ ও অ্যাকাউন্ট","People & Accounts") to listOf("Admissions","Students","Teachers","Guardians","Accounts","My Children","My Batches"),
       tr("শিক্ষা","Academics") to listOf("Classes","Subjects","Batches","Class Routine","Homework","Study Materials","Document Library","Teacher Feedback"),
       tr("উপস্থিতি ও পরীক্ষা","Attendance & Exams") to listOf("Attendance Entry","Attendance","Exams","Online MCQ","Marks Entry","Results"),
       tr("অর্থ ও প্রশাসন","Finance & Administration") to listOf("Fees","Reports","ID Cards","Notices","Academy Settings")
     ).let { categories -> categories.map { (name,items)->name to visible.filter{it in items} } + (tr("অন্যান্য","Other") to visible.filter{m->categories.none{m in it.second}}) }
     groups.filter{it.second.isNotEmpty()}.forEach { (heading,modules) ->
     if(heading.isNotEmpty()) Text(heading,style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.SemiBold)
     modules.chunked(if(dashboardLayout=="Comfortable") 1 else 2).forEach { pair -> Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)) { pair.forEach { m -> val accent=if(role=="admin") moduleAccent(m) else palette.primary; Card(onClick={selected=m},modifier=Modifier.weight(1f).heightIn(min=if(dashboardLayout=="Comfortable") 80.dp else 56.dp),colors=CardDefaults.cardColors(containerColor=accent.copy(alpha=if(dark) 0.23f else 0.12f),contentColor=MaterialTheme.colorScheme.onSurface)){Row(Modifier.padding(10.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){Box(Modifier.size(36.dp).background(accent,RoundedCornerShape(12.dp)),contentAlignment=Alignment.Center){Icon(moduleIcon(m),null,tint=Color.White,modifier=Modifier.size(24.dp))};Text(label(m),style=MaterialTheme.typography.bodyMedium,modifier=Modifier.weight(1f))}} }; if(pair.size==1 && dashboardLayout!="Comfortable") Spacer(Modifier.weight(1f)) } }
     }
     if(tab=="Home") OutlinedButton(onClick={tab="Modules"},modifier=Modifier.fillMaxWidth()){Text(tr("সকল মডিউল দেখুন","View All Modules"))}

     }
     if(selected.isNotEmpty()) TextButton(onClick={selected=""}){Text(if(tab=="Modules") tr("‹ মডিউলে ফিরুন","‹ Back to Modules") else tr("‹ ড্যাশবোর্ডে ফিরুন","‹ Back to Dashboard"))}
     if(role=="admin" && selected=="Accounts") {
      InviteAccountPanel(demo) { path,body -> request(endpoint.trim().trimEnd('/')+path,key.trim(),accessToken,body) }
      AccountPanel(demo) { path,body -> request(endpoint.trim().trimEnd('/')+path,key.trim(),accessToken,body) }
     }
     else if(role=="admin" && selected=="Academy Settings") AcademySettingsPanel(demo) { path,body -> request(endpoint.trim().trimEnd('/')+path,key.trim(),accessToken,body) }
     else if(role=="admin" && selected in listOf("Admissions","Students")) CompositionLocalProvider(LocalProfileStorage provides ProfileStorage(endpoint,key,accessToken.orEmpty())) { AdmissionPanel(demo,selected=="Admissions",{selected=""}) { path,body -> request(endpoint.trim().trimEnd('/')+path,key.trim(),accessToken,body) } }
     else if(role=="admin" && selected in listOf("Teachers","Guardians")) key(selected) { CompositionLocalProvider(LocalProfileStorage provides ProfileStorage(endpoint,key,accessToken.orEmpty())) { DirectoryPanel(selected=="Teachers",demo,{selected=""}) { path,body -> request(endpoint.trim().trimEnd('/')+path,key.trim(),accessToken,body) } } }
     else if(role=="admin" && selected in listOf("Classes","Subjects","Batches")) key(selected) { AcademicPanel(selected,demo,{selected=""}) { path,body -> request(endpoint.trim().trimEnd('/')+path,key.trim(),accessToken,body) } }
     else if(selected in listOf("Attendance","Attendance Entry")) key(selected) { AttendancePanel(selected=="Attendance Entry",demo,{selected=""}) { path,body -> request(endpoint.trim().trimEnd('/')+path,key.trim(),accessToken,body) } }
     else if((role=="teacher" && selected=="My Batches") || (role=="guardian" && selected=="My Children")) LinkedPanel(role=="guardian",demo,bn) { path,body -> request(endpoint.trim().trimEnd('/')+path,key.trim(),accessToken,body) }
     else if(selected=="Class Routine") RoutinePanel(role=="admin",demo,{selected=""},routineCache,endpoint.trim().trimEnd('/'),role,accessToken) { path,body -> request(endpoint.trim().trimEnd('/')+path,key.trim(),accessToken,body) }
     else if(role=="admin" && selected=="ID Cards") IdCardPanel(demo) { path,body -> request(endpoint.trim().trimEnd('/')+path,key.trim(),accessToken,body) }
     else if(selected=="Document Library") MaterialsPanel(role,demo,endpoint,key,accessToken) { path,body -> request(endpoint.trim().trimEnd('/')+path,key.trim(),accessToken,body) }
     else if(selected=="Notices") NoticePanel(role,demo) { path,body -> request(endpoint.trim().trimEnd('/')+path,key.trim(),accessToken,body) }
     else if(selected=="Online MCQ") McqPanel(role,demo) { path,body -> request(endpoint.trim().trimEnd('/')+path,key.trim(),accessToken,body) }
     else if(selected in listOf("Exams","Marks Entry","Results")) ExamPanel(role,demo) { path,body -> request(endpoint.trim().trimEnd('/')+path,key.trim(),accessToken,body) }
     else if(role=="admin" && selected=="Reports") ReportsPanel(demo) { path,body -> request(endpoint.trim().trimEnd('/')+path,key.trim(),accessToken,body) }
     else if(selected=="Fees") FeesPanel(role=="admin",demo,{selected=""}) { path,body -> request(endpoint.trim().trimEnd('/')+path,key.trim(),accessToken,body) }
     else if(selected in listOf("Homework","Study Materials")) key(selected) { if(selected=="Study Materials") {
       var materialTab by remember { mutableStateOf(0) }
       Row(Modifier.fillMaxWidth(), horizontalArrangement=Arrangement.spacedBy(8.dp)) {
         FilterChip(selected=materialTab==0,onClick={materialTab=0},label={Text(tr("নোট","Notes"))})
         FilterChip(selected=materialTab==1,onClick={materialTab=1},label={Text(tr("ডকুমেন্ট / আপলোড","Documents / Upload"))})
       }
       if(materialTab==0) ClassroomPanel(selected,role,demo,{selected=""},notesCache,endpoint.trim().trimEnd('/'),accessToken,key.trim()) { path,body -> request(endpoint.trim().trimEnd('/')+path,key.trim(),accessToken,body) }
       else MaterialsPanel(role,demo,endpoint,key,accessToken) { path,body -> request(endpoint.trim().trimEnd('/')+path,key.trim(),accessToken,body) }
     } else ClassroomPanel(selected,role,demo,{selected=""},notesCache,endpoint.trim().trimEnd('/'),accessToken,key.trim()) { path,body -> request(endpoint.trim().trimEnd('/')+path,key.trim(),accessToken,body) } }
     else if(selected.isNotEmpty()) AlertDialog(onDismissRequest={selected=""},title={Text(selected)},text={Text(tr("এই মডিউল পরবর্তী সংস্করণে যুক্ত হবে।","This module is planned for a later release."))},confirmButton={TextButton(onClick={selected=""}){Text("OK")}})
     if(selected.isEmpty() && tab=="Notices") NoticePanel(role,demo) { path,body -> request(endpoint.trim().trimEnd('/')+path,key.trim(),accessToken,body) }

     if(selected.isEmpty() && tab=="Profile") {
      Column(Modifier.fillMaxWidth().background(Brush.horizontalGradient(listOf(palette.primary,palette.end)),RoundedCornerShape(18.dp)).padding(14.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
       Text(tr("প্রোফাইল ও সেটিংস","Profile & Settings"),color=Color.White,style=MaterialTheme.typography.labelLarge)
       Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)){
        Icon(Icons.Filled.AccountCircle,null,tint=Color.White,modifier=Modifier.size(42.dp));Column(Modifier.weight(1f)){
         Text(if(demo) tr("নমুনা অ্যাকাউন্ট","Demo Account") else displayName.ifBlank{email},color=Color.White,style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.Bold)
         if(!demo && displayName.isNotBlank()) Text(email,color=Color.White,style=MaterialTheme.typography.labelSmall)
         Text(label(role).replaceFirstChar{it.uppercase()},color=Color.White,style=MaterialTheme.typography.labelMedium)
        }
       }
      }
     }
     if(selected.isEmpty() && tab=="Profile") {
      SettingsSection(tr("ড্যাশবোর্ড ও থিম","Dashboard & Appearance"),Icons.Filled.Settings){ DashboardPreferencesPanel(bn,palette.name,dashboardLayout,{dashboardLayout=it},theme,{theme=it},showActivity,{showActivity=it},showWelcome,{showWelcome=it},quickOptions,quick,{quick=it},{label(it)},{dashboardLayout="Compact";showActivity=true;showWelcome=true;quick=defaultQuick}) }
      if(!demo) SettingsSection(tr("নোটিফিকেশন","Notifications"),Icons.Filled.Notifications,Color(0xFFB66A10)){NotificationPreferences(bn)}
      SettingsSection(tr("ভাষা","Language"),Icons.Filled.Translate,Color(0xFF7950B5)){Text(tr("ভাষা","Language")); Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){FilterChip(bn,{bn=true},{Text("বাংলা")});FilterChip(!bn,{bn=false},{Text("English")})}}
      SettingsSection(tr("নিরাপত্তা","Security"),Icons.Filled.Lock,Color(0xFF16865A)){
       if(!demo) OutlinedButton(onClick={changePassword=true}){Text(tr("পাসওয়ার্ড পরিবর্তন","Change Password"))}
       OutlinedButton(onClick={cacheConfirm=true}){Text(tr("অফলাইন ক্যাশ পরিষ্কার","Clear Offline Cache"))}
       if(securityMessage.isNotBlank()) Text(securityMessage)
      }
 if(selected.isEmpty() && tab=="Profile") OutlinedButton(onClick={signOutConfirm=true}){Text(tr("লগ আউট","Sign Out"))}
 if(signOutConfirm) AlertDialog(onDismissRequest={signOutConfirm=false},title={Text(tr("লগ আউট?","Sign Out?"))},text={Text(tr("এই ডিভাইসের সেশন ও অফলাইন ক্যাশ পরিষ্কার হবে।","This device's session and offline cache will be cleared."))},confirmButton={TextButton(onClick={signOutConfirm=false;if(!demo){val host=endpoint.trim().trimEnd('/');val api=key.trim();val token=accessToken;vault.clear(); dashboardCache.clear(); routineCache.clear(); notesCache.clear();thread { runCatching { request("$host/auth/v1/logout?scope=local",api,token,"{}") } }};role="";selected="";demo=false;password="";accessToken="";tab="Home"}){Text(tr("লগ আউট","Sign Out"))}},dismissButton={TextButton(onClick={signOutConfirm=false}){Text(tr("বাতিল","Cancel"))}})
 if(cacheConfirm) AlertDialog(onDismissRequest={cacheConfirm=false},title={Text(tr("ক্যাশ পরিষ্কার?","Clear Offline Cache?"))},text={Text(tr("সার্ভারের তথ্য মুছবে না।","Server data will not be deleted."))},confirmButton={TextButton(onClick={dashboardCache.clear();routineCache.clear();notesCache.clear();cacheConfirm=false;securityMessage=tr("অফলাইন ক্যাশ পরিষ্কার হয়েছে।","Offline cache cleared.")}){Text(tr("পরিষ্কার করুন","Clear"))}},dismissButton={TextButton(onClick={cacheConfirm=false}){Text(tr("বাতিল","Cancel"))}})
 if(changePassword && !demo) PasswordChangeDialog(bn,endpoint.trim().trimEnd('/'),key.trim(),accessToken,email,{changePassword=false},{securityMessage=tr("পাসওয়ার্ড পরিবর্তিত হয়েছে।","Password changed.");changePassword=false})

     }
    }; if(role.isEmpty() || tab=="Profile") { HorizontalDivider();TextButton(onClick={about=true}){Text("About • MR VisionTech • v${BuildConfig.VERSION_NAME}")} }
   } }
   if(role.isNotEmpty() && selected.isEmpty()) NavigationBar(containerColor=MaterialTheme.colorScheme.surfaceContainer,tonalElevation=0.dp,windowInsets=WindowInsets(0,0,0,0)) { listOf("Home","Modules","Notices","Profile").forEach { item -> NavigationBarItem(selected=tab==item,onClick={if(tab!=item) tab=item},icon={Icon(moduleIcon(item),null,modifier=Modifier.size(if(tab==item) 24.dp else 22.dp))},label={Text(label(item),style=MaterialTheme.typography.labelSmall,maxLines=1)},colors=NavigationBarItemDefaults.colors(selectedIconColor=MaterialTheme.colorScheme.onSecondaryContainer,selectedTextColor=MaterialTheme.colorScheme.onSurface,indicatorColor=MaterialTheme.colorScheme.secondaryContainer),alwaysShowLabel=true) } }
   } }
  }
 }
 private fun moduleIcon(m:String):ImageVector=when(m){
 "Home"->Icons.Filled.Home; "Modules"->Icons.Filled.Apps; "Profile"->Icons.Filled.AccountCircle; "Notices"->Icons.Filled.Notifications
 "Fees","Collection"->Icons.Filled.AccountBalanceWallet; "Attendance"->Icons.Filled.Assessment; "Attendance Entry"->Icons.Filled.CheckCircle; "Class Routine","Classes Today"->Icons.Filled.DateRange
 "Homework","Homework Due"->Icons.Filled.Assignment; "Study Materials"->Icons.Filled.Book; "Document Library"->Icons.Filled.Folder; "Results","Reports","Marks Entry"->Icons.Filled.BarChart
 "Students"->Icons.Filled.School; "Teachers","Guardians","Children","My Children","Batches","My Batches"->Icons.Filled.Group
 "Academy Settings"->Icons.Filled.Settings; "Admissions"->Icons.Filled.PersonAdd; "Accounts"->Icons.Filled.ManageAccounts; "ID Cards"->Icons.Filled.Badge; "Exams"->Icons.Filled.Quiz; "Online MCQ"->Icons.Filled.Checklist
 "Classes"->Icons.Filled.Class; "Subjects"->Icons.Filled.MenuBook; else->Icons.Filled.Info }

 private fun validPublicKey(key:String):Boolean {
  if(key.startsWith("sb_publishable_")) return true
  return runCatching { JSONObject(String(Base64.decode(key.split(".")[1],Base64.URL_SAFE or Base64.NO_WRAP), Charsets.UTF_8)).optString("role")=="anon" }.getOrDefault(false)
 }
 internal fun request(url:String,key:String,token:String?,body:String?,method:String="POST"):String {
  require(validPublicKey(key)) { "Only public API keys are allowed" }
  val target=URL(url)
  require(target.protocol=="https" && target.host.matches(Regex("[a-zA-Z0-9-]+\\.supabase\\.co")) && target.userInfo==null && target.port==-1)
  val c=target.openConnection() as HttpsURLConnection
  try { c.instanceFollowRedirects=false;c.useCaches=false;c.connectTimeout=15000;c.readTimeout=20000;c.setRequestProperty("Cache-Control","no-store");c.setRequestProperty("apikey",key);if(token!=null)c.setRequestProperty("Authorization","Bearer $token");if(body!=null){c.requestMethod=method;c.doOutput=true;c.setRequestProperty("Content-Type","application/json");c.outputStream.use{it.write(body.toByteArray())}};val status=c.responseCode;if(status !in 200..299) throw HttpFailure(status);return c.inputStream.use { readBoundedBytes(it, 8 * 1024 * 1024).toString(Charsets.UTF_8) } } finally {c.disconnect()}
 }
}

private fun moduleAccent(m:String):Color = when(m){
 "Students"->Color(0xFF2457B5)
 "Admissions"->Color(0xFF007C91)
 "Homework"->Color(0xFF8051B5)
 "Teachers"->Color(0xFF6941C6)
 "Notices"->Color(0xFFB43E48)
 "Guardians"->Color(0xFFBE185D)
 "Fees","Collection"->Color(0xFFB45309)
 "Document Library"->Color(0xFF087C70)
 "Study Materials"->Color(0xFF007C91)
 "Online MCQ"->Color(0xFF5145B5)
 "Exams","Results","Marks Entry"->Color(0xFF925D0A)
 "Attendance","Attendance Entry"->Color(0xFF16803C)
 "Accounts","Academy Settings"->Color(0xFF475569)
 "Classes"->Color(0xFF2457B5)
 "Subjects"->Color(0xFF7950B5)
 "Batches"->Color(0xFF087C70)
 "Class Routine"->Color(0xFF126C85)
 "ID Cards"->Color(0xFF5145B5)
 else->Color(0xFF087C70)
}
