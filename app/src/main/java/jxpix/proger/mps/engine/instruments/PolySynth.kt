package jxpix.proger.mps.engine.instruments

import jxpix.proger.mps.R
import jxpix.proger.mps.engine.DeviceType
import jxpix.proger.mps.engine.Instrument
import jxpix.proger.mps.engine.ParamCurve
import jxpix.proger.mps.engine.ParamSpec
import jxpix.proger.mps.engine.ParamUnit
import jxpix.proger.mps.engine.dsp.Adsr
import jxpix.proger.mps.engine.dsp.DENORMAL
import jxpix.proger.mps.engine.dsp.FastMath
import jxpix.proger.mps.engine.dsp.Noise
import jxpix.proger.mps.engine.dsp.WavetableBank
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sqrt
import kotlin.math.tan

/**
 * Polyphonic virtual-analog & Serum-style wavetable synthesizer.
 *
 * Signal path per voice:
 *   OSC 1 (band-limited analog or 10-bank morphing wavetable + 7 phase warp modes)
 *   + OSC 2 (with warp + FM/sync/detune) + Sub + Noise -> up to 5x Unison (phase/random)
 *   -> Drive -> 7-mode Filter (LP12, LP24, HP, BP, Notch, Comb, Formant)
 *   -> Amp Envelope -> Mod Matrix (4 slots: 3 LFOs, 3 Envelopes, Velocity, KeyTrack)
 *   -> Built-in Stereo FX Rack (Hyper/Dimension, Distortion, Chorus, OTT Punch, Delay, Reverb).
 *
 * Indices 0..40 are preserved for full backward compatibility with saved projects and presets.
 */
class PolySynth : Instrument() {

    private val voices = Array(MAX_VOICES) { Voice() }
    private val noise = Noise(0x51ED270B)

    // ---- original parameters 0..40 ----
    private var wave1 = WAVE_SAW
    private var wave2 = WAVE_SAW
    private var table1 = 0
    private var table2 = 0
    private var position1 = 0.5f
    private var position2 = 0.5f
    private var level1 = 0.8f
    private var level2 = 0f
    private var subLevel = 0f
    private var noiseLevel = 0f
    private var pulseWidth = 0.5f
    private var osc1Semis = 0f
    private var osc2Ratio = 1f
    private var unison = 1
    private val uniRatio = FloatArray(MAX_UNISON) { 1f }
    private val uniPanL = FloatArray(MAX_UNISON) { 1f }
    private val uniPanR = FloatArray(MAX_UNISON) { 1f }
    private var stereo = false
    private var filterType = FILTER_LP12
    private var cutoff = 8000f
    private var resonance = 0.2f
    private var envAmount = 0f
    private var keyTrack = 0f
    private var drive = 0f
    private var driveGain = 1f
    private var driveComp = 1f
    private var ampA = 0.005f
    private var ampD = 0.2f
    private var ampS = 0.8f
    private var ampR = 0.2f
    private var fltA = 0.005f
    private var fltD = 0.2f
    private var fltS = 0.5f
    private var fltR = 0.2f
    private var lfoWave = 0
    private var lfoInc = 0f
    private var lfoPitch = 0f
    private var lfoCutoff = 0f
    private var lfoAmp = 0f
    private var mode = MODE_POLY
    private var glideCoef = 1f
    private var velSens = 0.5f
    private var level = 0.7f

    // ---- Serum extensions 41..74 ----
    private var warp1 = WARP_NONE
    private var warpAmt1 = 0f
    private var warp2 = WARP_NONE
    private var warpAmt2 = 0f
    private var uniPhase = 0f
    private var uniRand = 1f
    private var env3A = 0.005f
    private var env3D = 0.35f
    private var env3S = 0f
    private var env3R = 0.2f
    private var lfo2Wave = 0
    private var lfo2Inc = 0f
    private var lfo3Wave = 0
    private var lfo3Inc = 0f
    private val modSrc = IntArray(MOD_SLOTS)
    private val modDst = IntArray(MOD_SLOTS)
    private val modAmt = FloatArray(MOD_SLOTS)
    private var uniDetuneRaw = 0.3f
    private var uniSpreadRaw = 0.7f

    // ---- Built-in FX rack parameters ----
    private var fxDimMix = 0f
    private var fxDistMode = 0
    private var fxDistDrive = 0f
    private var fxDistMix = 0f
    private var fxChorusMix = 0f
    private var fxOttMix = 0f
    private var fxDelayMix = 0f
    private var fxReverbMix = 0f

    // ---- runtime state ----
    private var controlRate = 3000f
    private var dcCoef = 0.002f
    private var ctrlCountdown = 0
    private var lfoPhase = 0f
    private var lfoValue = 0f
    private var lfoRandom = 0f
    private var lfo2Phase = 0f
    private var lfo2Value = 0f
    private var lfo2Random = 0f
    private var lfo3Phase = 0f
    private var lfo3Value = 0f
    private var lfo3Random = 0f
    private var noteCounter = 0L
    private var lastNote = 60f
    private var hasLastNote = false
    private val held = IntArray(HELD_MAX)
    private var heldCount = 0
    private var paramsReady = false

    // Scratch modulation accumulators per control frame (zero allocation)
    private val modTargets = FloatArray(MOD_TARGET_COUNT)

    // Scratch per-synth buffer for FX rack
    private var fxBufL = FloatArray(256)
    private var fxBufR = FloatArray(256)

    // Hyper / Chorus stereo delay line
    private var choBufL = FloatArray(2048)
    private var choBufR = FloatArray(2048)
    private var choMask = 2047
    private var choWrite = 0
    private var choLfo = 0f

    // OTT 2-band crossover + envelopes
    private var ottLpL = 0f
    private var ottLpR = 0f
    private var ottLoEnv = 0.01f
    private var ottHiEnv = 0.01f

    // Stereo Delay
    private var dlyBufL = FloatArray(32768)
    private var dlyBufR = FloatArray(32768)
    private var dlyMask = 32767
    private var dlyWrite = 0
    private var dlyLpL = 0f
    private var dlyLpR = 0f

    // Compact Schroeder Stereo Reverb (2 combs + 1 allpass per side)
    private var revC1L = FloatArray(1600)
    private var revC2L = FloatArray(1900)
    private var revC1R = FloatArray(1650)
    private var revC2R = FloatArray(1950)
    private var revApL = FloatArray(520)
    private var revApR = FloatArray(560)
    private var revC1PosL = 0
    private var revC2PosL = 0
    private var revC1PosR = 0
    private var revC2PosR = 0
    private var revApPosL = 0
    private var revApPosR = 0
    private var revDampL = 0f
    private var revDampR = 0f

    // Track if any FX tail is still ringing so active stays true during reverb/delay decay
    private var fxTailFrames = 0

    override fun prepare(sampleRate: Int) {
        super.prepare(sampleRate)
        controlRate = this.sampleRate / CTRL
        dcCoef = FastMath.TWO_PI * 15f / this.sampleRate

        for (v in voices) v.prepare(sampleRate)

        val choSize = 4096
        if (choBufL.size != choSize) {
            choBufL = FloatArray(choSize)
            choBufR = FloatArray(choSize)
            choMask = choSize - 1
        }
        val dlySize = Integer.highestOneBit((sampleRate * 1.2f).toInt().coerceAtLeast(8192)) shl 1
        if (dlyBufL.size != dlySize) {
            dlyBufL = FloatArray(dlySize)
            dlyBufR = FloatArray(dlySize)
            dlyMask = dlySize - 1
        }
        val scale = sampleRate / 48000f
        revC1L = FloatArray(max(64, (1557 * scale).toInt()))
        revC2L = FloatArray(max(64, (1913 * scale).toInt()))
        revC1R = FloatArray(max(64, (1617 * scale).toInt()))
        revC2R = FloatArray(max(64, (1979 * scale).toInt()))
        revApL = FloatArray(max(32, (487 * scale).toInt()))
        revApR = FloatArray(max(32, (521 * scale).toInt()))
        resetFx()
    }

    private fun resetFx() {
        choBufL.fill(0f); choBufR.fill(0f); choWrite = 0; choLfo = 0f
        ottLpL = 0f; ottLpR = 0f; ottLoEnv = 0.01f; ottHiEnv = 0.01f
        dlyBufL.fill(0f); dlyBufR.fill(0f); dlyWrite = 0; dlyLpL = 0f; dlyLpR = 0f
        revC1L.fill(0f); revC2L.fill(0f); revC1R.fill(0f); revC2R.fill(0f)
        revApL.fill(0f); revApR.fill(0f)
        revC1PosL = 0; revC2PosL = 0; revC1PosR = 0; revC2PosR = 0
        revApPosL = 0; revApPosR = 0; revDampL = 0f; revDampR = 0f
        fxTailFrames = 0
    }

