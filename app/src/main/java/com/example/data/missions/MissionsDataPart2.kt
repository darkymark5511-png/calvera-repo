package com.example.data.missions

import com.example.data.SurfaceId

object MissionsDataPart2 {
    fun m06(): MissionData = MissionData(
        id = "m06",
        orderIndex = 6,
        titleKey = "m06_title",
        locationKey = "m06_loc",
        briefingKey = "m06_brief",
        debriefGoodKey = "m06_debrief_good",
        debriefBadKey = "m06_debrief_bad",
        category = MissionCategory.BOMB_DISPOSAL,
        lighting = LightingMode.DUSK,
        floors = 1,
        mapPinX = 0.18f,
        mapPinY = 0.72f,
        playerSpawnRoom = "pier_apron",
        playerSpawnFloor = 0,
        playerSpawnX = 0f,
        playerSpawnZ = 14f,
        ruleModule = RuleModuleType.BOMB_TIMER,
        parTimeSec = 360,
        baseRewardCredits = 1900,
        rooms = listOf(
            RoomDef("pier_apron", "Pier 9 Entry", 0, -12f, 9f, 12f, 17f, SurfaceId.WET_ASPHALT, SurfaceId.RUSTED_METAL, 0xFFB8A28E.toInt(), 0.50f, isOutdoor = true, connectedRoomIds = listOf("sorting_hall")),
            RoomDef("sorting_hall", "Ice Sorting Hall", 0, -12f, 0f, 12f, 9f, SurfaceId.POURED_CONCRETE, SurfaceId.PAINTED_STEEL, 0xFFB8D4FF.toInt(), 0.62f, connectedRoomIds = listOf("pier_apron", "freezer_a", "freezer_b")),
            RoomDef("freezer_a", "Cold Storage A", 0, -12f, -10f, 0f, 0f, SurfaceId.BRUSHED_STEEL, SurfaceId.PAINTED_STEEL, 0xFF9AC5F4.toInt(), 0.55f, connectedRoomIds = listOf("sorting_hall")),
            RoomDef("freezer_b", "Cold Storage B", 0, 0f, -10f, 12f, 0f, SurfaceId.BRUSHED_STEEL, SurfaceId.PAINTED_STEEL, 0xFF9AC5F4.toInt(), 0.55f, connectedRoomIds = listOf("sorting_hall"))
        ),
        doors = listOf(
            DoorDef("d_pier_sort", "pier_apron", "sorting_hall", 0, 0f, 9f, 0f, SurfaceId.PAINTED_STEEL),
            DoorDef("d_sort_fa", "sorting_hall", "freezer_a", 0, -6f, 0f, 0f, SurfaceId.BRUSHED_STEEL),
            DoorDef("d_sort_fb", "sorting_hall", "freezer_b", 0, 6f, 0f, 0f, SurfaceId.BRUSHED_STEEL, locked = true)
        ),
        stairs = emptyList(),
        props = listOf(
            PropPlacement("pallets", "sorting_hall", 0, 4f, 4f, 0f),
            PropPlacement("barrels", "freezer_a", 0, -6f, -5f, 0f, SurfaceId.PAINTED_STEEL),
            PropPlacement("pallets", "freezer_b", 0, 6f, -6f, 0f),
            PropPlacement("crates", "freezer_b", 0, 9f, -4f, 0f)
        ),
        actors = listOf(
            ActorSpawnDef("s1", "Hector Duarte", "SUSPECT", "freezer_b", 0, 5f, -4f, 0f, "halvard_hx556", armored = true, isBomber = true),
            ActorSpawnDef("s2", "Unknown male", "SUSPECT", "sorting_hall", 0, -4f, 3f, 0f, "sallow_sp308"),
            ActorSpawnDef("s3", "Unknown male", "SUSPECT", "freezer_a", 0, -5f, -4f, 0f, "brennan_bv12"),
            ActorSpawnDef("h1", "Rafael Soto", "HOSTAGE", "freezer_a", 0, -9f, -7f, 0f)
        ),
        evidence = listOf(
            EvidenceSpawnDef("ev1", "Trigger Schematic", "freezer_b", 0, 7f, -7f)
        ),
        objectives = listOf(
            ObjectiveDef("obj_bomb", "m06_obj_bomb", "BOMB", 1),
            ObjectiveDef("obj_duarte", "m06_obj_duarte", "CLEAR_SUSPECTS", 3)
        )
    )

