package com.example.data.missions

import com.example.data.SurfaceId

object MissionsDataPart1 {
    fun m01(): MissionData = MissionData(
        id = "m01",
        orderIndex = 1,
        titleKey = "m01_title",
        locationKey = "m01_loc",
        briefingKey = "m01_brief",
        debriefGoodKey = "m01_debrief_good",
        debriefBadKey = "m01_debrief_bad",
        category = MissionCategory.SEARCH_CLEAR,
        lighting = LightingMode.NIGHT,
        floors = 2,
        mapPinX = 0.28f,
        mapPinY = 0.64f,
        playerSpawnRoom = "rear_lot",
        playerSpawnFloor = 0,
        playerSpawnX = 0f,
        playerSpawnZ = 14f,
        ruleModule = RuleModuleType.NONE,
        parTimeSec = 240,
        baseRewardCredits = 650,
        rooms = listOf(
            RoomDef("rear_lot", "Rear Parking Lot", 0, -10f, 9f, 10f, 18f, SurfaceId.WET_ASPHALT, SurfaceId.CRACKED_STUCCO, 0xFF9BB4D4.toInt(), 0.48f, isOutdoor = true, connectedRoomIds = listOf("lobby", "laundry")),
            RoomDef("lobby", "Motel Lobby", 0, -10f, 1f, 0f, 9f, SurfaceId.CERAMIC_TILE, SurfaceId.PAINTED_DRYWALL, connectedRoomIds = listOf("rear_lot", "room_101", "stairwell")),
            RoomDef("laundry", "Laundry Room", 0, 0f, 1f, 10f, 9f, SurfaceId.POURED_CONCRETE, SurfaceId.CRACKED_STUCCO, connectedRoomIds = listOf("rear_lot", "room_102", "room_103")),
            RoomDef("room_101", "Room 101", 0, -10f, -7f, -2f, 1f, SurfaceId.CARPET, SurfaceId.PAINTED_DRYWALL, connectedRoomIds = listOf("lobby")),
            RoomDef("room_102", "Room 102", 0, -2f, -7f, 4f, 1f, SurfaceId.CARPET, SurfaceId.PAINTED_DRYWALL, connectedRoomIds = listOf("laundry")),
            RoomDef("room_103", "Room 103", 0, 4f, -7f, 10f, 1f, SurfaceId.CARPET, SurfaceId.PAINTED_DRYWALL, connectedRoomIds = listOf("laundry", "stairwell")),
            RoomDef("stairwell", "Motel Stairwell", 0, -10f, -12f, -4f, -7f, SurfaceId.POURED_CONCRETE, SurfaceId.CRACKED_STUCCO, connectedRoomIds = listOf("lobby", "room_103", "upper_hall")),
            RoomDef("upper_hall", "Upper Balcony Hall", 1, -10f, 1f, 10f, 8f, SurfaceId.POURED_CONCRETE, SurfaceId.CRACKED_STUCCO, isOutdoor = true, connectedRoomIds = listOf("stairwell", "room_201", "room_202", "room_203")),
            RoomDef("room_201", "Room 201", 1, -10f, -7f, -3f, 1f, SurfaceId.CARPET, SurfaceId.PAINTED_DRYWALL, connectedRoomIds = listOf("upper_hall")),
            RoomDef("room_202", "Room 202", 1, -3f, -7f, 4f, 1f, SurfaceId.CARPET, SurfaceId.PAINTED_DRYWALL, connectedRoomIds = listOf("upper_hall")),
            RoomDef("room_203", "Room 203", 1, 4f, -7f, 10f, 1f, SurfaceId.CARPET, SurfaceId.PAINTED_DRYWALL, connectedRoomIds = listOf("upper_hall"))
        ),
        doors = listOf(
            DoorDef("d_lot_lobby", "rear_lot", "lobby", 0, -5f, 9f, 0f),
            DoorDef("d_lot_laundry", "rear_lot", "laundry", 0, 5f, 9f, 0f, locked = true),
            DoorDef("d_lobby_101", "lobby", "room_101", 0, -6f, 1f, 0f),
            DoorDef("d_laundry_102", "laundry", "room_102", 0, 1f, 1f, 0f),
            DoorDef("d_laundry_103", "laundry", "room_103", 0, 7f, 1f, 0f, locked = true),
            DoorDef("d_201", "upper_hall", "room_201", 1, -6f, 1f, 0f),
            DoorDef("d_202", "upper_hall", "room_202", 1, 0.5f, 1f, 0f, locked = true),
            DoorDef("d_203", "upper_hall", "room_203", 1, 7f, 1f, 0f)
        ),
        stairs = listOf(StairDef("s_motel", 0, 1, -8.5f, 5.2f, width = 1.6f)),
        props = listOf(
            PropPlacement("car", "rear_lot", 0, -4f, 13f, 18f, SurfaceId.CAR_BODY),
            PropPlacement("desk", "lobby", 0, -6f, 4f, 0f),
            PropPlacement("tv", "room_101", 0, -8f, -5f, 0f),
            PropPlacement("bed", "room_101", 0, -5f, -4f, 90f),
            PropPlacement("bed", "room_102", 0, 1f, -4f, 90f),
            PropPlacement("bed", "room_103", 0, 7f, -4f, 90f),
            PropPlacement("bed", "room_201", 1, -6f, -4f, 90f),
            PropPlacement("bed", "room_202", 1, 1f, -4f, 90f),
            PropPlacement("bed", "room_203", 1, 7f, -4f, 90f),
            PropPlacement("crates", "laundry", 0, 6f, 5f, 0f)
        ),
        actors = listOf(
            ActorSpawnDef("s1", "Darren Holt", "SUSPECT", "room_102", 0, 1f, -3f, 0f, "vantor_p9"),
            ActorSpawnDef("s2", "Lucas Pena", "SUSPECT", "room_202", 1, 1f, -3f, 0f, "vantor_ks9"),
            ActorSpawnDef("s3", "Mick Dorsey", "SUSPECT", "room_203", 1, 7f, -2f, 180f, "brennan_bv12"),
            ActorSpawnDef("s4", "Unknown male", "SUSPECT", "laundry", 0, 4f, 4f, 140f, "vantor_p9"),
            ActorSpawnDef("c1", "Civilian (motel clerk)", "CIVILIAN", "lobby", 0, -6f, 5f, 0f),
            ActorSpawnDef("c2", "Civilian (guest)", "CIVILIAN", "room_101", 0, -6f, -3f, 0f)
        ),
        evidence = listOf(
            EvidenceSpawnDef("ev1", "Dock Ledger A", "room_102", 0, 2f, -5f),
            EvidenceSpawnDef("ev2", "Manifest Binder", "room_202", 1, 0f, -5f),
            EvidenceSpawnDef("ev3", "Burner Phone", "room_203", 1, 8f, -5f)
        ),
        objectives = listOf(
            ObjectiveDef("obj_clear", "m01_obj_clear", "CLEAR_SUSPECTS", 4),
            ObjectiveDef("obj_ev", "m01_obj_evidence", "EVIDENCE", 3),
            ObjectiveDef("obj_civ", "m01_obj_civ", "PROTECT_CIVILIANS", 2)
        )
    )

