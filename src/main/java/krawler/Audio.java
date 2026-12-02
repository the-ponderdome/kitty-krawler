package krawler;

import java.util.Random;
import org.teavm.jso.JSBody;
import org.teavm.jso.typedarrays.Float32Array;
import org.teavm.jso.webaudio.AudioBuffer;
import org.teavm.jso.webaudio.AudioBufferSourceNode;
import org.teavm.jso.webaudio.AudioContext;
import org.teavm.jso.webaudio.AudioNode;
import org.teavm.jso.webaudio.AudioParam;
import org.teavm.jso.webaudio.BiquadFilterNode;
import org.teavm.jso.webaudio.GainNode;
import org.teavm.jso.webaudio.OscillatorNode;

/**
 * Sound effects synthesized with Web Audio: little oscillator blips and filtered noise bursts,
 * no sound files. Browsers allow sound only after a key or click, so unlock() runs on each.
 */
final class Audio {
    private AudioContext ctx;
    private GainNode master;
    private AudioBuffer noise;
    private boolean failed;
    boolean muted;

    @JSBody(script = "var C = window.AudioContext || window.webkitAudioContext; return C ? new C() : null;")
    private static native AudioContext newContext();

    void unlock() {
        if (failed) {
            return;
        }
        try {
            if (ctx == null) {
                ctx = newContext();
                if (ctx == null) {
                    failed = true;
                    return;
                }
                master = ctx.createGain();
                master.getGain().setValue(0.5f);
                master.connect(ctx.getDestination());
                int rate = (int) ctx.getSampleRate();
                noise = ctx.createBuffer(1, rate, rate);
                Float32Array data = noise.getChannelData(0);
                Random random = new Random(3);
                for (int i = 0; i < rate; i++) {
                    data.set(i, (float) (random.nextDouble() * 2 - 1));
                }
            }
            if (!"running".equals(ctx.getState())) {
                ctx.resume();
            }
        } catch (Throwable e) {
            failed = true;
        }
    }

    void toggleMute() {
        muted = !muted;
        if (master != null) {
            master.getGain().setValue(muted ? 0f : 0.5f);
        }
    }