    fun m07(): MissionData = MissionData(
        id = "m07",
        orderIndex = 7,
        titleKey = "m07_title",
        locationKey = "m07_loc",
        briefingKey = "m07_brief",
        debriefGoodKey = "m07_debrief_good",
        debriefBadKey = "m07_debrief_bad",
        category = MissionCategory.CROWD_CLEAR,
        lighting = LightingMode.NIGHT,
        floors = 2,
        mapPinX = 0.72f,
        mapPinY = 0.60f,
        playerSpawnRoom = "club_foyer",
        playerSpawnFloor = 0,
        playerSpawnX = 0f,
        playerSpawnZ = 12f,
        ruleModule = RuleModuleType.CROWD_PANIC,
        parTimeSec = 280,
        baseRewardCredits = 2200,
        rooms = listOf(
            RoomDef("club_foyer", "Club Entrance", 0, -8f, 8f, 8f, 14f, SurfaceId.GLOSSY_LACQUER, SurfaceId.PAINTED_DRYWALL, 0xFFD99B26.toInt(), 0.45f, connectedRoomIds = listOf("dance_floor")),
            RoomDef("dance_floor", "Main Dance Floor & Booths", 0, -12f, -10f, 12f, 8f, SurfaceId.GLOSSY_LACQUER, SurfaceId.QUILTED_LEATHER, 0xFF9C7AA8.toInt(), 0.36f, connectedRoomIds = listOf("club_foyer", "dj_stage", "vip_landing")),
            RoomDef("dj_stage", "DJ Booth", 0, -4f, -10f, 4f, -5f, SurfaceId.BRUSHED_STEEL, SurfaceId.GLOSSY_LACQUER, 0xFF6BA6D9.toInt(), 0.50f, connectedRoomIds = listOf("dance_floor")),
            RoomDef("vip_landing", "VIP Stair Landing", 1, -12f, 4f, -5f, 8f, SurfaceId.CARPET, SurfaceId.QUILTED_LEATHER, 0xFFD99B26.toInt(), 0.44f, connectedRoomIds = listOf("dance_floor", "vip_lounge")),
            RoomDef("vip_lounge", "Upper VIP Lounge", 1, -12f, -10f, 12f, 4f, SurfaceId.CARPET, SurfaceId.QUILTED_LEATHER, 0xFFD99B26.toInt(), 0.42f, connectedRoomIds = listOf("vip_landing"))
        ),
        doors = listOf(
            DoorDef("d_foyer", "club_foyer", "dance_floor", 0, 0f, 8f, 0f),
            DoorDef("d_vip", "vip_landing", "vip_lounge", 1, -8f, 4f, 0f)
        ),
        stairs = listOf(StairDef("s_club", 0, 1, -9f, 5f)),
        props = listOf(
            PropPlacement("dj_booth", "dj_stage", 0, 0f, -7f, 0f, SurfaceId.GLOSSY_LACQUER),
            PropPlacement("bar_counter", "dance_floor", 0, -9f, 0f, 90f, SurfaceId.OAK_VENEER),
            PropPlacement("bar_stool", "dance_floor", 0, -7f, 0f, 0f),
            PropPlacement("sofa", "dance_floor", 0, 8f, -2f, 90f, SurfaceId.QUILTED_LEATHER),
            PropPlacement("sofa", "vip_lounge", 1, 6f, -4f, 0f, SurfaceId.QUILTED_LEATHER),
            PropPlacement("speakers", "dj_stage", 0, -3f, -6f, 0f)
        ),
        actors = buildList {
            add(ActorSpawnDef("s1", "Jorge Salinas", "SUSPECT", "vip_lounge", 1, 5f, -3f, 0f, "corvane_pm40", armored = true))
            add(ActorSpawnDef("s2", "Trent Mayfield", "SUSPECT", "dj_stage", 0, 0f, -6f, 0f, "ridgemont_rc16"))
            add(ActorSpawnDef("s3", "Mia Kessler", "SUSPECT", "dance_floor", 0, 7f, 1f, 180f, "halvard_h40"))
            add(ActorSpawnDef("s4", "Unknown male", "SUSPECT", "vip_lounge", 1, -4f, -5f, 0f, "vantor_ks9"))
            for (i in 1..14) {
                val room = if (i <= 10) "dance_floor" else "vip_lounge"
                val fl = if (i <= 10) 0 else 1
                val px = -8f + ((i * 3) % 16)
                val pz = -3f + ((i * 2) % 8)
                add(ActorSpawnDef("c$i", "Civilian (patron)", "CIVILIAN", room, fl, px, pz, (i * 35f) % 360f))
            }
        },
        evidence = listOf(
            EvidenceSpawnDef("ev1", "VIP Ledger", "vip_lounge", 1, 7f, -5f)
        ),
        objectives = listOf(
            ObjectiveDef("obj_clear", "m07_obj_clear", "CLEAR_SUSPECTS", 4),
            ObjectiveDef("obj_crowd", "m07_obj_crowd", "EVACUATE", 14)
        )
    )