    fun m02(): MissionData = MissionData(
        id = "m02",
        orderIndex = 2,
        titleKey = "m02_title",
        locationKey = "m02_loc",
        briefingKey = "m02_brief",
        debriefGoodKey = "m02_debrief_good",
        debriefBadKey = "m02_debrief_bad",
        category = MissionCategory.HOSTAGE_RESCUE,
        lighting = LightingMode.RAIN_DARK,
        floors = 3,
        mapPinX = 0.22f,
        mapPinY = 0.34f,
        playerSpawnRoom = "loading_apron",
        playerSpawnFloor = 0,
        playerSpawnX = 0f,
        playerSpawnZ = 15f,
        ruleModule = RuleModuleType.NONE,
        parTimeSec = 300,
        baseRewardCredits = 850,
        rooms = listOf(
            RoomDef("loading_apron", "Northpier Apron", 0, -12f, 10f, 12f, 19f, SurfaceId.WET_ASPHALT, SurfaceId.RUSTED_METAL, 0xFF7B95B5.toInt(), 0.25f, isOutdoor = true, connectedRoomIds = listOf("cargo_bay")),
            RoomDef("cargo_bay", "Cargo Bay", 0, -12f, -10f, 12f, 10f, SurfaceId.POURED_CONCRETE, SurfaceId.PAINTED_STEEL, 0xFF9AB2D4.toInt(), 0.28f, connectedRoomIds = listOf("loading_apron", "freight_lift", "catwalk_f2")),
            RoomDef("freight_lift", "Stuck Freight Lift", 0, 6f, -10f, 12f, -4f, SurfaceId.BRUSHED_STEEL, SurfaceId.RUSTED_METAL, 0xFFD99B26.toInt(), 0.35f, connectedRoomIds = listOf("cargo_bay")),
            RoomDef("catwalk_f2", "Floor 2 Catwalk", 1, -12f, -10f, 12f, 10f, SurfaceId.BRUSHED_STEEL, SurfaceId.PAINTED_STEEL, 0xFF9AB2D4.toInt(), 0.25f, connectedRoomIds = listOf("cargo_bay", "f2_office", "f3_rafters")),
            RoomDef("f2_office", "Floor 2 Supervisor Office", 1, -12f, -10f, -2f, 0f, SurfaceId.WOOD_LAMINATE, SurfaceId.PAINTED_DRYWALL, 0xFFFFD9A8.toInt(), 0.42f, connectedRoomIds = listOf("catwalk_f2")),
            RoomDef("f3_rafters", "Floor 3 Mezzanine", 2, -12f, -10f, 12f, 10f, SurfaceId.POURED_CONCRETE, SurfaceId.PAINTED_STEEL, 0xFF8AA4C8.toInt(), 0.22f, connectedRoomIds = listOf("catwalk_f2"))
        ),
        doors = listOf(
            DoorDef("d_apron_bay", "loading_apron", "cargo_bay", 0, 0f, 10f, 0f, SurfaceId.PAINTED_STEEL),
            DoorDef("d_f2_office", "catwalk_f2", "f2_office", 1, -2f, -5f, 90f, SurfaceId.WOOD_DOOR, locked = true)
        ),
        stairs = listOf(
            StairDef("s_wh_1_2", 0, 1, 9f, 5f),
            StairDef("s_wh_2_3", 1, 2, -9f, 6f)
        ),
        props = listOf(
            PropPlacement("container", "loading_apron", 0, -7f, 14f, 0f, SurfaceId.RUSTED_METAL),
            PropPlacement("racks", "cargo_bay", 0, -5f, 2f, 0f, SurfaceId.PAINTED_STEEL),
            PropPlacement("racks", "cargo_bay", 0, 4f, -2f, 0f, SurfaceId.PAINTED_STEEL),
            PropPlacement("forklift", "cargo_bay", 0, 0f, 4f, 35f, SurfaceId.PAINTED_STEEL),
            PropPlacement("lift_car", "freight_lift", 0, 9f, -7f, 0f, SurfaceId.BRUSHED_STEEL),
            PropPlacement("desk", "f2_office", 1, -7f, -5f, 0f),
            PropPlacement("pallets", "f3_rafters", 2, 3f, 2f, 0f)
        ),
        actors = listOf(
            ActorSpawnDef("s1", "Victor Lang", "SUSPECT", "f2_office", 1, -5f, -4f, 90f, "corvane_ar5", armored = true),
            ActorSpawnDef("s2", "Cal Reddick", "SUSPECT", "cargo_bay", 0, -3f, -4f, 0f, "vantor_ks9"),
            ActorSpawnDef("s3", "Troy Mackey", "SUSPECT", "catwalk_f2", 1, 3f, 1f, 180f, "harlan_mx7"),
            ActorSpawnDef("s4", "Unknown male", "SUSPECT", "f3_rafters", 2, 0f, -2f, 0f, "ridgemont_dm3"),
            ActorSpawnDef("h1", "Priya Nair", "HOSTAGE", "f2_office", 1, -9f, -7f, 0f),
            ActorSpawnDef("h2", "Walter Hughes", "HOSTAGE", "f2_office", 1, -8f, -8f, 0f),
            ActorSpawnDef("h3", "Elena Torres", "HOSTAGE", "f2_office", 1, -10f, -6f, 0f)
        ),
        evidence = listOf(
            EvidenceSpawnDef("ev1", "Bill of Lading", "f2_office", 1, -6f, -5f)
        ),
        objectives = listOf(
            ObjectiveDef("obj_host", "m02_obj_hostage", "RESCUE_HOSTAGES", 3),
            ObjectiveDef("obj_clear", "m02_obj_clear", "CLEAR_SUSPECTS", 4)
        )
    )

