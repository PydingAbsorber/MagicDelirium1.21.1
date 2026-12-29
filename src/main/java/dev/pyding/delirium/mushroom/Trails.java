package dev.pyding.delirium.mushroom;

import dev.pyding.delirium.item.Hat;
import dev.pyding.delirium.network.Paths;
import dev.pyding.delirium.worldgen.Habitat;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.*;
import net.minecraft.resources.*;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.network.PacketDistributor;

import static dev.pyding.delirium.MagicDelirium.*;

/** Every player's own list of hopping mushrooms. Saved with the world, not with the player. */
public final class Trails extends SavedData {
    public static final int LIMIT=32, REST=6000;
    private static final class Node {
        GlobalPos at;
        String name="",biome="";
        int number;
        boolean star;
        long ready;
    }
    private final Map<UUID,List<Node>> nodes=new HashMap<>();

    public static Trails of(ServerLevel l) {
        return l.getServer().overworld().getDataStorage().computeIfAbsent(new Factory<>(Trails::new,Trails::load),ID+"_trails");
    }
    private static Trails load(CompoundTag tag,HolderLookup.Provider registries) {
        var trails=new Trails();
        for (var entry:tag.getList("players",Tag.TAG_COMPOUND)) {
            var player=(CompoundTag)entry;
            var list=new ArrayList<Node>();
            for (var row:player.getList("nodes",Tag.TAG_COMPOUND)) {
                var t=(CompoundTag)row;
                var id=ResourceLocation.tryParse(t.getString("dim"));
                if (id==null) continue;
                var n=new Node();
                n.at=GlobalPos.of(ResourceKey.create(Registries.DIMENSION,id),BlockPos.of(t.getLong("pos")));
                n.name=t.getString("name");
                n.biome=t.getString("biome");
                n.number=t.getInt("number");
                n.star=t.getBoolean("star");
                n.ready=t.getLong("ready");
                list.add(n);
            }
            trails.nodes.put(player.getUUID("id"),list);
        }
        return trails;
    }
    @Override public CompoundTag save(CompoundTag tag,HolderLookup.Provider registries) {
        var players=new ListTag();
        nodes.forEach((id,list) -> {
            var rows=new ListTag();
            for (var n:list) {
                var t=new CompoundTag();
                t.putString("dim",n.at.dimension().location().toString());
                t.putLong("pos",n.at.pos().asLong());
                t.putString("name",n.name);
                t.putString("biome",n.biome);
                t.putInt("number",n.number);
                t.putBoolean("star",n.star);
                t.putLong("ready",n.ready);
                rows.add(t);
            }
            var player=new CompoundTag();
            player.putUUID("id",id);
            player.put("nodes",rows);
            players.add(player);
        });
        tag.put("players",players);
        return tag;
    }

    private Node find(UUID player,GlobalPos at) {
        for (var n:nodes.getOrDefault(player,List.of())) if (n.at.equals(at)) return n;
        return null;
    }

    void add(ServerLevel l,BlockPos p,ServerPlayer player,Mycelium root) {
        var list=nodes.computeIfAbsent(player.getUUID(),k -> new ArrayList<>());
        var at=GlobalPos.of(l.dimension(),p.immutable());
        list.removeIf(n -> n.at.equals(at));
        if (list.size()>=LIMIT) { player.displayClientMessage(tr("trail.full",LIMIT),true); return; }
        var n=new Node();
        n.at=at;
        n.biome=l.getBiome(p).unwrapKey().map(k -> k.location().toLanguageKey("biome")).orElse("");
        // The lowest free number, so names of the same biome never repeat.
        for (n.number=1;list.stream().anyMatch(o -> o.biome.equals(n.biome) && o.number==n.number);) n.number++;
        list.add(n);
        root.biome=n.biome;
        root.number=n.number;
        root.share();
        setDirty();
        player.displayClientMessage(tr("trail.added",Paths.name("",n.biome,n.number),list.size(),LIMIT),true);
    }
    void remove(UUID player,GlobalPos at) {
        var list=nodes.get(player);
        if (list!=null && list.removeIf(n -> n.at.equals(at))) setDirty();
    }

