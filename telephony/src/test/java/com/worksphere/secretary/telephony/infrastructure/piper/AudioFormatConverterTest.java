package com.worksphere.secretary.telephony.infrastructure.piper;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import javax.sound.sampled.AudioFileFormat;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("Audio Format Converter Tests")
class AudioFormatConverterTest {

    private AudioFormatConverter converter;

    @BeforeEach
    void setUp() {
        converter = new AudioFormatConverter();
    }

    @Test
    @DisplayName("Converts PCM 16-bit 22050Hz mono WAV to mulaw 8kHz")
    void shouldConvertPcm22050ToMulaw() throws Exception {
        byte[] wavBytes = generateWavBytes(22050.0f, 16, 1);

        byte[] mulawBytes = converter.wavToMulaw(wavBytes);

        assertThat(mulawBytes).isNotEmpty();
        // Output should be roughly: (sampleCount * 8000 / 22050) bytes
        // Input: 1000 samples at 22050Hz → ~362 samples at 8000Hz → 362 bytes mulaw
        assertThat(mulawBytes.length).isGreaterThan(0);
    }

    @Test
    @DisplayName("Converts PCM 16-bit 16000Hz mono WAV to mulaw 8kHz")
    void shouldConvertPcm16000ToMulaw() throws Exception {
        byte[] wavBytes = generateWavBytes(16000.0f, 16, 1);

        byte[] mulawBytes = converter.wavToMulaw(wavBytes);

        assertThat(mulawBytes).isNotEmpty();
    }

    @Test
    @DisplayName("Converts PCM 16-bit 8000Hz mono WAV to mulaw (no resampling needed)")
    void shouldConvertPcm8000ToMulaw() throws Exception {
        byte[] wavBytes = generateWavBytes(8000.0f, 16, 1);

        byte[] mulawBytes = converter.wavToMulaw(wavBytes);

        assertThat(mulawBytes).isNotEmpty();
        // At 8kHz, 1000 PCM samples → 1000 mulaw bytes (1:1 sample mapping)
        assertThat(mulawBytes.length).isEqualTo(1000);
    }

    @Test
    @DisplayName("Throws AudioConversionException for invalid WAV data")
    void shouldThrowAudioConversionExceptionForInvalidWavData() {
        byte[] invalidData = "not a wav file".getBytes();

        assertThatThrownBy(() -> converter.wavToMulaw(invalidData))
                .isInstanceOf(AudioFormatConverter.AudioConversionException.class);
    }

    @Test
    @DisplayName("Output is 8-bit mulaw encoded data with expected size ratio")
    void shouldProduceMulawEncodedOutputWithExpectedSizeRatio() throws Exception {
        byte[] wavBytes = generateWavBytes(16000.0f, 16, 1);

        byte[] mulawBytes = converter.wavToMulaw(wavBytes);

        // 1000 samples at 16kHz → ~500 samples at 8kHz → ~500 bytes mulaw
        // Allow small rounding variance from resampling
        assertThat(mulawBytes.length).isBetween(490, 510);
    }

    /**
     * Generates a valid WAV file with a sine wave tone.
     */
    private byte[] generateWavBytes(float sampleRate, int sampleSizeInBits, int channels) throws Exception {
        int sampleCount = 1000;
        int bytesPerSample = sampleSizeInBits / 8;
        byte[] pcmData = new byte[sampleCount * bytesPerSample * channels];

        // Generate a 440Hz sine wave
        for (int i = 0; i < sampleCount; i++) {
            double angle = 2.0 * Math.PI * 440.0 * i / sampleRate;
            short sample = (short) (Short.MAX_VALUE * 0.5 * Math.sin(angle));

            for (int ch = 0; ch < channels; ch++) {
                int offset = (i * channels + ch) * bytesPerSample;
                // Little-endian 16-bit
                pcmData[offset] = (byte) (sample & 0xFF);
                pcmData[offset + 1] = (byte) ((sample >> 8) & 0xFF);
            }
        }

        AudioFormat format = new AudioFormat(
                AudioFormat.Encoding.PCM_SIGNED,
                sampleRate,
                sampleSizeInBits,
                channels,
                bytesPerSample * channels,
                sampleRate,
                false
        );

        AudioInputStream ais = new AudioInputStream(
                new ByteArrayInputStream(pcmData),
                format,
                sampleCount
        );

        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        AudioSystem.write(ais, AudioFileFormat.Type.WAVE, baos);
        return baos.toByteArray();
    }
}
