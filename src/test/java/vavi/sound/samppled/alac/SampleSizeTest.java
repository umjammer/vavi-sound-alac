package vavi.sound.samppled.alac;

import java.io.File;
import java.util.zip.CRC32;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertEquals;


/**
 * Checks decoded samples, nothing is played.
 * alac24.m4a is a second of sine waves, left: 440Hz, amplitude 0.4, right: 660Hz, amplitude 0.3.
 */
class SampleSizeTest {

    static final File file = new File("src/test/resources/alac24.m4a");

    static void check(AudioInputStream pcm, int bits) throws Exception {
        AudioFormat format = pcm.getFormat();
        assertEquals(bits, format.getSampleSizeInBits());
        assertEquals(bits / 8 * 2, format.getFrameSize());
        byte[] data = pcm.readAllBytes();
        assertEquals(44100, data.length / format.getFrameSize());
        assertEquals(0.4, amplitude(data, bits / 8, 0, 440), 0.001);
        assertEquals(0.3, amplitude(data, bits / 8, 1, 660), 0.001);
        assertEquals(0, amplitude(data, bits / 8, 0, 660), 0.001);
    }

    static double amplitude(byte[] data, int bytes, int channel, double frequency) {
        double re = 0;
        double im = 0;
        for (int i = 0; i < 44100; i++) {
            int p = (i * 2 + channel) * bytes;
            // the upper 16 bits, little endian
            double v = (short) (data[p + bytes - 1] << 8 | data[p + bytes - 2] & 0xff) / 32768.;
            re += v * Math.cos(2 * Math.PI * frequency * i / 44100);
            im += v * Math.sin(2 * Math.PI * frequency * i / 44100);
        }
        return 2 * Math.hypot(re, im) / 44100;
    }

    @Test
    @DisplayName("24bit as it is")
    void test24() throws Exception {
        try (AudioInputStream in = AudioSystem.getAudioInputStream(file)) {
            assertEquals(24, in.getFormat().getSampleSizeInBits());
            check(AudioSystem.getAudioInputStream(AudioFormat.Encoding.PCM_SIGNED, in), 24);
        }
    }

    @Test
    @DisplayName("24bit to 16bit")
    void test24to16() throws Exception {
        try (AudioInputStream in = AudioSystem.getAudioInputStream(file)) {
            check(AudioSystem.getAudioInputStream(new AudioFormat(44100, 16, 2, true, false), in), 16);
        }
    }

    /**
     * Those are sine waves (compressed) followed by noise (not compressed), encoded by "afconvert -d alac/2" (20bit)
     * and "alac/4" (32bit), crc32 are of the original samples. 20bit is left-justified in 24bit.
     */
    @ParameterizedTest
    @CsvSource({
            "alac20, 24, b6e08045, f5867c64",
            "alac20mono, 24, fa48685a, 7cf924ab",
            "alac32, 32, 9c4f943f, 662db0b9"
    })
    @DisplayName("20bit and 32bit are lossless")
    void lossless(String name, int bits, String crc, String crc16) throws Exception {
        File file = new File("src/test/resources", name + ".m4a");
        try (AudioInputStream in = AudioSystem.getAudioInputStream(file)) {
            AudioInputStream pcm = AudioSystem.getAudioInputStream(AudioFormat.Encoding.PCM_SIGNED, in);
            assertEquals(bits, pcm.getFormat().getSampleSizeInBits());
            assertEquals(crc, crc(pcm));
        }
        try (AudioInputStream in = AudioSystem.getAudioInputStream(file)) {
            AudioFormat format = new AudioFormat(44100, 16, in.getFormat().getChannels(), true, false);
            assertEquals(crc16, crc(AudioSystem.getAudioInputStream(format, in)));
        }
    }

    static String crc(AudioInputStream pcm) throws Exception {
        CRC32 crc = new CRC32();
        crc.update(pcm.readAllBytes());
        return "%08x".formatted(crc.getValue());
    }
}
