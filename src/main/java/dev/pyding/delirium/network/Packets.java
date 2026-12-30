package dev.pyding.delirium.network;

import dev.pyding.delirium.MagicDelirium;
import dev.pyding.delirium.client.Inbox;
import dev.pyding.delirium.item.Belt;
import dev.pyding.delirium.mushroom.Trails;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.network.*;
import net.minecraftforge.network.simple.SimpleChannel;

public final class Packets {
    private static final String VERSION="2";
    public static final SimpleChannel CHANNEL=NetworkRegistry.newSimpleChannel(
        MagicDelirium.id("main"),()->VERSION,VERSION::equals,VERSION::equals);

    public static void send(ServerPlayer p,Object message) { CHANNEL.send(PacketDistributor.PLAYER.with(()->p),message); }
    static void around(Entity e,Object message) { CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(()->e),message); }

    public static void register() {
        CHANNEL.messageBuilder(Lift.class,0,NetworkDirection.PLAY_TO_SERVER)
            .encoder((m,b)->b.writeBoolean(m.forward())).decoder(b->new Lift(b.readBoolean()))
            .consumerMainThread((m,c)->m.again(c.get().getSender())).add();
        CHANNEL.messageBuilder(Belt.Cycle.class,1,NetworkDirection.PLAY_TO_SERVER)
            .encoder((m,b)->b.writeBoolean(m.forward())).decoder(b->new Belt.Cycle(b.readBoolean()))
            .consumerMainThread((m,c)->m.handle(c.get().getSender())).add();
        CHANNEL.messageBuilder(Whisper.class,2,NetworkDirection.PLAY_TO_CLIENT)
            .encoder((m,b)->b.writeBlockPos(m.pos()).writeUtf(m.key()))
            .decoder(b->new Whisper(b.readBlockPos(),b.readUtf()))
            .consumerMainThread((m,c)->Inbox.whisper(m)).add();
        CHANNEL.messageBuilder(Mark.class,3,NetworkDirection.PLAY_TO_CLIENT)
            .encoder((m,b)->b.writeVarInt(m.entity()).writeVarInt(m.mask()))
            .decoder(b->new Mark(b.readVarInt(),b.readVarInt()))
            .consumerMainThread((m,c)->Inbox.mark(m)).add();
        CHANNEL.messageBuilder(Dash.class,4,NetworkDirection.PLAY_TO_SERVER)
            .encoder((m,b)->{}).decoder(b->new Dash())
            .consumerMainThread((m,c)->Dash.dash(c.get().getSender())).add();
        CHANNEL.messageBuilder(Decant.class,5,NetworkDirection.PLAY_TO_SERVER)
            .encoder((m,b)->b.writeBlockPos(m.kettle()).writeVarInt(m.from()).writeVarInt(m.to()))
            .decoder(b->new Decant(b.readBlockPos(),b.readVarInt(),b.readVarInt()))
            .consumerMainThread((m,c)->m.pour(c.get().getSender())).add();
        CHANNEL.messageBuilder(Paths.class,6,NetworkDirection.PLAY_TO_CLIENT)
            .encoder((m,b)->{
                b.writeBlockPos(m.here());
                b.writeCollection(m.rows(),(out,row)->row.write(out));
            })
            .decoder(b->new Paths(b.readBlockPos(),List.copyOf(b.readList(Paths.Row::read))))
            .consumerMainThread((m,c)->Inbox.trails(m)).add();
        CHANNEL.messageBuilder(Paths.Act.class,7,NetworkDirection.PLAY_TO_SERVER)
            .encoder((m,b)->{
                b.writeBlockPos(m.here());
                b.writeGlobalPos(m.at());
                b.writeVarInt(m.what()).writeUtf(m.text(),64);
            })
            .decoder(b->new Paths.Act(b.readBlockPos(),b.readGlobalPos(),b.readVarInt(),b.readUtf(64)))
            .consumerMainThread((m,c)->{
                var p=c.get().getSender();
                Trails.of(p.serverLevel()).act(p,m);
            }).add();
    }
}
