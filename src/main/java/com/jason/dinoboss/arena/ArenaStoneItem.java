package com.jason.dinoboss.arena;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * Pedra da Arena do Tirano: usar constroi a arena 45x45 na frente do
 * player (uma por mundo), com o boss dormindo no centro. Usar de novo
 * dentro da arena durante a luta = desistir e sair (emergencia).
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
        boolean built = ArenaManager.buildArena(serverPlayer);
        if (built && !player.getAbilities().instabuild) {
            stack.shrink(1);
        }
        return built ? InteractionResultHolder.success(stack)
                : InteractionResultHolder.fail(stack);
    }
}
