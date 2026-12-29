package dev.pyding.delirium.mushroom;

import dev.pyding.delirium.worldgen.Habitat;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.item.*;

import static dev.pyding.delirium.MagicDelirium.*;

/** The lift above an enhanced wind mushroom. Look up to rise and down to descend. */
public final class Updraft {
    private static final int HEIGHT=30, WAKE=6;
    private static final String BOOST=ID+".draftAt";

    public static void ride(Player p) {
        if (p.getAbilities().flying || p.isPassenger() || p.isInWaterOrBubble() || p.isInLava() || p.isSleeping() || p.hasEffect(SLEEP)) return;
        if (p.isFallFlying()) {
            if (p.level() instanceof ServerLevel l && p.tickCount%2==0) boost(l,p);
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

    private static void boost(ServerLevel l,Player p) {
        var data=p.getPersistentData();
        if (data.getLong(BOOST)>l.getGameTime()) return;
        for (var root:Habitat.around(l,p.blockPosition(),HEIGHT+WAKE)) {
            var at=root.getBlockPos();
            double dx=p.getX()-at.getX()-.5,dz=p.getZ()-at.getZ()-.5,dy=p.getY()-at.getY();
            if (!root.getBlockState().is(Kind.PUFF.cap()) || !root.boosted() || dx*dx+dz*dz>WAKE*WAKE || dy<-3 || dy>HEIGHT) continue;
            data.putLong(BOOST,l.getGameTime()+40);
            l.addFreshEntity(new FireworkRocketEntity(l,new ItemStack(Items.FIREWORK_ROCKET),p));
            return;
        }
    }
}