    fun m03(): MissionData = MissionData(
        id = "m03",
        orderIndex = 3,
        titleKey = "m03_title",
        locationKey = "m03_loc",
        briefingKey = "m03_brief",
        debriefGoodKey = "m03_debrief_good",
        debriefBadKey = "m03_debrief_bad",
        category = MissionCategory.BARRICADE,
        lighting = LightingMode.EVENING,
        floors = 1,
        mapPinX = 0.56f,
        mapPinY = 0.42f,
        playerSpawnRoom = "corridor_7",
        playerSpawnFloor = 0,
        playerSpawnX = -6f,
        playerSpawnZ = 6f,
        ruleModule = RuleModuleType.NEGOTIATION,
        parTimeSec = 240,
        baseRewardCredits = 950,
        rooms = listOf(
            RoomDef("corridor_7", "7th Floor Corridor", 0, -10f, 3f, 10f, 9f, SurfaceId.CARPET, SurfaceId.PAINTED_DRYWALL, connectedRoomIds = listOf("unit_7e", "unit_7f")),
            RoomDef("unit_7e", "Unit 7E", 0, -10f, -7f, -1f, 3f, SurfaceId.PARQUET, SurfaceId.PAINTED_DRYWALL, connectedRoomIds = listOf("corridor_7")),
            RoomDef("unit_7f", "Unit 7F", 0, -1f, -7f, 10f, 3f, SurfaceId.PARQUET, SurfaceId.PAINTED_DRYWALL, connectedRoomIds = listOf("corridor_7"))
        ),
        doors = listOf(
            DoorDef("d_7e", "corridor_7", "unit_7e", 0, -5f, 3f, 0f),
            DoorDef("d_7f", "corridor_7", "unit_7f", 0, 4f, 3f, 0f, surface = SurfaceId.PAINTED_STEEL, locked = true, barricaded = true)
        ),
        stairs = emptyList(),
        props = listOf(
            PropPlacement("sofa", "unit_7e", 0, -6f, -2f, 0f),
            PropPlacement("sofa", "unit_7f", 0, 5f, -1f, 90f),
            PropPlacement("kitchen_counter", "unit_7f", 0, 8f, -5f, 0f),
            PropPlacement("tv", "unit_7f", 0, 2f, -5f, 0f)
        ),
        actors = listOf(
            ActorSpawnDef("s1", "Owen Pratt", "SUSPECT", "unit_7f", 0, 4f, -2f, 0f, "torque_12s", armored = true),
            ActorSpawnDef("s2", "Jamal Whitaker", "SUSPECT", "unit_7f", 0, 7f, -3f, 180f, "halvard_h40"),
            ActorSpawnDef("c1", "Civilian (7E resident)", "CIVILIAN", "unit_7e", 0, -6f, -3f, 0f),
            ActorSpawnDef("c2", "Civilian (7E resident)", "CIVILIAN", "unit_7e", 0, -4f, -4f, 0f),
            ActorSpawnDef("c3", "Civilian (7E child)", "CIVILIAN", "unit_7e", 0, -7f, -4f, 0f)
        ),
        evidence = emptyList(),
        objectives = listOf(
            ObjectiveDef("obj_neg", "m03_obj_neg", "NEGOTIATE", 3),
            ObjectiveDef("obj_clear", "m03_obj_clear", "CLEAR_SUSPECTS", 2),
            ObjectiveDef("obj_civ", "m03_obj_civ", "PROTECT_CIVILIANS", 3)
        )
    )

