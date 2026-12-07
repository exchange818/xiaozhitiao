package com.xiaozhitiao.app

import android.Manifest
import android.app.Activity
import android.content.ContentValues
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.GradientDrawable
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.MediaStore
import android.text.Layout
import android.text.Spannable
import android.text.Spanned
import android.text.style.AbsoluteSizeSpan
import android.text.style.AlignmentSpan
import android.text.style.ForegroundColorSpan
import android.text.style.StyleSpan
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.PopupWindow
import android.widget.Toast
import java.io.File
import java.io.FileOutputStream

/**
 * 小纸条：单 Activity、零第三方依赖，全部使用系统原生控件。
 *
 * 两行工具栏（所有格式按钮均作用于全部文本，无需选中文字）：
 *  第一行：底 整张纸条底色｜字 字体色｜大 放大｜小 缩小｜粗 加粗（按下加粗、弹起正常）
 *  第二行：左 左对齐｜中 居中｜宽 行距增大｜窄 行距减小｜清 清屏｜存 保存图片
 *
 * 一键把编辑区离屏渲染成图片保存到相册（保留光标/选中保护、MediaStore、
 * Android 9 以下 legacy 保存与权限申请逻辑）。
 */
class MainActivity : Activity() {

    private lateinit var card: LinearLayout
    private lateinit var etNote: EditText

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

    // ---- 全局格式状态（作用于全部文本） ----
    private var bgIndex = 1
    private var fgIndex = 0
    private var boldOn = false
    private var sizeSp = 20f        // 与 XML textSize=20sp 一致
    private var lineMult = 1f
    private var pendingBitmap: Bitmap? = null
    private var colorPopup: PopupWindow? = null

    companion object {
        private const val REQ_PERM = 101
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        card = findViewById(R.id.card)
        etNote = findViewById(R.id.etNote)

        // 初始卡片底色（全局）
        card.setBackgroundColor(bgColors[bgIndex])

        // ---- 第一行：底色 / 字体色 / 大(放大) / 小(缩小) / 粗(加粗) ----
        findViewById<Button>(R.id.btnBg).setOnClickListener { showBgPopup() }
        findViewById<Button>(R.id.btnFg).setOnClickListener { showFgPopup() }
        findViewById<Button>(R.id.btnSizeUp).setOnClickListener { changeSize(2f) }
        findViewById<Button>(R.id.btnSizeDown).setOnClickListener { changeSize(-2f) }
        findViewById<Button>(R.id.btnBold).setOnClickListener { toggleBold() }

        // ---- 第二行：左 / 中 / 宽(行距增) / 窄(行距减) / 清 / 存 ----
        findViewById<Button>(R.id.btnAlignLeft).setOnClickListener {
            applyAlignment(Layout.Alignment.ALIGN_NORMAL)
        }
        findViewById<Button>(R.id.btnAlignCenter).setOnClickListener {
            applyAlignment(Layout.Alignment.ALIGN_CENTER)
        }
        findViewById<Button>(R.id.btnLineUp).setOnClickListener { changeLine(0.1f) }
        findViewById<Button>(R.id.btnLineDown).setOnClickListener { changeLine(-0.1f) }
        findViewById<Button>(R.id.btnClear).setOnClickListener { clearAll() }
        findViewById<Button>(R.id.btnSave).setOnClickListener { onSaveClicked() }

        styleToolButtons()
    }

    // ===================== 底色 / 字体色 / 对齐 =====================

    /** 底色：全局卡片底色；非模态弹层，不压暗主屏幕，便于边看边选 */
    private fun showBgPopup() {
        showColorPopup(findViewById(R.id.btnBg), bgColors, bgIndex) { i ->
            bgIndex = i
            card.setBackgroundColor(bgColors[i])
        }
    }

    /** 字体色：直接作用于全部文本，无需选中文字 */
    private fun showFgPopup() {
        showColorPopup(findViewById(R.id.btnFg), fgColors, fgIndex) { i ->
            fgIndex = i
            applyFgColor()
        }
    }

    private fun applyFgColor() {
        val s = etNote.text as Spannable
        s.getSpans(0, s.length, ForegroundColorSpan::class.java).forEach { s.removeSpan(it) }
        if (s.isNotEmpty()) {
            s.setSpan(
                ForegroundColorSpan(fgColors[fgIndex]),
                0, s.length, Spanned.SPAN_INCLUSIVE_INCLUSIVE
            )
        }
    }

    /** 对齐：作用于全部文本（AlignmentSpan.Standard，段落级） */
    private fun applyAlignment(alignment: Layout.Alignment) {
        val s = etNote.text as Spannable
        s.getSpans(0, s.length, AlignmentSpan::class.java).forEach { s.removeSpan(it) }
        if (s.isNotEmpty()) {
            s.setSpan(
                AlignmentSpan.Standard(alignment),
                0, s.length, Spanned.SPAN_INCLUSIVE_INCLUSIVE
            )
        }
    }

