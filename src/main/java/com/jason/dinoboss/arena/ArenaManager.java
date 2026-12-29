package com.jason.dinoboss.arena;

import com.jason.dinoboss.DinoBossMod;
import com.jason.dinoboss.entity.TiranoDePedraEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Arena do Tirano de Pedra: 45x45 blocos, paredes altas de pedra escura,
 * UMA unica entrada. O boss dorme no centro; quando o player entra, a
 * cutscene mostra ele se levantando e rugindo, a entrada fecha com um
 * portao de pedra e ninguem sai ate matar o boss ou morrer.
 *
 * Como aparece: item "Pedra da Arena do Tirano" (criativo ou receita).
 * Usar o item constroi a arena na frente do player, com a entrada
 * virada para ele. So existe UMA arena por mundo. Usar o item de novo
 * dentro da arena durante a luta = desistir e sair (emergencia), e o
 * boss volta a dormir para tentar de novo.
 */
@Mod.EventBusSubscriber(modid = DinoBossMod.MODID)
public class ArenaManager {
    /** Metade do lado: arena de 45x45 (de -22 a +22). */
    public static final int HALF = 22;
    private static final int WALL_HEIGHT = 10;
    private static final int GATE_WIDTH = 5;
    private static final int GATE_HEIGHT = 6;

    private static final Set<UUID> fighters = new HashSet<>();
    private static int tickCounter;

    // ------------------------------------------------------------- construcao
    /** Constroi a arena na frente do player. Retorna false se ja existe uma. */
    public static boolean buildArena(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        ArenaData data = ArenaData.get(level.getServer());
        if (data.state != ArenaData.STATE_NONE) {
            player.sendSystemMessage(Component.literal(
                    "Ja existe uma arena do Tirano de Pedra neste mundo em "
                            + data.center.getX() + ", " + data.center.getY() + ", "
                            + data.center.getZ() + " (" + data.dimension + ")."));
            return false;
        }
        Direction facing = player.getDirection();
        BlockPos center = player.blockPosition().relative(facing, HALF + 6);
        center = new BlockPos(center.getX(), player.blockPosition().getY() - 1, center.getZ());
        // Entrada fica do lado de onde o player veio (lado oposto ao olhar)
        int gateSide = sideOf(facing.getOpposite());

        buildStructure(level, center, gateSide);

        data.state = ArenaData.STATE_WAITING;
        data.center = center;
        data.dimension = level.dimension().location().toString();
        data.gateSide = gateSide;
        TiranoDePedraEntity boss = spawnSleepingBoss(level, center, gateSide);
        data.bossUuid = boss != null ? boss.getUUID().toString() : "";
        data.setDirty();
        player.sendSystemMessage(Component.literal(
                "A arena do Tirano de Pedra surgiu a sua frente. "
                        + "Entre pela unica entrada... e boa sorte."));
        return true;
    }

    private static int sideOf(Direction dir) {
        return switch (dir) {
            case NORTH -> 0;
            case SOUTH -> 1;
            case WEST -> 2;
            default -> 3;
        };
    }

    private static Direction directionOf(int side) {
        return switch (side) {
            case 0 -> Direction.NORTH;
            case 1 -> Direction.SOUTH;
            case 2 -> Direction.WEST;
            default -> Direction.EAST;
        };
    }

