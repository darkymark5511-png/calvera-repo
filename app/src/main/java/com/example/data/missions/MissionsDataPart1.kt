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
        parTimeSec = 260,
        baseRewardCredits = 650,
        rooms = listOf(
            // 15-room Night Motel Compound + Perimeter Staging
            RoomDef("rear_lot", "Rear Staging Lot", 0, -14f, 9f, 14f, 20f, SurfaceId.WET_ASPHALT, SurfaceId.CRACKED_STUCCO, 0xFF8AA8CC.toInt(), 0.42f, isOutdoor = true, connectedRoomIds = listOf("side_alley", "lobby", "laundry", "diner_prep")),
            RoomDef("side_alley", "West Dumpster Alley", 0, -14f, -12f, -10f, 9f, SurfaceId.WET_ASPHALT, SurfaceId.BRICK, 0xFF7B95B5.toInt(), 0.34f, isOutdoor = true, connectedRoomIds = listOf("rear_lot", "stairwell")),
            RoomDef("lobby", "Motel Lobby", 0, -10f, 1f, 0f, 9f, SurfaceId.CERAMIC_TILE, SurfaceId.PAINTED_DRYWALL, connectedRoomIds = listOf("rear_lot", "manager_office", "room_101", "corridor_f1"), defaultLightOn = true),
            RoomDef("laundry", "Laundry & Boiler", 0, 0f, 1f, 8f, 9f, SurfaceId.POURED_CONCRETE, SurfaceId.CRACKED_STUCCO, connectedRoomIds = listOf("rear_lot", "diner_prep", "room_102", "room_103"), defaultLightOn = false),
            RoomDef("diner_prep", "East Annex Office", 0, 8f, 1f, 14f, 9f, SurfaceId.CERAMIC_TILE, SurfaceId.PAINTED_DRYWALL, connectedRoomIds = listOf("rear_lot", "laundry", "room_103"), defaultLightOn = false),
            RoomDef("manager_office", "Manager Backroom", 0, -10f, -3f, -6f, 1f, SurfaceId.CARPET, SurfaceId.PAINTED_DRYWALL, connectedRoomIds = listOf("lobby", "room_101"), defaultLightOn = false),
            RoomDef("corridor_f1", "Lower Interior Hall", 0, -6f, -3f, 12f, 1f, SurfaceId.CARPET, SurfaceId.PAINTED_DRYWALL, connectedRoomIds = listOf("lobby", "room_101", "room_102", "room_103", "stairwell"), defaultLightOn = false),
            RoomDef("room_101", "Room 101", 0, -10f, -9f, -2f, -3f, SurfaceId.CARPET, SurfaceId.PAINTED_DRYWALL, connectedRoomIds = listOf("manager_office", "corridor_f1", "stairwell"), defaultLightOn = false),
            RoomDef("room_102", "Room 102", 0, -2f, -9f, 4f, -3f, SurfaceId.CARPET, SurfaceId.PAINTED_DRYWALL, connectedRoomIds = listOf("laundry", "corridor_f1"), defaultLightOn = false),
            RoomDef("room_103", "Room 103", 0, 4f, -9f, 12f, -3f, SurfaceId.CARPET, SurfaceId.PAINTED_DRYWALL, connectedRoomIds = listOf("laundry", "diner_prep", "corridor_f1"), defaultLightOn = false),
            RoomDef("stairwell", "Motel Stairwell", 0, -10f, -13f, -4f, -9f, SurfaceId.POURED_CONCRETE, SurfaceId.CRACKED_STUCCO, connectedRoomIds = listOf("side_alley", "room_101", "corridor_f1", "stair_top"), defaultLightOn = true),
            RoomDef("stair_top", "Upper Stair Landing", 1, -10f, -13f, -4f, -7f, SurfaceId.POURED_CONCRETE, SurfaceId.CRACKED_STUCCO, connectedRoomIds = listOf("stairwell", "west_balcony"), defaultLightOn = true),
            RoomDef("west_balcony", "Upper West Landing", 1, -14f, -13f, -10f, 8f, SurfaceId.POURED_CONCRETE, SurfaceId.CRACKED_STUCCO, isOutdoor = true, connectedRoomIds = listOf("stair_top", "upper_hall")),
            RoomDef("upper_hall", "Upper Balcony Walkway", 1, -10f, 1f, 12f, 8f, SurfaceId.POURED_CONCRETE, SurfaceId.CRACKED_STUCCO, isOutdoor = true, connectedRoomIds = listOf("west_balcony", "room_201", "room_202", "room_203")),
            RoomDef("room_201", "Room 201", 1, -10f, -7f, -3f, 1f, SurfaceId.CARPET, SurfaceId.PAINTED_DRYWALL, connectedRoomIds = listOf("upper_hall"), defaultLightOn = false),
            RoomDef("room_202", "Room 202", 1, -3f, -7f, 4f, 1f, SurfaceId.CARPET, SurfaceId.PAINTED_DRYWALL, connectedRoomIds = listOf("upper_hall"), defaultLightOn = false),
            RoomDef("room_203", "Room 203", 1, 4f, -7f, 12f, 1f, SurfaceId.CARPET, SurfaceId.PAINTED_DRYWALL, connectedRoomIds = listOf("upper_hall", "linen_loft"), defaultLightOn = false),
            RoomDef("linen_loft", "Upper Linen Storage", 1, 6f, -12f, 12f, -7f, SurfaceId.POURED_CONCRETE, SurfaceId.CRACKED_STUCCO, connectedRoomIds = listOf("room_203"), defaultLightOn = false)
        ),
        doors = listOf(
            DoorDef("d_lot_lobby", "rear_lot", "lobby", 0, -5f, 9f, 0f),
            DoorDef("d_lot_laundry", "rear_lot", "laundry", 0, 4f, 9f, 0f, locked = true),
            DoorDef("d_lot_annex", "rear_lot", "diner_prep", 0, 11f, 9f, 0f),
            DoorDef("d_lobby_mgr", "lobby", "manager_office", 0, -8f, 1f, 0f),
            DoorDef("d_lobby_hall", "lobby", "corridor_f1", 0, -2f, 1f, 0f),
            DoorDef("d_hall_101", "corridor_f1", "room_101", 0, -4f, -3f, 0f),
            DoorDef("d_hall_102", "corridor_f1", "room_102", 0, 1f, -3f, 0f),
            DoorDef("d_hall_103", "corridor_f1", "room_103", 0, 7f, -3f, 0f, locked = true),
            DoorDef("d_101_stair", "room_101", "stairwell", 0, -7f, -9f, 0f),
            DoorDef("d_201", "upper_hall", "room_201", 1, -6f, 1f, 0f),
            DoorDef("d_202", "upper_hall", "room_202", 1, 0.5f, 1f, 0f, locked = true),
            DoorDef("d_203", "upper_hall", "room_203", 1, 8f, 1f, 0f),
            DoorDef("d_203_linen", "room_203", "linen_loft", 1, 9f, -7f, 0f)
        ),
        stairs = listOf(StairDef("s_motel", 0, 1, -7.0f, -10.8f, width = 1.6f)),
        props = listOf(
            PropPlacement("police_cruiser", "rear_lot", 0, -8.5f, 16.2f, 22f, SurfaceId.CAR_BODY),
            PropPlacement("police_cruiser", "rear_lot", 0, 8.8f, 16.0f, -18f, SurfaceId.CAR_BODY),
            PropPlacement("swat_bearcat", "rear_lot", 0, 6.2f, 12.6f, -35f, SurfaceId.PAINTED_STEEL),
            PropPlacement("streetlamp", "rear_lot", 0, -12.5f, 17.8f, 0f, SurfaceId.BRUSHED_STEEL),
            PropPlacement("streetlamp", "rear_lot", 0, 12.5f, 17.8f, 0f, SurfaceId.BRUSHED_STEEL),
            PropPlacement("barrier", "rear_lot", 0, -2.8f, 18.8f, 0f, SurfaceId.POURED_CONCRETE),
            PropPlacement("barrier", "rear_lot", 0, 2.8f, 18.8f, 0f, SurfaceId.POURED_CONCRETE),
            PropPlacement("tree", "side_alley", 0, -12.2f, 3.0f, 0f, SurfaceId.FOLIAGE),
            PropPlacement("fence_panel", "side_alley", 0, -13.6f, -4.0f, 90f, SurfaceId.RUSTED_METAL),
            PropPlacement("desk", "lobby", 0, -5.5f, 4.8f, 0f),
            PropPlacement("light_switch_box", "lobby", 0, -3.5f, 8.6f, 0f),
            PropPlacement("light_switch_box", "laundry", 0, 2.2f, 8.6f, 0f),
            PropPlacement("light_switch_box", "room_101", 0, -2.6f, -3.4f, 0f),
            PropPlacement("light_switch_box", "room_102", 0, 2.4f, -3.4f, 0f),
            PropPlacement("light_switch_box", "room_202", 1, 2.2f, 0.6f, 0f),
            PropPlacement("light_switch_box", "room_203", 1, 6.2f, 0.6f, 0f),
            PropPlacement("tv", "room_101", 0, -8f, -6f, 0f),
            PropPlacement("bed", "room_101", 0, -5f, -6.5f, 90f),
            PropPlacement("bed", "room_102", 0, 1f, -6.5f, 90f),
            PropPlacement("bed", "room_103", 0, 8f, -6.5f, 90f),
            PropPlacement("bed", "room_201", 1, -6f, -4f, 90f),
            PropPlacement("bed", "room_202", 1, 1f, -4f, 90f),
            PropPlacement("bed", "room_203", 1, 8f, -4f, 90f),
            PropPlacement("crates", "laundry", 0, 5.5f, 5f, 0f),
            PropPlacement("racks", "linen_loft", 1, 9f, -10f, 0f, SurfaceId.PAINTED_STEEL)
        ),
        actors = listOf(
            ActorSpawnDef("s1", "Darren Holt", "SUSPECT", "room_102", 0, 1f, -5.5f, 0f, "vantor_p9"),
            ActorSpawnDef("s2", "Lucas Pena", "SUSPECT", "room_202", 1, 1f, -3f, 0f, "vantor_ks9"),
            ActorSpawnDef("s3", "Mick Dorsey", "SUSPECT", "room_203", 1, 8f, -2f, 180f, "brennan_bv12"),
            ActorSpawnDef("s4", "Unknown male", "SUSPECT", "laundry", 0, 4f, 4f, 140f, "vantor_p9"),
            ActorSpawnDef("c1", "Civilian (motel clerk)", "CIVILIAN", "lobby", 0, -6f, 5f, 0f),
            ActorSpawnDef("c2", "Civilian (guest)", "CIVILIAN", "room_101", 0, -6f, -5f, 0f)
        ),
        evidence = listOf(
            EvidenceSpawnDef("ev1", "Dock Ledger A", "room_102", 0, 2f, -7.2f),
            EvidenceSpawnDef("ev2", "Manifest Binder", "room_202", 1, 0f, -5f),
            EvidenceSpawnDef("ev3", "Burner Phone", "room_203", 1, 9f, -5f)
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
        playerSpawnZ = 15.5f,
        ruleModule = RuleModuleType.NONE,
        parTimeSec = 320,
        baseRewardCredits = 850,
        rooms = listOf(
            // 13-room Industrial Port Warehouse + Perimeter Apron
            RoomDef("loading_apron", "Northpier Apron", 0, -14f, 10f, 14f, 21f, SurfaceId.WET_ASPHALT, SurfaceId.RUSTED_METAL, 0xFF7B95B5.toInt(), 0.25f, isOutdoor = true, connectedRoomIds = listOf("east_yard", "cargo_bay", "security_gate")),
            RoomDef("east_yard", "East Container Yard", 0, 12f, -10f, 17f, 10f, SurfaceId.WET_ASPHALT, SurfaceId.RUSTED_METAL, 0xFF7B95B5.toInt(), 0.24f, isOutdoor = true, connectedRoomIds = listOf("loading_apron", "cargo_bay", "cold_dock")),
            RoomDef("security_gate", "Gatehouse Reception", 0, -14f, 4f, -6f, 10f, SurfaceId.POURED_CONCRETE, SurfaceId.PAINTED_DRYWALL, connectedRoomIds = listOf("loading_apron", "cargo_bay"), defaultLightOn = true),
            RoomDef("cargo_bay", "Main Cargo Bay", 0, -6f, -4f, 6f, 10f, SurfaceId.POURED_CONCRETE, SurfaceId.PAINTED_STEEL, 0xFF9AB2D4.toInt(), 0.28f, connectedRoomIds = listOf("loading_apron", "east_yard", "security_gate", "west_storage", "cold_dock", "freight_lift", "catwalk_f2"), defaultLightOn = true),
            RoomDef("west_storage", "West Pallet Vault", 0, -14f, -10f, -6f, 4f, SurfaceId.POURED_CONCRETE, SurfaceId.BRICK, connectedRoomIds = listOf("cargo_bay", "dispatch_room"), defaultLightOn = false),
            RoomDef("dispatch_room", "Dock Dispatch", 0, -6f, -10f, 6f, -4f, SurfaceId.CARPET, SurfaceId.PAINTED_DRYWALL, connectedRoomIds = listOf("cargo_bay", "west_storage", "freight_lift"), defaultLightOn = false),
            RoomDef("cold_dock", "East Packing Bay", 0, 6f, -4f, 12f, 10f, SurfaceId.POURED_CONCRETE, SurfaceId.PAINTED_STEEL, connectedRoomIds = listOf("cargo_bay", "east_yard", "freight_lift"), defaultLightOn = false),
            RoomDef("freight_lift", "Stuck Freight Lift", 0, 6f, -10f, 12f, -4f, SurfaceId.BRUSHED_STEEL, SurfaceId.RUSTED_METAL, 0xFFD99B26.toInt(), 0.35f, connectedRoomIds = listOf("cargo_bay", "dispatch_room", "cold_dock"), defaultLightOn = true),
            RoomDef("catwalk_f2", "Floor 2 Catwalk", 1, -12f, -10f, 12f, 10f, SurfaceId.BRUSHED_STEEL, SurfaceId.PAINTED_STEEL, 0xFF9AB2D4.toInt(), 0.25f, connectedRoomIds = listOf("cargo_bay", "f2_office", "f2_server", "f3_rafters"), defaultLightOn = false),
            RoomDef("f2_office", "Floor 2 Supervisor Office", 1, -12f, -10f, -2f, 0f, SurfaceId.WOOD_LAMINATE, SurfaceId.PAINTED_DRYWALL, 0xFFFFD9A8.toInt(), 0.42f, connectedRoomIds = listOf("catwalk_f2"), defaultLightOn = true),
            RoomDef("f2_server", "Floor 2 Telemetry Closet", 1, 4f, -10f, 12f, -2f, SurfaceId.BRUSHED_STEEL, SurfaceId.PAINTED_DRYWALL, connectedRoomIds = listOf("catwalk_f2"), defaultLightOn = false),
            RoomDef("f3_rafters", "Floor 3 Mezzanine", 2, -12f, -10f, 12f, 10f, SurfaceId.POURED_CONCRETE, SurfaceId.PAINTED_STEEL, 0xFF8AA4C8.toInt(), 0.22f, connectedRoomIds = listOf("catwalk_f2", "f3_watch"), defaultLightOn = false),
            RoomDef("f3_watch", "Floor 3 Crane Cab", 2, 4f, -10f, 12f, -2f, SurfaceId.BRUSHED_STEEL, SurfaceId.PAINTED_STEEL, connectedRoomIds = listOf("f3_rafters"), defaultLightOn = false)
        ),
        doors = listOf(
            DoorDef("d_apron_bay", "loading_apron", "cargo_bay", 0, 0f, 10f, 0f, SurfaceId.PAINTED_STEEL),
            DoorDef("d_apron_gate", "loading_apron", "security_gate", 0, -10f, 10f, 0f),
            DoorDef("d_bay_west", "cargo_bay", "west_storage", 0, -6f, 0f, 90f, SurfaceId.PAINTED_STEEL),
            DoorDef("d_bay_disp", "cargo_bay", "dispatch_room", 0, 0f, -4f, 0f),
            DoorDef("d_bay_cold", "cargo_bay", "cold_dock", 0, 6f, 3f, 90f),
            DoorDef("d_f2_office", "catwalk_f2", "f2_office", 1, -2f, -5f, 90f, SurfaceId.WOOD_DOOR, locked = true),
            DoorDef("d_f2_srv", "catwalk_f2", "f2_server", 1, 4f, -6f, 90f, SurfaceId.BRUSHED_STEEL),
            DoorDef("d_f3_watch", "f3_rafters", "f3_watch", 2, 4f, -6f, 90f, SurfaceId.BRUSHED_STEEL)
        ),
        stairs = listOf(
            StairDef("s_wh_1_2", 0, 1, 9f, 5f),
            StairDef("s_wh_2_3", 1, 2, -9f, 6f)
        ),
        props = listOf(
            PropPlacement("police_cruiser", "loading_apron", 0, -9.5f, 17.5f, 25f, SurfaceId.CAR_BODY),
            PropPlacement("police_cruiser", "loading_apron", 0, 9.5f, 17.2f, -20f, SurfaceId.CAR_BODY),
            PropPlacement("swat_bearcat", "loading_apron", 0, 6.2f, 13.8f, -28f, SurfaceId.PAINTED_STEEL),
            PropPlacement("streetlamp", "loading_apron", 0, -12.8f, 19.5f, 0f, SurfaceId.BRUSHED_STEEL),
            PropPlacement("streetlamp", "loading_apron", 0, 12.8f, 19.5f, 0f, SurfaceId.BRUSHED_STEEL),
            PropPlacement("barrier", "loading_apron", 0, -3.5f, 19.8f, 0f, SurfaceId.POURED_CONCRETE),
            PropPlacement("container", "east_yard", 0, 14.5f, 2f, 0f, SurfaceId.RUSTED_METAL),
            PropPlacement("tree", "east_yard", 0, 15.2f, -7f, 0f, SurfaceId.FOLIAGE),
            PropPlacement("racks", "cargo_bay", 0, -3.5f, 2f, 0f, SurfaceId.PAINTED_STEEL),
            PropPlacement("racks", "west_storage", 0, -10f, -4f, 0f, SurfaceId.PAINTED_STEEL),
            PropPlacement("forklift", "cargo_bay", 0, 2.2f, 4f, 35f, SurfaceId.PAINTED_STEEL),
            PropPlacement("lift_car", "freight_lift", 0, 9f, -7f, 0f, SurfaceId.BRUSHED_STEEL),
            PropPlacement("desk", "dispatch_room", 0, 0f, -7.5f, 0f),
            PropPlacement("server_rack", "f2_server", 1, 8f, -6f, 0f, SurfaceId.BRUSHED_STEEL),
            PropPlacement("desk", "f2_office", 1, -7f, -5f, 0f),
            PropPlacement("pallets", "f3_rafters", 2, 0f, 2f, 0f),
            PropPlacement("light_switch_box", "west_storage", 0, -6.4f, 1.5f, 0f),
            PropPlacement("light_switch_box", "dispatch_room", 0, -1.6f, -4.4f, 0f),
            PropPlacement("light_switch_box", "catwalk_f2", 1, 7.2f, 5f, 0f)
        ),
        actors = listOf(
            ActorSpawnDef("s1", "Victor Lang", "SUSPECT", "f2_office", 1, -5f, -4f, 90f, "corvane_ar5", armored = true),
            ActorSpawnDef("s2", "Cal Reddick", "SUSPECT", "cargo_bay", 0, -1.5f, 2f, 0f, "vantor_ks9"),
            ActorSpawnDef("s3", "Troy Mackey", "SUSPECT", "catwalk_f2", 1, 1f, 3f, 180f, "harlan_mx7"),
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
        floors = 2,
        mapPinX = 0.56f,
        mapPinY = 0.42f,
        playerSpawnRoom = "corridor_7",
        playerSpawnFloor = 1,
        playerSpawnX = -6f,
        playerSpawnZ = 6f,
        ruleModule = RuleModuleType.NEGOTIATION,
        parTimeSec = 260,
        baseRewardCredits = 950,
        rooms = listOf(
            // 12-room Multi-Apartment Barricade + Ground Perimeter Street Staging
            RoomDef("street_perimeter", "Apartment Street Perimeter", 0, -14f, 6f, 14f, 16f, SurfaceId.WET_ASPHALT, SurfaceId.BRICK, 0xFF9BB4D4.toInt(), 0.45f, isOutdoor = true, connectedRoomIds = listOf("apt_foyer")),
            RoomDef("apt_foyer", "Ground Entry Foyer", 0, -10f, -2f, 4f, 6f, SurfaceId.CERAMIC_TILE, SurfaceId.PAINTED_DRYWALL, connectedRoomIds = listOf("street_perimeter", "mail_room", "stair_core")),
            RoomDef("mail_room", "Parcel & Mail Room", 0, -10f, -8f, 0f, -2f, SurfaceId.POURED_CONCRETE, SurfaceId.PAINTED_DRYWALL, connectedRoomIds = listOf("apt_foyer")),
            RoomDef("stair_core", "7th Floor Access Stair", 0, 4f, -2f, 10f, 6f, SurfaceId.POURED_CONCRETE, SurfaceId.CRACKED_STUCCO, connectedRoomIds = listOf("apt_foyer", "corridor_7")),
            RoomDef("corridor_7", "7th Floor Corridor", 1, -10f, 3f, 10f, 9f, SurfaceId.CARPET, SurfaceId.PAINTED_DRYWALL, connectedRoomIds = listOf("stair_core", "unit_7e", "unit_7f", "laundry_7")),
            RoomDef("laundry_7", "7th Floor Utility", 1, -10f, 9f, 0f, 14f, SurfaceId.POURED_CONCRETE, SurfaceId.PAINTED_DRYWALL, connectedRoomIds = listOf("corridor_7")),
            RoomDef("unit_7e", "Unit 7E Living", 1, -10f, -3f, -1f, 3f, SurfaceId.PARQUET, SurfaceId.PAINTED_DRYWALL, connectedRoomIds = listOf("corridor_7", "unit_7e_bed")),
            RoomDef("unit_7e_bed", "Unit 7E Bedroom", 1, -10f, -9f, -1f, -3f, SurfaceId.CARPET, SurfaceId.PAINTED_DRYWALL, connectedRoomIds = listOf("unit_7e")),
            RoomDef("unit_7f", "Unit 7F Living", 1, -1f, -3f, 6f, 3f, SurfaceId.PARQUET, SurfaceId.PAINTED_DRYWALL, connectedRoomIds = listOf("corridor_7", "unit_7f_kitchen", "unit_7f_study", "unit_7f_balcony")),
            RoomDef("unit_7f_kitchen", "Unit 7F Kitchen", 1, 6f, -3f, 10f, 3f, SurfaceId.CERAMIC_TILE, SurfaceId.PAINTED_DRYWALL, connectedRoomIds = listOf("unit_7f")),
            RoomDef("unit_7f_study", "Unit 7F Bedroom", 1, -1f, -9f, 6f, -3f, SurfaceId.CARPET, SurfaceId.PAINTED_DRYWALL, connectedRoomIds = listOf("unit_7f")),
            RoomDef("unit_7f_balcony", "Unit 7F Terrace", 1, 6f, -9f, 10f, -3f, SurfaceId.POURED_CONCRETE, SurfaceId.CRACKED_STUCCO, isOutdoor = true, connectedRoomIds = listOf("unit_7f"))
        ),
        doors = listOf(
            DoorDef("d_apt_front", "street_perimeter", "apt_foyer", 0, -3f, 6f, 0f, SurfaceId.SAFETY_GLASS),
            DoorDef("d_apt_stair", "apt_foyer", "stair_core", 0, 4f, 2f, 90f),
            DoorDef("d_apt_mail", "apt_foyer", "mail_room", 0, -5f, -2f, 0f),
            DoorDef("d_7_laundry", "corridor_7", "laundry_7", 1, -5f, 9f, 0f),
            DoorDef("d_7e", "corridor_7", "unit_7e", 1, -5f, 3f, 0f),
            DoorDef("d_7e_bed", "unit_7e", "unit_7e_bed", 1, -5f, -3f, 0f),
            DoorDef("d_7f", "corridor_7", "unit_7f", 1, 2.5f, 3f, 0f, surface = SurfaceId.PAINTED_STEEL, locked = true, barricaded = true),
            DoorDef("d_7f_k", "unit_7f", "unit_7f_kitchen", 1, 6f, 0f, 90f),
            DoorDef("d_7f_s", "unit_7f", "unit_7f_study", 1, 2.5f, -3f, 0f),
            DoorDef("d_7f_b", "unit_7f", "unit_7f_balcony", 1, 8f, -3f, 0f, SurfaceId.SAFETY_GLASS)
        ),
        stairs = listOf(StairDef("s_apt_stairs", 0, 1, 7f, 4.5f)),
        props = listOf(
            PropPlacement("police_cruiser", "street_perimeter", 0, -8f, 12f, 18f, SurfaceId.CAR_BODY),
            PropPlacement("police_cruiser", "street_perimeter", 0, 8f, 12f, -22f, SurfaceId.CAR_BODY),
            PropPlacement("swat_bearcat", "street_perimeter", 0, 0f, 13.5f, 90f, SurfaceId.PAINTED_STEEL),
            PropPlacement("streetlamp", "street_perimeter", 0, -12f, 14f, 0f, SurfaceId.BRUSHED_STEEL),
            PropPlacement("barrier", "street_perimeter", 0, -4f, 15f, 0f, SurfaceId.POURED_CONCRETE),
            PropPlacement("sofa", "unit_7e", 1, -6f, 0f, 0f),
            PropPlacement("bed", "unit_7e_bed", 1, -6f, -6f, 90f),
            PropPlacement("sofa", "unit_7f", 1, 2.5f, 0f, 90f),
            PropPlacement("kitchen_counter", "unit_7f_kitchen", 1, 8.2f, 0f, 0f),
            PropPlacement("tv", "unit_7f", 1, 0.5f, -1.8f, 0f),
            PropPlacement("bed", "unit_7f_study", 1, 2.5f, -6f, 90f)
        ),
        actors = listOf(
            ActorSpawnDef("s1", "Owen Pratt", "SUSPECT", "unit_7f", 1, 2.5f, -1.5f, 0f, "torque_12s", armored = true),
            ActorSpawnDef("s2", "Jamal Whitaker", "SUSPECT", "unit_7f_study", 1, 3.5f, -5f, 180f, "halvard_h40"),
            ActorSpawnDef("c1", "Civilian (7E resident)", "CIVILIAN", "unit_7e", 1, -6f, -1f, 0f),
            ActorSpawnDef("c2", "Civilian (7E resident)", "CIVILIAN", "unit_7e_bed", 1, -4f, -6f, 0f),
            ActorSpawnDef("c3", "Civilian (7E child)", "CIVILIAN", "unit_7e_bed", 1, -7f, -6f, 0f)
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
        parTimeSec = 290,
        baseRewardCredits = 1200,
        rooms = listOf(
            // 13-room Pawn & Armored Vault Complex + Street Blockade
            RoomDef("street_front", "Seabreeze Avenue", 0, -14f, 8f, 14f, 19f, SurfaceId.WET_ASPHALT, SurfaceId.BRICK, 0xFF9BB4D4.toInt(), 0.45f, isOutdoor = true, connectedRoomIds = listOf("showroom", "alley_west", "alley_east")),
            RoomDef("alley_west", "West Service Alley", 0, -14f, -14f, -10f, 8f, SurfaceId.WET_ASPHALT, SurfaceId.BRICK, 0xFF7B95B5.toInt(), 0.34f, isOutdoor = true, connectedRoomIds = listOf("street_front", "loading_garage")),
            RoomDef("alley_east", "East Bank Alley", 0, 10f, -14f, 14f, 8f, SurfaceId.WET_ASPHALT, SurfaceId.BRICK, 0xFF7B95B5.toInt(), 0.34f, isOutdoor = true, connectedRoomIds = listOf("street_front", "armored_bay")),
            RoomDef("showroom", "Pawn Showroom", 0, -10f, 1f, 4f, 8f, SurfaceId.CERAMIC_TILE, SurfaceId.PAINTED_DRYWALL, connectedRoomIds = listOf("street_front", "appraisal_bay", "hall_center"), defaultLightOn = false),
            RoomDef("appraisal_bay", "Jewelry Appraisal", 0, 4f, 1f, 10f, 8f, SurfaceId.CARPET, SurfaceId.OAK_VENEER, connectedRoomIds = listOf("showroom", "hall_center"), defaultLightOn = false),
            RoomDef("hall_center", "Security Airlock Hall", 0, -6f, -3f, 6f, 1f, SurfaceId.POURED_CONCRETE, SurfaceId.PAINTED_STEEL, connectedRoomIds = listOf("showroom", "appraisal_bay", "cctv_room", "vault_ante", "safe_storage"), defaultLightOn = false),
            RoomDef("safe_storage", "Firearms Lockup", 0, -10f, -3f, -6f, 1f, SurfaceId.BRUSHED_STEEL, SurfaceId.POURED_CONCRETE, connectedRoomIds = listOf("hall_center", "cctv_room"), defaultLightOn = false),
            RoomDef("cctv_room", "CCTV Control Room", 0, -10f, -9f, 0f, -3f, SurfaceId.CARPET, SurfaceId.PAINTED_DRYWALL, connectedRoomIds = listOf("hall_center", "safe_storage", "loading_garage"), defaultLightOn = true),
            RoomDef("vault_ante", "Vault Antechamber", 0, 0f, -7f, 10f, -3f, SurfaceId.POURED_CONCRETE, SurfaceId.PAINTED_STEEL, connectedRoomIds = listOf("hall_center", "vault", "armored_bay"), defaultLightOn = false),
            RoomDef("vault", "Reinforced Vault", 0, 0f, -12f, 10f, -7f, SurfaceId.BRUSHED_STEEL, SurfaceId.POURED_CONCRETE, connectedRoomIds = listOf("vault_ante"), defaultLightOn = false),
            RoomDef("loading_garage", "Rear Loading Garage", 0, -10f, -15f, 0f, -9f, SurfaceId.POURED_CONCRETE, SurfaceId.CRACKED_STUCCO, connectedRoomIds = listOf("alley_west", "cctv_room", "break_room"), defaultLightOn = false),
            RoomDef("break_room", "Staff Break Room", 0, 0f, -15f, 6f, -12f, SurfaceId.CERAMIC_TILE, SurfaceId.PAINTED_DRYWALL, connectedRoomIds = listOf("loading_garage"), defaultLightOn = false),
            RoomDef("armored_bay", "Armored Truck Bay", 0, 6f, -15f, 10f, -7f, SurfaceId.POURED_CONCRETE, SurfaceId.PAINTED_STEEL, connectedRoomIds = listOf("alley_east", "vault_ante"), defaultLightOn = false)
        ),
        doors = listOf(
            DoorDef("d_street", "street_front", "showroom", 0, -3f, 8f, 0f, SurfaceId.SAFETY_GLASS),
            DoorDef("d_show_app", "showroom", "appraisal_bay", 0, 4f, 4.5f, 90f),
            DoorDef("d_show_hall", "showroom", "hall_center", 0, -2f, 1f, 0f),
            DoorDef("d_hall_lockup", "hall_center", "safe_storage", 0, -6f, -1f, 90f, SurfaceId.BRUSHED_STEEL, locked = true, hasTripwireTrap = true),
            DoorDef("d_cctv", "hall_center", "cctv_room", 0, -3f, -3f, 0f),
            DoorDef("d_vault_ante", "hall_center", "vault_ante", 0, 3f, -3f, 0f, surface = SurfaceId.PAINTED_STEEL, hasTripwireTrap = true),
            DoorDef("d_vault", "vault_ante", "vault", 0, 5f, -7f, 0f, surface = SurfaceId.BRUSHED_STEEL, locked = true),
            DoorDef("d_cctv_gar", "cctv_room", "loading_garage", 0, -5f, -9f, 0f),
            DoorDef("d_gar_brk", "loading_garage", "break_room", 0, 0f, -13.5f, 90f)
        ),
        stairs = emptyList(),
        props = listOf(
            PropPlacement("police_cruiser", "street_front", 0, -9f, 15.5f, 20f, SurfaceId.CAR_BODY),
            PropPlacement("police_cruiser", "street_front", 0, 9f, 15.5f, -20f, SurfaceId.CAR_BODY),
            PropPlacement("swat_bearcat", "street_front", 0, 5.5f, 11.8f, -30f, SurfaceId.PAINTED_STEEL),
            PropPlacement("streetlamp", "street_front", 0, -12.5f, 17.5f, 0f, SurfaceId.BRUSHED_STEEL),
            PropPlacement("streetlamp", "street_front", 0, 12.5f, 17.5f, 0f, SurfaceId.BRUSHED_STEEL),
            PropPlacement("barrier", "street_front", 0, 0f, 17.8f, 0f, SurfaceId.POURED_CONCRETE),
            PropPlacement("tree", "alley_west", 0, -12f, 2f, 0f, SurfaceId.FOLIAGE),
            PropPlacement("fence_panel", "alley_east", 0, 13.6f, -4f, 90f, SurfaceId.RUSTED_METAL),
            PropPlacement("shelves", "showroom", 0, -6.5f, 4.5f, 0f, SurfaceId.SAFETY_GLASS),
            PropPlacement("shelves", "appraisal_bay", 0, 7f, 4.5f, 0f, SurfaceId.SAFETY_GLASS),
            PropPlacement("monitors", "cctv_room", 0, -7f, -6f, 0f),
            PropPlacement("money_bundles", "vault", 0, 5f, -10f, 0f),
            PropPlacement("light_switch_box", "showroom", 0, -1.2f, 7.6f, 0f),
            PropPlacement("light_switch_box", "vault_ante", 0, 1.5f, -3.4f, 0f)
        ),
        actors = listOf(
            ActorSpawnDef("s1", "Kyle Sorensen", "SUSPECT", "vault", 0, 5f, -9f, 0f, "ridgemont_rc16", armored = true),
            ActorSpawnDef("s2", "Dean Ruiz", "SUSPECT", "showroom", 0, -2f, 3f, 180f, "ironside_45"),
            ActorSpawnDef("s3", "Unknown female", "SUSPECT", "cctv_room", 0, -5f, -5f, 0f, "vantor_ks9", isLookout = true),
            ActorSpawnDef("b1", "Civilian (clerk)", "BLEEDING_CIV", "showroom", 0, -7f, 5f, 0f),
            ActorSpawnDef("b2", "Civilian (guard)", "BLEEDING_CIV", "appraisal_bay", 0, 7f, 5f, 0f),
            ActorSpawnDef("b3", "Civilian (clerk)", "BLEEDING_CIV", "cctv_room", 0, -2f, -6f, 0f),
            ActorSpawnDef("b4", "Civilian (manager)", "BLEEDING_CIV", "vault", 0, 8f, -9f, 0f)
        ),
        evidence = listOf(
            EvidenceSpawnDef("ev1", "Vault Drill Log", "vault", 0, 3f, -10.5f)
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
        parTimeSec = 280,
        baseRewardCredits = 1450,
        rooms = listOf(
            // 13-room High-Rise Hotel Warrant Wing + Ground Plaza Cruisers
            RoomDef("hotel_plaza", "Grand Plaza Entrance", 0, -14f, 10f, 14f, 19f, SurfaceId.WET_ASPHALT, SurfaceId.CRACKED_STUCCO, 0xFF9BB4D4.toInt(), 0.48f, isOutdoor = true, warrantAuthorized = true, connectedRoomIds = listOf("hotel_desk")),
            RoomDef("hotel_desk", "Floor 1 Reception", 0, -10f, 0f, 10f, 10f, SurfaceId.SLATE_TILE, SurfaceId.OAK_VENEER, warrantAuthorized = true, connectedRoomIds = listOf("hotel_plaza", "concierge_back", "service_corridor")),
            RoomDef("concierge_back", "Floor 1 Luggage Vault", 0, -10f, -8f, 10f, 0f, SurfaceId.CARPET, SurfaceId.PAINTED_DRYWALL, warrantAuthorized = true, connectedRoomIds = listOf("hotel_desk")),
            RoomDef("service_corridor", "Floor 8 Service Corridor", 1, -12f, 1f, 12f, 8f, SurfaceId.CARPET, SurfaceId.PAINTED_DRYWALL, warrantAuthorized = true, connectedRoomIds = listOf("hotel_desk", "linen_pantry", "room_810", "room_811", "room_812", "suite_814")),
            RoomDef("linen_pantry", "Floor 8 Linen Pantry", 1, -12f, 8f, 0f, 13f, SurfaceId.CERAMIC_TILE, SurfaceId.PAINTED_DRYWALL, warrantAuthorized = true, connectedRoomIds = listOf("service_corridor")),
            RoomDef("room_810", "Room 810 (Restricted)", 1, -12f, -6f, -4f, 1f, SurfaceId.CARPET, SurfaceId.PAINTED_DRYWALL, warrantAuthorized = false, connectedRoomIds = listOf("service_corridor", "bath_810")),
            RoomDef("bath_810", "Bath 810 (Restricted)", 1, -12f, -10f, -4f, -6f, SurfaceId.CERAMIC_TILE, SurfaceId.PAINTED_DRYWALL, warrantAuthorized = false, connectedRoomIds = listOf("room_810")),
            RoomDef("room_811", "Room 811 (Restricted)", 1, -4f, -6f, 3f, 1f, SurfaceId.CARPET, SurfaceId.PAINTED_DRYWALL, warrantAuthorized = false, connectedRoomIds = listOf("service_corridor", "bath_811")),
            RoomDef("bath_811", "Bath 811 (Restricted)", 1, -4f, -10f, 3f, -6f, SurfaceId.CERAMIC_TILE, SurfaceId.PAINTED_DRYWALL, warrantAuthorized = false, connectedRoomIds = listOf("room_811")),
            RoomDef("room_812", "Room 812 (Warrant Target)", 1, 3f, -6f, 10f, 1f, SurfaceId.CARPET, SurfaceId.PAINTED_DRYWALL, warrantAuthorized = true, connectedRoomIds = listOf("service_corridor", "bath_812", "suite_814")),
            RoomDef("bath_812", "Bath 812 (Warrant Target)", 1, 3f, -10f, 10f, -6f, SurfaceId.CERAMIC_TILE, SurfaceId.PAINTED_DRYWALL, warrantAuthorized = true, connectedRoomIds = listOf("room_812")),
            RoomDef("suite_814", "Suite 814 Study (Restricted)", 1, 10f, -10f, 16f, 1f, SurfaceId.PARQUET, SurfaceId.OAK_VENEER, warrantAuthorized = false, connectedRoomIds = listOf("service_corridor", "room_812"))
        ),
        doors = listOf(
            DoorDef("d_plaza", "hotel_plaza", "hotel_desk", 0, 0f, 10f, 0f, SurfaceId.SAFETY_GLASS),
            DoorDef("d_pantry", "service_corridor", "linen_pantry", 1, -6f, 8f, 0f),
            DoorDef("d_810", "service_corridor", "room_810", 1, -8f, 1f, 0f),
            DoorDef("d_810b", "room_810", "bath_810", 1, -8f, -6f, 0f),
            DoorDef("d_811", "service_corridor", "room_811", 1, -0.5f, 1f, 0f),
            DoorDef("d_811b", "room_811", "bath_811", 1, -0.5f, -6f, 0f),
            DoorDef("d_812", "service_corridor", "room_812", 1, 6.5f, 1f, 0f, locked = true, requiresMasterKey = true, hasTripwireTrap = true),
            DoorDef("d_812b", "room_812", "bath_812", 1, 6.5f, -6f, 0f),
            DoorDef("d_814", "service_corridor", "suite_814", 1, 11f, 1f, 0f)
        ),
        stairs = listOf(StairDef("s_hotel", 0, 1, -8f, 4f)),
        props = listOf(
            PropPlacement("police_cruiser", "hotel_plaza", 0, -8f, 15.5f, 12f, SurfaceId.CAR_BODY),
            PropPlacement("police_cruiser", "hotel_plaza", 0, 8f, 15.5f, -15f, SurfaceId.CAR_BODY),
            PropPlacement("swat_bearcat", "hotel_plaza", 0, 0f, 16.5f, 90f, SurfaceId.PAINTED_STEEL),
            PropPlacement("streetlamp", "hotel_plaza", 0, -12f, 17f, 0f, SurfaceId.BRUSHED_STEEL),
            PropPlacement("desk", "hotel_desk", 0, 0f, 5f, 0f),
            PropPlacement("bed", "room_810", 1, -8f, -3f, 0f),
            PropPlacement("bed", "room_811", 1, 0f, -3f, 0f),
            PropPlacement("bed", "room_812", 1, 6.5f, -3f, 0f),
            PropPlacement("desk", "room_812", 1, 8.5f, -1.5f, 90f),
            PropPlacement("sofa", "suite_814", 1, 13f, -5f, 0f)
        ),
        actors = listOf(
            ActorSpawnDef("s1", "Elliot Brandt", "SUSPECT", "room_812", 1, 6.5f, -2.5f, 0f, "corvane_pm40", armored = true, isHvt = true),
            ActorSpawnDef("k1", "Renee Dalton (night supervisor)", "KEYHOLDER", "service_corridor", 1, -2f, 4f, 90f),
            ActorSpawnDef("c1", "Civilian (Room 810 guest)", "CIVILIAN", "room_810", 1, -6f, -3f, 0f),
            ActorSpawnDef("c2", "Civilian (Room 811 guest)", "CIVILIAN", "room_811", 1, 0f, -3f, 0f)
        ),
        evidence = listOf(
            EvidenceSpawnDef("ev1", "Encrypted Drive", "room_812", 1, 8.5f, -1.5f)
        ),
        objectives = listOf(
            ObjectiveDef("obj_warrant", "m05_obj_warrant", "WARRANT", 1),
            ObjectiveDef("obj_key", "m05_obj_key", "KEY", 1),
            ObjectiveDef("obj_target", "m05_obj_target", "CLEAR_SUSPECTS", 1)
        )
    )
}
