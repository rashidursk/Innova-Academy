package com.mrvisiontech.smartnotes

import android.app.Dialog
import android.content.Context
import android.graphics.*
import android.view.*
import android.widget.*

internal class DrawingPad(context: Context): View(context) {
 private data class Stroke(val path: Path,val color:Int,val width:Float)
 private val strokes=mutableListOf<Stroke>()
 private val redo=mutableListOf<Stroke>()
 private var active:Stroke?=null
 var ink=Color.BLACK
 var thickness=5f
 private val paint=Paint(Paint.ANTI_ALIAS_FLAG).apply { style=Paint.Style.STROKE; strokeCap=Paint.Cap.ROUND; strokeJoin=Paint.Join.ROUND }
 private fun render(c:Canvas){c.drawColor(Color.WHITE); for(s in strokes){paint.color=s.color;paint.strokeWidth=s.width;c.drawPath(s.path,paint)}}
 override fun onDraw(canvas:Canvas){super.onDraw(canvas);render(canvas)}
 override fun onTouchEvent(e:MotionEvent):Boolean {
 when(e.actionMasked){
 MotionEvent.ACTION_DOWN->{if(strokes.size>=2000)return false; val p=Path().apply{moveTo(e.x,e.y);lineTo(e.x+0.1f,e.y)};active=Stroke(p,ink,thickness);strokes.add(active!!);redo.clear()}
 MotionEvent.ACTION_MOVE->{active?.let { s-> for(i in 0 until e.historySize)s.path.lineTo(e.getHistoricalX(i),e.getHistoricalY(i));s.path.lineTo(e.x,e.y)}}
 MotionEvent.ACTION_UP->{active?.path?.lineTo(e.x,e.y);active=null;performClick()}
 MotionEvent.ACTION_CANCEL->{active=null}
 else->return true
 };invalidate();return true
 }
 override fun performClick():Boolean {super.performClick();return true}
 private fun undo(){if(strokes.isNotEmpty()){redo.add(strokes.removeAt(strokes.lastIndex));invalidate()}}
 private fun redoStroke(){if(redo.isNotEmpty()){strokes.add(redo.removeAt(redo.lastIndex));invalidate()}}
 companion object {
 fun open(activity:android.app.Activity,onSave:(Bitmap)->Unit){
 val dialog=Dialog(activity,android.R.style.Theme_Material_Light_NoActionBar)
 val root=LinearLayout(activity).apply{orientation=LinearLayout.VERTICAL;setBackgroundColor(0xffeef2fa.toInt())}
 fun dp(n:Int)=(n*activity.resources.displayMetrics.density+0.5f).toInt()
 androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(root){v,i->val b=i.getInsets(androidx.core.view.WindowInsetsCompat.Type.systemBars() or androidx.core.view.WindowInsetsCompat.Type.displayCutout());v.setPadding(b.left+dp(8),b.top+dp(8),b.right+dp(8),b.bottom+dp(8));i}
 fun bg(c:Int)=android.graphics.drawable.GradientDrawable().apply{setColor(c);cornerRadius=dp(14).toFloat()}
 fun tr(s:String)=UiLanguage.translate(activity,s)
 val pad=DrawingPad(activity)
 fun row():LinearLayout=LinearLayout(activity).also{root.addView(it)}
 fun button(row:LinearLayout,label:String,action:()->Unit){row.addView(TextView(activity).apply{text=tr(label);gravity=17;setTextColor(Color.WHITE);textSize=13f;minHeight=dp(48);background=bg(when(label){"Save PNG"->0xff2455ad.toInt();"Clear"->0xffad2947.toInt();"Eraser"->0xff673ab7.toInt();"Redo"->0xff985608.toInt();else->0xff00796b.toInt()});setOnClickListener{action()}},LinearLayout.LayoutParams(0,-2,1f).apply{setMargins(dp(3),dp(3),dp(3),dp(3))})}
 val top=row();button(top,"Cancel"){dialog.dismiss()};button(top,"Save PNG"){
 if(pad.width>0 && pad.height>0 && pad.strokes.isNotEmpty()){
 val bitmap=Bitmap.createBitmap(pad.width,pad.height,Bitmap.Config.ARGB_8888);pad.render(Canvas(bitmap));try{onSave(bitmap);dialog.dismiss()}finally{bitmap.recycle()}
 }else Toast.makeText(activity,"Draw something first",Toast.LENGTH_SHORT).show()
 }
 val colors=row(); val swatches=mutableListOf<TextView>(); listOf("Black" to Color.BLACK,"Blue" to 0xff2455d6.toInt(),"Red" to 0xffdc2626.toInt(),"Green" to 0xff15803d.toInt(),"Purple" to 0xff7c3aed.toInt(),"Orange" to 0xffea580c.toInt(),"Pink" to 0xffdb2777.toInt(),"Teal" to 0xff0891b2.toInt()).forEach{(name,color)->val chip=TextView(activity).apply{gravity=17;text=if(color==pad.ink) "✓" else "";setTextColor(Color.WHITE);textSize=20f;contentDescription=tr(name);background=bg(color);setOnClickListener{pad.ink=color;swatches.forEach{it.text=""};text="✓"}};swatches.add(chip);colors.addView(chip,LinearLayout.LayoutParams(0,dp(44),1f).apply{setMargins(dp(2),dp(4),dp(2),dp(4))})}

 val actions=row();button(actions,"Undo"){pad.undo()};button(actions,"Redo"){pad.redoStroke()};button(actions,"Eraser"){pad.ink=Color.WHITE;swatches.forEach{it.text=""}};button(actions,"Clear"){android.app.AlertDialog.Builder(activity).setMessage("Clear drawing?").setPositiveButton("Clear"){_,_->pad.strokes.clear();pad.redo.clear();pad.invalidate()}.setNegativeButton("Cancel",null).show()}
 root.addView(SeekBar(activity).apply{max=29;progress=4;contentDescription="Pen thickness";setOnSeekBarChangeListener(object:SeekBar.OnSeekBarChangeListener{override fun onProgressChanged(s:SeekBar?,p:Int,fromUser:Boolean){pad.thickness=(p+1).toFloat()};override fun onStartTrackingTouch(s:SeekBar?){};override fun onStopTrackingTouch(s:SeekBar?){} })})
 root.addView(pad,LinearLayout.LayoutParams(-1,0,1f));dialog.setContentView(root);dialog.window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE);dialog.show();dialog.window?.let{androidx.core.view.WindowCompat.setDecorFitsSystemWindows(it,false);it.setLayout(-1,-1);androidx.core.view.WindowCompat.getInsetsController(it,it.decorView).isAppearanceLightStatusBars=true;androidx.core.view.WindowCompat.getInsetsController(it,it.decorView).isAppearanceLightNavigationBars=true};androidx.core.view.ViewCompat.requestApplyInsets(root)
 }
 }
}
