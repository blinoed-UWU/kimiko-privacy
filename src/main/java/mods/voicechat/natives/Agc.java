/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  de.maxhenkel.speex4j.AutomaticGainControl
 *  de.maxhenkel.speex4j.UnknownPlatformException
 */
package mods.voicechat.natives;

import de.maxhenkel.speex4j.AutomaticGainControl;
import de.maxhenkel.speex4j.UnknownPlatformException;
import java.io.IOException;
import java.lang.ref.Cleaner;
import java.lang.ref.Reference;

public class Agc
implements AutoCloseable {
    private static final Cleaner CLEANER = Cleaner.create();
    private final State state;
    private final Cleaner.Cleanable cleanable;

    public Agc(int frameSize, int sampleRate) throws IOException, UnknownPlatformException {
        AutomaticGainControl agc = new AutomaticGainControl(frameSize, sampleRate);
        this.state = new State(agc);
        this.cleanable = CLEANER.register(this, this.state);
    }

    public void setTarget(int target) {
        try {
            this.state.agc.setTarget(target);
        } finally {
            Reference.reachabilityFence(this);
        }
    }

    public int getTarget() {
        try {
            return this.state.agc.getTarget();
        } finally {
            Reference.reachabilityFence(this);
        }
    }

    public void setMaxGain(int maxGain) {
        try {
            this.state.agc.setMaxGain(maxGain);
        } finally {
            Reference.reachabilityFence(this);
        }
    }

    public int getMaxGain() {
        try {
            return this.state.agc.getMaxGain();
        } finally {
            Reference.reachabilityFence(this);
        }
    }

    public void setIncrement(int increment) {
        try {
            this.state.agc.setIncrement(increment);
        } finally {
            Reference.reachabilityFence(this);
        }
    }

    public int getIncrement() {
        try {
            return this.state.agc.getIncrement();
        } finally {
            Reference.reachabilityFence(this);
        }
    }

    public void setDecrement(int decrement) {
        try {
            this.state.agc.setDecrement(decrement);
        } finally {
            Reference.reachabilityFence(this);
        }
    }

    public int getDecrement() {
        try {
            return this.state.agc.getDecrement();
        } finally {
            Reference.reachabilityFence(this);
        }
    }

    public void setVadProbStart(int probStart) {
        try {
            this.state.agc.setVadProbStart(probStart);
        } finally {
            Reference.reachabilityFence(this);
        }
    }

    public int getVadProbStart() {
        try {
            return this.state.agc.getVadProbStart();
        } finally {
            Reference.reachabilityFence(this);
        }
    }

    public void setVadProbContinue(int probContinue) {
        try {
            this.state.agc.setVadProbContinue(probContinue);
        } finally {
            Reference.reachabilityFence(this);
        }
    }

    public int getVadProbContinue() {
        try {
            return this.state.agc.getVadProbContinue();
        } finally {
            Reference.reachabilityFence(this);
        }
    }

    public boolean agc(short[] input) {
        try {
            return this.state.agc.agc(input);
        } finally {
            Reference.reachabilityFence(this);
        }
    }

    @Override
    public void close() {
        this.cleanable.clean();
    }

    public boolean isClosed() {
        try {
            return this.state.agc.isClosed();
        } finally {
            Reference.reachabilityFence(this);
        }
    }

    private static final class State
    implements Runnable {
        private final AutomaticGainControl agc;

        private State(AutomaticGainControl agc) {
            this.agc = agc;
        }

        @Override
        public void run() {
            this.agc.close();
        }
    }
}

