package com.worksphere.secretary.telephony.infrastructure.whisper;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.UnsupportedAudioFileException;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Arrays;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("MulawToWavConverter - mu-law to WAV conversion")
class MulawToWavConverterTest {

    private MulawToWavConverter converter;

    @BeforeEach
    void setUp() {
        converter = new MulawToWavConverter();
    }

    @Test
    @DisplayName("Should convert valid mu-law bytes to WAV with correct header")
    void shouldConvertValidMulawToWav() throws UnsupportedAudioFileException, IOException {
        // Given: 800 mu-law samples = 100ms at 8kHz
        byte[] mulawBytes = generateMulawSilence(800);

        // When
        byte[] wavBytes = converter.mulawToWav(mulawBytes);

        // Then: Should have WAV header (RIFF)
        assertThat(wavBytes).isNotEmpty();
        assertThat(wavBytes[0]).isEqualTo((byte) 'R');
        assertThat(wavBytes[1]).isEqualTo((byte) 'I');
        assertThat(wavBytes[2]).isEqualTo((byte) 'F');
        assertThat(wavBytes[3]).isEqualTo((byte) 'F');

        // Verify WAV format is 16kHz PCM
        AudioInputStream ais = AudioSystem.getAudioInputStream(new ByteArrayInputStream(wavBytes));
        AudioFormat format = ais.getFormat();
        assertThat(format.getSampleRate()).isEqualTo(16000.0f);
        assertThat(format.getSampleSizeInBits()).isEqualTo(16);
        assertThat(format.getChannels()).isEqualTo(1);
        assertThat(format.getEncoding()).isEqualTo(AudioFormat.Encoding.PCM_SIGNED);
    }

    @Test
    @DisplayName("Should produce output larger than input due to upsampling and PCM expansion")
    void shouldProduceLargerOutput() {
        // Given: 400 mu-law samples (50ms at 8kHz)
        byte[] mulawBytes = generateMulawSilence(400);

        // When
        byte[] wavBytes = converter.mulawToWav(mulawBytes);

        // Then: WAV output should be larger (8-bit mulaw → 16-bit PCM + 2x upsample + WAV header)
        // 400 mulaw bytes → 400 PCM 16-bit samples (800 bytes) → 800 samples at 16kHz (1600 bytes) + 44 WAV header
        assertThat(wavBytes.length).isGreaterThan(mulawBytes.length);
    }

    @Test
    @DisplayName("Should throw on null input")
    void shouldThrowOnNullInput() {
        assertThatThrownBy(() -> converter.mulawToWav(null))
                .isInstanceOf(MulawToWavConverter.AudioConversionException.class)
                .hasMessageContaining("empty");
    }

    @Test
    @DisplayName("Should throw on empty input")
    void shouldThrowOnEmptyInput() {
        assertThatThrownBy(() -> converter.mulawToWav(new byte[0]))
                .isInstanceOf(MulawToWavConverter.AudioConversionException.class)
                .hasMessageContaining("empty");
    }

    @Test
    @DisplayName("Should handle small input (single Twilio chunk)")
    void shouldHandleSmallInput() {
        // Given: 160 bytes = one Twilio chunk (20ms at 8kHz)
        byte[] mulawBytes = generateMulawSilence(160);

        // When
        byte[] wavBytes = converter.mulawToWav(mulawBytes);

        // Then
        assertThat(wavBytes).isNotEmpty();
        assertThat(wavBytes[0]).isEqualTo((byte) 'R'); // Valid WAV header
    }

    /**
     * Generate mu-law "silence" bytes (0xFF is mu-law silence / near-zero amplitude).
     */
    private byte[] generateMulawSilence(int samples) {
        byte[] data = new byte[samples];
        // mu-law silence
        Arrays.fill(data, (byte) 0xFF);
        return data;
    }
}
