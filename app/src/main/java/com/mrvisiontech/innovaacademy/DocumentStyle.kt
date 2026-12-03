package com.mrvisiontech.innovaacademy

import android.graphics.*

internal object DocumentStyle {
 val navy = Color.rgb(15,48,82)
 val teal = Color.rgb(0,107,84)
 val ink = Color.rgb(25,42,46)
 val muted = Color.rgb(77,94,99)
 fun header(context:android.content.Context,c:Canvas, subtitle:String, height:Float, accent:Int=teal){
  val p=Paint(Paint.ANTI_ALIAS_FLAG)
  p.shader=LinearGradient(0f,0f,595f,height,navy,accent,Shader.TileMode.CLAMP)
  c.drawRect(0f,0f,595f,height,p);p.shader=null
  p.color=Color.WHITE;p.typeface=Typeface.DEFAULT_BOLD;p.textSize=25f
  c.drawText("INNOVA ACADEMY",32f,43f,p)
  p.typeface=Typeface.DEFAULT;p.textSize=14f;c.drawText(subtitle,32f,75f,p)
  drawAcademyBrand(context,c,487f,12f,80f)
  p.color=Color.rgb(242,190,85);c.drawRect(32f,height-12f,100f,height-8f,p)
 }
 fun footer(c:Canvas,page:String){
  val p=Paint(Paint.ANTI_ALIAS_FLAG);p.color=Color.rgb(210,222,226);c.drawRect(32f,792f,563f,793f,p)
  p.color=muted;p.textSize=10f;c.drawText("INNOVA ACADEMY  |  MR VisionTech",32f,810f,p)
  p.textAlign=Paint.Align.RIGHT;c.drawText(page,563f,810f,p)
 }
}
