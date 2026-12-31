package com.mioo.dao.ui.screens.feed

internal const val LOCAL_PINNED_FOLDER_KEY = "__local__"

internal fun feedPinnedFolderKey(folderId: String?): String =
    folderId?.takeIf { it.isNotBlank() } ?: LOCAL_PINNED_FOLDER_KEY

internal fun togglePinnedThreadInMap(
    current: Map<String, List<String>>,
    folderKey: String,
    threadId: String
): Pair<Map<String, List<String>>, Boolean> {
    val key = folderKey.trim()
    val tid = threadId.trim()
    if (key.isEmpty() || tid.isEmpty()) return current to false
    val existing = current[key].orEmpty()
    val nextMap = LinkedHashMap(current)
    return if (tid in existing) {
        val updated = existing.filter { it != tid }
        if (updated.isEmpty()) nextMap.remove(key) else nextMap[key] = updated
        nextMap to false
    } else {
        val updated = listOf(tid) + existing.filter { it != tid }
        nextMap[key] = updated
        nextMap to true
    }
}

internal fun removePinnedThreadFromMap(
    current: Map<String, List<String>>,
    folderKey: String,
    threadId: String
): Map<String, List<String>> {
    val key = folderKey.trim()
    val tid = threadId.trim()
    val existing = current[key] ?: return current
    if (tid !in existing) return current
    val nextMap = LinkedHashMap(current)
    val updated = existing.filter { it != tid }
    if (updated.isEmpty()) nextMap.remove(key) else nextMap[key] = updated
    return nextMap
}

internal fun removePinnedFolderFromMap(
    current: Map<String, List<String>>,
    folderKey: String
): Map<String, List<String>> {
    val key = folderKey.trim()
    if (key !in current) return current
    return LinkedHashMap(current).apply { remove(key) }
}

internal fun migratePinnedFolderInMap(
    current: Map<String, List<String>>,
    oldKey: String,
    newKey: String
): Map<String, List<String>> {
    val from = oldKey.trim()
    val to = newKey.trim()
    if (from.isEmpty() || to.isEmpty() || from == to) return current
    val oldIds = current[from] ?: return current
    val nextMap = LinkedHashMap(current)
    nextMap.remove(from)
    val merged = (oldIds + nextMap[to].orEmpty()).distinct()
    if (merged.isNotEmpty()) {
        nextMap[to] = merged
    }
    return nextMap
}

internal fun <T> applyPinnedOrder(
    items: List<T>,
    pinnedIds: List<String>,
    idOf: (T) -> String
): List<T> {
    if (pinnedIds.isEmpty() || items.size <= 1) return items
    val itemById = HashMap<String, T>(items.size)
    items.forEach { item -> itemById.putIfAbsent(idOf(item), item) }
    val pinnedSet = HashSet<String>(pinnedIds.size)
    val pinnedItems = ArrayList<T>(pinnedIds.size)
    for (id in pinnedIds) {
        if (pinnedSet.add(id)) {
            itemById[id]?.let { pinnedItems.add(it) }
        }
    }
    if (pinnedItems.isEmpty()) return items
    val result = ArrayList<T>(items.size)
    result.addAll(pinnedItems)
    for (item in items) {
        if (idOf(item) !in pinnedSet) {
            result.add(item)
        }
    }
    return result
}
