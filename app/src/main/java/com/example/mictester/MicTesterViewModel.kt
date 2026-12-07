package com.example.mictester

import android.app.Application
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import java.io.ByteArrayOutputStream
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.abs

class MicTesterViewModel(application: Application) : AndroidViewModel(application) {

    private val audioManager =
        application.getSystemService(AudioManager::class.java)

    private val mainHandler = Handler(Looper.getMainLooper())

    private val sampleRate = 44100
    private val channelConfig = AudioFormat.CHANNEL_IN_MONO
    private val audioEncoding = AudioFormat.ENCODING_PCM_16BIT
    private val bufferSize: Int = run {
        val min = AudioRecord.getMinBufferSize(sampleRate, channelConfig, audioEncoding)
        if (min > 0) min else 4096
    }

    var appState by mutableStateOf(AppState.IDLE)
        private set
    var microphones by mutableStateOf(listOf<AudioDeviceInfo>())
        private set
    var selectedMicIndex by mutableIntStateOf(-1)
        private set
    var recordedAudio by mutableStateOf<ByteArray?>(null)
        private set
    var amplitude by mutableFloatStateOf(0f)
        private set
    val waveformSamples = mutableStateListOf<Float>()

    val hasRecording: Boolean get() = recordedAudio != null
    val recordingDurationText: String?
        get() {
            val data = recordedAudio ?: return null
            val durationMs = data.size.toLong() * 1000 / (sampleRate * 2)
            val seconds = durationMs / 1000
            val tenths = (durationMs % 1000) / 100
            return "${seconds}.${tenths}s recorded"
        }

    private var audioRecord: AudioRecord? = null
    private var audioTrack: AudioTrack? = null
    private val isRecordingFlag = AtomicBoolean(false)

    private val deviceCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
            refreshMicrophones()
        }
        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) {
            refreshMicrophones()
        }
    }

    init {
        refreshMicrophones()
        audioManager.registerAudioDeviceCallback(deviceCallback, mainHandler)
    }

    fun selectMicrophone(index: Int) {
        selectedMicIndex = index
    }

    fun refreshMicrophones() {
        val devices = audioManager.getDevices(AudioManager.GET_DEVICES_INPUTS)
            .filter { it.isSource }
            .toList()
        microphones = devices
        if (selectedMicIndex < 0 && devices.isNotEmpty()) {
            selectedMicIndex = 0
        }
        if (selectedMicIndex >= devices.size) {
            selectedMicIndex = if (devices.isNotEmpty()) 0 else -1
        }
    }

    fun startRecording() {
        if (appState != AppState.IDLE) return
        val selectedDevice = microphones.getOrNull(selectedMicIndex)

        @Suppress("MissingPermission")
        val recorder = AudioRecord(
            MediaRecorder.AudioSource.MIC,
            sampleRate,
            channelConfig,
            audioEncoding,
            bufferSize * 2
        )

        if (selectedDevice != null) {
            recorder.setPreferredDevice(selectedDevice)
        }

        if (recorder.state != AudioRecord.STATE_INITIALIZED) {
            recorder.release()
            return
        }

        audioRecord = recorder
        isRecordingFlag.set(true)
        appState = AppState.RECORDING
        waveformSamples.clear()

        Thread {
            recorder.startRecording()
            val outputStream = ByteArrayOutputStream()
            val buffer = ShortArray(bufferSize / 2)

            while (isRecordingFlag.get()) {
                val read = recorder.read(buffer, 0, buffer.size)
                if (read < 0) break
                if (read > 0) {
                    val byteBuffer = ByteArray(read * 2)
                    for (i in 0 until read) {
                        byteBuffer[i * 2] = (buffer[i].toInt() and 0xFF).toByte()
                        byteBuffer[i * 2 + 1] = (buffer[i].toInt() shr 8 and 0xFF).toByte()
                    }
                    outputStream.write(byteBuffer)

                    var sum = 0L
                    for (i in 0 until read) {
                        sum += abs(buffer[i].toInt())
                    }
                    val avg = sum.toFloat() / read / Short.MAX_VALUE
                    mainHandler.post {
                        amplitude = avg
                        waveformSamples.add(avg)
                        if (waveformSamples.size > 300) {
                            waveformSamples.removeAt(0)
                        }
                    }
                }
            }

            try { recorder.stop() } catch (_: IllegalStateException) {}
            recorder.release()
            val bytes = outputStream.toByteArray()
            mainHandler.post {
                if (bytes.isNotEmpty()) {
                    recordedAudio = bytes
                }
                audioRecord = null
                if (appState == AppState.RECORDING) {
                    appState = AppState.IDLE
                    amplitude = 0f
                }
            }
        }.start()
    }

    fun stopRecording() {
        isRecordingFlag.set(false)
        appState = AppState.IDLE
        amplitude = 0f
    }

    fun startPlayback() {
        if (appState != AppState.IDLE) return
        val data = recordedAudio ?: return

        val outChannelConfig = AudioFormat.CHANNEL_OUT_MONO
        val outBufferSize = AudioTrack.getMinBufferSize(sampleRate, outChannelConfig, audioEncoding)
        val frameCount = data.size / 2

        val track = AudioTrack.Builder()
            .setAudioFormat(
                AudioFormat.Builder()
                    .setSampleRate(sampleRate)
                    .setChannelMask(outChannelConfig)
                    .setEncoding(audioEncoding)
                    .build()
            )
            .setBufferSizeInBytes(outBufferSize.coerceAtLeast(data.size))
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()

        track.write(data, 0, data.size)
        audioTrack = track
        appState = AppState.PLAYING

        track.setNotificationMarkerPosition(frameCount)
        track.setPlaybackPositionUpdateListener(object : AudioTrack.OnPlaybackPositionUpdateListener {
            override fun onMarkerReached(t: AudioTrack?) {
                mainHandler.post {
                    appState = AppState.IDLE
                    val current = audioTrack
                    audioTrack = null
                    try { current?.stop() } catch (_: IllegalStateException) {}
                    current?.release()
                }
            }
            override fun onPeriodicNotification(t: AudioTrack?) {}
        })

        track.play()
    }

    fun stopPlayback() {
        val track = audioTrack
        audioTrack = null
        appState = AppState.IDLE
        try { track?.stop() } catch (_: IllegalStateException) {}
        track?.release()
    }

    override fun onCleared() {
        super.onCleared()
        audioManager.unregisterAudioDeviceCallback(deviceCallback)
        // Signal the recording thread to exit; it handles its own stop/release.
        isRecordingFlag.set(false)
        audioRecord = null
        val track = audioTrack
        audioTrack = null
        try { track?.stop() } catch (_: IllegalStateException) {}
        track?.release()
    }
}
