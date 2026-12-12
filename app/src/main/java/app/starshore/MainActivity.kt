package app.starshore

import android.Manifest
import android.app.Activity
import android.app.Dialog
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Outline
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.media.MediaMetadataRetriever
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewOutlineProvider
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.MediaController
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import android.widget.VideoView
import java.io.File
import java.util.concurrent.Executors

private const val MP = ViewGroup.LayoutParams.MATCH_PARENT
private const val WC = ViewGroup.LayoutParams.WRAP_CONTENT

class MainActivity : Activity() {
    companion object {
        /** Dikirim tombol cepat panel pengaturan: buka tab Bersihkan lalu pindai. */
        const val ACTION_SCAN = "app.starshore.action.SCAN"
    }

    private val io = Executors.newSingleThreadExecutor()
    private val thumbIo = Executors.newSingleThreadExecutor()
    private val ui = Handler(Looper.getMainLooper())

    private val cInk = Shore.INK
    private val cPanel = Shore.PANEL
    private val cStar = Shore.STAR
    private val cIce = Shore.ICE
    private val cMute = Shore.MUTE
    private val cLine = Shore.LINE
    private val cOk = Shore.OK

    private val cfg = Cfg()
    private var busy = false
    private var previewing = false
    private var items: List<Item> = emptyList()
    private var corpsePaths: List<String> = emptyList()
    private var vids: List<Vid> = emptyList()
    private var lastSel: Vid? = null

    // daftar video: cari, urut, folder
    private val vidByPath = HashMap<String, Vid>()
    private var vEntries: List<VideoEntry> = emptyList()
    private var vFiltered: List<VideoEntry> = emptyList()
    private var vQuery = ""
    private var vSort = VideoSort.NEWEST
    private var vFolder: String? = null
    private var vShown = VideoList.PAGE
    private var vRendered = 0
    private var searchRun: Runnable? = null
    private lateinit var searchEt: EditText
    private lateinit var sortRow: LinearLayout
    private lateinit var chipRow: LinearLayout
    private lateinit var listScroll: ScrollView
    private lateinit var moreBtn: Button
    private lateinit var selAllBtn: Button
    private lateinit var emptyTv: TextView
    private lateinit var summaryTv: TextView
    private lateinit var stickyClean: Button
    private lateinit var stickyAna: Button
    private val barClean by lazy { LinearLayout(this) }
    private val barComp by lazy { LinearLayout(this) }
    private val barAna by lazy { LinearLayout(this) }
    private var ana: Analysis? = null
    private var cleanMsg = ""
    private var cleanOk = false
    private var shownStamp = 0L
    private var seeking = false
    private var previewJob: Compressor.Job? = null
    private val trash by lazy { Trash(File(getExternalFilesDir(null) ?: filesDir, "trash"), Cleaner.guard) }
    private var lastTrashIds: List<String> = emptyList()
    private var trashN = 0
    private var trashB = 0L
    private val cWarn = Shore.WARN

    private val tabBtns = ArrayList<Button>()
    private lateinit var scroll: ScrollView
    private var curTab = -1
    private var rootView: FrameLayout? = null
    private var autoRan = false
    private var autoChain = false
    private var countPending = false
    private lateinit var chipTv: TextView
    private lateinit var chipDot: View
    private lateinit var permBtn: Button
    private lateinit var cleanBox: LinearLayout
    private lateinit var compBox: LinearLayout
    private lateinit var anaBox: LinearLayout
    private lateinit var settingsBox: LinearLayout
    private lateinit var listBox: LinearLayout
    private lateinit var infoTv: TextView
    private lateinit var estTv: TextView
    private lateinit var resCard: LinearLayout
    private lateinit var cmpHolder: LinearLayout
    private lateinit var cmp: CompareView
    private lateinit var ppBtn: Button
    private lateinit var seek: SeekBar
    private lateinit var posTv: TextView
    private lateinit var chipsBox: LinearLayout
    private lateinit var cinfo: TextView
    private lateinit var decideBox: LinearLayout
    private lateinit var statusTv: TextView
    private lateinit var etaTv: TextView
    private lateinit var logTv: TextView
    private lateinit var progBar: ProgressBar
    private lateinit var goBtn: Button
    private lateinit var prevBtn: Button
    private var cleanBtn: Button? = null

