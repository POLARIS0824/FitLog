package com.example.fitlog.core.model

data class MergedSetGroups(
    val groups: List<SetGroup>,
    val trackedIndex: Int,
)

fun List<SetGroup>.mergeIdenticalLoadAndReps(
    trackedIndex: Int? = null,
): MergedSetGroups {
    if (size <= 1) {
        return MergedSetGroups(
            groups = this,
            trackedIndex = (trackedIndex ?: 0).coerceIn(0, lastIndex.coerceAtLeast(0)),
        )
    }

    val merged = mutableListOf<SetGroup>()
    var mappedTrackedIndex = 0

    forEachIndexed { index, group ->
        val existingIdx = if (group.reps is RepsSpec.Uniform) {
            merged.indexOfFirst { it.load == group.load && it.reps == group.reps }
        } else {
            -1
        }
        val targetIdx = if (existingIdx >= 0) {
            val existing = merged[existingIdx]
            merged[existingIdx] = existing.copy(sets = (existing.sets + group.sets).coerceAtMost(99))
            existingIdx
        } else {
            merged.add(group)
            merged.lastIndex
        }
        if (index == trackedIndex) {
            mappedTrackedIndex = targetIdx
        }
    }

    val safeTrackedIndex = if (trackedIndex != null) {
        mappedTrackedIndex.coerceIn(0, merged.lastIndex)
    } else {
        merged.lastIndex.coerceAtLeast(0)
    }
    return MergedSetGroups(groups = merged, trackedIndex = safeTrackedIndex)
}
