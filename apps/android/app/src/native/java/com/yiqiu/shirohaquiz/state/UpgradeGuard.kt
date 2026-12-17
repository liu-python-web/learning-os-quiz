package com.yiqiu.shirohaquiz.state

import android.content.Context
import android.content.SharedPreferences
import com.yiqiu.shirohaquiz.BuildConfig
import com.yiqiu.shirohaquiz.knowledge.KnowledgeNotebook
import org.json.JSONArray
import org.json.JSONObject

/** Only the repository preferences are mutated by version upgrades. Images stay in place.
 * A pending journal is committed before the first mutation, then cleared last. */
internal object UpgradeGuard {
    private const val STORE = "shiroha_quiz_native"
    private const val SCHEMA = 1
    private const val JOURNAL = "quiz_upgrade_journal"
    private const val SLOT = "quiz_upgrade_snapshot_"
    private fun Context.p(name: String) = getSharedPreferences(name, Context.MODE_PRIVATE)

    private fun copy(source: SharedPreferences, target: SharedPreferences) {
        val values = source.all
        val edit = target.edit().clear()
        values.forEach { (key, value) ->
            when (value) {
                is Boolean -> edit.putBoolean(key, value)
                is String -> edit.putString(key, value)
                is Int -> edit.putInt(key, value)
                is Long -> edit.putLong(key, value)
                is Float -> edit.putFloat(key, value)
                is Set<*> -> edit.putStringSet(key, value.map { it as String }.toSet())
                else -> error("Unsupported local preference")
            }
        }
        check(edit.commit() && target.all == values)
    }

    @Synchronized
    fun clear(context: Context) {
        check(context.p(JOURNAL).edit().clear().commit())
        for (i in 0..1) check(context.p(SLOT + i).edit().clear().commit())
    }

    @Synchronized
    fun run(context: Context, version: Int = BuildConfig.VERSION_CODE, load: () -> Unit) {
        val prefs = context.p(STORE)
        val journal = context.p(JOURNAL)
        val schema = journal.getInt("schema", 0)
        val previous = journal.getInt("build", 0)
        check(schema in 0..SCHEMA && previous <= version)
        fun undo() {
            val slot = journal.getInt("pending", -1)
            if (slot == -1) return
            check(slot in 0..1)
            val backup = context.p(SLOT + slot)
            check(backup.all.size == journal.getInt("entries", -1))
            copy(backup, prefs)
            check(journal.edit().remove("pending").commit())
        }
        undo()
        if (previous == version && schema == SCHEMA) return load()
        val slot = 1 - journal.getInt("last", 0)
        val backup = context.p(SLOT + slot)
        copy(prefs, backup)
        check(journal.edit().putInt("pending", slot).putInt("entries", backup.all.size).commit())
        try {
            // v0 is the original unversioned JSON store. Validate before ID repair in load().
            listOf("banks", "wrong_book", "favorite_questions", "slashed_questions", "study_records").forEach { key ->
                prefs.getString(key, null)?.takeIf { it.isNotBlank() }?.let {
                    val rows = JSONArray(it)
                    for (i in 0 until rows.length()) rows.getJSONObject(i)
                }
            }
            prefs.getString("practice_bank_checkpoints_v1", null)?.takeIf { it.isNotBlank() }?.let { JSONObject(it) }
            KnowledgeNotebook(context).read()
            load()
            // Flush preceding apply() calls before publishing the new schema.
            check(prefs.edit().putInt("local_schema_version", SCHEMA).commit())
            check(journal.edit().putInt("schema", SCHEMA).putInt("build", version)
                .putInt("last", slot).remove("pending").commit())
        } catch (failure: Throwable) {
            // A failed commit may already be visible in memory. Restore from the known slot.
            copy(backup, prefs)
            check(journal.edit().putInt("schema", schema).putInt("build", previous)
                .putInt("last", 1 - slot).remove("pending").commit())
            throw failure
        }
    }
}