    override fun setParams(p: FloatArray) {
        wave1 = p[OSC1_WAVE].toInt().coerceIn(WAVE_SINE, WAVE_WAVETABLE)
        wave2 = p[OSC2_WAVE].toInt().coerceIn(WAVE_SINE, WAVE_WAVETABLE)
        table1 = p[OSC1_TABLE].toInt().coerceIn(0, WavetableBank.TABLE_COUNT - 1)
        table2 = p[OSC2_TABLE].toInt().coerceIn(0, WavetableBank.TABLE_COUNT - 1)
        position1 = p[OSC1_POSITION].coerceIn(0f, 1f)
        position2 = p[OSC2_POSITION].coerceIn(0f, 1f)
        level1 = p[OSC1_LEVEL]
        level2 = p[OSC2_LEVEL]
        subLevel = p[SUB_LEVEL]
        noiseLevel = p[NOISE_LEVEL]
        pulseWidth = p[PULSE_WIDTH]
        osc1Semis = p[OSC1_OCT] * 12f
        val osc2Semis = p[OSC2_OCT] * 12f + p[OSC2_SEMI] + p[OSC2_DETUNE] / 100f
        osc2Ratio = 2f.pow((osc2Semis - osc1Semis) / 12f)

        unison = p[UNISON].toInt().coerceIn(1, MAX_UNISON)
        uniDetuneRaw = p[UNI_DETUNE]
        uniSpreadRaw = p[UNI_SPREAD]
        updateUnisonTable(uniDetuneRaw, uniSpreadRaw)

        filterType = p[FLT_TYPE].toInt().coerceIn(0, FILTER_FORMANT)
        cutoff = p[CUTOFF]
        resonance = p[RESO] * if (filterType == FILTER_LP24) 0.8f else 1f
        envAmount = p[ENV_AMT] * 96f
        keyTrack = p[KEYTRACK]
        drive = p[DRIVE]
        driveGain = 1f + drive * 9f
        driveComp = 1f / (1f + drive)

        ampA = p[AMP_A]; ampD = p[AMP_D]; ampS = p[AMP_S]; ampR = p[AMP_R]
        fltA = p[FLT_A]; fltD = p[FLT_D]; fltS = p[FLT_S]; fltR = p[FLT_R]
        env3A = if (p.size > ENV3_A) p[ENV3_A] else 0.005f
        env3D = if (p.size > ENV3_D) p[ENV3_D] else 0.35f
        env3S = if (p.size > ENV3_S) p[ENV3_S] else 0f
        env3R = if (p.size > ENV3_R) p[ENV3_R] else 0.2f

        for (v in voices) {
            v.amp.set(ampA, ampD, ampS, ampR, sampleRate)
            v.fenv.set(fltA, fltD, fltS, fltR, controlRate)
            v.env3.set(env3A, env3D, env3S, env3R, controlRate)
        }

        lfoWave = p[LFO_WAVE].toInt()
        lfoInc = p[LFO_RATE] / controlRate
        lfoPitch = p[LFO_PITCH] * p[LFO_PITCH] * 12f
        lfoCutoff = p[LFO_CUTOFF] * 48f
        lfoAmp = p[LFO_AMP]

        val newMode = p[MODE].toInt()
        if (newMode != mode) {
            mode = newMode
            heldCount = 0
            for (v in voices) if (v.active && v.gate) v.release()
        }
        val glide = p[GLIDE]
        glideCoef = if (glide < 0.002f) 1f else 1f - exp(-1f / (glide * controlRate))
        velSens = p[VEL_SENS]
        level = p[LEVEL] * if (mode == MODE_POLY) 1f else MONO_BOOST

        if (p.size > FX_REVERB_MIX) {
            warp1 = p[OSC1_WARP].toInt().coerceIn(WARP_NONE, WARP_MIRROR)
            warpAmt1 = p[OSC1_WARP_AMT].coerceIn(0f, 1f)
            warp2 = p[OSC2_WARP].toInt().coerceIn(WARP_NONE, WARP_MIRROR)
            warpAmt2 = p[OSC2_WARP_AMT].coerceIn(0f, 1f)
            uniPhase = p[UNI_PHASE].coerceIn(0f, 1f)
            uniRand = p[UNI_RAND].coerceIn(0f, 1f)

            lfo2Wave = p[LFO2_WAVE].toInt()
            lfo2Inc = p[LFO2_RATE] / controlRate
            lfo3Wave = p[LFO3_WAVE].toInt()
            lfo3Inc = p[LFO3_RATE] / controlRate

            for (m in 0 until MOD_SLOTS) {
                val base = MOD1_SRC + m * 3
                modSrc[m] = p[base].toInt().coerceIn(0, MOD_SRC_COUNT - 1)
                modDst[m] = p[base + 1].toInt().coerceIn(0, MOD_TARGET_COUNT - 1)
                modAmt[m] = p[base + 2].coerceIn(-1f, 1f)
            }

            fxDimMix = p[FX_DIM_MIX].coerceIn(0f, 1f)
            fxDistMode = p[FX_DIST_MODE].toInt().coerceIn(0, 3)
            fxDistDrive = p[FX_DIST_DRIVE].coerceIn(0f, 1f)
            fxDistMix = p[FX_DIST_MIX].coerceIn(0f, 1f)
            fxChorusMix = p[FX_CHORUS_MIX].coerceIn(0f, 1f)
            fxOttMix = p[FX_OTT_MIX].coerceIn(0f, 1f)
            fxDelayMix = p[FX_DELAY_MIX].coerceIn(0f, 1f)
            fxReverbMix = p[FX_REVERB_MIX].coerceIn(0f, 1f)
        }
        paramsReady = true
    }

    private fun updateUnisonTable(detuneRaw: Float, spreadRaw: Float) {
        val detune = detuneRaw.coerceIn(0f, 1f) * 0.5f // up to +-50 cents
        val spread = spreadRaw.coerceIn(0f, 1f)
        stereo = unison > 1 && spread > 0.001f || fxDimMix > 0.001f || fxChorusMix > 0.001f || fxDelayMix > 0.001f || fxReverbMix > 0.001f
        val norm = sqrt(2f / unison)
        for (u in 0 until unison) {
            val pos = if (unison == 1) 0f else (u.toFloat() / (unison - 1)) * 2f - 1f
            uniRatio[u] = 2f.pow(pos * detune / 12f)
            val pan = pos * spread
            uniPanL[u] = sqrt(0.5f * (1f - pan)) * norm
            uniPanR[u] = sqrt(0.5f * (1f + pan)) * norm
        }
    }

    override val active: Boolean
        get() {
            if (fxTailFrames > 0) return true
            for (v in voices) if (v.active) return true
            return false
        }

    override fun noteOn(pitch: Int, velocity: Float) {
        if (!paramsReady) return
        if (mode == MODE_POLY) {
            start(allocate(pitch), pitch, velocity)
        } else {
            pushHeld(pitch)
            val v = voices[0]
            if (mode == MODE_LEGATO && v.active && v.gate) {
                v.pitch = pitch
                v.target = pitch.toFloat()
            } else {
                start(v, pitch, velocity)
            }
        }
        lastNote = pitch.toFloat()
        hasLastNote = true
    }

    override fun noteOff(pitch: Int) {
        if (mode == MODE_POLY) {
            for (v in voices) if (v.active && v.gate && v.pitch == pitch) v.release()
        } else {
            removeHeld(pitch)
            val v = voices[0]
            if (heldCount > 0) {
                val back = held[heldCount - 1]
                if (v.pitch != back) {
                    v.pitch = back
                    v.target = back.toFloat()
                }
            } else if (v.active && v.gate) {
                v.release()
            }
        }
    }

    override fun allNotesOff() {
        heldCount = 0
        for (v in voices) if (v.active && v.gate) v.release()
    }

    override fun choke() {
        heldCount = 0
        for (v in voices) if (v.active) v.fastRelease()
    }

    override fun slideTo(fromPitch: Int, toPitch: Int, durationFrames: Int, curve: Float, rateHz: Float) {
        var anyGated = false
        for (v in voices) if (v.active && v.gate) { anyGated = true; break }
        for (v in voices) {
            if (!v.active) continue
            if (anyGated && !v.gate) continue
            v.gliding = true
            v.glideFromPitch = if (fromPitch >= 0) fromPitch.toFloat() else v.note
            v.glideToPitch = toPitch.toFloat()
            v.glideFrames = max(1, durationFrames)
            v.glidePos = 0
            v.glideCurve = curve
            v.glideRateHz = rateHz
            v.glideModPhase = 0f
            v.target = toPitch.toFloat()
            v.pitch = toPitch
        }
    }

