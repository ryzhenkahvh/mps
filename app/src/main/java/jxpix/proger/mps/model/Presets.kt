package jxpix.proger.mps.model

import jxpix.proger.mps.engine.effects.Tape
import jxpix.proger.mps.engine.effects.StereoWidth
import jxpix.proger.mps.engine.effects.Tremolo
import jxpix.proger.mps.engine.effects.Space3D
import jxpix.proger.mps.engine.effects.PitchCorrect
import jxpix.proger.mps.engine.effects.PitchShift
import jxpix.proger.mps.engine.effects.Gate
import jxpix.proger.mps.engine.effects.DeEsser
import jxpix.proger.mps.engine.effects.HalfTime
import jxpix.proger.mps.engine.effects.BeatRepeat
import jxpix.proger.mps.engine.effects.Ott
import jxpix.proger.mps.engine.effects.AutoWah
import jxpix.proger.mps.engine.effects.Flanger
import jxpix.proger.mps.engine.instruments.StringSynth
import jxpix.proger.mps.engine.instruments.FmSynth
import androidx.annotation.StringRes
import jxpix.proger.mps.R
import jxpix.proger.mps.engine.DeviceType
import jxpix.proger.mps.engine.effects.BitCrusher
import jxpix.proger.mps.engine.effects.Chorus
import jxpix.proger.mps.engine.effects.Compressor
import jxpix.proger.mps.engine.effects.Delay
import jxpix.proger.mps.engine.effects.Distortion
import jxpix.proger.mps.engine.effects.Eq3
import jxpix.proger.mps.engine.effects.ParametricEq
import jxpix.proger.mps.engine.effects.FilterFx
import jxpix.proger.mps.engine.effects.Limiter
import jxpix.proger.mps.engine.effects.Phaser
import jxpix.proger.mps.engine.effects.Pumper
import jxpix.proger.mps.engine.effects.Reverb
import jxpix.proger.mps.engine.Devices

/** A named set of parameter values for a device. Missing parameters fall back to their defaults. */
class Preset(
    val id: String,
    @param:StringRes val nameRes: Int,
    @param:StringRes val categoryRes: Int,
    val params: Map<String, Float>,
)

object Presets {

    private const val SINE = 0f
    private const val TRI = 1f
    private const val SAW = 2f
    private const val SQUARE = 3f
    private const val NOISE = 4f
    private const val WT = 5f

    private const val LP12 = 0f
    private const val LP24 = 1f
    private const val HP = 2f
    private const val BP = 3f

    private const val POLY = 0f
    private const val MONO = 1f
    private const val LEGATO = 2f

    private fun amp(a: Float, d: Float, s: Float, r: Float) =
        arrayOf("ampAttack" to a, "ampDecay" to d, "ampSustain" to s, "ampRelease" to r)

    private fun flt(a: Float, d: Float, s: Float, r: Float) =
        arrayOf("fltAttack" to a, "fltDecay" to d, "fltSustain" to s, "fltRelease" to r)

    private fun synth(id: String, name: Int, category: Int, vararg values: Pair<String, Float>): Preset {
        val map = HashMap(Devices.SYNTH.defaults())
        for ((k, v) in values) {
            require(Devices.SYNTH.spec(k) != null) { "Unknown synth parameter $k" }
            map[k] = v
        }
        return Preset(id, name, category, map)
    }

    private val BASS = R.string.cat_bass
    private val LEAD = R.string.cat_lead
    private val KEYS = R.string.cat_keys
    private val PAD = R.string.cat_pad
    private val FX = R.string.cat_fx
    private val SYNTHWAVE = R.string.cat_synthwave
    private val WAVETABLE = R.string.cat_wavetable
    private val SERUM = R.string.cat_serum