    private static void buildStructure(ServerLevel level, BlockPos center, int gateSide) {
        int flags = Block.UPDATE_ALL;
        for (int dx = -HALF; dx <= HALF; dx++) {
            for (int dz = -HALF; dz <= HALF; dz++) {
                int dist = Math.max(Math.abs(dx), Math.abs(dz));
                BlockPos floor = center.offset(dx, 0, dz);
                // Chao de pedra escura com aneis e centro marcado
                BlockState floorState;
                if (dist == HALF) {
                    floorState = Blocks.DEEPSLATE_BRICKS.defaultBlockState();
                } else if (dist % 7 == 0) {
                    floorState = Blocks.POLISHED_DEEPSLATE.defaultBlockState();
                } else if (dist <= 4) {
                    floorState = Blocks.CRACKED_DEEPSLATE_TILES.defaultBlockState();
                } else if (((dx + dz) & 1) == 0) {
                    floorState = Blocks.DEEPSLATE_TILES.defaultBlockState();
                } else {
                    floorState = Blocks.COBBLED_DEEPSLATE.defaultBlockState();
                }
                level.setBlock(floor, floorState, flags);
                // Fundacao para nao cair em buraco
                level.setBlock(floor.below(), Blocks.DEEPSLATE.defaultBlockState(), flags);

                boolean perimeter = dist == HALF;
                for (int dy = 1; dy <= WALL_HEIGHT + 3; dy++) {
                    BlockPos pos = center.offset(dx, dy, dz);
                    if (perimeter && dy <= WALL_HEIGHT) {
                        if (isGateOpening(dx, dz, dy, gateSide)) {
                            level.setBlock(pos, Blocks.AIR.defaultBlockState(), flags);
                        } else {
                            BlockState wall = (dy == WALL_HEIGHT || (dx + dz + dy) % 9 == 0)
                                    ? Blocks.CRACKED_DEEPSLATE_BRICKS.defaultBlockState()
                                    : Blocks.DEEPSLATE_BRICKS.defaultBlockState();
                            level.setBlock(pos, wall, flags);
                        }
                    } else {
                        level.setBlock(pos, Blocks.AIR.defaultBlockState(), flags);
                    }
                }
            }
        }
        // Pilares nos cantos e ao longo das paredes, com lanternas de alma
        for (int i = -HALF; i <= HALF; i += 11) {
            pillar(level, center.offset(i, 0, -HALF));
            pillar(level, center.offset(i, 0, HALF));
            pillar(level, center.offset(-HALF, 0, i));
            pillar(level, center.offset(HALF, 0, i));
        }
        // Arco sobre a entrada
        Direction gateDir = directionOf(gateSide);
        BlockPos gateCenter = center.relative(gateDir, HALF);
        for (int w = -3; w <= 3; w++) {
            BlockPos p = gateCenter.relative(gateDir.getClockWise(), w)
                    .above(GATE_HEIGHT + 1);
            level.setBlock(p, Blocks.POLISHED_DEEPSLATE.defaultBlockState(), flags);
        }
        level.setBlock(gateCenter.above(GATE_HEIGHT + 2),
                Blocks.SOUL_LANTERN.defaultBlockState(), flags);
        // Caminho de entrada do lado de fora
        for (int d = 1; d <= 6; d++) {
            for (int w = -2; w <= 2; w++) {
                BlockPos p = gateCenter.relative(gateDir, d)
                        .relative(gateDir.getClockWise(), w);
                level.setBlock(p, Blocks.POLISHED_DEEPSLATE.defaultBlockState(), flags);
                for (int dy = 1; dy <= 4; dy++) {
                    level.setBlock(p.above(dy), Blocks.AIR.defaultBlockState(), flags);
                }
            }
        }
    }

    private static void pillar(ServerLevel level, BlockPos base) {
        for (int dy = 1; dy <= WALL_HEIGHT + 2; dy++) {
            level.setBlock(base.above(dy),
                    Blocks.POLISHED_DEEPSLATE.defaultBlockState(), Block.UPDATE_ALL);
        }
        level.setBlock(base.above(WALL_HEIGHT + 3),
                Blocks.SOUL_LANTERN.defaultBlockState(), Block.UPDATE_ALL);
    }

    private static boolean isGateOpening(int dx, int dz, int dy, int gateSide) {
        if (dy > GATE_HEIGHT) return false;
        int halfGate = GATE_WIDTH / 2;
        return switch (gateSide) {
            case 0 -> dz == -HALF && Math.abs(dx) <= halfGate;
            case 1 -> dz == HALF && Math.abs(dx) <= halfGate;
            case 2 -> dx == -HALF && Math.abs(dz) <= halfGate;
            default -> dx == HALF && Math.abs(dz) <= halfGate;
        };
    }