    override fun reset() {
        heldCount = 0
        for (v in voices) {
            v.active = false
            v.gliding = false
            v.amp.kill()
            v.fenv.kill()
            v.env3.kill()
        }
        resetFx()
    }

    private fun pushHeld(pitch: Int) {
        removeHeld(pitch)
        if (heldCount == HELD_MAX) {
            for (i in 1 until HELD_MAX) held[i - 1] = held[i]
            heldCount--
        }
        held[heldCount++] = pitch
    }

    private fun removeHeld(pitch: Int) {
        var i = 0
        while (i < heldCount) {
            if (held[i] == pitch) {
                for (j in i + 1 until heldCount) held[j - 1] = held[j]
                heldCount--
            } else i++
        }
    }

    private fun allocate(pitch: Int): Voice {
        var free: Voice? = null
        var oldestReleased: Voice? = null
        var oldest = voices[0]
        for (v in voices) {
            if (v.active && v.pitch == pitch) return v
            if (!v.active) {
                if (free == null) free = v
            } else {
                if (!v.gate && (oldestReleased == null || v.order < oldestReleased.order)) oldestReleased = v
                if (v.order < oldest.order) oldest = v
            }
        }
        return free ?: oldestReleased ?: oldest
    }

    private fun start(v: Voice, pitch: Int, velocity: Float) {
        val wasActive = v.active
        v.active = true
        v.gate = true
        v.gliding = false
        v.pitch = pitch
        v.order = ++noteCounter
        v.velRaw = velocity
        v.velGain = (1f - velSens) + velSens * velocity * velocity
        v.panL = panLeft(notePan)
        v.panR = panRight(notePan)
        v.target = pitch.toFloat()
        if (glideCoef >= 1f || !hasLastNote) {
            v.note = v.target
        } else if (!wasActive || mode == MODE_POLY) {
            v.note = lastNote
        }
        if (!wasActive) {
            v.clearFilter()
            val randAmt = if (unison > 1) uniRand else uniRand * 0.25f
            for (u in 0 until MAX_UNISON) {
                val r1 = (noise.next() * 0.5f + 0.5f) * 0.999f
                val r2 = (noise.next() * 0.5f + 0.5f) * 0.999f
                val spread1 = (uniPhase + (if (unison > 1) u * 0.13f else 0f)) % 1f
                val spread2 = (uniPhase + 0.25f + (if (unison > 1) u * 0.17f else 0f)) % 1f
                v.ph1[u] = (spread1 + (r1 - spread1) * randAmt).coerceIn(0f, 0.9999f)
                v.ph2[u] = (spread2 + (r2 - spread2) * randAmt).coerceIn(0f, 0.9999f)
            }
            v.subPh = 0f
            v.amp.kill()
            v.fenv.kill()
            v.env3.kill()
        }
        v.amp.setRelease(ampR, sampleRate)
        v.amp.gateOn()
        v.fenv.gateOn()
        v.env3.gateOn()
        v.control()
    }

    override fun render(outL: FloatArray, outR: FloatArray, offset: Int, count: Int) {
        var anyVoice = false
        for (v in voices) if (v.active) { anyVoice = true; break }
        if (!anyVoice && fxTailFrames <= 0) return

        val hasFx = fxDimMix > 0.001f || fxDistMix > 0.001f || fxChorusMix > 0.001f ||
            fxOttMix > 0.001f || fxDelayMix > 0.001f || fxReverbMix > 0.001f

        if (!hasFx) {
            fxTailFrames = 0
            renderVoices(outL, outR, offset, count)
            return
        }

        // Render voices into scratch buffer, apply FX rack, then mix into outL/outR
        if (fxBufL.size < count) {
            fxBufL = FloatArray(count)
            fxBufR = FloatArray(count)
        }
        fxBufL.fill(0f, 0, count)
        fxBufR.fill(0f, 0, count)
        if (anyVoice) {
            renderVoices(fxBufL, fxBufR, 0, count)
            if (fxDelayMix > 0.001f || fxReverbMix > 0.001f) {
                fxTailFrames = (sampleRate * 1.2f).toInt()
            } else if (fxChorusMix > 0.001f || fxDimMix > 0.001f) {
                fxTailFrames = (sampleRate * 0.06f).toInt()
            }
        } else {
            fxTailFrames = max(0, fxTailFrames - count)
        }

        applyFxRack(fxBufL, fxBufR, count)
        for (i in 0 until count) {
            outL[offset + i] += fxBufL[i]
            outR[offset + i] += fxBufR[i]
        }
    }

    private fun renderVoices(outL: FloatArray, outR: FloatArray, offset: Int, count: Int) {
        var o = offset
        var remaining = count
        while (remaining > 0) {
            if (ctrlCountdown <= 0) {
                tickLfos()
                for (v in voices) if (v.active) v.control()
                ctrlCountdown = CTRL
            }
            val n = min(remaining, ctrlCountdown)
            for (v in voices) if (v.active) v.render(outL, outR, o, n)
            o += n
            remaining -= n
            ctrlCountdown -= n
        }
    }

    private fun evalLfo(wave: Int, phase: Float, rand: Float): Float = when (wave) {
        0 -> FastMath.sin01(phase)
        1 -> 1f - 4f * abs(phase - 0.5f)
        2 -> 1f - 2f * phase
        3 -> if (phase < 0.5f) 1f else -1f
        else -> rand
    }

    private fun tickLfos() {
        lfoPhase += lfoInc
        if (lfoPhase >= 1f) { lfoPhase -= lfoPhase.toInt(); lfoRandom = noise.next() }
        lfoValue = evalLfo(lfoWave, lfoPhase, lfoRandom)

        if (lfo2Inc > 0f) {
            lfo2Phase += lfo2Inc
            if (lfo2Phase >= 1f) { lfo2Phase -= lfo2Phase.toInt(); lfo2Random = noise.next() }
            lfo2Value = evalLfo(lfo2Wave, lfo2Phase, lfo2Random)
        }
        if (lfo3Inc > 0f) {
            lfo3Phase += lfo3Inc
            if (lfo3Phase >= 1f) { lfo3Phase -= lfo3Phase.toInt(); lfo3Random = noise.next() }
            lfo3Value = evalLfo(lfo3Wave, lfo3Phase, lfo3Random)
        }
    }

