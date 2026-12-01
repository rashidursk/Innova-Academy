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
 var open by remember{mutableStateOf(false)}
 Box(Modifier.fillMaxWidth()){OutlinedButton(enabled=enabled,modifier=Modifier.fillMaxWidth(),onClick={open=true}){Text("$label: ${value.ifBlank{"Select"}}")};DropdownMenu(open,{open=false}){options.forEach{option->DropdownMenuItem(text={Text(option)},onClick={change(option);open=false})}}}
}
