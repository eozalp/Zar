package com.example.ui.fidget.builder

import com.squareup.moshi.JsonClass

enum class MechPartCategory(val shortLabel: String) {
    ALL("TÜMÜ"),
    SPRINGS("YAYLAR"),
    CONTROLS("KONTROL"),
    MECHANICS("MEKANİK"),
    STRUCTURE("YAPI")
}

/**
 * Modular physical building blocks available in Zar's Braun Mechanical Workbench ("ATÖLYE").
 * Every block behaves as a real interactive rigid-body or actuator inside MechPhysicsWorld.
 */
enum class MechPartType(
    val code: String,
    val label: String,
    val category: MechPartCategory,
    val defaultRadius: Float,
    val defaultLength: Float = 0f,
    val isDynamic: Boolean = false
) {
    // Controls & Actuators
    BUTTON("BTN", "Buton", MechPartCategory.CONTROLS, defaultRadius = 0.068f),
    TOGGLE_SWITCH("SW", "Şalter", MechPartCategory.CONTROLS, defaultRadius = 0.068f),
    LEVER("KOL", "Kaldıraç", MechPartCategory.CONTROLS, defaultRadius = 0.030f, defaultLength = 0.28f),

    // Springs & Stored Energy
    PISTON_PLUNGER("YAY", "Piston", MechPartCategory.SPRINGS, defaultRadius = 0.055f, defaultLength = 0.16f),
    PENDULUM_BOB("SRK", "Sarkaç", MechPartCategory.SPRINGS, defaultRadius = 0.052f, defaultLength = 0.22f),

    // Rotary & Mass Mechanics
    GEAR_WHEEL("ÇRK", "Dişli", MechPartCategory.MECHANICS, defaultRadius = 0.105f),
    STEEL_BALL("BLY", "Bilye", MechPartCategory.MECHANICS, defaultRadius = 0.044f, isDynamic = true),
    BUMPER_BELL("ÇAN", "Çan", MechPartCategory.MECHANICS, defaultRadius = 0.064f),

    // Structure & Anchors
    RAMP_BEAM("RAY", "Ray", MechPartCategory.STRUCTURE, defaultRadius = 0.022f, defaultLength = 0.30f),
    PIN_ANCHOR("PİM", "Pim", MechPartCategory.STRUCTURE, defaultRadius = 0.036f)
}

/**
 * Physical connections between any two MechParts:
 *  - SPRING: Real Hooke's Law helical coil spring applying restoring tension/compression forces.
 *  - CRANK_ROD: Mechanical push-rod converting gear rotation into reciprocating lever/piston motion.
 *  - SIGNAL_WIRE: Pneumatic/mechanical trigger conduit from Button/Switch to Piston/Motor/Bell/Lever.
 */
enum class MechLinkType(val label: String) {
    SPRING("Sarmal Yay"),
    CRANK_ROD("Krank Kolu"),
    SIGNAL_WIRE("Tetik Hattı")
}

@JsonClass(generateAdapter = true)
data class MechPartSpec(
    val id: String,
    val type: MechPartType,
    val x: Float,                  // Normalized world X in [0.06..0.94]
    val y: Float,                  // Normalized world Y in [0.06..0.94]
    val angleRad: Float = 0f,      // Orientation in radians
    val radius: Float = type.defaultRadius,
    val length: Float = type.defaultLength,
    val motorEnabled: Boolean = false,
    val motorSpeed: Float = 3.2f,  // rad/s for motorized gears
    val accentIndex: Int = 0       // 0=Orange, 1=Brass, 2=Olive, 3=Yellow, 4=Slate
)

@JsonClass(generateAdapter = true)
data class MechLinkSpec(
    val id: String,
    val fromId: String,
    val toId: String,
    val type: MechLinkType,
    val restLength: Float = 0.20f,
    val stiffness: Float = 34f,
    val anchorSideFrom: Float = 1f, // For levers: -1 left tip, 0 pivot, +1 right tip
    val anchorSideTo: Float = 1f
)

@JsonClass(generateAdapter = true)
data class MechBlueprint(
    val id: String,
    val name: String,
    val description: String,
    val parts: List<MechPartSpec>,
    val links: List<MechLinkSpec>,
    val isBuiltIn: Boolean = false
)

/**
 * 4 Ready-to-Play Working Braun Mechanical Contraptions showing springs, levers, gears,
 * buttons, switches, crank rods, and steel balls interacting physically.
 */
object BuiltInContraptions {