    fun m04(): MissionData = MissionData(
        id = "m04",
        orderIndex = 4,
        titleKey = "m04_title",
        locationKey = "m04_loc",
        briefingKey = "m04_brief",
        debriefGoodKey = "m04_debrief_good",
        debriefBadKey = "m04_debrief_bad",
        category = MissionCategory.ROBBERY,
        lighting = LightingMode.NIGHT,
        floors = 1,
        mapPinX = 0.44f,
        mapPinY = 0.52f,
        playerSpawnRoom = "street_front",
        playerSpawnFloor = 0,
        playerSpawnX = 0f,
        playerSpawnZ = 12f,
        ruleModule = RuleModuleType.BACKUP_TIMER,
        parTimeSec = 260,
        baseRewardCredits = 1200,
        rooms = listOf(
            RoomDef("street_front", "Seabreeze Avenue", 0, -10f, 8f, 10f, 15f, SurfaceId.WET_ASPHALT, SurfaceId.BRICK, 0xFF9BB4D4.toInt(), 0.45f, isOutdoor = true, connectedRoomIds = listOf("showroom")),
            RoomDef("showroom", "Pawn Showroom", 0, -10f, -1f, 10f, 8f, SurfaceId.CERAMIC_TILE, SurfaceId.PAINTED_DRYWALL, connectedRoomIds = listOf("street_front", "cctv_room", "vault")),
            RoomDef("cctv_room", "CCTV Control Room", 0, -10f, -9f, 0f, -1f, SurfaceId.CARPET, SurfaceId.PAINTED_DRYWALL, connectedRoomIds = listOf("showroom")),
            RoomDef("vault", "Reinforced Vault", 0, 0f, -9f, 10f, -1f, SurfaceId.BRUSHED_STEEL, SurfaceId.POURED_CONCRETE, connectedRoomIds = listOf("showroom"))
        ),
        doors = listOf(
            DoorDef("d_street", "street_front", "showroom", 0, 0f, 8f, 0f, SurfaceId.SAFETY_GLASS),
            DoorDef("d_cctv", "showroom", "cctv_room", 0, -5f, -1f, 0f),
            DoorDef("d_vault", "showroom", "vault", 0, 5f, -1f, 0f, surface = SurfaceId.BRUSHED_STEEL, locked = true)
        ),
        stairs = emptyList(),
        props = listOf(
            PropPlacement("shelves", "showroom", 0, -6f, 3f, 0f, SurfaceId.SAFETY_GLASS),
            PropPlacement("shelves", "showroom", 0, 6f, 3f, 0f, SurfaceId.SAFETY_GLASS),
            PropPlacement("monitors", "cctv_room", 0, -6f, -6f, 0f),
            PropPlacement("money_bundles", "vault", 0, 5f, -6f, 0f)
        ),
        actors = listOf(
            ActorSpawnDef("s1", "Kyle Sorensen", "SUSPECT", "vault", 0, 5f, -5f, 0f, "ridgemont_rc16", armored = true),
            ActorSpawnDef("s2", "Dean Ruiz", "SUSPECT", "showroom", 0, 2f, 2f, 180f, "ironside_45"),
            ActorSpawnDef("s3", "Unknown female", "SUSPECT", "cctv_room", 0, -5f, -5f, 0f, "vantor_ks9", isLookout = true),
            ActorSpawnDef("b1", "Civilian (clerk)", "BLEEDING_CIV", "showroom", 0, -7f, 5f, 0f),
            ActorSpawnDef("b2", "Civilian (guard)", "BLEEDING_CIV", "showroom", 0, 7f, 5f, 0f),
            ActorSpawnDef("b3", "Civilian (clerk)", "BLEEDING_CIV", "cctv_room", 0, -2f, -6f, 0f),
            ActorSpawnDef("b4", "Civilian (manager)", "BLEEDING_CIV", "vault", 0, 8f, -4f, 0f)
        ),
        evidence = listOf(
            EvidenceSpawnDef("ev1", "Vault Drill Log", "vault", 0, 3f, -7f)
        ),
        objectives = listOf(
            ObjectiveDef("obj_clear", "m04_obj_clear", "CLEAR_SUSPECTS", 3),
            ObjectiveDef("obj_treat", "m04_obj_treat", "TREAT", 4),
            ObjectiveDef("obj_look", "m04_obj_lookout", "INTERCEPT", 1)
        )
    )