    fun m08(): MissionData = MissionData(
        id = "m08",
        orderIndex = 8,
        titleKey = "m08_title",
        locationKey = "m08_loc",
        briefingKey = "m08_brief",
        debriefGoodKey = "m08_debrief_good",
        debriefBadKey = "m08_debrief_bad",
        category = MissionCategory.WITNESS_EXTRACT,
        lighting = LightingMode.NIGHT,
        floors = 2,
        mapPinX = 0.80f,
        mapPinY = 0.24f,
        playerSpawnRoom = "front_gate",
        playerSpawnFloor = 0,
        playerSpawnX = 0f,
        playerSpawnZ = 15f,
        ruleModule = RuleModuleType.WITNESS_TRUST,
        parTimeSec = 310,
        baseRewardCredits = 2500,
        rooms = listOf(
            RoomDef("front_gate", "Villa Front Gate", 0, -12f, 9f, 12f, 18f, SurfaceId.WET_ASPHALT, SurfaceId.CRACKED_STUCCO, 0xFF9BB4D4.toInt(), 0.40f, isOutdoor = true, connectedRoomIds = listOf("villa_hall", "pool_house")),
            RoomDef("villa_hall", "Main Villa Hall", 0, -12f, -6f, 4f, 9f, SurfaceId.PARQUET, SurfaceId.PAINTED_DRYWALL, connectedRoomIds = listOf("front_gate", "wine_cellar")),
            RoomDef("pool_house", "Pool House", 0, 4f, -4f, 12f, 9f, SurfaceId.CERAMIC_TILE, SurfaceId.CRACKED_STUCCO, isOutdoor = true, connectedRoomIds = listOf("front_gate")),
            RoomDef("wine_cellar", "Wine Cellar", 1, -12f, -6f, 2f, 4f, SurfaceId.BRICK, SurfaceId.BRICK, 0xFFFFD9A8.toInt(), 0.35f, connectedRoomIds = listOf("villa_hall"))
        ),
        doors = listOf(
            DoorDef("d_gate", "front_gate", "villa_hall", 0, -4f, 9f, 0f, SurfaceId.OAK_VENEER),
            DoorDef("d_pool", "front_gate", "pool_house", 0, 8f, 9f, 0f, SurfaceId.SAFETY_GLASS),
            DoorDef("d_cellar", "villa_hall", "wine_cellar", 1, -5f, 4f, 0f, SurfaceId.WOOD_DOOR, locked = true)
        ),
        stairs = listOf(StairDef("s_villa", 0, 1, -9f, 2f)),
        props = listOf(
            PropPlacement("pool_furniture", "pool_house", 0, 8f, 2f, 0f),
            PropPlacement("sofa", "villa_hall", 0, -4f, 1f, 0f),
            PropPlacement("racks", "wine_cellar", 1, -6f, -2f, 0f, SurfaceId.OAK_VENEER),
            PropPlacement("bottles", "wine_cellar", 1, -4f, -2f, 0f)
        ),
        actors = listOf(
            ActorSpawnDef("s1", "Unknown male", "SUSPECT", "villa_hall", 0, -3f, -2f, 0f, "quarrel_q338", armored = true),
            ActorSpawnDef("s2", "Unknown male", "SUSPECT", "pool_house", 0, 8f, 0f, 180f, "halvard_hx556"),
            ActorSpawnDef("s3", "Unknown male", "SUSPECT", "wine_cellar", 1, -4f, 0f, 0f, "corvane_pm40"),
            ActorSpawnDef("w1", "Clara Benton", "WITNESS", "wine_cellar", 1, -8f, -3f, 0f)
        ),
        evidence = listOf(
            EvidenceSpawnDef("ev1", "Financial Ledger", "villa_hall", 0, -8f, -3f)
        ),
        objectives = listOf(
            ObjectiveDef("obj_wit", "m08_obj_witness", "WITNESS", 1),
            ObjectiveDef("obj_clear", "m08_obj_clear", "CLEAR_SUSPECTS", 3)
        )
    )

