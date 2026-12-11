package com.reelboost.app

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentValues
import android.content.Intent
import android.content.res.ColorStateList
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.view.MotionEvent
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.CheckBox
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.effect.Brightness
import androidx.media3.effect.Contrast
import androidx.media3.effect.HslAdjustment
import androidx.media3.effect.Presentation
import androidx.media3.effect.RgbAdjustment
import androidx.media3.transformer.Composition
import androidx.media3.transformer.DefaultEncoderFactory
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import androidx.media3.transformer.VideoEncoderSettings
import com.google.android.material.chip.Chip
import com.reelboost.app.databinding.ActivityMainBinding
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var b: ActivityMainBinding
    private val h = Handler(Looper.getMainLooper())

    private var niche = "Lifestyle"
    private var tagCount = 5
    private var lastTopic = ""

    private var videoUri: Uri? = null
    private var durationSec = 0f
    private var look = "Vivid"
    private var exportedUri: Uri? = null
    private var transformer: Transformer? = null
    private var exporting = false

    private lateinit var tabs: List<TextView>
    private lateinit var pages: List<View>

    private val picker = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) loadVideo(uri)
    }

    private val checkItems = listOf(
        "Strong hook in the first 2 seconds",
        "Vertical 9:16 video",
        "Short and tight (about 7–30 seconds)",
        "On-screen text or captions",
        "Clear, clean audio",
        "Trending or fitting audio",
        "Clear call to action (save / share / follow)",
        "Relevant hashtags (a few, not 30)",
        "Posted when your followers are active"
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        b = ActivityMainBinding.inflate(layoutInflater)
        setContentView(b.root)

        tabs = listOf(b.tabToolkit, b.tabEnhance, b.tabCheck)
        pages = listOf(b.pageToolkit, b.pageEnhance, b.pageCheck)
        tabs.forEachIndexed { i, t -> t.setOnClickListener { selectTab(i) } }
        selectTab(0)

        listOf(b.btnGenerate, b.btnCopyCaption, b.btnCopyTags, b.btnPick, b.btnExport, b.btnShare).forEach { it.pressable() }

        // entrance animation
        b.logo.scaleX = 0f
        b.logo.scaleY = 0f
        b.logo.rotation = -180f
        b.logo.animate().scaleX(1f).scaleY(1f).rotation(0f).setDuration(700)
            .setInterpolator(OvershootInterpolator(1.8f)).start()

        setupToolkit()
        setupEnhancer()
        setupChecklist()
    }

    // ---------- helpers ----------
    private fun View.pressable() {
        setOnTouchListener { v, e ->
            when (e.action) {
                MotionEvent.ACTION_DOWN -> v.animate().scaleX(0.95f).scaleY(0.95f).setDuration(80).start()
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL ->
                    v.animate().scaleX(1f).scaleY(1f).setDuration(140).start()
            }
            false
        }
    }

    private fun chipColors() = ColorStateList(
        arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf()),
        intArrayOf(0xFFF107A3.toInt(), 0xFF2A2342.toInt())
    )

    private fun makeChip(label: String, checked: Boolean, onSelect: () -> Unit): Chip =
        Chip(this).apply {
            text = label
            isCheckable = true
            isChecked = checked
            isCheckedIconVisible = false
            chipBackgroundColor = chipColors()
            setTextColor(0xFFFFFFFF.toInt())
            id = View.generateViewId()
            setOnClickListener { onSelect() }
        }

    private fun copy(text: String) {
        val cm = getSystemService(ClipboardManager::class.java)
        cm.setPrimaryClip(ClipData.newPlainText("ReelBoost", text))
        Toast.makeText(this, "Copied", Toast.LENGTH_SHORT).show()
    }

    private fun selectTab(i: Int) {
        tabs.forEachIndexed { idx, t ->
            t.setBackgroundResource(if (idx == i) R.drawable.tab_sel else 0)
            t.setTextColor(if (idx == i) 0xFFFFFFFF.toInt() else 0xFF9A93B8.toInt())
        }
        pages.forEachIndexed { idx, p ->
            if (idx == i) {
                p.visibility = View.VISIBLE
                p.alpha = 0f
                p.translationY = 40f
                p.animate().alpha(1f).translationY(0f).setDuration(280)
                    .setInterpolator(DecelerateInterpolator()).start()
            } else {
                p.visibility = View.GONE
            }
        }
    }

    // ---------- Toolkit ----------
    private fun setupToolkit() {
        ReelIdeas.niches.forEach { n ->
            b.chipNiche.addView(makeChip(n, n == niche) { niche = n })
        }
        listOf(5, 10, 20).forEach { c ->
            b.chipCount.addView(makeChip("$c tags", c == tagCount) {
                tagCount = c
                if (lastTopic.isNotEmpty()) refreshTags()
            })
        }
        b.btnGenerate.setOnClickListener { generate() }
        b.btnCopyCaption.setOnClickListener { copy(b.tvCaption.text.toString()) }
        b.btnCopyTags.setOnClickListener { copy(b.tvTags.text.toString()) }
    }

    private fun generate() {
        val topic = b.etTopic.text.toString().trim()
        if (topic.isEmpty()) {
            b.etTopic.error = "Type your reel topic first"
            b.etTopic.animate().translationX(14f).setDuration(60).withEndAction {
                b.etTopic.animate().translationX(-14f).setDuration(60).withEndAction {
                    b.etTopic.animate().translationX(0f).setDuration(60).start()
                }.start()
            }.start()
            return
        }
        lastTopic = topic
        b.hooksList.removeAllViews()
        ReelIdeas.hooks(topic, 5).forEach { hook ->
            b.hooksList.addView(TextView(this).apply {
                text = hook
                setTextColor(0xFFFFFFFF.toInt())
                textSize = 14f
                setBackgroundResource(R.drawable.row_bg)
                setPadding(28, 22, 28, 22)
                layoutParams = android.widget.LinearLayout.LayoutParams(-1, -2).apply { topMargin = 14 }
                setOnClickListener { copy(hook) }
                pressable()
            })
        }
        b.tvCaption.text = ReelIdeas.caption(topic)
        refreshTags()
        b.results.visibility = View.VISIBLE
        listOf(b.cardHooks, b.cardCaption, b.cardTags).forEachIndexed { i, c ->
            c.alpha = 0f
            c.translationY = 70f
            c.animate().alpha(1f).translationY(0f).setStartDelay(i * 120L).setDuration(380)
                .setInterpolator(DecelerateInterpolator()).start()
        }
    }

    private fun refreshTags() {
        b.tvTags.text = ReelIdeas.hashtags(lastTopic, niche, tagCount).joinToString(" ")
    }

    // ---------- Enhancer ----------
    private fun setupEnhancer() {
        listOf("Vivid", "Warm", "Cinematic", "Original").forEach { l ->
            b.chipLook.addView(makeChip(l, l == look) { look = l })
        }
        b.btnPick.setOnClickListener { picker.launch("video/*") }
        b.video.setOnClickListener {
            if (b.video.isPlaying) b.video.pause() else b.video.start()
        }
        b.slider.addOnChangeListener { _, _, _ -> updateTrimText() }
        b.btnExport.setOnClickListener { startExport() }
        b.btnShare.setOnClickListener { shareToInstagram() }
    }

    private fun fmt(sec: Float): String {
        val s = sec.toInt()
        return String.format(Locale.US, "%d:%02d", s / 60, s % 60)
    }

    private fun updateTrimText() {
        val v = b.slider.values
        if (v.size < 2) return
        b.tvTrim.text = "Trim: ${fmt(v[0])} – ${fmt(v[1])}  (${String.format(Locale.US, "%.1f", v[1] - v[0])}s)"
    }

    private fun loadVideo(uri: Uri) {
        val r = MediaMetadataRetriever()
        var ms = 0L
        try {
            r.setDataSource(this, uri)
            ms = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
        } catch (e: Exception) {
            Toast.makeText(this, "Could not read that video", Toast.LENGTH_LONG).show()
            return
        } finally {
            r.release()
        }
        if (ms < 1000) {
            Toast.makeText(this, "Video is too short", Toast.LENGTH_LONG).show()
            return
        }
        videoUri = uri
        exportedUri = null
        durationSec = ms / 1000f

        b.slider.valueFrom = 0f
        b.slider.values = listOf(0f, 0f)
        b.slider.valueTo = durationSec
        b.slider.values = listOf(0f, durationSec)
        updateTrimText()

        b.video.setVideoURI(uri)
        b.video.setOnPreparedListener { mp ->
            mp.isLooping = true
            b.video.seekTo(200)
        }
        b.editor.visibility = View.VISIBLE
        b.editor.alpha = 0f
        b.editor.animate().alpha(1f).setDuration(350).start()
        b.btnShare.visibility = View.GONE
        b.tvStatus.text = "Tap the video to play or pause"
    }

    private fun startExport() {
        if (exporting) return
        val uri = videoUri ?: run {
            Toast.makeText(this, "Choose a video first", Toast.LENGTH_SHORT).show()
            return
        }
        val v = b.slider.values
        val startMs = (v[0] * 1000).toLong()
        val endMs = (v[1] * 1000).toLong()
        if (endMs - startMs < 1000) {
            Toast.makeText(this, "Trim must be at least 1 second", Toast.LENGTH_SHORT).show()
            return
        }
        b.video.pause()

        val clip = MediaItem.ClippingConfiguration.Builder()
            .setStartPositionMs(startMs)
            .setEndPositionMs(endMs)
            .build()
        val mediaItem = MediaItem.Builder().setUri(uri).setClippingConfiguration(clip).build()

        val fx = mutableListOf<Effect>()
        if (b.switchCrop.isChecked) {
            fx.add(Presentation.createForWidthAndHeight(1080, 1920, Presentation.LAYOUT_SCALE_TO_FIT_WITH_CROP))
        }
        when (look) {
            "Vivid" -> {
                fx.add(Contrast(0.12f))
                fx.add(Brightness(0.03f))
                fx.add(HslAdjustment.Builder().adjustSaturation(22f).build())
            }
            "Warm" -> {
                fx.add(RgbAdjustment.Builder().setRedScale(1.06f).setBlueScale(0.94f).build())
                fx.add(Contrast(0.08f))
                fx.add(HslAdjustment.Builder().adjustSaturation(10f).build())
            }
            "Cinematic" -> {
                fx.add(Contrast(0.22f))
                fx.add(RgbAdjustment.Builder().setRedScale(1.02f).setBlueScale(1.05f).build())
                fx.add(HslAdjustment.Builder().adjustSaturation(-6f).build())
            }
        }
        val edited = EditedMediaItem.Builder(mediaItem)
            .setEffects(Effects(emptyList(), fx))
            .build()

        val out = File(cacheDir, "reel_${System.currentTimeMillis()}.mp4")
        val encoderFactory = DefaultEncoderFactory.Builder(this)
            .setRequestedVideoEncoderSettings(VideoEncoderSettings.Builder().setBitrate(12_000_000).build())
            .build()

        val t = Transformer.Builder(this)
            .setVideoMimeType(MimeTypes.VIDEO_H264)
            .setEncoderFactory(encoderFactory)
            .addListener(object : Transformer.Listener {
                override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                    exporting = false
                    val saved = saveVideo(out)
                    out.delete()
                    b.progress.visibility = View.GONE
                    if (saved != null) {
                        exportedUri = saved
                        b.tvStatus.text = "Done! Saved to Movies/ReelBoost"
                        b.btnShare.visibility = View.VISIBLE
                        b.btnShare.alpha = 0f
                        b.btnShare.animate().alpha(1f).setDuration(400).start()
                    } else {
                        b.tvStatus.text = "Export finished but saving failed"
                    }
                }

                override fun onError(composition: Composition, exportResult: ExportResult, exportException: ExportException) {
                    exporting = false
                    b.progress.visibility = View.GONE
                    b.tvStatus.text = "Export failed: ${exportException.message}"
                }
            })
            .build()
        transformer = t
        exporting = true
        exportedUri = null
        b.btnShare.visibility = View.GONE
        b.progress.visibility = View.VISIBLE
        b.progress.progress = 0
        b.tvStatus.text = "Boosting your reel…"
        t.start(edited, out.absolutePath)
        pollProgress()
    }

    private fun pollProgress() {
        val t = transformer ?: return
        val holder = ProgressHolder()
        h.postDelayed(object : Runnable {
            override fun run() {
                if (!exporting) return
                if (t.getProgress(holder) != Transformer.PROGRESS_STATE_NOT_STARTED) {
                    b.progress.setProgressCompat(holder.progress, true)
                    b.tvStatus.text = "Boosting your reel… ${holder.progress}%"
                }
                h.postDelayed(this, 400)
            }
        }, 400)
    }

    private fun saveVideo(src: File): Uri? {
        val name = "REEL_" + SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val cv = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, "$name.mp4")
            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/ReelBoost")
            put(MediaStore.Video.Media.IS_PENDING, 1)
        }
        val uri = contentResolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, cv) ?: return null
        return try {
            contentResolver.openOutputStream(uri)?.use { o -> src.inputStream().use { it.copyTo(o) } }
            val done = ContentValues().apply { put(MediaStore.Video.Media.IS_PENDING, 0) }
            contentResolver.update(uri, done, null, null)
            uri
        } catch (e: Exception) {
            contentResolver.delete(uri, null, null)
            null
        }
    }

    private fun shareToInstagram() {
        val uri = exportedUri ?: return
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "video/mp4"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        try {
            startActivity(Intent(send).setPackage("com.instagram.android"))
        } catch (e: ActivityNotFoundException) {
            startActivity(Intent.createChooser(send, "Share reel"))
        }
    }

    // ---------- Checklist ----------
    private fun setupChecklist() {
        val boxes = mutableListOf<CheckBox>()
        checkItems.forEach { label ->
            val cb = CheckBox(this).apply {
                text = label
                setTextColor(0xFFFFFFFF.toInt())
                textSize = 14f
                buttonTintList = ColorStateList.valueOf(0xFFF107A3.toInt())
                setBackgroundResource(R.drawable.row_bg)
                setPadding(24, 24, 24, 24)
                layoutParams = android.widget.LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = 12 }
                pressable()
            }
            cb.setOnCheckedChangeListener { _, _ ->
                val pct = boxes.count { it.isChecked } * 100 / boxes.size
                b.scoreRing.setProgressCompat(pct, true)
                b.tvScore.text = "$pct%"
                b.tvScore.scaleX = 1.25f
                b.tvScore.scaleY = 1.25f
                b.tvScore.animate().scaleX(1f).scaleY(1f).setDuration(250)
                    .setInterpolator(OvershootInterpolator()).start()
                b.tvScoreMsg.text = when {
                    pct >= 90 -> "Ready to post 🚀"
                    pct >= 60 -> "Looking good, polish a bit more"
                    pct > 0 -> "Good start, keep ticking"
                    else -> "Tick what your reel already has"
                }
            }
            boxes.add(cb)
            b.checkList.addView(cb)
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        exporting = false
        transformer?.cancel()
        h.removeCallbacksAndMessages(null)
    }
}