    fun m05(): MissionData = MissionData(
        id = "m05",
        orderIndex = 5,
        titleKey = "m05_title",
        locationKey = "m05_loc",
        briefingKey = "m05_brief",
        debriefGoodKey = "m05_debrief_good",
        debriefBadKey = "m05_debrief_bad",
        category = MissionCategory.WARRANT_SEARCH,
        lighting = LightingMode.EVENING,
        floors = 2,
        mapPinX = 0.62f,
        mapPinY = 0.48f,
        playerSpawnRoom = "service_corridor",
        playerSpawnFloor = 1,
        playerSpawnX = -8f,
        playerSpawnZ = 6f,
        ruleModule = RuleModuleType.WARRANT_BOUNDARY,
        parTimeSec = 250,
        baseRewardCredits = 1450,
        rooms = listOf(
            RoomDef("hotel_desk", "Floor 1 Reception", 0, -10f, 0f, 10f, 10f, SurfaceId.SLATE_TILE, SurfaceId.OAK_VENEER, warrantAuthorized = true, connectedRoomIds = listOf("service_corridor")),
            RoomDef("service_corridor", "Floor 8 Service Corridor", 1, -10f, 1f, 10f, 8f, SurfaceId.CARPET, SurfaceId.PAINTED_DRYWALL, warrantAuthorized = true, connectedRoomIds = listOf("hotel_desk", "room_810", "room_811", "room_812")),
            RoomDef("room_810", "Room 810 (Restricted)", 1, -10f, -7f, -3f, 1f, SurfaceId.CARPET, SurfaceId.PAINTED_DRYWALL, warrantAuthorized = false, connectedRoomIds = listOf("service_corridor")),
            RoomDef("room_811", "Room 811 (Restricted)", 1, -3f, -7f, 3f, 1f, SurfaceId.CARPET, SurfaceId.PAINTED_DRYWALL, warrantAuthorized = false, connectedRoomIds = listOf("service_corridor")),
            RoomDef("room_812", "Room 812 (Warrant Target)", 1, 3f, -7f, 10f, 1f, SurfaceId.CARPET, SurfaceId.PAINTED_DRYWALL, warrantAuthorized = true, connectedRoomIds = listOf("service_corridor"))
        ),
        doors = listOf(
            DoorDef("d_810", "service_corridor", "room_810", 1, -6.5f, 1f, 0f),
            DoorDef("d_811", "service_corridor", "room_811", 1, 0f, 1f, 0f),
            DoorDef("d_812", "service_corridor", "room_812", 1, 6.5f, 1f, 0f, locked = true, requiresMasterKey = true)
        ),
        stairs = listOf(StairDef("s_hotel", 0, 1, -8f, 4f)),
        props = listOf(
            PropPlacement("desk", "hotel_desk", 0, 0f, 5f, 0f),
            PropPlacement("bed", "room_810", 1, -6f, -4f, 0f),
            PropPlacement("bed", "room_811", 1, 0f, -4f, 0f),
            PropPlacement("bed", "room_812", 1, 6.5f, -4f, 0f),
            PropPlacement("desk", "room_812", 1, 8f, -2f, 90f)
        ),
        actors = listOf(
            ActorSpawnDef("s1", "Elliot Brandt", "SUSPECT", "room_812", 1, 6.5f, -3f, 0f, "corvane_pm40", armored = true, isHvt = true),
            ActorSpawnDef("k1", "Renee Dalton (night supervisor)", "KEYHOLDER", "service_corridor", 1, -2f, 4f, 90f),
            ActorSpawnDef("c1", "Civilian (Room 810 guest)", "CIVILIAN", "room_810", 1, -6f, -3f, 0f),
            ActorSpawnDef("c2", "Civilian (Room 811 guest)", "CIVILIAN", "room_811", 1, 0f, -3f, 0f)
        ),
        evidence = listOf(
            EvidenceSpawnDef("ev1", "Encrypted Drive", "room_812", 1, 8f, -2f)
        ),
        objectives = listOf(
            ObjectiveDef("obj_warrant", "m05_obj_warrant", "WARRANT", 1),
            ObjectiveDef("obj_key", "m05_obj_key", "KEY", 1),
            ObjectiveDef("obj_target", "m05_obj_target", "CLEAR_SUSPECTS", 1)
        )
    )
}
