package com.example.sleephabits

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.view.View
import android.widget.RemoteViews
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar

object Widgets {
    fun refresh(c: Context) {
        val m = AppWidgetManager.getInstance(c)
        for (cls in listOf(CheckWidget::class.java, SleepWidget::class.java, RingWidget::class.java)) {
            val ids = m.getAppWidgetIds(ComponentName(c, cls))
            if (ids.isNotEmpty()) c.sendBroadcast(Intent(c, cls).setAction(AppWidgetManager.ACTION_APPWIDGET_UPDATE).putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids))
        }
    }
    fun card(color: Int): Bitmap {
        val b = Bitmap.createBitmap(420, 420, Bitmap.Config.ARGB_8888)
        val p = Paint(Paint.ANTI_ALIAS_FLAG); p.color = color
        Canvas(b).drawRoundRect(RectF(0f, 0f, 420f, 420f), 64f, 64f, p)
        return b
    }
    fun isDone(j: JSONObject, id: Long, day: String): Boolean {
        val a = j.optJSONObject("done")?.optJSONArray(day) ?: return false
        for (i in 0 until a.length()) if (a.optLong(i) == id) return true
        return false
    }
    fun openApp(c: Context): PendingIntent = PendingIntent.getActivity(c, 9, Intent(c, MainActivity::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    fun text(cv: Canvas, s: String, x: Float, y: Float, size: Float, color: Int, bold: Boolean, center: Boolean = false) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG); p.color = color; p.textSize = size
        p.typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        if (center) p.textAlign = Paint.Align.CENTER
        cv.drawText(s, x, y, p)
    }
    fun imageViews(c: Context, bmp: Bitmap): RemoteViews {
        val rv = RemoteViews(c.packageName, R.layout.widget_image)
        rv.setImageViewBitmap(R.id.img, bmp); rv.setOnClickPendingIntent(R.id.img, openApp(c))
        return rv
    }
}

class CheckWidget : AppWidgetProvider() {
    override fun onUpdate(c: Context, m: AppWidgetManager, ids: IntArray) { val v = build(c); for (id in ids) m.updateAppWidget(id, v) }

    override fun onReceive(c: Context, i: Intent) {
        val j = Store.load(c)
        if (i.action == "sh.TOGGLE") {
            val id = i.getLongExtra("id", 0L); val day = Store.today()
            val done = j.optJSONObject("done") ?: JSONObject().also { j.put("done", it) }
            val old = done.optJSONArray(day) ?: JSONArray()
            val n = JSONArray(); var had = false
            for (k in 0 until old.length()) { if (old.optLong(k) == id) had = true else n.put(old.get(k)) }
            if (!had) n.put(id)
            done.put(day, n); Store.save(c, j.toString()); Widgets.refresh(c)
        } else if (i.action == "sh.WHEN") {
            j.put("when", i.getStringExtra("w")); Store.save(c, j.toString()); Widgets.refresh(c)
        } else super.onReceive(c, i)
    }

    private fun pi(c: Context, code: Int, i: Intent) = PendingIntent.getBroadcast(c, code, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

    private fun build(c: Context): RemoteViews {
        val j = Store.load(c); val sk = Store.skin(j.optString("skin", "dawn"))
        val w = j.optString("when", "day"); val day = Store.today()
        val rv = RemoteViews(c.packageName, R.layout.widget_check)
        rv.setImageViewBitmap(R.id.bg, Widgets.card(sk.bg))
        rv.setTextViewText(R.id.title, if (w == "day") "Morning" else "Evening"); rv.setTextColor(R.id.title, sk.fg)
        rv.setTextColor(R.id.day, if (w == "day") sk.acc else sk.dim); rv.setTextColor(R.id.night, if (w == "night") sk.acc else sk.dim)
        rv.setOnClickPendingIntent(R.id.day, pi(c, 4, Intent(c, CheckWidget::class.java).setAction("sh.WHEN").putExtra("w", "day")))
        rv.setOnClickPendingIntent(R.id.night, pi(c, 5, Intent(c, CheckWidget::class.java).setAction("sh.WHEN").putExtra("w", "night")))
        rv.setOnClickPendingIntent(R.id.title, Widgets.openApp(c))
        val list = ArrayList<JSONObject>()
        val hs = j.optJSONArray("habits")
        if (hs != null) for (k in 0 until hs.length()) { val h = hs.getJSONObject(k); if (h.optString("when") == w) list.add(h) }
        val rows = intArrayOf(R.id.r1, R.id.r2, R.id.r3)
        for (k in 0..2) {
            val r = rows[k]
            if (k < list.size) {
                val h = list[k]; val id = h.optLong("id"); val d = Widgets.isDone(j, id, day)
                rv.setViewVisibility(r, View.VISIBLE)
                rv.setTextViewText(r, (if (d) "✓  " else "○  ") + h.optString("name"))
                rv.setTextColor(r, if (d) sk.dim else sk.fg)
                rv.setOnClickPendingIntent(r, pi(c, k + 1, Intent(c, CheckWidget::class.java).setAction("sh.TOGGLE").putExtra("id", id)))
            } else if (k == 0) {
                rv.setViewVisibility(r, View.VISIBLE); rv.setTextViewText(r, "Open the app to add habits"); rv.setTextColor(r, sk.dim)
                rv.setOnClickPendingIntent(r, Widgets.openApp(c))
            } else rv.setViewVisibility(r, View.INVISIBLE)
        }
        return rv
    }
}

class SleepWidget : AppWidgetProvider() {
    override fun onUpdate(c: Context, m: AppWidgetManager, ids: IntArray) { val v = build(c); for (id in ids) m.updateAppWidget(id, v) }

