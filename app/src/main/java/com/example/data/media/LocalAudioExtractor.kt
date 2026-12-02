package com.example.data.media

import android.content.Context
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.media.MediaMuxer
import android.net.Uri
import com.example.domain.model.AudioFormatOption
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.coroutines.coroutineContext

data class AudioExtractionResult(
    val outputFile: File,
    val format: AudioFormatOption,
    val bitrateKbps: Int?,
    val durationMs: Long?,
    val fileSizeBytes: Long
)

class LocalAudioExtractor(private val context: Context) {

    suspend fun extractAudio(
        sourceFile: File?,
        sourceUri: Uri?,
        outputFile: File,
        format: AudioFormatOption,
        bitrateKbps: Int,
        onProgress: (Float) -> Unit
    ): AudioExtractionResult = withContext(Dispatchers.IO) {
        require(sourceFile != null || sourceUri != null) { "A valid local source file or URI is required." }

        val extractor = MediaExtractor()
        try {
            if (sourceFile != null) {
                extractor.setDataSource(sourceFile.absolutePath)
            } else if (sourceUri != null) {
                extractor.setDataSource(context, sourceUri, null)
            }

            val audioTrackIndex = findAudioTrackIndex(extractor)
                ?: throw IllegalStateException("The selected media file does not contain an audio track.")

            extractor.selectTrack(audioTrackIndex)
            val inputFormat = extractor.getTrackFormat(audioTrackIndex)
            val inputMime = inputFormat.getString(MediaFormat.KEY_MIME) ?: ""
            val durationUs = if (inputFormat.containsKey(MediaFormat.KEY_DURATION)) {
                inputFormat.getLong(MediaFormat.KEY_DURATION)
            } else 0L

            when (format) {
                AudioFormatOption.ORIGINAL_AUDIO -> {
                    if (inputMime.equals(MediaFormat.MIMETYPE_AUDIO_AAC, ignoreCase = true) ||
                        inputMime.contains("mp4a", ignoreCase = true)
                    ) {
                        remuxAudioTrackLossless(extractor, inputFormat, outputFile, durationUs, onProgress)
                    } else {
                        transcodeToAacM4a(extractor, inputFormat, outputFile, bitrateKbps, durationUs, onProgress)
                    }
                }
                AudioFormatOption.M4A, AudioFormatOption.MP3 -> {
                    // Android MediaCodec provides hardware-accelerated AAC (M4A) encoding at exact bitrates
                    transcodeToAacM4a(extractor, inputFormat, outputFile, bitrateKbps, durationUs, onProgress)
                }
                AudioFormatOption.WAV -> {
                    decodeToWavPcm(extractor, inputFormat, outputFile, durationUs, onProgress)
                }
            }

            onProgress(1f)
            val finalDurationMs = probeDuration(outputFile) ?: (durationUs / 1000L).takeIf { it > 0L }
            AudioExtractionResult(
                outputFile = outputFile,
                format = if (format == AudioFormatOption.MP3) AudioFormatOption.M4A else format,
                bitrateKbps = if (format == AudioFormatOption.WAV) null else bitrateKbps,
                durationMs = finalDurationMs,
                fileSizeBytes = outputFile.length()
            )
        } finally {
            runCatching { extractor.release() }
        }
    }

