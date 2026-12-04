package com.mrvisiontech.innovaacademy

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.Build
import android.os.ParcelFileDescriptor
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*
import java.util.UUID

private fun allowed(ctx:Context)=Build.VERSION.SDK_INT<31 || ctx.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT)==PackageManager.PERMISSION_GRANTED

@SuppressLint("MissingPermission")
private fun paired(ctx:Context):List<Pair<String,String>> {
 check(allowed(ctx)) { "Bluetooth permission required" }
 val adapter=ctx.getSystemService(BluetoothManager::class.java)?.adapter ?: error("Bluetooth unavailable")
 check(adapter.isEnabled){"Turn on Bluetooth in Settings"}
 return adapter.bondedDevices.map { (it.name ?: "Printer") to it.address }.sortedBy { it.first }
}

@SuppressLint("MissingPermission")
private fun sendRaster(ctx:Context,address:String,bytes:ByteArray,dots:Int,copies:Int,threshold:Int,feed:Int){
 check(allowed(ctx)){"Bluetooth permission required"}
 val adapter=ctx.getSystemService(BluetoothManager::class.java)?.adapter ?: error("Bluetooth unavailable")
 check(adapter.isEnabled){"Turn on Bluetooth"}
 val device=adapter.bondedDevices.firstOrNull{it.address==address} ?: error("Pair printer in Android Settings first")
 val file=java.io.File.createTempFile("thermal-",".pdf",ctx.cacheDir)
 try {
  file.writeBytes(bytes)
  PdfRenderer(ParcelFileDescriptor.open(file,ParcelFileDescriptor.MODE_READ_ONLY)).use { renderer ->
   renderer.openPage(0).use { page ->
    val height=(dots.toLong()*page.height/page.width).toInt().coerceAtLeast(1)
    val bitmap=Bitmap.createBitmap(dots,height,Bitmap.Config.ARGB_8888)
    try {
     bitmap.eraseColor(Color.WHITE);page.render(bitmap,null,null,PdfRenderer.Page.RENDER_MODE_FOR_PRINT)
     device.createRfcommSocketToServiceRecord(UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")).use { socket ->
      socket.connect();val out=socket.outputStream;out.write(byteArrayOf(27,64));val stride=dots/8
      val pixels=IntArray(dots)
      repeat(copies){
      for(top in 0 until height step 64){
       val rows=minOf(64,height-top);val raster=ByteArray(stride*rows)
       for(y in 0 until rows){bitmap.getPixels(pixels,0,dots,0,top+y,dots,1);for(x in 0 until dots){val p=pixels[x];if((Color.red(p)*299+Color.green(p)*587+Color.blue(p)*114)<threshold*1000){val i=y*stride+x/8;raster[i]=(raster[i].toInt() or (128 shr (x%8))).toByte()}}}
       out.write(byteArrayOf(29,118,48,0,stride.toByte(),0,rows.toByte(),0));out.write(raster);out.flush()
      };out.write(ByteArray(feed){10});out.flush()
      }
     }
    }finally{bitmap.recycle()}
   }
  }
 }finally{file.delete()}
}

@Composable internal fun ThermalPrintDialog(receiptBytes:ByteArray,dots:Int,onClose:()->Unit){
 val ctx=LocalContext.current;val scope=rememberCoroutineScope();val prefs=remember{ctx.getSharedPreferences("thermal_printer",Context.MODE_PRIVATE)}
 var printDots by remember(dots){mutableStateOf(prefs.getInt("width_$dots",dots).coerceIn(256,dots)/8*8)}
 var copies by remember{mutableStateOf(prefs.getInt("copies",1).coerceIn(1,3))}
 var density by remember{mutableStateOf(prefs.getInt("density",150).coerceIn(100,220))}
 var feed by remember{mutableStateOf(prefs.getInt("feed",3).coerceIn(1,6))}
 var selected by remember{mutableStateOf(prefs.getString("address","").orEmpty())};var devices by remember{mutableStateOf<List<Pair<String,String>>>(emptyList())};var status by remember{mutableStateOf("")};var busy by remember{mutableStateOf(false)}
 fun refresh(){try{devices=paired(ctx);status=if(devices.isEmpty())"Pair a printer in Android Bluetooth Settings first" else ""}catch(e:Exception){status=e.message?:"Bluetooth unavailable"}}
 val permission=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()){if(it)refresh() else status="Bluetooth permission denied"}
 LaunchedEffect(Unit){if(allowed(ctx))refresh() else if(Build.VERSION.SDK_INT>=31)permission.launch(Manifest.permission.BLUETOOTH_CONNECT)}
 fun print(test:Boolean){busy=true;status="Connecting…";scope.launch{try{withContext(Dispatchers.IO){val data=if(test){val doc=android.graphics.pdf.PdfDocument();try{val page=doc.startPage(android.graphics.pdf.PdfDocument.PageInfo.Builder(164,100,1).create());page.canvas.drawText("INNOVA TEST PRINT",8f,30f,android.graphics.Paint().apply{textSize=12f});doc.finishPage(page);java.io.ByteArrayOutputStream().use{doc.writeTo(it);it.toByteArray()}}finally{doc.close()}}else receiptBytes;sendRaster(ctx,selected,data,printDots,if(test)1 else copies,density,feed)};status="Data sent to printer"}catch(e:CancellationException){throw e}catch(e:Exception){status="Print failed: "+(e.message?:"Connection error")}finally{busy=false}}}
 AlertDialog(onDismissRequest={if(!busy)onClose()},title={Text("Bluetooth Thermal Printer")},text={Column(Modifier.heightIn(max=320.dp).verticalScroll(rememberScrollState())){Text("Paired ESC/POS Classic Bluetooth printers • $dots dots");TextButton(enabled=!busy,onClick={if(allowed(ctx))refresh() else if(Build.VERSION.SDK_INT>=31)permission.launch(Manifest.permission.BLUETOOTH_CONNECT)}){Text("Refresh / Allow Bluetooth")};devices.forEach{(name,address)->Row{RadioButton(selected=selected==address,enabled=!busy,onClick={selected=address;prefs.edit().putString("address",address).apply()});Column{Text(name);Text(address,style=MaterialTheme.typography.bodySmall)}}};Text("Print Width: $printDots dots");Row{TextButton(enabled=!busy&&printDots>256,onClick={printDots-=8;prefs.edit().putInt("width_$dots",printDots).apply()}){Text("−")};TextButton(enabled=!busy&&printDots<dots,onClick={printDots+=8;prefs.edit().putInt("width_$dots",printDots).apply()}){Text("+")}};Text("Receipt Copies: $copies");Row{(1..3).forEach{n->FilterChip(selected=copies==n,enabled=!busy,onClick={copies=n;prefs.edit().putInt("copies",n).apply()},label={Text("$n")})}};Text("Raster Darkness: $density");Slider(value=density.toFloat(),enabled=!busy,onValueChange={density=it.toInt();prefs.edit().putInt("density",density).apply()},valueRange=100f..220f);Text("Paper Feed: $feed lines");Slider(value=feed.toFloat(),enabled=!busy,onValueChange={feed=it.toInt();prefs.edit().putInt("feed",feed).apply()},valueRange=1f..6f,steps=4);Text(status);TextButton(enabled=!busy&&devices.any{it.second==selected},onClick={print(true)}){Text("Test Print")}}},confirmButton={TextButton(enabled=!busy&&devices.any{it.second==selected},onClick={print(false)}){Text("Print Receipt")}},dismissButton={TextButton(enabled=!busy,onClick=onClose){Text("Close")}})
}