    fun m09(): MissionData = MissionData(
        id = "m09",
        orderIndex = 9,
        titleKey = "m09_title",
        locationKey = "m09_loc",
        briefingKey = "m09_brief",
        debriefGoodKey = "m09_debrief_good",
        debriefBadKey = "m09_debrief_bad",
        category = MissionCategory.MULTI_DECK,
        lighting = LightingMode.NIGHT,
        floors = 4,
        mapPinX = 0.14f,
        mapPinY = 0.50f,
        playerSpawnRoom = "gangway",
        playerSpawnFloor = 1,
        playerSpawnX = 0f,
        playerSpawnZ = 14f,
        ruleModule = RuleModuleType.CROWD_PANIC,
        parTimeSec = 380,
        baseRewardCredits = 3000,
        rooms = listOf(
            RoomDef("engine_room", "Deck 0 - Engine Room", 0, -10f, -8f, 10f, 8f, SurfaceId.BRUSHED_STEEL, SurfaceId.PAINTED_STEEL, 0xFFD99B26.toInt(), 0.45f, connectedRoomIds = listOf("deck1_landing")),
            RoomDef("gangway", "Deck 1 - Marina Gangway", 1, -10f, 8f, 10f, 16f, SurfaceId.PAINTED_STEEL, SurfaceId.PAINTED_STEEL, 0xFF9BB4D4.toInt(), 0.48f, isOutdoor = true, connectedRoomIds = listOf("deck1_landing")),
            RoomDef("deck1_landing", "Deck 1 - Companionway", 1, -10f, 0f, 10f, 8f, SurfaceId.PAINTED_STEEL, SurfaceId.PAINTED_STEEL, 0xFF9BB4D4.toInt(), 0.48f, connectedRoomIds = listOf("gangway", "engine_room", "ballroom")),
            RoomDef("ballroom", "Deck 2 - Main Ballroom", 2, -12f, -10f, 12f, 10f, SurfaceId.PARQUET, SurfaceId.OAK_VENEER, connectedRoomIds = listOf("deck1_landing", "bridge_deck")),
            RoomDef("bridge_deck", "Deck 3 - Navigation Bridge", 3, -8f, -8f, 8f, 4f, SurfaceId.CARPET, SurfaceId.PAINTED_STEEL, connectedRoomIds = listOf("ballroom"))
        ),
        doors = listOf(
            DoorDef("d_wt_eng", "gangway", "deck1_landing", 1, 0f, 8f, 0f, surface = SurfaceId.BRUSHED_STEEL),
            DoorDef("d_wt_ball", "deck1_landing", "ballroom", 2, 0f, 10f, 0f, surface = SurfaceId.BRUSHED_STEEL),
            DoorDef("d_wt_bridge", "ballroom", "bridge_deck", 3, 0f, 4f, 0f, surface = SurfaceId.BRUSHED_STEEL, locked = true)
        ),
        stairs = listOf(
            StairDef("s_ship_0_1", 0, 1, -7f, 4f),
            StairDef("s_ship_1_2", 1, 2, 7f, 6f),
            StairDef("s_ship_2_3", 2, 3, -7f, -6f)
        ),
        props = listOf(
            PropPlacement("barrels", "engine_room", 0, 4f, -4f, 0f, SurfaceId.RUSTED_METAL),
            PropPlacement("tables", "ballroom", 2, -5f, 0f, 0f),
            PropPlacement("tables", "ballroom", 2, 5f, 0f, 0f),
            PropPlacement("monitors", "bridge_deck", 3, 0f, -5f, 0f)
        ),
        actors = buildList {
            add(ActorSpawnDef("s1", "Unknown male", "SUSPECT", "engine_room", 0, 3f, -2f, 0f, "hollow_hf5", armored = true))
            add(ActorSpawnDef("s2", "Unknown male", "SUSPECT", "ballroom", 2, 4f, -4f, 0f, "brennock_b762", armored = true))
            add(ActorSpawnDef("s3", "Unknown male", "SUSPECT", "bridge_deck", 3, 0f, -3f, 0f, "corvane_pm40", armored = true))
            add(ActorSpawnDef("s4", "Unknown male", "SUSPECT", "ballroom", 2, -6f, -3f, 0f, "torque_12s"))
            add(ActorSpawnDef("h1", "Ben Ostrowski", "HOSTAGE", "engine_room", 0, -5f, -5f, 0f))
            // 40-passenger ballroom evacuation represented cleanly on deck with crowd density scaling
            for (i in 1..40) {
                val px = -10f + ((i * 2.3f) % 20f)
                val pz = -7f + ((i * 1.7f) % 14f)
                add(ActorSpawnDef("c$i", "Civilian (passenger)", "CIVILIAN", "ballroom", 2, px, pz, (i * 29f) % 360f))
            }
        },
        evidence = listOf(
            EvidenceSpawnDef("ev1", "Charter Manifest", "bridge_deck", 3, 2f, -6f)
        ),
        objectives = listOf(
            ObjectiveDef("obj_eng", "m09_obj_eng", "RESCUE_HOSTAGES", 1),
            ObjectiveDef("obj_evac", "m09_obj_evac", "EVACUATE", 40)
        )
    )

