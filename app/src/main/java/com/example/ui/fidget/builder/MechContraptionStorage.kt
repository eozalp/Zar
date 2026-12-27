package com.example.ui.fidget.builder

import android.content.Context
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory

/**
 * Local JSON persistence for user-built Braun mechanical contraptions using Moshi.
 */
object MechContraptionStorage {
    private const val PREFS_NAME = "zar_mech_workbench_v1"
    private const val KEY_SAVED_LIST = "saved_contraptions_json"

    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val listType = Types.newParameterizedType(List::class.java, MechBlueprint::class.java)
    private val listAdapter = moshi.adapter<List<MechBlueprint>>(listType)

    fun encodeBlueprints(list: List<MechBlueprint>): String = listAdapter.toJson(list)

    fun decodeBlueprints(raw: String?): List<MechBlueprint> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching { listAdapter.fromJson(raw).orEmpty() }.getOrDefault(emptyList())
    }

    fun loadUserBlueprints(context: Context): List<MechBlueprint> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return decodeBlueprints(prefs.getString(KEY_SAVED_LIST, null))
    }

    fun saveUserBlueprint(context: Context, blueprint: MechBlueprint): List<MechBlueprint> {
        val current = loadUserBlueprints(context).filterNot { it.id == blueprint.id }
        val updated = listOf(blueprint.copy(isBuiltIn = false)) + current
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_SAVED_LIST, encodeBlueprints(updated)).apply()
        return updated
    }

    fun deleteUserBlueprint(context: Context, id: String): List<MechBlueprint> {
        val updated = loadUserBlueprints(context).filterNot { it.id == id }
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_SAVED_LIST, encodeBlueprints(updated)).apply()
        return updated
    }
}
