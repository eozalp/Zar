package com.example.ui.fidget

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.roundToInt

enum class MonolithBank(val code: String, val label: String) {
    BANK_A("M-01", "KLASİK"),
    BANK_B("M-02", "OYUN"),
    BANK_C("M-03", "HİPER"),
    BANK_D("M-04", "ZEKA"),
    BANK_E("M-05", "SENSÖR"),
    BANK_F("M-06", "KOKPİT"),
    BANK_G("M-07", "YAYLAR")
}

enum class MonolithFinish(val label: String) {
    AUTO("OTO"),
    BONE("KEMİK"),
    GRAPHITE("GRAFİT"),
    BRASS("PİRİNÇ"),
    SIGNAL("TURUNCU"),
    OLIVE("ZEYTİN"),
    COBALT("KOBALT"),
    TITANIUM("TİTANYUM"),
    OBSIDIAN("MAT SİYAH");

    fun next(): MonolithFinish = entries[(ordinal + 1) % entries.size]
}

data class BankFaceDescriptor(
    val code: String,
    val label: String,
    val hint: String
)

fun MonolithFace.descriptorFor(bank: MonolithBank): BankFaceDescriptor = when (bank) {
    MonolithBank.BANK_A -> when (this) {
        MonolithFace.VOLAN -> BankFaceDescriptor("01", "VOLAN", "Volanı parmağınla fırlat veya bileğini çevir • Yay kur")
        MonolithFace.SALTER -> BankFaceDescriptor("02", "ŞALTER", "4 şalteri çıtlat • İkiz sürgüleri kaydır")
        MonolithFace.KLIK -> BankFaceDescriptor("03", "KLİK", "ET66 tuşlarına bas • Alttan sıfırla")
        MonolithFace.BULUB -> BankFaceDescriptor("04", "BÜLÜB", "Telefonu eğ, salla veya çelik bilyeleri fırlat")
        MonolithFace.CARK -> BankFaceDescriptor("05", "ÇARK", "İkiz çarkı çevir • 6-duraklı mandalı tıkla")
        MonolithFace.SARKAC -> BankFaceDescriptor("06", "SARKAÇ", "Sarkacı çek-bırak veya telefonu salla • Nefes modu")
    }
    MonolithBank.BANK_B -> when (this) {
        MonolithFace.VOLAN -> BankFaceDescriptor("07", "ZAR", "Dokun veya telefonu salla • Braun çift zar at!")
        MonolithFace.SALTER -> BankFaceDescriptor("08", "KASET", "◀◀ / ▶ / ▶▶ kaset makaralarını döndür")
        MonolithFace.KLIK -> BankFaceDescriptor("09", "BALON", "9 baloncuğu patlat • Otomatik dalga sıfırlama!")
        MonolithFace.BULUB -> BankFaceDescriptor("10", "PİYANO", "7 pentatonik Braun tınısıyla özgürce çal")
        MonolithFace.CARK -> BankFaceDescriptor("11", "KASA", "Gizli 3 şifreyi ağır tıkla hisset ve kasayı aç!")
        MonolithFace.SARKAC -> BankFaceDescriptor("12", "PUSULA", "Gerçek kuzeyi takip eder • Parmağınla manyetik alan kur")
    }
    MonolithBank.BANK_C -> when (this) {
        MonolithFace.VOLAN -> BankFaceDescriptor("13", "RİTİM", "4×4 padlere dokun • Kendi Braun ritmini döngüye al!")
        MonolithFace.SALTER -> BankFaceDescriptor("14", "DALGA", "Ekranda sürükle • Hipnotik Lissajous armonisi ayarla")
        MonolithFace.KLIK -> BankFaceDescriptor("15", "DİZİL", "1-8 karolarını kaydır • Kusursuz sırayı tamamla")
        MonolithFace.BULUB -> BankFaceDescriptor("16", "HAFIZA", "Işık ve ses dizisini takip et • Rekorunu kır!")
        MonolithFace.CARK -> BankFaceDescriptor("17", "YAŞAM", "8×8 hücre çiz • Conway Yaşam Oyunu canlansın")
        MonolithFace.SARKAC -> BankFaceDescriptor("18", "BONCUK", "25 Braun boncuğunu kaydır • Telefonu eğince akar")
    }
    MonolithBank.BANK_D -> when (this) {
        MonolithFace.VOLAN -> BankFaceDescriptor("19", "IŞIK", "4×4 tüm ışıkları söndür • Her dokunuş komşuları çevirir")
        MonolithFace.SALTER -> BankFaceDescriptor("20", "HANOİ", "4 diski en sağ kuleye taşı • Büyük küçüğün üstüne gelmez")
        MonolithFace.KLIK -> BankFaceDescriptor("21", "NİTON", "Küreyi çek-bırak veya telefonu salla • Kinetik denge")
        MonolithFace.BULUB -> BankFaceDescriptor("22", "ŞİFRE", "4 renkli gizli kodu çöz • Turuncu: tam yer, Beyaz: doğru renk")
        MonolithFace.CARK -> BankFaceDescriptor("23", "ROTA", "Devre parçalarını döndür • Akımı sol üstten sağ alta ilet")
        MonolithFace.SARKAC -> BankFaceDescriptor("24", "ORBİT", "4 gezegen meridyenden geçerken armonik müzik üretir")
    }
    MonolithBank.BANK_E -> when (this) {
        MonolithFace.VOLAN -> BankFaceDescriptor("25", "TERAZİ", "Telefonu dengele • Gerçek ivmeölçer + jiroskop su terazisi")
        MonolithFace.SALTER -> BankFaceDescriptor("26", "ROTOR", "Bileğini çevir • Gerçek otomatik saat rotoru yayı kurar!")
        MonolithFace.KLIK -> BankFaceDescriptor("27", "LABİRENT", "Telefonu milimetrik eğ • Çelik bilyeyi hedefe ulaştır")
        MonolithFace.BULUB -> BankFaceDescriptor("28", "CIVA", "Eğ, salla, çevir • 12 sıvı cıva damlası canlı akar")
        MonolithFace.CARK -> BankFaceDescriptor("29", "KUZEY", "Gerçek manyetometre pusulası + canlı µT alan ölçer")
        MonolithFace.SARKAC -> BankFaceDescriptor("30", "SİSMİK", "Dokun, salla, döndür • Canlı 3-eksen jiro/G-kuvveti çizici")
    }
    MonolithBank.BANK_F -> when (this) {
        MonolithFace.VOLAN -> BankFaceDescriptor("31", "SİGORTA", "Önce kırmızı kapağı kaldır, şalteri kur, sonra ateşle!")
        MonolithFace.SALTER -> BankFaceDescriptor("32", "GAZ KOLU", "İkiz jet gaz kollarını 5 duraktan geçirip AB'ye it!")
        MonolithFace.KLIK -> BankFaceDescriptor("33", "SÜRGÜ", "Yaylı bolt-action sürgüyü çek, yana kilitle, fırlat!")
        MonolithFace.BULUB -> BankFaceDescriptor("34", "KİLİT", "Ağır çelik sürgüleri kaydır veya orta mandalı çevir")
        MonolithFace.CARK -> BankFaceDescriptor("35", "ZİPPO", "Kapağı çıtlatıp aç • Çakmak taşını çevirip alevi yak!")
        MonolithFace.SARKAC -> BankFaceDescriptor("36", "SLİDER", "6 mıknatıslı titanyum EDC bloğunu kaydır ve çıtlat")
    }
    MonolithBank.BANK_G -> when (this) {
        MonolithFace.VOLAN -> BankFaceDescriptor("37", "KLAVYE", "4 farklı mekanik switch: Mavi, Turuncu, Kırmızı, Yeşil")
        MonolithFace.SALTER -> BankFaceDescriptor("38", "KAMERA", "Film kolunu kur, enstantane seç, deklanşöre bas!")
        MonolithFace.KLIK -> BankFaceDescriptor("39", "PİNBOL", "Sarmal yayı aşağı çek-bırak • Bilyeyi çanlara fırlat!")
        MonolithFace.BULUB -> BankFaceDescriptor("40", "BEZEL", "60-tık tek yönlü dalgıç bezeli • Sadece sola döner!")
        MonolithFace.CARK -> BankFaceDescriptor("41", "KADRAN", "Numarayı durdurucuya çevir • Yaylı regülatör geri saysın")
        MonolithFace.SARKAC -> BankFaceDescriptor("42", "YAYLAR", "Sarmal, çıtçıt yaprak (Belleville) ve spiral zemberek!")
    }
}