    private fun applyFxRack(l: FloatArray, r: FloatArray, count: Int) {
        // 1. Distortion
        if (fxDistMix > 0.001f) {
            val drive = 1f + fxDistDrive * 14f
            val wet = fxDistMix
            val dry = 1f - wet
            val comp = 1f / (1f + fxDistDrive * 0.7f)
            when (fxDistMode) {
                0 -> { // Tube tanh
                    for (i in 0 until count) {
                        val wl = FastMath.tanh(l[i] * drive) * comp
                        val wr = FastMath.tanh(r[i] * drive) * comp
                        l[i] = l[i] * dry + wl * wet
                        r[i] = r[i] * dry + wr * wet
                    }
                }
                1 -> { // Hard clip
                    for (i in 0 until count) {
                        val wl = (l[i] * drive).coerceIn(-0.85f, 0.85f) * comp
                        val wr = (r[i] * drive).coerceIn(-0.85f, 0.85f) * comp
                        l[i] = l[i] * dry + wl * wet
                        r[i] = r[i] * dry + wr * wet
                    }
                }
                2 -> { // Wavefold
                    for (i in 0 until count) {
                        val wl = FastMath.sin01(abs(l[i] * drive * 0.25f) + 0.0001f) * (if (l[i] < 0f) -1f else 1f) * 0.85f
                        val wr = FastMath.sin01(abs(r[i] * drive * 0.25f) + 0.0001f) * (if (r[i] < 0f) -1f else 1f) * 0.85f
                        l[i] = l[i] * dry + wl * wet
                        r[i] = r[i] * dry + wr * wet
                    }
                }
                else -> { // Bit/Rectify crunch
                    val step = 1f / (4f + (1f - fxDistDrive) * 28f)
                    for (i in 0 until count) {
                        val ql = (l[i] / step).toInt() * step
                        val qr = (r[i] / step).toInt() * step
                        l[i] = l[i] * dry + ql * wet
                        r[i] = r[i] * dry + qr * wet
                    }
                }
            }
        }

        // 2. Hyper / Dimension & Stereo Chorus
        if (fxDimMix > 0.001f || fxChorusMix > 0.001f) {
            val baseDelay = sampleRate * 0.014f
            val modDepth = sampleRate * (0.002f + fxChorusMix * 0.005f)
            val lfoStep = 1.4f / sampleRate
            val dimTap = (sampleRate * 0.019f).toInt().coerceIn(8, choMask - 4)
            val dimGain = fxDimMix * 0.5f
            val choWet = fxChorusMix * 0.65f
            for (i in 0 until count) {
                val inL = l[i]
                val inR = r[i]
                choBufL[choWrite] = inL
                choBufR[choWrite] = inR

                choLfo += lfoStep
                if (choLfo >= 1f) choLfo -= 1f
                val s1 = FastMath.sin01(choLfo)
                val s2 = FastMath.sin01((choLfo + 0.33f) % 1f)

                var outWetL = 0f
                var outWetR = 0f
                if (fxChorusMix > 0.001f) {
                    val dL = baseDelay + s1 * modDepth
                    val dR = baseDelay + s2 * modDepth
                    val iL = dL.toInt()
                    val fL = dL - iL
                    val aL = choBufL[(choWrite - iL) and choMask]
                    val bL = choBufL[(choWrite - iL - 1) and choMask]
                    outWetL += (aL + (bL - aL) * fL) * choWet

                    val iR = dR.toInt()
                    val fR = dR - iR
                    val aR = choBufR[(choWrite - iR) and choMask]
                    val bR = choBufR[(choWrite - iR - 1) and choMask]
                    outWetR += (aR + (bR - aR) * fR) * choWet
                }
                if (fxDimMix > 0.001f) {
                    val side = (choBufL[(choWrite - dimTap) and choMask] - choBufR[(choWrite - (dimTap * 3 / 4)) and choMask]) * dimGain
                    outWetL += side
                    outWetR -= side
                }
                l[i] = inL + outWetL
                r[i] = inR + outWetR
                choWrite = (choWrite + 1) and choMask
            }
        }

        // 3. OTT-style 2-band Multiband Upward/Downward Punch
        if (fxOttMix > 0.001f) {
            val xoCoef = FastMath.onePoleCoef(0.0005f, sampleRate) // ~320 Hz crossover
            val att = 0.004f
            val rel = 0.0004f
            val wet = fxOttMix
            val dry = 1f - wet
            for (i in 0 until count) {
                val inL = l[i]
                val inR = r[i]
                ottLpL += (inL - ottLpL) * xoCoef
                ottLpR += (inR - ottLpR) * xoCoef
                val hiL = inL - ottLpL
                val hiR = inR - ottLpR

                val loMag = max(abs(ottLpL), abs(ottLpR))
                val hiMag = max(abs(hiL), abs(hiR))
                ottLoEnv += (loMag - ottLoEnv) * (if (loMag > ottLoEnv) att else rel)
                ottHiEnv += (hiMag - ottHiEnv) * (if (hiMag > ottHiEnv) att else rel)

                // Upward lift for quiet detail + gentle downward squeeze on peaks
                val loGain = (0.18f / (ottLoEnv + 0.04f)).pow(0.42f).coerceIn(0.45f, 2.2f)
                val hiGain = (0.16f / (ottHiEnv + 0.035f)).pow(0.45f).coerceIn(0.45f, 2.5f)
                val compL = FastMath.tanh((ottLpL * loGain + hiL * hiGain) * 0.9f)
                val compR = FastMath.tanh((ottLpR * loGain + hiR * hiGain) * 0.9f)
                l[i] = inL * dry + compL * wet
                r[i] = inR * dry + compR * wet
            }
        }

        // 4. Stereo Ping-Pong Delay
        if (fxDelayMix > 0.001f) {
            val dFramesL = (sampleRate * 0.25f).toInt().coerceIn(64, dlyMask - 4)
            val dFramesR = (sampleRate * 0.375f).toInt().coerceIn(64, dlyMask - 4)
            val fb = 0.38f
            val damp = 0.35f
            val wet = fxDelayMix * 0.7f
            for (i in 0 until count) {
                val inL = l[i]
                val inR = r[i]
                val tapL = dlyBufL[(dlyWrite - dFramesL) and dlyMask]
                val tapR = dlyBufR[(dlyWrite - dFramesR) and dlyMask]
                dlyLpL += (tapL - dlyLpL) * (1f - damp)
                dlyLpR += (tapR - dlyLpR) * (1f - damp)
                dlyBufL[dlyWrite] = inL + dlyLpR * fb + DENORMAL
                dlyBufR[dlyWrite] = inR + dlyLpL * fb + DENORMAL
                l[i] = inL + dlyLpL * wet
                r[i] = inR + dlyLpR * wet
                dlyWrite = (dlyWrite + 1) and dlyMask
            }
        }

        // 5. Compact Schroeder Stereo Reverb
        if (fxReverbMix > 0.001f) {
            val fb = 0.78f
            val damp = 0.35f
            val wet = fxReverbMix * 0.55f
            for (i in 0 until count) {
                val inL = l[i]
                val inR = r[i]
                val monoIn = (inL + inR) * 0.35f

                // Left combs
                val c1L = revC1L[revC1PosL]
                revDampL += (c1L - revDampL) * (1f - damp)
                revC1L[revC1PosL] = monoIn + revDampL * fb + DENORMAL
                revC1PosL++; if (revC1PosL >= revC1L.size) revC1PosL = 0

                val c2L = revC2L[revC2PosL]
                revC2L[revC2PosL] = monoIn + c2L * fb + DENORMAL
                revC2PosL++; if (revC2PosL >= revC2L.size) revC2PosL = 0

                val sumL = c1L + c2L
                val apOldL = revApL[revApPosL]
                val apOutL = -0.5f * sumL + apOldL
                revApL[revApPosL] = sumL + 0.5f * apOutL + DENORMAL
                revApPosL++; if (revApPosL >= revApL.size) revApPosL = 0

                // Right combs
                val c1R = revC1R[revC1PosR]
                revDampR += (c1R - revDampR) * (1f - damp)
                revC1R[revC1PosR] = monoIn + revDampR * fb + DENORMAL
                revC1PosR++; if (revC1PosR >= revC1R.size) revC1PosR = 0

                val c2R = revC2R[revC2PosR]
                revC2R[revC2PosR] = monoIn + c2R * fb + DENORMAL
                revC2PosR++; if (revC2PosR >= revC2R.size) revC2PosR = 0

                val sumR = c1R + c2R
                val apOldR = revApR[revApPosR]
                val apOutR = -0.5f * sumR + apOldR
                revApR[revApPosR] = sumR + 0.5f * apOutR + DENORMAL
                revApPosR++; if (revApPosR >= revApR.size) revApPosR = 0

                l[i] = inL + apOutL * wet
                r[i] = inR + apOutR * wet
            }
        }
    }

    private fun blep(t: Float, dt: Float): Float = when {
        t < dt -> {
            val x = t / dt
            x + x - x * x - 1f
        }
        t > 1f - dt -> {
            val x = (t - 1f) / dt
            x * x + x + x + 1f
        }
        else -> 0f
    }

    private fun osc(wave: Int, ph: Float, dt: Float, table: Int, position: Float, mip: Int): Float = when (wave) {
        WAVE_SINE -> FastMath.sin01(ph)
        WAVE_TRIANGLE -> 1f - 4f * abs(ph - 0.5f)
        WAVE_SAW -> 2f * ph - 1f - blep(ph, dt)
        WAVE_SQUARE -> {
            val pw = pulseWidth
            var v = (if (ph < pw) 1f else -1f) + blep(ph, dt)
            var p2 = ph + 1f - pw
            if (p2 >= 1f) p2 -= 1f
            v -= blep(p2, dt)
            v - (2f * pw - 1f)
        }
        WAVE_WAVETABLE -> WavetableBank.sample(table, position, ph, mip)
        else -> noise.next()
    }

