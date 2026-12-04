package com.mrvisiontech.innovaacademy

import androidx.compose.runtime.*
import androidx.compose.material3.*
import androidx.compose.foundation.layout.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import org.json.JSONObject

@Composable
internal fun PasswordChangeDialog(bn:Boolean,host:String,key:String,token:String,email:String,onClose:()->Unit,onSuccess:()->Unit) {
 val activity=LocalContext.current as? MainActivity ?: return
 val scope=rememberCoroutineScope()
 var next by remember { mutableStateOf("") }
 var confirm by remember { mutableStateOf("") }
 var busy by remember { mutableStateOf(false) }
 var error by remember { mutableStateOf("") }
 fun tr(a:String,b:String)=if(bn)a else b
 AlertDialog(onDismissRequest={if(!busy)onClose()},title={Text(tr("পাসওয়ার্ড পরিবর্তন","Change Password"))},text={Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
  Text(tr("কমপক্ষে ৮ অক্ষর।","At least 8 characters."))
  OutlinedTextField(next,{next=it},label={Text(tr("নতুন পাসওয়ার্ড","New Password"))},singleLine=true,enabled=!busy,visualTransformation=PasswordVisualTransformation(),modifier=Modifier.fillMaxWidth(),shape=androidx.compose.foundation.shape.RoundedCornerShape(androidx.compose.ui.unit.Dp(12f)))
  OutlinedTextField(confirm,{confirm=it},label={Text(tr("আবার লিখুন","Confirm Password"))},singleLine=true,enabled=!busy,visualTransformation=PasswordVisualTransformation(),modifier=Modifier.fillMaxWidth(),shape=androidx.compose.foundation.shape.RoundedCornerShape(androidx.compose.ui.unit.Dp(12f)))
  if(error.isNotEmpty()) Text(error,color=MaterialTheme.colorScheme.error)
 }},confirmButton={TextButton(enabled=!busy && next.length>=8 && next==confirm && email.isNotBlank(),onClick={
  busy=true;error="";val replacement=next
  scope.launch {
   try { withContext(Dispatchers.IO) { activity.request("$host/auth/v1/user",key,token,JSONObject().put("password",replacement).toString(),"PUT") };next="";confirm="";onSuccess() }
   catch(e:kotlinx.coroutines.CancellationException){throw e}
   catch(e:Exception){error=tr("পরিবর্তন ব্যর্থ। সংযোগ যাচাই করুন অথবা Forgot Password ব্যবহার করুন।","Change failed. Check connection or use Forgot Password.")}
   finally {busy=false}
  }
 }){Text(if(busy)tr("অপেক্ষা করুন","Please Wait") else tr("পরিবর্তন করুন","Change"))}},dismissButton={TextButton(enabled=!busy,onClick=onClose){Text(tr("বাতিল","Cancel"))}})
}