/**
 * Pure Kotlin physics & game-state module for Bank B ("M-02 OYUN") plus the shared
 * Braun Flow VU Meter & Overdrive Celebration system.
 */
class MonolithBankBState(seed: Long = 0x5A17_BEEFL) {
    private var rngState: Long = seed

    private fun nextInt(bound: Int): Int {
        rngState = (rngState * 6364136223846793005L + 1442695040888963407L)
        val v = ((rngState ushr 16) and 0x7FFF_FFFFL).toInt()
        return v % bound
    }

    // Shared Flow VU Meter & Overdrive Combo System
    var flowEnergy: Float = 0f
    var overdriveFlash: Float = 0f
    var overdriveCount: Int = 0
    var flowCooldown: Float = 0f

    // Face 07 — ZAR (Dual Braun Bakelite Dice)
    var die1: Int = 5
    var die2: Int = 6
    var diceRollTimer: Float = 0f
    var diceSpinAngle: Float = 0f
    var diceBounce: Float = 0f
    private var diceTickAccum: Float = 0f

    // Face 08 — KASET (Dual-Reel Braun/Sony Tape Deck)
    var tapeMode: Int = 1 // -1 = REW, 0 = STOP, 1 = PLAY, 2 = FF
    var tapeReelAngle: Float = 0f
    var tapeCounter: Float = 42f
    private var tapeTickAccum: Float = 0f