    val catapultBell = MechBlueprint(
        id = "builtin_catapult",
        name = "Mancınık & Çan",
        description = "Butona bas → Piston bilyeyi fırlatır → Kaldıraç & çanlar tetiklenir",
        isBuiltIn = true,
        parts = listOf(
            // ET66 Pushbutton bottom-left triggers the spring piston cannon!
            MechPartSpec("btn1", MechPartType.BUTTON, x = 0.18f, y = 0.84f, accentIndex = 0),
            // Spring-loaded piston aimed upward-right under the ball
            MechPartSpec("pst1", MechPartType.PISTON_PLUNGER, x = 0.20f, y = 0.64f, angleRad = -1.25f, accentIndex = 0),
            // Chrome steel ball seated right in front of piston tip
            MechPartSpec("bal1", MechPartType.STEEL_BALL, x = 0.25f, y = 0.48f, accentIndex = 1),
            // Upper guide ramp directing ball onto bells and seesaw lever
            MechPartSpec("rmp1", MechPartType.RAMP_BEAM, x = 0.44f, y = 0.25f, angleRad = 0.28f, length = 0.34f, accentIndex = 4),
            // Two harmonic brass pinball bells
            MechPartSpec("bel1", MechPartType.BUMPER_BELL, x = 0.72f, y = 0.33f, accentIndex = 3),
            MechPartSpec("bel2", MechPartType.BUMPER_BELL, x = 0.56f, y = 0.50f, accentIndex = 0),
            // Pivoting Braun seesaw lever anchored by a helical coil spring!
            MechPartSpec("lev1", MechPartType.LEVER, x = 0.62f, y = 0.72f, angleRad = -0.18f, length = 0.34f, accentIndex = 1),
            MechPartSpec("pin1", MechPartType.PIN_ANCHOR, x = 0.78f, y = 0.88f, accentIndex = 4),
            // Lower catch ramp returning ball toward left side
            MechPartSpec("rmp2", MechPartType.RAMP_BEAM, x = 0.42f, y = 0.88f, angleRad = -0.14f, length = 0.36f, accentIndex = 4),
            // Toggle switch hit by lever or user
            MechPartSpec("sw1", MechPartType.TOGGLE_SWITCH, x = 0.84f, y = 0.60f, accentIndex = 2)
        ),
        links = listOf(
            MechLinkSpec("lnk1", "btn1", "pst1", MechLinkType.SIGNAL_WIRE),
            MechLinkSpec("lnk2", "sw1", "bel1", MechLinkType.SIGNAL_WIRE),
            MechLinkSpec("lnk3", "pin1", "lev1", MechLinkType.SPRING, restLength = 0.16f, stiffness = 36f, anchorSideTo = 1f)
        )
    )

    val clockworkCrank = MechBlueprint(
        id = "builtin_clockwork",
        name = "Saat Dişli & Krank",
        description = "Şalter motoru açar → 3 dişli kenetlenir → Krank kolu kaldıraç & çanı çalar",
        isBuiltIn = true,
        parts = listOf(
            MechPartSpec("sw_m", MechPartType.TOGGLE_SWITCH, x = 0.18f, y = 0.18f, accentIndex = 2),
            // 3 automatically meshing brass & steel gears (center-to-center distance ~ r1 + r2)
            MechPartSpec("g1", MechPartType.GEAR_WHEEL, x = 0.28f, y = 0.44f, radius = 0.115f, motorEnabled = true, motorSpeed = 2.8f, accentIndex = 0),
            MechPartSpec("g2", MechPartType.GEAR_WHEEL, x = 0.50f, y = 0.44f, radius = 0.105f, accentIndex = 1),
            MechPartSpec("g3", MechPartType.GEAR_WHEEL, x = 0.69f, y = 0.36f, radius = 0.095f, accentIndex = 4),
            // Reciprocating lever driven by crank rod from gear 2
            MechPartSpec("lev_c", MechPartType.LEVER, x = 0.46f, y = 0.72f, angleRad = 0f, length = 0.34f, accentIndex = 1),
            MechPartSpec("pin_c", MechPartType.PIN_ANCHOR, x = 0.24f, y = 0.86f, accentIndex = 4),
            MechPartSpec("bel_c", MechPartType.BUMPER_BELL, x = 0.74f, y = 0.68f, accentIndex = 3),
            MechPartSpec("pnd_c", MechPartType.PENDULUM_BOB, x = 0.76f, y = 0.14f, angleRad = 0.45f, length = 0.20f, accentIndex = 0),
            MechPartSpec("bal_c", MechPartType.STEEL_BALL, x = 0.54f, y = 0.62f, accentIndex = 1),
            MechPartSpec("rmp_c", MechPartType.RAMP_BEAM, x = 0.54f, y = 0.88f, angleRad = 0.04f, length = 0.48f, accentIndex = 4)
        ),
        links = listOf(
            MechLinkSpec("cw_1", "sw_m", "g1", MechLinkType.SIGNAL_WIRE),
            MechLinkSpec("cw_2", "g2", "lev_c", MechLinkType.CRANK_ROD, restLength = 0.26f, anchorSideTo = -1f),
            MechLinkSpec("cw_3", "pin_c", "lev_c", MechLinkType.SPRING, restLength = 0.15f, stiffness = 32f, anchorSideTo = -1f)
        )
    )