    /** Fecha/abre o portao de pedra da unica entrada. */
    private static void setGate(ServerLevel level, ArenaData data, boolean closed) {
        Direction gateDir = directionOf(data.gateSide);
        BlockPos gateCenter = data.center.relative(gateDir, HALF);
        for (int w = -GATE_WIDTH / 2; w <= GATE_WIDTH / 2; w++) {
            for (int dy = 1; dy <= GATE_HEIGHT; dy++) {
                BlockPos p = gateCenter.relative(gateDir.getClockWise(), w).above(dy);
                if (closed) {
                    level.setBlock(p, Blocks.DEEPSLATE_BRICKS.defaultBlockState(),
                            Block.UPDATE_ALL);
                } else if (level.getBlockState(p).is(Blocks.DEEPSLATE_BRICKS)) {
                    level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                }
            }
        }
        level.playSound(null, gateCenter, closed
                        ? SoundEvents.IRON_DOOR_CLOSE : SoundEvents.IRON_DOOR_OPEN,
                SoundSource.BLOCKS, 2.4F, 0.45F);
    }

    private static TiranoDePedraEntity spawnSleepingBoss(ServerLevel level, BlockPos center,
                                                          int gateSide) {
        TiranoDePedraEntity boss = DinoBossMod.TIRANO_DE_PEDRA.get().create(level);
        if (boss == null) return null;
        BlockPos home = center.above(1);
        boss.moveTo(home.getX() + 0.5D, home.getY(), home.getZ() + 0.5D,
                directionOf(gateSide).toYRot(), 0.0F);
        boss.setupArenaBoss(home);
        level.addFreshEntity(boss);
        return boss;
    }

    // ------------------------------------------------------------------ tick
    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        if (++tickCounter % 10 != 0) return; // checa 2x por segundo
        MinecraftServer server = event.getServer();
        ArenaData data = ArenaData.get(server);
        if (data.state == ArenaData.STATE_NONE || data.state == ArenaData.STATE_DEFEATED) {
            return;
        }
        ServerLevel level = levelOf(server, data);
        if (level == null) return;
        // So trabalha com a arena carregada (player por perto)
        if (!level.isLoaded(data.center)) return;

