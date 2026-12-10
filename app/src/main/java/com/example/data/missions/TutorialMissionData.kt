package com.example.data.missions

import com.example.data.SurfaceId

object TutorialMissionData {
    fun killhouse(): MissionData = MissionData(
        id = "tutorial_killhouse",
        orderIndex = 0,
        titleKey = "tut_title",
        locationKey = "tut_loc",
        briefingKey = "tut_brief",
        debriefGoodKey = "tut_debrief_good",
        debriefBadKey = "tut_debrief_bad",
        category = MissionCategory.SEARCH_CLEAR,
        lighting = LightingMode.NIGHT,
        floors = 1,
        mapPinX = 0.50f,
        mapPinY = 0.78f,
        playerSpawnRoom = "staging_yard",
        playerSpawnFloor = 0,
        playerSpawnX = 0f,
        playerSpawnZ = 17.5f,
        ruleModule = RuleModuleType.NONE,
        parTimeSec = 240,
        baseRewardCredits = 350,
        rooms = listOf(
            RoomDef(
                id = "staging_yard",
                label = "Staging Courtyard",
                floor = 0,
                minX = -13.5f,
                minZ = 10f,
                maxX = 13.5f,
                maxZ = 22.5f,
                floorSurface = SurfaceId.WET_ASPHALT,
                wallSurface = SurfaceId.POURED_CONCRETE,
                lightColorHex = 0xFF8AA8CC.toInt(),
                lightEnergy = 0.48f,
                isOutdoor = true,
                connectedRoomIds = listOf("entry_bay")
            ),
            RoomDef(
                id = "entry_bay",
                label = "Entry Bay",
                floor = 0,
                minX = -8f,
                minZ = 2f,
                maxX = 8f,
                maxZ = 10f,
                floorSurface = SurfaceId.POURED_CONCRETE,
                wallSurface = SurfaceId.PAINTED_DRYWALL,
                connectedRoomIds = listOf("staging_yard", "optics_bay"),
                defaultLightOn = true
            ),
            RoomDef(
                id = "optics_bay",
                label = "Low Light Range",
                floor = 0,
                minX = -8f,
                minZ = -6f,
                maxX = 8f,
                maxZ = 2f,
                floorSurface = SurfaceId.POURED_CONCRETE,
                wallSurface = SurfaceId.PAINTED_STEEL,
                connectedRoomIds = listOf("entry_bay", "breach_corridor"),
                defaultLightOn = false
            ),
            RoomDef(
                id = "breach_corridor",
                label = "Breach Corridor",
                floor = 0,
                minX = -8f,
                minZ = -14f,
                maxX = 8f,
                maxZ = -6f,
                floorSurface = SurfaceId.POURED_CONCRETE,
                wallSurface = SurfaceId.PAINTED_DRYWALL,
                connectedRoomIds = listOf("optics_bay", "compliance_range"),
                defaultLightOn = false
            ),
            RoomDef(
                id = "compliance_range",
                label = "Compliance Range",
                floor = 0,
                minX = -8f,
                minZ = -22f,
                maxX = 8f,
                maxZ = -14f,
                floorSurface = SurfaceId.CARPET,
                wallSurface = SurfaceId.PAINTED_DRYWALL,
                connectedRoomIds = listOf("breach_corridor"),
                defaultLightOn = true
            )
        ),
        doors = listOf(
            DoorDef("d_kh_entry", "staging_yard", "entry_bay", 0, 0f, 10f, 0f, SurfaceId.PAINTED_STEEL),
            DoorDef("d_kh_optics", "entry_bay", "optics_bay", 0, 0f, 2f, 0f, SurfaceId.WOOD_DOOR),
            DoorDef("d_kh_breach", "optics_bay", "breach_corridor", 0, 0f, -6f, 0f, SurfaceId.WOOD_DOOR, locked = true, hasTripwireTrap = true),
            DoorDef("d_kh_comp", "breach_corridor", "compliance_range", 0, 0f, -14f, 0f, SurfaceId.WOOD_DOOR)
        ),
        stairs = emptyList(),
        props = listOf(
            PropPlacement("police_cruiser", "staging_yard", 0, -7.8f, 17.5f, 16f, SurfaceId.CAR_BODY),
            PropPlacement("swat_bearcat", "staging_yard", 0, 7.6f, 15.2f, -24f, SurfaceId.PAINTED_STEEL),
            PropPlacement("container", "staging_yard", 0, -11.4f, 12.8f, 0f, SurfaceId.RUSTED_METAL),
            PropPlacement("hesco_bastion", "staging_yard", 0, 11.4f, 12.2f, 0f, SurfaceId.CRACKED_STUCCO),
            PropPlacement("hesco_bastion", "staging_yard", 0, 11.4f, 19.6f, 0f, SurfaceId.CRACKED_STUCCO),
            PropPlacement("sandbag_wall", "staging_yard", 0, -4.4f, 12.2f, 0f, SurfaceId.CORDURA),
            PropPlacement("sandbag_wall", "staging_yard", 0, 4.4f, 12.2f, 0f, SurfaceId.CORDURA),
            PropPlacement("range_barricade", "staging_yard", 0, -4.8f, 14.4f, 12f, SurfaceId.OAK_VENEER),
            PropPlacement("range_barricade", "staging_yard", 0, 4.6f, 19.8f, -14f, SurfaceId.OAK_VENEER),
            PropPlacement("streetlamp", "staging_yard", 0, -12.2f, 20.8f, 0f, SurfaceId.BRUSHED_STEEL),
            PropPlacement("streetlamp", "staging_yard", 0, 12.2f, 20.8f, 0f, SurfaceId.BRUSHED_STEEL),
            PropPlacement("floodlight_tripod", "staging_yard", 0, -5.6f, 11.2f, 28f, SurfaceId.BRUSHED_STEEL),
            PropPlacement("floodlight_tripod", "staging_yard", 0, 5.6f, 11.2f, -28f, SurfaceId.BRUSHED_STEEL),
            PropPlacement("barrier", "staging_yard", 0, -2.8f, 21.4f, 0f, SurfaceId.POURED_CONCRETE),
            PropPlacement("barrier", "staging_yard", 0, 2.8f, 21.4f, 0f, SurfaceId.POURED_CONCRETE),
            PropPlacement("crates", "entry_bay", 0, -4.5f, 6.2f, 0f, SurfaceId.PAINTED_STEEL),
            PropPlacement("crates", "entry_bay", 0, 4.5f, 6.2f, 15f, SurfaceId.PAINTED_STEEL),
            PropPlacement("light_switch_box", "optics_bay", 0, 2.2f, 1.55f, 0f),
            PropPlacement("racks", "optics_bay", 0, -5.2f, -2.0f, 0f, SurfaceId.PAINTED_STEEL),
            PropPlacement("crates", "optics_bay", 0, 5.2f, -2.4f, 0f, SurfaceId.PAINTED_STEEL),
            PropPlacement("light_switch_box", "breach_corridor", 0, 2.2f, -6.45f, 0f),
            PropPlacement("barrier", "breach_corridor", 0, -3.5f, -10.5f, 0f, SurfaceId.POURED_CONCRETE),
            PropPlacement("crates", "compliance_range", 0, -5.4f, -18.0f, 0f, SurfaceId.PAINTED_STEEL),
            PropPlacement("desk", "compliance_range", 0, 4.8f, -19.2f, 0f, SurfaceId.OAK_VENEER)
        ),
        actors = listOf(
            ActorSpawnDef("kh_s1", "Kieran Moss", "SUSPECT", "compliance_range", 0, -2.5f, -17.5f, 0f, "vantor_p9", armored = false),
            ActorSpawnDef("kh_s2", "Tomas Vega", "SUSPECT", "compliance_range", 0, 3.2f, -19.2f, 0f, "vantor_p9", armored = false),
            ActorSpawnDef("kh_civ", "Civilian Roleplayer", "HOSTAGE", "compliance_range", 0, 0f, -20.5f, 0f)
        ),
        evidence = listOf(
            EvidenceSpawnDef("kh_ev1", "Training Case File", "compliance_range", 0, 4.8f, -19.2f)
        ),
        objectives = listOf(
            ObjectiveDef("obj_kh_clear", "tut_obj_drills", "CLEAR_SUSPECTS", 2),
            ObjectiveDef("obj_kh_ev", "tut_obj_evidence", "EVIDENCE", 1),
            ObjectiveDef("obj_kh_civ", "tut_obj_hostage", "RESCUE_HOSTAGES", 1)
        )
    )
}
