package com.jason.dinoboss.network;

import com.jason.dinoboss.client.ClientCutscene;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * Servidor -> cliente: comeca/termina a cutscene da cremacao do boss.
 * So e enviado para jogadores perto do boss. O cliente tambem tem um
 * timeout de seguranca, entao ninguem fica preso na cutscene.
 */
public class DeathCutscenePacket {
    private final int entityId;
    private final int durationTicks;
    private final boolean start;

    public DeathCutscenePacket(int entityId, int durationTicks, boolean start) {
        this.entityId = entityId;
        this.durationTicks = durationTicks;
        this.start = start;
    }

    public static void encode(DeathCutscenePacket packet, FriendlyByteBuf buf) {
        buf.writeVarInt(packet.entityId);
        buf.writeVarInt(packet.durationTicks);
        buf.writeBoolean(packet.start);
    }

    public static DeathCutscenePacket decode(FriendlyByteBuf buf) {
        return new DeathCutscenePacket(buf.readVarInt(), buf.readVarInt(), buf.readBoolean());
    }

    public static void handle(DeathCutscenePacket packet, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> ClientCutscene.handle(packet.entityId, packet.durationTicks, packet.start)));
        ctx.get().setPacketHandled(true);
    }
}
