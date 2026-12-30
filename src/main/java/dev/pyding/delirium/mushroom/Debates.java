package dev.pyding.delirium.mushroom;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;

// Server thread only. Keep positions, never chunks or block entities, in the queue.
final class Debates {
    static final int LINE_TICKS=81;
    private static final int BUSY=5*LINE_TICKS+80+200;
    private static final Map<ServerLevel,Debates> LEVELS=new WeakHashMap<>();
    private final Map<Long,Lane> lanes=new HashMap<>();
    private long cleanup;

    private static final class Lane {
        final LinkedHashMap<BlockPos,Long> waiting=new LinkedHashMap<>();
        long until,seen;
        BlockPos speaker,partner;
    }

    static Debates in(ServerLevel level) {
        return LEVELS.computeIfAbsent(level,l->new Debates());
    }

    private Lane lane(BlockPos p) {
        return lanes.computeIfAbsent(ChunkPos.asLong(p),k->new Lane());
    }

    boolean ready(BlockPos p,long now) {
        if (now>=cleanup) {
            lanes.values().removeIf(l->now>=l.until && now-l.seen>120);
            cleanup=now+600;
        }
        var lane=lane(p);
        lane.seen=now;
        var queue=lane.waiting;
        queue.put(p,now);
        if (lane.until>now) return false;
        // Requests are refreshed every 40 ticks while a player is nearby.
        var turns=queue.entrySet().iterator();
        var first=turns.next();
        while (now-first.getValue()>60) {
            turns.remove();
            first=turns.next();
        }
        if (!first.getKey().equals(p) || busy(p,now)) return false;
        turns.remove();
        return true;
    }

    boolean busy(BlockPos p,long now) {
        int cx=p.getX()>>4, cz=p.getZ()>>4;
        for(int x=cx-1;x<=cx+1;x++) for(int z=cz-1;z<=cz+1;z++) {
            var lane=lanes.get(ChunkPos.asLong(x,z));
            if (lane!=null && now<lane.until && ((x==cx && z==cz) || lane.speaker.distSqr(p)<=256 || lane.partner.distSqr(p)<=256)) return true;
        }
        return false;
    }

    void reserve(BlockPos speaker,BlockPos partner,long now) {
        var lane=lane(speaker);
        lane.waiting.remove(speaker);
        lane.speaker=speaker;
        lane.partner=partner;
        lane.until=now+BUSY;
    }
}
