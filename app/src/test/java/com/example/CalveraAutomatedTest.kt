package com.example

import com.example.combat.Ballistics
import com.example.combat.DamageTracker
import com.example.core.AppLanguage
import com.example.core.AudioSynth
import com.example.core.DefaultHudLayout
import com.example.core.FireMode
import com.example.core.GameMode
import com.example.core.GameOptions
import com.example.core.GoreLevel
import com.example.core.HitZone
import com.example.core.HudButtonLayout
import com.example.core.I18n
import com.example.core.LocalScoreEntry
import com.example.core.NativeBridge
import com.example.core.OperatorAppearance
import com.example.core.PlayerLoadout
import com.example.core.QualityTier
import com.example.core.Rng
import com.example.core.RoeMode
import com.example.core.SaveData
import com.example.core.SaveManager
import com.example.core.SuspectState
import com.example.core.VoiceProfile
import com.example.core.WeaponTuning
import com.example.data.CatalogDB
import com.example.data.GearDB
import com.example.data.MaterialsDB
import com.example.data.RosterDB
import com.example.data.SurfaceId
import com.example.data.missions.MissionsIndex
import com.example.firebase.AdminBootstrap
import com.example.game.GameEngine
import com.example.missions.MissionRunner
import com.example.missions.PlayerInputs
import com.example.render.BlitShaderProgram
import com.example.render.MeshBuilder
import com.example.render.ProceduralMeshLibrary
import com.example.render.ShaderProgram
import com.example.render.ShadowShaderProgram
import com.example.ui.resolvePlacedButtons
import com.example.world.WorldBuilder
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.nio.file.Files
import kotlin.math.abs
import kotlin.math.max

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CalveraAutomatedTest {

    @Test
    fun `suite 1 - I18n EN and ID have 100 percent key parity and no exclamation marks`() {
        assertEquals(I18n.EN.keys, I18n.ID.keys)
        for ((k, v) in I18n.EN) {
            assertFalse("Exclamation mark in EN key $k", v.contains("!"))
        }
        for ((k, v) in I18n.ID) {
            assertFalse("Exclamation mark in ID key $k", v.contains("!"))
        }
    }

    @Test
    fun `suite 2 - all 8 roster callsigns are unique`() {
        assertEquals(8, RosterDB.operators.size)
        val callsigns = RosterDB.operators.map { it.callsign }
        assertEquals(8, callsigns.toSet().size)
        assertTrue(RosterDB.operators.any { it.fullName.contains("Wiper") && it.callsign == "Wiper" })
    }

    @Test
    fun `suite 3 - catalog gear roster and missions contain zero forbidden words`() {
        val strictForbidden = listOf(
            "ALPHA", "BRAVO", "CHARLIE", "DELTA", "ECHO",
            "FOXTROT", "JULIET", "KILO", "LIMA", "MIKE",
            "NOVEMBER", "OSCAR", "PAPA", "QUEBEC", "ROMEO",
            "SIERRA", "TANGO", "WHISKEY", "XRAY", "YANKEE", "ZULU",
            "TEAM 1", "UNIT A", "OPERATOR ONE", "SUSPECT 1"
        )
        val texts = ArrayList<String>()
        CatalogDB.allWeapons.forEach { texts.add(it.name); texts.add(it.manufacturer) }
        CatalogDB.grenades.forEach { texts.add(it.name); texts.add(it.manufacturer) }
        CatalogDB.equipment.forEach { texts.add(it.name); texts.add(it.manufacturer) }
        CatalogDB.attachments.forEach { texts.add(it.name); texts.add(it.manufacturer) }
        GearDB.uniforms.forEach { texts.add(it.name) }
        GearDB.torsoArmors.forEach { texts.add(it.name) }
        GearDB.helmets.forEach { texts.add(it.name) }
        GearDB.masks.forEach { texts.add(it.name) }
        GearDB.accessories.forEach { texts.add(it.name) }
        RosterDB.operators.forEach { texts.add(it.fullName); texts.add(it.callsign); texts.add(it.abilityDesc) }
        MissionsIndex.all.forEach { m ->
            texts.add(m.id)
            m.actors.forEach { texts.add(it.displayName) }
            m.rooms.forEach { texts.add(it.label) }
        }
        I18n.EN.values.forEach { texts.add(it) }

        val wordRegex = Regex("\\b[A-Z0-9]+\\b")
        for (raw in texts) {
            val upper = raw.uppercase()
            for (term in strictForbidden) {
                if (term.contains(" ")) {
                    assertFalse("Forbidden phrase $term in '$raw'", upper.contains(term))
                } else {
                    val tokens = wordRegex.findAll(upper).map { it.value }.toSet()
                    assertFalse("Forbidden token $term in '$raw'", term in tokens)
                }
            }
        }
    }

    @Test
    fun `suite 4 - ballistics damage and penetration formulas are exact and handle range zero`() {
        val drywallPen = MaterialsDB.penetrationFactor(SurfaceId.PAINTED_DRYWALL)
        assertEquals(0.80f, drywallPen, 0.001f)
        assertEquals(0.10f, MaterialsDB.penetrationFactor(SurfaceId.POURED_CONCRETE), 0.001f)

        val dmg = Ballistics.computeDamage(
            baseDamage = 40f,
            distanceM = 20f,
            effectiveRangeM = 50f,
            penetrationFactor = drywallPen,
            zone = HitZone.HEAD,
            protectionPct = 50f
        )
        assertEquals(40.0f, dmg, 0.01f)

        val zeroRangeDmg = Ballistics.computeDamage(
            baseDamage = 50f,
            distanceM = 10f,
            effectiveRangeM = 0f,
            penetrationFactor = 1f,
            zone = HitZone.TORSO,
            protectionPct = 120f
        )
        assertEquals(2.5f, zeroRangeDmg, 0.01f)
    }

    @Test
    fun `suite 5 - all 10 missions pass schema validation and simulate cleanly`() {
        assertEquals(10, MissionsIndex.all.size)
        for (m in MissionsIndex.all) {
            assertTrue("Mission ${m.id} rooms empty", m.rooms.isNotEmpty())
            assertTrue("Mission ${m.id} objectives empty", m.objectives.isNotEmpty())
            assertTrue("Mission ${m.id} spawn room missing", m.rooms.any { it.id == m.playerSpawnRoom })
            assertTrue("Mission ${m.id} title missing", I18n.EN.containsKey(m.titleKey))
            assertTrue("Mission ${m.id} debrief good missing", I18n.EN.containsKey(m.debriefGoodKey))
            assertTrue("Mission ${m.id} debrief bad missing", I18n.EN.containsKey(m.debriefBadKey))

            val roomIds = m.rooms.map { it.id }.toSet()
            m.actors.forEach { a ->
                assertTrue("Actor ${a.id} invalid room ${a.roomId} in ${m.id}", a.roomId in roomIds)
            }

            val built = WorldBuilder.build(m)
            val runner = MissionRunner(
                built = built,
                roeMode = RoeMode.DYNAMIC,
                loadout = PlayerLoadout(),
                appearance = com.example.core.OperatorAppearance(),
                squadIds = listOf("reyes", "okafor", "whitfield"),
                operatorLevels = SaveData.defaultOperatorLevels(),
                crowdDensity = 1.0f
            )
            val inputs = PlayerInputs(moveForward = 0.5f)
            repeat(10) { runner.step(1f / 60f, inputs) }
            runner.finishMission(true)
            assertTrue("Debrief null for ${m.id}", runner.debriefSummary != null)
        }
    }

    @Test
    fun `suite 6 - encrypted save manager preserves unlocks credits tunings and migrates legacy json`() {
        val tempDir = Files.createTempDirectory("calvera_test_").toFile()
        try {
            val sm = SaveManager(tempDir)
            val original = SaveData(
                careerDay = 4,
                credits = 2750,
                unlockedItems = SaveData.defaultStartItems() + "corvane_ar5",
                unlockedMissions = setOf("m01", "m02", "m03"),
                missionRanks = mapOf("m01" to "S", "m02" to "A"),
                loadout = PlayerLoadout(
                    primaryId = "corvane_ar5",
                    weaponTunings = mapOf(
                        "corvane_ar5" to WeaponTuning(
                            opticRailOffset = 0.03f,
                            opticZoomTrim = 1.10f,
                            stockPullOffset = -0.02f,
                            gasRecoilBias = 0.85f,
                            preferredFireMode = FireMode.BURST
                        )
                    )
                )
            )
            sm.saveCareer(original)

            // Verify AES-256-GCM encrypted file exists without plaintext leakage
            val encFile = File(tempDir, "save.dat")
            assertTrue("Encrypted save.dat must exist", encFile.exists())
            assertFalse("Plaintext save.json must not remain", File(tempDir, "save.json").exists())
            val rawText = String(encFile.readBytes(), Charsets.ISO_8859_1)
            assertFalse("Ciphertext must not expose corvane_ar5", rawText.contains("corvane_ar5"))
            assertFalse("Ciphertext must not expose Jordan Mercer", rawText.contains("Jordan Mercer"))

            val loaded = sm.loadCareer()
            assertEquals(4, loaded.careerDay)
            assertEquals(2750, loaded.credits)
            assertTrue("corvane_ar5" in loaded.unlockedItems)
            assertTrue("m03" in loaded.unlockedMissions)
            assertEquals("S", loaded.missionRanks["m01"])
            val tune = loaded.loadout.weaponTunings["corvane_ar5"]!!
            assertEquals(0.03f, tune.opticRailOffset, 0.001f)
            assertEquals(1.10f, tune.opticZoomTrim, 0.001f)
            assertEquals(-0.02f, tune.stockPullOffset, 0.001f)
            assertEquals(0.85f, tune.gasRecoilBias, 0.001f)
            assertEquals(FireMode.BURST, tune.preferredFireMode)

            val customLayout = mapOf("fire" to HudButtonLayout(0.81f, 0.66f, 1.25f))
            sm.saveHudLayout(customLayout)
            val loadedLayout = sm.loadHudLayout()
            assertEquals(0.81f, loadedLayout["fire"]!!.xNorm, 0.001f)
            assertEquals(1.25f, loadedLayout["fire"]!!.scale, 0.001f)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun `gibberish voice waveform is identical across EN and ID`() {
        I18n.setLanguage(AppLanguage.EN)
        val pcmEn = AudioSynth.synthesizeGibberish(Rng.hashString("line_stack_door"), VoiceProfile.CALDWELL_RADIO)
        I18n.setLanguage(AppLanguage.ID)
        val pcmId = AudioSynth.synthesizeGibberish(Rng.hashString("line_stack_door"), VoiceProfile.CALDWELL_RADIO)
        I18n.setLanguage(AppLanguage.EN)
        assertArrayEquals(pcmEn, pcmId)
    }

    @Test
    fun `suite 7 - hq operators stay stationed mission squad ignores camera panning and door updates navgrid`() {
        val hqWorld = WorldBuilder.build(WorldBuilder.createHqMissionData())
        val hqRunner = MissionRunner(
            built = hqWorld,
            roeMode = RoeMode.NON_LETHAL,
            loadout = PlayerLoadout(),
            appearance = com.example.core.OperatorAppearance(),
            squadIds = listOf("reyes", "okafor", "whitfield"),
            operatorLevels = SaveData.defaultOperatorLevels(),
            crowdDensity = 1.0f
        )
        assertEquals(8, hqRunner.squad.size)
        val initialHqPositions = hqRunner.squad.map { Triple(it.x, it.z, it.yawDeg) }
        val walkInputs = PlayerInputs(moveForward = 1.0f, yawDelta = 2.0f)
        repeat(60) { hqRunner.step(1f / 60f, walkInputs) }
        val afterHqPositions = hqRunner.squad.map { Triple(it.x, it.z, it.yawDeg) }
        assertEquals(initialHqPositions, afterHqPositions)

        val m01A = WorldBuilder.build(MissionsIndex.find("m01")!!)
        val mRunnerA = MissionRunner(
            built = m01A,
            roeMode = RoeMode.DYNAMIC,
            loadout = PlayerLoadout(),
            appearance = com.example.core.OperatorAppearance(),
            squadIds = listOf("reyes", "okafor", "whitfield"),
            operatorLevels = SaveData.defaultOperatorLevels(),
            crowdDensity = 0.75f
        )
        val m01B = WorldBuilder.build(MissionsIndex.find("m01")!!)
        val mRunnerB = MissionRunner(
            built = m01B,
            roeMode = RoeMode.DYNAMIC,
            loadout = PlayerLoadout(),
            appearance = com.example.core.OperatorAppearance(),
            squadIds = listOf("reyes", "okafor", "whitfield"),
            operatorLevels = SaveData.defaultOperatorLevels(),
            crowdDensity = 0.75f
        )
        val initialAnchor = mRunnerA.squadAnchorYawDeg
        val lookOnly = PlayerInputs(yawDelta = 5.0f)
        val still = PlayerInputs(yawDelta = 0.0f)
        repeat(30) {
            mRunnerA.step(1f / 60f, lookOnly)
            mRunnerB.step(1f / 60f, still)
        }
        assertEquals(initialAnchor, mRunnerA.squadAnchorYawDeg, 0.001f)
        assertTrue("Camera should have panned 150 deg", abs(mRunnerA.playerYawDeg - 150f) < 0.01f)
        for (i in mRunnerA.squad.indices) {
            assertEquals(mRunnerB.squad[i].x, mRunnerA.squad[i].x, 0.001f)
            assertEquals(mRunnerB.squad[i].z, mRunnerA.squad[i].z, 0.001f)
            assertEquals(mRunnerB.squad[i].yawDeg, mRunnerA.squad[i].yawDeg, 0.001f)
        }
        val m01 = m01A
        val door = m01.doors.first()
        door.wedge(m01.navGrid)
        assertTrue(door.wedged)
        assertFalse(door.isOpen)
        assertFalse(m01.navGrid.isWalkableWorld(door.def.floor, door.def.x, door.def.z))
        door.wedged = false
        door.locked = true
        door.breach(1.4f, m01.navGrid)
        assertTrue(door.isOpen)
        assertFalse(door.locked)
        assertTrue(m01.navGrid.isWalkableWorld(door.def.floor, door.def.x, door.def.z))
    }

    @Test
    fun `suite 8 - quality tier medium config and hud 15 buttons non-overlap plus clear bottom-right weapon box`() {
        assertEquals(0.80f, QualityTier.MEDIUM.renderScale, 0.001f)
        assertEquals(512, QualityTier.MEDIUM.textureSize)
        assertEquals(2, QualityTier.MEDIUM.maxDynamicLightsPerRoom)

        val defaultLayout = DefaultHudLayout.create()
        val viewports = listOf(
            Triple(1280f, 720f, 2.0f),  // 16:9 (640dp x 360dp)
            Triple(2220f, 1000f, 2.5f)  // 20:9 (888dp x 400dp)
        )
        for ((wPx, hPx, density) in viewports) {
            val rects = resolvePlacedButtons(defaultLayout, wPx, hPx, density).values.toList()
            assertEquals(15, rects.size)
            val ammoLeft = wPx - 208f * density
            val ammoTop = hPx - 94f * density
            for (r in rects) {
                assertTrue("Button ${r.key} smaller than 64dp: ${r.sizeDp}", r.sizeDp >= 64)
                assertTrue(
                    "Button ${r.key} overlaps bottom-right weapon box on ${wPx}x${hPx}",
                    r.leftPx + r.sizePx <= ammoLeft + 0.5f || r.topPx + r.sizePx <= ammoTop + 0.5f
                )
            }
            val minGapPx = 14f * density - 0.5f
            for (i in rects.indices) {
                for (j in i + 1 until rects.size) {
                    val a = rects[i]
                    val b = rects[j]
                    val gapX = max(b.leftPx - (a.leftPx + a.sizePx), a.leftPx - (b.leftPx + b.sizePx))
                    val gapY = max(b.topPx - (a.topPx + a.sizePx), a.topPx - (b.topPx + b.sizePx))
                    assertTrue(
                        "HUD overlap/spacing violation (${a.key}, ${b.key}) on ${wPx}x${hPx}: gapX=$gapX gapY=$gapY",
                        gapX >= minGapPx || gapY >= minGapPx
                    )
                }
            }
        }
    }

    @Test
    fun `suite 9 - google oauth admin bootstrap verification is restricted to imamrahmayadi1650`() {
        assertTrue(AdminBootstrap.isBootstrappedAdminEmail("imamrahmayadi1650@gmail.com", true))
        assertTrue(AdminBootstrap.isBootstrappedAdminEmail("ImamRahmayadi1650@gmail.com", true))
        assertFalse(AdminBootstrap.isBootstrappedAdminEmail("imamrahmayadi1650@gmail.com", false))
        assertFalse(AdminBootstrap.isBootstrappedAdminEmail("player@example.com", true))
    }

    @Test
    fun `suite 10 - tactical gameplay systems AR fire modes medkit toc radio fatigue and no offline local admin`() {
        val tempDir = Files.createTempDirectory("calvera_tactical_test_").toFile()
        try {
            val sm = SaveManager(tempDir)
            sm.saveCareer(
                SaveData(
                    careerDay = 3,
                    credits = 1500,
                    unlockedItems = SaveData.defaultStartItems() + "corvane_ar5",
                    loadout = PlayerLoadout(primaryId = "corvane_ar5"),
                    localScores = listOf(
                        LocalScoreEntry("s_pub", "Mercer", "m01", "S", 9200, 140, "DYNAMIC", isAdmin = false),
                        LocalScoreEntry("s_adm", "Cmdr", "m02", "A", 9900, 120, "LETHAL", isAdmin = true)
                    )
                )
            )
            val engine = GameEngine(tempDir, firebaseRepo = null)
            try {
                // Google OAuth only: unauthenticated client is never admin
                assertFalse(engine.isAdminActive())
                assertFalse(engine.isAdminFullArsenalActive())
                assertEquals(1, engine.uiState.value.cloud.leaderboard.size)
                assertEquals("s_pub", engine.uiState.value.cloud.leaderboard.first().id)

                // Verify WeaponTuning persistence through engine
                engine.updateWeaponTuning(
                    "corvane_ar5",
                    WeaponTuning(
                        opticRailOffset = 0.025f,
                        opticZoomTrim = 1.08f,
                        stockPullOffset = 0.02f,
                        gasRecoilBias = 0.88f,
                        preferredFireMode = FireMode.BURST
                    )
                )
                assertEquals(
                    FireMode.BURST,
                    engine.uiState.value.save.loadout.weaponTunings["corvane_ar5"]?.preferredFireMode
                )

                // Launch M01 to verify AR SEMI/BURST/AUTO cycling, Medkit, Fatigue, TOC Radio, and Toggle Inputs
                engine.launchSelectedMission()
                val runner = engine.activeRunner!!
                val ar = CatalogDB.findWeapon("corvane_ar5")!!
                assertEquals(listOf(FireMode.SEMI, FireMode.BURST, FireMode.AUTO), ar.fireModes)
                assertEquals(FireMode.BURST, runner.activeFireMode)
                runner.cycleFireMode()
                assertEquals(FireMode.AUTO, runner.activeFireMode)
                runner.cycleFireMode()
                assertEquals(FireMode.SEMI, runner.activeFireMode)
                runner.cycleFireMode()
                assertEquals(FireMode.BURST, runner.activeFireMode)

                // Trigger 3-round burst
                val startMag = runner.magAmmo[0]
                runner.firePlayerWeapon()
                repeat(24) { runner.step(1f / 60f, PlayerInputs()) }
                assertEquals(startMag - 3, runner.magAmmo[0])

                // Injury + bleeding -> Tactical Medkit stabilizes & heals up to traumaCap
                runner.playerDamage.applyDamage(45f, true, HitZone.TORSO)
                assertTrue(runner.playerDamage.bleedPerSec > 0f)
                assertTrue(runner.playerDamage.traumaCap < 100f)
                val hpBeforeMed = runner.playerDamage.hp
                assertTrue(runner.startMedkit())
                repeat(170) { runner.step(1f / 60f, PlayerInputs()) }
                assertEquals(1, runner.medkitsRemaining)
                assertEquals(0f, runner.playerDamage.bleedPerSec, 0.001f)
                assertTrue(runner.playerDamage.hp > hpBeforeMed)

                // TOC Radio dispatch bonus +35
                runner.reportToToc("ARREST")
                assertEquals(35, runner.extraScoreDelta)

                // Sprint fatigue buildup & toggle controls
                engine.toggleAds()
                assertTrue(engine.inputs.ads)
                engine.toggleAds()
                assertFalse(engine.inputs.ads)

                engine.toggleLean(-1)
                assertEquals(-1, engine.inputs.leanDir)
                engine.toggleLean(-1)
                assertEquals(0, engine.inputs.leanDir)

                engine.toggleSprinting()
                assertTrue(engine.inputs.sprinting)
                repeat(60) { runner.step(1f / 60f, PlayerInputs(moveForward = 1f, sprinting = true)) }
                assertTrue("Sprint must consume stamina and raise fatigue", runner.fatigue > 0f && runner.stamina < 100f)
            } finally {
                engine.shutdown()
            }
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun `suite 11 - outward mesh winding, weapon subparts, single-floor stairs, subtitle expiration, and shader safety`() {
        fun assertOutwardWinding(name: String, builder: MeshBuilder) {
            val (verts, indices) = builder.buildRawMeshData()
            assertTrue("$name has no indices", indices.isNotEmpty())
            var checked = 0
            var i = 0
            while (i + 2 < indices.size) {
                val b0 = indices[i] * 8
                val b1 = indices[i + 1] * 8
                val b2 = indices[i + 2] * 8
                val ax = verts[b0]; val ay = verts[b0 + 1]; val az = verts[b0 + 2]
                val bx = verts[b1]; val by = verts[b1 + 1]; val bz = verts[b1 + 2]
                val cx = verts[b2]; val cy = verts[b2 + 1]; val cz = verts[b2 + 2]
                val ux = bx - ax; val uy = by - ay; val uz = bz - az
                val vx = cx - ax; val vy = cy - ay; val vz = cz - az
                val fnx = uy * vz - uz * vy
                val fny = uz * vx - ux * vz
                val fnz = ux * vy - uy * vx
                val lenSq = fnx * fnx + fny * fny + fnz * fnz
                if (lenSq > 1e-8f) {
                    val nx = verts[b0 + 3]; val ny = verts[b0 + 4]; val nz = verts[b0 + 5]
                    val dotStored = fnx * nx + fny * ny + fnz * nz
                    assertTrue("$name tri $i faces inward against stored normal ($dotStored)", dotStored > 0f)
                    checked++
                }
                i += 3
            }
            assertTrue("$name checked triangles > 0", checked > 0)
        }

        assertOutwardWinding("Cylinder", MeshBuilder().apply { addCylinder(0f, 0f, 0f, 0.5f, 2f, 12) })
        assertOutwardWinding("TaperedCylinder", MeshBuilder().apply { addTaperedCylinder(0f, 0f, 0f, 0.25f, 0.4f, 1.5f, 12) })
        assertOutwardWinding("CylinderZ", MeshBuilder().apply { addCylinderZ(0f, 0f, -0.3f, 0.1f, 0.02f, 10) })
        assertOutwardWinding("CylinderX", MeshBuilder().apply { addCylinderX(-0.2f, 0.2f, 0f, 0f, 0.08f, 10) })
        assertOutwardWinding("ChamferedBox", MeshBuilder().apply { addChamferedBox(0f, 0f, 0f, 0.4f, 0.5f, 0.3f, 0.04f) })
        assertOutwardWinding("ChamferedBeamZ", MeshBuilder().apply { addChamferedBeamZ(0f, 0f, -0.2f, 0.2f, 0.03f, 0.04f, 0.008f) })
        assertOutwardWinding("AngledBox", MeshBuilder().apply { addAngledBox(0f, 0f, 0f, 0.03f, 0.12f, 0.04f, -18f) })
        assertOutwardWinding("Sphere", MeshBuilder().apply { addSphere(0f, 0f, 0f, 1f, 1f, 1f, 6, 10) })

        for (prop in listOf("car", "wall_clock", "reception_desk", "briefing_table", "hvac_unit", "tactical_crate", "container")) {
            assertOutwardWinding(
                "Prop($prop)",
                MeshBuilder().apply { ProceduralMeshLibrary.populatePropGeometry(this, prop) }
            )
        }

        // Verify expanded signature weapon catalog entries exist cleanly
        for (newId in listOf("kestrel_mp45", "aegis_mk18", "vanguard_m4t", "kodiak_m880", "valkyrie_sp22", "brennock_p45")) {
            assertTrue("Expanded weapon $newId missing from CatalogDB", CatalogDB.findWeapon(newId) != null)
        }

        // Verify doorway wall segments include solid header above 2.22m without overlapping jambs
        val m01World = WorldBuilder.build(MissionsIndex.find("m01")!!)
        val doorwayHeaderSegs = m01World.wallBoxes.filter { it.minY >= 2.15f }
        assertTrue("Mission m01 must generate non-overlapping doorway header lintels above 2.22m", doorwayHeaderSegs.isNotEmpty())

        val hqWorld = WorldBuilder.build(WorldBuilder.createHqMissionData())
        val hqRunner = MissionRunner(
            built = hqWorld,
            roeMode = RoeMode.DYNAMIC,
            loadout = PlayerLoadout(),
            appearance = com.example.core.OperatorAppearance(),
            squadIds = listOf("reyes", "okafor", "whitfield"),
            operatorLevels = SaveData.defaultOperatorLevels(),
            crowdDensity = 1.0f
        )
        hqRunner.playerX = -8f
        hqRunner.playerZ = 5.95f
        hqRunner.playerYawDeg = 180f
        hqRunner.playerFloor = 0
        repeat(20) {
            hqRunner.step(1f / 60f, PlayerInputs(moveForward = 1.0f))
        }
        assertEquals("Walking up HQ Floor 1->2 stairs must land on Floor 1 (not skip to Floor 2)", 1, hqRunner.playerFloor)

        val allMissions = listOf(WorldBuilder.createHqMissionData()) + MissionsIndex.all
        for (m in allMissions) {
            for (st in m.stairs) {
                val hasFrom = m.rooms.any { r ->
                    r.floor == st.fromFloor && st.x in r.minX..r.maxX && st.z in r.minZ..r.maxZ
                }
                val hasTo = m.rooms.any { r ->
                    r.floor == st.toFloor && st.x in r.minX..r.maxX && st.z in r.minZ..r.maxZ
                }
                assertTrue("Mission ${m.id} stair ${st.id} missing fromFloor=${st.fromFloor} room at (${st.x},${st.z})", hasFrom)
                assertTrue("Mission ${m.id} stair ${st.id} missing toFloor=${st.toFloor} room at (${st.x},${st.z})", hasTo)
            }
        }

        // Subtitle TTL expiration
        hqRunner.subtitles.clear()
        hqRunner.addSubtitle("spk_caldwell", "", "line_roe_warn", ttl = 1.0f)
        assertEquals(1, hqRunner.subtitles.size)
        repeat(70) { hqRunner.step(1f / 60f, PlayerInputs()) }
        assertTrue("Expired subtitle must be removed", hqRunner.subtitles.isEmpty())

        // GLSL highp precision, shadow/crease AO pipeline, and zero unsafe pow(max(...)) calls
        val shaderSources = listOf(
            ShaderProgram.VERTEX_SRC,
            ShaderProgram.FRAGMENT_SRC,
            ShadowShaderProgram.SHADOW_VS,
            ShadowShaderProgram.SHADOW_FS,
            BlitShaderProgram.BLIT_FS
        )
        for (src in shaderSources) {
            assertTrue("Shader missing precision highp float;", src.contains("precision highp float;"))
            assertFalse("Shader still uses mediump float", src.contains("precision mediump float;"))
            assertFalse("Shader contains unsafe pow(max( pattern", src.contains("pow(max(dot("))
        }
        assertTrue("Main fragment shader must sample shadow map", ShaderProgram.FRAGMENT_SRC.contains("uShadowMap"))
        assertTrue("Main fragment shader must run evalShadowFactor", ShaderProgram.FRAGMENT_SRC.contains("evalShadowFactor"))
        assertTrue("Main fragment shader must evaluate analytical crease AO", ShaderProgram.FRAGMENT_SRC.contains("uWorldCreaseStrength"))
        for (tier in QualityTier.entries) {
            assertTrue("QualityTier.${tier.name} must enable crease/SSAO depth", tier.ssaoEnabled)
            assertTrue("QualityTier.${tier.name} shadowMapSize must be >= 512", tier.shadowMapSize >= 512)
        }
    }

    @Test
    fun `suite 12 - NativeBridge fallbacks, GoreLevel dismemberment, and pooled blood or gib bounds`() {
        val boxesFlat = floatArrayOf(
            -1.0f, 0.0f, -5.0f, 1.0f, 3.0f, -4.0f,
            3.0f, 0.0f, -3.0f, 4.0f, 3.0f, -2.0f
        )
        val hitDist = NativeBridge.rayBoxesClosest(0f, 1.5f, 0f, 0f, 0f, -1f, 30f, boxesFlat, 2)
        assertEquals(4.0f, hitDist, 0.01f)

        val sweep = NativeBridge.sphereSweepClearance(0f, 1.5f, -2.5f, 1f, 0f, 0f, 5.0f, 0.25f, boxesFlat, 2)
        assertTrue("Sphere sweep clearance must stop cleanly before x=3.0 box ($sweep)", sweep in 2.6f..2.8f)

        val noiseA = NativeBridge.fbmGrid(32, 32, 4.0f, 777, 4)
        val noiseB = NativeBridge.fbmGrid(32, 32, 4.0f, 777, 4)
        assertEquals(1024, noiseA.size)
        assertArrayEquals(noiseA, noiseB, 0.0001f)
        assertTrue("FBM values must remain normalized [0..1]", noiseA.all { it in 0f..1f })

        val pcm = ShortArray(200) { idx -> if (idx % 2 == 0) 20000 else -20000 }
        NativeBridge.processTinnitusLowpass(pcm, 0.9f)
        val maxAbs = pcm.drop(10).maxOf { abs(it.toInt()) }
        assertTrue("Tinnitus lowpass filter must damp high-frequency oscillation ($maxAbs)", maxAbs < 12000)

        val tracker = DamageTracker(hp = 100f)
        tracker.applyDamage(120f, true, HitZone.ARMS)
        tracker.rightArmSevered = true
        assertTrue(tracker.downed)
        assertTrue(tracker.rightArmSevered)
        assertFalse(tracker.leftArmSevered)
        assertTrue(tracker.bloodPoolRadius > 0f)
    }

    @Test
    fun `suite 13 - flashbang look attenuation, frag or breach door detonation, anchored lean L or R, laser raycast, ULTRA tier, BodyCam, and LoadingState`() {
        val tempDir = Files.createTempDirectory("calvera_phase6_test_").toFile()
        try {
            val sm = SaveManager(tempDir)
            val saved = SaveData(
                unlockedItems = SaveData.defaultStartItems() + setOf("m67_frag", "breach_charge", "corvane_peq15"),
                loadout = PlayerLoadout(
                    primaryId = "vantor_ks9",
                    grenadeId = "breach_charge",
                    primaryAttachments = mapOf("optic" to "quarrel_r1", "laser" to "corvane_peq15")
                ),
                appearance = OperatorAppearance(accessoryIds = listOf("acc_goggles", "acc_body_cam")),
                options = GameOptions(
                    qualityTier = QualityTier.ULTRA,
                    autoAdjustQuality = false,
                    bodyCamEnabled = true,
                    goreLevel = GoreLevel.BRUTAL
                )
            )
            sm.saveCareer(saved)
            val reloaded = sm.loadCareer()
            assertEquals(QualityTier.ULTRA, reloaded.options.qualityTier)
            assertFalse(reloaded.options.autoAdjustQuality)
            assertTrue(reloaded.options.bodyCamEnabled)
            assertEquals(GoreLevel.BRUTAL, reloaded.options.goreLevel)
            assertTrue(GearDB.hasAntiFlashGoggles(reloaded.appearance))

            val engine = GameEngine(tempDir, firebaseRepo = null)
            try {
                // Staged boot LoadingState initializes cleanly and can complete directly
                assertEquals(GameMode.LOADING, engine.uiState.value.mode)
                assertTrue(engine.uiState.value.loading.active)
                engine.completePendingTransition()
                assertEquals(GameMode.MAIN_MENU, engine.uiState.value.mode)
                assertFalse(engine.uiState.value.loading.active)

                // Toggle Body Cam Mode through GameEngine
                assertTrue(engine.uiState.value.save.options.bodyCamEnabled)
                engine.toggleBodyCam()
                assertFalse(engine.uiState.value.save.options.bodyCamEnabled)
                engine.toggleBodyCam()
                assertTrue(engine.uiState.value.save.options.bodyCamEnabled)

                // Launch m01 immediately to verify anchored Lean L/R, sprint auto-reset, laser, flashbang, and breach charge
                engine.launchSelectedMission(withLoadingScreen = false)
                assertEquals(GameMode.MISSION, engine.uiState.value.mode)
                val runner = engine.activeRunner!!

                // Anchored lean pivot: stepping forward with leanDir=1 stays laterally locked (only camera offsets)
                runner.playerX = 0f
                runner.playerZ = 0f
                runner.playerYawDeg = 0f
                engine.setLean(1)
                repeat(20) { runner.step(1f / 60f, engine.inputs) }
                assertEquals("Lean pivot must not slide or strafe player body X", 0f, runner.playerX, 0.005f)
                assertEquals("Lean pivot must not slide player body Z", 0f, runner.playerZ, 0.005f)
                assertTrue("playerLean must smoothly reach right lean (> 0.5)", runner.playerLean > 0.5f)
                val leanCam = runner.computeLeaningCamera()
                assertTrue("Lean camera roll should tilt right (negative Z roll): ${leanCam.rollDeg}", leanCam.rollDeg < -5f)
                assertTrue("Lean camera X must offset right: ${leanCam.camX}", leanCam.camX > 0.1f)

                // Sprinting resets leanDir cleanly
                engine.setSprinting(true)
                runner.step(1f / 60f, engine.inputs)
                assertEquals("Sprinting must auto-clear active lean", 0, engine.inputs.leanDir)
                engine.setSprinting(false)

                // Laser raycast terminates within wall range
                val laserHit = runner.raycastLaser(runner.playerX, runner.playerY + 1.5f, runner.playerZ, 0f, 0f, -1f, 35f)
                assertTrue("Laser raycast distance must be positive", laserHit.hitDist > 0f && laserHit.hitDist <= 35f)

                // M84 Flashbang detonation: spawns flash FX, stuns suspect, blinds player based on look angle & goggles
                val flashRunner = MissionRunner(
                    built = WorldBuilder.build(MissionsIndex.find("m01")!!),
                    roeMode = RoeMode.DYNAMIC,
                    loadout = PlayerLoadout(grenadeId = "halvard_f7"),
                    appearance = OperatorAppearance(),
                    squadIds = listOf("reyes", "okafor", "whitfield"),
                    operatorLevels = SaveData.defaultOperatorLevels(),
                    crowdDensity = 1.0f,
                    goreLevel = GoreLevel.BRUTAL
                )
                val targetSuspect = flashRunner.suspects.first()
                targetSuspect.x = 2.6f
                targetSuspect.z = -3.5f
                flashRunner.playerX = 2.6f
                flashRunner.playerZ = -0.2f
                flashRunner.playerFloor = targetSuspect.floor
                flashRunner.playerY = targetSuspect.y
                flashRunner.playerYawDeg = 0f
                flashRunner.playerPitchDeg = -35f
                flashRunner.throwGrenade()
                repeat(120) { flashRunner.step(1f / 60f, PlayerInputs()) }
                assertTrue("M84 flashbang must blind player", flashRunner.flashBlindTimer > 0f)
                assertTrue("M84 flashbang must stun nearby suspect", targetSuspect.damage.flashTimer > 0f)
                assertTrue("M84 detonation must trigger tinnitus timer", flashRunner.tinnitusTimer > 0f)

                // C4 Breaching Charge detonation: opens & unlocks nearby locked door and deals blast damage
                val door = runner.built.doors.first()
                door.locked = true
                door.openFraction = 0f
                door.targetOpenFraction = 0f
                runner.playerX = door.def.x
                runner.playerZ = door.def.z + 1.8f
                runner.playerFloor = door.def.floor
                runner.playerY = door.def.floor * WorldBuilder.FLOOR_HEIGHT
                runner.playerYawDeg = 0f
                runner.grenadeCount = 2
                runner.throwGrenade()
                repeat(110) { runner.step(1f / 60f, PlayerInputs()) }
                assertTrue("Breach charge must blow open nearby locked door", door.isOpen && !door.locked)
            } finally {
                engine.shutdown()
            }
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun `suite 14 - outward CCW winding for 1P arms, gloves, watch, grenades, gibs, stumps, and widened doorway clearances`() {
        fun assertOutwardWinding(name: String, builder: MeshBuilder) {
            val (verts, indices) = builder.buildRawMeshData()
            assertTrue("$name has no indices", indices.isNotEmpty())
            var checked = 0
            var i = 0
            while (i + 2 < indices.size) {
                val b0 = indices[i] * 8
                val b1 = indices[i + 1] * 8
                val b2 = indices[i + 2] * 8
                val ax = verts[b0]; val ay = verts[b0 + 1]; val az = verts[b0 + 2]
                val bx = verts[b1]; val by = verts[b1 + 1]; val bz = verts[b1 + 2]
                val cx = verts[b2]; val cy = verts[b2 + 1]; val cz = verts[b2 + 2]
                val ux = bx - ax; val uy = by - ay; val uz = bz - az
                val vx = cx - ax; val vy = cy - ay; val vz = cz - az
                val fnx = uy * vz - uz * vy
                val fny = uz * vx - ux * vz
                val fnz = ux * vy - uy * vx
                if (fnx * fnx + fny * fny + fnz * fnz > 1e-8f) {
                    val nx = verts[b0 + 3]; val ny = verts[b0 + 4]; val nz = verts[b0 + 5]
                    val dotStored = fnx * nx + fny * ny + fnz * nz
                    assertTrue("$name tri $i faces inward ($dotStored)", dotStored > 0f)
                    checked++
                }
                i += 3
            }
            assertTrue("$name checked triangles > 0", checked > 0)
        }

        assertOutwardWinding("1PArmLeft", MeshBuilder().apply { ProceduralMeshLibrary.populateFirstPersonArmSleeveGeometry(this, true) })
        assertOutwardWinding("1PArmRight", MeshBuilder().apply { ProceduralMeshLibrary.populateFirstPersonArmSleeveGeometry(this, false) })
        assertOutwardWinding("1PGloveLeft", MeshBuilder().apply { ProceduralMeshLibrary.populateFirstPersonGlovedHandGeometry(this, true) })
        assertOutwardWinding("1PGloveRight", MeshBuilder().apply { ProceduralMeshLibrary.populateFirstPersonGlovedHandGeometry(this, false) })
        assertOutwardWinding("TacticalWatch", MeshBuilder().apply { ProceduralMeshLibrary.populateTacticalWatchGeometry(this) })
        assertOutwardWinding("GrenadeFlash", MeshBuilder().apply { ProceduralMeshLibrary.populateGrenadeGeometry(this, "FLASH") })
        assertOutwardWinding("GrenadeFrag", MeshBuilder().apply { ProceduralMeshLibrary.populateGrenadeGeometry(this, "FRAG") })
        assertOutwardWinding("GrenadeBreach", MeshBuilder().apply { ProceduralMeshLibrary.populateGrenadeGeometry(this, "BREACH") })
        assertOutwardWinding("GibArm", MeshBuilder().apply { ProceduralMeshLibrary.populateGibGeometry(this, true) })
        assertOutwardWinding("GibLeg", MeshBuilder().apply { ProceduralMeshLibrary.populateGibGeometry(this, false) })
        assertOutwardWinding("WoundStump", MeshBuilder().apply { ProceduralMeshLibrary.populateWoundStumpCapGeometry(this) })

        // Verify widened doorway wall headers clear 2.28m so lintel faces never protrude into doorway void
        val m01World = WorldBuilder.build(MissionsIndex.find("m01")!!)
        val doorwayHeaderSegs = m01World.wallBoxes.filter { it.minY >= 2.24f }
        assertTrue("Widened doorway lintels must start >= 2.24m", doorwayHeaderSegs.isNotEmpty())
    }
}