    public void show(ServerPlayer p,BlockPos here) {
        long now=p.serverLevel().getGameTime();
        var rows=nodes.getOrDefault(p.getUUID(),List.of()).stream()
            .map(n -> new Paths.Row(n.at,n.name,n.biome,n.number,n.star,(int)Math.max(0,n.ready-now))).toList();
        PacketDistributor.sendToPlayer(p,new Paths(here,rows));
    }

    /** Everything the list can ask for. The server trusts nothing but the player's identity. */
    public void act(ServerPlayer p,Paths.Act act) {
        var here=act.here();
        if (!usable(p,here)) return;
        var n=find(p.getUUID(),act.at());
        if (n==null) { show(p,here); return; }
        switch (act.what()) {
            case Paths.STAR -> n.star=!n.star;
            case Paths.NAME -> {
                n.name=net.minecraft.util.StringUtil.filterText(act.text()).strip();
                if (n.name.length()>Paths.LENGTH) n.name=n.name.substring(0,Paths.LENGTH);
                var level=p.server.getLevel(n.at.dimension());
                if (level!=null && level.isLoaded(n.at.pos()) && level.getBlockEntity(n.at.pos()) instanceof Mycelium root) {
                    root.label=n.name;
                    root.share();
                }
            }
            case Paths.GO -> { go(p,here,n); return; }
            default -> { return; }
        }
        setDirty();
        show(p,here);
    }
    private static boolean usable(ServerPlayer p,BlockPos here) {
        return p.isAlive() && !p.isSpectator() && Hat.worn(p)==Kind.HICCUP && p.distanceToSqr(here.getCenter())<=64
            && p.serverLevel().isLoaded(here) && p.serverLevel().getBlockState(here).is(Kind.HICCUP.cap());
    }

    private void go(ServerPlayer p,BlockPos here,Node n) {
        var l=p.serverLevel();
        long now=l.getGameTime();
        if (n.at.dimension()!=l.dimension() || n.at.pos().equals(here) || n.ready>now) { show(p,here); return; }
        l.getChunkAt(n.at.pos());
        if (!l.getBlockState(n.at.pos()).is(Kind.HICCUP.cap())) {
            remove(p.getUUID(),n.at);
            p.displayClientMessage(tr("trail.gone"),true);
            show(p,here);
            return;
        }
        var spot=landing(l,p,n.at.pos());
        if (spot==null) { p.displayClientMessage(tr("trail.blocked"),true); return; }
        n.ready=now+REST;
        setDirty();
        depart(l,p);
        p.stopRiding();
        p.teleportTo(l,spot.x,spot.y,spot.z,p.getYRot(),p.getXRot());
        p.resetFallDistance();
        depart(l,p);
        p.displayClientMessage(tr("trail.arrived",Paths.name(n.name,n.biome,n.number)),true);
    }
    private static void depart(ServerLevel l,Player p) {
        l.sendParticles(ParticleTypes.PORTAL,p.getX(),p.getY()+1,p.getZ(),50,.3,.7,.3,.4);
        l.playSound(null,p.getX(),p.getY(),p.getZ(),SoundEvents.PLAYER_TELEPORT,SoundSource.PLAYERS,1,1);
    }

    /** Beside the mushroom if possible, otherwise inside it: caps have no collision. */
    private static Vec3 landing(ServerLevel l,Player p,BlockPos at) {
        for (int y:new int[]{0,1,-1}) for (var side:Direction.Plane.HORIZONTAL) {
            var q=at.relative(side).above(y);
            if (!l.getBlockState(q.below()).isFaceSturdy(l,q.below(),Direction.UP) || !l.getFluidState(q).isEmpty()) continue;
            var spot=Vec3.atBottomCenterOf(q);
            if (fits(l,p,spot)) return spot;
        }
        var inside=Vec3.atBottomCenterOf(at);
        return fits(l,p,inside)?inside:null;
    }
    public static boolean fits(ServerLevel l,Player p,Vec3 spot) {
        var box=p.getDimensions(net.minecraft.world.entity.Pose.STANDING).makeBoundingBox(spot);
        return l.getWorldBorder().isWithinBounds(box) && l.noCollision(p,box.deflate(1e-4));
    }
}
