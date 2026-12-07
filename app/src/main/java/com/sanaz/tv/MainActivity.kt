package com.sanaz.tv

import android.app.Activity
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.TextUtils
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.PlayerView
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import coil.load

data class Ch(val name: String, val logo: String, val group: String, val url: String)

@OptIn(UnstableApi::class)
class MainActivity : Activity() {
    private lateinit var exo: ExoPlayer
    private lateinit var panel: LinearLayout
    private lateinit var catLabel: TextView
    private lateinit var list: RecyclerView
    private lateinit var status: TextView
    private lateinit var tag: TextView
    private val h = Handler(Looper.getMainLooper())
    private val hideTag = Runnable { tag.visibility = View.GONE }
    private var all = listOf<Ch>()
    private var groups = listOf<String>()
    private var gi = 0
    private var shown = listOf<Ch>()
    private var cur: Ch? = null
    private val adapter = Adapter()

    private fun Int.dp() = (this * resources.displayMetrics.density).toInt()
    private fun rounded(c: Long, r: Int = 12) = GradientDrawable().apply {
        setColor(c.toInt()); cornerRadius = r.dp().toFloat()
    }

    private fun parse(text: String): List<Ch> {
        val rx = Regex("([\\w-]+)=\"([^\"]*)\"")
        val out = ArrayList<Ch>()
        var name = ""; var logo = ""; var group = "Diğer"
        for (raw in text.lines()) {
            val l = raw.trim()
            if (l.startsWith("#EXTINF")) {
                val a = rx.findAll(l).associate { it.groupValues[1] to it.groupValues[2] }
                logo = a["tvg-logo"] ?: ""
                group = (a["group-title"] ?: "Diğer").removePrefix("Live TV / ").trim()
                name = l.substringAfterLast(",").trim()
            } else if (l.isNotEmpty() && !l.startsWith("#")) {
                if (name.isNotEmpty()) out.add(Ch(name, logo, group, l))
                name = ""
            }
        }
        return out
    }

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        all = parse(assets.open("playlist.m3u").bufferedReader().use { it.readText() })
        groups = listOf("Tümü") + all.map { it.group }.distinct()

        val http = DefaultHttpDataSource.Factory()
            .setAllowCrossProtocolRedirects(true)
            .setUserAgent("Mozilla/5.0 (Linux; Android 9) Sanaz/1.0")
        exo = ExoPlayer.Builder(this).setMediaSourceFactory(DefaultMediaSourceFactory(http)).build()
        exo.addListener(object : Player.Listener {
            override fun onPlaybackStateChanged(s: Int) {
                if (s == Player.STATE_BUFFERING) say("Yükleniyor…")
                if (s == Player.STATE_READY) status.visibility = View.GONE
            }
            override fun onPlayerError(e: PlaybackException) = say("Bu kanal şu an açılmıyor")
        })

        val root = FrameLayout(this).apply { setBackgroundColor(Color.BLACK) }
        val pv = PlayerView(this).apply {
            player = exo; useController = false; isFocusable = false
        }
        root.addView(pv, ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)

        panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(20.dp(), 20.dp(), 20.dp(), 20.dp())
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(0xF2121528L.toInt(), 0xE60B0D1CL.toInt())
            )
        }
        val head = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        head.addView(ImageView(this).apply { setImageResource(R.mipmap.ic_launcher) }, 48.dp(), 48.dp())
        head.addView(TextView(this).apply {
            text = "Sanaz"; textSize = 26f; setTextColor(Color.WHITE)
            typeface = Typeface.DEFAULT_BOLD; setPadding(14.dp(), 0, 0, 0)
        })
        panel.addView(head)
        catLabel = TextView(this).apply {
            textSize = 18f; setTextColor(Color.parseColor("#9FB3FF"))
            setPadding(4.dp(), 14.dp(), 4.dp(), 10.dp())
        }
        panel.addView(catLabel)
        list = RecyclerView(this).apply {
            layoutManager = LinearLayoutManager(this@MainActivity)
            adapter = this@MainActivity.adapter
            clipToPadding = false
        }
        panel.addView(list, LinearLayout.LayoutParams(-1, 0, 1f))
        root.addView(panel, FrameLayout.LayoutParams(500.dp(), -1))

        status = TextView(this).apply {
            textSize = 24f; setTextColor(Color.WHITE); visibility = View.GONE
            setPadding(20.dp(), 10.dp(), 20.dp(), 10.dp()); background = rounded(0xCC000000)
        }
        root.addView(status, FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM or Gravity.END).apply {
            setMargins(0, 0, 40.dp(), 40.dp())
        })
        tag = TextView(this).apply {
            textSize = 24f; setTextColor(Color.WHITE); visibility = View.GONE
            setPadding(20.dp(), 10.dp(), 20.dp(), 10.dp()); background = rounded(0xCC000000)
        }
        root.addView(tag, FrameLayout.LayoutParams(-2, -2, Gravity.TOP or Gravity.END).apply {
            setMargins(0, 40.dp(), 40.dp(), 0)
        })
        setContentView(root)

        val last = getSharedPreferences("s", MODE_PRIVATE).getString("last", null)
        cur = all.firstOrNull { it.url == last } ?: all.firstOrNull()
        applyGroup(true)
        cur?.let { play(it, false) }
    }

    private fun say(t: String) { status.text = t; status.visibility = View.VISIBLE }

    private fun showTag(t: String) {
        tag.text = t; tag.visibility = View.VISIBLE
        h.removeCallbacks(hideTag); h.postDelayed(hideTag, 3000)
    }

    private fun focusRow(i: Int) {
        list.scrollToPosition(i)
        list.postDelayed({ list.findViewHolderForAdapterPosition(i)?.itemView?.requestFocus() }, 200)
    }

    private fun applyGroup(toCurrent: Boolean) {
        val g = groups[gi]
        shown = if (gi == 0) all else all.filter { it.group == g }
        catLabel.text = "◀   $g   ▶      (${shown.size})"
        adapter.notifyDataSetChanged()
        focusRow(if (toCurrent) shown.indexOfFirst { it.url == cur?.url }.coerceAtLeast(0) else 0)
    }

    private fun showPanel(v: Boolean) {
        panel.visibility = if (v) View.VISIBLE else View.GONE
        if (v) focusRow(shown.indexOfFirst { it.url == cur?.url }.coerceAtLeast(0))
    }

    private fun play(c: Ch, tagIt: Boolean = true) {
        val old = shown.indexOfFirst { it.url == cur?.url }
        cur = c
        getSharedPreferences("s", MODE_PRIVATE).edit().putString("last", c.url).apply()
        exo.setMediaItem(MediaItem.fromUri(c.url)); exo.prepare(); exo.playWhenReady = true
        say("Yükleniyor…")
        if (tagIt) showTag(c.name)
        if (old >= 0) adapter.notifyItemChanged(old)
        val nw = shown.indexOfFirst { it.url == c.url }
        if (nw >= 0) adapter.notifyItemChanged(nw)
    }

    private fun zap(d: Int) {
        val l = if (shown.any { it.url == cur?.url }) shown else all
        if (l.isEmpty()) return
        val i = l.indexOfFirst { it.url == cur?.url }
        play(l[(i + d + l.size) % l.size])
    }

    override fun onKeyDown(k: Int, e: KeyEvent): Boolean {
        val open = panel.visibility == View.VISIBLE
        when (k) {
            KeyEvent.KEYCODE_BACK -> { if (open) finish() else showPanel(true); return true }
            KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT -> {
                if (open) {
                    val d = if (k == KeyEvent.KEYCODE_DPAD_RIGHT) 1 else -1
                    gi = (gi + d + groups.size) % groups.size
                    applyGroup(false)
                } else showPanel(true)
                return true
            }
            KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_CHANNEL_UP -> if (!open || k == KeyEvent.KEYCODE_CHANNEL_UP) { zap(-1); return true }
            KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_CHANNEL_DOWN -> if (!open || k == KeyEvent.KEYCODE_CHANNEL_DOWN) { zap(1); return true }
            KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_MENU ->
                if (!open) { showPanel(true); return true }
        }
        return super.onKeyDown(k, e)
    }

    override fun onStart() { super.onStart(); if (cur != null) exo.playWhenReady = true }
    override fun onStop() { super.onStop(); exo.playWhenReady = false }
    override fun onDestroy() { super.onDestroy(); exo.release() }

    private class VH(val row: LinearLayout, val img: ImageView, val letter: TextView, val title: TextView) :
        RecyclerView.ViewHolder(row)

    private inner class Adapter : RecyclerView.Adapter<VH>() {
        override fun getItemCount() = shown.size

        override fun onCreateViewHolder(p: ViewGroup, t: Int): VH {
            val row = LinearLayout(p.context).apply {
                gravity = Gravity.CENTER_VERTICAL; isFocusable = true; isClickable = true
                setPadding(12.dp(), 8.dp(), 12.dp(), 8.dp())
                layoutParams = RecyclerView.LayoutParams(-1, -2).apply { bottomMargin = 4.dp() }
                background = StateListDrawable().apply {
                    addState(intArrayOf(android.R.attr.state_focused), rounded(0xFF5B5BFF))
                    addState(intArrayOf(), rounded(0x14FFFFFF))
                }
            }
            val box = FrameLayout(p.context).apply { background = rounded(0xFFEDEFF7, 8) }
            val img = ImageView(p.context).apply { scaleType = ImageView.ScaleType.FIT_CENTER; setPadding(4.dp(), 4.dp(), 4.dp(), 4.dp()) }
            val letter = TextView(p.context).apply {
                gravity = Gravity.CENTER; textSize = 20f; typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.parseColor("#30346B"))
            }
            box.addView(letter, -1, -1); box.addView(img, -1, -1)
            row.addView(box, 64.dp(), 48.dp())
            val title = TextView(p.context).apply {
                textSize = 20f; maxLines = 1; ellipsize = TextUtils.TruncateAt.END
                setPadding(14.dp(), 0, 0, 0)
            }
            row.addView(title, -1, -2)
            return VH(row, img, letter, title)
        }

        override fun onBindViewHolder(v: VH, pos: Int) {
            val c = shown[pos]
            val playing = c.url == cur?.url
            v.title.text = c.name
            v.title.setTextColor(if (playing) Color.parseColor("#4DE3C1") else Color.WHITE)
            v.title.typeface = if (playing) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
            v.letter.text = c.name.firstOrNull { it.isLetterOrDigit() }?.uppercase() ?: "•"
            v.img.setImageDrawable(null)
            v.letter.visibility = View.VISIBLE
            if (c.logo.isNotBlank()) v.img.load(c.logo) {
                listener(onSuccess = { _, _ -> v.letter.visibility = View.GONE })
            }
            v.row.setOnClickListener {
                if (c.url != cur?.url) play(c)
                showPanel(false)
            }
        }
    }
}
