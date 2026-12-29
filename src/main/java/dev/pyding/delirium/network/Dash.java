package dev.pyding.delirium.network;

import dev.pyding.delirium.item.Hat;
import dev.pyding.delirium.mushroom.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.*;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

import static dev.pyding.delirium.MagicDelirium.*;

/** Sneak and jump to blink to where the player looks. */
public record Dash() implements CustomPacketPayload {
    private static final Type<Dash> TYPE=new Type<>(id("dash"));
    private static final String READY=ID+".dashAt";
    private static final int REACH=24, WALL=2;
    public static final int REST=80;
    @Override public Type<Dash> type() { return TYPE; }
    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToServer(TYPE,StreamCodec.<RegistryFriendlyByteBuf,Dash>unit(new Dash()),(msg,ctx) -> {
            if (ctx.player() instanceof ServerPlayer p) dash(p);
        });
    }

    public static boolean dash(ServerPlayer p) {
        var l=p.serverLevel();
        var data=p.getPersistentData();
        long now=l.getGameTime();
        if (!p.isAlive() || p.isSpectator() || p.isPassenger() || p.isFallFlying() || p.isSleeping() || p.hasEffect(SLEEP)
            || p.hasEffect(STUCK) || p.hasEffect(FROST) || Hat.worn(p)!=Kind.HICCUP || data.getLong(READY)>now) return false;
        var from=p.position();
        var eye=p.getEyePosition();
        var look=p.getLookAngle();
        Vec3 goal=null;
        int wall=0;
        var last=BlockPos.containing(eye);
        for (double d=.25;d<=REACH;d+=.25) {
            var at=eye.add(look.scale(d));
            var cell=BlockPos.containing(at);
            if (!l.isLoaded(cell)) break;
            if (!cell.equals(last)) {
                boolean solid=!l.getBlockState(cell).getCollisionShape(l,cell).isEmpty();
                // The hop crosses walls, but looking at the floor must not drop the player through it.
                if (solid && wall==0 && cell.getY()<last.getY()) break;
                // Count solid blocks in a row: a thicker wall stops the hop.
                wall=solid?wall+1:0;
                last=cell;
            }
            if (wall>WALL) break;
            if (d<2) continue;
            // Eyes land on the line of sight. Near the floor the whole body moves up to fit.
            for (double lift=0;lift<=1.75;lift+=.25) {
                var spot=at.add(0,lift-p.getEyeHeight(net.minecraft.world.entity.Pose.STANDING),0);
                if (wall==0 && Trails.fits(l,p,spot)) { goal=spot; break; }
            }
        }
        if (goal==null) return false;
        data.putLong(READY,now+REST);
        // The client reads this cooldown to know when the next hop is ready.
        p.getCooldowns().addCooldown(HAT.get(),REST);
        l.sendParticles(ParticleTypes.PORTAL,from.x,from.y+1,from.z,30,.3,.6,.3,.3);
        p.teleportTo(goal.x,goal.y,goal.z);
        p.resetFallDistance();
        l.sendParticles(motes(),goal.x,goal.y+1,goal.z,16,.3,.6,.3,.05);
        l.playSound(null,goal.x,goal.y,goal.z,SoundEvents.PLAYER_TELEPORT,SoundSource.PLAYERS,.7f,1.3f);
        return true;
    }
    private static net.minecraft.core.particles.SimpleParticleType motes() {
        return dev.pyding.delirium.effect.Flourish.motes.get(Kind.HICCUP).get();
    }
}
