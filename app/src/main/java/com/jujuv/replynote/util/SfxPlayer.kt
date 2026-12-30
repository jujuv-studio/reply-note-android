package com.jujuv.replynote.util

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * 짧은 효과음 3종(AI 분석 완료 · 답장 복사 · 저장)을 외부 음원·외부 라이브러리 없이
 * 코드로 합성해 재생합니다. (Android 기본 AudioTrack · PCM 16-bit · 44.1kHz 모노)
 *
 * · 음원 파일 0 · 용량 0 — 사인파 + 감쇠 엔벨로프를 그 자리에서 계산합니다. (저작권 걱정 0)
 * · 매너모드 존중 — AudioManager.ringerMode 가 RINGER_MODE_NORMAL 일 때만 소리를 냅니다.
 *   (진동·무음 모드면 자동으로 조용 — 진동도 여기서 따로 울리지 않습니다)
 * · 켜기/끄기 — SharedPreferences("reply_note_sfx") 의 sfx_enabled 에 저장합니다. (기본 켜짐)
 * · 크래시 0 — 오디오 장치 생성·재생·해제를 모두 runCatching 으로 감쌉니다.
 *   (일부 기기에서 오디오 장치를 못 열어도 앱은 그대로 동작합니다)
 *
 * 미세 진동(햅틱)은 UI 쪽에서 LocalHapticFeedback.current.performHapticFeedback(...) 으로 따로 연결합니다.
 */
object SfxPlayer {

    private const val PREFS_NAME = "reply_note_sfx"
    private const val KEY_ENABLED = "sfx_enabled"

    /** 44.1kHz 모노 · 16-bit PCM */
    private const val SAMPLE_RATE = 44100
    private const val ATTACK_SAMPLES = SAMPLE_RATE * 5 / 1000      // 5ms 페이드인 (시작 클릭 잡음 방지)
    private const val FADE_OUT_SAMPLES = SAMPLE_RATE * 12 / 1000   // 12ms 페이드아웃 (끝 클릭 잡음 방지)

