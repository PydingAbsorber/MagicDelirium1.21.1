package dev.pyding.delirium.mushroom;

import dev.pyding.delirium.effect.Flourish;
import dev.pyding.delirium.worldgen.Habitat;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.player.Player;

import static dev.pyding.delirium.MagicDelirium.*;

/** The lift above an enhanced wind mushroom. Look up to rise and down to descend. Elytra carry its wind away with them. */
public final class Updraft {
    private static final int HEIGHT=30, WAKE=6;
    /** A minute of tailwind is about two kilometres of flight. */
    private static final int TAILWIND_TICKS=1200;

    public static void ride(Player p) {
        if (p.getAbilities().flying || p.isPassenger() || p.isInWaterOrBubble() || p.isInLava() || p.isSleeping() || p.hasEffect(SLEEP.get())) return;
        if (p.isFallFlying()) {
            if (p.level() instanceof ServerLevel l && p.tickCount%2==0) load(l,p);
            glide(p);
            return;
        }
        boolean up=p.getXRot()<-30, down=p.getXRot()>30;
        if (p.onGround() && !up) return;
        int above=height(p);
        if (above<0) return;
        p.resetFallDistance();
        var v=p.getDeltaMovement();
        double y=up?above>=HEIGHT?0:Math.min(.6,v.y+.14):down?Math.max(-.4,v.y):Math.max(0,v.y);
        // Near the mushroom an ordinary jump stays an ordinary jump.
        if (!up && !down && above<2) return;
        p.setDeltaMovement(v.x,y,v.z);
    }

    /** Blocks above the nearest lift below the player, or -1. */
    private static int height(Player p) {
        var feet=p.blockPosition();
        int best=-1;
        var q=new BlockPos.MutableBlockPos();
        for (int x=-1;x<=1;x++) for (int z=-1;z<=1;z++) for (int d=0;d<=HEIGHT;d++) {
            q.set(feet.getX()+x,feet.getY()-d,feet.getZ()+z);
            if (!p.level().isLoaded(q)) break;
            var state=p.level().getBlockState(q);
            if (state.is(Kind.PUFF.cap())) {
                if (state.getValue(Cap.AGE)==2 && p.level().getBlockEntity(q) instanceof Mycelium root && root.boosted() && root.friend(p)
                    && (best<0 || d<best)) best=d;
                break;
            }
            if (!state.getCollisionShape(p.level(),q).isEmpty()) break;
        }
        return best;
    }

    /** The same push as a firework rocket gives. Sneaking folds the wind away for a slow landing. */
    private static void glide(Player p) {
        if (!p.hasEffect(TAILWIND.get()) || p.isShiftKeyDown()) return;
        var look=p.getLookAngle();
        var v=p.getDeltaMovement();
        p.setDeltaMovement(v.add(look.scale(.1)).add(look.scale(1.5).subtract(v).scale(.5)));
        if (p.level() instanceof ServerLevel l && p.tickCount%3==0)
            l.sendParticles(Flourish.motes.get(Kind.PUFF).get(),p.getX(),p.getY()+.3,p.getZ(),2,.3,.2,.3,.02);
    }

    private static void load(ServerLevel l,Player p) {
        var wind=p.getEffect(TAILWIND.get());
        if (wind!=null && wind.getDuration()>TAILWIND_TICKS-20) return;
        for (var root:Habitat.around(l,p.blockPosition(),HEIGHT+WAKE)) {
            var at=root.getBlockPos();
            double dx=p.getX()-at.getX()-.5,dz=p.getZ()-at.getZ()-.5,dy=p.getY()-at.getY();
            if (!root.getBlockState().is(Kind.PUFF.cap()) || root.getBlockState().getValue(Cap.AGE)<2 || !root.boosted() || !root.friend(p)
                || dx*dx+dz*dz>WAKE*WAKE || dy<-3 || dy>HEIGHT) continue;
            p.addEffect(new MobEffectInstance(TAILWIND.get(),TAILWIND_TICKS));
            if (wind==null) Flourish.echo(p,Kind.PUFF,.6f);
            return;
        }
    }
}
