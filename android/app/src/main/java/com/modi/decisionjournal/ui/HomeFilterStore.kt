package com.modi.decisionjournal.ui

import android.content.Context

data class HomeFilters(
    val status: String = "all",
    val tag: String? = null,
    val sort: String = "created-desc",
    val createdWithin: String = "all",
)

/** Persists the Home filters for each signed-in user across restarts. */
class HomeFilterStore(context: Context, uid: String) {

    private val prefs = context.getSharedPreferences("home_filters", Context.MODE_PRIVATE)
    private val prefix = "user_${uid}_"

    fun load(): HomeFilters {
        val status = prefs.getString(prefix + KEY_STATUS, null)
        val sort = prefs.getString(prefix + KEY_SORT, null)
        val createdWithin = prefs.getString(prefix + KEY_CREATED_WITHIN, null)
        return HomeFilters(
            status = status?.takeIf { it in STATUSES } ?: "all",
            tag = prefs.getString(prefix + KEY_TAG, null),
            sort = sort?.takeIf { it in SORTS } ?: "created-desc",
            createdWithin = createdWithin?.takeIf { it in RANGES } ?: "all",
        )
    }

    fun save(filters: HomeFilters) {
        val editor = prefs.edit()
            .putString(prefix + KEY_STATUS, filters.status)
            .putString(prefix + KEY_SORT, filters.sort)
            .putString(prefix + KEY_CREATED_WITHIN, filters.createdWithin)
        val tag = filters.tag
        if (tag == null) {
            editor.remove(prefix + KEY_TAG)
        } else {
            editor.putString(prefix + KEY_TAG, tag)
        }
        editor.apply()
    }

    private companion object {
        const val KEY_STATUS = "status"
        const val KEY_TAG = "tag"
        const val KEY_SORT = "sort"
        const val KEY_CREATED_WITHIN = "created_within"

        val STATUSES = setOf("all", "open", "reviewed")
        val SORTS = setOf(
            "created-desc",
            "created-asc",
            "review-asc",
            "review-desc",
            "confidence-desc",
            "confidence-asc",
            "title-asc",
        )
        val RANGES = setOf("all", "day", "week", "month")
    }
}