    // Face 09 — BALON (3x3 Infinite Pop-It Matrix)
    val popped: BooleanArray = BooleanArray(9) { false }
    val popAnim: FloatArray = FloatArray(9) { 0f }
    var popResetTimer: Float = 0f
    var popSetsCleared: Int = 0

    // Face 10 — PİYANO (7-Key Pentatonic Braun Analog Synth)
    val synthPressed: BooleanArray = BooleanArray(7) { false }
    val synthGlow: FloatArray = FloatArray(7) { 0f }
    var lastPlayedNote: Int = -1

    // Face 11 — KASA (Swiss Combination Vault Dial 00..39)
    var safeAngle: Float = 0f
    var safeVel: Float = 0f
    var safeDialNumber: Int = 0
    val safeSecret: IntArray = intArrayOf(7, 23, 34)
    var safeStage: Int = 0 // 0, 1, 2 -> 3 means cracked!
    var safeDwellTimer: Float = 0f
    var safeUnlockFlash: Float = 0f
    var safeCrackedCount: Int = 0

    // Face 12 — PUSULA (5x5 Pivoting Ferrofluid / Magnetic Micro-Compass Grid)
    var magnetTargetU: Float = 0f
    var magnetTargetV: Float = 0f
    var magnetActive: Boolean = false
    val needleAngles: FloatArray = FloatArray(25) { 0f }
    val needleVel: FloatArray = FloatArray(25) { 0f }
    private var lastMagnetCell: Int = -1