    val synth: List<Preset> = listOf(
        synth("init", R.string.pre_init, LEAD),

        // ------------------------------------------------------------------ bass
        synth(
            "deep_bass", R.string.pre_deep_bass, BASS,
            "osc1Wave" to SAW, "osc2Wave" to SQUARE, "osc2Oct" to -1f, "osc2Level" to 0.5f, "osc2Detune" to 4f,
            "subLevel" to 0.6f, "filterType" to LP24, "cutoff" to 220f, "resonance" to 0.2f,
            "envAmount" to 0.32f, "keyTrack" to 0.5f, "drive" to 0.25f,
            *amp(0.003f, 0.35f, 0.7f, 0.09f), *flt(0.002f, 0.2f, 0.15f, 0.1f),
            "mode" to MONO, "velSens" to 0.3f, "level" to 0.8f,
        ),
        synth(
            "sub_bass", R.string.pre_sub_bass, BASS,
            "osc1Wave" to SINE, "osc1Level" to 0.9f, "osc2Wave" to TRI, "osc2Oct" to 1f, "osc2Level" to 0.18f,
            "osc2Detune" to 0f, "filterType" to LP12, "cutoff" to 900f, "resonance" to 0f, "drive" to 0.3f,
            *amp(0.005f, 0.3f, 0.9f, 0.12f), "mode" to LEGATO, "glide" to 0.2f, "velSens" to 0.2f, "level" to 0.85f,
        ),
        synth(
            "reese", R.string.pre_reese, BASS,
            "osc1Wave" to SAW, "osc2Wave" to SAW, "osc2Level" to 0.8f, "osc2Detune" to 22f,
            "unison" to 3f, "uniDetune" to 0.35f, "uniSpread" to 0.5f, "subLevel" to 0.4f,
            "filterType" to LP24, "cutoff" to 700f, "resonance" to 0.25f, "keyTrack" to 0.4f, "drive" to 0.3f,
            *amp(0.01f, 0.3f, 0.9f, 0.15f), "lfoRate" to 0.3f, "lfoCutoff" to 0.25f,
            "mode" to LEGATO, "glide" to 0.25f, "velSens" to 0.2f, "level" to 0.7f,
        ),
        synth(
            "acid", R.string.pre_acid, BASS,
            "osc1Wave" to SAW, "filterType" to LP24, "cutoff" to 260f, "resonance" to 0.8f,
            "envAmount" to 0.42f, "keyTrack" to 0.3f, "drive" to 0.5f,
            *amp(0.002f, 0.3f, 0.6f, 0.06f), *flt(0.002f, 0.18f, 0.05f, 0.1f),
            "mode" to LEGATO, "glide" to 0.22f, "velSens" to 0.5f, "level" to 0.7f,
        ),
        synth(
            "wobble", R.string.pre_wobble, BASS,
            "osc1Wave" to SAW, "osc2Wave" to SQUARE, "osc2Level" to 0.6f, "osc2Detune" to 10f, "subLevel" to 0.5f,
            "filterType" to LP24, "cutoff" to 500f, "resonance" to 0.45f, "drive" to 0.4f,
            *amp(0.005f, 0.3f, 1f, 0.1f), "lfoWave" to 0f, "lfoRate" to 4f, "lfoCutoff" to 0.6f,
            "mode" to MONO, "velSens" to 0.2f, "level" to 0.7f,
        ),

        // ------------------------------------------------------------------ leads
        synth(
            "supersaw", R.string.pre_supersaw, LEAD,
            "osc1Wave" to SAW, "osc2Wave" to SAW, "osc2Oct" to 1f, "osc2Level" to 0.35f, "osc2Detune" to 12f,
            "unison" to 5f, "uniDetune" to 0.45f, "uniSpread" to 0.9f,
            "filterType" to LP12, "cutoff" to 7500f, "resonance" to 0.1f, "envAmount" to 0.1f,
            *amp(0.005f, 0.4f, 0.75f, 0.3f), "velSens" to 0.5f, "level" to 0.7f,
        ),
        synth(
            "mono_lead", R.string.pre_mono_lead, LEAD,
            "osc1Wave" to SAW, "osc2Wave" to SQUARE, "osc2Level" to 0.5f, "osc2Detune" to 9f,
            "filterType" to LP24, "cutoff" to 1800f, "resonance" to 0.3f, "envAmount" to 0.2f, "keyTrack" to 0.5f,
            *amp(0.004f, 0.3f, 0.8f, 0.15f), *flt(0.004f, 0.35f, 0.4f, 0.2f),
            "lfoRate" to 5.5f, "lfoPitch" to 0.14f, "mode" to LEGATO, "glide" to 0.18f, "level" to 0.65f,
        ),
        synth(
            "chip", R.string.pre_chip, LEAD,
            "osc1Wave" to SQUARE, "pulseWidth" to 0.25f, "filterType" to LP12, "cutoff" to 16000f, "resonance" to 0f,
            "keyTrack" to 0f, *amp(0.001f, 0.1f, 1f, 0.04f), "lfoRate" to 6f, "lfoPitch" to 0.12f,
            "velSens" to 0.3f, "level" to 0.5f,
        ),
        synth(
            "brass", R.string.pre_brass, LEAD,
            "osc1Wave" to SAW, "osc2Wave" to SAW, "osc2Level" to 0.7f, "osc2Detune" to 12f,
            "unison" to 3f, "uniDetune" to 0.2f, "uniSpread" to 0.5f,
            "filterType" to LP12, "cutoff" to 500f, "resonance" to 0.15f, "envAmount" to 0.34f, "keyTrack" to 0.4f,
            *amp(0.03f, 0.3f, 0.85f, 0.15f), *flt(0.05f, 0.35f, 0.6f, 0.2f), "level" to 0.65f,
        ),

        // ------------------------------------------------------------------ keys
        synth(
            "pluck", R.string.pre_pluck, KEYS,
            "osc1Wave" to SAW, "osc2Wave" to SQUARE, "osc2Level" to 0.4f, "osc2Detune" to 7f,
            "unison" to 3f, "uniDetune" to 0.2f, "uniSpread" to 0.8f,
            "filterType" to LP12, "cutoff" to 500f, "resonance" to 0.2f, "envAmount" to 0.4f, "keyTrack" to 0.5f,
            *amp(0.002f, 0.4f, 0f, 0.35f), *flt(0.001f, 0.2f, 0f, 0.25f), "velSens" to 0.7f, "level" to 0.7f,
        ),
        synth(
            "e_piano", R.string.pre_e_piano, KEYS,
            "osc1Wave" to SINE, "osc1Level" to 0.9f, "osc2Wave" to TRI, "osc2Oct" to 1f, "osc2Level" to 0.32f,
            "osc2Detune" to 3f, "filterType" to LP12, "cutoff" to 2200f, "resonance" to 0f, "envAmount" to 0.2f,
            "keyTrack" to 0.6f, *amp(0.002f, 1.4f, 0.12f, 0.4f), *flt(0.001f, 0.5f, 0.1f, 0.4f),
            "lfoRate" to 4.5f, "lfoAmp" to 0.18f, "velSens" to 0.85f, "level" to 0.85f,
        ),
        synth(
            "organ", R.string.pre_organ, KEYS,
            "osc1Wave" to SINE, "osc1Level" to 0.8f, "osc2Wave" to SINE, "osc2Oct" to 1f, "osc2Level" to 0.5f,
            "osc2Detune" to 0f, "subLevel" to 0.5f, "filterType" to LP12, "cutoff" to 6000f, "resonance" to 0f,
            *amp(0.004f, 0.1f, 1f, 0.06f), "lfoRate" to 6.5f, "lfoPitch" to 0.08f, "velSens" to 0.1f, "level" to 0.65f,
        ),
        synth(
            "bell", R.string.pre_bell, KEYS,
            "osc1Wave" to SINE, "osc1Level" to 0.8f, "osc2Wave" to SINE, "osc2Oct" to 1f, "osc2Semi" to 7f,
            "osc2Level" to 0.35f, "osc2Detune" to 5f, "filterType" to LP12, "cutoff" to 9000f, "resonance" to 0f,
            *amp(0.001f, 1.8f, 0f, 1.6f), "velSens" to 0.8f, "level" to 0.8f,
        ),

        // ------------------------------------------------------------------ pads
        synth(
            "soft_pad", R.string.pre_soft_pad, PAD,
            "osc1Wave" to SAW, "osc2Wave" to TRI, "osc2Level" to 0.6f, "osc2Detune" to 10f,
            "unison" to 3f, "uniDetune" to 0.3f, "uniSpread" to 0.9f,
            "filterType" to LP12, "cutoff" to 1100f, "resonance" to 0.1f, "envAmount" to 0.12f, "keyTrack" to 0.4f,
            *amp(0.5f, 1f, 0.8f, 1.2f), *flt(0.8f, 1.5f, 0.6f, 1.2f),
            "lfoRate" to 0.25f, "lfoCutoff" to 0.12f, "velSens" to 0.3f, "level" to 0.6f,
        ),
        synth(
            "strings", R.string.pre_strings, PAD,
            "osc1Wave" to SAW, "osc2Wave" to SAW, "osc2Oct" to 1f, "osc2Level" to 0.3f, "osc2Detune" to 9f,
            "unison" to 5f, "uniDetune" to 0.32f, "uniSpread" to 1f,
            "filterType" to LP12, "cutoff" to 3200f, "resonance" to 0.05f, "keyTrack" to 0.3f,
            *amp(0.22f, 0.5f, 0.85f, 0.6f), "lfoRate" to 5.2f, "lfoPitch" to 0.06f, "velSens" to 0.4f, "level" to 0.55f,
        ),
        synth(
            "warm_chords", R.string.pre_warm_chords, PAD,
            "osc1Wave" to SAW, "osc2Wave" to SQUARE, "osc2Level" to 0.35f, "osc2Detune" to 8f, "pulseWidth" to 0.4f,
            "unison" to 3f, "uniDetune" to 0.25f, "uniSpread" to 0.8f,
            "filterType" to LP24, "cutoff" to 900f, "resonance" to 0.12f, "envAmount" to 0.22f, "keyTrack" to 0.4f,
            *amp(0.01f, 0.6f, 0.7f, 0.4f), *flt(0.01f, 0.5f, 0.35f, 0.4f), "velSens" to 0.4f, "level" to 0.6f,
        ),

        // ------------------------------------------------------------------ synthwave bank
        synth(
            "neon_bass", R.string.pre_neon_bass, SYNTHWAVE,
            "osc1Wave" to SAW, "osc2Wave" to SQUARE, "osc2Oct" to -1f, "osc2Level" to 0.32f, "osc2Detune" to -5f,
            "subLevel" to 0.45f, "filterType" to LP24, "cutoff" to 260f, "resonance" to 0.18f,
            "envAmount" to 0.34f, "keyTrack" to 0.42f, "drive" to 0.16f,
            *amp(0.003f, 0.28f, 0.72f, 0.1f), *flt(0.002f, 0.24f, 0.18f, 0.08f),
            "mode" to MONO, "glide" to 0.06f, "velSens" to 0.18f, "level" to 0.66f,
        ),
        synth(
            "midnight_pulse", R.string.pre_midnight_pulse, SYNTHWAVE,
            "osc1Wave" to SQUARE, "pulseWidth" to 0.34f, "osc2Wave" to SAW, "osc2Oct" to -1f,
            "osc2Level" to 0.28f, "osc2Detune" to 4f, "subLevel" to 0.3f,
            "filterType" to LP24, "cutoff" to 360f, "resonance" to 0.22f, "envAmount" to 0.4f,
            "drive" to 0.12f, *amp(0.004f, 0.24f, 0.64f, 0.09f), *flt(0.003f, 0.2f, 0.12f, 0.08f),
            "mode" to LEGATO, "glide" to 0.1f, "velSens" to 0.16f, "level" to 0.62f,
        ),
        synth(
            "arcade_lead", R.string.pre_arcade_lead, SYNTHWAVE,
            "osc1Wave" to SAW, "osc2Wave" to SQUARE, "pulseWidth" to 0.42f, "osc2Level" to 0.38f, "osc2Detune" to -7f,
            "unison" to 3f, "uniDetune" to 0.25f, "uniSpread" to 0.65f,
            "filterType" to LP12, "cutoff" to 3200f, "resonance" to 0.18f, "envAmount" to 0.24f,
            *amp(0.006f, 0.22f, 0.82f, 0.24f), *flt(0.006f, 0.24f, 0.55f, 0.2f),
            "lfoRate" to 5.2f, "lfoPitch" to 0.09f, "lfoCutoff" to 0.07f,
            "mode" to LEGATO, "glide" to 0.06f, "velSens" to 0.3f, "level" to 0.58f,
        ),
        synth(
            "afterglow_lead", R.string.pre_afterglow_lead, SYNTHWAVE,
            "osc1Wave" to SAW, "osc2Wave" to SAW, "osc2Level" to 0.34f, "osc2Detune" to 11f,
            "unison" to 5f, "uniDetune" to 0.34f, "uniSpread" to 0.82f,
            "filterType" to LP12, "cutoff" to 5100f, "resonance" to 0.1f, "envAmount" to 0.12f,
            *amp(0.018f, 0.38f, 0.74f, 0.34f), "lfoWave" to 1f, "lfoRate" to 0.28f,
            "lfoPitch" to 0.025f, "lfoCutoff" to 0.1f, "velSens" to 0.3f, "level" to 0.5f,
        ),
        synth(
            "sunset_brass", R.string.pre_sunset_brass, SYNTHWAVE,
            "osc1Wave" to SAW, "osc2Wave" to SQUARE, "osc2Level" to 0.5f, "osc2Detune" to -6f,
            "unison" to 3f, "uniDetune" to 0.18f, "uniSpread" to 0.56f,
            "filterType" to LP12, "cutoff" to 1450f, "resonance" to 0.18f, "envAmount" to 0.48f,
            "keyTrack" to 0.25f, "drive" to 0.1f,
            *amp(0.035f, 0.32f, 0.72f, 0.25f), *flt(0.025f, 0.3f, 0.42f, 0.22f),
            "velSens" to 0.3f, "level" to 0.58f,
        ),
        synth(
            "night_drive_pad", R.string.pre_night_drive_pad, SYNTHWAVE,
            "osc1Wave" to SAW, "osc2Wave" to TRI, "osc2Level" to 0.55f, "osc2Detune" to 8f,
            "subLevel" to 0.15f, "unison" to 5f, "uniDetune" to 0.3f, "uniSpread" to 1f,
            "filterType" to LP12, "cutoff" to 1650f, "resonance" to 0.08f, "envAmount" to 0.12f,
            "keyTrack" to 0.35f, "drive" to 0.05f,
            *amp(0.65f, 1.1f, 0.8f, 1.6f), *flt(0.7f, 1.3f, 0.6f, 1.4f),
            "lfoRate" to 0.18f, "lfoPitch" to 0.03f, "lfoCutoff" to 0.14f,
            "velSens" to 0.2f, "level" to 0.48f,
        ),
        synth(
            "vhs_pluck", R.string.pre_vhs_pluck, SYNTHWAVE,
            "osc1Wave" to SAW, "osc2Wave" to SQUARE, "osc2Level" to 0.32f, "osc2Detune" to 5f,
            "unison" to 3f, "uniDetune" to 0.18f, "uniSpread" to 0.55f,
            "filterType" to LP12, "cutoff" to 2500f, "resonance" to 0.12f, "envAmount" to 0.4f,
            *amp(0.002f, 0.45f, 0.08f, 0.28f), *flt(0.002f, 0.35f, 0.05f, 0.25f),
            "lfoRate" to 0.5f, "lfoCutoff" to 0.06f, "velSens" to 0.55f, "level" to 0.55f,
        ),

        // ------------------------------------------------------------ wavetable sounds
        synth(
            "wt_harmonic_sweep", R.string.pre_wt_harmonic, WAVETABLE,
            "osc1Wave" to WT, "osc1Table" to 0f, "osc1Position" to 0.38f,
            "osc2Wave" to WT, "osc2Table" to 1f, "osc2Position" to 0.64f, "osc2Oct" to 1f,
            "osc2Level" to 0.28f, "osc2Detune" to 5f, "unison" to 3f, "uniDetune" to 0.22f, "uniSpread" to 0.72f,
            "filterType" to LP12, "cutoff" to 7200f, "resonance" to 0.12f, "envAmount" to 0.08f,
            *amp(0.025f, 0.4f, 0.78f, 0.45f), "lfoRate" to 0.22f, "lfoCutoff" to 0.08f, "level" to 0.58f,
        ),
        synth(
            "wt_vowel_cloud", R.string.pre_wt_vowel, WAVETABLE,
            "osc1Wave" to WT, "osc1Table" to 2f, "osc1Position" to 0.72f,
            "osc2Wave" to WT, "osc2Table" to 1f, "osc2Position" to 0.4f, "osc2Oct" to 1f, "osc2Level" to 0.38f,
            "unison" to 5f, "uniDetune" to 0.28f, "uniSpread" to 0.95f,
            "filterType" to LP12, "cutoff" to 2600f, "resonance" to 0.1f,
            *amp(0.55f, 1.1f, 0.82f, 1.5f), *flt(0.4f, 1f, 0.7f, 1.4f),
            "lfoRate" to 0.18f, "lfoCutoff" to 0.13f, "lfoPitch" to 0.02f, "level" to 0.48f,
        ),
        synth(
            "wt_digital_bass", R.string.pre_wt_digital_bass, WAVETABLE,
            "osc1Wave" to WT, "osc1Table" to 3f, "osc1Position" to 0.61f,
            "osc2Wave" to WT, "osc2Table" to 0f, "osc2Position" to 0.85f, "osc2Oct" to -1f,
            "osc2Level" to 0.25f, "subLevel" to 0.32f,
            "filterType" to LP24, "cutoff" to 420f, "resonance" to 0.24f, "envAmount" to 0.35f, "drive" to 0.18f,
            *amp(0.003f, 0.28f, 0.78f, 0.1f), *flt(0.002f, 0.22f, 0.16f, 0.08f),
            "mode" to MONO, "glide" to 0.08f, "velSens" to 0.22f, "level" to 0.62f,
        ),
        synth(
            "wt_metal_pluck", R.string.pre_wt_metal_pluck, WAVETABLE,
            "osc1Wave" to WT, "osc1Table" to 3f, "osc1Position" to 0.88f,
            "osc2Wave" to WT, "osc2Table" to 1f, "osc2Position" to 0.3f, "osc2Oct" to 1f, "osc2Level" to 0.22f,
            "unison" to 3f, "uniDetune" to 0.16f, "uniSpread" to 0.58f,
            "filterType" to LP12, "cutoff" to 6200f, "resonance" to 0.08f,
            *amp(0.002f, 0.36f, 0.06f, 0.32f), *flt(0.002f, 0.28f, 0.05f, 0.25f),
            "velSens" to 0.62f, "level" to 0.56f,
        ),
        synth(
            "wt_formant_lead", R.string.pre_wt_formant_lead, WAVETABLE,
            "osc1Wave" to WT, "osc1Table" to 1f, "osc1Position" to 0.57f,
            "osc2Wave" to WT, "osc2Table" to 2f, "osc2Position" to 0.68f, "osc2Level" to 0.36f, "osc2Detune" to 4f,
            "unison" to 3f, "uniDetune" to 0.22f, "uniSpread" to 0.62f,
            "filterType" to LP12, "cutoff" to 4300f, "resonance" to 0.14f, "envAmount" to 0.16f,
            *amp(0.012f, 0.34f, 0.72f, 0.3f), *flt(0.01f, 0.28f, 0.45f, 0.24f),
            "lfoRate" to 4.2f, "lfoCutoff" to 0.08f, "lfoPitch" to 0.04f, "level" to 0.54f,
        ),

        // ------------------------------------------------------------------ effects
        synth(
            "riser", R.string.pre_riser, FX,
            "osc1Wave" to NOISE, "osc1Level" to 0.7f, "filterType" to BP, "cutoff" to 300f, "resonance" to 0.5f,
            "envAmount" to 0.6f, "keyTrack" to 0f, *amp(1.5f, 0.5f, 1f, 0.3f), *flt(3.5f, 0.5f, 1f, 0.3f),
            "velSens" to 0.1f, "level" to 0.6f,
        ),
        synth(
            "air", R.string.pre_air, FX,
            "osc1Wave" to TRI, "osc2Wave" to NOISE, "osc2Level" to 0.25f, "unison" to 3f, "uniDetune" to 0.4f,
            "uniSpread" to 1f, "filterType" to HP, "cutoff" to 700f, "resonance" to 0.2f,
            *amp(0.8f, 1f, 0.8f, 1.8f), "lfoRate" to 0.4f, "lfoCutoff" to 0.2f, "level" to 0.55f,
        ),

        // ------------------------------------------------------------ Serum wavetable suite
        synth(
            "serum_growl", R.string.pre_serum_growl, SERUM,
            "osc1Wave" to WT, "osc1Table" to 5f, "osc1Position" to 0.3f, "osc1Warp" to 5f, "osc1WarpAmt" to 0.45f,
            "osc2Wave" to WT, "osc2Table" to 4f, "osc2Position" to 0.5f, "osc2Oct" to -1f, "osc2Level" to 0.35f,
            "subLevel" to 0.45f, "unison" to 3f, "uniDetune" to 0.24f, "uniSpread" to 0.55f, "uniRand" to 0.2f,
            "filterType" to 6f, "cutoff" to 580f, "resonance" to 0.55f, "envAmount" to 0.28f,
            *amp(0.004f, 0.4f, 0.82f, 0.14f), *flt(0.01f, 0.35f, 0.25f, 0.15f),
            "lfoWave" to 0f, "lfoRate" to 3.2f,
            "mod1Src" to 1f, "mod1Dst" to 1f, "mod1Amt" to 0.45f,
            "mod2Src" to 1f, "mod2Dst" to 6f, "mod2Amt" to 0.35f,
            "fxDistMode" to 0f, "fxDistDrive" to 0.4f, "fxDistMix" to 0.45f, "fxOttMix" to 0.55f,
            "mode" to MONO, "glide" to 0.12f, "level" to 0.65f,
        ),
        synth(
            "serum_future_saw", R.string.pre_serum_future_saw, SERUM,
            "osc1Wave" to WT, "osc1Table" to 6f, "osc1Position" to 0.68f, "osc1Warp" to 1f, "osc1WarpAmt" to 0.22f,
            "osc2Wave" to SAW, "osc2Oct" to 1f, "osc2Level" to 0.35f, "osc2Detune" to 9f,
            "unison" to 5f, "uniDetune" to 0.42f, "uniSpread" to 0.92f, "uniRand" to 0.65f,
            "filterType" to LP12, "cutoff" to 4800f, "resonance" to 0.16f, "envAmount" to 0.26f,
            *amp(0.008f, 0.45f, 0.78f, 0.36f), *flt(0.006f, 0.35f, 0.45f, 0.3f),
            "fxDimMix" to 0.35f, "fxOttMix" to 0.4f, "fxReverbMix" to 0.25f, "level" to 0.58f,
        ),
        synth(
            "serum_neuro_reese", R.string.pre_serum_neuro_reese, SERUM,
            "osc1Wave" to WT, "osc1Table" to 8f, "osc1Position" to 0.45f, "osc1Warp" to 4f, "osc1WarpAmt" to 0.35f,
            "osc2Wave" to WT, "osc2Table" to 0f, "osc2Position" to 0.72f, "osc2Detune" to 16f, "osc2Level" to 0.55f,
            "subLevel" to 0.5f, "unison" to 3f, "uniDetune" to 0.32f, "uniSpread" to 0.6f, "uniRand" to 0.15f,
            "filterType" to 4f, "cutoff" to 950f, "resonance" to 0.45f,
            *amp(0.008f, 0.35f, 0.88f, 0.16f),
            "lfoRate" to 0.45f, "lfo2Wave" to 1f, "lfo2Rate" to 1.6f,
            "mod1Src" to 1f, "mod1Dst" to 1f, "mod1Amt" to 0.38f,
            "mod2Src" to 2f, "mod2Dst" to 6f, "mod2Amt" to 0.42f,
            "fxDistMode" to 0f, "fxDistDrive" to 0.55f, "fxDistMix" to 0.5f, "fxChorusMix" to 0.25f, "fxOttMix" to 0.45f,
            "mode" to LEGATO, "glide" to 0.18f, "level" to 0.62f,
        ),
        synth(
            "serum_glass_pluck", R.string.pre_serum_glass_pluck, SERUM,
            "osc1Wave" to WT, "osc1Table" to 7f, "osc1Position" to 0.35f, "osc1Warp" to 6f, "osc1WarpAmt" to 0.25f,
            "osc2Wave" to WT, "osc2Table" to 0f, "osc2Position" to 0.2f, "osc2Oct" to 1f, "osc2Level" to 0.28f,
            "unison" to 3f, "uniDetune" to 0.18f, "uniSpread" to 0.75f, "uniRand" to 0f,
            "filterType" to LP12, "cutoff" to 3600f, "resonance" to 0.18f, "envAmount" to 0.36f,
            *amp(0.002f, 0.42f, 0.05f, 0.32f), *flt(0.002f, 0.26f, 0.04f, 0.25f),
            "env3Attack" to 0.002f, "env3Decay" to 0.22f, "env3Sustain" to 0f,
            "mod1Src" to 5f, "mod1Dst" to 1f, "mod1Amt" to 0.48f,
            "fxDelayMix" to 0.25f, "fxReverbMix" to 0.28f, "velSens" to 0.65f, "level" to 0.56f,
        ),
        synth(
            "serum_hyper_lead", R.string.pre_serum_hyper_lead, SERUM,
            "osc1Wave" to WT, "osc1Table" to 3f, "osc1Position" to 0.52f, "osc1Warp" to 3f, "osc1WarpAmt" to 0.32f,
            "osc2Wave" to WT, "osc2Table" to 4f, "osc2Position" to 0.6f, "osc2Semi" to 7f, "osc2Level" to 0.26f,
            "unison" to 5f, "uniDetune" to 0.36f, "uniSpread" to 0.85f, "uniRand" to 0.3f,
            "filterType" to LP12, "cutoff" to 6800f, "resonance" to 0.15f,
            *amp(0.004f, 0.3f, 0.85f, 0.22f),
            "lfoRate" to 5.5f, "lfoPitch" to 0.06f,
            "mod1Src" to 5f, "mod1Dst" to 2f, "mod1Amt" to 0.35f,
            "fxDimMix" to 0.4f, "fxOttMix" to 0.45f, "fxDelayMix" to 0.2f,
            "mode" to LEGATO, "glide" to 0.09f, "level" to 0.56f,
        ),
        synth(
            "serum_choir_pad", R.string.pre_serum_choir_pad, SERUM,
            "osc1Wave" to WT, "osc1Table" to 9f, "osc1Position" to 0.25f,
            "osc2Wave" to WT, "osc2Table" to 2f, "osc2Position" to 0.6f, "osc2Oct" to 1f, "osc2Level" to 0.32f,
            "unison" to 5f, "uniDetune" to 0.32f, "uniSpread" to 0.95f, "uniRand" to 0.85f,
            "filterType" to LP12, "cutoff" to 3400f, "resonance" to 0.12f,
            *amp(0.45f, 1.0f, 0.84f, 1.1f),
            "lfoRate" to 0.22f,
            "mod1Src" to 1f, "mod1Dst" to 1f, "mod1Amt" to 0.45f,
            "fxChorusMix" to 0.35f, "fxReverbMix" to 0.45f, "level" to 0.5f,
        ),
    )

