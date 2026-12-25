package hk.michi.preview

import android.Manifest.permission.*
import android.app.Activity
import android.content.pm.PackageManager.PERMISSION_GRANTED
import android.graphics.Color
import android.os.Bundle
import android.widget.*

class Setup:Activity() {
    private lateinit var status:TextView
    override fun onCreate(state:Bundle?) {
        super.onCreate(state)
        val box=LinearLayout(this).apply {
            orientation=LinearLayout.VERTICAL
            setPadding(60,150,60,110)
            setBackgroundColor(Color.rgb(12,28,38))
        }
        fun line(value:String,size:Float)=TextView(this).apply {
            text=value
            textSize=size
            setTextColor(Color.rgb(213,244,237))
            setPadding(0,12,0,36)
            box.addView(this)
        }
        line("Michi Drive   /   0.0.3",26f)
        line("Android Auto 停車測試",21f)
        line("連接測試主機後，開啟 Michi Drive Preview。模擬路線不使用定位，不能用作行車指引。",17f)
        status=line("",17f)
        box.addView(Button(this).apply {
            text="授權前台定位"
            setOnClickListener { requestPermissions(arrayOf(ACCESS_FINE_LOCATION,ACCESS_COARSE_LOCATION),3) }
        })
        line("GPS 跟隨只在車機預覽頁開啟時嘗試讀取手機精確位置，不儲存或上傳。若系統限制定位，請返回離線地圖。",16f)
        line("香港道路 © OpenStreetMap contributors · ODbL 1.0\nopenstreetmap.org/copyright",14f)
        setContentView(ScrollView(this).apply { addView(box) })
    }
    override fun onResume() {
        super.onResume()
        status.text=if(checkSelfPermission(ACCESS_FINE_LOCATION)==PERMISSION_GRANTED) "已授權精確定位" else "未授權精確定位 · 仍可試用模擬路線"
    }
}