    suspend fun copyCleanOriginalVideo(
        sourceUri: Uri,
        outputFile: File,
        onProgress: (Float) -> Unit
    ): Long = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val totalBytes = resolver.openAssetFileDescriptor(sourceUri, "r")?.use { it.length } ?: -1L
        resolver.openInputStream(sourceUri)?.use { input ->
            FileOutputStream(outputFile).use { output ->
                val buffer = ByteArray(64 * 1024)
                var copied = 0L
                while (true) {
                    coroutineContext.ensureActive()
                    val read = input.read(buffer)
                    if (read <= 0) break
                    output.write(buffer, 0, read)
                    copied += read
                    if (totalBytes > 0) {
                        onProgress((copied.toFloat() / totalBytes.toFloat()).coerceIn(0f, 0.99f))
                    }
                }
                output.flush()
            }
        } ?: throw IllegalStateException("Unable to read selected video URI.")
        onProgress(1f)
        outputFile.length()
    }

    private suspend fun remuxAudioTrackLossless(
        extractor: MediaExtractor,
        inputFormat: MediaFormat,
        outputFile: File,
        durationUs: Long,
        onProgress: (Float) -> Unit
    ) {
        val muxer = MediaMuxer(outputFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        var muxerStarted = false
        try {
            val outTrackIndex = muxer.addTrack(inputFormat)
            muxer.start()
            muxerStarted = true

            val bufferSize = if (inputFormat.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE)) {
                inputFormat.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE).coerceAtLeast(128 * 1024)
            } else {
                256 * 1024
            }
            val buffer = ByteBuffer.allocate(bufferSize)
            val bufferInfo = MediaCodec.BufferInfo()

            while (true) {
                coroutineContext.ensureActive()
                bufferInfo.offset = 0
                bufferInfo.size = extractor.readSampleData(buffer, 0)
                if (bufferInfo.size < 0) {
                    bufferInfo.size = 0
                    break
                }
                bufferInfo.presentationTimeUs = extractor.sampleTime
                bufferInfo.flags = if ((extractor.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC) != 0) {
                    MediaCodec.BUFFER_FLAG_KEY_FRAME
                } else 0
                muxer.writeSampleData(outTrackIndex, buffer, bufferInfo)
                if (durationUs > 0) {
                    onProgress((bufferInfo.presentationTimeUs.toFloat() / durationUs.toFloat()).coerceIn(0f, 0.98f))
                }
                extractor.advance()
            }
        } finally {
            if (muxerStarted) runCatching { muxer.stop() }
            runCatching { muxer.release() }
        }
    }

    private suspend fun decodeToWavPcm(
        extractor: MediaExtractor,
        inputFormat: MediaFormat,
        outputFile: File,
        durationUs: Long,
        onProgress: (Float) -> Unit
    ) {
        val mime = inputFormat.getString(MediaFormat.KEY_MIME)
            ?: throw IllegalStateException("Missing audio MIME type.")
        val sampleRate = inputFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE)
        val channelCount = inputFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT)

        val decoder = MediaCodec.createDecoderByType(mime)
        var totalPcmBytes = 0L
        var actualSampleRate = sampleRate
        var actualChannels = channelCount

        FileOutputStream(outputFile).use { fos ->
            // Write placeholder 44-byte WAV header
            fos.write(ByteArray(44))

            try {
                decoder.configure(inputFormat, null, null, 0)
                decoder.start()

                val info = MediaCodec.BufferInfo()
                var inputDone = false
                var outputDone = false

                while (!outputDone) {
                    coroutineContext.ensureActive()
                    if (!inputDone) {
                        val inIdx = decoder.dequeueInputBuffer(10_000)
                        if (inIdx >= 0) {
                            val inBuf = decoder.getInputBuffer(inIdx)!!
                            val sampleSize = extractor.readSampleData(inBuf, 0)
                            if (sampleSize < 0) {
                                decoder.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                inputDone = true
                            } else {
                                val pts = extractor.sampleTime
                                decoder.queueInputBuffer(inIdx, 0, sampleSize, pts, 0)
                                extractor.advance()
                                if (durationUs > 0) {
                                    onProgress((pts.toFloat() / durationUs.toFloat()).coerceIn(0f, 0.96f))
                                }
                            }
                        }
                    }

                    val outIdx = decoder.dequeueOutputBuffer(info, 10_000)
                    when {
                        outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            val newFmt = decoder.outputFormat
                            if (newFmt.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                                actualSampleRate = newFmt.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                            }
                            if (newFmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                                actualChannels = newFmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                            }
                        }
                        outIdx >= 0 -> {
                            if (info.size > 0) {
                                val outBuf = decoder.getOutputBuffer(outIdx)!!
                                val chunk = ByteArray(info.size)
                                outBuf.position(info.offset)
                                outBuf.limit(info.offset + info.size)
                                outBuf.get(chunk)
                                fos.write(chunk)
                                totalPcmBytes += chunk.size
                            }
                            decoder.releaseOutputBuffer(outIdx, false)
                            if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                                outputDone = true
                            }
                        }
                    }
                }
            } finally {
                runCatching { decoder.stop() }
                runCatching { decoder.release() }
            }
            fos.flush()
        }

        // Patch final RIFF/WAV header
        writeWavHeader(outputFile, totalPcmBytes, actualSampleRate, actualChannels, 16)
    }

    private suspend fun transcodeToAacM4a(
        extractor: MediaExtractor,
        inputFormat: MediaFormat,
        outputFile: File,
        bitrateKbps: Int,
        durationUs: Long,
        onProgress: (Float) -> Unit
    ) {
        val inputMime = inputFormat.getString(MediaFormat.KEY_MIME)
            ?: throw IllegalStateException("Missing audio MIME type.")
        val sampleRate = inputFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE)
        val channelCount = inputFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT)

        val decoder = MediaCodec.createDecoderByType(inputMime)
        val encoderFormat = MediaFormat.createAudioFormat(
            MediaFormat.MIMETYPE_AUDIO_AAC,
            sampleRate,
            channelCount
        ).apply {
            setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
            setInteger(MediaFormat.KEY_BIT_RATE, bitrateKbps * 1000)
            setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 64 * 1024)
        }
        val encoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC)
        val muxer = MediaMuxer(outputFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)

        var muxerTrack = -1
        var muxerStarted = false

        try {
            decoder.configure(inputFormat, null, null, 0)
            decoder.start()

            encoder.configure(encoderFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            encoder.start()

            val decInfo = MediaCodec.BufferInfo()
            val encInfo = MediaCodec.BufferInfo()
            var extractorDone = false
            var decoderDone = false
            var encoderDone = false
            var pendingPcmBytes: ByteArray? = null
            var pendingPcmOffset = 0
            var pendingPcmPts = 0L

            while (!encoderDone) {
                coroutineContext.ensureActive()

                if (!extractorDone) {
                    val decInIdx = decoder.dequeueInputBuffer(5_000)
                    if (decInIdx >= 0) {
                        val buf = decoder.getInputBuffer(decInIdx)!!
                        val sz = extractor.readSampleData(buf, 0)
                        if (sz < 0) {
                            decoder.queueInputBuffer(decInIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            extractorDone = true
                        } else {
                            val pts = extractor.sampleTime
                            decoder.queueInputBuffer(decInIdx, 0, sz, pts, 0)
                            extractor.advance()
                            if (durationUs > 0) {
                                onProgress((pts.toFloat() / durationUs.toFloat()).coerceIn(0f, 0.96f))
                            }
                        }
                    }
                }

                if (!decoderDone && pendingPcmBytes == null) {
                    val decOutIdx = decoder.dequeueOutputBuffer(decInfo, 5_000)
                    if (decOutIdx >= 0) {
                        if (decInfo.size > 0) {
                            val outBuf = decoder.getOutputBuffer(decOutIdx)!!
                            val chunk = ByteArray(decInfo.size)
                            outBuf.position(decInfo.offset)
                            outBuf.limit(decInfo.offset + decInfo.size)
                            outBuf.get(chunk)
                            pendingPcmBytes = chunk
                            pendingPcmOffset = 0
                            pendingPcmPts = decInfo.presentationTimeUs
                        }
                        val isEos = (decInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0
                        decoder.releaseOutputBuffer(decOutIdx, false)
                        if (isEos) {
                            decoderDone = true
                        }
                    }
                }

                // Feed PCM into encoder
                if (pendingPcmBytes != null) {
                    val encInIdx = encoder.dequeueInputBuffer(5_000)
                    if (encInIdx >= 0) {
                        val encInBuf = encoder.getInputBuffer(encInIdx)!!
                        encInBuf.clear()
                        val remaining = pendingPcmBytes.size - pendingPcmOffset
                        val toCopy = minOf(remaining, encInBuf.remaining())
                        encInBuf.put(pendingPcmBytes, pendingPcmOffset, toCopy)
                        pendingPcmOffset += toCopy
                        val isFinalChunk = decoderDone && pendingPcmOffset >= pendingPcmBytes.size
                        val flags = if (isFinalChunk) MediaCodec.BUFFER_FLAG_END_OF_STREAM else 0
                        encoder.queueInputBuffer(encInIdx, 0, toCopy, pendingPcmPts, flags)
                        if (pendingPcmOffset >= pendingPcmBytes.size) {
                            pendingPcmBytes = null
                        }
                    }
                } else if (decoderDone) {
                    val encInIdx = encoder.dequeueInputBuffer(5_000)
                    if (encInIdx >= 0) {
                        encoder.queueInputBuffer(encInIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                    }
                }

                // Drain encoder into muxer
                while (true) {
                    val encOutIdx = encoder.dequeueOutputBuffer(encInfo, 5_000)
                    if (encOutIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                        if (!muxerStarted) {
                            muxerTrack = muxer.addTrack(encoder.outputFormat)
                            muxer.start()
                            muxerStarted = true
                        }
                    } else if (encOutIdx >= 0) {
                        val encodedBuf = encoder.getOutputBuffer(encOutIdx)!!
                        if ((encInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0 && encInfo.size > 0 && muxerStarted) {
                            encodedBuf.position(encInfo.offset)
                            encodedBuf.limit(encInfo.offset + encInfo.size)
                            muxer.writeSampleData(muxerTrack, encodedBuf, encInfo)
                        }
                        encoder.releaseOutputBuffer(encOutIdx, false)
                        if ((encInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                            encoderDone = true
                            break
                        }
                    } else {
                        break
                    }
                }
            }
        } finally {
            runCatching { decoder.stop() }
            runCatching { decoder.release() }
            runCatching { encoder.stop() }
            runCatching { encoder.release() }
            if (muxerStarted) runCatching { muxer.stop() }
            runCatching { muxer.release() }
        }
    }

    private fun findAudioTrackIndex(extractor: MediaExtractor): Int? {
        for (i in 0 until extractor.trackCount) {
            val format = extractor.getTrackFormat(i)
            val mime = format.getString(MediaFormat.KEY_MIME) ?: ""
            if (mime.startsWith("audio/")) return i
        }
        return null
    }

    private fun probeDuration(file: File): Long? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(file.absolutePath)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
        } catch (_: Exception) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun writeWavHeader(
        file: File,
        totalAudioLen: Long,
        sampleRate: Int,
        channels: Int,
        bitsPerSample: Int
    ) {
        val totalDataLen = totalAudioLen + 36
        val byteRate = sampleRate * channels * bitsPerSample / 8L
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray(Charsets.US_ASCII))
            putInt(totalDataLen.toInt())
            put("WAVE".toByteArray(Charsets.US_ASCII))
            put("fmt ".toByteArray(Charsets.US_ASCII))
            putInt(16) // PCM chunk size
            putShort(1.toShort()) // AudioFormat = 1 (PCM)
            putShort(channels.toShort())
            putInt(sampleRate)
            putInt(byteRate.toInt())
            putShort((channels * bitsPerSample / 8).toShort()) // Block align
            putShort(bitsPerSample.toShort())
            put("data".toByteArray(Charsets.US_ASCII))
            putInt(totalAudioLen.toInt())
        }.array()

        RandomAccessFile(file, "rw").use { raf ->
            raf.seek(0)
            raf.write(header)
        }
    }
}