    /** Charges the Braun Flow VU Meter; triggers celebratory OVERDRIVE at 100%! */
    fun boostFlow(amount: Float, events: MutableList<FidgetEvent>) {
        if (flowCooldown > 0f) return
        flowEnergy = (flowEnergy + amount).coerceIn(0f, 1f)
        if (flowEnergy >= 0.999f) {
            overdriveCount += 1
            overdriveFlash = 1f
            flowEnergy = 0.25f
            flowCooldown = 0.45f
            events.add(FidgetEvent.OverdriveChime)
        }
    }

    // ---- Face 07: ZAR ----

    fun rollDice(events: MutableList<FidgetEvent>) {
        diceRollTimer = 0.62f
        diceBounce = 1f
        diceTickAccum = 0f
        die1 = 1 + nextInt(6)
        die2 = 1 + nextInt(6)
        events.add(FidgetEvent.DiceClack(0.95f))
        boostFlow(0.16f, events)
    }

    // ---- Face 08: KASET ----

    fun setTapeMode(mode: Int, events: MutableList<FidgetEvent>) {
        val next = if (tapeMode == mode && mode != 0) 0 else mode
        tapeMode = next
        if (next == 0) {
            events.add(FidgetEvent.Eject)
        } else {
            events.add(FidgetEvent.TapeKey)
            boostFlow(0.10f, events)
        }
    }

    // ---- Face 09: BALON ----

    fun popBubble(index: Int, events: MutableList<FidgetEvent>) {
        if (index !in popped.indices || popResetTimer > 0f) return
        if (!popped[index]) {
            popped[index] = true
            val poppedCount = popped.count { it }
            val pitch = 0.86f + poppedCount * 0.048f
            events.add(FidgetEvent.BubblePop(pitch))
            boostFlow(0.11f, events)
            if (poppedCount == popped.size) {
                popResetTimer = 0.48f
                popSetsCleared += 1
                events.add(FidgetEvent.OverdriveChime)
            }
        } else {
            // Re-popping an already inverted bubble pops it back out with a crisp reverse snap
            popped[index] = false
            events.add(FidgetEvent.BubblePop(0.78f))
            boostFlow(0.06f, events)
        }
    }

    // ---- Face 10: PİYANO ----

    fun pressSynthKey(index: Int, events: MutableList<FidgetEvent>) {
        if (index !in synthPressed.indices) return
        if (!synthPressed[index]) {
            synthPressed[index] = true
            synthGlow[index] = 1f
            lastPlayedNote = index
            events.add(FidgetEvent.SynthNote(index))
            boostFlow(0.09f, events)
        }
    }

    fun releaseSynthKeys() {
        for (i in synthPressed.indices) synthPressed[i] = false
        lastPlayedNote = -1
    }

    // ---- Face 11: KASA ----

    fun spinSafeBy(deltaRad: Float, events: MutableList<FidgetEvent>) {
        safeAngle += deltaRad
        val step = (2.0 * PI / 40.0).toFloat()
        val num = (floor(safeAngle / step + 0.5f).toInt()).mod(40)
        if (num != safeDialNumber) {
            safeDialNumber = num
            safeDwellTimer = 0f
            val targetNum = safeSecret[safeStage.coerceIn(0, 2)]
            if (num == targetNum) {
                // Distinct heavy brass tumbler drop when crossing the secret number!
                events.add(FidgetEvent.RatchetClunk(1.18f))
            } else {
                events.add(FidgetEvent.Tick(0.92f + (num % 5) * 0.03f))
            }
            boostFlow(0.035f, events)
        }
    }

    fun releaseSafeFling(angularVel: Float) {
        safeVel = angularVel.coerceIn(-20f, 20f)
    }

    fun tryLockSafeCenter(events: MutableList<FidgetEvent>) {
        val targetNum = safeSecret[safeStage.coerceIn(0, 2)]
        val dist = minOf(
            abs(safeDialNumber - targetNum),
            40 - abs(safeDialNumber - targetNum)
        )
        if (dist <= 1) {
            advanceSafeStage(events)
        } else {
            events.add(FidgetEvent.Tick(0.75f))
        }
    }

