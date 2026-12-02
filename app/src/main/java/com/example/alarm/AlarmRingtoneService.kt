package com.example.alarm

import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.media.audiofx.LoudnessEnhancer
import android.os.Build
import android.os.IBinder
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.example.R
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.PI
import kotlin.math.sin
import kotlin.math.tanh

class AlarmRingtoneService : Service() {

    private var mediaPlayer: MediaPlayer? = null
    private var audioTrack: AudioTrack? = null
    private var loudnessEnhancer: LoudnessEnhancer? = null
    private var alarmAudioThread: Thread? = null
    private var vibrator: Vibrator? = null
    private var previousAlarmVolume: Int? = null
    private var audioFocusRequest: AudioFocusRequest? = null
    private val isAlarmPlaying = AtomicBoolean(false)

    companion object {
        const val ACTION_STOP = "com.example.alarm.ACTION_STOP"
        const val ACTION_SNOOZE = "com.example.alarm.ACTION_SNOOZE"
        private const val FOREGROUND_ID = 77001
        private const val SAMPLE_RATE = 44100
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopAlarmPlayback()
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_SNOOZE -> {
                val title = intent.getStringExtra(AlarmScheduler.EXTRA_TITLE) ?: "Alarm StudyPlan"
                val subtitle = intent.getStringExtra(AlarmScheduler.EXTRA_SUBTITLE) ?: ""
                AlarmScheduler.scheduleSnooze(this, title, subtitle, 10)
                stopAlarmPlayback()
                stopSelf()
                return START_NOT_STICKY
            }
        }

        val title = intent?.getStringExtra(AlarmScheduler.EXTRA_TITLE) ?: "Alarm Jadwal & Deadline!"
        val subtitle = intent?.getStringExtra(AlarmScheduler.EXTRA_SUBTITLE) ?: "Segera cek jadwal atau tugas Anda."
        val alarmId = intent?.getIntExtra(AlarmScheduler.EXTRA_ALARM_ID, 1001) ?: 1001

        NotificationHelper.ensureChannels(this)

        val fullScreenIntent = Intent(this, LoudAlarmActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            putExtra(AlarmScheduler.EXTRA_TITLE, title)
            putExtra(AlarmScheduler.EXTRA_SUBTITLE, subtitle)
            putExtra(AlarmScheduler.EXTRA_ALARM_ID, alarmId)
        }
        val fullScreenPi = PendingIntent.getActivity(
            this,
            alarmId,
            fullScreenIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(this, AlarmRingtoneService::class.java).apply { action = ACTION_STOP }
        val stopPi = PendingIntent.getService(
            this,
            1,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val snoozeIntent = Intent(this, AlarmRingtoneService::class.java).apply {
            action = ACTION_SNOOZE
            putExtra(AlarmScheduler.EXTRA_TITLE, title)
            putExtra(AlarmScheduler.EXTRA_SUBTITLE, subtitle)
        }
        val snoozePi = PendingIntent.getService(
            this,
            2,
            snoozeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(this, NotificationHelper.CHANNEL_LOUD_ALARM)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(subtitle)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setOngoing(true)
            .setFullScreenIntent(fullScreenPi, true)
            .addAction(0, getString(R.string.alarm_snooze), snoozePi)
            .addAction(0, getString(R.string.alarm_dismiss), stopPi)
            .build()

        ServiceCompat.startForeground(
            this,
            FOREGROUND_ID,
            notification,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
            } else {
                0
            }
        )
        startLoudAlarmAudioAndVibration()
        return START_NOT_STICKY
    }

    private fun startLoudAlarmAudioAndVibration() {
        stopAlarmPlayback()

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        runCatching {
            val audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                    .setAudioAttributes(audioAttributes)
                    .build()
                audioFocusRequest = req
                audioManager.requestAudioFocus(req)
            }
            val currentAlarmVol = audioManager.getStreamVolume(AudioManager.STREAM_ALARM)
            val maxAlarmVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_ALARM)
            if (maxAlarmVol > 0 && currentAlarmVol < maxAlarmVol) {
                previousAlarmVolume = currentAlarmVol
                audioManager.setStreamVolume(AudioManager.STREAM_ALARM, maxAlarmVol, 0)
            }
        }

        val startedSynth = startSynthesizedLoudSiren(audioAttributes)
        if (!startedSynth) {
            startFallbackSystemAlarm(audioAttributes)
        }

