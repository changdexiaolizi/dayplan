package com.dayplan.app

import android.Manifest
import android.app.AlarmManager
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.OpenableColumns
import android.provider.Settings
import android.view.Gravity
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import androidx.viewpager2.widget.ViewPager2
import com.dayplan.app.rest.RestService
import com.dayplan.app.rest.RestState
import com.dayplan.app.rest.RestStore
import com.dayplan.app.rest.TimeWindow
import com.dayplan.app.rest.WindowAlarm
import com.google.android.material.tabs.TabLayout
import com.google.android.material.tabs.TabLayoutMediator

class MainActivity : AppCompatActivity() {

    lateinit var pager: ViewPager2
    lateinit var defaultPage: DefaultPage
    lateinit var dataPage: DataPage
    private lateinit var tabs: TabLayout
    private val ticker = Handler(Looper.getMainLooper())
    private val tickTask = object : Runnable {
        override fun run() {
            if (Store.running()) {
                dataPage.refresh()
                defaultPage.refresh()
            }
            ticker.postDelayed(this, 60_000L)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Store.init(this)
        Reminders.init(this)
        installCrashLog()
        build()
        askPermissions()
        if (Store.alarmOn()) Reminders.scheduleDaily(this)
        Reminders.scheduleNext(this)
        Reminders.scheduleMidnight(this)
        syncRest()
        handleIntent(intent)
    }

    /** 绿边休息：校准当天，按需拉起服务与时段闹钟。 */
    private fun syncRest() {
        val rs = RestStore(this)
        rs.rollDay()
        if (!rs.enabled) return
        WindowAlarm.schedule(this, rs.activeStart, rs.activeEnd)
        if (TimeWindow.contains(rs.activeStart, rs.activeEnd) && !RestState.running) {
            RestService.send(this, RestService.ACTION_START)
        }
    }

    /** 闪退时把堆栈留在本地，下次打开直接弹出来，方便定位。 */
    private fun installCrashLog() {
        val prev = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { t, e ->
            runCatching {
                val sw = java.io.StringWriter()
                e.printStackTrace(java.io.PrintWriter(sw))
                getSharedPreferences("dayplan", MODE_PRIVATE).edit()
                    .putString("last_crash", sw.toString().take(4000)).apply()
            }
            prev?.uncaughtException(t, e)
        }
    }

    private fun showLastCrash() {
        val sp = getSharedPreferences("dayplan", MODE_PRIVATE)
        val log = sp.getString("last_crash", "") ?: ""
        if (log.isEmpty()) return
        sp.edit().putString("last_crash", "").apply()
        AlertDialog.Builder(this)
            .setTitle("上次闪退了")
            .setMessage(log.take(1500))
            .setPositiveButton("知道了", null)
            .show()
    }

    private fun build() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(C.BG)
            fitsSystemWindows = true
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(16), dp(12), dp(10), dp(2))
        }
        header.addView(
            tv("日程管理", 20f, C.INK, true),
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        )
        header.addView(chip("⚙ 设置") { SettingsSheet.show(this@MainActivity) })
        root.addView(header)

        tabs = TabLayout(this).apply {
            setBackgroundColor(C.BG)
            setSelectedTabIndicatorColor(C.ACCENT)
            tabTextColors = ColorStateList(
                arrayOf(intArrayOf(android.R.attr.state_selected), intArrayOf()),
                intArrayOf(C.ACCENT, C.SUB)
            )
            tabMode = TabLayout.MODE_FIXED
        }
        root.addView(
            tabs,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        )

        pager = ViewPager2(this).apply {
            orientation = ViewPager2.ORIENTATION_HORIZONTAL
            offscreenPageLimit = 2
            setBackgroundColor(C.BG)
        }
        root.addView(
            pager,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
        )
        setContentView(root)

        defaultPage = DefaultPage(this)
        dataPage = DataPage(this)

        pager.adapter = object : RecyclerView.Adapter<RecyclerView.ViewHolder>() {
            override fun getItemCount(): Int = 2
            override fun getItemViewType(position: Int): Int = position

            override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
                val frame = FrameLayout(parent.context)
                frame.layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                val v = if (viewType == 0) defaultPage.view else dataPage.view
                (v.parent as? ViewGroup)?.removeView(v)
                v.layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )
                frame.addView(v)
                return object : RecyclerView.ViewHolder(frame) {}
            }

            override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) = Unit
        }

        TabLayoutMediator(tabs, pager) { tab, pos ->
            tab.text = if (pos == 0) "默认" else "数据"
        }.attach()
    }

    private fun askPermissions() {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.POST_NOTIFICATIONS), 5)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val am = getSystemService(AlarmManager::class.java)
            if (!am.canScheduleExactAlarms()) {
                val sp = getSharedPreferences("dayplan", MODE_PRIVATE)
                if (!sp.getBoolean("asked_exact", false)) {
                    sp.edit().putBoolean("asked_exact", true).apply()
                    runCatching {
                        startActivity(
                            Intent(
                                Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                                Uri.parse("package:$packageName")
                            )
                        )
                    }
                }
            }
        }
    }

    fun pickMusic() {
        val i = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "audio/*"
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
        }
        runCatching { startActivityForResult(i, 42) }
    }

    private fun queryName(uri: Uri): String {
        val n = runCatching {
            contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        }.getOrNull()
        return n ?: (uri.lastPathSegment ?: "本地音乐")
    }

    @Deprecated("用于选本地音乐")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != 42 || resultCode != RESULT_OK) return
        val uri = data?.data ?: return
        runCatching {
            contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        Store.setMusicUri(uri.toString())
        Store.setMusicName(queryName(uri))
        Store.setSound("music")
        if (Store.running()) SoundService.start(this, "music")
        defaultPage.refresh()
    }

    override fun onNewIntent(intent: Intent?) {        super.onNewIntent(intent)
        if (intent != null) {
            setIntent(intent)
            handleIntent(intent)
        }
    }

    private fun handleIntent(i: Intent?) {
        if (i == null) return
        val page = i.getIntExtra("page", -1)
        if (page in 0..1) pager.setCurrentItem(page, false)
        val slot = i.getIntExtra("slot", -1)
        if (slot >= 0) {
            pager.setCurrentItem(1, false)
            dataPage.openSlot(slot)
        }
        i.removeExtra("page")
        i.removeExtra("slot")
    }

    override fun onResume() {
        super.onResume()
        Store.ensureDay()
        defaultPage.refresh()
        dataPage.refresh()
        Reminders.scheduleNext(this)
        if (Store.alarmOn()) Reminders.scheduleDaily(this)
        Reminders.scheduleMidnight(this)
        ticker.removeCallbacks(tickTask)
        ticker.postDelayed(tickTask, 60_000L)
        showLastCrash()
        syncRest()
    }

    override fun onPause() {
        super.onPause()
        ticker.removeCallbacks(tickTask)
    }
}
