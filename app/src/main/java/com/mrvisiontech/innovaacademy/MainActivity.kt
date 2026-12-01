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
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import org.json.JSONObject
import java.net.URL
import javax.net.ssl.HttpsURLConnection
import kotlin.concurrent.thread

class MainActivity : ComponentActivity() {
 override fun onCreate(savedInstanceState: Bundle?) { super.onCreate(savedInstanceState); setContent { Academy() } }
 private val prefs by lazy { getSharedPreferences("academy_config", MODE_PRIVATE) }
 @Composable fun Academy() {
  var bn by rememberSaveable { mutableStateOf(true) }; var theme by rememberSaveable { mutableStateOf("System") }; var config by rememberSaveable { mutableStateOf(false) }; var showPassword by remember { mutableStateOf(false) }; var about by remember { mutableStateOf(false) }; var role by remember { mutableStateOf("") }; var demo by remember { mutableStateOf(false) }
  var endpoint by remember { mutableStateOf(prefs.getString("endpoint", "").orEmpty()) }; var key by remember { mutableStateOf(prefs.getString("key", "").orEmpty()) }; var email by remember { mutableStateOf("") }; var password by remember { mutableStateOf("") }; var error by remember { mutableStateOf("") }; var busy by remember { mutableStateOf(false) }; var selected by remember { mutableStateOf("") }
  var accessToken by remember { mutableStateOf("") }
  var confirmExit by remember { mutableStateOf(false) }
  var tab by rememberSaveable { mutableStateOf("Home") }
  BackHandler { when { about -> about=false; selected.isNotEmpty() -> selected=""; config -> config=false; tab!="Home" -> tab="Home"; else -> confirmExit=true } }
  fun tr(a:String,b:String)=if(bn) a else b
  val menus = mapOf("student" to listOf("Class routine","Attendance","Homework","Study materials","Document library","Results","Online MCQ","Fees"),"teacher" to listOf("Class routine","My batches","Attendance entry","Homework","Marks entry","Online MCQ","Study materials","Document library"),"guardian" to listOf("Class routine","My children","Attendance","Results","Online MCQ","Fees","Homework","Study materials","Document library","Teacher feedback"),"admin" to listOf("Class routine","Admissions","Students","Teachers","Guardians","Classes","Subjects","Batches","Attendance entry","Attendance","Fees","Homework","Study materials","Document library","Reports","ID cards","Notices","Accounts","Exams","Online MCQ"))
  val dark = theme=="Dark" || (theme=="System" && isSystemInDarkTheme())
  val view=LocalView.current
  SideEffect { WindowCompat.getInsetsController(window,view).isAppearanceLightStatusBars=!dark; WindowCompat.getInsetsController(window,view).isAppearanceLightNavigationBars=!dark }
  MaterialTheme(colorScheme=if(dark) darkColorScheme(primary=Color(0xFF83D9BC),primaryContainer=Color(0xFF00513E),onPrimaryContainer=Color(0xFFB5F5DB),secondaryContainer=Color(0xFF234D40)) else lightColorScheme(primary=Color(0xFF006B54),primaryContainer=Color(0xFFD1F5E5),onPrimaryContainer=Color(0xFF00382B),secondaryContainer=Color(0xFFE0F2E9),background=Color(0xFFF7FAF8),surface=Color(0xFFF7FAF8))) {
   Surface(modifier=Modifier.fillMaxSize()) { Column(Modifier.safeDrawingPadding()) {
    key(role,selected,tab) { Column(Modifier.weight(1f).fillMaxWidth().padding(horizontal=16.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(12.dp)) {
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){ Text("INNOVA ACADEMY",style=MaterialTheme.typography.titleLarge); TextButton(onClick={bn=!bn}){Text(if(bn) "EN" else "বাংলা")} }
    if(role.isEmpty()) Text("Learn Today, Lead Tomorrow",style=MaterialTheme.typography.bodyMedium)
    if(role.isEmpty() || tab=="Profile") Row(horizontalArrangement=Arrangement.spacedBy(4.dp)) { listOf("System","Light","Dark").forEach { t -> FilterChip(selected=theme==t,onClick={theme=t},label={Text(t)}) } }
    if(confirmExit) AlertDialog(onDismissRequest={confirmExit=false},title={Text(tr("অ্যাপ বন্ধ করবেন?","Exit app?"))},confirmButton={TextButton(onClick={finish()}){Text("OK")}},dismissButton={TextButton(onClick={confirmExit=false}){Text(tr("বাতিল","Cancel"))}})
    if(about) AlertDialog(onDismissRequest={about=false},title={Text("INNOVA ACADEMY")},text={Text("Version 1.2.0\nDeveloped by MR VisionTech\nCoaching Management & Learning Platform")},confirmButton={TextButton(onClick={about=false}){Text("OK")}})
    if(role.isEmpty()) {
     Card(colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.primaryContainer),modifier=Modifier.fillMaxWidth()) { Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) { Text("IA",style=MaterialTheme.typography.displayMedium,fontWeight=FontWeight.Bold); Text(tr("স্বাগতম","Welcome back"),style=MaterialTheme.typography.headlineMedium); Text(tr("আপনার অ্যাকাউন্টে প্রবেশ করুন","Sign in to your academy account")) } }
     TextButton(onClick={config=!config}){Text(if(config) "Hide server settings" else "Server settings")}
     if(config) {
     OutlinedTextField(endpoint,{endpoint=it},label={Text("Supabase project URL")},singleLine=true,modifier=Modifier.fillMaxWidth())
     OutlinedTextField(key,{key=it},label={Text("Publishable / anon key")},singleLine=true,modifier=Modifier.fillMaxWidth())
     TextButton(onClick={if(Regex("https://[a-zA-Z0-9-]+\\.supabase\\.co").matches(endpoint.trim().trimEnd('/')) && validPublicKey(key.trim())){prefs.edit().putString("endpoint",endpoint.trim().trimEnd('/')).putString("key",key.trim()).apply();config=false}else error="Invalid server configuration"}){Text("Save configuration")}
     }
     OutlinedTextField(email,{email=it},label={Text("Email")},singleLine=true,modifier=Modifier.fillMaxWidth())
     OutlinedTextField(password,{password=it},label={Text(tr("পাসওয়ার্ড","Password"))},visualTransformation=if(showPassword) VisualTransformation.None else PasswordVisualTransformation(),trailingIcon={TextButton(onClick={showPassword=!showPassword}){Text(if(showPassword) "Hide" else "Show")}},singleLine=true,modifier=Modifier.fillMaxWidth())
     Button(enabled=!busy && email.isNotBlank() && password.isNotBlank() && endpoint.isNotBlank() && key.isNotBlank(),onClick={busy=true;error="";val host=endpoint.trim().trimEnd('/');val api=key.trim();val e=email.trim();val p=password;thread { try {
      require(Regex("https://[a-zA-Z0-9-]+\\.supabase\\.co").matches(host)); require(validPublicKey(api))
      val auth=request("$host/auth/v1/token?grant_type=password",api,null,JSONObject().put("email",e).put("password",p).toString())
      val token=JSONObject(auth).getString("access_token")
      val uid=java.util.UUID.fromString(JSONObject(auth).getJSONObject("user").getString("id")).toString()
      val profile=org.json.JSONArray(request("$host/rest/v1/profiles?select=role,active&active=eq.true&id=eq.$uid",api,token,null)).getJSONObject(0).getString("role")
      require(profile in menus.keys); runOnUiThread {prefs.edit().putString("endpoint",host).putString("key",api).apply();accessToken=token;role=profile;demo=false;password="";busy=false}
     } catch(ex:Exception){runOnUiThread{error="Login failed. Check configuration, credentials and assigned profile.";busy=false}} }},modifier=Modifier.fillMaxWidth()){Text(if(busy) "Connecting…" else tr("লগইন","Sign in"))}
     TextButton(enabled=!busy && email.isNotBlank(),onClick={busy=true;val host=endpoint.trim().trimEnd('/');val api=key.trim();val e=email.trim();thread {try {require(Regex("https://[a-zA-Z0-9-]+\\.supabase\\.co").matches(host));request("$host/auth/v1/recover",api,null,JSONObject().put("email",e).toString());runOnUiThread{error="If the account exists, check your email for reset instructions.";busy=false}}catch(ex:Exception){runOnUiThread{error="Reset request failed. Check server settings.";busy=false}}}}){Text("Forgot password?")}
     if(error.isNotEmpty()) Text(error,color=MaterialTheme.colorScheme.error)
     HorizontalDivider(); Text(tr("নমুনা ড্যাশবোর্ড (বাস্তব তথ্য নয়)","Demo dashboards (no real data)"))
     menus.keys.forEach { r -> OutlinedButton(enabled=!busy,onClick={role=r;demo=true;password=""},modifier=Modifier.fillMaxWidth()){Text(r.replaceFirstChar{it.uppercase()})} }
    } else {
     if(selected.isEmpty() && tab!="Profile" && tab!="Notices") {
     Text(role.replaceFirstChar{it.uppercase()}+" Dashboard",style=MaterialTheme.typography.headlineMedium)
     Text(if(demo) "DEMO • Sample mode" else "Authenticated • Foundation release")
     Card(colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.primaryContainer),modifier=Modifier.fillMaxWidth()) { Column(Modifier.padding(14.dp)) { Text(tr("স্বাগতম","Welcome back"),style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold); Text(if(demo) tr("নমুনা মোড • বাস্তব তথ্য নয়","Demo mode • No real data") else tr("অ্যাকাউন্ট যাচাই হয়েছে","Account verified")); Text("${menus[role].orEmpty().size} modules") } }
     if(demo && tab=="Home") { val stats=when(role){"admin"->listOf("Students" to "248","Teachers" to "12","Attendance" to "94%","Collection" to "₹1,24,000");"teacher"->listOf("Batches" to "3","Classes today" to "2");else->listOf("Attendance" to "94%","Homework due" to "2")}; stats.chunked(2).forEach { pair -> Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){pair.forEach { (label,value) -> Card(Modifier.weight(1f)){Column(Modifier.padding(12.dp)){Text(label,style=MaterialTheme.typography.labelMedium);Text(value,style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.Bold)}}} } }; Text("Illustrative sample figures",style=MaterialTheme.typography.labelSmall) }
     Text(tr("সকল মডিউল","All modules"),style=MaterialTheme.typography.titleLarge)
     menus[role].orEmpty().chunked(2).forEach { pair -> Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(10.dp)) { pair.forEach { m -> ElevatedCard(onClick={selected=m},modifier=Modifier.weight(1f).heightIn(min=64.dp)){Column(Modifier.padding(10.dp),verticalArrangement=Arrangement.spacedBy(4.dp)){Text(moduleSymbol(m),color=MaterialTheme.colorScheme.primary,style=MaterialTheme.typography.titleLarge);Text(m,style=MaterialTheme.typography.titleMedium);Text(if(m in listOf("Class routine","Attendance","Attendance entry","Fees","Homework","Study materials","Document library","Results","Marks entry","Exams","Online MCQ","Notices") || role=="admin" && m in listOf("Admissions","Students","Teachers","Guardians","Classes","Subjects","Batches","Accounts","ID cards","Reports")) tr("খুলুন","Open") else tr("শীঘ্রই আসছে","Coming soon"),style=MaterialTheme.typography.labelSmall)}} }; if(pair.size==1) Spacer(Modifier.weight(1f)) } }
     }
     if(selected.isNotEmpty()) TextButton(onClick={selected=""}){Text("‹ Back to dashboard")}
     if(role=="admin" && selected=="Accounts") AccountPanel(demo) { path,body -> request(endpoint.trim().trimEnd('/')+path,key.trim(),accessToken,body) }
     else if(role=="admin" && selected in listOf("Admissions","Students")) AdmissionPanel(demo,selected=="Admissions",{selected=""}) { path,body -> request(endpoint.trim().trimEnd('/')+path,key.trim(),accessToken,body) }
     else if(role=="admin" && selected in listOf("Teachers","Guardians")) key(selected) { DirectoryPanel(selected=="Teachers",demo,{selected=""}) { path,body -> request(endpoint.trim().trimEnd('/')+path,key.trim(),accessToken,body) } }
     else if(role=="admin" && selected in listOf("Classes","Subjects","Batches")) key(selected) { AcademicPanel(selected,demo,{selected=""}) { path,body -> request(endpoint.trim().trimEnd('/')+path,key.trim(),accessToken,body) } }
     else if(selected in listOf("Attendance","Attendance entry")) key(selected) { AttendancePanel(selected=="Attendance entry",demo,{selected=""}) { path,body -> request(endpoint.trim().trimEnd('/')+path,key.trim(),accessToken,body) } }
     else if(selected=="Class routine") RoutinePanel(role=="admin",demo,{selected=""}) { path,body -> request(endpoint.trim().trimEnd('/')+path,key.trim(),accessToken,body) }
     else if(role=="admin" && selected=="ID cards") IdCardPanel(demo) { path,body -> request(endpoint.trim().trimEnd('/')+path,key.trim(),accessToken,body) }
     else if(selected=="Document library") MaterialsPanel(role,demo,endpoint,key,accessToken) { path,body -> request(endpoint.trim().trimEnd('/')+path,key.trim(),accessToken,body) }
     else if(selected=="Notices") NoticePanel(role,demo) { path,body -> request(endpoint.trim().trimEnd('/')+path,key.trim(),accessToken,body) }
     else if(selected=="Online MCQ") McqPanel(role,demo) { path,body -> request(endpoint.trim().trimEnd('/')+path,key.trim(),accessToken,body) }
     else if(selected in listOf("Exams","Marks entry","Results")) ExamPanel(role,demo) { path,body -> request(endpoint.trim().trimEnd('/')+path,key.trim(),accessToken,body) }
     else if(role=="admin" && selected=="Reports") ReportsPanel(demo) { path,body -> request(endpoint.trim().trimEnd('/')+path,key.trim(),accessToken,body) }
     else if(selected=="Fees") FeesPanel(role=="admin",demo,{selected=""}) { path,body -> request(endpoint.trim().trimEnd('/')+path,key.trim(),accessToken,body) }
     else if(selected in listOf("Homework","Study materials")) key(selected) { ClassroomPanel(selected,role,demo,{selected=""}) { path,body -> request(endpoint.trim().trimEnd('/')+path,key.trim(),accessToken,body) } }
     else if(selected.isNotEmpty()) AlertDialog(onDismissRequest={selected=""},title={Text(selected)},text={Text(tr("এই মডিউল পরবর্তী সংস্করণে যুক্ত হবে।","This module is planned for a later release."))},confirmButton={TextButton(onClick={selected=""}){Text("OK")}})
     if(selected.isEmpty() && tab=="Notices") NoticePanel(role,demo) { path,body -> request(endpoint.trim().trimEnd('/')+path,key.trim(),accessToken,body) }
     if(selected.isEmpty() && tab=="Profile") { Text("Profile & settings",style=MaterialTheme.typography.headlineSmall); Text(if(demo) "Demo account" else email); OutlinedButton(onClick={role="";selected="";demo=false;password="";accessToken="";tab="Home"}){Text(tr("লগ আউট","Sign out"))}
     }
    }; if(role.isEmpty() || tab=="Profile") { HorizontalDivider();TextButton(onClick={about=true}){Text("About • MR VisionTech • v1.2.0")} }
   } }
   if(role.isNotEmpty() && selected.isEmpty()) NavigationBar { listOf("Home","Modules","Notices","Profile").forEach { item -> NavigationBarItem(selected=tab==item,onClick={tab=item},icon={Text(when(item){"Home"->"⌂";"Modules"->"▦";"Notices"->"♧";else->"◎"},style=MaterialTheme.typography.titleLarge)},label={Text(item)}) } }
   } }
  }
 }
 private fun moduleSymbol(m:String)=when(m){"Fees"->"₹";"Attendance","Attendance entry"->"✓";"Class routine"->"▦";"Homework","Study materials"->"▤";"Results","Reports","Marks entry"->"▥";"Notices"->"♧";else->"◎"}
 private fun validPublicKey(key:String):Boolean {
  if(key.startsWith("sb_publishable_")) return true
  return runCatching { JSONObject(String(Base64.decode(key.split(".")[1],Base64.URL_SAFE or Base64.NO_WRAP), Charsets.UTF_8)).optString("role")=="anon" }.getOrDefault(false)
 }
 internal fun request(url:String,key:String,token:String?,body:String?,method:String="POST"):String {
  require(validPublicKey(key)) { "Only public API keys are allowed" }
  val target=URL(url)
  require(target.protocol=="https" && target.host.matches(Regex("[a-zA-Z0-9-]+\\.supabase\\.co")) && target.userInfo==null && target.port==-1)
  val c=target.openConnection() as HttpsURLConnection
  try { c.instanceFollowRedirects=false;c.connectTimeout=15000;c.readTimeout=15000;c.setRequestProperty("apikey",key);if(token!=null)c.setRequestProperty("Authorization","Bearer $token");if(body!=null){c.requestMethod=method;c.doOutput=true;c.setRequestProperty("Content-Type","application/json");c.outputStream.use{it.write(body.toByteArray())}};check(c.responseCode in 200..299);return c.inputStream.bufferedReader().use{it.readText()} } finally {c.disconnect()}
 }
}
