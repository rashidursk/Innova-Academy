package com.mrvisiontech.innovaacademy

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp

@Composable internal fun AcademyBrand(modifier: Modifier = Modifier) {
 Image(painterResource(R.drawable.academy_brand), contentDescription = "Innova Academy", modifier = modifier.clip(RoundedCornerShape(12.dp)).background(Color.White))
}
internal fun drawAcademyBrand(context: Context, canvas: Canvas, x: Float, y: Float, size: Float) {
 val bitmap = BitmapFactory.decodeResource(context.resources, R.drawable.academy_brand) ?: return
 try { canvas.drawBitmap(bitmap, null, RectF(x,y,x+size,y+size), Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)) } finally { bitmap.recycle() }
}