    /** 효과음이 켜져 있는지 (기본 true). */
    fun isEnabled(context: Context): Boolean = runCatching {
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_ENABLED, true)
    }.getOrDefault(true)

    /** 효과음 켜기/끄기를 기기에 저장합니다. */
    fun setEnabled(context: Context, enabled: Boolean) {
        runCatching {
            context.applicationContext
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(KEY_ENABLED, enabled)
                .apply()
        }
    }

    /** 켜짐/꺼짐을 뒤집어 저장하고, 바뀐 값을 돌려줍니다. */
    fun toggle(context: Context): Boolean {
        val next = !isEnabled(context)
        setEnabled(context, next)
        return next
    }

    /** AI 분석 완료 — 맑고 부드러운 2음 상승 차임 (E5 → B5, 약 0.56초). */
    fun playAiComplete(context: Context) {
        play(context) { pcmAiComplete() }
    }

    /** 답장 복사 — 가볍고 짧은 클릭/팝 "톡!" (약 0.06초). */
    fun playCopy(context: Context) {
        play(context) { pcmCopy() }
    }

    /** 즐겨찾기 저장(★) — 작은 반짝임 3음 톤 (A5 → C#6 → E6, 약 0.34초). */
    fun playSave(context: Context) {
        play(context) { pcmSave() }
    }

    // ── 재생 ──────────────────────────────────────────────────────────────

    /** 합성·재생은 짧은 작업 스레드에서 합니다. (UI 스레드에서 오디오 I/O 를 하지 않습니다) */
    private fun play(context: Context, synth: () -> ShortArray) {
        runCatching {
            if (!isEnabled(context)) return
            val app = context.applicationContext
            val audio = app.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
            // 무음·진동(매너) 모드에서는 소리를 내지 않습니다. 벨소리 모드(NORMAL)일 때만 재생.
            if (audio.ringerMode != AudioManager.RINGER_MODE_NORMAL) return
            Thread({
                runCatching {
                    val pcm = synth()
                    if (pcm.isNotEmpty()) emit(pcm)
                }
            }, "replynote-sfx").apply { isDaemon = true }.start()
        }
    }

    /** 합성해 둔 PCM 한 토막을 AudioTrack(MODE_STATIC)으로 재생하고, 끝나면 바로 해제합니다. */
    private fun emit(pcm: ShortArray) {
        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(SAMPLE_RATE)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(pcm.size * 2)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()
        try {
            if (track.state != AudioTrack.STATE_INITIALIZED) return
            if (track.write(pcm, 0, pcm.size) < 0) return
            track.play()
            // 재생이 끝난 뒤 정리 (최대 0.56초짜리라 잠깐만 기다립니다)
            Thread.sleep(pcm.size * 1000L / SAMPLE_RATE + 150L)
            runCatching { track.stop() }
        } finally {
            runCatching { track.release() }
        }
    }

    // ── 합성 (PCM 16-bit 모노 · 44.1kHz) ────────────────────────────────

    /** AI 분석 완료: E5(659.25Hz) → B5(987.77Hz) — 두 번째 음이 살짝 겹치며 올라가는 차임. */
    internal fun pcmAiComplete(): ShortArray {
        val out = ShortArray(ms(560))
        addNote(out, startMs = 0, durMs = 300, freqHz = 659.25, amp = 0.30, decayMs = 130.0)
        addNote(out, startMs = 130, durMs = 430, freqHz = 987.77, amp = 0.28, decayMs = 175.0)
        return out
    }

    /** 답장 복사: 1,150Hz 에서 750Hz 로 빠르게 내려가는 아주 짧은 팝. */
    internal fun pcmCopy(): ShortArray {
        val n = ms(60)
        val out = ShortArray(n)
        var phase = 0.0
        for (i in 0 until n) {
            val t = i.toDouble() / SAMPLE_RATE
            val k = i.toDouble() / n
            val freq = 1150.0 - 400.0 * k
            phase += 2.0 * PI * freq / SAMPLE_RATE
            var env = exp(-t / 0.013)
            if (i < ATTACK_SAMPLES) env *= i.toDouble() / ATTACK_SAMPLES
            val tail = n - i
            if (tail < FADE_OUT_SAMPLES) env *= tail.toDouble() / FADE_OUT_SAMPLES
            val wave = sin(phase) * 0.88 + sin(phase * 2.0) * 0.12
            out[i] = toPcm(wave * env * 0.32)
        }
        return out
    }

    /** 저장(★): A5(880Hz) · C#6(1108.73Hz) · E6(1318.51Hz) — 작게 반짝이는 3음 아르페지오. */
    internal fun pcmSave(): ShortArray {
        val out = ShortArray(ms(340))
        addNote(out, startMs = 0, durMs = 150, freqHz = 880.00, amp = 0.22, decayMs = 55.0)
        addNote(out, startMs = 65, durMs = 150, freqHz = 1108.73, amp = 0.21, decayMs = 60.0)
        addNote(out, startMs = 130, durMs = 210, freqHz = 1318.51, amp = 0.20, decayMs = 95.0)
        return out
    }

    private fun ms(v: Int): Int = v * SAMPLE_RATE / 1000

    private fun toPcm(v: Double): Short =
        (v * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()

    /**
     * [out] 에 [freqHz] 사인파(+2배음) 한 음을 [startMs] 부터 [durMs] 동안
     * 지수 감쇠([decayMs])로 울리게 더합니다. 시작 5ms · 끝 12ms 는 부드럽게 여닫습니다.
     */
    private fun addNote(
        out: ShortArray,
        startMs: Int,
        durMs: Int,
        freqHz: Double,
        amp: Double,
        decayMs: Double
    ) {
        val start = ms(startMs).coerceAtLeast(0)
        val end = (start + ms(durMs)).coerceAtMost(out.size)
        val len = end - start
        if (len <= 0) return
        val w = 2.0 * PI * freqHz / SAMPLE_RATE
        for (i in 0 until len) {
            var env = exp(-(i * 1000.0 / SAMPLE_RATE) / decayMs)
            if (i < ATTACK_SAMPLES) env *= i.toDouble() / ATTACK_SAMPLES
            val tail = len - i
            if (tail < FADE_OUT_SAMPLES) env *= tail.toDouble() / FADE_OUT_SAMPLES
            val wave = sin(w * i) * 0.82 + sin(w * 2.0 * i) * 0.18
            val mixed = out[start + i] + wave * env * amp * Short.MAX_VALUE
            out[start + i] = mixed.toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
    }
}
