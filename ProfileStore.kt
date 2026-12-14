package com.titan.tunnelpro

import android.content.Context
import org.json.JSONArray

object ProfileStore {
    private fun sp(c: Context) = c.getSharedPreferences("titan", Context.MODE_PRIVATE)

    fun all(c: Context): List<Profile> {
        val a = JSONArray(sp(c).getString("profiles", "[]"))
        return (0 until a.length()).map { Profile.fromJson(a.getJSONObject(it)) }
    }

    private fun saveAll(c: Context, l: List<Profile>) {
        sp(c).edit().putString("profiles", JSONArray(l.map { it.toJson() }).toString()).apply()
    }

    fun add(c: Context, p: Profile) { saveAll(c, all(c) + p); select(c, p.id) }
    fun delete(c: Context, id: String) { saveAll(c, all(c).filter { it.id != id }) }
    fun find(c: Context, id: String) = all(c).find { it.id == id }
    fun selectedId(c: Context): String = sp(c).getString("sel", "") ?: ""
    fun select(c: Context, id: String) { sp(c).edit().putString("sel", id).apply() }
}