    private inner class Voice {
        var active = false
        var gate = false
        var pitch = -1
        var order = 0L
        var velRaw = 0.8f
        var velGain = 1f
        var panL = 1f
        var panR = 1f
        var note = 60f
        var target = 60f

        // Explicit note-to-note glide state (from piano roll slide notes)
        var gliding = false
        var glideFromPitch = 60f
        var glideToPitch = 60f
        var glidePos = 0
        var glideFrames = 1
        var glideCurve = 0f
        var glideRateHz = 0f
        var glideModPhase = 0f

        val ph1 = FloatArray(MAX_UNISON)
        val ph2 = FloatArray(MAX_UNISON)
        val dt1 = FloatArray(MAX_UNISON)
        val dt2 = FloatArray(MAX_UNISON)
        val mip1 = IntArray(MAX_UNISON)
        val mip2 = IntArray(MAX_UNISON)
        var subPh = 0f
        var subDt = 0f

        val amp = Adsr()
        val fenv = Adsr()
        val env3 = Adsr()

        private var a1 = 0f
        private var a2 = 0f
        private var a3 = 0f
        private var k = 1f
        // Second filter coefficients for Formant mode
        private var fb1 = 0f
        private var fb2 = 0f
        private var fb3 = 0f
        private var kb = 0.4f

        // Comb filter buffer (allocated in prepare)
        private var combL = FloatArray(2048)
        private var combR = FloatArray(2048)
        private var combMask = 2047
        private var combWrite = 0
        private var combDelay = 100f
        private var combFb = 0.7f

        private var gain = 0f
        private var modPos1 = 0.5f
        private var modPos2 = 0.5f
        private var modWarp1 = 0f
        private var modWarp2 = 0f
        private var modPanL = 1f
        private var modPanR = 1f

        // two cascaded stereo SVF stages
        private var l1a = 0f; private var l1b = 0f
        private var r1a = 0f; private var r1b = 0f
        private var l2a = 0f; private var l2b = 0f
        private var r2a = 0f; private var r2b = 0f
        private var dcL = 0f; private var dcR = 0f

        fun prepare(sr: Int) {
            val sz = Integer.highestOneBit((sr / 18).coerceAtLeast(256)) shl 1
            if (combL.size != sz) {
                combL = FloatArray(sz)
                combR = FloatArray(sz)
                combMask = sz - 1
            }
        }

        fun clearFilter() {
            l1a = 0f; l1b = 0f; r1a = 0f; r1b = 0f
            l2a = 0f; l2b = 0f; r2a = 0f; r2b = 0f
            dcL = 0f; dcR = 0f
            combL.fill(0f); combR.fill(0f); combWrite = 0
        }

        fun fastRelease() {
            gate = false
            amp.setRelease(0.006f, sampleRate)
            amp.gateOff()
            fenv.gateOff()
            env3.gateOff()
        }

        fun release() {
            gate = false
            amp.gateOff()
            fenv.gateOff()
            env3.gateOff()
        }

        /** Control-rate update: slide/glide, mod matrix, pitch, filter coefficients, tremolo. */
        fun control() {
            if (gliding) {
                glidePos += CTRL
                val t = (glidePos.toFloat() / glideFrames).coerceIn(0f, 1f)
                val shaped = FastMath.glideBias(t, glideCurve)
                val vib = if (glideRateHz > 0.01f) {
                    glideModPhase += glideRateHz / controlRate
                    if (glideModPhase >= 1f) glideModPhase -= glideModPhase.toInt()
                    FastMath.sin01(glideModPhase) * 0.35f * (1f - t * 0.5f)
                } else 0f
                if (glidePos >= glideFrames) {
                    gliding = false
                    note = glideToPitch
                } else {
                    note = glideFromPitch + (glideToPitch - glideFromPitch) * shaped + vib
                }
            } else {
                val diff = target - note
                note = if (glideCoef >= 1f || abs(diff) < 0.001f) target else note + diff * glideCoef
            }

            val env = fenv.next()
            val e3 = env3.next()

            // Evaluate 4-slot Modulation Matrix
            modTargets.fill(0f)
            for (m in 0 until MOD_SLOTS) {
                val s = modSrc[m]
                val d = modDst[m]
                val amt = modAmt[m]
                if (s == 0 || d == 0 || abs(amt) < 0.0005f) continue
                val srcVal = when (s) {
                    1 -> lfoValue
                    2 -> lfo2Value
                    3 -> lfo3Value
                    4 -> env
                    5 -> e3
                    6 -> velRaw
                    7 -> ((note - 60f) / 36f).coerceIn(-1f, 1f)
                    else -> 0f
                }
                modTargets[d] += srcVal * amt
            }

            modPos1 = (position1 + modTargets[MOD_DST_OSC1_POS]).coerceIn(0f, 1f)
            modWarp1 = (warpAmt1 + modTargets[MOD_DST_OSC1_WARP]).coerceIn(0f, 1f)
            modPos2 = (position2 + modTargets[MOD_DST_OSC2_POS]).coerceIn(0f, 1f)
            modWarp2 = (warpAmt2 + modTargets[MOD_DST_OSC2_WARP]).coerceIn(0f, 1f)

            val modDetune = modTargets[MOD_DST_UNI_DETUNE]
            val n1 = note + osc1Semis + lfoValue * lfoPitch + modTargets[MOD_DST_PITCH] * 12f
            val f1 = 440f * 2f.pow((n1 - 69f) / 12f)
            val inv = 1f / sampleRate
            val f2 = f1 * osc2Ratio
            for (u in 0 until unison) {
                val r = if (abs(modDetune) < 0.001f || unison == 1) {
                    uniRatio[u]
                } else {
                    val pos = (u.toFloat() / (unison - 1)) * 2f - 1f
                    val d = (uniDetuneRaw + modDetune).coerceIn(0f, 1.5f) * 0.5f
                    2f.pow(pos * d / 12f)
                }
                val d1 = min(0.45f, f1 * r * inv)
                val d2 = min(0.45f, f2 * r * inv)
                dt1[u] = d1
                dt2[u] = d2
                mip1[u] = WavetableBank.mipFor(d1)
                mip2[u] = WavetableBank.mipFor(d2)
            }
            subDt = min(0.45f, f1 * 0.5f * inv)

            val semis = envAmount * env + keyTrack * (note - 60f) + lfoValue * lfoCutoff + modTargets[MOD_DST_CUTOFF] * 60f
            val fc = (cutoff * 2f.pow(semis / 12f)).coerceIn(20f, sampleRate * 0.45f)
            val resMod = (resonance + modTargets[MOD_DST_RESO] * 0.6f).coerceIn(0f, 0.97f)
            val g = tan(FastMath.PI_F * fc * inv)
            k = 2f - 2f * resMod
            a1 = 1f / (1f + g * (g + k))
            a2 = g * a1
            a3 = g * a2

            if (filterType == FILTER_FORMANT) {
                val fc2 = (fc * 2.15f).coerceIn(60f, sampleRate * 0.45f)
                val g2 = tan(FastMath.PI_F * fc2 * inv)
                kb = (2f - 2f * (0.45f + resMod * 0.45f)).coerceIn(0.08f, 1.5f)
                fb1 = 1f / (1f + g2 * (g2 + kb))
                fb2 = g2 * fb1
                fb3 = g2 * fb2
            } else if (filterType == FILTER_COMB) {
                combDelay = (sampleRate / fc).coerceIn(4f, (combMask - 4).toFloat())
                combFb = (0.35f + resMod * 0.58f).coerceIn(0f, 0.94f)
            }

            val panMod = modTargets[MOD_DST_PAN].coerceIn(-1f, 1f)
            modPanL = panL * panLeft(panMod)
            modPanR = panR * panRight(panMod)
            val lvMod = (1f + modTargets[MOD_DST_LEVEL]).coerceIn(0f, 1.6f)
            gain = VOICE_GAIN * level * velGain * lvMod * (1f - lfoAmp * (0.5f - 0.5f * lfoValue))
        }

        fun render(outL: FloatArray, outR: FloatArray, offset: Int, count: Int) {
            val uni = unison
            val w1 = wave1
            val w2 = wave2
            val wt1 = table1
            val wt2 = table2
            val pos1 = modPos1
            val pos2 = modPos2
            val wrp1 = warp1
            val wrpA1 = modWarp1
            val wrp2 = warp2
            val wrpA2 = modWarp2
            val lv1 = level1
            val lv2 = level2
            val sub = subLevel
            val nz = noiseLevel
            val type = filterType
            val a1 = a1; val a2 = a2; val a3 = a3; val k = k
            val fb1 = fb1; val fb2 = fb2; val fb3 = fb3
            val gain = gain
            val isStereo = stereo
            val useOsc2 = lv2 > 0.0005f
            val needOsc2ForFm = wrp1 == WARP_FM && wrpA1 > 0.001f
            val useDrive = drive > 0.001f
            val pL = modPanL
            val pR = modPanR
            var l1a = l1a; var l1b = l1b
            var r1a = r1a; var r1b = r1b
            var l2a = l2a; var l2b = l2b
            var r2a = r2a; var r2b = r2b
            var subPh = subPh
            var dcL = dcL; var dcR = dcR
            var cWrite = combWrite

            for (i in offset until offset + count) {
                var sl = 0f
                var sr = 0f
                for (u in 0 until uni) {
                    var ph = ph1[u]
                    val d = dt1[u]
                    var s2 = 0f
                    var q = ph2[u]
                    val d2 = dt2[u]
                    if (useOsc2 || needOsc2ForFm) {
                        val wph2 = if (wrp2 == WARP_NONE || wrpA2 < 0.001f) q else warpPhase(q, wrp2, wrpA2, 0f)
                        s2 = osc(w2, wph2, d2, wt2, pos2, mip2[u])
                        q += d2
                        if (q >= 1f) q -= 1f
                        ph2[u] = q
                    }
                    val wph1 = if (wrp1 == WARP_NONE || wrpA1 < 0.001f) ph else warpPhase(ph, wrp1, wrpA1, s2)
                    var s = osc(w1, wph1, d, wt1, pos1, mip1[u]) * lv1
                    if (useOsc2) s += s2 * lv2
                    ph += d
                    if (ph >= 1f) ph -= 1f
                    ph1[u] = ph
                    sl += s * uniPanL[u]
                    sr += s * uniPanR[u]
                }
                var center = 0f
                if (sub > 0.0005f) {
                    center += FastMath.sin01(subPh) * sub
                    subPh += subDt
                    if (subPh >= 1f) subPh -= 1f
                }
                if (nz > 0.0005f) center += noise.next() * nz
                sl += center
                sr += center

                if (useDrive) {
                    sl = FastMath.tanh(sl * driveGain) * driveComp
                    dcL += (sl - dcL) * dcCoef
                    sl -= dcL
                    if (isStereo) {
                        sr = FastMath.tanh(sr * driveGain) * driveComp
                        dcR += (sr - dcR) * dcCoef
                        sr -= dcR
                    }
                }

                // ---- filter, left ----
                var yl: Float
                var yr: Float
                if (type == FILTER_COMB) {
                    val di = combDelay.toInt()
                    val df = combDelay - di
                    val tapL0 = combL[(cWrite - di) and combMask]
                    val tapL1 = combL[(cWrite - di - 1) and combMask]
                    val delL = tapL0 + (tapL1 - tapL0) * df
                    yl = (sl + delL * combFb) * 0.65f
                    combL[cWrite] = yl + DENORMAL
                    if (isStereo) {
                        val tapR0 = combR[(cWrite - di) and combMask]
                        val tapR1 = combR[(cWrite - di - 1) and combMask]
                        val delR = tapR0 + (tapR1 - tapR0) * df
                        yr = (sr + delR * combFb) * 0.65f
                        combR[cWrite] = yr + DENORMAL
                    } else {
                        yr = yl
                    }
                    cWrite = (cWrite + 1) and combMask
                } else {
                    var v3 = sl - l1b
                    var v1 = a1 * l1a + a2 * v3
                    var v2 = l1b + a2 * l1a + a3 * v3
                    l1a = 2f * v1 - l1a
                    l1b = 2f * v2 - l1b
                    yl = when (type) {
                        FILTER_LP12 -> v2
                        FILTER_LP24 -> {
                            val x2 = v2
                            v3 = x2 - l2b
                            v1 = a1 * l2a + a2 * v3
                            v2 = l2b + a2 * l2a + a3 * v3
                            l2a = 2f * v1 - l2a
                            l2b = 2f * v2 - l2b
                            v2
                        }
                        FILTER_HP -> sl - k * v1 - v2
                        FILTER_NOTCH -> sl - k * v1
                        FILTER_FORMANT -> {
                            val b1 = v1
                            val u3 = sl - l2b
                            val u1 = fb1 * l2a + fb2 * u3
                            val u2 = l2b + fb2 * l2a + fb3 * u3
                            l2a = 2f * u1 - l2a
                            l2b = 2f * u2 - l2b
                            (b1 + u1 * 0.85f) * 0.85f
                        }
                        else -> v1
                    }
                    yr = yl
                    if (isStereo) {
                        v3 = sr - r1b
                        v1 = a1 * r1a + a2 * v3
                        v2 = r1b + a2 * r1a + a3 * v3
                        r1a = 2f * v1 - r1a
                        r1b = 2f * v2 - r1b
                        yr = when (type) {
                            FILTER_LP12 -> v2
                            FILTER_LP24 -> {
                                val x2 = v2
                                v3 = x2 - r2b
                                v1 = a1 * r2a + a2 * v3
                                v2 = r2b + a2 * r2a + a3 * v3
                                r2a = 2f * v1 - r2a
                                r2b = 2f * v2 - r2b
                                v2
                            }
                            FILTER_HP -> sr - k * v1 - v2
                            FILTER_NOTCH -> sr - k * v1
                            FILTER_FORMANT -> {
                                val b1 = v1
                                val u3 = sr - r2b
                                val u1 = fb1 * r2a + fb2 * u3
                                val u2 = r2b + fb2 * r2a + fb3 * u3
                                r2a = 2f * u1 - r2a
                                r2b = 2f * u2 - r2b
                                (b1 + u1 * 0.85f) * 0.85f
                            }
                            else -> v1
                        }
                    }
                }

                val a = amp.next() * gain
                outL[i] += yl * a * pL
                outR[i] += yr * a * pR
            }

            this.l1a = l1a; this.l1b = l1b
            this.r1a = r1a; this.r1b = r1b
            this.l2a = l2a; this.l2b = l2b
            this.r2a = r2a; this.r2b = r2b
            this.subPh = subPh
            this.dcL = dcL; this.dcR = dcR
            this.combWrite = cWrite
            if (amp.isIdle) active = false
        }
    }