    fun m10(): MissionData = MissionData(
        id = "m10",
        orderIndex = 10,
        titleKey = "m10_title",
        locationKey = "m10_loc",
        briefingKey = "m10_brief",
        debriefGoodKey = "m10_debrief_good",
        debriefBadKey = "m10_debrief_bad",
        category = MissionCategory.HIGH_VALUE_TARGET,
        lighting = LightingMode.NIGHT,
        floors = 3,
        mapPinX = 0.50f,
        mapPinY = 0.28f,
        playerSpawnRoom = "penthouse_foyer",
        playerSpawnFloor = 0,
        playerSpawnX = 0f,
        playerSpawnZ = 12f,
        ruleModule = RuleModuleType.ESCAPE_HELI,
        parTimeSec = 320,
        baseRewardCredits = 4000,
        rooms = listOf(
            RoomDef("penthouse_foyer", "Penthouse Lower Foyer", 0, -10f, -6f, 10f, 14f, SurfaceId.SLATE_TILE, SurfaceId.OAK_VENEER, connectedRoomIds = listOf("penthouse_study")),
            RoomDef("penthouse_study", "Penthouse Upper Study", 1, -10f, -8f, 10f, 8f, SurfaceId.PARQUET, SurfaceId.OAK_VENEER, connectedRoomIds = listOf("penthouse_foyer", "roof_helipad")),
            RoomDef("roof_helipad", "Rooftop Helipad", 2, -12f, -12f, 12f, 12f, SurfaceId.POURED_CONCRETE, SurfaceId.BRUSHED_STEEL, 0xFF9BB4D4.toInt(), 0.42f, isOutdoor = true, connectedRoomIds = listOf("penthouse_study"))
        ),
        doors = listOf(
            DoorDef("d_roof_access", "penthouse_study", "roof_helipad", 2, 0f, 8f, 0f, surface = SurfaceId.BRUSHED_STEEL, locked = true)
        ),
        stairs = listOf(
            StairDef("s_pent_0_1", 0, 1, -7f, 4f),
            StairDef("s_pent_1_2", 1, 2, 7f, 4f)
        ),
        props = listOf(
            PropPlacement("sofa", "penthouse_foyer", 0, 0f, 2f, 0f, SurfaceId.QUILTED_LEATHER),
            PropPlacement("desk", "penthouse_study", 1, 0f, -4f, 0f, SurfaceId.OAK_VENEER),
            PropPlacement("container", "roof_helipad", 2, 0f, -5f, 0f, SurfaceId.PAINTED_STEEL)
        ),
        actors = listOf(
            ActorSpawnDef("s1", "Gideon Marsh", "SUSPECT", "roof_helipad", 2, 0f, -3f, 0f, "marshal_r6", armored = true, isHvt = true),
            ActorSpawnDef("s2", "Unknown male", "SUSPECT", "penthouse_foyer", 0, -4f, 0f, 0f, "brennock_b762", armored = true),
            ActorSpawnDef("s3", "Unknown male", "SUSPECT", "penthouse_study", 1, 4f, -2f, 180f, "halvard_hx556", armored = true),
            ActorSpawnDef("s4", "Unknown male", "SUSPECT", "roof_helipad", 2, -5f, 0f, 0f, "quarrel_q338", armored = true)
        ),
        evidence = listOf(
            EvidenceSpawnDef("ev1", "Marsh Transfer Key", "penthouse_study", 1, 1f, -4f)
        ),
        objectives = listOf(
            ObjectiveDef("obj_hvt", "m10_obj_hvt", "INTERCEPT", 1),
            ObjectiveDef("obj_clear", "m10_obj_clear", "CLEAR_SUSPECTS", 4)
        )
    )
}
