package vavi.sound.samppled.alac;

import java.io.File;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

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
}