        TiranoDePedraEntity boss = findBoss(level, data);
        if (data.state == ArenaData.STATE_WAITING) {
            if (boss == null) {
                // Boss sumiu (chunk/comando): renasce dormindo, sem duplicar
                boss = spawnSleepingBoss(level, data.center, data.gateSide);
                if (boss != null) {
                    data.bossUuid = boss.getUUID().toString();
                    data.setDirty();
                }
                return;
            }
            for (ServerPlayer player : level.players()) {
                if (player.isCreative() || player.isSpectator()) continue;
                if (insideArena(data, player.blockPosition(), true)) {
                    startFight(level, data, boss, player);
                    break;
                }
            }
        } else if (data.state == ArenaData.STATE_FIGHTING) {
            if (boss == null || boss.getAttackState() == TiranoDePedraEntity.STATE_DYING) {
                // Boss morto (cremando) ou sumiu: abre a entrada, acabou
                setGate(level, data, false);
                fighters.clear();
                data.state = boss == null
                        ? ArenaData.STATE_WAITING : ArenaData.STATE_DEFEATED;
                data.setDirty();
                return;
            }
            // Quem esta dentro luta junto; quem morreu/saiu da lista
            fighters.removeIf(uuid -> {
                ServerPlayer p = server.getPlayerList().getPlayer(uuid);
                return p == null || !p.isAlive();
            });
            for (ServerPlayer player : level.players()) {
                if (player.isCreative() || player.isSpectator()) continue;
                if (insideArena(data, player.blockPosition(), false)) {
                    fighters.add(player.getUUID());
                }
            }
            if (fighters.isEmpty()) {
                // Todo mundo morreu: boss volta a dormir, entrada abre
                setGate(level, data, false);
                boss.resetToSleep();
                data.state = ArenaData.STATE_WAITING;
                data.setDirty();
                return;
            }
            // Ninguem sai ate matar o boss ou morrer: quem tentar sair
            // (pular a parede, perola, elytra) e puxado de volta
            for (UUID uuid : fighters) {
                ServerPlayer p = server.getPlayerList().getPlayer(uuid);
                if (p != null && p.isAlive() && p.serverLevel() == level
                        && !insideArena(data, p.blockPosition(), false)) {
                    Direction gateDir = directionOf(data.gateSide);
                    BlockPos back = data.center.relative(gateDir, HALF - 4).above(1);
                    p.teleportTo(level, back.getX() + 0.5D, back.getY(),
                            back.getZ() + 0.5D, p.getYRot(), p.getXRot());
                    p.sendSystemMessage(Component.literal(
                            "A arena esta selada. Mate o Tirano de Pedra... ou morra tentando."));
                }
            }
        }
    }

    private static void startFight(ServerLevel level, ArenaData data,
                                   TiranoDePedraEntity boss, ServerPlayer player) {
        data.state = ArenaData.STATE_FIGHTING;
        data.setDirty();
        fighters.clear();
        for (ServerPlayer p : level.players()) {
            if (!p.isCreative() && !p.isSpectator()
                    && insideArena(data, p.blockPosition(), false)) {
                fighters.add(p.getUUID());
            }
        }
        // Empurra quem estiver bem no portao para dentro antes de fechar
        Direction gateDir = directionOf(data.gateSide);
        for (ServerPlayer p : level.players()) {
            boolean nearWall = Math.abs(p.getX() - data.center.getX()) > HALF - 2
                    || Math.abs(p.getZ() - data.center.getZ()) > HALF - 2;
            if (insideArena(data, p.blockPosition(), false) && nearWall) {
                BlockPos back = data.center.relative(gateDir, HALF - 5).above(1);
                p.teleportTo(level, back.getX() + 0.5D, back.getY(), back.getZ() + 0.5D,
                        p.getYRot(), p.getXRot());
            }
        }
        setGate(level, data, true);
        boss.startIntro(player);
    }

    /** Desistir: usar a Pedra da Arena dentro da luta sai e reseta. */
    public static boolean tryGiveUp(ServerPlayer player) {
        MinecraftServer server = player.server;
        ArenaData data = ArenaData.get(server);
        if (data.state != ArenaData.STATE_FIGHTING) return false;
        if (!insideArena(data, player.blockPosition(), false)) return false;
        ServerLevel level = levelOf(server, data);
        if (level == null) return false;
        fighters.remove(player.getUUID());
        Direction gateDir = directionOf(data.gateSide);
        BlockPos out = data.center.relative(gateDir, HALF + 4).above(1);
        player.teleportTo(level, out.getX() + 0.5D, out.getY(), out.getZ() + 0.5D,
                player.getYRot(), player.getXRot());
        player.sendSystemMessage(Component.literal(
                "Voce desistiu da luta. O Tirano de Pedra volta a dormir..."));
        if (fighters.isEmpty()) {
            setGate(level, data, false);
            TiranoDePedraEntity boss = findBoss(level, data);
            if (boss != null) boss.resetToSleep();
            data.state = ArenaData.STATE_WAITING;
            data.setDirty();
        }
        return true;
    }

    private static boolean insideArena(ArenaData data, BlockPos pos, boolean deepInside) {
        int margin = deepInside ? 4 : 1;
        return Math.abs(pos.getX() - data.center.getX()) <= HALF - margin
                && Math.abs(pos.getZ() - data.center.getZ()) <= HALF - margin
                && pos.getY() >= data.center.getY()
                && pos.getY() <= data.center.getY() + WALL_HEIGHT + 4;
    }

    private static TiranoDePedraEntity findBoss(ServerLevel level, ArenaData data) {
        if (!data.bossUuid.isEmpty()) {
            try {
                Entity e = level.getEntity(UUID.fromString(data.bossUuid));
                if (e instanceof TiranoDePedraEntity boss && boss.isAlive()) {
                    return boss;
                }
            } catch (IllegalArgumentException ignored) {
            }
        }
        // Procura por perto (UUID pode ter mudado em reload antigo)
        AABB box = new AABB(data.center).inflate(HALF + 8, 24, HALF + 8);
        List<TiranoDePedraEntity> found = level.getEntitiesOfClass(
                TiranoDePedraEntity.class, box, TiranoDePedraEntity::isArenaBoss);
        if (!found.isEmpty()) {
            TiranoDePedraEntity boss = found.get(0);
            data.bossUuid = boss.getUUID().toString();
            data.setDirty();
            return boss;
        }
        return null;
    }

    private static ServerLevel levelOf(MinecraftServer server, ArenaData data) {
        ResourceKey<Level> key = ResourceKey.create(Registries.DIMENSION,
                new ResourceLocation(data.dimension));
        return server.getLevel(key);
    }
}
