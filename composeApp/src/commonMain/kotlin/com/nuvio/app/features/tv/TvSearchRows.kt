package com.nuvio.app.features.tv

import com.nuvio.app.features.home.MetaPreview
import com.nuvio.app.features.home.stableKey

/** One row of search results: everything of one type, or everything there is when that is not much. */
internal class TvSearchRow(val type: String?, val items: List<MetaPreview>)

/**
 * Search results for a TV: a row for movies and a row for series, rather than one for every list that
 * was searched. The row with the better match comes first, and so does the better match in it. Titles
 * that match equally well keep the order their list gave them.
 */
internal fun tvSearchRows(query: String, lists: List<List<MetaPreview>>): List<TvSearchRow> {
    val wanted = query.searchable()
    val rows = lists.flatten()
        .distinctBy(MetaPreview::stableKey)
        .groupBy { it.type.lowercase() }
        .map { (type, items) -> TvSearchRow(type, items.sortedBy { matchOf(it.name, wanted) }) }
        .sortedBy { matchOf(it.items.first().name, wanted) }
    val all = rows.flatMap { it.items }
    return if (rows.size > 1 && all.size <= FEW) listOf(TvSearchRow(null, all.sortedBy { matchOf(it.name, wanted) })) else rows
}

/** 0 the title itself, 1 it starts like this, 2 a word in it does, 3 found for another reason. */
private fun matchOf(name: String, wanted: String): Int {
    val whole = name.searchable()
    if (whole == wanted) return 0
    if (whole.startsWith(wanted)) return 1
    val words = name.split(' ', '-', ':', '/')
    return if (words.indices.any { at -> words.drop(at).joinToString("").searchable().startsWith(wanted) }) 2 else 3
}

/** The page's keyboard has no hyphen and no apostrophe, so neither counts. */
private fun String.searchable(): String = lowercase().filter { it.isLetterOrDigit() }

private const val FEW = 4
