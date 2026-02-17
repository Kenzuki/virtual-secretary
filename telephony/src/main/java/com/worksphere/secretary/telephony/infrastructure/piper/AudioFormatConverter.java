package com.worksphere.secretary.telephony.infrastructure.piper;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.UnsupportedAudioFileException;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;

/**
 * Converts Piper's PCM WAV output to G.711 mu-law 8kHz for Twilio compatibility.
 * <p>
 * Conversion chain: source WAV → PCM 16-bit mono → resample 8kHz → mu-law encoding.
 */
public class AudioFormatConverter {

    private static final Logger logger = LoggerFactory.getLogger(AudioFormatConverter.class);

    private static final float TARGET_SAMPLE_RATE = 8000.0f;
    private static final int TARGET_SAMPLE_SIZE_BITS = 8;
    private static final int TARGET_CHANNELS = 1;

    /**
     * Target format: mu-law 8kHz mono (Twilio's expected format).
     */
    private static final AudioFormat MULAW_FORMAT = new AudioFormat(
            AudioFormat.Encoding.ULAW,
            TARGET_SAMPLE_RATE,
            TARGET_SAMPLE_SIZE_BITS,
            TARGET_CHANNELS,
            1, // frameSize = 1 byte for 8-bit mono
            TARGET_SAMPLE_RATE,
            false // little-endian
    );

    /**
     * Converts WAV bytes (from Piper) to mu-law 8kHz mono bytes for Twilio.
     *
     * @param wavBytes raw WAV file bytes from Piper
     * @return mu-law encoded audio bytes (no WAV header)
     * @throws AudioConversionException if conversion fails
     */
    public byte[] wavToMulaw(byte[] wavBytes) {
        try {
            AudioInputStream sourceStream = AudioSystem.getAudioInputStream(
                    new ByteArrayInputStream(wavBytes));

            AudioFormat sourceFormat = sourceStream.getFormat();
            logger.debug("Source WAV format: sampleRate={}, sampleSize={}, channels={}, encoding={}",
                    sourceFormat.getSampleRate(), sourceFormat.getSampleSizeInBits(),
                    sourceFormat.getChannels(), sourceFormat.getEncoding());

            // Step 1: Convert to PCM signed 16-bit mono at source sample rate (if not already)
            AudioInputStream pcmStream = ensurePcm16Mono(sourceStream, sourceFormat);

            // Step 2: Convert PCM to mu-law 8kHz
            AudioInputStream mulawStream = convertToMulaw(pcmStream);

            // Step 3: Read all bytes from the mu-law stream
            byte[] result = readAllBytes(mulawStream);

            logger.debug("Converted {} WAV bytes to {} mu-law bytes", wavBytes.length, result.length);
            return result;

        } catch (UnsupportedAudioFileException | IOException e) {
            throw new AudioConversionException("Failed to convert WAV to mu-law: " + e.getMessage(), e);
        }
    }

    private AudioInputStream ensurePcm16Mono(AudioInputStream source, AudioFormat sourceFormat) {
        if (sourceFormat.getEncoding() == AudioFormat.Encoding.PCM_SIGNED
                && sourceFormat.getSampleSizeInBits() == 16
                && sourceFormat.getChannels() == 1) {
            return source;
        }

        AudioFormat pcm16MonoFormat = new AudioFormat(
                AudioFormat.Encoding.PCM_SIGNED,
                sourceFormat.getSampleRate(),
                16,
                1,
                2, // frameSize = 2 bytes for 16-bit mono
                sourceFormat.getSampleRate(),
                false
        );

        if (!AudioSystem.isConversionSupported(pcm16MonoFormat, sourceFormat)) {
            throw new AudioConversionException(
                    "Conversion from " + sourceFormat + " to PCM 16-bit mono is not supported");
        }

        return AudioSystem.getAudioInputStream(pcm16MonoFormat, source);
    }

    private AudioInputStream convertToMulaw(AudioInputStream pcmStream) {
        AudioFormat pcmFormat = pcmStream.getFormat();

        // If source rate differs from 8kHz, first resample to 8kHz PCM, then convert to mu-law
        if (Math.abs(pcmFormat.getSampleRate() - TARGET_SAMPLE_RATE) > 0.1f) {
            // Intermediate: PCM 16-bit mono at 8kHz
            AudioFormat pcm8kFormat = new AudioFormat(
                    AudioFormat.Encoding.PCM_SIGNED,
                    TARGET_SAMPLE_RATE,
                    16,
                    1,
                    2,
                    TARGET_SAMPLE_RATE,
                    false
            );

            if (AudioSystem.isConversionSupported(pcm8kFormat, pcmFormat)) {
                pcmStream = AudioSystem.getAudioInputStream(pcm8kFormat, pcmStream);
            } else {
                // Fallback: manual resampling
                pcmStream = manualResample(pcmStream, pcmFormat);
            }
        }

        // Convert PCM 8kHz to mu-law
        if (!AudioSystem.isConversionSupported(MULAW_FORMAT, pcmStream.getFormat())) {
            throw new AudioConversionException(
                    "Conversion from " + pcmStream.getFormat() + " to mu-law is not supported");
        }

        return AudioSystem.getAudioInputStream(MULAW_FORMAT, pcmStream);
    }

    /**
     * Manual resampling from source rate to 8kHz using linear interpolation.
     */
    private AudioInputStream manualResample(AudioInputStream source, AudioFormat sourceFormat) {
        try {
            byte[] sourceBytes = readAllBytes(source);
            float sourceSampleRate = sourceFormat.getSampleRate();
            int sourceSampleCount = sourceBytes.length / 2; // 16-bit = 2 bytes per sample
            int targetSampleCount = (int) (sourceSampleCount * TARGET_SAMPLE_RATE / sourceSampleRate);

            byte[] targetBytes = new byte[targetSampleCount * 2];
            double ratio = sourceSampleRate / TARGET_SAMPLE_RATE;

            for (int i = 0; i < targetSampleCount; i++) {
                double srcIndex = i * ratio;
                int srcIndexInt = (int) srcIndex;
                double fraction = srcIndex - srcIndexInt;

                // Read source samples (little-endian 16-bit)
                short sample1 = readSample16LE(sourceBytes, srcIndexInt);
                short sample2 = (srcIndexInt + 1 < sourceSampleCount)
                        ? readSample16LE(sourceBytes, srcIndexInt + 1)
                        : sample1;

                // Linear interpolation
                short interpolated = (short) (sample1 + fraction * (sample2 - sample1));

                // Write target sample (little-endian 16-bit)
                targetBytes[i * 2] = (byte) (interpolated & 0xFF);
                targetBytes[i * 2 + 1] = (byte) ((interpolated >> 8) & 0xFF);
            }

            AudioFormat targetFormat = new AudioFormat(
                    AudioFormat.Encoding.PCM_SIGNED,
                    TARGET_SAMPLE_RATE, 16, 1, 2, TARGET_SAMPLE_RATE, false);

            return new AudioInputStream(
                    new ByteArrayInputStream(targetBytes),
                    targetFormat,
                    targetSampleCount);

        } catch (IOException e) {
            throw new AudioConversionException("Manual resampling failed: " + e.getMessage(), e);
        }
    }

    private short readSample16LE(byte[] data, int sampleIndex) {
        int byteIndex = sampleIndex * 2;
        if (byteIndex + 1 >= data.length) return 0;
        return (short) ((data[byteIndex] & 0xFF) | (data[byteIndex + 1] << 8));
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
