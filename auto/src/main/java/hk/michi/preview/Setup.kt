package hk.michi.preview

import android.Manifest.permission.*
import android.app.Activity
import android.content.pm.PackageManager.PERMISSION_GRANTED
import android.graphics.drawable.GradientDrawable
import android.location.*
import android.os.*
import android.view.*
import android.widget.*
import android.view.ViewGroup.LayoutParams.*

class Setup:Activity() {
    private lateinit var map:PhoneMap
    private lateinit var status:TextView
    private lateinit var gpsButton:Button
    private var tracking=false
    private var visible=false
    private var loadState="載入香港圖資…"
    private var note="香港 · 離線瀏覽"
    private var fix:Fix?=null
    private var first=true
    private val worker=java.util.concurrent.Executors.newSingleThreadExecutor()
    private var job:java.util.concurrent.Future<*>?=null
    private var generation=0
    private val tracker by lazy {Tracker(this){f,msg->
        tracking=trackerActive()
        fix=f
        map.marker=f?.point
        if(f!=null){
            map.camera.move(f.point,if(first) (if(f.precise())19000.0 else 8500.0) else map.camera.scale)
            if(f.precise())first=false
        }
        update(msg)
    }}
    private fun trackerActive():Boolean=tracker.active
    private fun dp(n:Int)=(resources.displayMetrics.density*n).toInt()
    private fun update(value:String) {
        note=value
        status.text=loadState.ifEmpty { value }
        gpsButton.text=if(tracking)"停止定位" else "我的位置"
    }
    private fun button(title:String,action:()->Unit)=Button(this).apply {
        text=title
        textSize=15f
        setTextColor(0xff092530.toInt())
        background=GradientDrawable().apply { cornerRadius=dp(18).toFloat();setColor(0xff72e6ce.toInt()) }
        setPadding(dp(12),0,dp(12),0)
        setOnClickListener { action() }
    }
    override fun onCreate(state:Bundle?) {
        super.onCreate(state)
        val root=LinearLayout(this).apply {
            orientation=LinearLayout.VERTICAL
            setBackgroundColor(0xff091822.toInt())
            setOnApplyWindowInsetsListener { v,i ->
                @Suppress("DEPRECATION")
                v.setPadding(i.systemWindowInsetLeft,i.systemWindowInsetTop,i.systemWindowInsetRight,i.systemWindowInsetBottom)
                i
            }
        }
        fun label(value:String,size:Float)=TextView(this).apply {
            text=value; textSize=size
            setTextColor(0xffe3f5fc.toInt())
            setPadding(dp(12),dp(5),dp(6),dp(5))
        }
        val bar=LinearLayout(this).apply { gravity=Gravity.CENTER_VERTICAL;setPadding(0,dp(6),dp(10),dp(6)) }
        val title=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL }
        title.addView(label("Michi Drive",18f))
        status=label(loadState,13f).apply { setTextColor(0xff72e6ce.toInt()) }
        title.addView(status)
        bar.addView(title,LinearLayout.LayoutParams(0,WRAP_CONTENT,1f))
        gpsButton=button("我的位置") { if(tracking)stop() else startGps() }
        bar.addView(gpsButton)
        root.addView(bar)
        val frame=FrameLayout(this)
        map=PhoneMap(this,{if(tracking)stop()},{ok ->
            loadState=if(ok)"" else "圖資載入失敗"
            update(note)
        },{p->if(p.inHK())options(Place(3,p,"地圖選點"))})
        if(state!=null)map.camera.move(Point(state.getDouble("x"),state.getDouble("y")),state.getDouble("zoom"))
        frame.addView(map,FrameLayout.LayoutParams(MATCH_PARENT,MATCH_PARENT))
        val controls=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL }
        fun control(text:String,desc:String,action:()->Unit) {
            controls.addView(button(text,action).apply { contentDescription=desc },LinearLayout.LayoutParams(dp(56),dp(48)).apply { topMargin=dp(6) })
        }
        control("＋","放大"){map.zoom(1.7)}
        control("−","縮小"){map.zoom(1/1.7)}
        control("全港","查看全港"){
            stop()
            val d=resources.displayMetrics.density
            map.camera.move(Point(114.15,22.36),minOf(map.width/(0.76*d),map.height/(0.55*d)))
            map.invalidate()
        }
        frame.addView(controls,FrameLayout.LayoutParams(WRAP_CONTENT,WRAP_CONTENT,Gravity.END or Gravity.CENTER_VERTICAL).apply { marginEnd=dp(12) })
        root.addView(frame,LinearLayout.LayoutParams(MATCH_PARENT,0,1f))
        val menu=LinearLayout(this).apply {setPadding(dp(6),dp(4),dp(6),0)}
        fun item(text:String, action:()->Unit){
            menu.addView(button(text,action).apply {textSize=14f;setPadding(0,0,0,0)},LinearLayout.LayoutParams(0,dp(48),1f).apply{setMargins(dp(2),0,dp(2),0)})
        }
        item("搜尋"){search()}
        item("收藏"){saved()}
        item("路線"){summary()}
        item("日夜"){Shared.day=!Shared.day;Shared.notifyViews();map.invalidate()}
        root.addView(menu)
        root.addView(label("停車預覽  ·  © OpenStreetMap contributors  ·  ODbL",11f).apply {
            setOnClickListener {
                android.app.AlertDialog.Builder(this@Setup).setTitle("Michi Drive 0.0.5")
                    .setMessage("香港道路 · openstreetmap.org/copyright\n地區標籤只供參考。拖動會停止手機定位。\nAndroid Auto 請在投影主機開啟 Michi Drive Preview。僅供停車測試。")
                    .setPositiveButton("關閉",null).show()
            }
        })
        setContentView(root)
    }
    override fun onSaveInstanceState(outState:Bundle) {
        super.onSaveInstanceState(outState)
        outState.putDouble("x",map.camera.center.x)
        outState.putDouble("y",map.camera.center.y)
        outState.putDouble("zoom",map.camera.scale)
    }
    private fun startGps() {
        if(!visible)return
        if(checkSelfPermission(ACCESS_FINE_LOCATION)!=PERMISSION_GRANTED) {
            requestPermissions(arrayOf(ACCESS_FINE_LOCATION,ACCESS_COARSE_LOCATION),3)
            return
        }
        first=true
        tracker.start()
    }
    override fun onRequestPermissionsResult(code:Int,permissions:Array<out String>,results:IntArray) {
        super.onRequestPermissionsResult(code,permissions,results)
        if(code==3 && checkSelfPermission(ACCESS_FINE_LOCATION)==PERMISSION_GRANTED)startGps()
        else update("未授權精確定位 · 可瀏覽")
    }
    private fun stop(msg:String="香港 · 離線瀏覽"){
        tracker.stop();fix=null;tracking=false;map.marker=null;update(msg)
    }
    private fun alert()=android.app.AlertDialog.Builder(this)
    private fun toast(msg:String)=Toast.makeText(this,msg,Toast.LENGTH_SHORT).show()
    private fun search(){
        val atlas=Shared.atlas?:return toast("圖資未就緒")
        val input=EditText(this).apply {hint="地區、街道或地點";setSingleLine()}
        alert().setTitle("香港離線搜尋").setView(input).setNegativeButton("取消",null)
            .setPositiveButton("搜尋"){_,_->
                val origin=map.camera.center
                val query=input.text.toString()
                worker.submit {
                    val list=atlas.search(query,origin)
                    runOnUiThread {
                        if(!visible || isDestroyed)return@runOnUiThread
                        if(list.isEmpty())toast("找不到地點，試試較短名稱")
                        else choose("搜尋結果",list)
                    }
                }
            }.show()
    }
    private fun choose(title:String,list:List<Place>){
        alert().setTitle(title).setItems(list.map{it.name}.toTypedArray()){_,i->options(list[i])}.show()
    }
    private val prefs by lazy {getSharedPreferences("places",MODE_PRIVATE)}
    private fun saved(){
        val places=prefs.all.map { (key,name)->
            Place(3,Point(key.substringBefore(",").toDouble(),key.substringAfter(",").toDouble()),name.toString())
        }.sortedBy{it.name}
        if(places.isEmpty())toast("長按地圖或搜尋地點後可收藏") else choose("收藏地點",places)
    }
    private fun showPlan(){
        val d=map.d.toDouble()
        Shared.fit(map.camera,map.width/d,map.height/d)
        map.invalidate()
    }
    private fun options(dest:Place){
        val key="${dest.p.x},${dest.p.y}"
        val live=fix?.takeIf{it.precise()}
        val from=live?.point?:map.camera.center
        val origin=if(live!=null)"目前位置" else "地圖中心"
        val fav=prefs.contains(key)
        alert().setTitle(dest.name).setItems(arrayOf("在地圖顯示","從"+origin+"預覽路線",if(fav)"取消收藏" else "加入收藏")){_,i->
            when(i){
                0->{ cancelJob();stop(dest.name);Shared.select(dest);showPlan() }
                1->{
                    cancelJob()
                    val token=generation
                    stop("計算中…")
                    val atlas=Shared.atlas
                    job=worker.submit {
                        val plan=atlas?.route(from,dest.p)
                        runOnUiThread {
                            if(token!=generation || isDestroyed)return@runOnUiThread
                            Shared.select(dest,plan)
                            showPlan()
                            update(if(plan==null)"找不到連通道路" else "預覽 ${plan.metres} m · ${dest.name}")
                            if(visible)summary()
                        }
                    }
                }
                else->{
                    if(fav)prefs.edit().remove(key).apply()
                    else prefs.edit().putString(key,if(dest.name=="地圖選點")"選點 %.4f, %.4f".format(dest.p.y,dest.p.x) else dest.name).apply()
                    toast(if(fav)"已取消收藏" else "已收藏於手機")
                }
            }
        }.show()
    }
    private fun cancelJob(){generation++;job?.cancel(true)}
    private fun summary(){
        val dest=Shared.target?:return toast("搜尋或長按目的地，從定位或地圖中心預覽")
        val plan=Shared.plan
        val text=if(plan==null)"尚未有路線" else
            "約 ${plan.metres} m · 只供預覽，非行車指引。起終點吸附至附近道路。\n\n"+plan.streets.joinToString(" → ")
        alert().setTitle(dest.name).setMessage(text)
            .setPositiveButton("查看"){_,_->stop();showPlan()}
            .setNeutralButton("重新選擇"){_,_->options(dest)}
            .setNegativeButton("清除"){_,_->cancelJob();Shared.select(null);map.invalidate();update("已清除")}.show()
    }
    override fun onStart(){super.onStart();visible=true;map.invalidate()}
    override fun onStop(){visible=false;stop();super.onStop()}
    override fun onDestroy(){cancelJob();worker.shutdownNow();map.close();super.onDestroy()}
}
