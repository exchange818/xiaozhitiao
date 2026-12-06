package com.xiaozhitiao.app

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.ContentValues
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.MediaStore
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import java.io.File
import java.io.FileOutputStream

/**
 * 小纸条：单 Activity、零第三方依赖，全部使用系统原生控件。
 * 功能：文字编辑、字号±、背景色/字体色、左/中/右对齐、行距±、
 *       系统字体切换，一键把编辑区渲染成图片保存到相册。
 */
class MainActivity : Activity() {

    private lateinit var card: LinearLayout
    private lateinit var etNote: EditText
    private lateinit var status: TextView
    private lateinit var bgRow: LinearLayout
    private lateinit var fgRow: LinearLayout

    // ---- 样式状态 ----
    private var textSizeSp = 20f
    private var lineMult = 1.2f
    private var bgIndex = 1
    private var fgIndex = 0
    private var fontIndex = 0
    private var align: Int = Gravity.START

    // ---- 预设色板 ----
    private val bgColors = intArrayOf(
        0xFFFFFFFF.toInt(), // 白
        0xFFFFF3D6.toInt(), // 米黄
        0xFFFCE4EC.toInt(), // 浅粉
        0xFFE3F2FD.toInt(), // 浅蓝
        0xFFE8F5E9.toInt(), // 浅绿
        0xFFECEFF1.toInt(), // 浅灰
        0xFFEDE7F6.toInt(), // 淡紫
        0xFF424242.toInt()  // 深灰
    )

    private val fgColors = intArrayOf(
        0xFF212121.toInt(), // 黑
        0xFF616161.toInt(), // 深灰
        0xFFD32F2F.toInt(), // 红
        0xFF1565C0.toInt(), // 蓝
        0xFF2E7D32.toInt(), // 绿
        0xFF8D6E63.toInt(), // 棕
        0xFF6A1B9A.toInt(), // 紫
        0xFFFFFFFF.toInt()  // 白
    )

    // ---- 系统自带字体（不打包任何 ttf）----
    private data class FontItem(val name: String, val typeface: Typeface)

    private val fonts = listOf(
        FontItem("默认", Typeface.DEFAULT),
        FontItem("粗体", Typeface.DEFAULT_BOLD),
        FontItem("斜体", Typeface.create(Typeface.DEFAULT, Typeface.ITALIC)),
        FontItem("粗斜体", Typeface.create(Typeface.DEFAULT, Typeface.BOLD_ITALIC)),
        FontItem("无衬线", Typeface.SANS_SERIF),
        FontItem("衬线", Typeface.SERIF),
        FontItem("等宽", Typeface.MONOSPACE)
    )

    private var pendingBitmap: Bitmap? = null

    companion object {
        private const val REQ_PERM = 101
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        card = findViewById(R.id.card)
        etNote = findViewById(R.id.etNote)
        status = findViewById(R.id.status)
        bgRow = findViewById(R.id.bgRow)
        fgRow = findViewById(R.id.fgRow)

        findViewById<Button>(R.id.btnSizePlus).setOnClickListener {
            textSizeSp = (textSizeSp + 2f).coerceAtMost(64f); applyStyle()
        }
        findViewById<Button>(R.id.btnSizeMinus).setOnClickListener {
            textSizeSp = (textSizeSp - 2f).coerceAtLeast(12f); applyStyle()
        }
        findViewById<Button>(R.id.btnLinePlus).setOnClickListener {
            lineMult = (lineMult + 0.1f).coerceAtMost(2.4f); applyStyle()
        }
        findViewById<Button>(R.id.btnLineMinus).setOnClickListener {
            lineMult = (lineMult - 0.1f).coerceAtLeast(1.0f); applyStyle()
        }
        findViewById<Button>(R.id.btnAlignLeft).setOnClickListener {
            align = Gravity.START; applyStyle()
        }
        findViewById<Button>(R.id.btnAlignCenter).setOnClickListener {
            align = Gravity.CENTER_HORIZONTAL; applyStyle()
        }
        findViewById<Button>(R.id.btnAlignRight).setOnClickListener {
            align = Gravity.END; applyStyle()
        }
        findViewById<Button>(R.id.btnFont).setOnClickListener { showFontDialog() }
        findViewById<Button>(R.id.btnSave).setOnClickListener { onSaveClicked() }
        findViewById<Button>(R.id.btnClear).setOnClickListener {
            etNote.setText("")
            etNote.requestFocus()
        }

        buildSwatches(bgRow, bgColors, bgIndex) { bgIndex = it; applyStyle() }
        buildSwatches(fgRow, fgColors, fgIndex) { fgIndex = it; applyStyle() }
        applyStyle()
    }

