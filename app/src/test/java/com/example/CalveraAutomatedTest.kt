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
import com.example.core.IntelPerkType
import com.example.core.InterrogationApproach
import com.example.core.LocalScoreEntry
import com.example.core.NativeBridge
import com.example.core.OperatorAppearance
import com.example.core.PlayerLoadout
import com.example.core.QualityTier
import com.example.core.Rng
import com.example.core.RoeMode
import com.example.core.SaveData
import com.example.core.SaveManager
import com.example.core.SquadCommandType
import com.example.core.SuspectState
import com.example.core.VoiceProfile
import com.example.core.Stance
import com.example.core.WeaponTuning
import com.example.data.CatalogDB
import com.example.data.GearDB
import com.example.data.MaterialsDB
import com.example.data.RosterDB
import com.example.data.SurfaceId
import com.example.data.WeaponClass
import com.example.data.missions.MissionsIndex
import com.example.data.missions.TutorialMissionData
import com.example.firebase.AdminBootstrap
import com.example.game.GameEngine
import com.example.missions.MissionRunner
import com.example.missions.PlayerInputs
import com.example.missions.TutorialStage
import com.example.render.BlitShaderProgram
import com.example.render.CharacterAnimState
import com.example.render.CharacterAnimator
import com.example.render.CharacterPoseInput
import com.example.render.GoggleMode
import com.example.render.HeadwearMode
import com.example.render.HumanPartId
import com.example.render.MeshBuilder
import com.example.render.ModelLoader
import com.example.render.ProceduralMeshLibrary
import com.example.render.ShaderProgram
import com.example.render.ShadowShaderProgram
import com.example.ui.resolvePlacedButtons
import com.example.world.RoomPortalCuller
import com.example.world.WorldBuilder
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.hypot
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
                targetSuspect.z = -2.4f
                flashRunner.playerX = 2.6f
                flashRunner.playerZ = -0.2f
                flashRunner.playerFloor = 0
                flashRunner.playerY = 0f
                targetSuspect.floor = 0
                targetSuspect.y = 0f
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

    @Test
    fun `suite 15 - glb loader normalization, expanded 12+ room missions, light switches, doorway traps, and prop outward winding`() {
        // 1. Construct a valid binary glTF 2.0 (.glb) representing an un-normalized character mesh (+Z forward, offset Y)
        val positions = floatArrayOf(
            // Feet at y = 1.0f with asymmetric +Z toe at z = +0.38f (heels at -0.08f)
            -0.25f, 1.0f, -0.08f,
            0.25f, 1.0f, -0.08f,
            0.00f, 1.0f, 0.38f,
            // Upper torso back at z = -0.36f & crown apex at y = 4.56f (raw height = 3.56m -> scales 0.5x to 1.78m)
            0.00f, 2.80f, -0.36f,
            0.00f, 4.56f, 0.00f
        )
        val normals = floatArrayOf(
            0f, 0f, 1f,
            0f, 0f, 1f,
            0f, 0f, 1f,
            0f, 0f, -1f,
            0f, 1f, 0f
        )
        val uvs = floatArrayOf(
            0f, 0f,
            1f, 0f,
            0.5f, 1f,
            0.5f, 0.5f,
            0.5f, 0.25f
        )
        val indices = shortArrayOf(0, 1, 2, 0, 1, 3, 1, 2, 4, 2, 3, 4)

        val binRawSize = positions.size * 4 + normals.size * 4 + uvs.size * 4 + indices.size * 2
        val binPad = (4 - (binRawSize % 4)) % 4
        val binBuf = ByteBuffer.allocate(binRawSize + binPad).order(ByteOrder.LITTLE_ENDIAN)
        val posOffset = 0
        positions.forEach { binBuf.putFloat(it) }
        val normOffset = binBuf.position()
        normals.forEach { binBuf.putFloat(it) }
        val uvOffset = binBuf.position()
        uvs.forEach { binBuf.putFloat(it) }
        val idxOffset = binBuf.position()
        indices.forEach { binBuf.putShort(it) }
        repeat(binPad) { binBuf.put(0.toByte()) }
        val binBytes = binBuf.array()

        val jsonStr = """
            {
              "asset":{"version":"2.0"},
              "scene":0,
              "scenes":[{"nodes":[0]}],
              "nodes":[{"mesh":0,"translation":[0.0,0.0,0.0]}],
              "meshes":[{"primitives":[{"attributes":{"POSITION":0,"NORMAL":1,"TEXCOORD_0":2},"indices":3}]}],
              "buffers":[{"byteLength":$binRawSize}],
              "bufferViews":[
                {"buffer":0,"byteOffset":$posOffset,"byteLength":${positions.size * 4}},
                {"buffer":0,"byteOffset":$normOffset,"byteLength":${normals.size * 4}},
                {"buffer":0,"byteOffset":$uvOffset,"byteLength":${uvs.size * 4}},
                {"buffer":0,"byteOffset":$idxOffset,"byteLength":${indices.size * 2}}
              ],
              "accessors":[
                {"bufferView":0,"componentType":5126,"count":5,"type":"VEC3"},
                {"bufferView":1,"componentType":5126,"count":5,"type":"VEC3"},
                {"bufferView":2,"componentType":5126,"count":5,"type":"VEC2"},
                {"bufferView":3,"componentType":5123,"count":12,"type":"SCALAR"}
              ]
            }
        """.trimIndent().replace("\n", "")
        val jsonRaw = jsonStr.toByteArray(Charsets.UTF_8)
        val jsonPad = (4 - (jsonRaw.size % 4)) % 4
        val jsonChunkLen = jsonRaw.size + jsonPad
        val totalLen = 12 + 8 + jsonChunkLen + 8 + binBytes.size
        val glbStream = ByteArrayOutputStream(totalLen)
        val header = ByteBuffer.allocate(20).order(ByteOrder.LITTLE_ENDIAN)
        header.putInt(0x46546C67)
        header.putInt(2)
        header.putInt(totalLen)
        header.putInt(jsonChunkLen)
        header.putInt(0x4E4F534A)
        glbStream.write(header.array())
        glbStream.write(jsonRaw)
        repeat(jsonPad) { glbStream.write(' '.code) }
        val binHeader = ByteBuffer.allocate(8).order(ByteOrder.LITTLE_ENDIAN)
        binHeader.putInt(binBytes.size)
        binHeader.putInt(0x004E4942)
        glbStream.write(binHeader.array())
        glbStream.write(binBytes)

        val parsed = ModelLoader.parseGlbToNormalizedRaw(glbStream.toByteArray())
        assertTrue("GLB parser must produce non-null RawGlbGeometry", parsed != null)
        assertEquals("12 indexed vertices expected", 12, parsed!!.vertexCount)
        var minY = Float.MAX_VALUE
        var maxY = -Float.MAX_VALUE
        var footMinZ = Float.MAX_VALUE
        var footMaxZ = -Float.MAX_VALUE
        for (vi in 0 until parsed.vertexCount) {
            val y = parsed.interleavedVertices[vi * 8 + 1]
            val z = parsed.interleavedVertices[vi * 8 + 2]
            if (y < minY) minY = y
            if (y > maxY) maxY = y
            if (y <= 0.15f) {
                if (z < footMinZ) footMinZ = z
                if (z > footMaxZ) footMaxZ = z
            }
        }
        assertEquals("Normalized GLB feet must rest at Y=0", 0f, minY, 0.02f)
        assertEquals("Normalized GLB height must scale to ~1.78m", 1.78f, maxY, 0.02f)
        assertTrue("Normalized GLB asymmetric toe (+Z input) must flip to -Z forward", abs(footMinZ) > abs(footMaxZ))

        // 2. Verify all 10 missions have 12+ rooms, exterior cruisers + BearCat, valid doors & staggered squad wedge spawns
        for (m in MissionsIndex.all) {
            assertTrue("Mission ${m.id} must have >= 12 rooms (got ${m.rooms.size})", m.rooms.size >= 12)
            assertTrue("Mission ${m.id} must include police_cruiser", m.props.any { it.propType == "police_cruiser" })
            assertTrue("Mission ${m.id} must include swat_bearcat", m.props.any { it.propType == "swat_bearcat" })
            val roomIds = m.rooms.map { it.id }.toSet()
            for (d in m.doors) {
                assertTrue("Door ${d.id} in ${m.id} missing roomA ${d.roomA}", d.roomA in roomIds)
                assertTrue("Door ${d.id} in ${m.id} missing roomB ${d.roomB}", d.roomB in roomIds)
            }
            val built = WorldBuilder.build(m)
            val runner = MissionRunner(
                built = built,
                roeMode = RoeMode.DYNAMIC,
                loadout = PlayerLoadout(),
                appearance = OperatorAppearance(),
                squadIds = listOf("reyes", "okafor", "whitfield"),
                operatorLevels = SaveData.defaultOperatorLevels(),
                crowdDensity = 1.0f,
                goreLevel = GoreLevel.STANDARD
            )
            assertEquals("Mission ${m.id} must spawn 3 squadmates", 3, runner.squad.size)
            for (i in runner.squad.indices) {
                val mate = runner.squad[i]
                assertTrue(
                    "Squadmate ${mate.profile.callsign} overlaps player in ${m.id}",
                    hypot((mate.x - runner.playerX).toDouble(), (mate.z - runner.playerZ).toDouble()) >= 0.85
                )
                for (j in i + 1 until runner.squad.size) {
                    val other = runner.squad[j]
                    assertTrue(
                        "Squadmates overlap in ${m.id}",
                        hypot((mate.x - other.x).toDouble(), (mate.z - other.z).toDouble()) >= 0.70
                    )
                }
            }
        }

        // 3. Portal culler from outdoor staging sees exterior + ground floor facade rooms
        val m01 = MissionsIndex.find("m01")!!
        val m01Built = WorldBuilder.build(m01)
        val culler = RoomPortalCuller(m01.rooms, m01Built.doors)
        val outdoorVis = culler.computeVisibleRooms(m01.playerSpawnFloor, m01.playerSpawnX, m01.playerSpawnZ)
        assertTrue("Outdoor staging must see rear_lot", "rear_lot" in outdoorVis)
        assertTrue("Outdoor staging must see ground-floor facade lobby", "lobby" in outdoorVis)

        // 4. Room light switch toggle & doorway tripwire disarm / detonation
        val m04Built = WorldBuilder.build(MissionsIndex.find("m04")!!)
        val runner01 = MissionRunner(
            built = m01Built,
            roeMode = RoeMode.DYNAMIC,
            loadout = PlayerLoadout(),
            appearance = OperatorAppearance(),
            squadIds = listOf("reyes", "okafor", "whitfield"),
            operatorLevels = SaveData.defaultOperatorLevels(),
            crowdDensity = 1.0f
        )
        val darkSwitch = m01.props.firstOrNull { prop ->
            prop.propType == "light_switch_box" && !runner01.isRoomLightOn(prop.roomId)
        }
        assertTrue("m01 must have at least one light switch for a dark room", darkSwitch != null)
        runner01.playerFloor = darkSwitch!!.floor
        runner01.playerY = darkSwitch.floor * WorldBuilder.FLOOR_HEIGHT
        runner01.playerX = darkSwitch.x
        runner01.playerZ = darkSwitch.z - 0.5f
        runner01.step(0.10f, PlayerInputs())
        assertEquals("prompt_interact_light", runner01.currentPromptKey)
        runner01.interactNearest()
        assertTrue("Light switch interact must turn room lights ON", runner01.isRoomLightOn(darkSwitch.roomId))

        val runner04 = MissionRunner(
            built = m04Built,
            roeMode = RoeMode.DYNAMIC,
            loadout = PlayerLoadout(),
            appearance = OperatorAppearance(),
            squadIds = listOf("reyes", "okafor", "whitfield"),
            operatorLevels = SaveData.defaultOperatorLevels(),
            crowdDensity = 1.0f
        )
        val trappedDoor = runner04.built.doors.firstOrNull { it.tripwireActive }
        assertTrue("m04 must have at least one doorway tripwire trap", trappedDoor != null)
        runner04.playerFloor = trappedDoor!!.def.floor
        runner04.playerY = trappedDoor.def.floor * WorldBuilder.FLOOR_HEIGHT
        runner04.playerX = trappedDoor.def.x
        runner04.playerZ = trappedDoor.def.z + 0.9f
        runner04.playerStance = Stance.CROUCH
        runner04.step(0.10f, PlayerInputs())
        assertTrue("Crouching near trapped door must spot trap", trappedDoor.trapInspected)
        assertEquals("prompt_interact_trap_disarm", runner04.currentPromptKey)
        runner04.interactNearest()
        assertFalse("Interacting with spotted trap must disarm it", trappedDoor.tripwireActive)

        // Reset tripwireActive without trapInspected and test blind breach detonation
        trappedDoor.tripwireActive = true
        trappedDoor.trapInspected = false
        trappedDoor.locked = false
        runner04.nearbyDoor = trappedDoor
        val hpBefore = runner04.playerDamage.hp
        runner04.executeDoorAction("BREACH")
        assertFalse("Undisarmed tripwire must detonate on BREACH", trappedDoor.tripwireActive)
        assertTrue("Detonated tripwire must deal blast damage to nearby operator", runner04.playerDamage.hp < hpBefore)

        // 5. Outward CCW winding across all new props & outfit gear meshes
        fun assertPropOutward(name: String, populate: (MeshBuilder) -> Unit) {
            val mb = MeshBuilder().apply(populate)
            val (verts, idx) = mb.buildRawMeshData()
            assertTrue("$name has no indices", idx.isNotEmpty())
            var i = 0
            while (i + 2 < idx.size) {
                val b0 = idx[i] * 8; val b1 = idx[i + 1] * 8; val b2 = idx[i + 2] * 8
                val ux = verts[b1] - verts[b0]; val uy = verts[b1 + 1] - verts[b0 + 1]; val uz = verts[b1 + 2] - verts[b0 + 2]
                val vx = verts[b2] - verts[b0]; val vy = verts[b2 + 1] - verts[b0 + 1]; val vz = verts[b2 + 2] - verts[b0 + 2]
                val fnx = uy * vz - uz * vy; val fny = uz * vx - ux * vz; val fnz = ux * vy - uy * vx
                if (fnx * fnx + fny * fny + fnz * fnz > 1e-8f) {
                    val dot = fnx * verts[b0 + 3] + fny * verts[b0 + 4] + fnz * verts[b0 + 5]
                    assertTrue("$name tri $i inward ($dot)", dot > 0f)
                }
                i += 3
            }
        }
        for (prop in listOf("police_cruiser", "swat_bearcat", "streetlamp", "tree", "barrier", "fence_panel", "light_switch_box", "server_rack")) {
            assertPropOutward("Prop_$prop") { ProceduralMeshLibrary.populatePropGeometry(it, prop) }
        }
        assertPropOutward("Outfit_MercChestRig") { ProceduralMeshLibrary.populateMercChestRigGeometry(it) }
        assertPropOutward("Outfit_BalaclavaMask") { ProceduralMeshLibrary.populateBalaclavaMaskGeometry(it) }
        assertPropOutward("Outfit_CommsHeadset") { ProceduralMeshLibrary.populateCommsHeadsetGeometry(it) }
        assertPropOutward("Outfit_NvgMount") { ProceduralMeshLibrary.populateNvgMountGeometry(it) }
        assertPropOutward("Outfit_LimbSegment") { ProceduralMeshLibrary.populateLimbSegmentGeometry(it, 0.044f, 0.28f, 0.056f) }
        assertPropOutward("Outfit_ThirdPersonHand") { ProceduralMeshLibrary.populateThirdPersonHandGeometry(it) }
        assertPropOutward("Outfit_HairCap") { ProceduralMeshLibrary.populateHairCapGeometry(it) }
        assertPropOutward("Outfit_HoodieCollar") { ProceduralMeshLibrary.populateHoodieCollarGeometry(it) }
        assertPropOutward("Outfit_TacticalGoggles") { ProceduralMeshLibrary.populateTacticalGogglesGeometry(it) }
    }

    @Test
    fun `suite 16 - human_base glb 15-part slicing, CharacterAnimator pose solving, mag socket seating, and Mission Select or Unified Armory Studio`() {
        // 1. Slice real human_base.glb asset into 15 articulated body parts and verify zero A-pose binding
        val glbFile = listOf(
            File("src/main/assets/models/human_base.glb"),
            File("app/src/main/assets/models/human_base.glb")
        ).firstOrNull { it.exists() }
        assertTrue("human_base.glb must exist in assets/models", glbFile != null)

        val rawHuman = ModelLoader.parseGlbToNormalizedRaw(glbFile!!.readBytes())
        assertTrue("human_base.glb must parse cleanly", rawHuman != null)
        val slicedRig = ModelLoader.sliceNormalizedHumanRig(rawHuman!!)
        assertTrue("sliceNormalizedHumanRig must succeed on human_base.glb", slicedRig != null)
        for (partId in HumanPartId.entries) {
            val part = slicedRig!!.parts[partId]
            assertTrue("Missing or empty body part $partId", part != null && part.vertexCount >= 3)
        }
        assertTrue(
            "Measured A-pose bind abduction angle should be non-trivial (${slicedRig!!.leftArmBindAngleDeg})",
            abs(slicedRig.leftArmBindAngleDeg) > 12f
        )

        // 2. CharacterAnimator real-time pose solver checks (zero A-pose / zero T-pose)
        val readyPose = CharacterAnimator.solvePose(CharacterPoseInput(timeSec = 1.2f, armed = true, isSwat = true))
        assertEquals(CharacterAnimState.TACTICAL_READY, readyPose.state)
        assertTrue("Tactical ready left upper arm must swing forward (< -20 deg): ${readyPose.leftUpperArm.pitchX}", readyPose.leftUpperArm.pitchX < -20f)
        assertTrue("Tactical ready left forearm must bend at elbow (< -30 deg): ${readyPose.leftForearm.pitchX}", readyPose.leftForearm.pitchX < -30f)
        assertTrue("Tactical ready right forearm must bend onto grip (< -30 deg): ${readyPose.rightForearm.pitchX}", readyPose.rightForearm.pitchX < -30f)

        val walkPoseA = CharacterAnimator.solvePose(CharacterPoseInput(timeSec = 0.25f, moveSpeed = 2.6f, armed = true))
        val walkPoseB = CharacterAnimator.solvePose(CharacterPoseInput(timeSec = 0.75f, moveSpeed = 2.6f, armed = true))
        assertEquals(CharacterAnimState.WALK_STRIDE, walkPoseA.state)
        assertTrue(
            "Opposite thighs must swing opposing directions in stride",
            walkPoseA.leftThigh.pitchX * walkPoseA.rightThigh.pitchX < 0f
        )
        assertTrue(
            "Thigh stride must animate smoothly over time",
            abs(walkPoseA.leftThigh.pitchX - walkPoseB.leftThigh.pitchX) > 10f
        )

        val surrenderPose = CharacterAnimator.solvePose(CharacterPoseInput(handsUp = true, kneeling = false, armed = false))
        assertEquals(CharacterAnimState.SURRENDER_HANDS_UP, surrenderPose.state)
        assertTrue("Surrender arms must raise overhead (< -130 deg)", surrenderPose.leftUpperArm.pitchX < -130f && surrenderPose.rightUpperArm.pitchX < -130f)

        val kneelPose = CharacterAnimator.solvePose(CharacterPoseInput(handsUp = true, kneeling = true, armed = false))
        assertEquals(CharacterAnimState.KNEEL_RESTRAINED, kneelPose.state)
        assertTrue("Kneeling must flex thighs and calves", kneelPose.leftThigh.pitchX < -60f && kneelPose.leftCalf.pitchX > 90f)

        val downedPose = CharacterAnimator.solvePose(CharacterPoseInput(downed = true))
        assertEquals(CharacterAnimState.DOWNED, downedPose.state)
        assertTrue("Downed pitch must collapse body horizontally", downedPose.downedPitchDeg >= 80f)

        // 3. Magazine socket geometry non-clipping & Armory bench clearance invariants
        for (wc in listOf(WeaponClass.SMG, WeaponClass.CARBINE, WeaponClass.BATTLE_RIFLE, WeaponClass.MARKSMAN)) {
            for (ext in listOf(false, true)) {
                val spec = ProceduralMeshLibrary.computeMagSocketSpec(wc, ext)
                assertTrue("$wc ext=$ext magMaxZ (${spec.magMaxZ}) must stay ahead of trigger guard (${spec.trigGuardMinZ})", spec.magMaxZ < spec.trigGuardMinZ)
                assertTrue("$wc ext=$ext magTopY (${spec.magTopY}) must seat below upper receiver (${spec.upperRecMinY})", spec.magTopY <= spec.upperRecMinY)
                assertTrue("$wc ext=$ext magBottomY (${spec.magBottomY}) must clear Armory pedestal (-0.32f)", spec.magBottomY > -0.32f)
            }
        }

        // 4. Mission Select -> Briefing -> Mission navigation + Unified Armory Studio tabs/targets/presets
        val tempDir = Files.createTempDirectory("calvera_suite16_test_").toFile()
        try {
            val engine = GameEngine(tempDir, firebaseRepo = null)
            try {
                engine.completePendingTransition()
                assertEquals(GameMode.MAIN_MENU, engine.uiState.value.mode)

                engine.openMissionSelect(fromMainMenu = true)
                assertEquals(GameMode.MISSION_SELECT, engine.uiState.value.mode)

                engine.openBriefing("m01")
                assertEquals(GameMode.BRIEFING, engine.uiState.value.mode)

                engine.returnFromBriefing()
                assertEquals(GameMode.MISSION_SELECT, engine.uiState.value.mode)

                engine.openBriefing("m01")
                engine.launchSelectedMission(withLoadingScreen = false)
                assertEquals(GameMode.MISSION, engine.uiState.value.mode)

                engine.openArmoryStudio(fromMainMenu = true)
                assertEquals(GameMode.ARMORY_STUDIO, engine.uiState.value.mode)
                assertTrue("Unified Armory Studio opens on full-body operator showcase by default", engine.uiState.value.armoryInspectOperator)
                assertEquals(0, engine.uiState.value.armoryTab)
                assertEquals("SELF", engine.uiState.value.armoryTargetId)

                engine.setArmoryTab(1)
                assertEquals(1, engine.uiState.value.armoryTab)
                assertTrue(engine.uiState.value.armoryInspectOperator)

                engine.setArmoryTarget("reyes")
                assertEquals("reyes", engine.uiState.value.armoryTargetId)
                engine.applyArmoryPreset("HEAVY")
                assertEquals("armor_heavy_plate", engine.targetAppearance(targetId = "reyes").torsoArmorId)
                assertEquals("helm_full_face", engine.targetAppearance(targetId = "reyes").helmetId)

                // Reload persistence check for squad overrides
                val reloaded = SaveManager(tempDir).loadCareer()
                assertEquals("armor_heavy_plate", reloaded.squadAppearanceOverrides["reyes"]?.torsoArmorId)
            } finally {
                engine.shutdown()
            }
        } finally {
            tempDir.deleteRecursively()
        }

        // 5. I18n EN/ID parity & zero exclamation marks check
        assertEquals("EN and ID key sets must remain identical", I18n.EN.keys, I18n.ID.keys)
        assertTrue("Zero exclamation marks in EN strings", I18n.EN.values.none { it.contains("!") })
        assertTrue("Zero exclamation marks in ID strings", I18n.ID.values.none { it.contains("!") })
    }

    @Test
    fun `suite 17 - killhouse tutorial 4-stage flow, HQ interrogation intel perks, BodyCam HUD sync, and HD prop winding`() {
        // 1. Tutorial mission lookup preserves 10 campaign missions in MissionsIndex.all
        assertEquals(10, MissionsIndex.all.size)
        val tutMission = MissionsIndex.find("tutorial_killhouse")!!
        assertEquals("tutorial_killhouse", tutMission.id)
        assertTrue(tutMission.rooms.any { it.id == "optics_bay" && !it.defaultLightOn })
        assertTrue(tutMission.doors.any { it.id == "d_kh_breach" && it.hasTripwireTrap })

        // 2. HQ Interrogation Room & station verification
        val hqMission = WorldBuilder.createHqMissionData()
        assertTrue("HQ must include hq_interrogation room", hqMission.rooms.any { it.id == "hq_interrogation" })
        val hqBuilt = WorldBuilder.build(hqMission)
        assertTrue(
            "HQ must contain INTERROGATE station",
            hqBuilt.hqStations.any { it.actionType == "INTERROGATE" && it.promptKey == "prompt_interact_interrogate" }
        )

        // 3. Outward CCW winding for interrogation props & HD vehicle parts
        fun assertPropOutward(name: String, populate: (MeshBuilder) -> Unit) {
            val mb = MeshBuilder().apply(populate)
            val (verts, idx) = mb.buildRawMeshData()
            assertTrue("$name has no indices", idx.isNotEmpty())
            var i = 0
            while (i + 2 < idx.size) {
                val b0 = idx[i] * 8; val b1 = idx[i + 1] * 8; val b2 = idx[i + 2] * 8
                val ux = verts[b1] - verts[b0]; val uy = verts[b1 + 1] - verts[b0 + 1]; val uz = verts[b1 + 2] - verts[b0 + 2]
                val vx = verts[b2] - verts[b0]; val vy = verts[b2 + 1] - verts[b0 + 1]; val vz = verts[b2 + 2] - verts[b0 + 2]
                val fnx = uy * vz - uz * vy; val fny = uz * vx - ux * vz; val fnz = ux * vy - uy * vx
                if (fnx * fnx + fny * fny + fnz * fnz > 1e-8f) {
                    val dot = fnx * verts[b0 + 3] + fny * verts[b0 + 4] + fnz * verts[b0 + 5]
                    assertTrue("$name tri $i faces inward ($dot)", dot > 0f)
                }
                i += 3
            }
        }
        for (prop in listOf("interrogation_table", "metal_chair", "police_cruiser", "swat_bearcat", "car")) {
            assertPropOutward("HDProp_$prop") { ProceduralMeshLibrary.populatePropGeometry(it, prop) }
        }

        // 4. End-to-end GameEngine verification: Killhouse Tutorial (+350 CR once), Body Cam sync, and Interrogation Intel
        val tempDir = Files.createTempDirectory("calvera_suite17_test_").toFile()
        try {
            val engine = GameEngine(tempDir, firebaseRepo = null)
            try {
                engine.completePendingTransition()
                assertEquals(GameMode.MAIN_MENU, engine.uiState.value.mode)

                // Day-1 pre-captured suspect seeded in save & renderer
                assertTrue(engine.uiState.value.save.detainedSuspects.any { it.id == "marcus_vance" })
                assertEquals(1, engine.glRenderer.hqDetainedSuspectCount)
                val startCredits = engine.uiState.value.save.credits

                // Launch Killhouse Tutorial (full 3-operator squad joins)
                engine.launchTutorial(withLoadingScreen = false)
                assertEquals(GameMode.MISSION, engine.uiState.value.mode)
                val tutRunner = engine.activeRunner!!
                assertTrue(tutRunner.isTutorial)
                assertEquals(3, tutRunner.squad.size)
                assertEquals(TutorialStage.MOVEMENT_STANCE, tutRunner.tutorialStage)

                // Body Cam toggle from mission syncs HudSnapshot and TacticalGLRenderer immediately
                assertFalse(engine.uiState.value.hud.bodyCamActive)
                engine.toggleBodyCam()
                assertTrue(engine.uiState.value.save.options.bodyCamEnabled)
                assertTrue(engine.uiState.value.hud.bodyCamActive)
                assertTrue(engine.glRenderer.bodyCamEnabled)
                engine.toggleBodyCam()
                assertFalse(engine.uiState.value.hud.bodyCamActive)

                // Pause sim thread while stepping deterministic 4-stage Killhouse progression
                engine.togglePaused()
                assertTrue(engine.uiState.value.paused)

                // Stage 1 -> Stage 2: Move, crouch, and lean
                tutRunner.setCrouch(true)
                repeat(15) {
                    tutRunner.step(1f / 60f, PlayerInputs(moveForward = 1.0f, leanDir = 1))
                }
                assertEquals(TutorialStage.OPTICS_DARKNESS, tutRunner.tutorialStage)

                // Stage 2 -> Stage 3: Activate weapon light inside night optics drill
                tutRunner.lightOn = true
                tutRunner.step(1f / 60f, PlayerInputs())
                assertEquals(TutorialStage.BREACH_AND_TRAP, tutRunner.tutorialStage)

                // Stage 3 -> Stage 4: Disarm d_kh_breach tripwire & breach door
                val breachDoor = tutRunner.built.doors.first { it.def.id == "d_kh_breach" }
                tutRunner.playerFloor = breachDoor.def.floor
                tutRunner.playerY = 0f
                tutRunner.playerX = breachDoor.def.x
                tutRunner.playerZ = breachDoor.def.z + 0.9f
                tutRunner.setCrouch(true)
                tutRunner.step(0.10f, PlayerInputs())
                assertTrue(breachDoor.trapInspected)
                tutRunner.interactNearest()
                assertFalse("Killhouse tripwire must disarm on interact", breachDoor.tripwireActive)
                breachDoor.locked = false
                tutRunner.nearbyDoor = breachDoor
                tutRunner.executeDoorAction("BREACH")
                tutRunner.step(1f / 60f, PlayerInputs())
                assertEquals(TutorialStage.ROE_COMPLIANCE, tutRunner.tutorialStage)

                // Stage 4 -> Complete: Shout compliance, arrest suspects, rescue hostage, bag evidence
                tutRunner.playerX = 0f
                tutRunner.playerZ = -18.5f
                tutRunner.issueCommand(SquadCommandType.CALL_OUT)
                for (s in tutRunner.suspects) {
                    s.state = SuspectState.SURRENDERED
                    s.cuffed = true
                }
                tutRunner.civilians.filter { it.isHostage }.forEach { it.restrained = false }
                tutRunner.remainingEvidence.clear()
                tutRunner.step(1f / 60f, PlayerInputs())
                assertEquals(TutorialStage.COMPLETE, tutRunner.tutorialStage)
                assertTrue("Tutorial completion must finish mission", tutRunner.missionEnded)
                assertTrue(tutRunner.debriefSummary!!.missionSuccess)

                // Unpause so sim thread commits debrief + one-time +350 CR bonus
                engine.togglePaused()
                val deadlineMs = System.currentTimeMillis() + 1000L
                while (engine.uiState.value.mode != GameMode.DEBRIEF && System.currentTimeMillis() < deadlineMs) {
                    Thread.sleep(20L)
                }
                assertEquals(GameMode.DEBRIEF, engine.uiState.value.mode)
                assertTrue(engine.uiState.value.save.tutorialCompleted)
                assertEquals(startCredits + 350, engine.uiState.value.save.credits)

                // Replay Killhouse Tutorial: awards 0 bonus credits after first clear
                engine.launchTutorial(withLoadingScreen = false)
                engine.togglePaused()
                val replayRunner = engine.activeRunner!!
                replayRunner.tutorialStage = TutorialStage.COMPLETE
                replayRunner.suspects.forEach { it.state = SuspectState.SURRENDERED; it.cuffed = true }
                replayRunner.civilians.filter { it.isHostage }.forEach { it.restrained = false }
                replayRunner.remainingEvidence.clear()
                replayRunner.finishMission(true)
                engine.togglePaused()
                val replayDeadlineMs = System.currentTimeMillis() + 1000L
                while (engine.uiState.value.mode != GameMode.DEBRIEF && System.currentTimeMillis() < replayDeadlineMs) {
                    Thread.sleep(20L)
                }
                assertEquals(GameMode.DEBRIEF, engine.uiState.value.mode)
                assertEquals(startCredits + 350, engine.uiState.value.save.credits)

                // Interrogate pre-captured Day-1 suspect Marcus Vance -> unlock THREAT_COUNT + 120 CR
                engine.enterHq(withLoadingScreen = false)
                engine.openInterrogationModal()
                assertTrue(engine.uiState.value.showInterrogationModal)
                assertEquals("marcus_vance", engine.uiState.value.selectedDetainedSuspectId)
                repeat(4) {
                    engine.submitInterrogationApproach(InterrogationApproach.PRESENT_EVIDENCE)
                }
                val vance = engine.uiState.value.save.detainedSuspects.first { it.id == "marcus_vance" }
                assertTrue("Marcus Vance composure should break to 0", vance.interrogated)
                assertTrue(IntelPerkType.THREAT_COUNT in engine.uiState.value.save.unlockedIntelPerks)
                assertEquals(startCredits + 350 + 120, engine.uiState.value.save.credits)
                engine.closeInterrogationModal()
                assertFalse(engine.uiState.value.showInterrogationModal)

                // Verify persistence via encrypted SaveManager reload
                val reloaded = SaveManager(tempDir).loadCareer()
                assertTrue(reloaded.tutorialCompleted)
                assertTrue(IntelPerkType.THREAT_COUNT in reloaded.unlockedIntelPerks)
                assertTrue(reloaded.detainedSuspects.first { it.id == "marcus_vance" }.interrogated)

                // Live arrest in campaign mission captures suspect into HQ holding
                engine.selectMissionInBriefing("m01")
                engine.launchSelectedMission(withLoadingScreen = false)
                engine.togglePaused()
                val m01Runner = engine.activeRunner!!
                val captured = m01Runner.suspects.first()
                captured.state = SuspectState.SURRENDERED
                captured.cuffed = true
                m01Runner.finishMission(true)
                engine.togglePaused()
                val m01DeadlineMs = System.currentTimeMillis() + 1000L
                while (engine.uiState.value.mode != GameMode.DEBRIEF && System.currentTimeMillis() < m01DeadlineMs) {
                    Thread.sleep(20L)
                }
                assertEquals(GameMode.DEBRIEF, engine.uiState.value.mode)
                assertTrue(
                    "Arrested m01 suspect must appear in detainedSuspects",
                    engine.uiState.value.save.detainedSuspects.any { it.missionId == "m01" && it.name == captured.spawn.displayName }
                )
                assertEquals(engine.uiState.value.save.detainedSuspects.size, engine.glRenderer.hqDetainedSuspectCount)
            } finally {
                engine.shutdown()
            }
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun suite18_compactLeftArmEnclosedPerimetersAndUniqueFaces() {
        // 1. Outward CCW triangle winding for all new facial, headgear, tactical fortification, and roof truss meshes
        fun assertBuilderOutward(name: String, populate: (MeshBuilder) -> Unit): MeshBuilder {
            val mb = MeshBuilder().apply { populate(this) }
            val (verts, idx) = mb.buildRawMeshData()
            assertTrue("$name must emit geometry", idx.isNotEmpty() && idx.size % 3 == 0)
            var i = 0
            while (i + 2 < idx.size) {
                val b0 = idx[i] * 8; val b1 = idx[i + 1] * 8; val b2 = idx[i + 2] * 8
                val ux = verts[b1] - verts[b0]; val uy = verts[b1 + 1] - verts[b0 + 1]; val uz = verts[b1 + 2] - verts[b0 + 2]
                val vx = verts[b2] - verts[b0]; val vy = verts[b2 + 1] - verts[b0 + 1]; val vz = verts[b2 + 2] - verts[b0 + 2]
                val fnx = uy * vz - uz * vy; val fny = uz * vx - ux * vz; val fnz = ux * vy - uy * vx
                if (fnx * fnx + fny * fny + fnz * fnz > 1e-8f) {
                    val dot = fnx * verts[b0 + 3] + fny * verts[b0 + 4] + fnz * verts[b0 + 5]
                    assertTrue("$name tri $i faces inward ($dot)", dot > 0f)
                }
                i += 3
            }
            return mb
        }

        val balaclavaMb = assertBuilderOutward("balaclava_open_eye") { ProceduralMeshLibrary.populateBalaclavaMaskGeometry(it) }
        assertBuilderOutward("lower_gaiter") { ProceduralMeshLibrary.populateLowerGaiterGeometry(it) }
        assertBuilderOutward("tactical_cap") { ProceduralMeshLibrary.populateTacticalCapGeometry(it) }
        assertBuilderOutward("eye_sclera") { ProceduralMeshLibrary.populateEyeScleraGeometry(it) }
        assertBuilderOutward("eye_iris") { ProceduralMeshLibrary.populateEyeIrisGeometry(it) }
        assertBuilderOutward("eye_pupil_lids") { ProceduralMeshLibrary.populateEyePupilAndLidsGeometry(it) }
        assertBuilderOutward("eyebrow") { ProceduralMeshLibrary.populateEyebrowGeometry(it) }
        assertBuilderOutward("helmet_chin_strap") { ProceduralMeshLibrary.populateHelmetChinStrapGeometry(it) }
        assertBuilderOutward("goggle_frame") { ProceduralMeshLibrary.populateGoggleFrameGeometry(it) }
        assertBuilderOutward("goggle_lenses") { ProceduralMeshLibrary.populateTacticalGogglesGeometry(it) }
        assertBuilderOutward("steel_roof_truss") { ProceduralMeshLibrary.populateSteelRoofTrussGeometry(it, 18f, 10f, 3.05f, 0.72f) }
        for (fh in 0..3) assertBuilderOutward("facial_hair_$fh") { ProceduralMeshLibrary.populateFacialHairGeometry(it, fh) }
        for (hs in 0..4) assertBuilderOutward("hair_style_$hs") { ProceduralMeshLibrary.populateHairStyleGeometry(it, hs) }
        for (prop in listOf("hesco_bastion", "sandbag_wall", "range_barricade", "floodlight_tripod")) {
            assertBuilderOutward("fortification_$prop") { ProceduralMeshLibrary.populatePropGeometry(it, prop) }
        }

        // 2. Verify open-eye balaclava leaves eye slots [z > 0.090f, y in 1.630..1.674f, abs(x) in 0.024..0.068f] uncovered
        val (bVerts, bIdx) = balaclavaMb.buildRawMeshData()
        var ti = 0
        while (ti < bIdx.size) {
            val v0 = bIdx[ti] * 8; val v1 = bIdx[ti + 1] * 8; val v2 = bIdx[ti + 2] * 8
            val cx = (bVerts[v0] + bVerts[v1] + bVerts[v2]) / 3f
            val cy = (bVerts[v0 + 1] + bVerts[v1 + 1] + bVerts[v2 + 1]) / 3f
            val cz = (bVerts[v0 + 2] + bVerts[v1 + 2] + bVerts[v2 + 2]) / 3f
            val blocksEye = cz > 0.095f && cy in 1.634f..1.670f && kotlin.math.abs(cx) in 0.022f..0.056f
            assertFalse("Balaclava triangle $ti occluded eye window at ($cx,$cy,$cz)", blocksEye)
            ti += 3
        }

        // 3. Compact upward-angled 1P left support arm pose across weapons and phases
        for (wc in listOf(WeaponClass.CARBINE, WeaponClass.SMG, WeaponClass.SHOTGUN, WeaponClass.PISTOL, WeaponClass.BATON)) {
            for (ads in floatArrayOf(0f, 1f)) {
                for (rel in floatArrayOf(0f, 0.2f, 0.5f, 0.85f)) {
                    val armPose = ProceduralMeshLibrary.computeFirstPersonLeftArmPose(wc, hasGrip = true, adsBlend = ads, reloadFrac = rel)
                    assertTrue("Arm pitch must angle sharply upward ($wc ads=$ads rel=$rel)", armPose.armPitchDeg in 36f..46f)
                    assertTrue("Arm yaw must angle inward toward forend ($wc)", armPose.armYawDeg < -12f)
                }
            }
        }

        // 4. Expanded Killhouse staging yard & enclosed >= 4.5m perimeter concrete walls in Killhouse & campaign
        val killhouse = TutorialMissionData.killhouse()
        val staging = killhouse.rooms.first { it.id == "staging_yard" }
        val stagingArea = (staging.maxX - staging.minX) * (staging.maxZ - staging.minZ)
        assertTrue("Killhouse staging yard must be expanded (>= 280 m^2, got $stagingArea)", stagingArea >= 280f)
        val builtKh = WorldBuilder.build(killhouse)
        val khTallWalls = builtKh.wallBoxes.filter { box ->
            box.maxY - box.minY >= 4.5f && (
                kotlin.math.abs(box.minX - staging.minX) < 0.6f ||
                kotlin.math.abs(box.maxX - staging.maxX) < 0.6f ||
                kotlin.math.abs(box.maxZ - staging.maxZ) < 0.6f
            )
        }
        assertTrue("Killhouse must enclose outdoor yard with >= 4.5m concrete perimeter walls", khTallWalls.size >= 3)

        val m01Built = WorldBuilder.build(MissionsIndex.find("m01")!!)
        assertTrue(
            "Campaign exterior compounds must emit >= 4.5m concrete perimeter walls",
            m01Built.wallBoxes.any { it.maxY - it.minY >= 4.5f }
        )

        // 5. Unique facial/look profiles across all 8 SWAT roster operators, suspects (including Unknown male), and civilians
        val rosterProfiles = RosterDB.operators.map { ProceduralMeshLibrary.resolveRosterVisualProfile(it, null) }
        val rosterSigs = rosterProfiles.map { "${it.skinHex}_${it.eyeHex}_${it.hairStyleMeshIdx}_${it.facialHairMeshIdx}_${it.headwearMode}_${it.goggleMode}" }.toSet()
        assertEquals("Every SWAT roster operator must have a unique look & face", RosterDB.operators.size, rosterSigs.size)
        for (op in RosterDB.operators) {
            val prof = ProceduralMeshLibrary.resolveRosterVisualProfile(op, null)
            if (op.voiceProfile == VoiceProfile.MID_FEMALE || op.voiceProfile == VoiceProfile.HIGH_FEMALE) {
                assertEquals("Female operator ${op.id} must have clean-shaven face", -1, prof.facialHairMeshIdx)
            }
        }

        val m01Suspects = MissionsIndex.find("m01")!!.actors.filter { it.roleType == "SUSPECT" }
        val suspectSigs = m01Suspects.mapIndexed { idx, sp ->
            val p = ProceduralMeshLibrary.resolveSuspectVisualProfile(sp, "m01", idx)
            if (ProceduralMeshLibrary.isLikelyFemaleName(sp.displayName)) {
                assertEquals(-1, p.facialHairMeshIdx)
            }
            "${p.skinHex}_${p.eyeHex}_${p.hairStyleMeshIdx}_${p.facialHairMeshIdx}_${p.headwearMode}_${p.torsoHex}"
        }.toSet()
        assertTrue("Suspects in mission m01 must each have unique visual traits", suspectSigs.size >= m01Suspects.size)

        val m03Actors = MissionsIndex.find("m03")!!.actors
        val civs = m03Actors.filter { it.roleType != "SUSPECT" }
        val civSigs = civs.mapIndexed { idx, sp ->
            val p = ProceduralMeshLibrary.resolveCivilianVisualProfile(sp, "m03", idx)
            if (ProceduralMeshLibrary.isLikelyFemaleName(sp.displayName)) {
                assertEquals(-1, p.facialHairMeshIdx)
            }
            "${p.skinHex}_${p.eyeHex}_${p.hairStyleMeshIdx}_${p.facialHairMeshIdx}_${p.headwearMode}_${p.torsoHex}"
        }.toSet()
        assertTrue("Civilians/hostages must each have varied unique faces & outfits", civSigs.size >= civs.size.coerceAtLeast(1))

        val helmetDefault = ProceduralMeshLibrary.resolveAppearanceVisualProfile(
            OperatorAppearance(helmetId = "helm_low_profile", accessoryIds = emptyList()),
            "test_op"
        )
        assertEquals(GoggleMode.ON_HELMET_FOREHEAD, helmetDefault.goggleMode)
        val goggleOverEyes = ProceduralMeshLibrary.resolveAppearanceVisualProfile(
            OperatorAppearance(helmetId = "helm_low_profile", accessoryIds = listOf("acc_goggles")),
            "test_op"
        )
        assertEquals(GoggleMode.OVER_EYES_CLEAR, goggleOverEyes.goggleMode)
        val fullVisor = ProceduralMeshLibrary.resolveAppearanceVisualProfile(
            OperatorAppearance(helmetId = "helm_full_face"),
            "test_op"
        )
        assertEquals(HeadwearMode.HELMET_FULL_VISOR, fullVisor.headwearMode)
        assertEquals(GoggleMode.NONE, fullVisor.goggleMode)
    }
}
