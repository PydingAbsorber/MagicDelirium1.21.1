package dev.pyding.delirium.network;

import dev.pyding.delirium.client.screen.TrailScreen;
import dev.pyding.delirium.mushroom.Trails;
import java.util.List;
import net.minecraft.core.*;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.*;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

import static dev.pyding.delirium.MagicDelirium.*;

/** The list of a player's hopping mushrooms, opened at one of them. */
public record Paths(BlockPos here,List<Row> rows) implements CustomPacketPayload {
    public static final int GO=0, NAME=1, STAR=2, LENGTH=24;

    public record Row(GlobalPos at,String name,String biome,int number,boolean star,int rest) {
        static final StreamCodec<RegistryFriendlyByteBuf,Row> CODEC=StreamCodec.composite(
            GlobalPos.STREAM_CODEC,Row::at,ByteBufCodecs.STRING_UTF8,Row::name,ByteBufCodecs.STRING_UTF8,Row::biome,
            ByteBufCodecs.VAR_INT,Row::number,ByteBufCodecs.BOOL,Row::star,ByteBufCodecs.VAR_INT,Row::rest,Row::new);
        public Component title() { return Paths.name(name,biome,number); }
    }
    public record Act(BlockPos here,GlobalPos at,int what,String text) implements CustomPacketPayload {
        private static final Type<Act> TYPE=new Type<>(id("trail_act"));
        private static final StreamCodec<RegistryFriendlyByteBuf,Act> CODEC=StreamCodec.composite(
            BlockPos.STREAM_CODEC,Act::here,GlobalPos.STREAM_CODEC,Act::at,ByteBufCodecs.VAR_INT,Act::what,
            ByteBufCodecs.stringUtf8(64),Act::text,Act::new);
        @Override public Type<Act> type() { return TYPE; }
    }

    private static final Type<Paths> TYPE=new Type<>(id("trails"));
    private static final StreamCodec<RegistryFriendlyByteBuf,Paths> CODEC=StreamCodec.composite(
        BlockPos.STREAM_CODEC,Paths::here,Row.CODEC.apply(ByteBufCodecs.list(Trails.LIMIT)),Paths::rows,Paths::new);
    @Override public Type<Paths> type() { return TYPE; }

    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(TYPE,CODEC,(msg,ctx) -> TrailScreen.show(msg))
            .playToServer(Act.TYPE,Act.CODEC,(msg,ctx) -> {
                if (ctx.player() instanceof ServerPlayer p) Trails.of(p.serverLevel()).act(p,msg);
            });
    }

    /** A mushroom without a name is called after its biome, like "Taiga 2". */
    public static Component name(String name,String biome,int number) {
        if (!name.isEmpty()) return Component.literal(name);
        return (biome.isEmpty()?tr("trail.unnamed").copy():Component.translatable(biome)).append(" "+number);
    }
}
