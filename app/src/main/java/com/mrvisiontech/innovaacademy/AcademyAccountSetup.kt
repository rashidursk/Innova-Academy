package com.mrvisiontech.innovaacademy

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*
import org.json.JSONArray
import org.json.JSONObject

private data class AccountCandidate(val id:String,val name:String,val code:String)

@Composable
internal fun AcademySettingsPanel(demo:Boolean,api:(String,String?)->String) {
 val scope=rememberCoroutineScope()
 var name by remember { mutableStateOf("INNOVA ACADEMY") }
 var address by remember { mutableStateOf("") }; var phone by remember { mutableStateOf("") }; var email by remember { mutableStateOf("") }
 var busy by remember { mutableStateOf(false) }; var loaded by remember { mutableStateOf(demo) }; var status by remember { mutableStateOf("") }
 fun load() { busy=true; status=""; scope.launch { try {
  val row=withContext(Dispatchers.IO){JSONArray(api("/rest/v1/academy_settings?select=name,address,phone,email&id=eq.1",null)).getJSONObject(0)}
  name=row.getString("name"); address=row.getString("address"); phone=row.getString("phone"); email=row.getString("email"); loaded=true
 } catch(e:CancellationException){throw e} catch(e:Exception){status="Could Not Load Academy Settings. Check Migration and Session."} finally {busy=false} } }
 LaunchedEffect(Unit){if(!demo) load()}
 ModuleBanner("Academy Settings","Manage academy identity and contact details",SettingsAccent)
 ModuleSection("Academy Identity")
 if(demo) Text("Demo Mode — changes will not be saved to the server.")
 if(!loaded) OutlinedButton(enabled=!busy,onClick={load()}){Text("Retry")}
 OutlinedTextField(name,{name=it},label={Text("Academy Name")},singleLine=true,enabled=loaded&&!busy,modifier=Modifier.fillMaxWidth(),shape=androidx.compose.foundation.shape.RoundedCornerShape(androidx.compose.ui.unit.Dp(12f)))
 OutlinedTextField(address,{address=it},label={Text("Address")},enabled=loaded&&!busy,modifier=Modifier.fillMaxWidth(),shape=androidx.compose.foundation.shape.RoundedCornerShape(androidx.compose.ui.unit.Dp(12f)))
 ModuleSection("Contact Information")
 OutlinedTextField(phone,{phone=it},label={Text("Phone Number")},keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Phone),singleLine=true,enabled=loaded&&!busy,modifier=Modifier.fillMaxWidth(),shape=androidx.compose.foundation.shape.RoundedCornerShape(androidx.compose.ui.unit.Dp(12f)))
 OutlinedTextField(email,{email=it},label={Text("Contact Email")},keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Email),singleLine=true,enabled=loaded&&!busy,modifier=Modifier.fillMaxWidth(),shape=androidx.compose.foundation.shape.RoundedCornerShape(androidx.compose.ui.unit.Dp(12f)))
 Button(enabled=loaded&&!busy&&name.isNotBlank()&&name.length<=150&&address.length<=1000&&phone.length<=100&&email.length<=254&&(email.isBlank()||android.util.Patterns.EMAIL_ADDRESS.matcher(email.trim()).matches()),modifier=Modifier.fillMaxWidth(),onClick={
  if(demo){status="Demo Only — No Cloud Changes"}else{
   val payload=JSONObject().put("p_name",name.trim()).put("p_address",address.trim()).put("p_phone",phone.trim()).put("p_email",email.trim()).toString()
   busy=true; status=""; scope.launch {try{withContext(Dispatchers.IO){api("/rest/v1/rpc/save_academy_settings",payload)}; status="Academy Settings Saved"}catch(e:CancellationException){throw e}catch(e:Exception){status="Save Failed. Check Session and Permissions."}finally{busy=false}}
  }
 }){Text("Save Academy Settings")}
 if(busy) LinearProgressIndicator(Modifier.fillMaxWidth()); if(status.isNotBlank()) Text(status)
}