    private fun advanceSafeStage(events: MutableList<FidgetEvent>) {
        safeStage += 1
        safeDwellTimer = 0f
        if (safeStage >= 3) {
            safeCrackedCount += 1
            safeUnlockFlash = 1f
            safeStage = 0
            // Generate fresh 3-number combination spaced nicely apart
            safeSecret[0] = 2 + nextInt(12)
            safeSecret[1] = 15 + nextInt(11)
            safeSecret[2] = 27 + nextInt(11)
            events.add(FidgetEvent.OverdriveChime)
            boostFlow(0.45f, events)
        } else {
            events.add(FidgetEvent.RatchetClunk(1.28f))
            boostFlow(0.20f, events)
        }
    }

    // ---- Face 12: PUSULA ----

    fun updateMagnetPointer(u: Float, v: Float, events: MutableList<FidgetEvent>) {
        magnetTargetU = u.coerceIn(-0.85f, 0.85f)
        magnetTargetV = v.coerceIn(-0.85f, 0.85f)
        magnetActive = true
        val col = (((u + 0.68f) / 1.36f) * 5f).toInt().coerceIn(0, 4)
        val row = (((v + 0.68f) / 1.36f) * 5f).toInt().coerceIn(0, 4)
        val cell = row * 5 + col
        if (cell != lastMagnetCell) {
            lastMagnetCell = cell
            events.add(FidgetEvent.Tick(0.84f + cell * 0.022f))
            boostFlow(0.04f, events)
        }
    }

    fun releaseMagnetPointer() {
        magnetActive = false
        lastMagnetCell = -1
    }

