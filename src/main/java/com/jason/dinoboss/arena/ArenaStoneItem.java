package com.jason.dinoboss.arena;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * Pedra da Arena do Tirano (v1.4.0): a arena nasce sozinha com o
 * mundo, entao o item nao gera mais nada. Ele ficou so como
 * emergencia: usar dentro da arena durante a luta = desistir e sair,
 * e o boss volta a dormir para tentar de novo.
 */
public class ArenaStoneItem extends Item {
    public ArenaStoneItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player,
                                                  InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide || !(player instanceof ServerPlayer serverPlayer)) {
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }
        if (ArenaManager.tryGiveUp(serverPlayer)) {
            return InteractionResultHolder.success(stack);
        }
        player.sendSystemMessage(net.minecraft.network.chat.Component.literal(
                "A arena do Tirano de Pedra ja nasce com o mundo. "
                        + "Use /locate dinoboss para encontrar ela. "
                        + "Esta pedra so serve para desistir no meio da luta."));
        return InteractionResultHolder.fail(stack);
    }
}