    void play(Sfx sfx) {
        if (ctx == null || failed || !"running".equals(ctx.getState())) {
            return;
        }
        double t = ctx.getCurrentTime() + 0.005;
        switch (sfx) {
            case JUMP -> tone("square", 260, 520, t, 0.09, 0.07);
            case LAND -> hiss("lowpass", 500, t, 0.07, 0.25);
            case CLAW -> {
                hiss("highpass", 2500, t, 0.08, 0.22);
                tone("sawtooth", 900, 300, t, 0.06, 0.04);
            }
            case HIT -> tone("square", 220, 70, t, 0.08, 0.09);
            case HURT -> {
                tone("sawtooth", 420, 110, t, 0.25, 0.12);
                hiss("bandpass", 900, t, 0.12, 0.2);
            }
            case STOMP -> tone("square", 520, 120, t, 0.1, 0.09);
            case GOLD -> {
                tone("square", 1320, 1320, t, 0.05, 0.05);
                tone("square", 1760, 1760, t + 0.05, 0.08, 0.05);
            }
            case GEM -> {
                tone("triangle", 880, 880, t, 0.06, 0.12);
                tone("triangle", 1320, 1320, t + 0.06, 0.06, 0.12);
                tone("triangle", 1760, 1760, t + 0.12, 0.12, 0.12);
            }
            case THROW -> hiss("bandpass", 1100, t, 0.09, 0.25);
            case BOOM -> {
                hiss("lowpass", 700, t, 0.7, 1.0);
                tone("sine", 110, 28, t, 0.6, 0.5);
            }
            case ROPE -> tone("triangle", 260, 900, t, 0.22, 0.12);
            case ARROW -> {
                hiss("highpass", 3200, t, 0.12, 0.3);
                tone("sawtooth", 1400, 500, t, 0.1, 0.04);
            }
            case BREAK -> hiss("bandpass", 1600, t, 0.16, 0.45);
            case DEATH -> {
                tone("square", 440, 330, t, 0.18, 0.1);
                tone("square", 330, 220, t + 0.18, 0.18, 0.1);
                tone("square", 220, 60, t + 0.36, 0.5, 0.1);
            }
            case DOOR -> {
                tone("triangle", 392, 392, t, 0.1, 0.12);
                tone("triangle", 523, 523, t + 0.1, 0.1, 0.12);
                tone("triangle", 784, 784, t + 0.2, 0.25, 0.12);
            }
            case STUN -> {
                tone("triangle", 1200, 900, t, 0.15, 0.06);
                tone("triangle", 1300, 1000, t + 0.15, 0.15, 0.06);
            }
            case SELECT -> tone("square", 880, 880, t, 0.05, 0.05);
            case START -> {
                tone("square", 440, 440, t, 0.07, 0.06);
                tone("square", 660, 660, t + 0.07, 0.07, 0.06);
                tone("square", 880, 880, t + 0.14, 0.12, 0.06);
            }
            case SQUEAK -> tone("sine", 2300, 2900, t, 0.06, 0.03);
            case FLAP -> hiss("bandpass", 600, t, 0.12, 0.18);
            case LEDGE -> hiss("lowpass", 1200, t, 0.04, 0.15);
            case ROCK -> hiss("lowpass", 300, t, 0.35, 0.35);
            case CHEST -> {
                hiss("lowpass", 900, t, 0.08, 0.3);
                tone("triangle", 523, 523, t + 0.05, 0.08, 0.1);
                tone("triangle", 784, 784, t + 0.12, 0.14, 0.1);
            }
            case ITEM -> {
                tone("square", 660, 660, t, 0.07, 0.06);
                tone("square", 880, 880, t + 0.07, 0.07, 0.06);
                tone("square", 1320, 1320, t + 0.14, 0.18, 0.06);
            }
            case NOPE -> tone("square", 180, 140, t, 0.14, 0.07);
            case LEVEL -> {
                tone("triangle", 523, 523, t, 0.08, 0.12);
                tone("triangle", 659, 659, t + 0.08, 0.08, 0.12);
                tone("triangle", 784, 784, t + 0.16, 0.08, 0.12);
                tone("triangle", 1047, 1047, t + 0.24, 0.25, 0.12);
            }
            case WAKE -> {
                tone("sawtooth", 110, 220, t, 0.6, 0.08);
                tone("triangle", 220, 440, t + 0.1, 0.6, 0.08);
            }
            case ZAP -> {
                hiss("highpass", 4000, t, 0.06, 0.15);
                tone("square", 1800, 600, t, 0.06, 0.03);
            }
            case CHARGED -> {
                tone("triangle", 392, 392, t, 0.12, 0.12);
                tone("triangle", 523, 523, t + 0.12, 0.12, 0.12);
                tone("triangle", 659, 659, t + 0.24, 0.12, 0.12);
                tone("triangle", 784, 784, t + 0.36, 0.4, 0.12);
            }
            case ROAR -> {
                tone("sawtooth", 140, 60, t, 0.7, 0.14);
                hiss("lowpass", 400, t, 0.6, 0.3);
            }
            case BARK -> {
                tone("square", 320, 160, t, 0.09, 0.1);
                tone("square", 300, 150, t + 0.12, 0.1, 0.1);
            }
            case SPAWN -> hiss("bandpass", 500, t, 0.25, 0.12);
            case BLOCK -> tone("triangle", 1500, 1500, t, 0.05, 0.08);
            case LIFE -> {
                tone("sine", 440, 880, t, 0.3, 0.15);
                tone("sine", 660, 1320, t + 0.15, 0.4, 0.12);
            }
            default -> { }
        }
    }

    /** A blip that slides from one pitch to another and fades out. */
    private void tone(String type, double from, double to, double at, double length, double volume) {
        OscillatorNode osc = ctx.createOscillator();
        osc.setType(type);
        AudioParam freq = osc.getFrequency();
        freq.setValueAtTime((float) from, at);
        freq.exponentialRampToValueAtTime((float) Math.max(20, to), at + length);
        osc.connect(envelope(at, length, volume));
        osc.start(at);
        osc.stop(at + length + 0.02);
    }

    /** A burst of filtered noise. */
    private void hiss(String type, double cutoff, double at, double length, double volume) {
        AudioBufferSourceNode src = ctx.createBufferSource();
        src.setBuffer(noise);
        BiquadFilterNode filter = ctx.createBiquadFilter();
        filter.setType(type);
        filter.getFrequency().setValue((float) cutoff);
        src.connect(filter);
        filter.connect(envelope(at, length, volume));
        src.start(at, Math.random() * 0.5);
        src.stop(at + length + 0.02);
    }

    private AudioNode envelope(double at, double length, double volume) {
        GainNode gain = ctx.createGain();
        AudioParam level = gain.getGain();
        level.setValueAtTime(0.0001f, at);
        level.exponentialRampToValueAtTime((float) volume, at + 0.005);
        level.exponentialRampToValueAtTime(0.0001f, at + length);
        gain.connect(master);
        return gain;
    }
}
