package com.jason.dinoboss.arena;

import com.jason.dinoboss.DinoBossMod;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraft.core.registries.Registries;

import java.util.UUID;

/**
 * Comando /locate dinoboss (v1.3.1): mostra no chat onde fica a arena /
 * o Tirano de Pedra, com distancia, direcao, dimensao e estado da luta.
 * As coordenadas sao clicaveis para teleportar, como no /locate vanilla,
 * mas so para quem tem permissao de comando (OP).
 *
 * Registrar o literal "locate" de novo NAO quebra o /locate vanilla:
 * o Brigadier funde os filhos de literais iguais, entao "dinoboss" vira
 * apenas mais uma opcao ao lado de "structure", "biome" e "poi".
 */
@Mod.EventBusSubscriber(modid = DinoBossMod.MODID)
public class LocateDinoBossCommand {

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> dispatcher = event.getDispatcher();
        // /locate dinoboss  (e /locate dinoboss:arena)
        dispatcher.register(Commands.literal("locate")
                .then(Commands.literal("dinoboss")
                        .executes(LocateDinoBossCommand::locate))
                .then(Commands.literal("dinoboss:arena")
                        .executes(LocateDinoBossCommand::locate)));
        // Atalho amigavel: /dinoboss locate
        dispatcher.register(Commands.literal("dinoboss")
                .then(Commands.literal("locate")
                        .executes(LocateDinoBossCommand::locate)));
    }

    private static int locate(CommandContext<CommandSourceStack> ctx) {
        CommandSourceStack source = ctx.getSource();
        MinecraftServer server = source.getServer();
        ArenaData data = ArenaData.get(server);

        if (data.state == ArenaData.STATE_NONE) {
            source.sendSuccess(() -> Component.literal(
                    "A arena do Tirano de Pedra ainda nao foi criada neste mundo. "
                            + "Use a Pedra da Arena do Tirano para construir a arena "
                            + "e depois tente /locate dinoboss de novo.")
                    .withStyle(ChatFormatting.YELLOW), false);
            return 0;
        }

        // Posicao: a do boss se ele estiver carregado, senao o centro da arena.
        BlockPos target = data.center;
        ServerLevel arenaLevel = levelByName(server, data.dimension);
        if (arenaLevel != null && !data.bossUuid.isEmpty()) {
            try {
                Entity boss = arenaLevel.getEntity(UUID.fromString(data.bossUuid));
                if (boss != null && boss.isAlive()) {
                    target = boss.blockPosition();
                }
            } catch (IllegalArgumentException ignored) {
                // UUID invalido no save: usa o centro da arena mesmo assim.
            }
        }

        String estado = switch (data.state) {
            case ArenaData.STATE_WAITING -> "o Tirano de Pedra esta dormindo na arena, esperando voce entrar";
            case ArenaData.STATE_FIGHTING -> "a luta contra o Tirano de Pedra esta em andamento";
            case ArenaData.STATE_DEFEATED -> "o Tirano de Pedra ja foi derrotado e nao volta mais";
            default -> "estado desconhecido";
        };

        MutableComponent msg = Component.literal("Arena do Tirano de Pedra esta em ")
                .withStyle(ChatFormatting.GRAY);
        msg.append(coordinateComponent(source, target));
        msg.append(Component.literal(" (" + estado + ")").withStyle(ChatFormatting.GRAY));

        ServerPlayer player = source.getPlayer();
        boolean mesmaDimensao = player != null
                && player.level().dimension().location().toString().equals(data.dimension);

        if (player != null && mesmaDimensao) {
            double dx = target.getX() + 0.5 - player.getX();
            double dz = target.getZ() + 0.5 - player.getZ();
            long distancia = Math.round(Math.sqrt(dx * dx + dz * dz));
            msg.append(Component.literal(" - " + distancia + " blocos para " + direcao(dx, dz))
                    .withStyle(ChatFormatting.GRAY));
        } else if (player != null) {
            msg.append(Component.literal(" - atencao: a arena esta em outra dimensao ("
                    + nomeDimensao(data.dimension) + ")").withStyle(ChatFormatting.YELLOW));
        } else {
            msg.append(Component.literal(" - dimensao: " + nomeDimensao(data.dimension))
                    .withStyle(ChatFormatting.GRAY));
        }

        source.sendSuccess(() -> msg, false);
        return 1;
    }

    /** Coordenadas no estilo do /locate vanilla: clicaveis so com permissao. */
    private static MutableComponent coordinateComponent(CommandSourceStack source, BlockPos pos) {
        MutableComponent coords = Component.literal(
                "[" + pos.getX() + ", " + pos.getY() + ", " + pos.getZ() + "]");
        if (source.hasPermission(2)) {
            coords.withStyle(style -> style
                    .withColor(ChatFormatting.GREEN)
                    .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND,
                            "/tp @s " + pos.getX() + " " + pos.getY() + " " + pos.getZ()))
                    .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT,
                            Component.literal("Clique para teleportar"))));
        } else {
            coords.withStyle(ChatFormatting.GREEN);
        }
        return coords;
    }

    /** Direcao da bussola em portugues (8 pontos), a partir do deslocamento. */
    private static String direcao(double dx, double dz) {
        if (Math.abs(dx) < 1 && Math.abs(dz) < 1) {
            return "bem aqui";
        }
        // Norte = -Z, Sul = +Z, Leste = +X, Oeste = -X.
        double angulo = Math.toDegrees(Math.atan2(dx, -dz)); // 0 = norte, horario
        if (angulo < 0) {
            angulo += 360;
        }
        String[] pontos = {"o norte", "o nordeste", "o leste", "o sudeste",
                "o sul", "o sudoeste", "o oeste", "o noroeste"};
        return pontos[(int) Math.round(angulo / 45.0) % 8];
    }

    private static String nomeDimensao(String dimension) {
        return switch (dimension) {
            case "minecraft:overworld" -> "mundo normal (Overworld)";
            case "minecraft:the_nether" -> "Nether";
            case "minecraft:the_end" -> "End";
            default -> dimension;
        };
    }

    private static ServerLevel levelByName(MinecraftServer server, String dimension) {
        ResourceLocation id = ResourceLocation.tryParse(dimension);
        if (id == null) {
            return null;
        }
        ResourceKey<Level> key = ResourceKey.create(Registries.DIMENSION, id);
        return server.getLevel(key);
    }
}
