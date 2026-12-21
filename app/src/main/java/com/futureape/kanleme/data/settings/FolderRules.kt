package com.futureape.kanleme.data.settings

// MediaStore paths are relative to the storage volume. Keep the trailing separator
// so Pictures/Trip matches its children, but never Pictures/Trip2 or DCIM/Trip.
internal fun normalizeFolderRule(path: String): String {
    val cleaned = path.trim().replace('\\', '/').trim('/')
    return if (cleaned.isBlank()) "" else "$cleaned/"
}

internal fun isExcludedFolder(folderPath: String?, excludedRules: Set<String>): Boolean {
    if (excludedRules.isEmpty()) return false
    val path = normalizeFolderRule(folderPath.orEmpty())
    if (path.isEmpty()) return false
    return excludedRules.any {
        val rule = normalizeFolderRule(it)
        if (it.isNotBlank() && '/' !in it && '\\' !in it) {
            path.dropLast(1).substringAfterLast('/').equals(it.trim(), ignoreCase = true)
        } else rule.isNotEmpty() && path.startsWith(rule)
    }
}