    private val synthById = synth.associateBy { it.id }

    fun synth(id: String): Preset = synthById[id] ?: synth[0]

    // ------------------------------------------------------------------------------ other devices

    /** A preset of any device: the given knobs, everything else at its default. */
    private fun of(type: DeviceType, id: String, name: Int, vararg values: Pair<String, Float>): Preset {
        val map = HashMap(type.defaults())
        for ((k, v) in values) {
            val spec = requireNotNull(type.spec(k)) { "Unknown parameter $k of ${type.id}" }
            require(v >= spec.min && v <= spec.max) { "$id: $k = $v is out of range" }
            map[k] = v
        }
        return Preset(id, name, 0, map)
    }

    /** Starting points for the effects, by device type id. */
    private val others: Map<String, List<Preset>> = listOf(
        Eq3.TYPE.let { t ->
            t.id to listOf(
                of(t, "eq_bass", R.string.fxp_bass_boost, "lowGain" to 6f, "lowFreq" to 100f),
                of(t, "eq_bright", R.string.fxp_brighter, "highGain" to 5f, "highFreq" to 8000f),
                of(t, "eq_clean", R.string.fxp_less_mud, "lowGain" to -6f, "lowFreq" to 180f, "midGain" to -3f, "midFreq" to 350f, "midQ" to 1.2f),
                of(t, "eq_smile", R.string.fxp_smile, "lowGain" to 5f, "lowFreq" to 90f, "midGain" to -4f, "midFreq" to 900f, "midQ" to 0.7f, "highGain" to 5f, "highFreq" to 9000f),
                of(t, "eq_phone", R.string.fxp_telephone, "lowGain" to -18f, "lowFreq" to 400f, "midGain" to 8f, "midFreq" to 1800f, "midQ" to 1.2f, "highGain" to -18f, "highFreq" to 3000f),
            )
        },
        ParametricEq.TYPE.let { t ->
            t.id to listOf(
                of(t, "peq_cut", R.string.fxp_eq_low_cut, "b1Type" to ParametricEq.HIGH_PASS.toFloat(), "b1Freq" to 32f, "b1Q" to 0.707f),
                of(t, "peq_vocal", R.string.fxp_eq_vocal,
                    "b1Type" to ParametricEq.LOW_SHELF.toFloat(), "b1Freq" to 120f, "b1Gain" to -1.5f, "b1Q" to 0.707f,
                    "b2Type" to ParametricEq.BELL.toFloat(), "b2Freq" to 320f, "b2Gain" to -2.5f, "b2Q" to 1.4f,
                    "b3Type" to ParametricEq.BELL.toFloat(), "b3Freq" to 3200f, "b3Gain" to 2.5f, "b3Q" to 1.1f,
                    "b4Type" to ParametricEq.HIGH_SHELF.toFloat(), "b4Freq" to 10000f, "b4Gain" to 1.5f, "b4Q" to 0.707f,
                ),
                of(t, "peq_air", R.string.fxp_eq_air,
                    "b5Type" to ParametricEq.BELL.toFloat(), "b5Freq" to 4200f, "b5Gain" to 1.5f, "b5Q" to 0.9f,
                    "b8Type" to ParametricEq.HIGH_SHELF.toFloat(), "b8Freq" to 9500f, "b8Gain" to 3f, "b8Q" to 0.707f,
                ),
                of(t, "peq_dynamic_vocal", R.string.fxp_eq_dynamic_vocal,
                    "b1Type" to ParametricEq.HIGH_PASS.toFloat(), "b1Freq" to 75f, "b1Q" to 0.707f,
                    "b3Type" to ParametricEq.BELL.toFloat(), "b3Freq" to 3200f, "b3Gain" to 0f, "b3Q" to 1.6f,
                    "b3DynamicMode" to ParametricEq.DYNAMIC_DOWNWARD.toFloat(), "b3Threshold" to -22f, "b3Range" to 5f,
                    "dynamicAttack" to 8f, "dynamicRelease" to 140f,
                ),
            )
        },
        Compressor.TYPE.let { t ->
            t.id to listOf(
                of(t, "comp_gentle", R.string.fxp_gentle, "threshold" to -16f, "ratio" to 2f, "attack" to 20f, "release" to 150f, "makeup" to 2f),
                of(t, "comp_punch", R.string.fxp_punchy_drums, "threshold" to -20f, "ratio" to 4f, "attack" to 25f, "release" to 90f, "makeup" to 4f),
                of(t, "comp_vocal", R.string.fxp_vocal, "threshold" to -22f, "ratio" to 3f, "attack" to 8f, "release" to 140f, "makeup" to 5f),
                of(t, "comp_glue", R.string.fxp_glue, "threshold" to -14f, "ratio" to 2.5f, "attack" to 30f, "release" to 250f, "makeup" to 2f),
                of(t, "comp_parallel", R.string.fxp_parallel, "threshold" to -35f, "ratio" to 10f, "attack" to 3f, "release" to 100f, "makeup" to 10f, "mix" to 0.35f),
            )
        },
        Reverb.TYPE.let { t ->
            t.id to listOf(
                of(t, "rev_room", R.string.fxp_room, "size" to 0.3f, "damp" to 0.5f, "preDelay" to 5f, "mix" to 0.18f),
                of(t, "rev_hall", R.string.fxp_hall, "size" to 0.75f, "damp" to 0.35f, "preDelay" to 25f, "mix" to 0.3f),
                of(t, "rev_plate", R.string.fxp_plate, "size" to 0.55f, "damp" to 0.15f, "preDelay" to 0f, "lowCut" to 250f, "mix" to 0.25f),
                of(t, "rev_space", R.string.fxp_space, "size" to 0.97f, "damp" to 0.2f, "preDelay" to 40f, "mix" to 0.45f),
            )
        },
        Delay.TYPE.let { t ->
            t.id to listOf(
                of(t, "del_slap", R.string.fxp_slapback, "sync" to 0f, "time" to 110f, "feedback" to 0.12f, "mix" to 0.25f, "pingPong" to 0f, "damp" to 0.3f),
                of(t, "del_eighth", R.string.fxp_eighth_echo, "sync" to 5f, "feedback" to 0.4f, "mix" to 0.25f, "pingPong" to 0f),
                of(t, "del_dotted", R.string.fxp_dotted_eighth, "sync" to 6f, "feedback" to 0.45f, "mix" to 0.3f, "pingPong" to 1f),
                of(t, "del_ping", R.string.fxp_ping_pong, "sync" to 8f, "feedback" to 0.5f, "mix" to 0.3f, "pingPong" to 1f, "damp" to 0.5f),
                of(t, "del_dub", R.string.fxp_dub, "sync" to 9f, "feedback" to 0.7f, "mix" to 0.35f, "pingPong" to 0f, "damp" to 0.75f),
            )
        },
        FilterFx.TYPE.let { t ->
            t.id to listOf(
                of(t, "flt_dark", R.string.fxp_dark, "type" to 0f, "cutoff" to 900f, "resonance" to 0.2f),
                of(t, "flt_thin", R.string.fxp_thin, "type" to 1f, "cutoff" to 300f, "resonance" to 0.1f),
                of(t, "flt_radio", R.string.fxp_radio, "type" to 2f, "cutoff" to 1500f, "resonance" to 0.4f),
                of(t, "flt_wah", R.string.fxp_auto_wah, "type" to 2f, "cutoff" to 1200f, "resonance" to 0.7f, "lfoRate" to 2f, "lfoDepth" to 0.6f),
                of(t, "flt_sweep", R.string.fxp_slow_sweep, "type" to 0f, "cutoff" to 1500f, "resonance" to 0.5f, "lfoRate" to 0.15f, "lfoDepth" to 0.7f),
            )
        },
        Distortion.TYPE.let { t ->
            t.id to listOf(
                of(t, "dst_warm", R.string.fxp_warm, "type" to 3f, "drive" to 0.25f, "tone" to 0.6f, "level" to -1f),
                of(t, "dst_crunch", R.string.fxp_crunch, "type" to 0f, "drive" to 0.55f, "tone" to 0.7f, "level" to -4f),
                of(t, "dst_fuzz", R.string.fxp_fuzz, "type" to 1f, "drive" to 0.85f, "tone" to 0.55f, "level" to -8f),
                of(t, "dst_fold", R.string.fxp_metallic, "type" to 2f, "drive" to 0.6f, "tone" to 0.8f, "level" to -6f),
            )
        },
        Chorus.TYPE.let { t ->
            t.id to listOf(
                of(t, "cho_subtle", R.string.fxp_subtle, "rate" to 0.5f, "depth" to 0.3f, "delay" to 10f, "feedback" to 0f, "mix" to 0.3f),
                of(t, "cho_wide", R.string.fxp_wide, "rate" to 0.8f, "depth" to 0.7f, "delay" to 15f, "feedback" to 0.1f, "mix" to 0.5f),
                of(t, "cho_vibrato", R.string.fxp_vibrato, "rate" to 5f, "depth" to 0.4f, "delay" to 5f, "feedback" to 0f, "mix" to 1f),
            )
        },
        Phaser.TYPE.let { t ->
            t.id to listOf(
                of(t, "pha_slow", R.string.fxp_slow_sweep, "rate" to 0.15f, "depth" to 0.8f, "feedback" to 0.5f, "center" to 700f, "mix" to 0.5f),
                of(t, "pha_jet", R.string.fxp_jet, "rate" to 0.3f, "depth" to 1f, "feedback" to 0.85f, "center" to 1200f, "mix" to 0.5f),
                of(t, "pha_fast", R.string.fxp_fast_swirl, "rate" to 3f, "depth" to 0.6f, "feedback" to 0.4f, "center" to 1000f, "mix" to 0.5f),
            )
        },
        BitCrusher.TYPE.let { t ->
            t.id to listOf(
                of(t, "cru_lofi", R.string.fxp_lofi, "bits" to 10f, "rate" to 3f, "mix" to 0.7f),
                of(t, "cru_8bit", R.string.fxp_8bit, "bits" to 6f, "rate" to 8f, "mix" to 1f),
                of(t, "cru_radio", R.string.fxp_broken_radio, "bits" to 4f, "rate" to 20f, "mix" to 1f),
            )
        },
        Pumper.TYPE.let { t ->
            t.id to listOf(
                of(t, "pmp_soft", R.string.fxp_soft_pump, "rate" to 1f, "depth" to 0.4f, "recover" to 0.7f),
                of(t, "pmp_hard", R.string.fxp_hard_pump, "rate" to 1f, "depth" to 0.9f, "recover" to 0.5f),
                of(t, "pmp_gate", R.string.fxp_gate_eighths, "rate" to 2f, "depth" to 1f, "recover" to 0.3f),
            )
        },
        FmSynth.TYPE.let { t ->
            t.id to listOf(
                of(t, "fm_epiano", R.string.fmp_epiano, "ratio" to 1f, "amount" to 0.5f, "brightDecay" to 0.6f, "brightHold" to 0.15f, "decay" to 1.5f, "sustain" to 0.3f, "release" to 0.4f),
                of(t, "fm_bell", R.string.fmp_bell, "ratio" to 3.5f, "amount" to 0.6f, "brightDecay" to 2.5f, "brightHold" to 0.1f, "attack" to 0.001f, "decay" to 4f, "sustain" to 0f, "release" to 3f, "detune" to 10f),
                of(t, "fm_glass", R.string.fmp_glass, "ratio" to 7f, "amount" to 0.35f, "brightDecay" to 0.3f, "brightHold" to 0.1f, "decay" to 2f, "sustain" to 0.2f, "release" to 1f, "detune" to 12f),
                of(t, "fm_marimba", R.string.fmp_marimba, "ratio" to 4f, "amount" to 0.45f, "brightDecay" to 0.05f, "brightHold" to 0f, "attack" to 0.001f, "decay" to 0.5f, "sustain" to 0f, "release" to 0.4f, "detune" to 3f),
                of(t, "fm_organ", R.string.fmp_organ, "ratio" to 2f, "amount" to 0.3f, "brightDecay" to 5f, "brightHold" to 1f, "feedback" to 0.2f, "attack" to 0.005f, "decay" to 0.1f, "sustain" to 1f, "release" to 0.08f, "detune" to 5f),
                of(t, "fm_brass", R.string.fmp_brass, "ratio" to 1f, "amount" to 0.65f, "brightDecay" to 5f, "brightHold" to 0.9f, "feedback" to 0.5f, "attack" to 0.06f, "decay" to 0.3f, "sustain" to 0.8f, "release" to 0.15f, "detune" to 8f),
                of(t, "fm_bass", R.string.fmp_bass, "ratio" to 1f, "amount" to 0.7f, "brightDecay" to 0.15f, "brightHold" to 0.2f, "feedback" to 0.3f, "decay" to 0.4f, "sustain" to 0.6f, "release" to 0.1f, "octave" to -1f, "detune" to 0f),
            )
        },
        StringSynth.TYPE.let { t ->
            t.id to listOf(
                of(t, "st_guitar", R.string.stp_guitar, "bright" to 0.6f, "sustain" to 3f, "pick" to 0.55f, "release" to 0.25f, "stereo" to 0.3f),
                of(t, "st_nylon", R.string.stp_nylon, "bright" to 0.4f, "sustain" to 2f, "pick" to 0.25f, "release" to 0.2f, "stereo" to 0.3f),
                of(t, "st_harp", R.string.stp_harp, "bright" to 0.75f, "sustain" to 6f, "pick" to 0.35f, "release" to 2.5f, "stereo" to 0.6f),
                of(t, "st_koto", R.string.stp_koto, "bright" to 0.85f, "sustain" to 1.6f, "pick" to 0.9f, "release" to 0.3f, "stereo" to 0.4f),
                of(t, "st_harpsi", R.string.stp_harpsi, "bright" to 1f, "sustain" to 2.5f, "pick" to 1f, "release" to 0.15f, "stereo" to 0.5f),
                of(t, "st_muted", R.string.stp_muted, "bright" to 0.3f, "sustain" to 0.35f, "pick" to 0.6f, "release" to 0.08f, "stereo" to 0.2f),
                of(t, "st_bass", R.string.stp_bass, "bright" to 0.45f, "sustain" to 2f, "pick" to 0.4f, "release" to 0.12f, "octave" to -1f, "stereo" to 0f),
            )
        },
        Flanger.TYPE.let { t ->
            t.id to listOf(
                of(t, "flg_classic", R.string.fxp_classic),
                of(t, "flg_soft", R.string.fxp_soft, "rate" to 0.6f, "depth" to 0.5f, "delay" to 6f, "feedback" to 0.1f, "mix" to 0.4f),
                of(t, "flg_jet", R.string.fxp_jet, "rate" to 0.1f, "depth" to 1f, "delay" to 4f, "feedback" to 0.9f, "mix" to 0.5f),
                of(t, "flg_metal", R.string.fxp_metallic, "rate" to 0.5f, "depth" to 0.2f, "delay" to 1f, "feedback" to 0.92f, "mix" to 0.5f),
            )
        },
        Tremolo.TYPE.let { t ->
            t.id to listOf(
                of(t, "trm_soft", R.string.fxp_soft_tremolo, "sync" to 0f, "rate" to 5f, "depth" to 0.4f, "shape" to 0f, "stereo" to 0f),
                of(t, "trm_chop", R.string.fxp_chop, "sync" to 3f, "depth" to 1f, "shape" to 0.9f, "stereo" to 0f),
                of(t, "trm_pan", R.string.fxp_auto_pan, "sync" to 2f, "depth" to 0.8f, "shape" to 0f, "stereo" to 1f),
                of(t, "trm_heli", R.string.fxp_helicopter, "sync" to 5f, "depth" to 0.9f, "shape" to 0.6f, "stereo" to 0f),
            )
        },
        StereoWidth.TYPE.let { t ->
            t.id to listOf(
                of(t, "stw_wider", R.string.fxp_wider, "width" to 1.5f, "haas" to 0f, "monoBelow" to 120f),
                of(t, "stw_spread", R.string.fxp_spread_mono, "width" to 1.2f, "haas" to 12f, "monoBelow" to 150f),
                of(t, "stw_bass", R.string.fxp_bass_middle, "width" to 1f, "haas" to 0f, "monoBelow" to 200f),
                of(t, "stw_mono", R.string.fxp_mono, "width" to 0f, "haas" to 0f, "monoBelow" to 20f),
            )
        },
        Tape.TYPE.let { t ->
            t.id to listOf(
                of(t, "tap_warm", R.string.fxp_warm_tape, "wow" to 0.15f, "flutter" to 0.1f, "drive" to 0.35f, "tone" to 0.75f),
                of(t, "tap_cassette", R.string.fxp_cassette, "wow" to 0.5f, "flutter" to 0.45f, "drive" to 0.5f, "tone" to 0.35f),
                of(t, "tap_seasick", R.string.fxp_seasick, "wow" to 0.9f, "flutter" to 0.2f, "drive" to 0.2f, "tone" to 0.6f),
                of(t, "tap_hot", R.string.fxp_hot, "wow" to 0.05f, "flutter" to 0.05f, "drive" to 0.9f, "tone" to 0.6f),
            )
        },
        Space3D.TYPE.let { t ->
            t.id to listOf(
                of(t, "s3d_around", R.string.fxp_around_head, "motion" to 3f, "arc" to 360f, "distance" to 0.2f, "room" to 0.25f),
                of(t, "s3d_8d", R.string.fxp_8d, "motion" to 2f, "arc" to 360f, "distance" to 0.35f, "room" to 0.5f),
                of(t, "s3d_swing", R.string.fxp_swing, "motion" to 5f, "arc" to 140f, "distance" to 0.15f, "room" to 0.2f),
                of(t, "s3d_behind", R.string.fxp_behind, "motion" to 0f, "angle" to 180f, "distance" to 0.25f, "room" to 0.3f),
                of(t, "s3d_ear", R.string.fxp_in_the_ear, "motion" to 0f, "angle" to -90f, "distance" to 0f, "room" to 0.05f),
                of(t, "s3d_far", R.string.fxp_far_away, "motion" to 0f, "angle" to 30f, "distance" to 0.9f, "room" to 0.7f),
            )
        },
        PitchCorrect.TYPE.let { t ->
            t.id to listOf(
                of(t, "tune_natural", R.string.fxp_tune_natural, "speed" to 90f, "amount" to 0.8f),
                of(t, "tune_tight", R.string.fxp_tune_tight, "speed" to 25f, "amount" to 1f),
                of(t, "tune_robot", R.string.fxp_tune_robot, "speed" to 0f, "amount" to 1f),
            )
        },
        PitchShift.TYPE.let { t ->
            t.id to listOf(
                of(t, "pit_down", R.string.fxp_octave_down, "semitones" to -12f, "mix" to 1f),
                of(t, "pit_up", R.string.fxp_octave_up, "semitones" to 12f, "mix" to 1f),
                of(t, "pit_fifth", R.string.fxp_fifth_above, "semitones" to 7f, "mix" to 0.4f),
                of(t, "pit_deep", R.string.fxp_deep_voice, "semitones" to -4f, "mix" to 1f),
                of(t, "pit_chip", R.string.fxp_chipmunk, "semitones" to 5f, "mix" to 1f),
                of(t, "pit_thick", R.string.fxp_thicker, "semitones" to 0f, "cents" to 14f, "mix" to 0.5f),
            )
        },
        Gate.TYPE.let { t ->
            t.id to listOf(
                of(t, "gate_voice", R.string.fxp_gate_voice, "threshold" to -42f, "attack" to 1f, "hold" to 120f, "release" to 180f, "range" to 40f),
                of(t, "gate_tight", R.string.fxp_gate_tight, "threshold" to -30f, "attack" to 0.2f, "hold" to 20f, "release" to 40f, "range" to 80f),
                of(t, "gate_soft", R.string.fxp_gate_soft, "threshold" to -48f, "attack" to 5f, "hold" to 200f, "release" to 400f, "range" to 18f),
            )
        },
        DeEsser.TYPE.let { t ->
            t.id to listOf(
                of(t, "dees_soft", R.string.fxp_gentle, "freq" to 6500f, "threshold" to -28f, "amount" to 6f),
                of(t, "dees_strong", R.string.fxp_strong, "freq" to 5500f, "threshold" to -36f, "amount" to 14f),
                of(t, "dees_deep", R.string.fxp_deep_voice, "freq" to 4500f, "threshold" to -32f, "amount" to 10f),
            )
        },
        HalfTime.TYPE.let { t ->
            t.id to listOf(
                of(t, "half_bar", R.string.fxp_half_classic, "length" to 2f, "speed" to 1f, "smooth" to 0.3f, "mix" to 1f),
                of(t, "half_fast", R.string.fxp_half_fast, "length" to 1f, "speed" to 1f, "smooth" to 0.2f, "mix" to 1f),
                of(t, "half_triplet", R.string.fxp_half_triplet, "length" to 2f, "speed" to 0f, "smooth" to 0.3f, "mix" to 1f),
                of(t, "half_under", R.string.fxp_half_under, "length" to 2f, "speed" to 1f, "smooth" to 0.5f, "mix" to 0.5f),
            )
        },
        BeatRepeat.TYPE.let { t ->
            t.id to listOf(
                of(t, "rep_fill", R.string.fxp_rep_fill, "every" to 1f, "length" to 0f, "slice" to 3f, "decay" to 0f),
                of(t, "rep_roll", R.string.fxp_rep_roll, "every" to 2f, "length" to 1f, "slice" to 5f, "decay" to 0.3f),
                of(t, "rep_triplet", R.string.fxp_rep_triplet, "every" to 1f, "length" to 0f, "slice" to 4f, "decay" to 0f),
                of(t, "rep_gun", R.string.fxp_rep_gun, "every" to 1f, "length" to 2f, "slice" to 3f, "decay" to 0f),
            )
        },
        Ott.TYPE.let { t ->
            t.id to listOf(
                of(t, "ott_half", R.string.fxp_ott_half, "depth" to 0.5f),
                of(t, "ott_full", R.string.fxp_ott_full, "depth" to 1f, "out" to -3f),
                of(t, "ott_air", R.string.fxp_ott_air, "depth" to 0.6f, "high" to 4f, "low" to -2f),
                of(t, "ott_warm", R.string.fxp_ott_warm, "depth" to 0.4f, "low" to 3f, "high" to -3f, "time" to 0.7f),
            )
        },
        AutoWah.TYPE.let { t ->
            t.id to listOf(
                of(t, "wah_funk", R.string.fxp_wah_funk, "sens" to 0.6f, "freq" to 350f, "range" to 0.7f, "reso" to 0.65f, "speed" to 40f),
                of(t, "wah_bass", R.string.fxp_wah_bass, "sens" to 0.7f, "freq" to 120f, "range" to 0.6f, "reso" to 0.55f, "speed" to 70f),
                of(t, "wah_slow", R.string.fxp_wah_slow, "sens" to 0.5f, "freq" to 250f, "range" to 0.8f, "reso" to 0.4f, "speed" to 250f),
            )
        },
        Limiter.TYPE.let { t ->
            t.id to listOf(
                of(t, "lim_safe", R.string.fxp_safety, "gain" to 0f, "ceiling" to -0.3f, "release" to 120f),
                of(t, "lim_loud", R.string.fxp_louder, "gain" to 4f, "ceiling" to -0.5f, "release" to 150f),
                of(t, "lim_max", R.string.fxp_loud, "gain" to 8f, "ceiling" to -0.8f, "release" to 100f),
            )
        },
    ).toMap()

    /** Built-in presets of a kind of device (empty when it has none). */
    fun forType(typeId: String): List<Preset> = if (typeId == Devices.SYNTH.id) synth else others[typeId] ?: emptyList()

    fun find(typeId: String, presetId: String?): Preset? = when {
        presetId == null -> null
        typeId == Devices.SYNTH.id -> synthById[presetId]
        else -> others[typeId]?.firstOrNull { it.id == presetId }
    }
}
