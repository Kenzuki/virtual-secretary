package com.worksphere.secretary.telephony.infrastructure.whisper;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;

/**
 * Converts raw mu-law 8kHz mono audio bytes (Twilio format) to WAV 16kHz PCM
 * suitable for Whisper transcription.
 * <p>
 * Conversion chain: mu-law 8kHz 8-bit mono → PCM 16-bit 8kHz → upsample 16kHz → WAV file bytes.
 */
public class MulawToWavConverter {

    private static final Logger logger = LoggerFactory.getLogger(MulawToWavConverter.class);

    private static final float SOURCE_SAMPLE_RATE = 8000.0f;
    private static final float TARGET_SAMPLE_RATE = 16000.0f;

    private static final AudioFormat MULAW_FORMAT = new AudioFormat(
            AudioFormat.Encoding.ULAW,
            SOURCE_SAMPLE_RATE,
            8,   // 8-bit
            1,   // mono
            1,   // frameSize = 1 byte
            SOURCE_SAMPLE_RATE,
            false
    );

    private static final AudioFormat PCM_8K_FORMAT = new AudioFormat(
            AudioFormat.Encoding.PCM_SIGNED,
            SOURCE_SAMPLE_RATE,
            16,  // 16-bit
            1,   // mono
            2,   // frameSize = 2 bytes
            SOURCE_SAMPLE_RATE,
            false
    );

    private static final AudioFormat PCM_16K_FORMAT = new AudioFormat(
            AudioFormat.Encoding.PCM_SIGNED,
            TARGET_SAMPLE_RATE,
            16,
            1,
            2,
            TARGET_SAMPLE_RATE,
            false
    );

    /**
     * Converts raw mu-law 8kHz mono bytes to raw PCM16 at 16kHz (no WAV header).
     * Suitable for streaming transports that send raw audio frames (e.g. WebSocket STT providers).
     *
     * @param mulawBytes raw mu-law audio data (no header)
     * @return raw PCM16 16kHz mono bytes (no WAV header)
     * @throws AudioConversionException if conversion fails
     */
    public byte[] mulawToPcm16(byte[] mulawBytes) {
        if (mulawBytes == null || mulawBytes.length == 0) {
            throw new AudioConversionException("Input mu-law data is empty");
        }

        try {
            // Step 1: Wrap raw mu-law bytes as AudioInputStream
            AudioInputStream mulawStream = new AudioInputStream(
                    new ByteArrayInputStream(mulawBytes),
                    MULAW_FORMAT,
                    mulawBytes.length
            );

            // Step 2: Decode mu-law to PCM 16-bit 8kHz
            if (!AudioSystem.isConversionSupported(PCM_8K_FORMAT, MULAW_FORMAT)) {
                throw new AudioConversionException("mu-law to PCM conversion not supported by AudioSystem");
            }
            AudioInputStream pcm8kStream = AudioSystem.getAudioInputStream(PCM_8K_FORMAT, mulawStream);

            // Step 3: Read PCM bytes and upsample 8kHz → 16kHz via linear interpolation
            // Always use manual upsample to ensure known frame length
            byte[] pcm8kBytes = readAllBytes(pcm8kStream);
            int sourceSampleCount = pcm8kBytes.length / 2;
            int targetSampleCount = sourceSampleCount * 2;
            byte[] pcm16kBytes = new byte[targetSampleCount * 2];

            for (int i = 0; i < sourceSampleCount; i++) {
                short sample = readSample16LE(pcm8kBytes, i);
                short nextSample = (i + 1 < sourceSampleCount)
                        ? readSample16LE(pcm8kBytes, i + 1)
                        : sample;

                writeSample16LE(pcm16kBytes, i * 2, sample);
                short interpolated = (short) ((sample + nextSample) / 2);
                writeSample16LE(pcm16kBytes, i * 2 + 1, interpolated);
            }

            return pcm16kBytes;

        } catch (AudioConversionException e) {
            throw e;
        } catch (IOException e) {
            throw new AudioConversionException("Failed to convert mu-law to PCM: " + e.getMessage(), e);
        }
    }

    /**
     * Converts raw mu-law 8kHz mono bytes to a WAV byte array at 16kHz PCM.
     *
     * @param mulawBytes raw mu-law audio data (no header)
     * @return WAV file bytes (with header) at 16kHz PCM 16-bit mono
     * @throws AudioConversionException if conversion fails
     */
    public byte[] mulawToWav(byte[] mulawBytes) {
        byte[] pcm16kBytes = mulawToPcm16(mulawBytes);

        try {
            int targetSampleCount = pcm16kBytes.length / 2;
            AudioInputStream pcm16kStream = new AudioInputStream(
                    new ByteArrayInputStream(pcm16kBytes),
                    PCM_16K_FORMAT,
                    targetSampleCount
            );

            // Step 4: Write as WAV
            ByteArrayOutputStream wavOut = new ByteArrayOutputStream();
            AudioSystem.write(pcm16kStream, javax.sound.sampled.AudioFileFormat.Type.WAVE, wavOut);

            byte[] result = wavOut.toByteArray();
            logger.debug("Converted {} mu-law bytes to {} WAV bytes (16kHz)", mulawBytes.length, result.length);
            return result;

        } catch (IOException e) {
            throw new AudioConversionException("Failed to write WAV: " + e.getMessage(), e);
        }
    }

    private short readSample16LE(byte[] data, int sampleIndex) {
        int byteIndex = sampleIndex * 2;
        if (byteIndex + 1 >= data.length) return 0;
        return (short) ((data[byteIndex] & 0xFF) | (data[byteIndex + 1] << 8));
    }

    private void writeSample16LE(byte[] data, int sampleIndex, short value) {
        int byteIndex = sampleIndex * 2;
        data[byteIndex] = (byte) (value & 0xFF);
        data[byteIndex + 1] = (byte) ((value >> 8) & 0xFF);
    }

    private byte[] readAllBytes(AudioInputStream stream) throws IOException {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        byte[] buffer = new byte[4096];
        int read;
        while ((read = stream.read(buffer)) != -1) {
            baos.write(buffer, 0, read);
        }
        return baos.toByteArray();
    }

    public static class AudioConversionException extends RuntimeException {
        public AudioConversionException(String message) {
            super(message);
        }

        public AudioConversionException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}
