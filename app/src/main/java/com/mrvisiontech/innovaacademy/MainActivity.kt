package com.mrvisiontech.innovaacademy

import android.os.Bundle
import androidx.core.view.WindowCompat
import androidx.compose.ui.platform.LocalView
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.BackHandler
import android.util.Base64
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import org.json.JSONObject
import java.net.URL
import javax.net.ssl.HttpsURLConnection
import kotlin.concurrent.thread

internal class HttpFailure(val status:Int): java.io.IOException("HTTP $status")
private class SessionRejected: Exception()

class MainActivity : ComponentActivity() {
 override fun onCreate(savedInstanceState: Bundle?) { super.onCreate(savedInstanceState); setContent { Academy() } }
 private val prefs by lazy { getSharedPreferences("academy_config", MODE_PRIVATE) }
 @Composable fun Academy() {
  var bn by rememberSaveable { mutableStateOf(prefs.getBoolean("bn",true)) }; var theme by rememberSaveable { mutableStateOf(prefs.getString("theme","System") ?: "System") }; var demoPicker by remember { mutableStateOf(false) }; var config by rememberSaveable { mutableStateOf(false) }; var showPassword by remember { mutableStateOf(false) }; var about by remember { mutableStateOf(false) }; var role by remember { mutableStateOf("") }; var demo by remember { mutableStateOf(false) }
  var endpoint by remember { mutableStateOf(prefs.getString("endpoint", "https://prozuwkcrfnbyodpfvhr.supabase.co").orEmpty().ifBlank { "https://prozuwkcrfnbyodpfvhr.supabase.co" }) }; var key by remember { mutableStateOf(prefs.getString("key", "").orEmpty().ifBlank { BuildConfig.ACADEMY_PUBLIC_KEY }) }; var email by remember { mutableStateOf("") }; var password by remember { mutableStateOf("") }; var error by remember { mutableStateOf("") }; var busy by remember { mutableStateOf(false) }; var selected by remember { mutableStateOf("") }
  var recoveryMode by remember { mutableStateOf("") }
  var accessToken by remember { mutableStateOf("") }
  val vault = remember { SessionVault(this) }
  val dashboardCache = remember { DashboardCache(this) }
  var restoring by remember { mutableStateOf(true) }
  var refreshWarning by remember { mutableStateOf("") }
  LaunchedEffect(role, demo, accessToken) {
   if(role.isEmpty() || demo || accessToken.isBlank()) return@LaunchedEffect
   val current = accessToken
   val host = endpoint.trim().trimEnd('/')
   val api = key.trim()
   val expiry = runCatching {
    JSONObject(String(Base64.decode(current.split(".")[1], Base64.URL_SAFE or Base64.NO_WRAP), Charsets.UTF_8)).getLong("exp") * 1000L
   }.getOrDefault(System.currentTimeMillis() + 60000L)
   kotlinx.coroutines.delay((expiry - System.currentTimeMillis() - 120000L).coerceIn(1000L, 3600000L))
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
     if(role != updated.second) { selected=""; dashboardCache.clear() }
     role=updated.second; accessToken=updated.first; refreshWarning=""
     break
    } catch(ex: kotlinx.coroutines.CancellationException) { throw ex }
      catch(ex: SessionRejected) { vault.clear(); dashboardCache.clear(); accessToken=""; role=""; selected=""; refreshWarning=""; error="Session ended. Please sign in again."; break }
      catch(ex: Exception) { refreshWarning="Session refresh unavailable. Retrying…"; kotlinx.coroutines.delay(30000L) }
   }
  }
  LaunchedEffect(Unit) {
   val saved = vault.read()
   if(saved != null) {
    try {
     val result = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
      val host=endpoint.trim().trimEnd('/'); val api=key.trim()
      require(saved.getString("host")==host)
      val auth=JSONObject(request("$host/auth/v1/token?grant_type=refresh_token",api,null,JSONObject().put("refresh_token",saved.getString("refresh_token")).toString()))
      val token=auth.getString("access_token")
      vault.save(host,auth.getString("refresh_token"))
      val uid=java.util.UUID.fromString(auth.getJSONObject("user").getString("id")).toString()
      val profile=org.json.JSONArray(request("$host/rest/v1/profiles?select=role,active&active=eq.true&id=eq.$uid",api,token,null)).getJSONObject(0).getString("role")
      require(profile in listOf("admin","teacher","student","guardian"))
      Triple(token,profile,auth.getJSONObject("user").optString("email"))
     }
     accessToken=result.first; role=result.second; email=result.third
    } catch(ex: kotlinx.coroutines.CancellationException) { throw ex } catch(ex: Exception) { if(ex is HttpFailure && ex.status in listOf(400,401,403)) vault.clear(); dashboardCache.clear(); error="Session unavailable. Please sign in again or reopen the app to retry." }
   }
   restoring=false
  }
  var confirmExit by remember { mutableStateOf(false) }
  var tab by rememberSaveable { mutableStateOf("Home") }
  BackHandler { when { about -> about=false; selected.isNotEmpty() -> selected=""; config -> config=false; tab!="Home" -> tab="Home"; else -> confirmExit=true } }
  fun tr(a:String,b:String)=if(bn) a else b
  LaunchedEffect(bn,theme){prefs.edit().putBoolean("bn",bn).putString("theme",theme).apply()}
  fun label(m:String)=if(!bn)m else mapOf("Home" to "হোম","Modules" to "মডিউল","Notices" to "বিজ্ঞপ্তি","Profile" to "প্রোফাইল","Class Routine" to "ক্লাস রুটিন","Attendance" to "উপস্থিতি","Homework" to "বাড়ির কাজ","Study Materials" to "পাঠ্যসামগ্রী","Document Library" to "ডকুমেন্ট লাইব্রেরি","Results" to "ফলাফল","Online MCQ" to "অনলাইন পরীক্ষা","Fees" to "ফি","My Batches" to "আমার ব্যাচ","My Children" to "আমার সন্তান","Attendance Entry" to "উপস্থিতি নথিভুক্ত","Marks Entry" to "নম্বর এন্ট্রি","Teacher Feedback" to "শিক্ষকের মতামত","Admissions" to "ভর্তি","Students" to "ছাত্রছাত্রী","Teachers" to "শিক্ষক","Guardians" to "অভিভাবক","Classes" to "শ্রেণি","Subjects" to "বিষয়","Batches" to "ব্যাচ","Reports" to "রিপোর্ট","ID Cards" to "পরিচয়পত্র","Accounts" to "অ্যাকাউন্ট","Academy Settings" to "প্রতিষ্ঠানের সেটিংস","Exams" to "পরীক্ষা","admin" to "প্রশাসক","student" to "ছাত্র","teacher" to "শিক্ষক","guardian" to "অভিভাবক")[m] ?: m
  val menus = mapOf("student" to listOf("Class Routine","Attendance","Homework","Study Materials","Document Library","Results","Online MCQ","Fees"),"teacher" to listOf("Class Routine","My Batches","Attendance Entry","Homework","Marks Entry","Online MCQ","Study Materials","Document Library"),"guardian" to listOf("Class Routine","My Children","Attendance","Results","Online MCQ","Fees","Homework","Study Materials","Document Library","Teacher Feedback"),"admin" to listOf("Class Routine","Admissions","Students","Teachers","Guardians","Classes","Subjects","Batches","Attendance Entry","Attendance","Fees","Homework","Study Materials","Document Library","Reports","ID Cards","Notices","Accounts","Academy Settings","Exams","Online MCQ"))
  val dark = theme=="Dark" || (theme=="System" && isSystemInDarkTheme())
  val view=LocalView.current
  SideEffect { WindowCompat.getInsetsController(window,view).isAppearanceLightStatusBars=!dark; WindowCompat.getInsetsController(window,view).isAppearanceLightNavigationBars=!dark }
  MaterialTheme(colorScheme=if(dark) darkColorScheme(primary=Color(0xFF83D9BC),primaryContainer=Color(0xFF00513E),onPrimaryContainer=Color(0xFFB5F5DB),secondaryContainer=Color(0xFF234D40)) else lightColorScheme(primary=Color(0xFF006B54),primaryContainer=Color(0xFFD1F5E5),onPrimaryContainer=Color(0xFF00382B),secondaryContainer=Color(0xFFE0F2E9),background=Color(0xFFF7FAF8),surface=Color(0xFFF7FAF8))) {
   Surface(modifier=Modifier.fillMaxSize()) { Column(Modifier.safeDrawingPadding()) {
    key(role,selected,tab) { Column(Modifier.weight(1f).fillMaxWidth().padding(horizontal=16.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(12.dp)) {
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){ Text("INNOVA ACADEMY",style=MaterialTheme.typography.titleLarge); TextButton(onClick={bn=!bn}){Text(if(bn) "EN" else "বাংলা")} }
    if(role.isEmpty()) Text("Learn Today, Lead Tomorrow",style=MaterialTheme.typography.bodyMedium)
    if(role.isEmpty() && config || tab=="Profile") Row(horizontalArrangement=Arrangement.spacedBy(4.dp)) { listOf("System","Light","Dark").forEach { t -> FilterChip(selected=theme==t,onClick={theme=t},label={Text(t)}) } }
    if(confirmExit) AlertDialog(onDismissRequest={confirmExit=false},title={Text(tr("অ্যাপ বন্ধ করবেন?","Exit App?"))},confirmButton={TextButton(onClick={finish()}){Text("OK")}},dismissButton={TextButton(onClick={confirmExit=false}){Text(tr("বাতিল","Cancel"))}})
    if(about) AlertDialog(onDismissRequest={about=false},title={Text("INNOVA ACADEMY")},text={Text("Version ${BuildConfig.VERSION_NAME}\nDeveloped by MR VisionTech\nCoaching Management & Learning Platform")},confirmButton={TextButton(onClick={about=false}){Text("OK")}})
    if(restoring) { CircularProgressIndicator(); Text("Restoring Session…") } else if(role.isEmpty()) {
     Column(Modifier.fillMaxWidth().padding(vertical=12.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(8.dp)) {
      Box(Modifier.size(72.dp).background(Brush.linearGradient(listOf(Color(0xFF006B54),Color(0xFF159D86))),RoundedCornerShape(22.dp)),contentAlignment=Alignment.Center){Icon(Icons.Filled.School,null,tint=Color.White,modifier=Modifier.size(40.dp))}
      Text(tr("স্বাগতম","Welcome Back"),style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.Bold)
      Text(tr("আপনার অ্যাকাউন্টে প্রবেশ করুন","Sign in to your academy account"),style=MaterialTheme.typography.bodyMedium)
     }
     Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.End){TextButton(onClick={config=!config}){Icon(Icons.Filled.Settings,null,modifier=Modifier.size(18.dp));Spacer(Modifier.width(6.dp));Text(if(config) tr("সেটিংস বন্ধ করুন","Hide Setup") else tr("সার্ভার সেটআপ","Server Setup"))}}
     if(config) {
     OutlinedTextField(endpoint,{endpoint=it},label={Text("Supabase Project URL")},singleLine=true,modifier=Modifier.fillMaxWidth())
     OutlinedTextField(key,{key=it},label={Text("Publishable / Anon Key")},singleLine=true,modifier=Modifier.fillMaxWidth())
     TextButton(onClick={if(Regex("https://[a-zA-Z0-9-]+\\.supabase\\.co").matches(endpoint.trim().trimEnd('/')) && validPublicKey(key.trim())){prefs.edit().putString("endpoint",endpoint.trim().trimEnd('/')).putString("key",key.trim()).apply();config=false}else error="Invalid server configuration"}){Text("Save Configuration")}
     }
     OutlinedTextField(email,{email=it},label={Text(tr("ইমেইল","Email"))},leadingIcon={Icon(Icons.Filled.Email,null)},singleLine=true,modifier=Modifier.fillMaxWidth())
     OutlinedTextField(password,{password=it},label={Text(tr("পাসওয়ার্ড","Password"))},leadingIcon={Icon(Icons.Filled.Lock,null)},visualTransformation=if(showPassword) VisualTransformation.None else PasswordVisualTransformation(),trailingIcon={IconButton(onClick={showPassword=!showPassword}){Icon(if(showPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,if(showPassword) "Hide Password" else "Show Password")}},singleLine=true,modifier=Modifier.fillMaxWidth())
     Button(enabled=!busy && email.isNotBlank() && password.isNotBlank() && endpoint.isNotBlank() && key.isNotBlank(),onClick={busy=true;error="";val host=endpoint.trim().trimEnd('/');val api=key.trim();val e=email.trim();val p=password;thread { try {
      require(Regex("https://[a-zA-Z0-9-]+\\.supabase\\.co").matches(host)); require(validPublicKey(api))
      val auth=request("$host/auth/v1/token?grant_type=password",api,null,JSONObject().put("email",e).put("password",p).toString())
      val token=JSONObject(auth).getString("access_token")
      val uid=java.util.UUID.fromString(JSONObject(auth).getJSONObject("user").getString("id")).toString()
      val profile=org.json.JSONArray(request("$host/rest/v1/profiles?select=role,active&active=eq.true&id=eq.$uid",api,token,null)).getJSONObject(0).getString("role")
      require(profile in menus.keys); vault.save(host,JSONObject(auth).getString("refresh_token")); runOnUiThread {prefs.edit().putString("endpoint",host).putString("key",api).apply();accessToken=token;role=profile;demo=false;password="";busy=false}
     } catch(ex:Exception){runOnUiThread{error="Login failed. Check configuration, credentials and assigned profile.";busy=false}} }},modifier=Modifier.fillMaxWidth()){Text(if(busy) "Connecting…" else tr("লগইন","Sign In"))}
     Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){
      TextButton(enabled=!busy,onClick={recoveryMode="recovery"}){Text(tr("পাসওয়ার্ড ভুলে গেছেন?","Forgot Password?"))}
      TextButton(enabled=!busy,onClick={recoveryMode="invite"}){Text(tr("অ্যাকাউন্ট চালু করুন","Activate Account"))}
     }
     if(recoveryMode.isNotEmpty()) RecoveryDialog(email,recoveryMode=="invite",{path,token,body,method -> kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO){ request(endpoint.trim().trimEnd('/')+path,key.trim(),token,body,method) } },{recoveryMode=""})
     if(error.isNotEmpty()) Text(error,color=MaterialTheme.colorScheme.error)
     HorizontalDivider()
     OutlinedButton(enabled=!busy,onClick={demoPicker=true},modifier=Modifier.fillMaxWidth()){Icon(Icons.Filled.PlayArrow,null);Text(tr("নমুনা মোড","Explore Demo"))}
     if(demoPicker) AlertDialog(onDismissRequest={demoPicker=false},title={Text(tr("নমুনা অ্যাকাউন্ট","Demo Account"))},text={Column {Text(tr("বাস্তব তথ্য নয়","No Real Data"));menus.keys.forEach { r -> TextButton(onClick={demoPicker=false;role=r;demo=true;password=""},modifier=Modifier.fillMaxWidth()){Text(r.replaceFirstChar{it.uppercase()})} }}},confirmButton={TextButton(onClick={demoPicker=false}){Text(tr("বাতিল","Cancel"))}})

    } else {
     if(!demo && refreshWarning.isNotEmpty()) Text(refreshWarning,color=MaterialTheme.colorScheme.error)
     if(selected.isEmpty() && tab!="Profile" && tab!="Notices") {
     Text(if(tab=="Home") label(role).replaceFirstChar{it.uppercase()}+tr(" ড্যাশবোর্ড"," Dashboard") else tr("সকল মডিউল","All Modules"),style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.Bold)
     if(tab=="Home") {
      Column(Modifier.fillMaxWidth().background(Brush.linearGradient(listOf(Color(0xFF005B48),Color(0xFF128A75))),RoundedCornerShape(20.dp)).padding(18.dp),verticalArrangement=Arrangement.spacedBy(6.dp)) {
       Icon(moduleIcon(when(role){"admin"->"Accounts";"teacher"->"Teachers";"guardian"->"Guardians";else->"Students"}),null,tint=Color.White,modifier=Modifier.size(32.dp))
       Text(tr("স্বাগতম","Welcome Back"),color=Color.White,style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold)
       Text(if(demo) tr("নমুনা মোড • বাস্তব তথ্য নয়","Demo Mode • No Real Data") else email,color=Color.White)
      }
      if(demo) { val stats=when(role){"admin"->listOf("Students" to "248","Teachers" to "12","Attendance" to "94%","Collection" to "₹1,24,000");"teacher"->listOf("Batches" to "3","Classes Today" to "2");"guardian"->listOf("Children" to "1","Attendance" to "94%");else->listOf("Attendance" to "94%","Homework Due" to "2")}; stats.chunked(2).forEach { pair -> Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){pair.forEach { (label,value) -> OutlinedCard(Modifier.weight(1f)){Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(4.dp)){Icon(moduleIcon(label),null,tint=MaterialTheme.colorScheme.primary);Text(value,style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold);Text(label,style=MaterialTheme.typography.labelMedium)}}} } }; Text("Illustrative Sample Figures",style=MaterialTheme.typography.labelSmall) }
      if(!demo) LiveDashboard(role,bn,accessToken,endpoint.trim().trimEnd('/'),dashboardCache) { path,body -> request(endpoint.trim().trimEnd('/')+path,key.trim(),accessToken,body) }
      Text(tr("দ্রুত কাজ","Quick Actions"),style=MaterialTheme.typography.titleMedium)
     }
     val quick=when(role){"admin"->listOf("Admissions","Attendance Entry","Fees","Notices","Exams","Reports");"teacher"->listOf("Class Routine","Attendance Entry","Homework","Marks Entry");"guardian"->listOf("Attendance","Results","Fees","Homework");else->listOf("Class Routine","Homework","Results","Online MCQ")}
     val visible=if(tab=="Home") quick else menus[role].orEmpty()
     visible.chunked(2).forEach { pair -> Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)) { pair.forEach { m -> Card(onClick={selected=m},modifier=Modifier.weight(1f).heightIn(min=84.dp),colors=CardDefaults.cardColors(containerColor=moduleAccent(m).copy(alpha=if(dark) 0.23f else 0.10f),contentColor=MaterialTheme.colorScheme.onSurface)){Row(Modifier.padding(12.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){Box(Modifier.size(40.dp).background(moduleAccent(m),RoundedCornerShape(12.dp)),contentAlignment=Alignment.Center){Icon(moduleIcon(m),null,tint=Color.White,modifier=Modifier.size(24.dp))};Text(label(m),style=MaterialTheme.typography.bodyMedium,modifier=Modifier.weight(1f))}} }; if(pair.size==1) Spacer(Modifier.weight(1f)) } }
     if(tab=="Home") OutlinedButton(onClick={tab="Modules"},modifier=Modifier.fillMaxWidth()){Text(tr("সকল মডিউল দেখুন","View All Modules"))}

     }
     if(selected.isNotEmpty()) TextButton(onClick={selected=""}){Text(tr("‹ ড্যাশবোর্ডে ফিরুন","‹ Back to Dashboard"))}
     if(role=="admin" && selected=="Accounts") {
      InviteAccountPanel(demo) { path,body -> request(endpoint.trim().trimEnd('/')+path,key.trim(),accessToken,body) }
      AccountPanel(demo) { path,body -> request(endpoint.trim().trimEnd('/')+path,key.trim(),accessToken,body) }
     }
     else if(role=="admin" && selected=="Academy Settings") AcademySettingsPanel(demo) { path,body -> request(endpoint.trim().trimEnd('/')+path,key.trim(),accessToken,body) }
     else if(role=="admin" && selected in listOf("Admissions","Students")) AdmissionPanel(demo,selected=="Admissions",{selected=""}) { path,body -> request(endpoint.trim().trimEnd('/')+path,key.trim(),accessToken,body) }
     else if(role=="admin" && selected in listOf("Teachers","Guardians")) key(selected) { DirectoryPanel(selected=="Teachers",demo,{selected=""}) { path,body -> request(endpoint.trim().trimEnd('/')+path,key.trim(),accessToken,body) } }
     else if(role=="admin" && selected in listOf("Classes","Subjects","Batches")) key(selected) { AcademicPanel(selected,demo,{selected=""}) { path,body -> request(endpoint.trim().trimEnd('/')+path,key.trim(),accessToken,body) } }
     else if(selected in listOf("Attendance","Attendance Entry")) key(selected) { AttendancePanel(selected=="Attendance Entry",demo,{selected=""}) { path,body -> request(endpoint.trim().trimEnd('/')+path,key.trim(),accessToken,body) } }
     else if((role=="teacher" && selected=="My Batches") || (role=="guardian" && selected=="My Children")) LinkedPanel(role=="guardian",demo,bn) { path,body -> request(endpoint.trim().trimEnd('/')+path,key.trim(),accessToken,body) }
     else if(selected=="Class Routine") RoutinePanel(role=="admin",demo,{selected=""}) { path,body -> request(endpoint.trim().trimEnd('/')+path,key.trim(),accessToken,body) }
     else if(role=="admin" && selected=="ID Cards") IdCardPanel(demo) { path,body -> request(endpoint.trim().trimEnd('/')+path,key.trim(),accessToken,body) }
     else if(selected=="Document Library") MaterialsPanel(role,demo,endpoint,key,accessToken) { path,body -> request(endpoint.trim().trimEnd('/')+path,key.trim(),accessToken,body) }
     else if(selected=="Notices") NoticePanel(role,demo) { path,body -> request(endpoint.trim().trimEnd('/')+path,key.trim(),accessToken,body) }
     else if(selected=="Online MCQ") McqPanel(role,demo) { path,body -> request(endpoint.trim().trimEnd('/')+path,key.trim(),accessToken,body) }
     else if(selected in listOf("Exams","Marks Entry","Results")) ExamPanel(role,demo) { path,body -> request(endpoint.trim().trimEnd('/')+path,key.trim(),accessToken,body) }
     else if(role=="admin" && selected=="Reports") ReportsPanel(demo) { path,body -> request(endpoint.trim().trimEnd('/')+path,key.trim(),accessToken,body) }
     else if(selected=="Fees") FeesPanel(role=="admin",demo,{selected=""}) { path,body -> request(endpoint.trim().trimEnd('/')+path,key.trim(),accessToken,body) }
     else if(selected in listOf("Homework","Study Materials")) key(selected) { ClassroomPanel(selected,role,demo,{selected=""}) { path,body -> request(endpoint.trim().trimEnd('/')+path,key.trim(),accessToken,body) } }
     else if(selected.isNotEmpty()) AlertDialog(onDismissRequest={selected=""},title={Text(selected)},text={Text(tr("এই মডিউল পরবর্তী সংস্করণে যুক্ত হবে।","This module is planned for a later release."))},confirmButton={TextButton(onClick={selected=""}){Text("OK")}})
     if(selected.isEmpty() && tab=="Notices") NoticePanel(role,demo) { path,body -> request(endpoint.trim().trimEnd('/')+path,key.trim(),accessToken,body) }
     if(selected.isEmpty() && tab=="Profile") { Text(tr("প্রোফাইল ও সেটিংস","Profile & Settings"),style=MaterialTheme.typography.headlineSmall); OutlinedCard(Modifier.fillMaxWidth()){Column(Modifier.padding(16.dp)){Icon(Icons.Filled.AccountCircle,null,modifier=Modifier.size(48.dp));Text(if(demo) tr("নমুনা অ্যাকাউন্ট","Demo Account") else email);Text(label(role))}}; Text(tr("ভাষা","Language")); Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){FilterChip(bn,{bn=true},{Text("বাংলা")});FilterChip(!bn,{bn=false},{Text("English")})}; Text(tr("নিরাপত্তা","Security")); Text(tr("পাসওয়ার্ড রিসেট করতে লগ আউট করে Forgot password ব্যবহার করুন।","To reset your password, sign out and use Forgot password.")); OutlinedButton(onClick={if(!demo){val host=endpoint.trim().trimEnd('/');val api=key.trim();val token=accessToken;vault.clear(); dashboardCache.clear();thread { runCatching { request("$host/auth/v1/logout?scope=local",api,token,"{}") } }};role="";selected="";demo=false;password="";accessToken="";tab="Home"}){Text(tr("লগ আউট","Sign Out"))}
     }
    }; if(role.isEmpty() || tab=="Profile") { HorizontalDivider();TextButton(onClick={about=true}){Text("About • MR VisionTech • v1.3.8")} }
   } }
   if(role.isNotEmpty() && selected.isEmpty()) NavigationBar { listOf("Home","Modules","Notices","Profile").forEach { item -> NavigationBarItem(selected=tab==item,onClick={tab=item},icon={Icon(moduleIcon(item),null)},label={Text(label(item))}) } }
   } }
  }
 }
 private fun moduleIcon(m:String):ImageVector=when(m){
 "Home"->Icons.Filled.Home; "Modules"->Icons.Filled.Apps; "Profile"->Icons.Filled.AccountCircle; "Notices"->Icons.Filled.Notifications
 "Fees","Collection"->Icons.Filled.AccountBalanceWallet; "Attendance","Attendance Entry"->Icons.Filled.CheckCircle; "Class Routine","Classes Today"->Icons.Filled.DateRange
 "Homework","Homework Due","Study Materials"->Icons.Filled.Book; "Document Library"->Icons.Filled.Folder; "Results","Reports","Marks Entry"->Icons.Filled.BarChart
 "Students"->Icons.Filled.School; "Teachers","Guardians","Children","My Children","Batches","My Batches"->Icons.Filled.Group
 "Academy Settings"->Icons.Filled.Settings; "Admissions"->Icons.Filled.PersonAdd; "Accounts"->Icons.Filled.ManageAccounts; "ID Cards"->Icons.Filled.Badge; "Exams","Online MCQ"->Icons.Filled.Quiz
 "Classes","Subjects"->Icons.Filled.Class; else->Icons.Filled.Info }

 private fun validPublicKey(key:String):Boolean {
  if(key.startsWith("sb_publishable_")) return true
  return runCatching { JSONObject(String(Base64.decode(key.split(".")[1],Base64.URL_SAFE or Base64.NO_WRAP), Charsets.UTF_8)).optString("role")=="anon" }.getOrDefault(false)
 }
 internal fun request(url:String,key:String,token:String?,body:String?,method:String="POST"):String {
  require(validPublicKey(key)) { "Only public API keys are allowed" }
  val target=URL(url)
  require(target.protocol=="https" && target.host.matches(Regex("[a-zA-Z0-9-]+\\.supabase\\.co")) && target.userInfo==null && target.port==-1)
  val c=target.openConnection() as HttpsURLConnection
  try { c.instanceFollowRedirects=false;c.connectTimeout=15000;c.readTimeout=15000;c.setRequestProperty("apikey",key);if(token!=null)c.setRequestProperty("Authorization","Bearer $token");if(body!=null){c.requestMethod=method;c.doOutput=true;c.setRequestProperty("Content-Type","application/json");c.outputStream.use{it.write(body.toByteArray())}};val status=c.responseCode;if(status !in 200..299) throw HttpFailure(status);return c.inputStream.bufferedReader().use{it.readText()} } finally {c.disconnect()}
 }
}

private fun moduleAccent(m:String):Color = when(m){
 "Students","Admissions"->Color(0xFF2563EB)
 "Teachers","Homework"->Color(0xFF6941C6)
 "Guardians","Notices"->Color(0xFFBE185D)
 "Fees"->Color(0xFFB45309)
 "Study Materials","Document Library"->Color(0xFF007C91)
 "Exams","Results","Marks Entry","Online MCQ"->Color(0xFF925D0A)
 "Attendance","Attendance Entry"->Color(0xFF16803C)
 else->Color(0xFF087C70)
}