    private fun build(c: Context): RemoteViews {
        val j = Store.load(c); val sk = Store.skin(j.optString("skin", "dawn")); val thr = j.optDouble("thr", 7.0)
        val sleep = j.optJSONObject("sleep")
        val bmp = Widgets.card(sk.bg); val cv = Canvas(bmp)
        Widgets.text(cv, "Sleep", 30f, 66f, 36f, sk.fg, true)
        val today = Calendar.getInstance()
        val start = Calendar.getInstance(); start.add(Calendar.DAY_OF_YEAR, -(13 * 7 + (today.get(Calendar.DAY_OF_WEEK) - 1)))
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        for (col in 0..13) for (row in 0..6) {
            val d = start.clone() as Calendar; d.add(Calendar.DAY_OF_YEAR, col * 7 + row)
            if (d.after(today)) continue
            val key = String.format("%04d-%02d-%02d", d.get(Calendar.YEAR), d.get(Calendar.MONTH) + 1, d.get(Calendar.DAY_OF_MONTH))
            val h = sleep?.optDouble(key, -1.0) ?: -1.0
            val l = if (h < 0) 0 else if (h < thr - 1) 1 else if (h < thr) 2 else if (h < thr + 1) 3 else 4
            paint.color = sk.lv[l]
            val x = 30f + col * 26f; val y = 110f + row * 26f
            cv.drawRoundRect(RectF(x, y, x + 23f, y + 23f), 5f, 5f, paint)
        }
        Widgets.text(cv, "last 14 weeks", 30f, 385f, 28f, sk.dim, false)
        return Widgets.imageViews(c, bmp)
    }
}

class RingWidget : AppWidgetProvider() {
    override fun onUpdate(c: Context, m: AppWidgetManager, ids: IntArray) { val v = build(c); for (id in ids) m.updateAppWidget(id, v) }

    private fun build(c: Context): RemoteViews {
        val j = Store.load(c); val sk = Store.skin(j.optString("skin", "dawn")); val day = Store.today()
        val hs = j.optJSONArray("habits"); val total = hs?.length() ?: 0; var n = 0
        if (hs != null) for (k in 0 until hs.length()) if (Widgets.isDone(j, hs.getJSONObject(k).optLong("id"), day)) n++
        val pct = if (total == 0) 0 else n * 100 / total
        val bmp = Widgets.card(sk.bg); val cv = Canvas(bmp)
        Widgets.text(cv, "Today", 30f, 66f, 36f, sk.fg, true)
        val p = Paint(Paint.ANTI_ALIAS_FLAG); p.style = Paint.Style.STROKE; p.strokeWidth = 28f; p.strokeCap = Paint.Cap.ROUND
        val oval = RectF(120f, 120f, 300f, 300f)
        p.color = sk.lv[0]; cv.drawArc(oval, 0f, 360f, false, p)
        p.color = sk.acc; cv.drawArc(oval, -90f, 360f * pct / 100f, false, p)
        Widgets.text(cv, "$pct%", 210f, 230f, 56f, sk.fg, true, true)
        Widgets.text(cv, "$n of $total habits", 210f, 372f, 28f, sk.dim, false, true)
        return Widgets.imageViews(c, bmp)
    }
}