@Composable
internal fun InviteAccountPanel(demo:Boolean,api:(String,String?)->String) {
 val scope=rememberCoroutineScope()
 var role by remember { mutableStateOf("student") }; var email by remember { mutableStateOf("") }
 var candidates by remember { mutableStateOf(listOf<AccountCandidate>()) }; var selected by remember { mutableStateOf<AccountCandidate?>(null) }
 var query by remember { mutableStateOf("") }; var expanded by remember { mutableStateOf(false) }; var busy by remember { mutableStateOf(false) }; var status by remember { mutableStateOf("") }; var confirm by remember { mutableStateOf(false) }
 fun load() { candidates=emptyList(); selected=null; query=""; status=""; if(demo){candidates=listOf(AccountCandidate("demo","Sample ${role.replaceFirstChar{it.uppercase()}}","DEMO"));return}; val requestedRole=role; busy=true; scope.launch {try{
  val result=withContext(Dispatchers.IO){JSONArray(api("/rest/v1/rpc/provision_candidates",JSONObject().put("p_role",requestedRole).toString()))}
  candidates=(0 until result.length()).map{result.getJSONObject(it).let{r->AccountCandidate(r.getString("id"),r.getString("name"),r.getString("code"))}}
 }catch(e:CancellationException){throw e}catch(e:Exception){status="Could Not Load Directory. Check Migration and Session."}finally{busy=false}} }
 LaunchedEffect(Unit){load()}
 ModuleBanner("Create Login Account","Invite students, teachers and guardians",TeacherAccent)
 Text("Select an existing directory record and invite its verified email address. The recipient sets their own password.")
 Row(horizontalArrangement=Arrangement.spacedBy(4.dp)){listOf("student","teacher","guardian").forEach{r->FilterChip(selected=role==r,onClick={role=r;load()},enabled=!busy,label={Text(r.replaceFirstChar{it.uppercase()})})}}
 val filtered=remember(candidates,query){candidates.filter{c->query.trim().split(Regex("\\s+")).all{term->("${c.name} ${c.code}").contains(term,ignoreCase=true)}}}
 Text("Available Records: ${candidates.size} • Matching: ${filtered.size}",style=MaterialTheme.typography.labelMedium)
 OutlinedTextField(query,{query=it;expanded=false},label={Text("Search Name or Record Code")},singleLine=true,enabled=!busy,modifier=Modifier.fillMaxWidth(),shape=androidx.compose.foundation.shape.RoundedCornerShape(androidx.compose.ui.unit.Dp(12f)))
 Box(Modifier.fillMaxWidth()){
  OutlinedButton(enabled=!busy&&filtered.isNotEmpty(),modifier=Modifier.fillMaxWidth(),onClick={expanded=true}){Text(selected?.let{"${it.name} (${it.code})"}?:"Select Directory Record")}
  DropdownMenu(expanded=expanded,onDismissRequest={expanded=false},modifier=Modifier.heightIn(max=320.dp)){filtered.forEach{c->DropdownMenuItem(text={Text("${c.name} (${c.code})")},onClick={selected=c;expanded=false})}}
 }
 if(!busy&&candidates.isEmpty()) Text("No Active Unlinked Records Found")
 TextButton(enabled=!busy,onClick={load()}){Text("Refresh Directory")}
 OutlinedTextField(email,{email=it},label={Text("Account Email")},singleLine=true,enabled=!busy,keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Email),modifier=Modifier.fillMaxWidth(),shape=androidx.compose.foundation.shape.RoundedCornerShape(androidx.compose.ui.unit.Dp(12f)))
 Button(enabled=!busy&&selected!=null&&android.util.Patterns.EMAIL_ADDRESS.matcher(email.trim()).matches(),modifier=Modifier.fillMaxWidth(),onClick={confirm=true}){Text("Send Account Invitation")}
 if(confirm) AlertDialog(onDismissRequest={confirm=false},title={Text("Confirm Account Invitation")},text={Text("Invite ${selected?.name} as $role using ${email.trim()}? Confirm the email belongs to the correct person.")},dismissButton={TextButton(onClick={confirm=false}){Text("Cancel")}},confirmButton={TextButton(onClick={confirm=false;val item=selected;if(item!=null){if(demo){status="Demo Only — No Invitation Sent"}else{
  val body=JSONObject().put("role",role).put("record_id",item.id).put("email",email.trim()).toString(); busy=true;status="";scope.launch{try{withContext(Dispatchers.IO){api("/functions/v1/academy-provision",body)};candidates=candidates.filter{it.id!=item.id};selected=null;email="";status="Invitation Sent and Account Linked"}catch(e:CancellationException){throw e}catch(e:Exception){status="Invitation Not Confirmed. Check Auth Users and Account Links Before Retrying."}finally{busy=false}}
 }}}){Text("Confirm")}})
 if(busy) LinearProgressIndicator(Modifier.fillMaxWidth()); if(status.isNotBlank()) Text(status)
 HorizontalDivider()
}

