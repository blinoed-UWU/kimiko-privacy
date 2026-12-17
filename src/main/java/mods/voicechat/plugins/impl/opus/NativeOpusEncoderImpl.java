/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  de.maxhenkel.opus4j.OpusEncoder
 *  de.maxhenkel.opus4j.OpusEncoder$Application
 *  de.maxhenkel.opus4j.UnknownPlatformException
 */
package mods.voicechat.plugins.impl.opus;

import de.maxhenkel.opus4j.OpusEncoder;
import de.maxhenkel.opus4j.UnknownPlatformException;
import java.io.IOException;
import java.lang.ref.Cleaner;
import java.lang.ref.Reference;

public class NativeOpusEncoderImpl
implements mods.voicechat.api.opus.OpusEncoder {
    private static final Cleaner CLEANER = Cleaner.create();
    private final State state;
    private final Cleaner.Cleanable cleanable;

    public NativeOpusEncoderImpl(int sampleRate, int channels, OpusEncoder.Application application) throws IOException, UnknownPlatformException {
        OpusEncoder encoder = new OpusEncoder(sampleRate, channels, application);
        try {
            encoder.setMaxPacketLossPercentage(0.05f);
            this.state = new State(encoder);
            this.cleanable = CLEANER.register(this, this.state);
        } catch (Throwable t) {
            encoder.close();
            throw t;
        }
    }

    public void setMaxPayloadSize(int maxPayloadSize) {
        try {
            this.state.encoder.setMaxPayloadSize(maxPayloadSize);
        } finally {
            Reference.reachabilityFence(this);
        }
    }

    @Override
    public byte[] encode(short[] rawAudio) {
        try {
            return this.state.encoder.encode(rawAudio);
        } finally {
            Reference.reachabilityFence(this);
        }
    }

    @Override
    public void resetState() {
        try {
            this.state.encoder.resetState();
        } finally {
            Reference.reachabilityFence(this);
        }
    }

    @Override
    public boolean isClosed() {
        try {
            return this.state.encoder.isClosed();
        } finally {
            Reference.reachabilityFence(this);
        }
    }

    @Override
    public void close() {
        this.cleanable.clean();
    }

    private static final class State
    implements Runnable {
        private final OpusEncoder encoder;

        private State(OpusEncoder encoder) {
            this.encoder = encoder;
        }

        @Override
        public void run() {
            this.encoder.close();
        }
    }
}