    val pinballTower = MechBlueprint(
        id = "builtin_pinball",
        name = "Pinbol Kulesi",
        description = "Yaylı bilyeler, çift çan, eğimli raylar ve otomatik buton-piston döngüsü",
        isBuiltIn = true,
        parts = listOf(
            MechPartSpec("bal_a", MechPartType.STEEL_BALL, x = 0.22f, y = 0.14f, accentIndex = 0),
            MechPartSpec("bal_b", MechPartType.STEEL_BALL, x = 0.76f, y = 0.16f, accentIndex = 1),
            MechPartSpec("rmp_top", MechPartType.RAMP_BEAM, x = 0.32f, y = 0.28f, angleRad = 0.26f, length = 0.36f, accentIndex = 4),
            MechPartSpec("rmp_mid", MechPartType.RAMP_BEAM, x = 0.68f, y = 0.44f, angleRad = -0.28f, length = 0.36f, accentIndex = 4),
            MechPartSpec("bel_1", MechPartType.BUMPER_BELL, x = 0.50f, y = 0.34f, accentIndex = 0),
            MechPartSpec("bel_2", MechPartType.BUMPER_BELL, x = 0.30f, y = 0.54f, accentIndex = 3),
            MechPartSpec("lev_p", MechPartType.LEVER, x = 0.50f, y = 0.64f, angleRad = 0.12f, length = 0.32f, accentIndex = 1),
            MechPartSpec("btn_p", MechPartType.BUTTON, x = 0.22f, y = 0.82f, accentIndex = 0),
            MechPartSpec("pst_p", MechPartType.PISTON_PLUNGER, x = 0.78f, y = 0.78f, angleRad = -1.65f, accentIndex = 0),
            MechPartSpec("rmp_bot", MechPartType.RAMP_BEAM, x = 0.48f, y = 0.88f, angleRad = 0.14f, length = 0.42f, accentIndex = 4)
        ),
        links = listOf(
            MechLinkSpec("pb_1", "btn_p", "pst_p", MechLinkType.SIGNAL_WIRE),
            MechLinkSpec("pb_2", "bel_1", "lev_p", MechLinkType.SPRING, restLength = 0.28f, stiffness = 22f, anchorSideTo = 1f)
        )
    )

    val springHarmonic = MechBlueprint(
        id = "builtin_spring_bench",
        name = "Yay & Sarkaç Tezgahı",
        description = "Sarmal yayla bağlı bilyeler ve sarkaç — çek, fırlat veya telefonu eğ!",
        isBuiltIn = true,
        parts = listOf(
            MechPartSpec("anc_l", MechPartType.PIN_ANCHOR, x = 0.22f, y = 0.20f, accentIndex = 4),
            MechPartSpec("anc_r", MechPartType.PIN_ANCHOR, x = 0.78f, y = 0.20f, accentIndex = 4),
            MechPartSpec("bal_l", MechPartType.STEEL_BALL, x = 0.30f, y = 0.48f, accentIndex = 0),
            MechPartSpec("bal_r", MechPartType.STEEL_BALL, x = 0.70f, y = 0.48f, accentIndex = 1),
            MechPartSpec("bel_m", MechPartType.BUMPER_BELL, x = 0.50f, y = 0.54f, accentIndex = 3),
            MechPartSpec("pnd_m", MechPartType.PENDULUM_BOB, x = 0.50f, y = 0.16f, angleRad = 0.55f, length = 0.26f, accentIndex = 0),
            MechPartSpec("btn_s", MechPartType.BUTTON, x = 0.50f, y = 0.84f, accentIndex = 0),
            MechPartSpec("pst_s", MechPartType.PISTON_PLUNGER, x = 0.22f, y = 0.78f, angleRad = -0.85f, accentIndex = 2)
        ),
        links = listOf(
            MechLinkSpec("sp_1", "anc_l", "bal_l", MechLinkType.SPRING, restLength = 0.22f, stiffness = 42f),
            MechLinkSpec("sp_2", "anc_r", "bal_r", MechLinkType.SPRING, restLength = 0.22f, stiffness = 42f),
            MechLinkSpec("sp_3", "bal_l", "bal_r", MechLinkType.SPRING, restLength = 0.34f, stiffness = 26f),
            MechLinkSpec("sp_4", "btn_s", "pst_s", MechLinkType.SIGNAL_WIRE)
        )
    )

    val blankBoard = MechBlueprint(
        id = "builtin_blank",
        name = "Boş Tezgah",
        description = "Sıfırdan kendi Braun mekanizmanı tasarla ve monte et",
        isBuiltIn = true,
        parts = emptyList(),
        links = emptyList()
    )

    val all: List<MechBlueprint> = listOf(
        catapultBell,
        clockworkCrank,
        pinballTower,
        springHarmonic,
        blankBoard
    )
}
