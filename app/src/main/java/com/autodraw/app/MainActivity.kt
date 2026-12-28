package com.autodraw.app

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.os.Build
import android.view.Gravity
import android.view.View
import android.widget.*
import android.graphics.Color
import android.graphics.RectF

class MainActivity : Activity() {
    private val pickCode = 42
    private var bitmap: Bitmap? = null
    private var strokes: List<Stroke> = emptyList()
    private lateinit var preview: PreviewView
    private lateinit var status: TextView
    private lateinit var speed: SeekBar
    private lateinit var x1: EditText; private lateinit var y1: EditText
    private lateinit var x2: EditText; private lateinit var y2: EditText
    @Volatile private var running = false
    @Volatile private var paused = false
    private var index = 0
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.rgb(15,18,32)
        window.navigationBarColor = Color.rgb(15,18,32)
        val root = LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; setPadding(18,18,18,18); setBackgroundColor(Color.rgb(12,15,27)) }
        val title = TextView(this).apply { text="AUTODRAW  /  自动绘画"; textSize=22f; setTextColor(Color.WHITE); gravity=Gravity.CENTER_VERTICAL }
        root.addView(title, LinearLayout.LayoutParams(-1,58))
        status = TextView(this).apply { text="状态：等待导入图片"; setTextColor(Color.rgb(180,190,215)); textSize=14f }
        root.addView(status)
        preview = PreviewView(this)
        root.addView(preview, LinearLayout.LayoutParams(-1,0,1f).apply { topMargin=12; bottomMargin=12 })
        val row1 = LinearLayout(this)
        row1.addView(btn("导入图片") { pickImage() }, weight())
        row1.addView(btn("生成轨迹") { generate() }, weight())
        row1.addView(btn("无障碍设置") { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }, weight())
        root.addView(row1)
        val row2 = LinearLayout(this)
        row2.addView(btn("悬浮球") { enableBubble() }, weight())
        row2.addView(btn("内部预览") { status.text="已生成 ${strokes.size} 条轨迹；内部预览可查看导入图像。" }, weight())
        row2.addView(btn("开始绘画") { startDrawing() }, weight())
        root.addView(row2)
        val row3=LinearLayout(this)
        row3.addView(btn("暂停/继续") { paused=!paused; status.text=if(paused)"已暂停" else "继续绘画" }, weight())
        row3.addView(btn("停止") { running=false; paused=false; status.text="已停止" }, weight())
        root.addView(row3)
        root.addView(TextView(this).apply { text="绘画速度"; setTextColor(Color.WHITE); setPadding(0,10,0,0) })
        speed=SeekBar(this).apply { max=90; progress=35 }
        root.addView(speed)
        root.addView(TextView(this).apply { text="游戏画布区域（屏幕百分比 0–100）"; setTextColor(Color.WHITE); setPadding(0,8,0,4) })
        val region=LinearLayout(this)
        x1=field("左 X","10"); y1=field("上 Y","15"); x2=field("右 X","90"); y2=field("下 Y","85")
        listOf(x1,y1,x2,y2).forEach { region.addView(it, LinearLayout.LayoutParams(0,52,1f)) }
        root.addView(region)
        setContentView(root)
    }
    private fun weight()=LinearLayout.LayoutParams(0,52,1f).apply { setMargins(3,6,3,6) }
    private fun btn(t:String, f:()->Unit)=Button(this).apply { text=t; textSize=12f; setOnClickListener { f() } }
    private fun field(hint:String,value:String)=EditText(this).apply { this.hint=hint; setText(value); setTextColor(Color.WHITE); textSize=13f; inputType=2; setPadding(5,0,5,0) }
    private fun pickImage() { val i=Intent(Intent.ACTION_OPEN_DOCUMENT).apply { type="image/*"; addCategory(Intent.CATEGORY_OPENABLE) }; startActivityForResult(i,pickCode) }
    @Deprecated("Deprecated in Android API")
    override fun onActivityResult(requestCode:Int,resultCode:Int,data:Intent?) {
        super.onActivityResult(requestCode,resultCode,data)
        if(requestCode==pickCode && resultCode==RESULT_OK) {
            val uri=data?.data ?: return
            try {
                contentResolver.takePersistableUriPermission(uri,Intent.FLAG_GRANT_READ_URI_PERMISSION)
                bitmap=contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
                preview.image=bitmap; strokes=emptyList(); status.text="图片已导入：${bitmap?.width}×${bitmap?.height}"
            } catch(e:Exception) { status.text="图片读取失败：${e.message}" }
        }
    }
    private fun generate() {
        val b=bitmap ?: run { status.text="请先导入图片"; return }
        strokes=Trajectory.fromBitmap(b)
        preview.paths=strokes
        preview.invalidate()
        status.text="轨迹生成完成：${strokes.size} 条（按行提取颜色区域）"
    }
    private fun enableBubble() {
        if(!Settings.canDrawOverlays(this)) { startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,Uri.parse("package:$packageName"))); return }
        startService(Intent(this,FloatingService::class.java)); status.text="悬浮球已启动"
    }
    private fun startDrawing() {
        val svc=DrawAccessibilityService.instance
        if(svc==null) { status.text="请先在系统无障碍设置中启用 AutoDraw 服务"; return }
        if(strokes.isEmpty()) { generate(); if(strokes.isEmpty()) return }
        val a=windowManager.currentWindowMetrics.bounds
        val left=(a.width()*percent(x1,10)).toFloat(); val top=(a.height()*percent(y1,15)).toFloat()
        val right=(a.width()*percent(x2,90)).toFloat(); val bottom=(a.height()*percent(y2,85)).toFloat()
        if(right<=left || bottom<=top) { status.text="绘画区域无效，请检查坐标"; return }
        running=true; paused=false; index=0
        status.text="正在绘画… 请切换到目标游戏并保持画布可见"
        drawNext(svc,left,top,right,bottom)
    }
    private fun percent(v:EditText,d:Int):Float=(v.text.toString().toIntOrNull()?:d).coerceIn(0,100)/100f
    private fun drawNext(svc:DrawAccessibilityService,l:Float,t:Float,r:Float,b:Float) {
        if(!running) return
        if(paused) { preview.postDelayed({ drawNext(svc,l,t,r,b) },250); return }
        if(index>=strokes.size) { running=false; status.text="绘画完成"; return }
        val s=strokes[index++]
        val pts=s.points.map { (x,y) -> (l+x*(r-l)) to (t+y*(b-t)) }
        val duration=(2200-(speed.progress*20)).toLong().coerceAtLeast(250)
        svc.draw(pts,duration) { ok ->
            runOnUiThread { status.text="绘画中：$index / ${strokes.size}" }
            if(!ok) { running=false; runOnUiThread { status.text="手势被系统取消，已停止" } }
            else preview.post { drawNext(svc,l,t,r,b) }
        }
    }
    override fun onDestroy() { running=false; super.onDestroy() }

    class PreviewView(c:android.content.Context):View(c) {
        var image:Bitmap?=null; var paths:List<Stroke> = emptyList()
        private val p=android.graphics.Paint(3)
        override fun onDraw(canvas:android.graphics.Canvas) {
            super.onDraw(canvas); canvas.drawColor(Color.rgb(25,29,46))
            val bmp=image
            if(bmp!=null) {
                val scale=minOf(width.toFloat()/bmp.width,height.toFloat()/bmp.height)
                val w=bmp.width*scale; val h=bmp.height*scale
                val dst=RectF((width-w)/2,(height-h)/2,(width+w)/2,(height+h)/2)
                p.alpha=190; canvas.drawBitmap(bmp,null,dst,p); p.alpha=255
            }
            if(paths.isNotEmpty()) {
                p.style=android.graphics.Paint.Style.STROKE; p.strokeWidth=2f
                for(s in paths) { p.color=s.color; val a=s.points[0]; val z=s.points[1]; canvas.drawLine(a.first*width,a.second*height,z.first*width,z.second*height,p) }
                p.style=android.graphics.Paint.Style.FILL
            }
        }
    }
}
