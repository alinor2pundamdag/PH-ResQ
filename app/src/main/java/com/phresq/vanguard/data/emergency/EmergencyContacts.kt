package com.phresq.vanguard.data.emergency

import android.content.Context

/** 10 Personal Emergency Contacts, persisted offline. */
object EmergencyContacts {
    private const val P = "phresq_contacts"
    private const val K = "numbers"

    fun get(context: Context): List<String> {
        val raw = context.getSharedPreferences(P, Context.MODE_PRIVATE).getString(K, "") ?: ""
        return raw.split("|").filter { it.isNotBlank() }.take(10)
    }

    fun save(context: Context, numbers: List<String>) {
        context.getSharedPreferences(P, Context.MODE_PRIVATE).edit()
            .putString(K, numbers.filter { it.isNotBlank() }.take(10).joinToString("|")).apply()
    }

    fun add(context: Context, number: String): Boolean {
        val list = get(context).toMutableList()
        if (list.size >= 10 || list.contains(number)) return false
        list.add(number); save(context, list); return true
    }

    fun remove(context: Context, number: String) { save(context, get(context).filter { it != number }) }
}
