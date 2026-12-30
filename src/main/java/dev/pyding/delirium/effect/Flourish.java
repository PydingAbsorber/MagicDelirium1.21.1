package dev.pyding.delirium.effect;

import dev.pyding.delirium.brewing.Splash;
import dev.pyding.delirium.mushroom.Kind;
import java.util.*;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.*;
import net.minecraft.world.level.Level;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;

import static dev.pyding.delirium.MagicDelirium.*;

public final class Flourish {
    private static final DeferredRegister<SoundEvent> SOUNDS=DeferredRegister.create(Registries.SOUND_EVENT,ID);
    private static final DeferredRegister<ParticleType<?>> PARTICLES=DeferredRegister.create(Registries.PARTICLE_TYPE,ID);
    /** Every sound has two layers which play together. */
    private record Chord(Supplier<SoundEvent> top,Supplier<SoundEvent> bottom) {
        static Chord of(String name) { return new Chord(sound(name),sound(name+"_under")); }
        void play(Level level,double x,double y,double z,SoundSource source,float volume,float pitch) {
            level.playSound(null,x,y,z,top.get(),source,volume,pitch);
            level.playSound(null,x,y,z,bottom.get(),source,volume,pitch);
        }
    }
    private static final Map<Kind,Chord> effects=new EnumMap<>(Kind.class), potions=new EnumMap<>(Kind.class);
    public static final Map<Kind,Supplier<SimpleParticleType>> motes=new EnumMap<>(Kind.class);
    public static final Map<Kind,Supplier<SimpleParticleType>> splashes=new EnumMap<>(Kind.class);
    public static final Supplier<SoundEvent> OPEN=sound("journal_open"), POP=sound("wick_pop");

    private static Supplier<SoundEvent> sound(String name) {
        return SOUNDS.register(name,()->SoundEvent.createVariableRangeEvent(id(name)));
    }

    public static void register(IEventBus bus) {
        for (var k:Kind.values()) {
            effects.put(k,Chord.of(k.id()));
            potions.put(k,Chord.of("brew_"+k.id()));
            if (Splash.color(k)!=0) splashes.put(k,PARTICLES.register("splash_"+k.id(),()->new SimpleParticleType(false)));
            motes.put(k,PARTICLES.register(k.id(),()->new SimpleParticleType(false)));
        }
        SOUNDS.register(bus);
        PARTICLES.register(bus);
    }

    public static void impact(ServerLevel level,Kind kind,net.minecraft.world.phys.Vec3 at,double radius) {
        // One client-side animation per impact. A zero-count packet preserves radius in the X parameter.
        level.sendParticles(splashes.get(kind).get(),at.x,at.y+.08,at.z,0,radius,0,0,1);
        potion(level,kind,at);
    }

    public static void potion(Level level,Kind kind,net.minecraft.world.phys.Vec3 at) {
        potions.get(kind).play(level,at.x,at.y,at.z,SoundSource.PLAYERS,1,.96f+level.random.nextFloat()*.08f);
    }

    /** The voice of a mushroom's power, when a potion repeats it on a creature. */
    public static void echo(net.minecraft.world.entity.Entity e,Kind kind,float volume) {
        effects.get(kind).play(e.level(),e.getX(),e.getY(.5),e.getZ(),SoundSource.PLAYERS,volume,.95f+e.level().random.nextFloat()*.1f);
    }

    public static void sprinkle(ServerLevel level,BlockPos p,Kind k) {
        level.sendParticles(motes.get(k).get(),p.getX()+.5,p.getY()+.5,p.getZ()+.5,6,.22,.16,.22,.04);
    }

    public static void burst(ServerLevel level,BlockPos p,Kind k) {
        level.sendParticles(motes.get(k).get(),p.getX()+.5,p.getY()+.65,p.getZ()+.5,9,.22,.16,.22,.055);
        effects.get(k).play(level,p.getX()+.5,p.getY()+.5,p.getZ()+.5,SoundSource.BLOCKS,k==Kind.FUSE?4:1,.93f+level.random.nextFloat()*.14f);
    }
}