        runCatching {
            vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
                vm.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
            }
            val pattern = longArrayOf(0, 700, 250, 700, 250)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator?.vibrate(VibrationEffect.createWaveform(pattern, 0))
            } else {
                @Suppress("DEPRECATION")
                vibrator?.vibrate(pattern, 0)
            }
        }
    }

    /**
     * Synthesizes a guaranteed, ultra-loud multi-harmonic alarm clock siren at 100% amplitude
     * on USAGE_ALARM so it rings loudly even on devices/emulators with silent default ringtones.
     */
    private fun startSynthesizedLoudSiren(audioAttributes: AudioAttributes): Boolean {
        return runCatching {
            val pcmPattern = buildLoudAlarmPatternBuffer()
            val minBufBytes = AudioTrack.getMinBufferSize(
                SAMPLE_RATE,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(4096)

            val track = AudioTrack.Builder()
                .setAudioAttributes(audioAttributes)
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(SAMPLE_RATE)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(minBufBytes * 2)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()

            track.setVolume(AudioTrack.getMaxVolume())
            runCatching {
                loudnessEnhancer = LoudnessEnhancer(track.audioSessionId).apply {
                    setTargetGain(800) // +8 dB safe loudness boost
                    enabled = true
                }
            }

            audioTrack = track
            isAlarmPlaying.set(true)
            track.play()

            val thread = Thread {
                while (isAlarmPlaying.get()) {
                    val written = runCatching {
                        track.write(pcmPattern, 0, pcmPattern.size)
                    }.getOrDefault(-1)
                    if (written < 0) break
                }
            }.apply {
                name = "KuliahKuLoudAlarmThread"
                priority = Thread.MAX_PRIORITY
                start()
            }
            alarmAudioThread = thread
            true
        }.getOrDefault(false)
    }

    private fun buildLoudAlarmPatternBuffer(): ShortArray {
        // 1.0-second urgent 4-pulse harmonic digital alarm pattern (no file dependency)
        val totalSamples = SAMPLE_RATE
        val buffer = ShortArray(totalSamples)

        data class TonePulse(val startSec: Double, val endSec: Double, val freqHz: Double)

        val pulses = listOf(
            TonePulse(0.00, 0.14, 1046.50), // C6
            TonePulse(0.19, 0.33, 1318.51), // E6
            TonePulse(0.38, 0.54, 1567.98), // G6
            TonePulse(0.59, 0.78, 1567.98)  // G6 double-peak urgent accent
        )

        val rampSamples = (0.006 * SAMPLE_RATE).toInt().coerceAtLeast(1)

        for (pulse in pulses) {
            val startIdx = (pulse.startSec * SAMPLE_RATE).toInt().coerceIn(0, totalSamples - 1)
            val endIdx = (pulse.endSec * SAMPLE_RATE).toInt().coerceIn(startIdx, totalSamples)
            val len = endIdx - startIdx
            for (i in 0 until len) {
                val t = i.toDouble() / SAMPLE_RATE
                val envelope = when {
                    i < rampSamples -> i.toDouble() / rampSamples
                    i > len - rampSamples -> (len - i).toDouble() / rampSamples
                    else -> 1.0
                }.coerceIn(0.0, 1.0)
                // Rich harmonic wave + soft saturation maximizes perceived loudness cleanly
                val rawWave = sin(2.0 * PI * pulse.freqHz * t) +
                    0.55 * sin(2.0 * PI * (pulse.freqHz * 2.0) * t) +
                    0.30 * sin(2.0 * PI * (pulse.freqHz * 3.0) * t)
                val boosted = tanh(rawWave * 1.45) * envelope * 0.98
                buffer[startIdx + i] = (boosted * Short.MAX_VALUE).toInt()
                    .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                    .toShort()
            }
        }
        return buffer
    }

    private fun startFallbackSystemAlarm(audioAttributes: AudioAttributes) {
        val alarmUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        if (alarmUri != null) {
            runCatching {
                mediaPlayer = MediaPlayer().apply {
                    setAudioAttributes(audioAttributes)
                    setDataSource(this@AlarmRingtoneService, alarmUri)
                    isLooping = true
                    setVolume(1.0f, 1.0f)
                    prepare()
                    start()
                }
            }
        }
    }

    private fun stopAlarmPlayback() {
        isAlarmPlaying.set(false)
        runCatching {
            loudnessEnhancer?.enabled = false
            loudnessEnhancer?.release()
        }
        loudnessEnhancer = null

        runCatching {
            audioTrack?.pause()
            audioTrack?.flush()
            audioTrack?.stop()
            audioTrack?.release()
        }
        audioTrack = null

        runCatching { alarmAudioThread?.join(250) }
        alarmAudioThread = null

        runCatching {
            mediaPlayer?.stop()
            mediaPlayer?.release()
        }
        mediaPlayer = null

        runCatching { vibrator?.cancel() }

        runCatching {
            val prevVol = previousAlarmVolume
            if (prevVol != null) {
                val audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
                audioManager.setStreamVolume(AudioManager.STREAM_ALARM, prevVol, 0)
            }
        }
        previousAlarmVolume = null

        runCatching {
            val req = audioFocusRequest
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && req != null) {
                val audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
                audioManager.abandonAudioFocusRequest(req)
            }
        }
        audioFocusRequest = null
    }

    override fun onDestroy() {
        stopAlarmPlayback()
        super.onDestroy()
    }
}