    /** Advances all Bank B mechanisms & Flow VU decay. Returns true while active. */
    fun step(
        dt: Float,
        isBankBVisible: Boolean,
        activeFace: MonolithFace,
        sensorTiltX: Float,
        sensorTiltY: Float,
        events: MutableList<FidgetEvent>
    ): Boolean {
        var moving = false

        // Flow VU Meter natural decay & Overdrive halo decay
        if (flowCooldown > 0f) {
            flowCooldown = (flowCooldown - dt).coerceAtLeast(0f)
            moving = true
        }
        if (flowEnergy > 0.002f) {
            flowEnergy = (flowEnergy - dt * 0.085f).coerceAtLeast(0f)
            moving = true
        } else {
            flowEnergy = 0f
        }
        if (overdriveFlash > 0.005f) {
            overdriveFlash = (overdriveFlash - dt * 1.4f).coerceAtLeast(0f)
            moving = true
        } else {
            overdriveFlash = 0f
        }

        // Face 07 — Dice tumble
        if (diceRollTimer > 0f) {
            diceRollTimer = (diceRollTimer - dt).coerceAtLeast(0f)
            diceSpinAngle += dt * (18f * (diceRollTimer / 0.62f + 0.25f))
            diceBounce = (diceRollTimer / 0.62f)
            diceTickAccum += dt
            if (diceTickAccum >= 0.085f) {
                diceTickAccum = 0f
                die1 = 1 + nextInt(6)
                die2 = 1 + nextInt(6)
                if (isBankBVisible && activeFace == MonolithFace.VOLAN) {
                    events.add(FidgetEvent.DiceClack(0.88f + (1f - diceBounce) * 0.24f))
                }
            }
            if (diceRollTimer <= 0f) {
                diceBounce = 0f
                if (isBankBVisible && activeFace == MonolithFace.VOLAN) {
                    events.add(FidgetEvent.RatchetClunk(1.06f))
                }
            }
            moving = true
        }

        // Face 08 — Cassette Deck Reels
        if (tapeMode != 0) {
            val speed = when (tapeMode) {
                -1 -> -11.5f
                1 -> 2.8f
                else -> 13.0f
            }
            tapeReelAngle += speed * dt
            tapeCounter = (tapeCounter + speed * dt * 1.4f).mod(1000f)
            tapeTickAccum += abs(speed) * dt
            if (tapeTickAccum >= 1.9f) {
                tapeTickAccum = 0f
                if (isBankBVisible && activeFace == MonolithFace.SALTER) {
                    val pitch = if (abs(speed) > 6f) 1.28f else 0.84f
                    events.add(FidgetEvent.Tick(pitch))
                }
            }
            if (isBankBVisible && activeFace == MonolithFace.SALTER) {
                moving = true
            }
        }

        // Face 09 — 3x3 Pop-It animation & auto-reset wave
        if (popResetTimer > 0f) {
            popResetTimer = (popResetTimer - dt).coerceAtLeast(0f)
            val progress = 1f - (popResetTimer / 0.48f)
            val unpopCount = (progress * 9f).roundToInt().coerceIn(0, 9)
            for (i in 0 until unpopCount) {
                if (popped[i]) {
                    popped[i] = false
                    if (isBankBVisible && activeFace == MonolithFace.KLIK) {
                        events.add(FidgetEvent.BubblePop(0.80f + i * 0.05f))
                    }
                }
            }
            moving = true
        }
        for (i in popAnim.indices) {
            val target = if (popped[i]) 1f else 0f
            val diff = target - popAnim[i]
            if (abs(diff) > 0.008f) {
                popAnim[i] += diff * (1f - exp(-24f * dt))
                moving = true
            } else {
                popAnim[i] = target
            }
        }

        // Face 10 — Synth LED glow decay
        for (i in synthGlow.indices) {
            if (!synthPressed[i] && synthGlow[i] > 0.008f) {
                synthGlow[i] = (synthGlow[i] - dt * 3.2f).coerceAtLeast(0f)
                moving = true
            } else if (synthPressed[i]) {
                synthGlow[i] = 1f
                moving = true
            }
        }

        // Face 11 — Safe dial coasting & secret-number auto-lock dwell
        if (abs(safeVel) > 0.05f) {
            spinSafeBy(safeVel * dt, events)
            safeVel *= exp(-3.6f * dt)
            moving = true
        } else {
            safeVel = 0f
            if (isBankBVisible && activeFace == MonolithFace.CARK) {
                val targetNum = safeSecret[safeStage.coerceIn(0, 2)]
                if (safeDialNumber == targetNum) {
                    safeDwellTimer += dt
                    moving = true
                    if (safeDwellTimer >= 0.42f) {
                        advanceSafeStage(events)
                    }
                } else {
                    safeDwellTimer = 0f
                }
            }
        }
        if (safeUnlockFlash > 0.008f) {
            safeUnlockFlash = (safeUnlockFlash - dt * 1.6f).coerceAtLeast(0f)
            moving = true
        }

        // Face 12 — 25 Magnetic Micro-Compass Needles
        val tiltAngle = atan2(sensorTiltY, sensorTiltX)
        val hasTilt = hypot(sensorTiltX, sensorTiltY) > 0.14f
        for (row in 0 until 5) {
            for (col in 0 until 5) {
                val idx = row * 5 + col
                val nu = -0.56f + col * 0.28f
                val nv = -0.56f + row * 0.28f
                val targetAng = when {
                    magnetActive -> atan2(magnetTargetV - nv, magnetTargetU - nu)
                    hasTilt -> tiltAngle
                    else -> (-PI / 2.0).toFloat()
                }
                var diff = (targetAng - needleAngles[idx]) % (2f * PI.toFloat())
                if (diff > PI.toFloat()) diff -= 2f * PI.toFloat()
                if (diff < -PI.toFloat()) diff += 2f * PI.toFloat()

                needleVel[idx] += (diff * 95f - needleVel[idx] * 11.5f) * dt
                needleAngles[idx] += needleVel[idx] * dt
                if (abs(diff) > 0.015f || abs(needleVel[idx]) > 0.04f) {
                    if (isBankBVisible && activeFace == MonolithFace.SARKAC) moving = true
                }
            }
        }

        return moving
    }
}
