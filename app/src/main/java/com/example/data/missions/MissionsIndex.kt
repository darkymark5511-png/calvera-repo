package com.example.data.missions

object MissionsIndex {
    val all: List<MissionData> = listOf(
        MissionsDataPart1.m01(),
        MissionsDataPart1.m02(),
        MissionsDataPart1.m03(),
        MissionsDataPart1.m04(),
        MissionsDataPart1.m05(),
        MissionsDataPart2.m06(),
        MissionsDataPart2.m07(),
        MissionsDataPart2.m08(),
        MissionsDataPart2.m09(),
        MissionsDataPart2.m10()
    )

    val tutorial: MissionData by lazy { TutorialMissionData.killhouse() }

    fun find(id: String): MissionData? =
        if (id == tutorial.id) tutorial else all.firstOrNull { it.id == id }

    fun nextMissionId(currentId: String): String? {
        val idx = all.indexOfFirst { it.id == currentId }
        return if (idx in 0 until all.lastIndex) all[idx + 1].id else null
    }
}
