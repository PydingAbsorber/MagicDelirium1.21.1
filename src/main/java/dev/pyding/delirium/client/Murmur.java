package dev.pyding.delirium.client;

import dev.pyding.delirium.mushroom.Kind;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.concurrent.CompletableFuture;
import javax.sound.sampled.AudioFormat;
import net.minecraft.Util;
import net.minecraft.client.resources.sounds.*;
import net.minecraft.client.sounds.*;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;

import static dev.pyding.delirium.MagicDelirium.*;

/** One spoken line of a mushroom. The music is computed on the fly, so the sound file named in sounds.json is never read. */
final class Murmur extends AbstractSoundInstance {
    private final Kind kind;
    private final String text;
    private final long seed;

    Murmur(BlockPos at,Kind kind,String text,long seed) {
        super(id("murmur"),SoundSource.VOICE,SoundInstance.createUnseededRandom());
        this.kind=kind;
        this.text=text;
        this.seed=seed;
        volume=.55f;
        x=at.getX()+.5;
        y=at.getY()+.5;
        z=at.getZ()+.5;
    }

    @Override public CompletableFuture<AudioStream> getStream(SoundBufferLibrary buffers,Sound sound,boolean looping) {
        return CompletableFuture.supplyAsync(() -> new Tape(Electrode.sing(kind,text,seed)),Util.backgroundExecutor());
    }

    private static final class Tape implements AudioStream {
        private static final AudioFormat FORMAT=new AudioFormat(Electrode.RATE,16,1,true,false);
        private final short[] pcm;
        private int at;

        Tape(short[] pcm) { this.pcm=pcm; }
        @Override public AudioFormat getFormat() { return FORMAT; }
        @Override public ByteBuffer read(int size) {
            int count=Math.min(size/2,pcm.length-at);
            if (count<=0) return null;
            var chunk=ByteBuffer.allocateDirect(count*2).order(ByteOrder.nativeOrder());
            chunk.asShortBuffer().put(pcm,at,count);
            at+=count;
            return chunk;
        }
        @Override public void close() {}
    }
}