    // ---------- helper tampilan ----------

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density + 0.5f).toInt()

    private fun shape(color: Int, r: Int): GradientDrawable {
        val g = GradientDrawable()
        g.setColor(color)
        g.cornerRadius = dp(r).toFloat()
        return g
    }

    private fun tv(t: String, sp: Float = 15f, c: Int = cIce, bold: Boolean = false): TextView {
        val v = TextView(this)
        v.text = t
        v.textSize = sp
        v.setTextColor(c)
        if (bold) v.setTypeface(v.typeface, Typeface.BOLD)
        return v
    }

    private fun lp(w: Int, h: Int, wt: Float = 0f, m: Int = 0): LinearLayout.LayoutParams {
        val p = LinearLayout.LayoutParams(w, h, wt)
        p.setMargins(dp(m), dp(m), dp(m), dp(m))
        return p
    }

    private fun cardLp(): LinearLayout.LayoutParams {
        val p = LinearLayout.LayoutParams(MP, WC)
        p.setMargins(dp(16), dp(12), dp(16), 0)
        return p
    }

    private fun card(): LinearLayout {
        val c = LinearLayout(this)
        c.orientation = LinearLayout.VERTICAL
        c.setPadding(dp(16), dp(14), dp(16), dp(16))
        c.background = shape(cPanel, 18)
        return c
    }

    /** Tombol utama: isi emas, teks gelap. Tombol sekunder: transparan dengan garis tipis. */
    private fun styleBtn(b: Button, on: Boolean) {
        b.setTextColor(if (on) cInk else cIce)
        val bg = shape(if (on) cStar else Color.TRANSPARENT, 12)
        if (!on) bg.setStroke(dp(1), cLine)
        b.background = bg
    }

    private fun styleTab(b: Button, on: Boolean) {
        b.setTextColor(if (on) cInk else cMute)
        b.background = shape(if (on) cStar else Color.TRANSPARENT, 12)
    }

    private fun pill(t: String, on: Boolean, sp: Float = 13f, click: () -> Unit): Button {
        val b = Button(this)
        b.text = t
        b.setAllCaps(false)
        b.textSize = sp
        b.stateListAnimator = null
        b.minHeight = 0
        b.minimumHeight = 0
        b.setPadding(dp(6), dp(10), dp(6), dp(10))
        styleBtn(b, on)
        b.minimumHeight = dp(44)
        b.setOnClickListener {
            Anim.press(b)
            click()
        }
        return b
    }

    private fun big(t: String, click: () -> Unit): Button {
        val b = Button(this)
        b.text = t
        b.setAllCaps(false)
        b.textSize = 16f
        b.stateListAnimator = null
        b.setTextColor(cInk)
        b.background = shape(cStar, 14)
        b.setPadding(dp(8), dp(14), dp(8), dp(14))
        b.minimumHeight = dp(48)
        b.setOnClickListener {
            Anim.press(b)
            click()
        }
        return b
    }

    private fun label(t: String): TextView {
        val v = tv(t, 13f, cMute)
        v.setPadding(0, dp(10), 0, 0)
        return v
    }

    private fun segRow(labels: List<String>, sel: Int, pick: (Int) -> Unit): LinearLayout {
        val r = LinearLayout(this)
        r.orientation = LinearLayout.HORIZONTAL
        labels.forEachIndexed { i, l -> r.addView(pill(l, i == sel) { pick(i) }, lp(0, WC, 1f, 2)) }
        return r
    }

    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_SHORT).show()

    // ---------- siklus hidup ----------

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        Anim.init(this)
        applyBestRefreshRate()
        val sp = getSharedPreferences("s", 0)
        vSort = try { VideoSort.valueOf(sp.getString("vsort", "NEWEST") ?: "NEWEST") } catch (e: Exception) { VideoSort.NEWEST }
        vFolder = if (sp.contains("vfolder")) sp.getString("vfolder", "") else null
        window.statusBarColor = cInk
        window.navigationBarColor = cInk
        cfg.codec = if (Hw.hevc) 0 else 1
        cfg.preset(1)

        val root = FrameLayout(this)
        root.setBackgroundColor(cInk)
        val bg = ImageView(this)
        bg.scaleType = ImageView.ScaleType.CENTER_CROP
        root.addView(bg, FrameLayout.LayoutParams(MP, MP))
        loadArt(bg, R.drawable.bg, resources.displayMetrics.widthPixels, resources.displayMetrics.heightPixels)
        val veil = View(this)
        veil.setBackgroundColor(Color.argb(209, 6, 10, 22)) // gelapkan latar supaya teks terbaca
        root.addView(veil, FrameLayout.LayoutParams(MP, MP))

        scroll = ScrollView(this)
        val col = LinearLayout(this)
        col.orientation = LinearLayout.VERTICAL
        scroll.addView(col, ViewGroup.LayoutParams(MP, WC))
        scroll.clipToPadding = false
        scroll.setPadding(0, 0, 0, dp(84)) // ruang untuk bar aksi tetap di bawah
        root.addView(scroll, FrameLayout.LayoutParams(MP, MP))

        // bar aksi tetap di bawah layar: satu isi per tab
        stickyClean = big("Pindai sekarang") { }
        stickyAna = big("Analisis sekarang") { doAna() }
        for (bar in listOf(barClean, barComp, barAna)) {
            bar.orientation = LinearLayout.HORIZONTAL
            bar.visibility = View.GONE
        }
        barClean.addView(stickyClean, lp(0, WC, 1f, 0))
        barAna.addView(stickyAna, lp(0, WC, 1f, 0))
        val bars = FrameLayout(this)
        bars.setPadding(dp(16), dp(10), dp(16), dp(10))
        bars.background = shape(Color.argb(244, 12, 21, 40), 0)
        bars.addView(barClean, FrameLayout.LayoutParams(MP, WC))
        bars.addView(barComp, FrameLayout.LayoutParams(MP, WC))
        bars.addView(barAna, FrameLayout.LayoutParams(MP, WC))
        root.addView(bars, FrameLayout.LayoutParams(MP, WC, Gravity.BOTTOM))

        val bannerBox = FrameLayout(this)
        val banner = ImageView(this)
        banner.scaleType = ImageView.ScaleType.CENTER_CROP
        bannerBox.addView(banner, FrameLayout.LayoutParams(MP, MP))
        loadArt(banner, R.drawable.banner, resources.displayMetrics.widthPixels, dp(96))
        val fade = View(this)
        fade.background = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(Color.argb(0, 6, 10, 22), Color.argb(0, 6, 10, 22), Color.argb(235, 6, 10, 22))
        )
        bannerBox.addView(fade, FrameLayout.LayoutParams(MP, MP))
        col.addView(bannerBox, LinearLayout.LayoutParams(MP, dp(96)))

        // satu baris: logo, judul, dan satu-satunya kontrol mode (chip)
        val head = LinearLayout(this)
        head.orientation = LinearLayout.HORIZONTAL
        head.gravity = Gravity.CENTER_VERTICAL
        head.setPadding(dp(16), 0, dp(16), 0)
        val logo = ImageView(this)
        logo.scaleType = ImageView.ScaleType.CENTER_CROP
        logo.setImageResource(R.mipmap.ic_launcher)
        val lbg = shape(cInk, 12)
        lbg.setStroke(dp(1), cStar)
        logo.background = lbg
        logo.setPadding(dp(1), dp(1), dp(1), dp(1))
        logo.outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) {
                outline.setRoundRect(0, 0, view.width, view.height, dp(12).toFloat())
            }
        }
        logo.clipToOutline = true
        head.addView(logo, LinearLayout.LayoutParams(dp(40), dp(40)))
        val tcol = LinearLayout(this)
        tcol.orientation = LinearLayout.VERTICAL
        tcol.setPadding(dp(10), 0, dp(8), 0)
        val title = tv("Starshore", 22f, cIce, true)
        title.letterSpacing = 0.02f
        tcol.addView(title)
        tcol.addView(tv("Bersihkan sampah, kecilkan video", 12f, cMute))
        head.addView(tcol, LinearLayout.LayoutParams(0, WC, 1f))

        val chip = LinearLayout(this)
        chip.orientation = LinearLayout.HORIZONTAL
        chip.gravity = Gravity.CENTER_VERTICAL
        chip.setPadding(dp(10), dp(8), dp(12), dp(8))
        val chipBg = shape(cPanel, 99)
        chipBg.setStroke(dp(1), cLine)
        chip.background = chipBg
        chipDot = View(this)
        val dotLp = LinearLayout.LayoutParams(dp(8), dp(8))
        dotLp.rightMargin = dp(6)
        chip.addView(chipDot, dotLp)
        chipTv = tv("", 12f, cIce)
        chip.addView(chipTv)
        chip.minimumHeight = dp(36)
        chip.setOnClickListener {
            Sheet.Builder(this)
                .setTitle("Mode akses")
                .setItems(arrayOf("Biasa", "Shizuku", "Root")) { _, which -> setMode(which) }
                .show()
        }
        head.addView(chip, LinearLayout.LayoutParams(WC, WC))
        Anim.fadeUp(head, dp(8).toFloat(), 280)
        val hp = LinearLayout.LayoutParams(MP, WC)
        hp.topMargin = -dp(24)
        col.addView(head, hp)
        permBtn = pill("Izinkan akses semua file", true) { askStorage() }
        col.addView(permBtn, cardLp())

        val tr = LinearLayout(this)
        tr.orientation = LinearLayout.HORIZONTAL
        tr.setPadding(dp(4), dp(4), dp(4), dp(4))
        tr.background = shape(cPanel, 16)
        listOf("Bersihkan", "Kompres", "Analisis").forEachIndexed { i, n ->
            val btn = pill(n, false) { showTab(i) }
            tabBtns.add(btn)
            tr.addView(btn, lp(0, WC, 1f, 0))
        }
        col.addView(tr, cardLp())

        cleanBox = LinearLayout(this)
        cleanBox.orientation = LinearLayout.VERTICAL
        col.addView(cleanBox, LinearLayout.LayoutParams(MP, WC))

        compBox = LinearLayout(this)
        compBox.orientation = LinearLayout.VERTICAL
        col.addView(compBox, LinearLayout.LayoutParams(MP, WC))
        buildComp()

        anaBox = LinearLayout(this)
        anaBox.orientation = LinearLayout.VERTICAL
        col.addView(anaBox, LinearLayout.LayoutParams(MP, WC))

        col.addView(View(this), LinearLayout.LayoutParams(MP, dp(32)))
        setContentView(root)

        Sh.listen {
            runOnUiThread {
                Sh.mode = Sh.SHIZUKU
                saveMode(Sh.SHIZUKU)
                refreshMode("Shizuku aktif.")
            }
        }
        val saved = getSharedPreferences("s", 0).getInt("mode", 0)
        if (saved != 0) {
            io.execute {
                val ok = if (saved == Sh.SHIZUKU) Sh.shizukuReady() else Sh.checkRoot()
                if (ok) Sh.mode = saved
                ui.post { refreshMode("") }
            }
        }

        io.execute {
            trash.purgeExpired()
            refreshTrashInfo()
        }
        handleLaunchIntent(intent)
        renderClean()
        renderSettings()
        renderAna()
        updateEst()
        refreshMode("")
        showTab(0)
        rootView = root
        showOnboardingIfFirstRun()
    }

    private fun showOnboardingIfFirstRun() {
        if (getSharedPreferences("s", 0).getBoolean(OnboardingPages.PREF, false)) return
        showOnboarding(0, null)
    }

    private fun finishOnboarding(overlay: View) {
        getSharedPreferences("s", 0).edit().putBoolean(OnboardingPages.PREF, true).apply()
        Anim.fadeOut(overlay, dp(12).toFloat(), 180) { (overlay.parent as? ViewGroup)?.removeView(overlay) }
    }

    /** Tiga kartu perkenalan sekali saat pertama buka; ada tombol Lewati. */
    private fun showOnboarding(index: Int, existing: FrameLayout?) {
        val root = rootView ?: return
        val overlay = existing ?: FrameLayout(this)
        overlay.removeAllViews()
        overlay.setBackgroundColor(cInk)
        overlay.isClickable = true // tidak meneruskan sentuhan ke layar di bawahnya
        val page = OnboardingPages.pages[index]
        val col = LinearLayout(this)
        col.orientation = LinearLayout.VERTICAL
        col.gravity = Gravity.CENTER_HORIZONTAL
        col.setPadding(dp(28), dp(40), dp(28), dp(24))
        val pic = ImageView(this)
        pic.scaleType = ImageView.ScaleType.CENTER_CROP
        pic.background = shape(cLine, 24)
        pic.outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) {
                outline.setRoundRect(0, 0, view.width, view.height, dp(24).toFloat())
            }
        }
        pic.clipToOutline = true
        col.addView(pic, LinearLayout.LayoutParams(dp(220), dp(220)))
        thumbIo.execute {
            val bm = Art.decode(resources, R.drawable.onboarding, dp(220), dp(220))
            ui.post { if (bm != null) pic.setImageBitmap(bm) }
        }
        val t = tv(page.title, 26f, cStar, true)
        t.gravity = Gravity.CENTER
        col.addView(t, lp(MP, WC, 0f, 0).also { it.topMargin = dp(24) })
        val b = tv(page.body, 16f, cIce)
        b.gravity = Gravity.CENTER
        col.addView(b, lp(MP, WC, 0f, 0).also { it.topMargin = dp(10) })
        val dots = tv(OnboardingPages.pages.indices.joinToString("  ") { if (it == index) "\u25CF" else "\u25CB" }, 14f, cMute)
        dots.gravity = Gravity.CENTER
        col.addView(dots, lp(MP, WC, 0f, 0).also { it.topMargin = dp(20) })
        col.addView(View(this), LinearLayout.LayoutParams(MP, 0, 1f))
        val row = LinearLayout(this)
        row.orientation = LinearLayout.HORIZONTAL
        if (!OnboardingPages.isLast(index)) {
            row.addView(pill("Lewati", false, 15f) { finishOnboarding(overlay) }, lp(0, WC, 1f, 4))
        }
        row.addView(big(if (OnboardingPages.isLast(index)) "Mulai" else "Lanjut") {
            if (OnboardingPages.isLast(index)) finishOnboarding(overlay) else showOnboarding(index + 1, overlay)
        }, lp(0, WC, 1.4f, 4))
        col.addView(row, LinearLayout.LayoutParams(MP, WC))
        overlay.addView(col, FrameLayout.LayoutParams(MP, MP))
        if (existing == null) root.addView(overlay, FrameLayout.LayoutParams(MP, MP))
        Anim.fadeUp(col, dp(12).toFloat(), 200)
    }

    /** Hitung isi Sampah (jalankan di thread background), lalu perbarui kartu di tab Bersihkan. */
    private fun refreshTrashInfo() {
        SpaceWidget.refreshAll(applicationContext)
        val n = trash.count()
        val b = trash.usedBytes()
        ui.post {
            trashN = n
            trashB = b
            if (!busy) renderClean()
        }
    }

    private val posRun = object : Runnable {
        override fun run() {
            if (resCard.visibility == View.VISIBLE && !seeking) {
                val d = cmp.duration()
                if (d > 0) {
                    seek.max = d
                    seek.progress = cmp.position()
                    posTv.text = mmss(cmp.position() / 1000L)
                }
            }
            ui.postDelayed(this, 500)
        }
    }

    /** Minta layar memakai laju segar tertinggi (hingga 120 Hz); layar 60 Hz tidak diubah. */
    @Suppress("DEPRECATION")
    private fun applyBestRefreshRate() {
        if (Build.VERSION.SDK_INT < 23) return
        try {
            val d = windowManager.defaultDisplay
            val cur = d.mode
            val modes = d.supportedModes.map { ModeInfo(it.modeId, it.physicalWidth, it.physicalHeight, it.refreshRate) }
            val id = RefreshRate.pick(ModeInfo(cur.modeId, cur.physicalWidth, cur.physicalHeight, cur.refreshRate), modes) ?: return
            val lp = window.attributes
            lp.preferredDisplayModeId = id
            window.attributes = lp
        } catch (e: Exception) {
            // tidak semua HP mengizinkan; abaikan
        }
    }

    override fun onBackPressed() {
        if (Sheet.dismissCurrent()) return
        super.onBackPressed()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleLaunchIntent(intent)
    }

    /** Tombol cepat panel pengaturan: buka tab Bersihkan dan pindai. Tidak menghapus apa pun. */
    private fun handleLaunchIntent(intent: Intent?) {
        if (intent?.action != ACTION_SCAN) return
        intent.action = null // jangan memindai lagi saat layar diputar atau dibuka ulang
        showTab(0)
        if (!busy && items.isEmpty()) doScan()
    }

    override fun onResume() {
        super.onResume()
        permBtn.visibility = if (hasStorage()) View.GONE else View.VISIBLE
        Queue.onChange = { refreshComp() }
        refreshComp()
        ui.removeCallbacks(posRun)
        ui.post(posRun)
        // Saat aplikasi dibuka: pindai sampah lalu cari video otomatis (sekali per pembukaan, bila izin sudah ada)
        if (!autoRan && hasStorage()) {
            autoRan = true
            autoChain = true
            ui.postDelayed({ doScan() }, 450)
        }
    }

    override fun onPause() {
        Anim.stopAll()
        Queue.onChange = null
        ui.removeCallbacks(posRun)
        cmp.pause()
        ppBtn.text = "Putar"
        super.onPause()
    }

    override fun onDestroy() {
        Sh.unlisten()
        previewJob?.cancel()
        cmp.release()
        io.shutdown()
        thumbIo.shutdown()
        super.onDestroy()
    }

    // ---------- izin dan mode ----------

    private fun hasStorage(): Boolean =
        if (Build.VERSION.SDK_INT >= 30) Environment.isExternalStorageManager()
        else checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED

    private fun askStorage() {
        if (Build.VERSION.SDK_INT >= 30) {
            try {
                startActivity(
                    Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:$packageName"))
                )
            } catch (e: Exception) {
                startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
            }
        } else {
            requestPermissions(
                arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE, Manifest.permission.WRITE_EXTERNAL_STORAGE), 1
            )
        }
    }

    private fun saveMode(m: Int) {
        getSharedPreferences("s", 0).edit().putInt("mode", m).apply()
    }

    private fun setMode(m: Int) {
        if (m == Sh.NONE) {
            Sh.mode = Sh.NONE
            saveMode(0)
            refreshMode("")
            return
        }
        if (m == Sh.SHIZUKU) {
            if (!Sh.shizukuAlive()) {
                refreshMode("Shizuku belum jalan. Buka app Shizuku lalu start dulu.")
                return
            }
            if (Sh.shizukuReady()) {
                Sh.mode = Sh.SHIZUKU
                saveMode(Sh.SHIZUKU)
                refreshMode("")
            } else {
                Sh.ask()
                refreshMode("Izinkan Starshore di dialog Shizuku.")
            }
            return
        }
        refreshMode("Meminta akses root...")
        io.execute {
            val ok = Sh.checkRoot()
            ui.post {
                if (ok) {
                    Sh.mode = Sh.ROOT
                    saveMode(Sh.ROOT)
                    refreshMode("")
                } else {
                    refreshMode("Root ditolak atau tidak ada.")
                }
            }
        }
    }

    private fun refreshMode(msg: String) {
        chipTv.text = when (Sh.mode) {
            Sh.SHIZUKU -> "Shizuku"
            Sh.ROOT -> "Root"
            else -> "Biasa"
        }
        chipDot.background = shape(if (Sh.mode == Sh.NONE) cMute else cOk, 99)
        if (msg.isNotEmpty()) toast(msg)
        permBtn.visibility = if (hasStorage()) View.GONE else View.VISIBLE
    }

    private fun showTab(i: Int) {
        cleanBox.visibility = if (i == 0) View.VISIBLE else View.GONE
        compBox.visibility = if (i == 1) View.VISIBLE else View.GONE
        anaBox.visibility = if (i == 2) View.VISIBLE else View.GONE
        for (k in tabBtns.indices) styleTab(tabBtns[k], k == i)
        scroll.scrollTo(0, 0) // posisi gulir tab lama tidak boleh terbawa
        barClean.visibility = if (i == 0) View.VISIBLE else View.GONE
        barComp.visibility = if (i == 1) View.VISIBLE else View.GONE
        barAna.visibility = if (i == 2) View.VISIBLE else View.GONE
        if (i != curTab) {
            curTab = i
            Anim.fadeUp(if (i == 0) cleanBox else if (i == 1) compBox else anaBox, dp(12).toFloat(), 180)
            Anim.fadeUp(if (i == 0) barClean else if (i == 1) barComp else barAna, dp(16).toFloat(), 200)
        }
    }

    /** Muat gambar resource berukuran secukupnya di thread latar. */
    private fun loadArt(iv: ImageView, res: Int, reqW: Int, reqH: Int) {
        thumbIo.execute {
            val bm = Art.decode(resources, res, reqW, reqH)
            ui.post { if (bm != null) iv.setImageBitmap(bm) }
        }
    }

    private fun isInstalled(p: String): Boolean = try {
        packageManager.getPackageInfo(p, 0)
        true
    } catch (e: Exception) {
        false
    }

    // ---------- tab Bersihkan ----------

    private fun renderClean() {
        Anim.cancelLoops() // hentikan denyut dan kilau milik view lama
        cleanBox.removeAllViews()
        val c = card()
        if (items.isEmpty()) {
            val title = if (cleanMsg.isEmpty()) "Belum dipindai" else cleanMsg
            val titleTv = tv(title, 16f, if (cleanOk) cOk else cIce, true)
            c.addView(titleTv)
            if (busy) {
                Anim.pulse(titleTv)
                val track = FrameLayout(this)
                track.background = shape(cLine, 99)
                track.outlineProvider = ViewOutlineProvider.BACKGROUND
                track.clipToOutline = true
                val hl = View(this)
                hl.background = shape(cStar, 99)
                track.addView(hl, FrameLayout.LayoutParams(dp(120), MP))
                c.addView(track, lp(MP, dp(6), 0f, 0).also { it.topMargin = dp(12) })
                Anim.sweep(hl, track)
                c.addView(tv("Berjalan sendiri saat aplikasi dibuka. Bisa beberapa menit di HP lemot.", 12f, cMute).also { it.setPadding(0, dp(10), 0, 0) })
            }
            c.addView(tv("Aman: file sementara, log, APK sisa, folder kosong.", 13f, cMute))
            c.addView(
                pill("Apa yang aman?", false) { explainSafe() },
                lp(WC, WC, 0f, 0).also { it.topMargin = dp(6) }
            )
            cleanBtn = null
            if (lastTrashIds.isNotEmpty() && !busy) {
                val u = pill("Urungkan terakhir (${lastTrashIds.size} file)", false) { doRestore(lastTrashIds.toSet()) }
                c.addView(u, lp(MP, WC, 0f, 0).also { it.topMargin = dp(8) })
            }
        } else {
            val free = Rules.cleanable(items)
            val headline = tv("Bisa dibebaskan: " + fmt(free), 20f, cStar, true)
            c.addView(headline)
            val fresh = countPending
            countPending = false
            if (fresh) Anim.countUp(headline, 0L, free, 600) { "Bisa dibebaskan: " + fmt(it) }
            c.addView(tv("Ketuk satu baris untuk melihat isinya.", 12f, cMute))
            for ((rowIndex, item) in items.withIndex()) {
                val r = LinearLayout(this)
                r.orientation = LinearLayout.HORIZONTAL
                r.gravity = Gravity.CENTER_VERTICAL
                r.setPadding(0, dp(6), 0, dp(6))
                if (fresh) Anim.fadeUp(r, dp(10).toFloat(), 160, 40L * minOf(rowIndex, 8)) // hasil muncul berurutan
                val cb = CheckBox(this)
                cb.isChecked = item.checked
                cb.isEnabled = !item.locked
                cb.setOnCheckedChangeListener { _, v ->
                    item.checked = v
                    updateCleanBtn()
                }
                r.addView(cb, LinearLayout.LayoutParams(WC, WC))
                val t = LinearLayout(this)
                t.orientation = LinearLayout.VERTICAL
                t.addView(tv(item.title, 15f, if (item.locked) cMute else cIce, true))
                t.addView(tv(item.sub, 12f, cMute))
                val risk = Rules.riskOf(item.key)
                t.addView(tv(risk.mark + " " + risk.label, 11f, if (risk == Risk.GREEN) cOk else cWarn))
                t.setOnClickListener { showFiles(item) }
                r.addView(t, LinearLayout.LayoutParams(0, WC, 1f))
                r.addView(tv(if (item.bytes > 0) fmt(item.bytes) else "-", 14f, cIce))
                c.addView(r)
            }
            if (Rules.safeSelection(items).isNotEmpty()) {
                c.addView(tv("Tombol di bawah hanya membersihkan yang bertanda ${Risk.GREEN.mark} ${Risk.GREEN.label}. Yang bertanda ! kamu periksa dulu.", 12f, cMute))
            }
            val b = pill("Bersihkan pilihan", false) { doClean(items.filter { it.checked && !it.locked }) }
            cleanBtn = b
            c.addView(b, lp(MP, WC, 0f, 0).also { it.topMargin = dp(12) })
            updateCleanBtn()
        }
        cleanBox.addView(c, cardLp())
        if (trashN > 0) {
            val t = card()
            t.addView(tv("Sampah Starshore", 16f, cIce, true))
            t.addView(
                tv(
                    "$trashN file, ${fmt(trashB)}. Dihapus otomatis setelah 7 hari. " +
                        "Ruang baru terasa lega setelah sampah dikosongkan.", 12f, cMute
                )
            )
            val lb = pill("Lihat isi ($trashN file)", false) { showTrashList() }
            lb.isEnabled = !busy
            t.addView(lb, lp(MP, WC, 0f, 0).also { it.topMargin = dp(8) })
            val rb = pill("Pulihkan semua", false) { doRestore(null) }
            rb.isEnabled = !busy
            t.addView(rb, lp(MP, WC, 0f, 0).also { it.topMargin = dp(8) })
            val eb = pill("Kosongkan sampah (${fmt(trashB)})", false) { confirmEmptyTrash() }
            eb.isEnabled = !busy
            t.addView(eb, lp(MP, WC, 0f, 0).also { it.topMargin = dp(8) })
            cleanBox.addView(t, cardLp())
        }
        updateStickyClean()
    }

    /** Tombol utama tetap di bawah layar: pindai atau Bersihkan aman. */
    private fun updateStickyClean() {
        val safe = Rules.safeSelection(items)
        val label: String
        val action: (() -> Unit)?
        if (busy) {
            label = "Tunggu sebentar..."
            action = null
        } else if (items.isEmpty()) {
            label = if (cleanMsg.isEmpty()) "Pindai sekarang" else "Pindai lagi"
            action = { doScan() }
        } else if (safe.isNotEmpty()) {
            label = "Bersihkan aman " + fmt(Rules.cleanable(items))
            action = { doClean(Rules.safeSelection(items)) }
        } else {
            label = "Pindai lagi"
            action = { doScan() }
        }
        stickyClean.text = label
        stickyClean.isEnabled = action != null
        stickyClean.alpha = if (action != null) 1f else 0.5f
        stickyClean.setOnClickListener {
            Anim.press(stickyClean)
            action?.invoke()
        }
    }

    private fun explainSafe() {
        Sheet.Builder(this)
            .setTitle("Apa yang aman?")
            .setMessage(
                "Tanda " + Risk.GREEN.mark + " Aman: file sementara dan log, APK sisa yang aplikasinya sudah terpasang, " +
                    "folder kosong, dan cache aplikasi. Ini yang dipilih tombol Bersihkan aman.\n\n" +
                    "Tanda ! Periksa dulu: duplikat, sisa aplikasi, APK yang belum terpasang. Tidak pernah dipilih otomatis.\n\n" +
                    "File yang dihapus disimpan di Sampah 7 hari dan bisa dipulihkan."
            )
            .setPositiveButton("Mengerti", null)
            .show()
    }

    private fun doRestore(ids: Set<String>?) {
        if (busy) return
        busy = true
        io.execute {
            val r = trash.restoreAll(ids)
            if (r.restored.isNotEmpty()) {
                MediaScannerConnection.scanFile(this, r.restored.take(400).toTypedArray(), null, null)
            }
            ui.post {
                busy = false
                lastTrashIds = emptyList()
                items = emptyList()
                cleanOk = r.failed.isEmpty()
                cleanMsg = "${r.restored.size} file dipulihkan" +
                    (if (r.failed.isEmpty()) "" else ", ${r.failed.size} gagal dipulihkan")
                renderClean()
            }
            refreshTrashInfo()
        }
    }

    /** Daftar isi Sampah per file, dengan Pulihkan satuan dan sisa hari. */
    private fun showTrashList() {
        if (busy) return
        io.execute {
            val all = trash.entries()
            val shown = all.take(200)
            val days = shown.map { trash.daysLeft(it) }
            ui.post {
                if (all.isEmpty()) {
                    toast("Sampah kosong")
                    return@post
                }
                val box = LinearLayout(this)
                box.orientation = LinearLayout.VERTICAL
                box.setPadding(dp(16), dp(8), dp(16), dp(8))
                val now = System.currentTimeMillis()
                lateinit var dlg: Sheet
                for ((i, e) in shown.withIndex()) {
                    val f = File(e.originalPath)
                    val r = LinearLayout(this)
                    r.orientation = LinearLayout.HORIZONTAL
                    r.gravity = Gravity.CENTER_VERTICAL
                    r.setPadding(0, dp(6), 0, dp(6))
                    val t = LinearLayout(this)
                    t.orientation = LinearLayout.VERTICAL
                    val n = tv(f.name, 14f, cIce, true)
                    n.maxLines = 2
                    n.ellipsize = android.text.TextUtils.TruncateAt.END
                    t.addView(n)
                    val folder = (f.parent ?: "").removePrefix(Cleaner.root.path).trimStart('/')
                    val cap = tv(
                        VideoList.folderLabel(folder) + " \u00B7 " + fmt(e.size) + " \u00B7 dihapus " +
                            VideoList.dateLabel(e.deletedAt, now) + " \u00B7 sisa " + days[i] + " hari",
                        12f, cMute
                    )
                    cap.maxLines = 2
                    cap.ellipsize = android.text.TextUtils.TruncateAt.END
                    t.addView(cap)
                    r.addView(t, LinearLayout.LayoutParams(0, WC, 1f))
                    val rb = pill("Pulihkan", false, 12f) {
                        dlg.dismiss()
                        doRestore(setOf(e.id))
                    }
                    r.addView(rb, lp(WC, WC, 0f, 0).also { it.leftMargin = dp(8) })
                    box.addView(r)
                }
                if (all.size > shown.size) {
                    box.addView(tv("dan ${all.size - shown.size} file lainnya", 12f, cMute))
                }
                val sv = ScrollView(this)
                sv.addView(box)
                dlg = Sheet.Builder(this)
                    .setTitle("Isi Sampah (${all.size} file)")
                    .setView(sv)
                    .setNegativeButton("Tutup", null)
                    .show()
            }
        }
    }

    private fun confirmEmptyTrash() {
        if (busy) return
        Sheet.Builder(this)
            .setTitle("Kosongkan sampah?")
            .setMessage("$trashN file (${fmt(trashB)}) dihapus permanen dan tidak bisa dipulihkan lagi.")
            .setPositiveButton("Kosongkan") { _, _ ->
                busy = true
                io.execute {
                    val freed = trash.purge()
                    ui.post {
                        busy = false
                        lastTrashIds = emptyList()
                        items = emptyList()
                        cleanOk = true
                        cleanMsg = "Sampah dikosongkan, ${fmt(freed)} dibebaskan"
                        renderClean()
                    }
                    refreshTrashInfo()
                }
            }
            .setNegativeButton("Batal", null)
            .show()
    }

    private fun updateCleanBtn() {
        val b = cleanBtn ?: return
        var total = 0L
        var any = false
        for (item in items) {
            if (item.checked && !item.locked) {
                total += item.bytes
                any = true
            }
        }
        b.text = if (total > 0) "Bersihkan pilihan " + fmt(total) else "Bersihkan pilihan"
        b.isEnabled = any && !busy
        b.alpha = if (b.isEnabled) 1f else 0.5f
    }

    private fun showFiles(item: Item) {
        val b = Sheet.Builder(this).setTitle(item.title)
        if (item.detail.isNotEmpty()) {
            b.setMessage(item.detail)
        } else if (item.files.isNotEmpty()) {
            val box = LinearLayout(this)
            box.orientation = LinearLayout.VERTICAL
            val base = Cleaner.root.path
            for ((i, f) in item.files.withIndex()) {
                if (i >= 150) {
                    box.addView(tv("dan ${item.files.size - 150} lainnya", 12f, cMute))
                    break
                }
                val rel = (f.parent ?: "").removePrefix(base).trimStart('/')
                val row = LinearLayout(this)
                row.orientation = LinearLayout.VERTICAL
                row.setPadding(0, dp(6), 0, dp(6))
                val n = tv(f.name, 14f, cIce, true)
                n.maxLines = 2
                n.ellipsize = android.text.TextUtils.TruncateAt.END
                row.addView(n)
                val cap = tv(VideoList.folderLabel(rel) + " \u00B7 " + fmt(f.length()), 12f, cMute)
                cap.maxLines = 1
                cap.ellipsize = android.text.TextUtils.TruncateAt.END
                row.addView(cap)
                box.addView(row)
            }
            b.setView(box)
        } else {
            return
        }
        b.setPositiveButton("Tutup", null).show()
    }

    private fun doScan() {
        if (busy) return
        if (!hasStorage()) {
            askStorage()
            toast("Izinkan akses semua file dulu")
            return
        }
        busy = true
        cleanOk = false
        cleanMsg = "Memindai penyimpanan..."
        renderClean()
        val priv = Sh.mode != Sh.NONE
        io.execute {
            val s = Cleaner.scan()
            val d = Cleaner.dups(s.files)
            val cb = if (priv) Cleaner.cacheBytes() else 0L
            val cp = if (priv) Cleaner.corpses { isInstalled(it) } else Corpse(emptyList(), 0L, "")
            val list = ArrayList<Item>()
            val need = "Butuh Shizuku atau root"
            list.add(
                Item("cache", "Cache aplikasi", if (priv) "Semua app, internal dan eksternal" else need, cb, emptyList(), priv, !priv)
            )
            list.add(
                Item(
                    "corpse", "Sisa aplikasi yang sudah dihapus",
                    if (!priv) need else if (cp.paths.isEmpty()) "Tidak ada" else "${cp.paths.size} folder di Android/data, obb, media",
                    cp.bytes, emptyList(), cp.paths.isNotEmpty(), !priv || cp.paths.isEmpty(), cp.detail
                )
            )
            list.add(
                Item(
                    "dup", "File duplikat",
                    if (d.first.isEmpty()) "Tidak ada" else "${d.first.size} salinan di ${d.second} grup. 1 asli tiap grup tetap ada",
                    Cleaner.size(d.first), d.first, d.first.isNotEmpty(), d.first.isEmpty()
                )
            )
            list.add(
                Item(
                    "junk", "File sementara dan log",
                    if (s.junk.isEmpty()) "Tidak ada" else "${s.junk.size} file (.tmp .log .bak, thumbnail, sampah galeri)",
                    Cleaner.size(s.junk), s.junk, s.junk.isNotEmpty(), s.junk.isEmpty()
                )
            )
            val probe = ApkProbe(packageManager)
            val apkSplit = ApkRules.split(s.apks, { probe.inspect(it) }, { probe.installedVersion(it) })
            val apkLeft = apkSplit.first
            val apkOther = apkSplit.second
            list.add(
                Item(
                    "apk", "APK sisa (sudah terpasang)",
                    if (apkLeft.isEmpty()) "Tidak ada" else "${apkLeft.size} file .apk, aplikasinya sudah terpasang",
                    Cleaner.size(apkLeft), apkLeft, apkLeft.isNotEmpty(), apkLeft.isEmpty()
                )
            )
            list.add(
                Item(
                    "apknew", "APK belum terpasang",
                    if (apkOther.isEmpty()) "Tidak ada" else "${apkOther.size} file .apk. Mungkin masih kamu perlukan, periksa dulu",
                    Cleaner.size(apkOther), apkOther, false, apkOther.isEmpty()
                )
            )
            list.add(
                Item(
                    "empty", "Folder kosong",
                    if (s.empty.isEmpty()) "Tidak ada" else "${s.empty.size} folder",
                    0L, s.empty, s.empty.isNotEmpty(), s.empty.isEmpty()
                )
            )
            list.add(Item("log", "Log sistem", if (priv) "logcat, ANR, tombstone" else need, 0L, emptyList(), priv, !priv))
            list.add(
                Item(
                    "trim", "Rapikan penyimpanan (khusus root)",
                    if (priv) "Rapikan blok kosong supaya I/O tetap lancar" else need,
                    0L, emptyList(), priv, !priv
                )
            )
            for (x in list) x.checked = Rules.defaultChecked(x.key, !x.locked && Rules.hasWork(x))
            ui.post {
                val chain = autoChain
                autoChain = false
                countPending = true
                busy = false
                corpsePaths = cp.paths
                items = list
                cleanMsg = ""
                renderClean()
                if (chain) findVideos()
            }
        }
    }

    private fun doClean(sel: List<Item>, confirmed: Boolean = false) {
        if (busy || sel.isEmpty()) return
        val corpse = sel.firstOrNull { it.key == "corpse" }
        if (corpse != null && !confirmed) {
            Sheet.Builder(this)
                .setTitle("Hapus sisa aplikasi?")
                .setMessage(
                    "Folder sisa aplikasi (${fmt(corpse.bytes)}) dihapus permanen dan TIDAK masuk Sampah. " +
                        "Ketuk nama di daftar dulu kalau mau melihat isinya."
                )
                .setPositiveButton("Hapus permanen") { _, _ -> doClean(sel, true) }
                .setNegativeButton("Batal", null)
                .show()
            return
        }
        busy = true
        updateCleanBtn()
        io.execute {
            var freed = 0L
            var toTrash = 0L
            var failed = 0
            val trashedIds = ArrayList<String>()
            val notes = ArrayList<String>()
            val paths = ArrayList<String>()
            for (item in sel) {
                when (item.key) {
                    "cache" -> {
                        Cleaner.cleanCache()
                        freed += item.bytes
                    }
                    "corpse" -> {
                        Cleaner.deleteCorpses(corpsePaths)
                        freed += item.bytes
                    }
                    "log" -> Cleaner.cleanLogs()
                    "trim" -> {
                        val o = Cleaner.trim()
                        val low = o.lowercase()
                        if (o.isEmpty()) {
                            notes.add("Rapikan penyimpanan dijalankan lewat sistem (ROM tidak menampilkan hasil)")
                        } else if (low.contains("not found") || low.contains("inaccessible") ||
                            low.contains("unknown") || low.contains("denied") || low.contains("exception")
                        ) {
                            notes.add("Rapikan penyimpanan tidak didukung ROM ini, dilewati")
                        } else {
                            notes.add("Rapikan penyimpanan: " + o.lines().first().take(90))
                        }
                    }
                    "empty" -> Cleaner.deleteDirs(item.files)
                    else -> {
                        // File biasa dipindah ke Sampah (bisa diurungkan), bukan dihapus permanen.
                        val r = trash.moveToTrash(item.files)
                        toTrash += r.bytes
                        failed += r.failed.size
                        for (e in r.moved) {
                            trashedIds.add(e.id)
                            if (paths.size < 400) paths.add(e.originalPath)
                        }
                    }
                }
            }
            if (paths.isNotEmpty()) {
                MediaScannerConnection.scanFile(this, paths.toTypedArray(), null, null)
            }
            val parts = ArrayList<String>()
            if (freed > 0) parts.add("sekitar " + fmt(freed) + " dibebaskan")
            if (trashedIds.isNotEmpty()) {
                parts.add("${trashedIds.size} file (${fmt(toTrash)}) dipindah ke Sampah, bisa diurungkan 7 hari")
            }
            if (failed > 0) parts.add("$failed file gagal dipindah dan dibiarkan")
            ui.post {
                busy = false
                items = emptyList()
                lastTrashIds = trashedIds
                cleanOk = failed == 0
                cleanMsg = "Selesai" + (if (parts.isEmpty()) "" else ": " + parts.joinToString(", ")) +
                    (if (notes.isEmpty()) "" else "\n" + notes.joinToString("\n"))
                renderClean()
            }
            refreshTrashInfo()
        }
    }

    // ---------- tab Kompres ----------

    private fun buildComp() {
        settingsBox = LinearLayout(this)
        settingsBox.orientation = LinearLayout.VERTICAL
        settingsBox.visibility = View.GONE // pengaturan dilipat; ringkasannya selalu terlihat

        val lc = card()
        lc.addView(tv("Pilih video", 16f, cIce, true))
        lc.addView(pill("Cari video di penyimpanan", true) { findVideos() }, lp(MP, WC, 0f, 0).also { it.topMargin = dp(8) })

        searchEt = EditText(this)
        searchEt.hint = "Cari nama atau folder"
        searchEt.setHintTextColor(cMute)
        searchEt.setTextColor(cIce)
        searchEt.textSize = 14f
        searchEt.setSingleLine(true)
        searchEt.imeOptions = EditorInfo.IME_ACTION_SEARCH
        val sbg = shape(cInk, 12)
        sbg.setStroke(dp(1), cLine)
        searchEt.background = sbg
        searchEt.setPadding(dp(12), dp(10), dp(12), dp(10))
        searchEt.minHeight = dp(44)
        searchEt.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(t: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(t: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun afterTextChanged(e: Editable?) {
                val q = e?.toString() ?: ""
                searchRun?.let { ui.removeCallbacks(it) }
                val run = Runnable {
                    vQuery = q
                    vShown = VideoList.PAGE
                    refreshVideoList()
                }
                searchRun = run
                ui.postDelayed(run, 200)
            }
        })
        lc.addView(searchEt, lp(MP, WC, 0f, 0).also { it.topMargin = dp(10) })

        sortRow = LinearLayout(this)
        sortRow.orientation = LinearLayout.HORIZONTAL
        lc.addView(sortRow, lp(MP, WC, 0f, 0).also { it.topMargin = dp(8) })
        refreshSortRow()

        val chipScroll = HorizontalScrollView(this)
        chipScroll.isHorizontalScrollBarEnabled = false
        chipRow = LinearLayout(this)
        chipRow.orientation = LinearLayout.HORIZONTAL
        chipScroll.addView(chipRow)
        lc.addView(chipScroll, lp(MP, WC, 0f, 0).also { it.topMargin = dp(6) })

        selAllBtn = pill("Pilih semua", false, 12f) { toggleSelectAll() }
        selAllBtn.visibility = View.GONE
        lc.addView(selAllBtn, lp(WC, WC, 0f, 0).also { it.topMargin = dp(8) })

        listScroll = ScrollView(this)
        listScroll.isVerticalScrollBarEnabled = true
        listScroll.setOnTouchListener { v, _ ->
            v.parent.requestDisallowInterceptTouchEvent(true) // daftar menggulir sendiri di dalam halaman
            false
        }
        listBox = LinearLayout(this)
        listBox.orientation = LinearLayout.VERTICAL
        listScroll.addView(listBox, ViewGroup.LayoutParams(MP, WC))
        lc.addView(listScroll, lp(MP, dp(260), 0f, 0).also { it.topMargin = dp(8) })

        emptyTv = tv("Belum ada video. Ketuk Cari video di penyimpanan.", 13f, cMute)
        emptyTv.setPadding(0, dp(6), 0, 0)
        lc.addView(emptyTv)
        moreBtn = pill("Muat lagi", false, 12f) { showMoreVideos() }
        moreBtn.visibility = View.GONE
        lc.addView(moreBtn, lp(MP, WC, 0f, 0).also { it.topMargin = dp(6) })
        lc.addView(tv("Ketuk baris untuk memilih, tahan untuk memutar.", 12f, cMute).also { it.setPadding(0, dp(6), 0, 0) })
        infoTv = tv("", 12f, cMute)
        infoTv.setPadding(0, dp(8), 0, 0)
        lc.addView(infoTv)
        estTv = tv("", 13f, cIce, true)
        estTv.setPadding(0, dp(4), 0, 0)
        lc.addView(estTv)
        compBox.addView(lc, cardLp())

        // ringkasan pengaturan (dilipat); detailnya dibuka lewat tombol Atur
        val sc = card()
        sc.addView(tv("Pengaturan", 16f, cIce, true))
        summaryTv = tv("", 13f, cMute)
        summaryTv.setPadding(0, dp(4), 0, 0)
        sc.addView(summaryTv)
        var openSettings: Button? = null
        openSettings = pill("Atur", false, 13f) {
            val show = settingsBox.visibility != View.VISIBLE
            settingsBox.visibility = if (show) View.VISIBLE else View.GONE
            openSettings?.text = if (show) "Tutup" else "Atur"
            if (show) Anim.fadeUp(settingsBox, dp(10).toFloat(), 180)
        }
        sc.addView(openSettings, lp(WC, WC, 0f, 0).also { it.topMargin = dp(8) })
        compBox.addView(sc, cardLp())
        compBox.addView(settingsBox, LinearLayout.LayoutParams(MP, WC))

        // kartu hasil / preview
        resCard = card()
        resCard.visibility = View.GONE
        resCard.addView(tv("Bandingkan", 16f, cIce, true))
        cmpHolder = LinearLayout(this)
        cmpHolder.orientation = LinearLayout.VERTICAL
        cmpHolder.setPadding(0, dp(8), 0, 0)
        cmp = CompareView(this)
        cmpHolder.addView(cmp, LinearLayout.LayoutParams(dp(100), dp(100)))
        resCard.addView(cmpHolder)
        val cr = LinearLayout(this)
        cr.orientation = LinearLayout.HORIZONTAL
        cr.gravity = Gravity.CENTER_VERTICAL
        cr.setPadding(0, dp(8), 0, 0)
        ppBtn = pill("Jeda", true) {
            ppBtn.text = if (cmp.toggle()) "Jeda" else "Putar"
        }
        cr.addView(ppBtn, LinearLayout.LayoutParams(dp(80), WC))
        seek = SeekBar(this)
        seek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(s: SeekBar?, p: Int, fromUser: Boolean) {
                if (fromUser) cmp.seek(p)
            }

            override fun onStartTrackingTouch(s: SeekBar?) { seeking = true }

            override fun onStopTrackingTouch(s: SeekBar?) { seeking = false }
        })
        cr.addView(seek, LinearLayout.LayoutParams(0, WC, 1f))
        posTv = tv("0:00", 12f, cMute)
        cr.addView(posTv)
        resCard.addView(cr)
        resCard.addView(tv("Geser garis putih. Kiri video asli, kanan hasil kompres. Suara dari hasil kompres.", 12f, cMute))
        chipsBox = LinearLayout(this)
        chipsBox.orientation = LinearLayout.HORIZONTAL
        resCard.addView(chipsBox)
        cinfo = tv("", 13f, cIce)
        cinfo.setPadding(0, dp(8), 0, 0)
        resCard.addView(cinfo)
        decideBox = LinearLayout(this)
        decideBox.orientation = LinearLayout.HORIZONTAL
        decideBox.addView(big("Asli ke Sampah") { deleteOriginals() }, lp(0, WC, 1f, 3))
        decideBox.addView(big("Simpan keduanya") { keepBoth() }, lp(0, WC, 1f, 3))
        resCard.addView(decideBox, lp(MP, WC, 0f, 0).also { it.topMargin = dp(10) })
        compBox.addView(resCard, cardLp())

        val ac = card()
        statusTv = tv("Pilih video, atur kualitas, lalu kompres.", 13f, cMute)
        ac.addView(statusTv)
        etaTv = tv("", 12f, cMute)
        ac.addView(etaTv)
        progBar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal)
        progBar.max = 100
        ac.addView(progBar, lp(MP, WC, 0f, 0).also { it.topMargin = dp(8) })
        logTv = tv("", 12f, cMute)
        logTv.setPadding(0, dp(6), 0, 0)
        ac.addView(logTv)
        prevBtn = pill("Preview 5 detik", false) { doPreview() }
        barComp.addView(prevBtn, lp(0, WC, 1f, 3))
        goBtn = big("Kompres") {
            if (Queue.running) Queue.cancel() else startCompress()
        }
        barComp.addView(goBtn, lp(0, WC, 1.4f, 3))
        compBox.addView(ac, cardLp())
        updateSummary()
    }

    private fun updateSummary() {
        summaryTv.text = Summary.compress(cfg.codec, cfg.resValue(), cfg.fpsValue(), cfg.mode, cfg.pct, cfg.targetMb, cfg.br, cfg.aud)
    }

    // ---------- daftar video: cari, urut, folder ----------

    private fun setVideos(l: List<Vid>) {
        vids = l
        vidByPath.clear()
        val root = Cleaner.root.path
        vEntries = l.map { VideoList.entry(it.f, root) }
        for (v in l) vidByPath[v.f.path] = v
        if (vFolder != null && vEntries.none { it.folder == vFolder }) vFolder = null
        vShown = VideoList.PAGE
        refreshChipRow()
        refreshVideoList()
    }

    private fun saveVideoPrefs() {
        val e = getSharedPreferences("s", 0).edit()
        e.putString("vsort", vSort.name)
        val f = vFolder
        if (f == null) e.remove("vfolder") else e.putString("vfolder", f)
        e.apply()
    }

    private fun refreshSortRow() {
        sortRow.removeAllViews()
        for (o in VideoSort.values()) {
            sortRow.addView(pill(o.label, vSort == o, 12f) {
                vSort = o
                vShown = VideoList.PAGE
                saveVideoPrefs()
                refreshSortRow()
                refreshVideoList()
            }, lp(0, WC, 1f, 2))
        }
    }

    private fun refreshChipRow() {
        chipRow.removeAllViews()
        val chips = VideoList.chips(vEntries)
        val maxInline = 6
        for ((i, c) in chips.withIndex()) {
            if (i >= maxInline) break
            val b = pill(c.label, vFolder == c.folder, 12f) { pickFolder(c.folder) }
            b.setPadding(dp(12), dp(8), dp(12), dp(8))
            chipRow.addView(b, lp(WC, WC, 0f, 2))
        }
        if (chips.size > maxInline) {
            val more = pill("Folder lain...", false, 12f) { chooseFolder(chips) }
            more.setPadding(dp(12), dp(8), dp(12), dp(8))
            chipRow.addView(more, lp(WC, WC, 0f, 2))
        }
    }

    private fun pickFolder(folder: String?) {
        vFolder = folder
        vShown = VideoList.PAGE
        saveVideoPrefs()
        refreshChipRow()
        refreshVideoList()
    }

    private fun chooseFolder(chips: List<FolderChip>) {
        val total = HashMap<String, Long>()
        for (e in vEntries) total[e.folder] = (total[e.folder] ?: 0L) + e.size
        val labels = chips.map { c ->
            if (c.folder == null) c.label else c.label + " \u00B7 " + fmt(total[c.folder] ?: 0L)
        }.toTypedArray()
        Sheet.Builder(this)
            .setTitle("Pilih folder")
            .setItems(labels) { _, which -> pickFolder(chips[which].folder) }
            .show()
    }

    private fun toggleSelectAll() {
        val all = vFiltered.mapNotNull { vidByPath[it.path] }
        if (all.isEmpty()) return
        val target = !all.all { it.sel }
        for (v in all) v.sel = target
        val last = all.lastOrNull { it.sel }
        if (last != null) {
            lastSel = last
            loadMeta(last)
        }
        refreshVideoList()
        updateEst()
    }

    private fun refreshVideoList() {
        val filtered = VideoList.sort(VideoList.filter(vEntries, vQuery, vFolder), vSort)
        vFiltered = filtered
        listBox.removeAllViews()
        vRendered = 0
        appendRows()
        emptyTv.visibility = if (filtered.isEmpty()) View.VISIBLE else View.GONE
        emptyTv.text = if (vEntries.isEmpty()) "Belum ada video. Ketuk Cari video di penyimpanan." else "Tidak ada video yang cocok."
        val all = filtered.mapNotNull { vidByPath[it.path] }
        selAllBtn.visibility = if (all.isEmpty()) View.GONE else View.VISIBLE
        selAllBtn.text = if (all.isNotEmpty() && all.all { it.sel }) "Kosongkan pilihan" else "Pilih semua (${all.size})"
    }

    /** Tambah baris sampai [vShown]; tidak membangun ulang baris yang sudah ada. */
    private fun appendRows() {
        val n = VideoList.visible(vFiltered.size, vShown)
        val now = System.currentTimeMillis()
        for (i in vRendered until n) {
            val e = vFiltered[i]
            val v = vidByPath[e.path] ?: continue
            listBox.addView(videoRow(v, e, now))
        }
        vRendered = n
        moreBtn.visibility = if (n < vFiltered.size) View.VISIBLE else View.GONE
        moreBtn.text = "Muat lagi ($n dari ${vFiltered.size})"
    }

    private fun showMoreVideos() {
        vShown += VideoList.PAGE
        appendRows()
    }

    private fun videoRow(v: Vid, e: VideoEntry, now: Long): View {
        val r = LinearLayout(this)
        r.orientation = LinearLayout.HORIZONTAL
        r.gravity = Gravity.CENTER_VERTICAL
        r.minimumHeight = dp(56)
        r.setPadding(dp(6), dp(6), dp(6), dp(6))
        val iv = ImageView(this)
        iv.scaleType = ImageView.ScaleType.CENTER_CROP
        iv.background = shape(cLine, 8)
        val sm = v.small
        if (sm != null) {
            iv.setImageBitmap(sm)
        } else {
            thumbIo.execute {
                val bm = smallThumb(v.f)
                v.small = bm
                ui.post { if (bm != null) iv.setImageBitmap(bm) }
            }
        }
        r.addView(iv, lp(dp(56), dp(36), 0f, 0))
        val t = LinearLayout(this)
        t.orientation = LinearLayout.VERTICAL
        t.setPadding(dp(10), 0, dp(8), 0)
        val name = tv(e.name, 14f, cIce, true)
        name.maxLines = 2
        name.ellipsize = android.text.TextUtils.TruncateAt.END
        t.addView(name)
        val cap = tv(VideoList.caption(e, now), 12f, cMute)
        cap.maxLines = 1
        cap.ellipsize = android.text.TextUtils.TruncateAt.END
        t.addView(cap)
        r.addView(t, LinearLayout.LayoutParams(0, WC, 1f))
        val cb = CheckBox(this)
        cb.isChecked = v.sel
        cb.isClickable = false
        cb.isFocusable = false
        r.addView(cb, LinearLayout.LayoutParams(WC, WC))
        fun paint() {
            r.background = if (v.sel) shape(Color.argb(40, 233, 188, 106), 10) else null
        }
        paint()
        r.setOnClickListener {
            v.sel = !v.sel
            cb.isChecked = v.sel
            paint()
            Anim.pop(cb)
            if (v.sel) {
                lastSel = v
                loadMeta(v)
            }
            updateEst()
            val all = vFiltered.mapNotNull { vidByPath[it.path] }
            selAllBtn.text = if (all.isNotEmpty() && all.all { it.sel }) "Kosongkan pilihan" else "Pilih semua (${all.size})"
        }
        r.setOnLongClickListener {
            play(v.f)
            true
        }
        return r
    }

    private fun slider(c: LinearLayout, max: Int, prog: Int, text: (Int) -> String, onSet: (Int) -> Unit) {
        val lbl = label(text(prog))
        c.addView(lbl)
        val sb = SeekBar(this)
        sb.max = max
        sb.progress = prog
        sb.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(s: SeekBar?, p: Int, fromUser: Boolean) {
                onSet(p)
                lbl.text = text(p)
                updateEst()
            }

            override fun onStartTrackingTouch(s: SeekBar?) {}

            override fun onStopTrackingTouch(s: SeekBar?) {
                renderSettings()
            }
        })
        c.addView(sb)
    }

    private fun renderSettings() {
        settingsBox.removeAllViews()
        val c = card()
        c.addView(tv("Kualitas", 16f, cIce, true))
        val pr = LinearLayout(this)
        pr.orientation = LinearLayout.HORIZONTAL
        listOf("Jernih", "Seimbang", "Kecil", "Rek. layar").forEachIndexed { i, n ->
            val pb = pill(n, cfg.matches(i), 12f) {
                cfg.preset(i)
                renderSettings()
                updateEst()
            }
            pb.setSingleLine(true)
            pb.setPadding(dp(2), dp(10), dp(2), dp(10))
            pr.addView(pb, lp(0, WC, 1f, 2))
        }
        c.addView(pr, lp(MP, WC, 0f, 0).also { it.topMargin = dp(6) })

        c.addView(label("Codec"))
        c.addView(segRow(listOf("Hemat ruang", "Paling kompatibel"), cfg.codec) {
            cfg.codec = it
            renderSettings()
        })
        if (cfg.codec == 0 && !Hw.hevc) {
            c.addView(tv("HP ini tidak punya mesin hemat ruang (HEVC) di perangkat keras, jadi dipakai Paling kompatibel (jauh lebih cepat).", 12f, cMute))
        }
        c.addView(label("Resolusi"))
        c.addView(segRow(listOf("Asli", "1080p", "720p", "480p"), cfg.res) {
            cfg.res = it
            renderSettings()
            updateEst()
        })
        c.addView(label("FPS"))
        c.addView(segRow(listOf("Asli", "60", "30", "24"), cfg.fps) {
            cfg.fps = it
            renderSettings()
        })
        c.addView(label("Ukuran hasil"))
        c.addView(segRow(listOf("Otomatis", "Target ukuran", "Manual"), cfg.mode) {
            cfg.mode = it
            renderSettings()
            updateEst()
        })
        when (cfg.mode) {
            0 -> slider(c, 16, (cfg.pct - 20) / 5, { "Ukuran hasil: ${20 + it * 5}% dari ukuran asli" }, { cfg.pct = 20 + it * 5 })
            1 -> {
                val r = LinearLayout(this)
                r.orientation = LinearLayout.HORIZONTAL
                r.setPadding(0, dp(6), 0, 0)
                listOf(10, 25, 50, 100).forEach { mb ->
                    r.addView(pill("$mb MB", cfg.targetMb == mb) {
                        cfg.targetMb = mb
                        renderSettings()
                        updateEst()
                    }, lp(0, WC, 1f, 2))
                }
                c.addView(r)
                slider(c, 39, cfg.targetMb / 5 - 1, { "Target: ${(it + 1) * 5} MB per video" }, { cfg.targetMb = (it + 1) * 5 })
            }
            else -> slider(
                c, 23, Math.round(cfg.br * 2f) - 1,
                { "Ukuran hasil: " + "%.1f".format((it + 1) / 2f) + " Mbps (maks 90% dari asli)" },
                { cfg.br = (it + 1) / 2f }
            )
        }
        c.addView(label("Audio"))
        c.addView(segRow(listOf("Asli", "64k", "Tanpa"), cfg.aud) {
            cfg.aud = it
            renderSettings()
            updateEst()
        })
        c.addView(tv("Hasil selalu dibatasi di bawah ukuran asli, jadi file tidak membesar.", 12f, cMute).also {
            it.setPadding(0, dp(8), 0, 0)
        })
        settingsBox.addView(c, cardLp())
    }

    private fun findVideos() {
        if (!hasStorage()) {
            askStorage()
            toast("Izinkan akses semua file dulu")
            return
        }
        statusTv.text = "Mencari video..."
        io.execute {
            val l = ArrayList<Vid>()
            for (f in Cleaner.videos()) l.add(Vid(f))
            ui.post {
                lastSel = null
                setVideos(l)
                updateEst()
                statusTv.text = if (l.isEmpty()) "Tidak ada video besar ditemukan." else "${l.size} video ditemukan."
            }
        }
    }

    private fun smallThumb(f: File): Bitmap? {
        val r = MediaMetadataRetriever()
        return try {
            r.setDataSource(f.absolutePath)
            val b = r.getFrameAtTime(1_000_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            if (b == null) null
            else Bitmap.createScaledBitmap(b, 160, maxOf(1, b.height * 160 / maxOf(1, b.width)), true)
        } catch (e: Exception) {
            null
        } finally {
            try { r.release() } catch (e: Exception) { }
        }
    }

    private fun probe(v: Vid) {
        val r = MediaMetadataRetriever()
        try {
            r.setDataSource(v.f.absolutePath)
            v.durMs = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            var w = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
            var h = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
            val rot = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
            if (rot == 90 || rot == 270) {
                val t = w
                w = h
                h = t
            }
            v.w = w
            v.h = h
            v.bps = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)?.toLongOrNull() ?: 0L
        } catch (e: Exception) {
        } finally {
            try { r.release() } catch (e: Exception) { }
        }
    }

    private fun probeSize(f: File): Pair<Int, Int> {
        val v = Vid(f)
        probe(v)
        return Pair(v.w, v.h)
    }

    private fun loadMeta(v: Vid) {
        io.execute {
            if (!v.probed()) probe(v)
            ui.post {
                val mbps = "%.1f".format(maxOf(v.bps, v.f.length() * 8000L / maxOf(1L, v.durMs)) / 1e6)
                infoTv.text = "${v.f.name}: ${v.w}x${v.h}, ${mmss(v.durMs / 1000L)}, ${fmt(v.f.length())}, ±$mbps Mbps"
                updateEst()
            }
        }
    }

    private fun updateEst() {
        var cur = 0L
        var est = 0L
        var n = 0
        for (v in vids) {
            if (!v.sel) continue
            n++
            val size = v.f.length()
            cur += size
            est += if (v.probed()) minOf(size, cfg.estBytes(v)) else size / 2
        }
        updateSummary()
        estTv.text = if (n == 0) "Belum ada video dipilih" else "$n video: " + fmt(cur) + " jadi sekitar " + fmt(est)
        if (!Queue.running) {
            goBtn.text = if (n == 0) "Kompres" else "Kompres $n video"
            goBtn.isEnabled = n > 0
            goBtn.alpha = if (n > 0) 1f else 0.5f
        }
    }

    private fun play(f: File) {
        if (!f.exists()) return
        val d = Dialog(this, android.R.style.Theme_Black_NoTitleBar_Fullscreen)
        val vv = VideoView(this)
        val mc = MediaController(this)
        mc.setAnchorView(vv)
        vv.setMediaController(mc)
        vv.setVideoPath(f.absolutePath)
        vv.setOnPreparedListener { it.start() }
        val fl = FrameLayout(this)
        fl.addView(vv, FrameLayout.LayoutParams(MP, MP, Gravity.CENTER))
        d.setContentView(fl)
        d.setOnDismissListener { vv.stopPlayback() }
        d.show()
    }

    // ---- kompres ----

    private fun startCompress() {
        if (previewing) return
        val q = ArrayList<Vid>()
        for (v in vids) if (v.sel) q.add(v)
        if (q.isEmpty()) {
            toast("Pilih video dulu")
            return
        }
        if (!hasStorage()) {
            askStorage()
            return
        }
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 2)
        }
        goBtn.isEnabled = false
        statusTv.text = "Menyiapkan..."
        io.execute {
            for (v in q) if (!v.probed()) probe(v)
            ui.post {
                resCard.visibility = View.GONE
                cmp.release()
                Queue.start(applicationContext, q, cfg)
                refreshComp()
            }
        }
    }

    private fun refreshComp() {
        if (previewing) return
        statusTv.text = if (Queue.status.isEmpty()) "Pilih video, atur kualitas, lalu kompres." else Queue.status
        progBar.progress = Queue.percent
        etaTv.text = if (Queue.eta.isEmpty()) "" else "sisa ±" + Queue.eta
        logTv.text = Queue.log.joinToString("\n")
        if (Queue.running) {
            goBtn.text = "Batal"
            goBtn.isEnabled = true
            goBtn.alpha = 1f
        } else {
            updateEst()
        }
        if (!Queue.running && Queue.done.isNotEmpty() && Queue.stamp != shownStamp) {
            shownStamp = Queue.stamp
            buildChips()
            showResult(Queue.done.size - 1)
        }
    }

    private fun buildChips() {
        chipsBox.removeAllViews()
        if (Queue.done.size < 2) return
        for (i in Queue.done.indices) {
            chipsBox.addView(pill("${i + 1}", false) { showResult(i) }, lp(WC, WC, 0f, 2))
        }
    }

    private fun showResult(i: Int) {
        if (i < 0 || i >= Queue.done.size) return
        val p = Queue.done[i]
        val sz = probeSize(p.second)
        val save = p.first.length() - p.second.length()
        showCompare(
            p.first, p.second, sz.first, sz.second, 0,
            "${p.first.name}: ${fmt(p.first.length())} jadi ${fmt(p.second.length())}, hemat ${fmt(save)}", true
        )
    }

    private fun showCompare(before: File, after: File, w: Int, h: Int, offset: Int, info: String, decision: Boolean) {
        resCard.visibility = View.VISIBLE
        cinfo.text = info
        decideBox.visibility = if (decision) View.VISIBLE else View.GONE
        val maxW = resources.displayMetrics.widthPixels - dp(64)
        val maxH = (resources.displayMetrics.heightPixels * 0.5f).toInt()
        cmp.show(before.absolutePath, after.absolutePath, w, h, maxW, maxH, offset)
        ppBtn.text = "Jeda"
    }

    private fun doPreview() {
        val v = lastSel
        if (v == null || !v.sel) {
            toast("Pilih video dulu")
            return
        }
        if (previewing || Queue.running) return
        previewing = true
        prevBtn.isEnabled = false
        statusTv.text = "Membuat preview 5 detik..."
        io.execute {
            if (!v.probed()) probe(v)
            ui.post { runPreview(v) }
        }
    }

    private fun runPreview(v: Vid) {
        val dur = v.durMs
        val clipLen = minOf(5000L, dur)
        if (clipLen <= 0L) {
            previewing = false
            prevBtn.isEnabled = true
            statusTv.text = "Video ini tidak bisa dibaca."
            return
        }
        val start = maxOf(0L, dur / 2 - clipLen / 2)
        val out = File(cacheDir, "preview.mp4")
        out.delete()
        val t0 = SystemClock.elapsedRealtime()
        val job = Compressor.Job(
            applicationContext, v.f, out, cfg, v.w, v.h, cfg.videoBps(v), start, start + clipLen,
            { p -> statusTv.text = "Preview: $p%" },
            { err, enc ->
                previewing = false
                prevBtn.isEnabled = true
                if (err != null || !out.exists()) {
                    statusTv.text = "Preview gagal: " + (err ?: "tidak ada hasil")
                } else {
                    val full = (out.length() * (dur / clipLen.toDouble())).toLong()
                    val sec = maxOf(0.1, (SystemClock.elapsedRealtime() - t0) / 1000.0)
                    val speed = "%.1f".format(clipLen / 1000.0 / sec)
                    statusTv.text = "Preview jadi: ${speed}x real-time, ${enc ?: "?"}"
                    showCompare(
                        v.f, out, v.w, v.h, start.toInt(),
                        "Perkiraan hasil penuh ±" + fmt(full) + " dari " + fmt(v.f.length()) + " (dihitung dari klip 5 detik)",
                        false
                    )
                }
            }
        )
        previewJob = job
        job.start()
    }

    private fun deleteOriginals() {
        val jobs = ArrayList(Queue.done)
        if (jobs.isEmpty() || busy) return
        busy = true
        io.execute {
            val paths = ArrayList<String>()
            var moved = 0L
            var failed = 0
            for (p in jobs) {
                val src = p.first
                val out = p.second
                val target = File(src.parentFile, src.nameWithoutExtension + ".mp4")
                val sp = src.path
                val gain = src.length() - out.length()
                // File asli dipindah ke Sampah (bisa dipulihkan 7 hari), bukan dihapus permanen.
                if (trash.moveToTrash(listOf(src)).moved.isNotEmpty()) {
                    moved += gain
                    paths.add(sp)
                    if (out.renameTo(target)) paths.add(target.path)
                } else {
                    failed++
                }
            }
            if (paths.isNotEmpty()) MediaScannerConnection.scanFile(this, paths.toTypedArray(), null, null)
            ui.post {
                val gone = HashSet<String>()
                for (p in jobs) if (!p.first.exists()) gone.add(p.first.path)
                val keep = ArrayList<Vid>()
                for (v in vids) if (!gone.contains(v.f.path)) keep.add(v)
                setVideos(keep)
                busy = false
                finishDecision(
                    "File asli dipindah ke Sampah (7 hari). Hasil kompres memakai nama file asli. " +
                        "Kosongkan Sampah di tab Bersihkan untuk benar-benar menghemat ${fmt(moved)}." +
                        (if (failed > 0) " $failed file asli gagal dipindah dan dibiarkan." else "")
                )
            }
            refreshTrashInfo()
        }
    }

    private fun keepBoth() {
        var extra = 0L
        for (p in Queue.done) extra += p.second.length()
        finishDecision("Dua-duanya disimpan. Penyimpanan terpakai ${fmt(extra)} lebih banyak (hasil bernama _starshore.mp4).")
    }

    private fun finishDecision(msg: String) {
        Queue.done.clear()
        Queue.status = msg
        cmp.release()
        resCard.visibility = View.GONE
        refreshComp()
    }

    // ---------- tab Analisis ----------

    private fun renderAna() {
        anaBox.removeAllViews()
        val c = card()
        c.addView(tv("Penyimpanan", 16f, cIce, true))
        val a = ana
        if (a == null) {
            c.addView(tv(if (busy) "Menganalisis..." else "Lihat folder dan file terbesar di penyimpanan. Folder Android/ tidak ikut dihitung.", 13f, cMute))
        } else {
            c.addView(tv("Total terpindai: " + fmt(a.total), 13f, cMute))
            c.addView(label("Folder terbesar"))
            for (f in a.folders) {
                val r = LinearLayout(this)
                r.orientation = LinearLayout.HORIZONTAL
                r.setPadding(0, dp(4), 0, dp(4))
                val n = tv(f.first, 14f, cIce)
                n.maxLines = 1
                n.ellipsize = android.text.TextUtils.TruncateAt.MIDDLE
                r.addView(n, LinearLayout.LayoutParams(0, WC, 1f))
                r.addView(tv(fmt(f.second), 14f, cIce, true))
                c.addView(r)
            }
            c.addView(label("File terbesar (ketuk untuk hapus)"))
            for (f in a.big) {
                val r = LinearLayout(this)
                r.orientation = LinearLayout.HORIZONTAL
                r.setPadding(0, dp(6), 0, dp(6))
                val n = tv(f.name, 13f, cIce)
                n.maxLines = 1
                n.ellipsize = android.text.TextUtils.TruncateAt.MIDDLE
                r.addView(n, LinearLayout.LayoutParams(0, WC, 1f))
                r.addView(tv(fmt(f.length()), 13f, cIce, true))
                r.setOnClickListener { confirmDelete(f) }
                c.addView(r)
            }
        }
        stickyAna.text = if (busy) "Tunggu sebentar..." else if (a == null) "Analisis sekarang" else "Analisis lagi"
        stickyAna.isEnabled = !busy
        stickyAna.alpha = if (busy) 0.5f else 1f
        anaBox.addView(c, cardLp())
    }

    private fun doAna() {
        if (busy) return
        if (!hasStorage()) {
            askStorage()
            toast("Izinkan akses semua file dulu")
            return
        }
        busy = true
        renderAna()
        io.execute {
            val r = Cleaner.analyze()
            ui.post {
                busy = false
                ana = r
                renderAna()
            }
        }
    }

    private fun confirmDelete(f: File) {
        Sheet.Builder(this)
            .setTitle(f.name)
            .setMessage(
                f.path.removePrefix(Cleaner.root.path) + "\n" + fmt(f.length()) +
                    "\n\nPindahkan file ini ke Sampah? Bisa dipulihkan selama 7 hari dari tab Bersihkan."
            )
            .setPositiveButton("Pindahkan") { _, _ ->
                val path = f.path
                io.execute {
                    val ok = trash.moveToTrash(listOf(f)).moved.isNotEmpty()
                    if (ok) MediaScannerConnection.scanFile(this, arrayOf(path), null, null)
                    ui.post {
                        if (ok) {
                            val a = ana
                            if (a != null) {
                                val nb = ArrayList<File>()
                                for (x in a.big) if (x.path != path) nb.add(x)
                                ana = Analysis(a.folders, nb, a.total)
                            }
                            renderAna()
                            toast("Dipindah ke Sampah")
                        } else {
                            toast("Gagal memindahkan")
                        }
                    }
                    refreshTrashInfo()
                }
            }
            .setNegativeButton("Batal", null)
            .show()
    }
}