    // ===================== 加粗 / 字号 / 行距 =====================

    /** 加粗切换：按下加粗、弹起恢复正常，作用于全部文本 */
    private fun toggleBold() {
        boldOn = !boldOn
        val s = etNote.text as Spannable
        s.getSpans(0, s.length, StyleSpan::class.java).forEach { s.removeSpan(it) }
        if (boldOn && s.isNotEmpty()) {
            s.setSpan(
                StyleSpan(android.graphics.Typeface.BOLD),
                0, s.length, Spanned.SPAN_INCLUSIVE_INCLUSIVE
            )
        }
    }

    /** 字号放大/缩小：以全局字号状态为准反复 ±2sp，可放大、缩小、回到原大小 */
    private fun changeSize(delta: Float) {
        sizeSp = (sizeSp + delta).coerceIn(12f, 64f)
        val s = etNote.text as Spannable
        val density = resources.displayMetrics.density
        s.getSpans(0, s.length, AbsoluteSizeSpan::class.java).forEach { s.removeSpan(it) }
        if (s.isNotEmpty()) {
            s.setSpan(
                AbsoluteSizeSpan((sizeSp * density).toInt()),
                0, s.length, Spanned.SPAN_INCLUSIVE_INCLUSIVE
            )
        }
    }

    /** 行距：宽=增大、窄=减小，作用于全部文本；用原生 setLineSpacing 倍率，实时生效、可叠加回落 */
    private fun changeLine(delta: Float) {
        lineMult = (lineMult + delta).coerceIn(1.0f, 2.4f)
        etNote.setLineSpacing(0f, lineMult)
    }

    // ===================== 清屏 =====================

    /** 清屏：清除全部文字，并把文字格式状态复位为默认（底色、字色选择保留） */
    private fun clearAll() {
        etNote.setText("")
        boldOn = false
        sizeSp = 20f
        lineMult = 1f
        etNote.setLineSpacing(0f, lineMult)
        etNote.requestFocus()
    }

    // ===================== 色板弹层（非模态，不压暗背景） =====================

    private fun showColorPopup(anchor: View, colors: IntArray, selected: Int, onPick: (Int) -> Unit) {
        colorPopup?.dismiss()
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setBackgroundColor(0xFFFFFFFF.toInt())
            val pad = dp(6)
            setPadding(pad, pad, pad, pad)
        }
        val h = dp(44)
        colors.forEachIndexed { i, col ->
            val v = View(this)
            val lp = LinearLayout.LayoutParams(0, h, 1f)
            lp.setMargins(dp(3), dp(3), dp(3), dp(3))
            v.layoutParams = lp
            v.background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(8).toFloat()
                setColor(col)
                setStroke(
                    dp(if (i == selected) 3 else 1),
                    if (i == selected) 0xFF333333.toInt() else 0x33000000
                )
            }
            v.setOnClickListener {
                onPick(i)
                colorPopup?.dismiss()
            }
            row.addView(v)
        }
        // focusable=false：不抢焦点、不压暗主屏幕，底色效果可实时观察
        val popup = PopupWindow(row, LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT, false)
        popup.setBackgroundDrawable(GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(10).toFloat()
            setColor(0xFFFFFFFF.toInt())
        })
        popup.elevation = dp(8).toFloat()
        popup.isOutsideTouchable = true
        popup.setOnDismissListener { colorPopup = null }
        colorPopup = popup
        popup.showAsDropDown(anchor, 0, dp(8), Gravity.TOP or Gravity.START)
    }

    /** 工具栏按钮统一浅色圆角样式，内容水平垂直居中 */
    private fun styleToolButtons() {
        val ids = intArrayOf(
            R.id.btnBg, R.id.btnFg, R.id.btnSizeUp, R.id.btnSizeDown, R.id.btnBold,
            R.id.btnAlignLeft, R.id.btnAlignCenter, R.id.btnLineUp, R.id.btnLineDown,
            R.id.btnClear, R.id.btnSave
        )
        ids.forEach { id ->
            val b = findViewById<Button>(id)
            val gd = GradientDrawable()
            gd.shape = GradientDrawable.RECTANGLE
            gd.cornerRadius = dp(8).toFloat()
            gd.setColor(0xFFFFFFFF.toInt())
            gd.setStroke(dp(1), 0xFFDDDDDD.toInt())
            b.background = gd
            b.gravity = Gravity.CENTER
            b.minHeight = dp(44)
        }
    }

    // ===================== 保存图片（逻辑保持不变） =====================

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