@Composable
internal fun RecoveryDialog(initialEmail:String,invite:Boolean,api:suspend (String,String?,String?,String)->String,onClose:()->Unit) {
 val scope=rememberCoroutineScope()
 var email by remember { mutableStateOf(initialEmail) }; var otp by remember { mutableStateOf("") }; var password by remember { mutableStateOf("") }; var confirm by remember { mutableStateOf("") }
 var sent by remember { mutableStateOf(invite) }; var token by remember { mutableStateOf("") }; var busy by remember { mutableStateOf(false) }; var status by remember { mutableStateOf("") }; var complete by remember { mutableStateOf(false) }
 fun submit() { busy=true; status=""; scope.launch {try {
  if(token.isBlank()) {val result=api("/auth/v1/verify",null,JSONObject().put("email",email.trim()).put("token",otp.trim()).put("type",if(invite) "invite" else "recovery").toString(),"POST");token=JSONObject(result).getString("access_token");otp=""}
  api("/auth/v1/user",token,JSONObject().put("password",password).toString(),"PUT")
  val signedToken=token;token="";password="";confirm="";complete=true;status="Password Set Successfully. Sign In With Your New Password."
  try{api("/auth/v1/logout?scope=global",signedToken,"{}","POST")}catch(e:CancellationException){throw e}catch(e:Exception){status="Password Set. Other Sessions Could Not Be Revoked; Contact Your Administrator If Needed."}
 }catch(e:CancellationException){throw e}catch(e:Exception){status=if(token.isBlank()) "Code Verification Failed. Check the Code or Request a New One." else "Password Update Failed. Check Password Policy or Request a New Code."}finally{busy=false}} }
 AlertDialog(onDismissRequest={if(!busy)onClose()},title={Text(if(invite) "Activate Invited Account" else "Reset Password")},text={Column(Modifier.heightIn(max=420.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)){
  if(!complete){
   Text(if(invite) "Enter the code from your invitation email and choose a password." else "Request a recovery code by email, then set a new password.")
   OutlinedTextField(email,{email=it;sent=invite;otp=""},label={Text("Email")},enabled=!busy&&token.isBlank(),singleLine=true,keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Email),modifier=Modifier.fillMaxWidth(),shape=androidx.compose.foundation.shape.RoundedCornerShape(androidx.compose.ui.unit.Dp(12f)))
   if(!invite) OutlinedButton(enabled=!busy&&token.isBlank()&&android.util.Patterns.EMAIL_ADDRESS.matcher(email.trim()).matches(),onClick={busy=true;status="";otp="";scope.launch{try{api("/auth/v1/recover",null,JSONObject().put("email",email.trim()).toString(),"POST");sent=true;status="If Your Account Exists, Check Your Email for a Code."}catch(e:CancellationException){throw e}catch(e:Exception){status="Could Not Request Recovery Code. Check Server Setup or Try Later."}finally{busy=false}}}){Text(if(sent) "Resend Code" else "Send Recovery Code")}
   if(sent){if(token.isBlank()) OutlinedTextField(otp,{otp=it.filter{c->c in '0'..'9'}.take(10)},label={Text("Email Verification Code")},singleLine=true,enabled=!busy,keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Number),modifier=Modifier.fillMaxWidth(),shape=androidx.compose.foundation.shape.RoundedCornerShape(androidx.compose.ui.unit.Dp(12f)));OutlinedTextField(password,{password=it},label={Text("New Password (At Least 8 Characters)")},enabled=!busy,singleLine=true,visualTransformation=PasswordVisualTransformation(),modifier=Modifier.fillMaxWidth(),shape=androidx.compose.foundation.shape.RoundedCornerShape(androidx.compose.ui.unit.Dp(12f)));OutlinedTextField(confirm,{confirm=it},label={Text("Confirm Password")},enabled=!busy,singleLine=true,visualTransformation=PasswordVisualTransformation(),modifier=Modifier.fillMaxWidth(),shape=androidx.compose.foundation.shape.RoundedCornerShape(androidx.compose.ui.unit.Dp(12f)))}
  }
  if(busy) LinearProgressIndicator(Modifier.fillMaxWidth());if(status.isNotBlank()) Text(status)
 }},confirmButton={if(complete) TextButton(onClick=onClose){Text("Done")}else TextButton(enabled=!busy&&sent&&android.util.Patterns.EMAIL_ADDRESS.matcher(email.trim()).matches()&&(token.isNotBlank()||otp.length in 6..10)&&password.length>=8&&password==confirm,onClick={submit()}){Text("Set Password")}},dismissButton={if(!complete) TextButton(enabled=!busy,onClick=onClose){Text("Cancel")}})
}
