package com.example.missions

import com.example.data.missions.RuleModuleType

enum class NegotiationOption {
    CALM,
    FIRM,
    SILENT,
    EMPATHIC
}

class RuleModuleState(val type: RuleModuleType) {
    // M3 / M10 Negotiation
    var negotiationRound: Int = 0
    val maxNegotiationRounds: Int = if (type == RuleModuleType.ESCAPE_HELI) 1 else 3
    var negotiationScore: Int = 0
    var negotiationActive: Boolean = false
    var negotiationCompleted: Boolean = false

    // M4 Lookout Backup
    var backupTimerSec: Float = 95f
    var backupCalled: Boolean = false

    // M5 Warrant
    val violatedRooms: MutableSet<String> = HashSet()
    var hasMasterKey: Boolean = false

    // M6 Bomb
    var bombTimerSec: Float = 360f
    var bombDisarmed: Boolean = false
    var bombModalOpen: Boolean = false
    var bombCorrectWire: Int = 0 // 0=Amber, 1=Slate, 2=White

    // M8 Witness
    var witnessTrust: Float = 55f
    var witnessAtGate: Boolean = false

    // M10 HVT Escape
    var heliEscapeTimerSec: Float = 180f
    var hvtEscaped: Boolean = false

    fun applyNegotiationChoice(opt: NegotiationOption, hasCarvajal: Boolean): Pair<Int, Boolean> {
        negotiationRound++
        val delta = when (opt) {
            NegotiationOption.CALM -> 2
            NegotiationOption.FIRM -> 1
            NegotiationOption.SILENT -> 1
            NegotiationOption.EMPATHIC -> if (hasCarvajal) 3 else 1
        }
        negotiationScore += delta
        if (negotiationRound >= maxNegotiationRounds) {
            negotiationCompleted = true
            negotiationActive = false
        }
        return negotiationScore to (negotiationScore >= maxNegotiationRounds * 2)
    }
}
