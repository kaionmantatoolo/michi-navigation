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

class Setup:androidx.appcompat.app.AppCompatActivity() {
    private lateinit var map:PhoneMap
    private lateinit var status:TextView
    private lateinit var gpsButton:Button
    private var tracking=false
    private var visible=false
    private var loadState="載入香港圖資…"
    private var note="香港 · 離線瀏覽"
    private var fix:Fix?=null

    private val worker=java.util.concurrent.Executors.newSingleThreadExecutor()
    private var job:java.util.concurrent.Future<*>?=null
    private var generation=0
    private val tracker:Tracker by lazy {Tracker(this){f,msg->
        tracking=trackerActive()
        fix=f
        fixTime=SystemClock.elapsedRealtime()-(f?.age?:0L)
        map.marker=f?.point
        if(f!=null && following)map.camera.move(f.point)
        if(f?.precise()==true)pending?.let{calculate(it,f.point)}
        if(!tracking && pending!=null){failure=msg;pending=null}
        update(msg)
    }}
    private fun trackerActive():Boolean=tracker.active
    private fun dp(n:Int)=(resources.displayMetrics.density*n).toInt()
    private val day get()=Shared.day
    private val ink get()=if(day)0xff102b30.toInt() else 0xffe8f4f6.toInt()
    private val accent get()=if(day)0xff006958.toInt() else 0xff77e6cc.toInt()
    private val panel get()=if(day)0xfff7faf8.toInt() else 0xff11242c.toInt()
    private val surface get()=if(day)0xffdeebe8.toInt() else 0xff223a44.toInt()
    private lateinit var routeTitle:TextView
    private var following=false
    private var manual:Place?=null
    private var fixTime=0L
    private var calculating=false
    private var failure:String?=null
    private fun live()=fix?.takeIf{it.precise() && SystemClock.elapsedRealtime()-fixTime<15000}
    private fun update(value:String) {
        note=value
        val plan=Shared.plan
        routeTitle.text=Shared.target?.name?.substringBefore(" · ")?:"Michi Drive"
        status.text=loadState.ifEmpty {
            when {
                calculating -> "計算路線中…"
                failure!=null -> failure!!
                plan!=null -> "%.1f km  ·  路線預覽".format(plan.metres/1000.0)
                manual!=null -> "起點 · "+manual!!.name
                else -> value
            }
        }
        gpsButton.text=if(!tracking)"定位" else if(following)"停止" else "跟隨"
    }
    private fun action(label:String,primary:Boolean=false,icon:String="",click:()->Unit)=
        com.google.android.material.button.MaterialButton(this).apply {
            text=label;isAllCaps=false;textSize=15f
            minWidth=0;minimumWidth=0;minHeight=0;minimumHeight=0
            insetTop=0;insetBottom=0
            setPadding(dp(6),0,dp(6),0)
            cornerRadius=dp(if(primary)20 else 27)
            backgroundTintList=android.content.res.ColorStateList.valueOf(if(primary)accent else surface)
            val fg=if(primary)panel else ink
            setTextColor(fg)
            if(icon.isNotEmpty()){
                this.icon=Glyph(icon,dp(21))
                iconTint=android.content.res.ColorStateList.valueOf(fg)
                iconGravity=com.google.android.material.button.MaterialButton.ICON_GRAVITY_TEXT_START
                iconPadding=dp(if(label.isEmpty())0 else 6)
            }
            setOnClickListener { click() }
        }
    override fun onCreate(state:Bundle?) {
        if(day)setTheme(R.style.MichiLight)
        super.onCreate(state)
        val wide=resources.configuration.screenWidthDp>=600 || resources.configuration.screenWidthDp>resources.configuration.screenHeightDp
        val root=LinearLayout(this).apply {
            orientation=if(wide)LinearLayout.HORIZONTAL else LinearLayout.VERTICAL
            setBackgroundColor(panel)
            setOnApplyWindowInsetsListener { v,i ->
                @Suppress("DEPRECATION")
                v.setPadding(i.systemWindowInsetLeft,i.systemWindowInsetTop,i.systemWindowInsetRight,i.systemWindowInsetBottom)
                i
            }
        }
        fun label(value:String,size:Float)=TextView(this).apply {
            text=value;textSize=size;setTextColor(ink)
            setSingleLine();ellipsize=android.text.TextUtils.TruncateAt.END
        }
        val frame=FrameLayout(this)
        map=PhoneMap(this,{following=false;update(note)},{ok ->
            loadState=if(ok)"" else "圖資載入失敗"
            update(note)
        },{p->if(p.inHK())options(Place(3,p,"地圖選點"))})
        if(state!=null){
            map.camera.move(Point(state.getDouble("x"),state.getDouble("y")),state.getDouble("zoom"))
            state.getString("start")?.let{manual=Place(3,Point(state.getDouble("sx"),state.getDouble("sy")),it)}
        }
        frame.addView(map,FrameLayout.LayoutParams(MATCH_PARENT,MATCH_PARENT))
        val controls=LinearLayout(this).apply {
            orientation=LinearLayout.VERTICAL
            background=GradientDrawable().apply {cornerRadius=dp(26).toFloat();setColor(panel)}
            elevation=dp(4).toFloat()
            setPadding(dp(3),dp(3),dp(3),dp(3))
        }
        fun control(desc:String,iconName:String,click:()->Unit) {
            controls.addView(action("",false,iconName,click).apply {
                contentDescription=desc;tooltipText=desc
                backgroundTintList=android.content.res.ColorStateList.valueOf(panel)
            },LinearLayout.LayoutParams(dp(48),dp(48)))
        }
        control("放大","plus"){map.zoom(1.7)}
        control("縮小","minus"){map.zoom(1/1.7)}
        control("全港","fit"){
            following=false;update(note)
            val d=map.d
            map.camera.move(Point(114.15,22.36),minOf(map.width/(0.76*d),map.height/(0.55*d)))
            map.invalidate()
        }
        frame.addView(controls,FrameLayout.LayoutParams(WRAP_CONTENT,WRAP_CONTENT,Gravity.END or Gravity.CENTER_VERTICAL).apply {marginEnd=dp(12)})
        frame.addView(label("停車預覽  ·  © OpenStreetMap contributors",11f).apply {
            setBackgroundColor(panel);setPadding(dp(8),dp(4),dp(8),dp(4))
            setOnClickListener {alert().setTitle("Michi Drive 0.0.6").setMessage("香港道路 · ODbL 1.0\nopenstreetmap.org/copyright\n路線只供預覽。拖動地圖會暫停跟隨，定位仍然運作。").setPositiveButton("關閉",null).show()}
        },FrameLayout.LayoutParams(WRAP_CONTENT,WRAP_CONTENT,Gravity.BOTTOM or Gravity.START))
        root.addView(frame,LinearLayout.LayoutParams(if(wide)0 else MATCH_PARENT,if(wide)MATCH_PARENT else 0,1f))
        val dock=LinearLayout(this).apply {
            orientation=LinearLayout.VERTICAL
            setPadding(dp(14),dp(12),dp(14),dp(12))
        }
        val info=LinearLayout(this).apply {gravity=Gravity.CENTER_VERTICAL}
        val line=LinearLayout(this).apply {orientation=LinearLayout.VERTICAL}
        routeTitle=label("",21f).apply {typeface=android.graphics.Typeface.DEFAULT_BOLD}
        status=label("",13f).apply {setTextColor(accent)}
        line.addView(routeTitle);line.addView(status)
        info.addView(line,LinearLayout.LayoutParams(0,WRAP_CONTENT,1f))
        gpsButton=action("定位",true,"gps"){
            if(!tracking){following=true;startGps()}
            else if(following)stop()
            else { following=true;fix?.let{map.camera.move(it.point);map.invalidate()};update(note) }
        }
        gpsButton.setOnLongClickListener {stop();true}
        info.addView(gpsButton,LinearLayout.LayoutParams(dp(96),dp(52)))
        dock.addView(info)
        dock.addView(action("搜尋地點或街道",false,"search"){search()}.apply {
            gravity=Gravity.START or Gravity.CENTER_VERTICAL;setPadding(dp(18),0,dp(8),0)
            iconGravity=com.google.android.material.button.MaterialButton.ICON_GRAVITY_START
            textSize=17f
        },LinearLayout.LayoutParams(MATCH_PARENT,dp(56)).apply {topMargin=dp(12)})
        val row=LinearLayout(this)
        fun item(name:String,symbol:String,click:()->Unit) {
            val b=action(name,false,symbol,click).apply {
                contentDescription=if(name.isEmpty())"切換日夜" else name
                shapeAppearanceModel=shapeAppearanceModel.toBuilder().setAllCornerSizes(dp(12).toFloat()).build()
            }
            row.addView(b,LinearLayout.LayoutParams(if(name.isEmpty())dp(52) else 0,dp(52),if(name.isEmpty())0f else 1f).apply {marginStart=if(row.childCount==0)0 else dp(5)})
        }
        item("收藏","star"){saved()}
        item("路線","route"){summary()}
        item("",if(day)"moon" else "sun"){Shared.day=!day;Shared.notifyViews();recreate()}
        dock.addView(row,LinearLayout.LayoutParams(MATCH_PARENT,WRAP_CONTENT).apply{topMargin=dp(8)})
        if(wide){
            val scroll=ScrollView(this).apply {addView(dock)}
            root.addView(scroll,LinearLayout.LayoutParams(dp(if(resources.configuration.screenWidthDp>=780)324 else 270),WRAP_CONTENT).apply{gravity=Gravity.CENTER_VERTICAL})
        }else root.addView(dock)
        setContentView(root)
        update(note)
        if(state?.getBoolean("tracking")==true){
            following=state.getBoolean("follow")
            root.post{if(visible)startGps()}
        }
    }
    override fun onSaveInstanceState(outState:Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean("tracking",tracking)
        outState.putBoolean("follow",following)
        manual?.let{outState.putString("start",it.name);outState.putDouble("sx",it.p.x);outState.putDouble("sy",it.p.y)}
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

        tracker.start()
    }
    override fun onRequestPermissionsResult(code:Int,permissions:Array<out String>,results:IntArray) {
        super.onRequestPermissionsResult(code,permissions,results)
        if(code==3 && checkSelfPermission(ACCESS_FINE_LOCATION)==PERMISSION_GRANTED)startGps()
        else {pending=null;failure=null;update("未授權精確定位 · 可瀏覽")}
    }
    private fun stop(msg:String="香港 · 離線瀏覽"){
        tracker.stop();fix=null;tracking=false;map.marker=null;update(msg)
    }
    private fun alert()=com.google.android.material.dialog.MaterialAlertDialogBuilder(this)
    private fun toast(msg:String)=Toast.makeText(this,msg,Toast.LENGTH_SHORT).show()
    private fun search(start:Boolean=false,destination:Place?=null){
        val atlas=Shared.atlas?:return toast("圖資未就緒")
        val input=EditText(this).apply {hint="地區、街道或地點";setSingleLine()}
        alert().setTitle(if(start)"搜尋起點" else "搜尋目的地").setView(input).setNegativeButton("取消",null)
            .setPositiveButton("搜尋"){_,_->
                val origin=map.camera.center
                val query=input.text.toString()
                worker.submit {
                    val list=atlas.search(query,origin)
                    runOnUiThread {
                        if(!visible || isDestroyed)return@runOnUiThread
                        if(list.isEmpty())toast("找不到地點，試試較短名稱")
                        else if(start)alert().setTitle("選擇起點").setItems(list.map{it.name}.toTypedArray()){_,i->
                            cancelJob();following=false;manual=list[i];failure=null
                            if(destination!=null)calculate(destination,list[i].p)
                            else {Shared.select(null);map.camera.move(list[i].p);map.invalidate();update(note);search()}
                        }.show()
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
        val fav=prefs.contains(key)
        val from=manual?.name ?: if(live()!=null)"目前位置" else "地圖中心"
        alert().setTitle(dest.name).setItems(arrayOf("從 $from 規劃路線","設為起點，搜尋目的地","從我的位置規劃","只在地圖顯示",if(fav)"取消收藏" else "加入收藏")){_,i->
            when(i){
                0->calculate(dest,manual?.p?:live()?.point?:map.camera.center)
                1->{cancelJob();manual=dest;following=false;failure=null;Shared.select(null);map.camera.move(dest.p);map.invalidate();update(note);search()}
                2->{
                    manual=null
                    val now=live()
                    if(now!=null)calculate(dest,now.point)
                    else {
                        cancelJob();Shared.select(dest);failure="等待精確定位，取得後自動計路"
                        pending=dest
                        if(!tracking)startGps()
                        update(note)
                        toast("等候定位，或按路線改用地圖中心")
                    }
                }
                3->{cancelJob();following=false;failure=null;Shared.select(dest);update("已選目的地");showPlan()}
                else->{
                    if(fav)prefs.edit().remove(key).apply()
                    else prefs.edit().putString(key,if(dest.name=="地圖選點")"選點 %.4f, %.4f".format(dest.p.y,dest.p.x) else dest.name).apply()
                    toast(if(fav)"已取消收藏" else "已收藏於手機")
                }
            }
        }.show()
    }
    private var pending:Place?=null
    private fun calculate(dest:Place,from:Point){
        val atlas=Shared.atlas?:return toast("圖資未就緒")
        cancelJob()
        val token=generation
        following=false
        calculating=true
        failure=null
        Shared.select(dest)
        update("計算中…")
        map.invalidate()
        job=worker.submit {
            val plan=atlas.route(from,dest.p)
            runOnUiThread {
                if(token!=generation || isDestroyed)return@runOnUiThread
                calculating=false
                failure=when {
                    plan!=null -> null
                    distance(from,dest.p)<30 -> "起終點太近，請重選起點"
                    else -> "未找到連通車路，請改選附近路口"
                }
                Shared.select(dest,plan)
                if(plan!=null)showPlan() else map.invalidate()
                update("路線預覽")
                if(plan==null && visible)summary()
            }
        }
    }
    private fun cancelJob(){generation++;job?.cancel(true);calculating=false;pending=null}
    private fun summary(){
        if(calculating)return toast("正在計算路線")
        val dest=Shared.target
        if(dest==null){
            alert().setTitle("規劃路線").setItems(arrayOf("搜尋目的地","搜尋起點，再選目的地","清除自訂起點")){_,i->
                when(i){0->search();1->search(true);else->{manual=null;update("香港 · 離線瀏覽")}}
            }.show()
            return
        }
        val plan=Shared.plan
        val text=if(plan==null)failure?:"已選目的地，請選擇起點" else
            "約 ${plan.metres} m · 只供停車預覽。起終點吸附至附近道路。\n\n"+plan.streets.joinToString(" → ")
        alert().setTitle(dest.name).setMessage(text)
            .setPositiveButton(if(plan==null)"選起點" else "查看全程"){_,_->
                if(plan==null)options(dest) else {following=false;showPlan();update(note)}
            }
            .setNeutralButton("更改起點"){_,_->search(true,dest)}
            .setNegativeButton("清除"){_,_->cancelJob();manual=null;failure=null;Shared.select(null);map.invalidate();update("已清除")}.show()
    }
    override fun onStart(){super.onStart();visible=true;map.invalidate()}
    override fun onStop(){visible=false;stop();super.onStop()}
    override fun onDestroy(){cancelJob();worker.shutdownNow();map.close();super.onDestroy()}
}