    /** 把当前状态一次性应用到编辑区 */
    private fun applyStyle() {
        etNote.setTextSize(TypedValue.COMPLEX_UNIT_SP, textSizeSp)
        etNote.setLineSpacing(0f, lineMult)
        card.setBackgroundColor(bgColors[bgIndex])
        etNote.setTextColor(fgColors[fgIndex])
        etNote.gravity = align or Gravity.TOP
        etNote.typeface = fonts[fontIndex].typeface
        status.text = "字号 ${textSizeSp.toInt()}sp · 行距 ${"%.1f".format(lineMult)} · 字体 ${fonts[fontIndex].name}"
        // 重绘色板选中框
        buildSwatches(bgRow, bgColors, bgIndex) { bgIndex = it; applyStyle() }
        buildSwatches(fgRow, fgColors, fgIndex) { fgIndex = it; applyStyle() }
    }

    /** 系统字体选择弹窗 */
    private fun showFontDialog() {
        val names = fonts.map { it.name }.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle("选择字体")
            .setSingleChoiceItems(names, fontIndex) { dialog, which ->
                fontIndex = which
                applyStyle()
                dialog.dismiss()
            }
            .show()
    }

    /** 生成色板按钮，选中项加描边 */
    private fun buildSwatches(row: LinearLayout, colors: IntArray, selected: Int, onPick: (Int) -> Unit) {
        row.removeAllViews()
        val h = dp(36)
        val gap = dp(3)
        colors.forEachIndexed { i, c ->
            val v = View(this)
            // weight=1 横向均分，整行总宽与上方按钮行一致，8 色全部完整显示
            val lp = LinearLayout.LayoutParams(0, h, 1f)
            lp.setMargins(gap, gap, gap, gap)
            v.layoutParams = lp
            val gd = GradientDrawable()
            gd.shape = GradientDrawable.RECTANGLE
            gd.cornerRadius = dp(8).toFloat()
            gd.setColor(c)
            gd.setStroke(
                dp(if (i == selected) 3 else 1),
                if (i == selected) 0xFF333333.toInt() else 0x33000000
            )
            v.background = gd
            v.setOnClickListener { onPick(i) }
            row.addView(v)
        }
    }

    private fun onSaveClicked() {
        if (etNote.text.isBlank()) {
            Toast.makeText(this, "先写点内容再生成图片哦", Toast.LENGTH_SHORT).show()
            return
        }
        val bmp = captureCard()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            saveScoped(bmp)
        } else {
            if (checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) ==
                PackageManager.PERMISSION_GRANTED
            ) {
                saveLegacy(bmp)
            } else {
                pendingBitmap = bmp
                requestPermissions(arrayOf(Manifest.permission.WRITE_EXTERNAL_STORAGE), REQ_PERM)
            }
        }
    }

    /** 把纸条卡片离屏测量后直接 draw 到 Bitmap，预览与导出完全一致 */
    private fun captureCard(): Bitmap {
        val screenW = resources.displayMetrics.widthPixels
        val targetW = screenW - dp(32) // 根布局左右各 16dp 内边距

        // 截图前临时隐藏光标、收起文本选择，避免光标/选中框/手柄被画进图片
        val oldCursorVisible = etNote.isCursorVisible
        val selStart = etNote.selectionStart
        val selEnd = etNote.selectionEnd
        etNote.setCursorVisible(false)
        if (selStart != selEnd) etNote.setSelection(selStart)

        return try {
            card.measure(
                View.MeasureSpec.makeMeasureSpec(targetW, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
            )
            val targetH = card.measuredHeight
            val bitmap = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            val oldL = card.left
            val oldT = card.top
            val oldR = card.right
            val oldB = card.bottom
            card.layout(0, 0, targetW, targetH)
            card.draw(canvas)
            card.layout(oldL, oldT, oldR, oldB)
            bitmap
        } finally {
            // 绘制完成后恢复光标与原文本选择
            etNote.setCursorVisible(oldCursorVisible)
            if (selStart != selEnd) etNote.setSelection(selStart, selEnd)
        }
    }

    /** Android 10+：MediaStore 插入，免存储权限 */
    private fun saveScoped(bmp: Bitmap) {
        val name = "小纸条_${System.currentTimeMillis()}.png"
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, name)
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/小纸条")
        }
        val uri: Uri? = contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
        if (uri == null) {
            Toast.makeText(this, "保存失败：无法写入相册", Toast.LENGTH_SHORT).show()
            return
        }
        contentResolver.openOutputStream(uri).use { out ->
            bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        Toast.makeText(this, "已保存到相册（Pictures/小纸条）", Toast.LENGTH_SHORT).show()
    }

    /** Android 9 及以下：写公共 Pictures 目录并触发媒体扫描 */
    private fun saveLegacy(bmp: Bitmap) {
        val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "小纸条")
        if (!dir.exists()) dir.mkdirs()
        val file = File(dir, "小纸条_${System.currentTimeMillis()}.png")
        FileOutputStream(file).use { out ->
            bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        MediaScannerConnection.scanFile(this, arrayOf(file.absolutePath), arrayOf("image/png"), null)
        Toast.makeText(this, "已保存到相册（Pictures/小纸条）", Toast.LENGTH_SHORT).show()
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQ_PERM) {
            if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                pendingBitmap?.let { saveLegacy(it) }
            } else {
                Toast.makeText(this, "需要存储权限才能保存图片", Toast.LENGTH_SHORT).show()
            }
            pendingBitmap = null
        }
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()
}
