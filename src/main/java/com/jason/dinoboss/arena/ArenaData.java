package com.jason.dinoboss.arena;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * Estado da arena do Tirano de Pedra salvo no mundo: existe UMA arena
 * por mundo (o boss aparece uma vez). Guarda centro, dimensao, lado da
 * entrada, estado da luta e o UUID do boss.
 */
public class ArenaData extends SavedData {
    public static final int STATE_NONE = 0;
    public static final int STATE_WAITING = 1;   // boss dormindo, entrada aberta
    public static final int STATE_FIGHTING = 2;  // entrada fechada, lutando
    public static final int STATE_DEFEATED = 3;  // boss morto, entrada aberta

    public int state = STATE_NONE;
    public BlockPos center = BlockPos.ZERO; // centro do chao da arena
    public String dimension = "minecraft:overworld";
    /** Lado da unica entrada: 0=norte(-Z) 1=sul(+Z) 2=oeste(-X) 3=leste(+X). */
    public int gateSide = 1;
    public String bossUuid = "";

    public static ArenaData get(MinecraftServer server) {
        ServerLevel overworld = server.overworld();
        return overworld.getDataStorage().computeIfAbsent(
                ArenaData::load, ArenaData::new, "dinoboss_arena");
    }

    public static ArenaData load(CompoundTag tag) {
        ArenaData data = new ArenaData();
        data.state = tag.getInt("State");
        data.center = BlockPos.of(tag.getLong("Center"));
        data.dimension = tag.getString("Dimension");
        data.gateSide = tag.getInt("GateSide");
        data.bossUuid = tag.getString("BossUuid");
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        tag.putInt("State", this.state);
        tag.putLong("Center", this.center.asLong());
        tag.putString("Dimension", this.dimension);
        tag.putInt("GateSide", this.gateSide);
        tag.putString("BossUuid", this.bossUuid);
        return tag;
    }
}
