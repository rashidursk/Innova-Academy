package com.mrvisiontech.innovaacademy
import android.app.DatePickerDialog
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import java.time.LocalDate
@Composable fun AcademyDateField(value:String,enabled:Boolean,change:(String)->Unit){
 val context=LocalContext.current
 OutlinedButton(enabled=enabled,modifier=Modifier.fillMaxWidth(),onClick={val d=runCatching{LocalDate.parse(value)}.getOrDefault(LocalDate.now());DatePickerDialog(context,{_,y,m,day->change(LocalDate.of(y,m+1,day).toString())},d.year,d.monthValue-1,d.dayOfMonth).show()}){Text("Admission date: $value")}
}
@Composable fun AcademyChoice(label:String,value:String,options:List<String>,enabled:Boolean,change:(String)->Unit){
 ModulePicker(label,options.map{it to it},value,enabled,change)
}
@Composable internal fun ModulePicker(label:String,options:List<Pair<String,String>>,value:String,enabled:Boolean,change:(String)->Unit){
 var open by remember{mutableStateOf(false)}
 var query by remember{mutableStateOf("")}
 Box(Modifier.fillMaxWidth()){
 OutlinedButton(enabled=enabled&&options.isNotEmpty(),modifier=Modifier.fillMaxWidth(),onClick={query="";open=true}){
 Text("$label: ${options.firstOrNull{it.first==value}?.second ?: "Select"}",modifier=Modifier.weight(1f));Text("▾")
 }
 DropdownMenu(open,{open=false},modifier=Modifier.heightIn(max=androidx.compose.ui.unit.Dp(360f))){
 if(options.size>8) OutlinedTextField(query,{query=it},label={Text("Search $label")},shape=androidx.compose.foundation.shape.RoundedCornerShape(androidx.compose.ui.unit.Dp(12f)),singleLine=true,modifier=Modifier.width(androidx.compose.ui.unit.Dp(240f)))
 val matches=options.filter{it.second.contains(query.trim(),true)}
 if(matches.isEmpty()) DropdownMenuItem(text={Text("No matching options")},onClick={},enabled=false)
 matches.forEach{option->DropdownMenuItem(text={Text(option.second)},onClick={open=false;change(option.first)},trailingIcon={if(option.first==value)Text("✓")})}
 }
 }
}
