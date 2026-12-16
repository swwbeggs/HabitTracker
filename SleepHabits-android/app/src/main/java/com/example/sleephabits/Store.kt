package com.example.sleephabits

import android.content.Context
import android.graphics.Color
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class Skin(val bg: Int, val fg: Int, val dim: Int, val acc: Int, val lv: IntArray)

object Store {
    fun load(c: Context): JSONObject = try { JSONObject(c.getSharedPreferences("sh", 0).getString("s", "{}")!!) } catch (e: Exception) { JSONObject() }
    fun save(c: Context, j: String) { c.getSharedPreferences("sh", 0).edit().putString("s", j).apply() }
    fun today(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
    private fun p(s: String) = Color.parseColor(s)
    fun skin(n: String): Skin = when (n) {
        "dusk" -> Skin(p("#1B1F45"), p("#ECEAFF"), p("#8F93C9"), p("#9AA4FF"), intArrayOf(p("#2A2F63"), p("#3B4393"), p("#5662C9"), p("#8C9BFF"), p("#D0D6FF")))
        "moss" -> Skin(p("#E4EBD8"), p("#1F3320"), p("#6A7F66"), p("#2F7A3C"), intArrayOf(p("#CFDABF"), p("#A9C98F"), p("#6FAE60"), p("#2F7A3C"), p("#154A20")))
        else -> Skin(p("#FBE3CF"), p("#4A2A1C"), p("#9A6A52"), p("#E2673A"), intArrayOf(p("#F1CFB6"), p("#F6B98F"), p("#F09A62"), p("#E2673A"), p("#B33D17")))
    }
}
