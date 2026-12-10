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
        floors = 2,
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
            // 13-room Pier Cold-Storage Cannery + Staging Lot
            RoomDef("pier_apron", "Pier 9 Entry", 0, -14f, 9f, 14f, 20f, SurfaceId.WET_ASPHALT, SurfaceId.RUSTED_METAL, 0xFFB8A28E.toInt(), 0.50f, isOutdoor = true, connectedRoomIds = listOf("sorting_hall", "dock_office", "west_quayside")),
            RoomDef("west_quayside", "West Quayside Alley", 0, -14f, -12f, -10f, 9f, SurfaceId.WET_ASPHALT, SurfaceId.RUSTED_METAL, 0xFF9FB0C8.toInt(), 0.42f, isOutdoor = true, connectedRoomIds = listOf("pier_apron", "freezer_a")),
            RoomDef("dock_office", "Harbor Master Office", 0, 8f, 0f, 14f, 9f, SurfaceId.CARPET, SurfaceId.PAINTED_DRYWALL, connectedRoomIds = listOf("pier_apron", "sorting_hall", "freezer_b")),
            RoomDef("sorting_hall", "Ice Sorting Hall", 0, -10f, 0f, 8f, 9f, SurfaceId.POURED_CONCRETE, SurfaceId.PAINTED_STEEL, 0xFFB8D4FF.toInt(), 0.62f, connectedRoomIds = listOf("pier_apron", "dock_office", "freezer_a", "freezer_b", "upper_catwalk")),
            RoomDef("freezer_a", "Cold Storage West", 0, -10f, -10f, 0f, 0f, SurfaceId.BRUSHED_STEEL, SurfaceId.PAINTED_STEEL, 0xFF9AC5F4.toInt(), 0.55f, connectedRoomIds = listOf("west_quayside", "sorting_hall", "ice_plant")),
            RoomDef("freezer_b", "Cold Storage East", 0, 0f, -10f, 12f, 0f, SurfaceId.BRUSHED_STEEL, SurfaceId.PAINTED_STEEL, 0xFF9AC5F4.toInt(), 0.55f, connectedRoomIds = listOf("sorting_hall", "dock_office", "brine_tank")),
            RoomDef("ice_plant", "Compressor Room", 0, -10f, -16f, 0f, -10f, SurfaceId.POURED_CONCRETE, SurfaceId.RUSTED_METAL, connectedRoomIds = listOf("freezer_a", "brine_tank")),
            RoomDef("brine_tank", "Brine Filtration", 0, 0f, -16f, 12f, -10f, SurfaceId.POURED_CONCRETE, SurfaceId.PAINTED_STEEL, connectedRoomIds = listOf("freezer_b", "ice_plant")),
            RoomDef("upper_catwalk", "Upper Pipe Catwalk", 1, -10f, 0f, 12f, 9f, SurfaceId.BRUSHED_STEEL, SurfaceId.PAINTED_STEEL, connectedRoomIds = listOf("sorting_hall", "lab_loft", "valve_loft")),
            RoomDef("lab_loft", "Upper Quality Lab", 1, -10f, -10f, 0f, 0f, SurfaceId.CERAMIC_TILE, SurfaceId.PAINTED_DRYWALL, connectedRoomIds = listOf("upper_catwalk")),
            RoomDef("valve_loft", "Upper Valve Deck", 1, 0f, -10f, 12f, 0f, SurfaceId.BRUSHED_STEEL, SurfaceId.PAINTED_STEEL, connectedRoomIds = listOf("upper_catwalk", "roof_vent")),
            RoomDef("roof_vent", "Canopy Vent Platform", 1, -6f, -16f, 12f, -10f, SurfaceId.POURED_CONCRETE, SurfaceId.RUSTED_METAL, isOutdoor = true, connectedRoomIds = listOf("valve_loft"))
        ),
        doors = listOf(
            DoorDef("d_pier_sort", "pier_apron", "sorting_hall", 0, -1f, 9f, 0f, SurfaceId.PAINTED_STEEL),
            DoorDef("d_pier_office", "pier_apron", "dock_office", 0, 11f, 9f, 0f),
            DoorDef("d_sort_fa", "sorting_hall", "freezer_a", 0, -5f, 0f, 0f, SurfaceId.BRUSHED_STEEL),
            DoorDef("d_sort_fb", "sorting_hall", "freezer_b", 0, 5f, 0f, 0f, SurfaceId.BRUSHED_STEEL, locked = true, hasTripwireTrap = true),
            DoorDef("d_fa_ice", "freezer_a", "ice_plant", 0, -5f, -10f, 0f, SurfaceId.PAINTED_STEEL),
            DoorDef("d_fb_brine", "freezer_b", "brine_tank", 0, 6f, -10f, 0f, SurfaceId.PAINTED_STEEL),
            DoorDef("d_up_lab", "upper_catwalk", "lab_loft", 1, -5f, 0f, 0f),
            DoorDef("d_up_valve", "upper_catwalk", "valve_loft", 1, 6f, 0f, 0f, hasTripwireTrap = true)
        ),
        stairs = listOf(StairDef("s_pier_loft", 0, 1, -8f, 4.5f)),
        props = listOf(
            PropPlacement("police_cruiser", "pier_apron", 0, -9f, 16.8f, 20f, SurfaceId.CAR_BODY),
            PropPlacement("police_cruiser", "pier_apron", 0, 9f, 16.5f, -24f, SurfaceId.CAR_BODY),
            PropPlacement("swat_bearcat", "pier_apron", 0, 5.8f, 13.0f, -35f, SurfaceId.PAINTED_STEEL),
            PropPlacement("streetlamp", "pier_apron", 0, -12.5f, 18.5f, 0f, SurfaceId.BRUSHED_STEEL),
            PropPlacement("barrier", "pier_apron", 0, -3f, 19f, 0f, SurfaceId.POURED_CONCRETE),
            PropPlacement("pallets", "sorting_hall", 0, 3f, 4f, 0f),
            PropPlacement("barrels", "freezer_a", 0, -6f, -5f, 0f, SurfaceId.PAINTED_STEEL),
            PropPlacement("pallets", "freezer_b", 0, 6f, -6f, 0f),
            PropPlacement("crates", "freezer_b", 0, 9f, -4f, 0f),
            PropPlacement("desk", "dock_office", 0, 11f, 4f, 0f)
        ),
        actors = listOf(
            ActorSpawnDef("s1", "Hector Duarte", "SUSPECT", "freezer_b", 0, 5f, -4f, 0f, "halvard_hx556", armored = true, isBomber = true),
            ActorSpawnDef("s2", "Unknown male", "SUSPECT", "sorting_hall", 0, -3f, 3f, 0f, "sallow_sp308"),
            ActorSpawnDef("s3", "Unknown male", "SUSPECT", "freezer_a", 0, -5f, -4f, 0f, "brennan_bv12"),
            ActorSpawnDef("h1", "Rafael Soto", "HOSTAGE", "freezer_a", 0, -8f, -7f, 0f)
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
        playerSpawnRoom = "club_alley",
        playerSpawnFloor = 0,
        playerSpawnX = 0f,
        playerSpawnZ = 16.5f,
        ruleModule = RuleModuleType.CROWD_PANIC,
        parTimeSec = 310,
        baseRewardCredits = 2200,
        rooms = listOf(
            // 13-room Nightclub Multi-Wing + Exterior Velvet Rope Staging
            RoomDef("club_alley", "Club Street Staging", 0, -14f, 14f, 14f, 22f, SurfaceId.WET_ASPHALT, SurfaceId.BRICK, 0xFF8AA8CC.toInt(), 0.40f, isOutdoor = true, connectedRoomIds = listOf("club_foyer")),
            RoomDef("club_foyer", "Club Entrance Foyer", 0, -8f, 8f, 8f, 14f, SurfaceId.GLOSSY_LACQUER, SurfaceId.PAINTED_DRYWALL, 0xFFD99B26.toInt(), 0.45f, connectedRoomIds = listOf("club_alley", "coat_check", "dance_floor"), defaultLightOn = true),
            RoomDef("coat_check", "Coat Check", 0, 8f, 8f, 14f, 14f, SurfaceId.CARPET, SurfaceId.QUILTED_LEATHER, connectedRoomIds = listOf("club_foyer", "east_bar"), defaultLightOn = false),
            RoomDef("dance_floor", "Main Dance Floor & Booths", 0, -8f, -6f, 6f, 8f, SurfaceId.GLOSSY_LACQUER, SurfaceId.QUILTED_LEATHER, 0xFF9C7AA8.toInt(), 0.36f, connectedRoomIds = listOf("club_foyer", "west_lounge", "east_bar", "dj_stage", "vip_landing"), defaultLightOn = true),
            RoomDef("west_lounge", "West Booth Alcove", 0, -14f, -6f, -8f, 8f, SurfaceId.CARPET, SurfaceId.QUILTED_LEATHER, connectedRoomIds = listOf("dance_floor"), defaultLightOn = false),
            RoomDef("east_bar", "East Service Bar", 0, 6f, -6f, 14f, 8f, SurfaceId.CERAMIC_TILE, SurfaceId.OAK_VENEER, connectedRoomIds = listOf("coat_check", "dance_floor", "liquor_vault"), defaultLightOn = false),
            RoomDef("dj_stage", "DJ Booth", 0, -4f, -12f, 4f, -6f, SurfaceId.BRUSHED_STEEL, SurfaceId.GLOSSY_LACQUER, 0xFF6BA6D9.toInt(), 0.50f, connectedRoomIds = listOf("dance_floor", "backstage"), defaultLightOn = true),
            RoomDef("backstage", "Green Room", 0, -14f, -12f, -4f, -6f, SurfaceId.CARPET, SurfaceId.PAINTED_DRYWALL, connectedRoomIds = listOf("dj_stage"), defaultLightOn = false),
            RoomDef("liquor_vault", "Cellar Storage", 0, 4f, -12f, 14f, -6f, SurfaceId.POURED_CONCRETE, SurfaceId.BRICK, connectedRoomIds = listOf("east_bar"), defaultLightOn = false),
            RoomDef("vip_landing", "VIP Stair Landing", 1, -12f, 4f, -5f, 8f, SurfaceId.CARPET, SurfaceId.QUILTED_LEATHER, 0xFFD99B26.toInt(), 0.44f, connectedRoomIds = listOf("dance_floor", "vip_lounge"), defaultLightOn = true),
            RoomDef("vip_lounge", "Upper VIP Lounge", 1, -12f, -10f, 6f, 4f, SurfaceId.CARPET, SurfaceId.QUILTED_LEATHER, 0xFFD99B26.toInt(), 0.42f, connectedRoomIds = listOf("vip_landing", "promoter_office", "sky_terrace"), defaultLightOn = false),
            RoomDef("promoter_office", "Promoter Office", 1, 6f, -10f, 14f, 0f, SurfaceId.OAK_VENEER, SurfaceId.PAINTED_DRYWALL, connectedRoomIds = listOf("vip_lounge"), defaultLightOn = false),
            RoomDef("sky_terrace", "Upper Open Terrace", 1, 6f, 0f, 14f, 8f, SurfaceId.POURED_CONCRETE, SurfaceId.BRICK, isOutdoor = true, connectedRoomIds = listOf("vip_lounge"))
        ),
        doors = listOf(
            DoorDef("d_street_foyer", "club_alley", "club_foyer", 0, 0f, 14f, 0f, SurfaceId.PAINTED_STEEL),
            DoorDef("d_foyer", "club_foyer", "dance_floor", 0, 0f, 8f, 0f),
            DoorDef("d_foyer_coat", "club_foyer", "coat_check", 0, 8f, 11f, 90f),
            DoorDef("d_bar_vault", "east_bar", "liquor_vault", 0, 9f, -6f, 0f, hasTripwireTrap = true),
            DoorDef("d_dj_back", "dj_stage", "backstage", 0, -4f, -9f, 90f),
            DoorDef("d_vip", "vip_landing", "vip_lounge", 1, -8f, 4f, 0f, hasTripwireTrap = true),
            DoorDef("d_vip_off", "vip_lounge", "promoter_office", 1, 6f, -5f, 90f, locked = true)
        ),
        stairs = listOf(StairDef("s_club", 0, 1, -6.5f, 5f)),
        props = listOf(
            PropPlacement("police_cruiser", "club_alley", 0, -8.5f, 18.8f, 16f, SurfaceId.CAR_BODY),
            PropPlacement("police_cruiser", "club_alley", 0, 8.5f, 18.8f, -18f, SurfaceId.CAR_BODY),
            PropPlacement("swat_bearcat", "club_alley", 0, 5.2f, 16.0f, -25f, SurfaceId.PAINTED_STEEL),
            PropPlacement("streetlamp", "club_alley", 0, -12.5f, 20.5f, 0f, SurfaceId.BRUSHED_STEEL),
            PropPlacement("barrier", "club_alley", 0, 0f, 20.8f, 0f, SurfaceId.POURED_CONCRETE),
            PropPlacement("dj_booth", "dj_stage", 0, 0f, -8.5f, 0f, SurfaceId.GLOSSY_LACQUER),
            PropPlacement("bar_counter", "east_bar", 0, 8f, 0f, 90f, SurfaceId.OAK_VENEER),
            PropPlacement("bar_stool", "east_bar", 0, 6.8f, 0f, 0f),
            PropPlacement("sofa", "dance_floor", 0, 3f, -2f, 90f, SurfaceId.QUILTED_LEATHER),
            PropPlacement("sofa", "vip_lounge", 1, 2f, -4f, 0f, SurfaceId.QUILTED_LEATHER),
            PropPlacement("speakers", "dj_stage", 0, -3f, -7.5f, 0f),
            PropPlacement("light_switch_box", "vip_lounge", 1, -6.2f, 3.6f, 0f),
            PropPlacement("light_switch_box", "east_bar", 0, 6.4f, 4f, 0f)
        ),
        actors = buildList {
            add(ActorSpawnDef("s1", "Jorge Salinas", "SUSPECT", "vip_lounge", 1, 3f, -3f, 0f, "corvane_pm40", armored = true))
            add(ActorSpawnDef("s2", "Trent Mayfield", "SUSPECT", "dj_stage", 0, 0f, -7.5f, 0f, "ridgemont_rc16"))
            add(ActorSpawnDef("s3", "Mia Kessler", "SUSPECT", "dance_floor", 0, 4f, 1f, 180f, "halvard_h40"))
            add(ActorSpawnDef("s4", "Unknown male", "SUSPECT", "vip_lounge", 1, -4f, -5f, 0f, "vantor_ks9"))
            for (i in 1..14) {
                val room = if (i <= 10) "dance_floor" else "vip_lounge"
                val fl = if (i <= 10) 0 else 1
                val px = -5f + ((i * 2.1f) % 10f)
                val pz = -3f + ((i * 1.7f) % 7f)
                add(ActorSpawnDef("c$i", "Civilian (patron)", "CIVILIAN", room, fl, px, pz, (i * 35f) % 360f))
            }
        },
        evidence = listOf(
            EvidenceSpawnDef("ev1", "VIP Ledger", "vip_lounge", 1, 4f, -5f)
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
        parTimeSec = 330,
        baseRewardCredits = 2500,
        rooms = listOf(
            // 12-room Cliffside Villa Compound + Courtyard Staging
            RoomDef("front_gate", "Villa Front Gate", 0, -14f, 9f, 14f, 20f, SurfaceId.WET_ASPHALT, SurfaceId.CRACKED_STUCCO, 0xFF9BB4D4.toInt(), 0.40f, isOutdoor = true, connectedRoomIds = listOf("west_garden", "villa_hall", "pool_house")),
            RoomDef("west_garden", "West Cypress Garden", 0, -16f, -6f, -12f, 9f, SurfaceId.FOLIAGE, SurfaceId.CRACKED_STUCCO, 0xFF7B95B5.toInt(), 0.34f, isOutdoor = true, connectedRoomIds = listOf("front_gate", "villa_hall")),
            RoomDef("villa_hall", "Main Villa Hall", 0, -12f, 0f, 4f, 9f, SurfaceId.PARQUET, SurfaceId.PAINTED_DRYWALL, connectedRoomIds = listOf("front_gate", "west_garden", "dining_salon", "gallery", "wine_cellar"), defaultLightOn = false),
            RoomDef("dining_salon", "Formal Dining Salon", 0, -12f, -7f, -4f, 0f, SurfaceId.PARQUET, SurfaceId.OAK_VENEER, connectedRoomIds = listOf("villa_hall", "kitchen_villa"), defaultLightOn = false),
            RoomDef("kitchen_villa", "Villa Kitchen", 0, -4f, -7f, 4f, 0f, SurfaceId.CERAMIC_TILE, SurfaceId.PAINTED_DRYWALL, connectedRoomIds = listOf("dining_salon", "gallery"), defaultLightOn = false),
            RoomDef("pool_house", "Pool House Patio", 0, 4f, 0f, 12f, 9f, SurfaceId.CERAMIC_TILE, SurfaceId.CRACKED_STUCCO, isOutdoor = true, connectedRoomIds = listOf("front_gate", "gallery", "cabana")),
            RoomDef("cabana", "Pool Cabana", 0, 4f, -7f, 12f, 0f, SurfaceId.WOOD_LAMINATE, SurfaceId.CRACKED_STUCCO, connectedRoomIds = listOf("pool_house"), defaultLightOn = false),
            RoomDef("gallery", "North Cloister Hall", 0, -4f, -11f, 8f, -7f, SurfaceId.SLATE_TILE, SurfaceId.BRICK, connectedRoomIds = listOf("villa_hall", "kitchen_villa", "pool_house"), defaultLightOn = false),
            RoomDef("wine_cellar", "Wine Tasting Vault", 1, -12f, -6f, 2f, 4f, SurfaceId.BRICK, SurfaceId.BRICK, 0xFFFFD9A8.toInt(), 0.35f, connectedRoomIds = listOf("villa_hall", "upper_gallery", "safe_study"), defaultLightOn = true),
            RoomDef("upper_gallery", "Upper Loggia", 1, -12f, 4f, 8f, 9f, SurfaceId.PARQUET, SurfaceId.OAK_VENEER, connectedRoomIds = listOf("wine_cellar", "master_suite"), defaultLightOn = false),
            RoomDef("safe_study", "Hidden Ledger Study", 1, 2f, -6f, 8f, 4f, SurfaceId.OAK_VENEER, SurfaceId.PAINTED_DRYWALL, connectedRoomIds = listOf("wine_cellar", "master_suite"), defaultLightOn = false),
            RoomDef("master_suite", "Master Suite", 1, 8f, -6f, 14f, 6f, SurfaceId.CARPET, SurfaceId.PAINTED_DRYWALL, connectedRoomIds = listOf("upper_gallery", "safe_study"), defaultLightOn = false)
        ),
        doors = listOf(
            DoorDef("d_gate", "front_gate", "villa_hall", 0, -4f, 9f, 0f, SurfaceId.OAK_VENEER),
            DoorDef("d_pool", "front_gate", "pool_house", 0, 8f, 9f, 0f, SurfaceId.SAFETY_GLASS),
            DoorDef("d_villa_din", "villa_hall", "dining_salon", 0, -8f, 0f, 0f),
            DoorDef("d_pool_cab", "pool_house", "cabana", 0, 8f, 0f, 0f, hasTripwireTrap = true),
            DoorDef("d_cellar", "villa_hall", "wine_cellar", 1, -5f, 4f, 0f, SurfaceId.WOOD_DOOR, locked = true, hasTripwireTrap = true),
            DoorDef("d_cellar_study", "wine_cellar", "safe_study", 1, 2f, -1f, 90f),
            DoorDef("d_study_master", "safe_study", "master_suite", 1, 8f, -1f, 90f)
        ),
        stairs = listOf(StairDef("s_villa", 0, 1, -9f, 2f)),
        props = listOf(
            PropPlacement("police_cruiser", "front_gate", 0, -9f, 17f, 18f, SurfaceId.CAR_BODY),
            PropPlacement("police_cruiser", "front_gate", 0, 9f, 17f, -18f, SurfaceId.CAR_BODY),
            PropPlacement("swat_bearcat", "front_gate", 0, 5.5f, 13.5f, -25f, SurfaceId.PAINTED_STEEL),
            PropPlacement("tree", "west_garden", 0, -14f, 2f, 0f, SurfaceId.FOLIAGE),
            PropPlacement("streetlamp", "front_gate", 0, -12.5f, 18.5f, 0f, SurfaceId.BRUSHED_STEEL),
            PropPlacement("pool_furniture", "pool_house", 0, 8f, 3f, 0f),
            PropPlacement("sofa", "villa_hall", 0, -4f, 3f, 0f),
            PropPlacement("racks", "wine_cellar", 1, -6f, -2f, 0f, SurfaceId.OAK_VENEER),
            PropPlacement("bottles", "wine_cellar", 1, -4f, -2f, 0f),
            PropPlacement("light_switch_box", "villa_hall", 0, -2.5f, 8.6f, 0f),
            PropPlacement("light_switch_box", "dining_salon", 0, -6.5f, -0.4f, 0f)
        ),
        actors = listOf(
            ActorSpawnDef("s1", "Unknown male", "SUSPECT", "villa_hall", 0, -3f, 1.5f, 0f, "quarrel_q338", armored = true),
            ActorSpawnDef("s2", "Unknown male", "SUSPECT", "pool_house", 0, 8f, 1.5f, 180f, "halvard_hx556"),
            ActorSpawnDef("s3", "Unknown male", "SUSPECT", "wine_cellar", 1, -4f, 0f, 0f, "corvane_pm40"),
            ActorSpawnDef("w1", "Clara Benton", "WITNESS", "wine_cellar", 1, -8f, -3f, 0f)
        ),
        evidence = listOf(
            EvidenceSpawnDef("ev1", "Financial Ledger", "villa_hall", 0, -8f, 1f)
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
            // 13-room 4-Deck Liner + Dockside Staging Pier
            RoomDef("marina_pier", "Deck 0 - Dockside Staging Pier", 0, -14f, 10f, 14f, 20f, SurfaceId.WET_ASPHALT, SurfaceId.RUSTED_METAL, 0xFF8AA8CC.toInt(), 0.45f, isOutdoor = true, connectedRoomIds = listOf("engine_room")),
            RoomDef("engine_room", "Deck 0 - Engine Room", 0, -10f, -4f, 10f, 8f, SurfaceId.BRUSHED_STEEL, SurfaceId.PAINTED_STEEL, 0xFFD99B26.toInt(), 0.45f, connectedRoomIds = listOf("marina_pier", "turbine_room", "deck1_landing"), defaultLightOn = true),
            RoomDef("turbine_room", "Deck 0 - Turbine Control", 0, -10f, -10f, 10f, -4f, SurfaceId.BRUSHED_STEEL, SurfaceId.PAINTED_STEEL, connectedRoomIds = listOf("engine_room"), defaultLightOn = false),
            RoomDef("gangway", "Deck 1 - Marina Gangway", 1, -12f, 8f, 12f, 17f, SurfaceId.PAINTED_STEEL, SurfaceId.PAINTED_STEEL, 0xFF9BB4D4.toInt(), 0.48f, isOutdoor = true, connectedRoomIds = listOf("deck1_landing")),
            RoomDef("deck1_landing", "Deck 1 - Companionway", 1, -10f, 0f, 10f, 8f, SurfaceId.PAINTED_STEEL, SurfaceId.PAINTED_STEEL, 0xFF9BB4D4.toInt(), 0.48f, connectedRoomIds = listOf("gangway", "engine_room", "crew_mess", "crew_berth", "ballroom"), defaultLightOn = false),
            RoomDef("crew_mess", "Deck 1 - Crew Mess", 1, -10f, -8f, 0f, 0f, SurfaceId.CERAMIC_TILE, SurfaceId.PAINTED_STEEL, connectedRoomIds = listOf("deck1_landing"), defaultLightOn = false),
            RoomDef("crew_berth", "Deck 1 - Crew Quarters", 1, 0f, -8f, 10f, 0f, SurfaceId.CARPET, SurfaceId.PAINTED_STEEL, connectedRoomIds = listOf("deck1_landing"), defaultLightOn = false),
            RoomDef("ballroom", "Deck 2 - Main Ballroom", 2, -12f, -10f, 12f, 10f, SurfaceId.PARQUET, SurfaceId.OAK_VENEER, connectedRoomIds = listOf("deck1_landing", "galley_deck2", "promenade_port", "bridge_deck"), defaultLightOn = true),
            RoomDef("galley_deck2", "Deck 2 - Ship Galley", 2, -12f, -16f, 0f, -10f, SurfaceId.CERAMIC_TILE, SurfaceId.BRUSHED_STEEL, connectedRoomIds = listOf("ballroom"), defaultLightOn = false),
            RoomDef("promenade_port", "Deck 2 - Port Promenade", 2, -16f, -10f, -12f, 10f, SurfaceId.PAINTED_STEEL, SurfaceId.PAINTED_STEEL, isOutdoor = true, connectedRoomIds = listOf("ballroom")),
            RoomDef("bridge_deck", "Deck 3 - Navigation Bridge", 3, -8f, -8f, 8f, 4f, SurfaceId.CARPET, SurfaceId.PAINTED_STEEL, connectedRoomIds = listOf("ballroom", "radio_deck", "chart_room"), defaultLightOn = false),
            RoomDef("radio_deck", "Deck 3 - Radio Shack", 3, -8f, -12f, 0f, -8f, SurfaceId.BRUSHED_STEEL, SurfaceId.PAINTED_STEEL, connectedRoomIds = listOf("bridge_deck"), defaultLightOn = false),
            RoomDef("chart_room", "Deck 3 - Chart Room", 3, 0f, -12f, 8f, -8f, SurfaceId.CARPET, SurfaceId.OAK_VENEER, connectedRoomIds = listOf("bridge_deck"), defaultLightOn = false)
        ),
        doors = listOf(
            DoorDef("d_wt_eng", "gangway", "deck1_landing", 1, 0f, 8f, 0f, surface = SurfaceId.BRUSHED_STEEL),
            DoorDef("d_d1_mess", "deck1_landing", "crew_mess", 1, -5f, 0f, 0f, surface = SurfaceId.PAINTED_STEEL),
            DoorDef("d_d1_berth", "deck1_landing", "crew_berth", 1, 5f, 0f, 0f, surface = SurfaceId.PAINTED_STEEL, hasTripwireTrap = true),
            DoorDef("d_wt_ball", "deck1_landing", "ballroom", 2, 0f, 10f, 0f, surface = SurfaceId.BRUSHED_STEEL),
            DoorDef("d_ball_gal", "ballroom", "galley_deck2", 2, -6f, -10f, 0f, surface = SurfaceId.BRUSHED_STEEL),
            DoorDef("d_wt_bridge", "ballroom", "bridge_deck", 3, 0f, 4f, 0f, surface = SurfaceId.BRUSHED_STEEL, locked = true, hasTripwireTrap = true)
        ),
        stairs = listOf(
            StairDef("s_ship_0_1", 0, 1, -7f, 4f),
            StairDef("s_ship_1_2", 1, 2, 7f, 6f),
            StairDef("s_ship_2_3", 2, 3, -7f, -6f)
        ),
        props = listOf(
            PropPlacement("police_cruiser", "marina_pier", 0, -9f, 16.5f, 14f, SurfaceId.CAR_BODY),
            PropPlacement("police_cruiser", "marina_pier", 0, 9f, 16.5f, -14f, SurfaceId.CAR_BODY),
            PropPlacement("swat_bearcat", "marina_pier", 0, 0f, 16.5f, 90f, SurfaceId.PAINTED_STEEL),
            PropPlacement("streetlamp", "marina_pier", 0, -12.5f, 18.5f, 0f, SurfaceId.BRUSHED_STEEL),
            PropPlacement("barrels", "engine_room", 0, 4f, -1f, 0f, SurfaceId.RUSTED_METAL),
            PropPlacement("tables", "ballroom", 2, -5f, 0f, 0f),
            PropPlacement("tables", "ballroom", 2, 5f, 0f, 0f),
            PropPlacement("monitors", "bridge_deck", 3, 0f, -5f, 0f),
            PropPlacement("light_switch_box", "deck1_landing", 1, -2.2f, 7.6f, 0f),
            PropPlacement("light_switch_box", "bridge_deck", 3, -2.2f, 3.6f, 0f)
        ),
        actors = buildList {
            add(ActorSpawnDef("s1", "Unknown male", "SUSPECT", "engine_room", 0, 3f, 1f, 0f, "hollow_hf5", armored = true))
            add(ActorSpawnDef("s2", "Unknown male", "SUSPECT", "ballroom", 2, 4f, -4f, 0f, "brennock_b762", armored = true))
            add(ActorSpawnDef("s3", "Unknown male", "SUSPECT", "bridge_deck", 3, 0f, -3f, 0f, "corvane_pm40", armored = true))
            add(ActorSpawnDef("s4", "Unknown male", "SUSPECT", "ballroom", 2, -6f, -3f, 0f, "torque_12s"))
            add(ActorSpawnDef("h1", "Ben Ostrowski", "HOSTAGE", "engine_room", 0, -5f, -2f, 0f))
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
        parTimeSec = 340,
        baseRewardCredits = 4000,
        rooms = listOf(
            // 13-room High-Rise Penthouse + Courtyard Helipad Approach
            RoomDef("tower_plaza", "Tower West Forecourt", 0, -16f, 6f, -10f, 16f, SurfaceId.WET_ASPHALT, SurfaceId.BRICK, 0xFF8AA8CC.toInt(), 0.42f, isOutdoor = true, connectedRoomIds = listOf("penthouse_foyer")),
            RoomDef("penthouse_foyer", "Penthouse Lower Foyer", 0, -10f, 2f, 10f, 14f, SurfaceId.SLATE_TILE, SurfaceId.OAK_VENEER, connectedRoomIds = listOf("tower_plaza", "gallery_north", "security_post", "penthouse_study"), defaultLightOn = true),
            RoomDef("gallery_north", "Atrium Gallery", 0, -10f, -6f, 2f, 2f, SurfaceId.PARQUET, SurfaceId.OAK_VENEER, connectedRoomIds = listOf("penthouse_foyer", "dining_sky"), defaultLightOn = false),
            RoomDef("security_post", "Private Security Post", 0, 2f, -6f, 10f, 2f, SurfaceId.BRUSHED_STEEL, SurfaceId.PAINTED_DRYWALL, connectedRoomIds = listOf("penthouse_foyer", "server_core"), defaultLightOn = false),
            RoomDef("dining_sky", "Penthouse Kitchen", 0, -10f, -12f, 2f, -6f, SurfaceId.CERAMIC_TILE, SurfaceId.PAINTED_DRYWALL, connectedRoomIds = listOf("gallery_north"), defaultLightOn = false),
            RoomDef("server_core", "Data Core Vault", 0, 2f, -12f, 10f, -6f, SurfaceId.BRUSHED_STEEL, SurfaceId.POURED_CONCRETE, connectedRoomIds = listOf("security_post"), defaultLightOn = false),
            RoomDef("penthouse_study", "Penthouse Upper Study", 1, -10f, -2f, 10f, 8f, SurfaceId.PARQUET, SurfaceId.OAK_VENEER, connectedRoomIds = listOf("penthouse_foyer", "marsh_office", "vip_bedroom", "roof_helipad"), defaultLightOn = false),
            RoomDef("marsh_office", "Executive Safe Room", 1, -10f, -9f, 0f, -2f, SurfaceId.CARPET, SurfaceId.OAK_VENEER, connectedRoomIds = listOf("penthouse_study"), defaultLightOn = false),
            RoomDef("vip_bedroom", "Master Wing", 1, 0f, -9f, 10f, -2f, SurfaceId.CARPET, SurfaceId.PAINTED_DRYWALL, connectedRoomIds = listOf("penthouse_study", "terrace_upper"), defaultLightOn = false),
            RoomDef("terrace_upper", "East Mezzanine Terrace", 1, 10f, -9f, 15f, 4f, SurfaceId.POURED_CONCRETE, SurfaceId.BRUSHED_STEEL, isOutdoor = true, connectedRoomIds = listOf("vip_bedroom")),
            RoomDef("roof_helipad", "Rooftop Helipad", 2, -12f, -12f, 12f, 12f, SurfaceId.POURED_CONCRETE, SurfaceId.BRUSHED_STEEL, 0xFF9BB4D4.toInt(), 0.42f, isOutdoor = true, connectedRoomIds = listOf("penthouse_study", "roof_comms")),
            RoomDef("roof_comms", "Helipad Comms Shack", 2, -12f, -17f, -2f, -12f, SurfaceId.BRUSHED_STEEL, SurfaceId.PAINTED_STEEL, connectedRoomIds = listOf("roof_helipad"), defaultLightOn = false)
        ),
        doors = listOf(
            DoorDef("d_plaza_foyer", "tower_plaza", "penthouse_foyer", 0, -10f, 10f, 90f, SurfaceId.SAFETY_GLASS),
            DoorDef("d_foyer_gal", "penthouse_foyer", "gallery_north", 0, -4f, 2f, 0f),
            DoorDef("d_foyer_sec", "penthouse_foyer", "security_post", 0, 6f, 2f, 0f, hasTripwireTrap = true),
            DoorDef("d_sec_core", "security_post", "server_core", 0, 6f, -6f, 0f, SurfaceId.BRUSHED_STEEL, locked = true),
            DoorDef("d_study_office", "penthouse_study", "marsh_office", 1, -5f, -2f, 0f, hasTripwireTrap = true),
            DoorDef("d_study_bed", "penthouse_study", "vip_bedroom", 1, 5f, -2f, 0f),
            DoorDef("d_roof_access", "penthouse_study", "roof_helipad", 2, 0f, 8f, 0f, surface = SurfaceId.BRUSHED_STEEL, locked = true, hasTripwireTrap = true),
            DoorDef("d_roof_comms", "roof_helipad", "roof_comms", 2, -7f, -12f, 0f, SurfaceId.PAINTED_STEEL)
        ),
        stairs = listOf(
            StairDef("s_pent_0_1", 0, 1, -7f, 4f),
            StairDef("s_pent_1_2", 1, 2, 7f, 4f)
        ),
        props = listOf(
            PropPlacement("police_cruiser", "tower_plaza", 0, -13.2f, 12f, 10f, SurfaceId.CAR_BODY),
            PropPlacement("swat_bearcat", "tower_plaza", 0, -13.2f, 8.2f, 0f, SurfaceId.PAINTED_STEEL),
            PropPlacement("streetlamp", "tower_plaza", 0, -15.2f, 14.8f, 0f, SurfaceId.BRUSHED_STEEL),
            PropPlacement("sofa", "penthouse_foyer", 0, 0f, 5f, 0f, SurfaceId.QUILTED_LEATHER),
            PropPlacement("server_rack", "server_core", 0, 6f, -9f, 0f, SurfaceId.BRUSHED_STEEL),
            PropPlacement("desk", "penthouse_study", 1, 0f, 1f, 0f, SurfaceId.OAK_VENEER),
            PropPlacement("container", "roof_helipad", 2, 0f, -5f, 0f, SurfaceId.PAINTED_STEEL),
            PropPlacement("light_switch_box", "penthouse_study", 1, -4.5f, 3.8f, 0f),
            PropPlacement("light_switch_box", "security_post", 0, 3.8f, 1.6f, 0f)
        ),
        actors = listOf(
            ActorSpawnDef("s1", "Gideon Marsh", "SUSPECT", "roof_helipad", 2, 0f, -3f, 0f, "marshal_r6", armored = true, isHvt = true),
            ActorSpawnDef("s2", "Unknown male", "SUSPECT", "penthouse_foyer", 0, -4f, 6f, 0f, "brennock_b762", armored = true),
            ActorSpawnDef("s3", "Unknown male", "SUSPECT", "penthouse_study", 1, 4f, 0f, 180f, "halvard_hx556", armored = true),
            ActorSpawnDef("s4", "Unknown male", "SUSPECT", "roof_helipad", 2, -5f, 0f, 0f, "quarrel_q338", armored = true)
        ),
        evidence = listOf(
            EvidenceSpawnDef("ev1", "Marsh Transfer Key", "penthouse_study", 1, 1f, 1f)
        ),
        objectives = listOf(
            ObjectiveDef("obj_hvt", "m10_obj_hvt", "INTERCEPT", 1),
            ObjectiveDef("obj_clear", "m10_obj_clear", "CLEAR_SUSPECTS", 4)
        )
    )
}