    companion object {
        const val TYPE_ID = "synth"

        const val MAX_VOICES = 12
        const val MAX_UNISON = 5
        private const val HELD_MAX = 16
        private const val CTRL = 16
        private const val VOICE_GAIN = 0.3f

        /** A single-voice patch may be louder: there are no other voices to add up. */
        private const val MONO_BOOST = 1.9f

        const val WAVE_SINE = 0
        const val WAVE_TRIANGLE = 1
        const val WAVE_SAW = 2
        const val WAVE_SQUARE = 3
        const val WAVE_NOISE = 4
        const val WAVE_WAVETABLE = 5

        const val WARP_NONE = 0
        const val WARP_BEND_PLUS = 1
        const val WARP_BEND_MINUS = 2
        const val WARP_SYNC = 3
        const val WARP_PWM = 4
        const val WARP_FM = 5
        const val WARP_MIRROR = 6

        const val FILTER_LP12 = 0
        const val FILTER_LP24 = 1
        const val FILTER_HP = 2
        const val FILTER_BP = 3
        const val FILTER_NOTCH = 4
        const val FILTER_COMB = 5
        const val FILTER_FORMANT = 6

        const val MODE_POLY = 0
        const val MODE_MONO = 1
        const val MODE_LEGATO = 2

        const val MOD_SLOTS = 4
        const val MOD_SRC_COUNT = 8
        const val MOD_TARGET_COUNT = 11

        const val MOD_DST_NONE = 0
        const val MOD_DST_OSC1_POS = 1
        const val MOD_DST_OSC1_WARP = 2
        const val MOD_DST_OSC2_POS = 3
        const val MOD_DST_OSC2_WARP = 4
        const val MOD_DST_PITCH = 5
        const val MOD_DST_CUTOFF = 6
        const val MOD_DST_RESO = 7
        const val MOD_DST_PAN = 8
        const val MOD_DST_LEVEL = 9
        const val MOD_DST_UNI_DETUNE = 10

        /** Serum-style phase distortion/warping; shared between DSP and wavetable preview canvas. */
        fun warpPhase(ph: Float, warpMode: Int, amt: Float, modOsc: Float = 0f): Float {
            if (warpMode == WARP_NONE || amt <= 0.0005f) return ph
            return when (warpMode) {
                WARP_BEND_PLUS -> {
                    val k = 1f + amt * 5f
                    (ph * k).coerceAtMost(1f) * 0.5f + if (ph > 1f / k) ((ph - 1f / k) / (1f - 1f / k)).coerceIn(0f, 1f) * 0.5f else 0f
                }
                WARP_BEND_MINUS -> {
                    val pivot = 0.5f - amt * 0.42f
                    if (ph < 0.5f) (ph / 0.5f) * pivot else pivot + ((ph - 0.5f) / 0.5f) * (1f - pivot)
                }
                WARP_SYNC -> {
                    val mult = 1f + amt * 5f
                    val w = ph * mult
                    w - w.toInt()
                }
                WARP_PWM -> {
                    val split = 0.5f + amt * 0.45f
                    if (ph < split) (ph / split) * 0.5f else 0.5f + ((ph - split) / (1f - split)) * 0.5f
                }
                WARP_FM -> {
                    val w = ph + modOsc * amt * 0.65f + 4f
                    w - w.toInt()
                }
                WARP_MIRROR -> {
                    val f = ph * (1f + amt * 3f)
                    val m = f - f.toInt()
                    if (f.toInt() % 2 == 1) 1f - m else m
                }
                else -> ph
            }.coerceIn(0f, 0.9999f)
        }

        // ---- Original parameter indices 0..40 (DO NOT REORDER) ----
        const val OSC1_WAVE = 0
        const val OSC1_TABLE = 1
        const val OSC1_POSITION = 2
        const val OSC1_OCT = 3
        const val OSC1_LEVEL = 4
        const val PULSE_WIDTH = 5
        const val OSC2_WAVE = 6
        const val OSC2_TABLE = 7
        const val OSC2_POSITION = 8
        const val OSC2_OCT = 9
        const val OSC2_SEMI = 10
        const val OSC2_DETUNE = 11
        const val OSC2_LEVEL = 12
        const val SUB_LEVEL = 13
        const val NOISE_LEVEL = 14
        const val UNISON = 15
        const val UNI_DETUNE = 16
        const val UNI_SPREAD = 17
        const val FLT_TYPE = 18
        const val CUTOFF = 19
        const val RESO = 20
        const val ENV_AMT = 21
        const val KEYTRACK = 22
        const val DRIVE = 23
        const val AMP_A = 24
        const val AMP_D = 25
        const val AMP_S = 26
        const val AMP_R = 27
        const val FLT_A = 28
        const val FLT_D = 29
        const val FLT_S = 30
        const val FLT_R = 31
        const val LFO_WAVE = 32
        const val LFO_RATE = 33
        const val LFO_PITCH = 34
        const val LFO_CUTOFF = 35
        const val LFO_AMP = 36
        const val MODE = 37
        const val GLIDE = 38
        const val VEL_SENS = 39
        const val LEVEL = 40

        // ---- Serum parameter indices 41..74 ----
        const val OSC1_WARP = 41
        const val OSC1_WARP_AMT = 42
        const val OSC2_WARP = 43
        const val OSC2_WARP_AMT = 44
        const val UNI_PHASE = 45
        const val UNI_RAND = 46
        const val ENV3_A = 47
        const val ENV3_D = 48
        const val ENV3_S = 49
        const val ENV3_R = 50
        const val LFO2_WAVE = 51
        const val LFO2_RATE = 52
        const val LFO3_WAVE = 53
        const val LFO3_RATE = 54
        const val MOD1_SRC = 55
        const val MOD1_DST = 56
        const val MOD1_AMT = 57
        const val MOD2_SRC = 58
        const val MOD2_DST = 59
        const val MOD2_AMT = 60
        const val MOD3_SRC = 61
        const val MOD3_DST = 62
        const val MOD3_AMT = 63
        const val MOD4_SRC = 64
        const val MOD4_DST = 65
        const val MOD4_AMT = 66
        const val FX_DIM_MIX = 67
        const val FX_DIST_MODE = 68
        const val FX_DIST_DRIVE = 69
        const val FX_DIST_MIX = 70
        const val FX_CHORUS_MIX = 71
        const val FX_OTT_MIX = 72
        const val FX_DELAY_MIX = 73
        const val FX_REVERB_MIX = 74

        private val G_OSC1 = R.string.g_osc1
        private val G_OSC2 = R.string.g_osc2
        private val G_MIX = R.string.g_mix
        private val G_UNISON = R.string.g_unison
        private val G_FILTER = R.string.g_filter
        private val G_AMP = R.string.g_amp_env
        private val G_FENV = R.string.g_filter_env
        private val G_ENV3 = R.string.g_mod_env
        private val G_LFO = R.string.g_lfo
        private val G_LFO2 = R.string.g_lfo2
        private val G_LFO3 = R.string.g_lfo3
        private val G_MOD = R.string.g_mod_matrix
        private val G_FX = R.string.g_synth_fx
        private val G_VOICE = R.string.g_voice

        val PARAMS: List<ParamSpec> = listOf(
            // 0..40 (original)
            ParamSpec("osc1Wave", R.string.p_wave, 0f, WAVE_WAVETABLE.toFloat(), 2f, choicesRes = R.array.arr_waves, group = G_OSC1),
            ParamSpec("osc1Table", R.string.p_wt_table, 0f, (WavetableBank.TABLE_COUNT - 1).toFloat(), 0f, choicesRes = R.array.arr_wavetables, group = G_OSC1),
            ParamSpec("osc1Position", R.string.p_wt_position, 0f, 1f, 0.5f, ParamUnit.PERCENT, group = G_OSC1),
            ParamSpec("osc1Oct", R.string.p_octave, -2f, 2f, 0f, ParamUnit.OCTAVES, group = G_OSC1, integer = true),
            ParamSpec("osc1Level", R.string.p_level, 0f, 1f, 0.8f, ParamUnit.PERCENT, group = G_OSC1),
            ParamSpec("pulseWidth", R.string.p_pulse_width, 0.05f, 0.95f, 0.5f, ParamUnit.PERCENT, group = G_OSC1),
            ParamSpec("osc2Wave", R.string.p_wave, 0f, WAVE_WAVETABLE.toFloat(), 2f, choicesRes = R.array.arr_waves, group = G_OSC2),
            ParamSpec("osc2Table", R.string.p_wt_table, 0f, (WavetableBank.TABLE_COUNT - 1).toFloat(), 0f, choicesRes = R.array.arr_wavetables, group = G_OSC2),
            ParamSpec("osc2Position", R.string.p_wt_position, 0f, 1f, 0.5f, ParamUnit.PERCENT, group = G_OSC2),
            ParamSpec("osc2Oct", R.string.p_octave, -2f, 2f, 0f, ParamUnit.OCTAVES, group = G_OSC2, integer = true),
            ParamSpec("osc2Semi", R.string.p_semitones, -12f, 12f, 0f, ParamUnit.SEMITONES, group = G_OSC2, integer = true),
            ParamSpec("osc2Detune", R.string.p_detune, -50f, 50f, 8f, ParamUnit.CENTS, group = G_OSC2),
            ParamSpec("osc2Level", R.string.p_level, 0f, 1f, 0f, ParamUnit.PERCENT, group = G_OSC2),
            ParamSpec("subLevel", R.string.p_sub, 0f, 1f, 0f, ParamUnit.PERCENT, group = G_MIX),
            ParamSpec("noiseLevel", R.string.p_noise, 0f, 1f, 0f, ParamUnit.PERCENT, group = G_MIX),
            ParamSpec("unison", R.string.p_voices, 1f, 5f, 1f, ParamUnit.INT, group = G_UNISON, integer = true),
            ParamSpec("uniDetune", R.string.p_detune, 0f, 1f, 0.3f, ParamUnit.PERCENT, group = G_UNISON),
            ParamSpec("uniSpread", R.string.p_stereo, 0f, 1f, 0.7f, ParamUnit.PERCENT, group = G_UNISON),
            ParamSpec("filterType", R.string.p_type, 0f, FILTER_FORMANT.toFloat(), 0f, choicesRes = R.array.arr_synth_filters, group = G_FILTER),
            ParamSpec("cutoff", R.string.p_cutoff, 30f, 20000f, 6000f, ParamUnit.HZ, ParamCurve.EXP, group = G_FILTER),
            ParamSpec("resonance", R.string.p_resonance, 0f, 1f, 0.15f, ParamUnit.PERCENT, group = G_FILTER),
            ParamSpec("envAmount", R.string.p_env_amount, -1f, 1f, 0f, ParamUnit.PERCENT, group = G_FILTER),
            ParamSpec("keyTrack", R.string.p_key_track, 0f, 1f, 0.3f, ParamUnit.PERCENT, group = G_FILTER),
            ParamSpec("drive", R.string.p_drive, 0f, 1f, 0f, ParamUnit.PERCENT, group = G_FILTER),
            ParamSpec("ampAttack", R.string.p_attack, 0.001f, 5f, 0.005f, ParamUnit.SECONDS, ParamCurve.EXP, group = G_AMP),
            ParamSpec("ampDecay", R.string.p_decay, 0.005f, 5f, 0.25f, ParamUnit.SECONDS, ParamCurve.EXP, group = G_AMP),
            ParamSpec("ampSustain", R.string.p_sustain, 0f, 1f, 0.8f, ParamUnit.PERCENT, group = G_AMP),
            ParamSpec("ampRelease", R.string.p_release, 0.005f, 8f, 0.2f, ParamUnit.SECONDS, ParamCurve.EXP, group = G_AMP),
            ParamSpec("fltAttack", R.string.p_attack, 0.001f, 5f, 0.005f, ParamUnit.SECONDS, ParamCurve.EXP, group = G_FENV),
            ParamSpec("fltDecay", R.string.p_decay, 0.005f, 5f, 0.3f, ParamUnit.SECONDS, ParamCurve.EXP, group = G_FENV),
            ParamSpec("fltSustain", R.string.p_sustain, 0f, 1f, 0.3f, ParamUnit.PERCENT, group = G_FENV),
            ParamSpec("fltRelease", R.string.p_release, 0.005f, 8f, 0.3f, ParamUnit.SECONDS, ParamCurve.EXP, group = G_FENV),
            ParamSpec("lfoWave", R.string.p_wave, 0f, 4f, 0f, choicesRes = R.array.arr_lfo_waves, group = G_LFO),
            ParamSpec("lfoRate", R.string.p_rate, 0.05f, 30f, 5f, ParamUnit.HZ, ParamCurve.EXP, group = G_LFO),
            ParamSpec("lfoPitch", R.string.p_to_pitch, 0f, 1f, 0f, ParamUnit.PERCENT, group = G_LFO),
            ParamSpec("lfoCutoff", R.string.p_to_cutoff, -1f, 1f, 0f, ParamUnit.PERCENT, group = G_LFO),
            ParamSpec("lfoAmp", R.string.p_to_volume, 0f, 1f, 0f, ParamUnit.PERCENT, group = G_LFO),
            ParamSpec("mode", R.string.p_mode, 0f, 2f, 0f, choicesRes = R.array.arr_voice_modes, group = G_VOICE),
            ParamSpec("glide", R.string.p_glide, 0f, 1f, 0f, ParamUnit.SECONDS, ParamCurve.SQUARE, group = G_VOICE),
            ParamSpec("velSens", R.string.p_velocity, 0f, 1f, 0.6f, ParamUnit.PERCENT, group = G_VOICE),
            ParamSpec("level", R.string.p_level, 0f, 1f, 0.7f, ParamUnit.PERCENT, group = G_VOICE),
            // 41..74 (Serum-style wavetable synth extensions)
            ParamSpec("osc1Warp", R.string.p_warp_mode, 0f, WARP_MIRROR.toFloat(), 0f, choicesRes = R.array.arr_warp_modes, group = G_OSC1),
            ParamSpec("osc1WarpAmt", R.string.p_warp_amt, 0f, 1f, 0f, ParamUnit.PERCENT, group = G_OSC1),
            ParamSpec("osc2Warp", R.string.p_warp_mode, 0f, WARP_MIRROR.toFloat(), 0f, choicesRes = R.array.arr_warp_modes, group = G_OSC2),
            ParamSpec("osc2WarpAmt", R.string.p_warp_amt, 0f, 1f, 0f, ParamUnit.PERCENT, group = G_OSC2),
            ParamSpec("uniPhase", R.string.p_phase, 0f, 1f, 0f, ParamUnit.PERCENT, group = G_UNISON),
            ParamSpec("uniRand", R.string.p_phase_rand, 0f, 1f, 1f, ParamUnit.PERCENT, group = G_UNISON),
            ParamSpec("env3Attack", R.string.p_attack, 0.001f, 5f, 0.005f, ParamUnit.SECONDS, ParamCurve.EXP, group = G_ENV3),
            ParamSpec("env3Decay", R.string.p_decay, 0.005f, 5f, 0.35f, ParamUnit.SECONDS, ParamCurve.EXP, group = G_ENV3),
            ParamSpec("env3Sustain", R.string.p_sustain, 0f, 1f, 0f, ParamUnit.PERCENT, group = G_ENV3),
            ParamSpec("env3Release", R.string.p_release, 0.005f, 8f, 0.2f, ParamUnit.SECONDS, ParamCurve.EXP, group = G_ENV3),
            ParamSpec("lfo2Wave", R.string.p_wave, 0f, 4f, 0f, choicesRes = R.array.arr_lfo_waves, group = G_LFO2),
            ParamSpec("lfo2Rate", R.string.p_rate, 0.05f, 30f, 2f, ParamUnit.HZ, ParamCurve.EXP, group = G_LFO2),
            ParamSpec("lfo3Wave", R.string.p_wave, 0f, 4f, 1f, choicesRes = R.array.arr_lfo_waves, group = G_LFO3),
            ParamSpec("lfo3Rate", R.string.p_rate, 0.05f, 30f, 0.5f, ParamUnit.HZ, ParamCurve.EXP, group = G_LFO3),
            ParamSpec("mod1Src", R.string.p_mod1_src, 0f, (MOD_SRC_COUNT - 1).toFloat(), 0f, choicesRes = R.array.arr_mod_sources, group = G_MOD),
            ParamSpec("mod1Dst", R.string.p_mod1_dst, 0f, (MOD_TARGET_COUNT - 1).toFloat(), 0f, choicesRes = R.array.arr_mod_targets, group = G_MOD),
            ParamSpec("mod1Amt", R.string.p_mod1_amt, -1f, 1f, 0f, ParamUnit.PERCENT, group = G_MOD),
            ParamSpec("mod2Src", R.string.p_mod2_src, 0f, (MOD_SRC_COUNT - 1).toFloat(), 0f, choicesRes = R.array.arr_mod_sources, group = G_MOD),
            ParamSpec("mod2Dst", R.string.p_mod2_dst, 0f, (MOD_TARGET_COUNT - 1).toFloat(), 0f, choicesRes = R.array.arr_mod_targets, group = G_MOD),
            ParamSpec("mod2Amt", R.string.p_mod2_amt, -1f, 1f, 0f, ParamUnit.PERCENT, group = G_MOD),
            ParamSpec("mod3Src", R.string.p_mod3_src, 0f, (MOD_SRC_COUNT - 1).toFloat(), 0f, choicesRes = R.array.arr_mod_sources, group = G_MOD),
            ParamSpec("mod3Dst", R.string.p_mod3_dst, 0f, (MOD_TARGET_COUNT - 1).toFloat(), 0f, choicesRes = R.array.arr_mod_targets, group = G_MOD),
            ParamSpec("mod3Amt", R.string.p_mod3_amt, -1f, 1f, 0f, ParamUnit.PERCENT, group = G_MOD),
            ParamSpec("mod4Src", R.string.p_mod4_src, 0f, (MOD_SRC_COUNT - 1).toFloat(), 0f, choicesRes = R.array.arr_mod_sources, group = G_MOD),
            ParamSpec("mod4Dst", R.string.p_mod4_dst, 0f, (MOD_TARGET_COUNT - 1).toFloat(), 0f, choicesRes = R.array.arr_mod_targets, group = G_MOD),
            ParamSpec("mod4Amt", R.string.p_mod4_amt, -1f, 1f, 0f, ParamUnit.PERCENT, group = G_MOD),
            ParamSpec("fxDimMix", R.string.p_fx_dim, 0f, 1f, 0f, ParamUnit.PERCENT, group = G_FX),
            ParamSpec("fxDistMode", R.string.p_fx_dist_mode, 0f, 3f, 0f, choicesRes = R.array.arr_dist_modes, group = G_FX),
            ParamSpec("fxDistDrive", R.string.p_fx_dist_drive, 0f, 1f, 0.35f, ParamUnit.PERCENT, group = G_FX),
            ParamSpec("fxDistMix", R.string.p_fx_dist_mix, 0f, 1f, 0f, ParamUnit.PERCENT, group = G_FX),
            ParamSpec("fxChorusMix", R.string.p_fx_chorus, 0f, 1f, 0f, ParamUnit.PERCENT, group = G_FX),
            ParamSpec("fxOttMix", R.string.p_fx_ott, 0f, 1f, 0f, ParamUnit.PERCENT, group = G_FX),
            ParamSpec("fxDelayMix", R.string.p_fx_delay, 0f, 1f, 0f, ParamUnit.PERCENT, group = G_FX),
            ParamSpec("fxReverbMix", R.string.p_fx_reverb, 0f, 1f, 0f, ParamUnit.PERCENT, group = G_FX),
        )

        val TYPE = DeviceType(TYPE_ID, R.string.dev_synth, R.string.dev_synth_desc, true, PARAMS) { PolySynth() }
            .also { WavetableBank.prime() }
    }
}
