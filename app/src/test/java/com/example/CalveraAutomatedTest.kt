package com.example

import com.example.combat.Ballistics
import com.example.core.AppLanguage
import com.example.core.AudioSynth
import com.example.core.DefaultHudLayout
import com.example.core.HitZone
import com.example.core.HudButtonLayout
import com.example.core.I18n
import com.example.core.LocalScoreEntry
import com.example.core.PlayerLoadout
import com.example.core.QualityTier
import com.example.core.Rng
import com.example.core.RoeMode
import com.example.core.SaveData
import com.example.core.SaveManager
import com.example.core.VoiceProfile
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
import java.nio.file.Files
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

        // Base 40, distance 20 <= range 50 -> falloff 1.0, pen 0.80, HEAD 2.5, 50% armor -> 40 * 1 * 0.8 * 2.5 * 0.5 = 40.0
        val dmg = Ballistics.computeDamage(
            baseDamage = 40f,
            distanceM = 20f,
            effectiveRangeM = 50f,
            penetrationFactor = drywallPen,
            zone = HitZone.HEAD,
            protectionPct = 50f
        )
        assertEquals(40.0f, dmg, 0.01f)

        // Zero effectiveRange guard + 95% armor clamp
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

            // Build world and step 10 physics ticks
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
    fun `suite 6 - save manager round trip preserves unlocks credits and hud layout`() {
        val tempDir = Files.createTempDirectory("calvera_test_").toFile()
        try {
            val sm = SaveManager(tempDir)
            val original = SaveData(
                careerDay = 4,
                credits = 2750,
                unlockedItems = SaveData.defaultStartItems() + "corvane_ar5",
                unlockedMissions = setOf("m01", "m02", "m03"),
                missionRanks = mapOf("m01" to "S", "m02" to "A")
            )
            sm.saveCareer(original)
            val loaded = sm.loadCareer()
            assertEquals(4, loaded.careerDay)
            assertEquals(2750, loaded.credits)
            assertTrue("corvane_ar5" in loaded.unlockedItems)
            assertTrue("m03" in loaded.unlockedMissions)
            assertEquals("S", loaded.missionRanks["m01"])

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

        // Mission squad positions & yaws must be 100% decoupled from camera panning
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
        assertTrue("Camera should have panned 150 deg", kotlin.math.abs(mRunnerA.playerYawDeg - 150f) < 0.01f)
        for (i in mRunnerA.squad.indices) {
            assertEquals(mRunnerB.squad[i].x, mRunnerA.squad[i].x, 0.001f)
            assertEquals(mRunnerB.squad[i].z, mRunnerA.squad[i].z, 0.001f)
            assertEquals(mRunnerB.squad[i].yawDeg, mRunnerA.squad[i].yawDeg, 0.001f)
        }
        val m01 = m01A

        // Door wedge blocks NavGrid cell and breach opens & unblocks NavGrid cell immediately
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
    fun `suite 8 - quality tier medium config and hud non-overlap spacing across 16x9 and 20x9`() {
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
            assertEquals(14, rects.size)
            for (r in rects) {
                assertTrue("Button ${r.key} smaller than 64dp: ${r.sizeDp}", r.sizeDp >= 64)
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
    fun `suite 9 - admin bootstrap verification passcode validation and salted sha256 hash`() {
        assertTrue(AdminBootstrap.isBootstrappedAdminEmail("imamrahmayadi1650@gmail.com", true))
        assertTrue(AdminBootstrap.isBootstrappedAdminEmail("ImamRahmayadi1650@gmail.com", true))
        assertFalse(AdminBootstrap.isBootstrappedAdminEmail("imamrahmayadi1650@gmail.com", false))
        assertFalse(AdminBootstrap.isBootstrappedAdminEmail("player@example.com", true))

        assertFalse(AdminBootstrap.isValidNewPasscode("short7", "short7"))
        assertFalse(AdminBootstrap.isValidNewPasscode("longpass1", "longpass2"))
        assertFalse(AdminBootstrap.isValidNewPasscode("        ", "        "))
        assertTrue(AdminBootstrap.isValidNewPasscode("Tactical99", "Tactical99"))

        val h1 = AdminBootstrap.hashPasscode("uid_a", "Tactical99")
        val h2 = AdminBootstrap.hashPasscode("uid_b", "Tactical99")
        assertEquals(64, h1.length)
        assertFalse(h1.contains("Tactical99"))
        assertNotEquals(h1, h2)
    }

    @Test
    fun `suite 10 - offline admin username password auth full arsenal and local management work without firebase`() {
        val tempDir = Files.createTempDirectory("calvera_admin_test_").toFile()
        try {
            val sm = SaveManager(tempDir)
            sm.saveCareer(
                SaveData(
                    careerDay = 3,
                    credits = 1500,
                    unlockedMissions = setOf("m01", "m02"),
                    localScores = listOf(
                        LocalScoreEntry("s_pub", "Mercer", "m01", "S", 9200, 140, "DYNAMIC", isAdmin = false),
                        LocalScoreEntry("s_adm", "Cmdr", "m02", "A", 9900, 120, "LETHAL", isAdmin = true)
                    )
                )
            )
            val engine = GameEngine(tempDir, firebaseRepo = null)
            try {
                assertFalse(engine.isAdminActive())
                assertFalse(engine.uiState.value.cloud.hasLocalAdminAccount)
                assertEquals(1, engine.uiState.value.cloud.leaderboard.size)
                assertEquals("s_pub", engine.uiState.value.cloud.leaderboard.first().id)

                // Invalid setup rejected
                engine.createLocalAdmin("ab", "AdminPass99", "AdminPass99")
                assertEquals("admin_setup_err", engine.uiState.value.cloud.adminAuthErrorKey)
                assertFalse(engine.isAdminActive())

                // Valid setup creates salted SHA-256 hash and signs in offline admin
                engine.createLocalAdmin("Commander", "AdminPass99", "AdminPass99")
                assertTrue(engine.isAdminActive())
                assertTrue(engine.uiState.value.cloud.hasLocalAdminAccount)
                assertEquals("", engine.uiState.value.cloud.adminAuthErrorKey)
                val saveJson = java.io.File(tempDir, "save.json").readText()
                assertFalse("Plaintext password must never be saved", saveJson.contains("AdminPass99"))
                assertTrue(saveJson.contains("Commander"))

                // Logout & verify failed vs successful login
                engine.logoutLocalAdmin()
                assertFalse(engine.isAdminActive())
                engine.loginLocalAdmin("Commander", "WrongPass99")
                assertEquals("admin_login_err", engine.uiState.value.cloud.adminAuthErrorKey)
                assertFalse(engine.isAdminActive())
                engine.loginLocalAdmin("commander", "AdminPass99")
                assertTrue(engine.isAdminActive())

                // Admin full arsenal unlocks all missions and catalog items
                assertFalse(engine.isMissionUnlocked("m10"))
                engine.toggleAdminFullArsenal(true)
                assertTrue(engine.isAdminFullArsenalActive())
                assertTrue(engine.isMissionUnlocked("m10"))
                assertTrue(engine.isItemUnlocked("corvane_ar5"))

                // Admin panel populates offline users & scores, supports score delete + progress reset while preserving admin account
                engine.openAdminPanel(true)
                assertEquals(1, engine.uiState.value.cloud.adminUsers.size)
                assertEquals(2, engine.uiState.value.cloud.adminScores.size)

                engine.adminDeleteScore("s_pub")
                assertEquals(1, engine.uiState.value.cloud.adminScores.size)
                assertEquals(0, engine.uiState.value.cloud.leaderboard.size)

                engine.adminResetUserProgress("local_player")
                assertEquals(1, engine.uiState.value.save.careerDay)
                assertEquals(400, engine.uiState.value.save.credits)
                assertFalse(engine.isMissionUnlocked("m10"))
                assertEquals("Commander", engine.uiState.value.save.localAdminUsername)
                assertTrue(engine.uiState.value.save.localAdminPassHash.isNotBlank())
            } finally {
                engine.shutdown()
            }
        } finally {
            tempDir.deleteRecursively()
        }
    }
}
