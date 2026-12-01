package com.mrvisiontech.innovaacademy
import android.graphics.Paint
import android.graphics.Color
import android.graphics.pdf.PdfDocument
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import org.json.JSONObject

@Composable fun ReceiptExport(charge:JSONObject,payment:JSONObject){
 val ctx=LocalContext.current;var status by remember{mutableStateOf("")}
 val launcher=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")){uri->if(uri!=null){try{val doc=PdfDocument();try{val page=doc.startPage(PdfDocument.PageInfo.Builder(595,420,1).create());val c=page.canvas;val p=Paint(Paint.ANTI_ALIAS_FLAG);p.color=Color.rgb(0,95,76);c.drawRect(0f,0f,595f,82f,p);p.color=Color.WHITE;p.textSize=24f;c.drawText("INNOVA ACADEMY",32f,35f,p);p.textSize=15f;c.drawText("FEE PAYMENT RECEIPT",32f,62f,p);p.color=Color.BLACK;val lines=listOf("Receipt: "+payment.optString("receipt"),"Student: "+charge.optString("name"),"Fee: "+charge.optString("kind")+" / "+charge.optString("period"),"Payment date: "+payment.optString("date"),"Method: "+payment.optString("method"),"Amount received: INR "+payment.optString("amount"),"Original charge: INR "+charge.optString("amount"),"Discount: INR "+charge.optString("discount"),"Current outstanding: INR "+charge.optString("due"),"Outstanding reflects current balance, not historical balance.");lines.forEachIndexed{i,s->p.textSize=13f;p.textSize=13f*minOf(1f,530f/p.measureText(s).coerceAtLeast(1f));c.drawText(s.replace('\n',' '),32f,110f+i*26f,p)};doc.finishPage(page);ctx.contentResolver.openOutputStream(uri)?.use{doc.writeTo(it)}?:error("No output")}finally{doc.close()};status="Receipt saved"}catch(e:Exception){status="Receipt export failed"}}}
 TextButton(onClick={launcher.launch(payment.optString("receipt","receipt")+".pdf")}){Text("Save PDF Receipt")};if(status.isNotEmpty())Text(status)
}
