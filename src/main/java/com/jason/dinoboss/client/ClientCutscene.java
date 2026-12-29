package com.jason.dinoboss.client;

import com.jason.dinoboss.DinoBossMod;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Cutscene da cremacao do Tirano de Pedra (so no cliente de quem esta perto):
 * barras pretas de cinema, olhar conduzido suavemente para o boss e um
 * leve zoom. Quando o boss desaparece, o servidor manda encerrar e tudo
 * volta ao normal; um timeout de seguranca garante que nunca trava.
 * O jogador continua podendo andar - so o olhar e conduzido.
 */
@Mod.EventBusSubscriber(modid = DinoBossMod.MODID, value = Dist.CLIENT)
public class ClientCutscene {

    private static int entityId = -1;
    private static int ticksLeft;
    private static int totalTicks;
    private static float progress; // 0 = fora da cutscene, 1 = dentro

    public static void handle(int id, int durationTicks, boolean start) {
        if (start) {
            entityId = id;
            totalTicks = Math.max(20, durationTicks);
            ticksLeft = totalTicks;
        } else if (id == entityId) {
            // Boss desapareceu: encerra com um fade curtinho
            ticksLeft = Math.min(ticksLeft, 12);
        }
    }

    private static boolean active() {
        return entityId >= 0 && ticksLeft > 0;
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            entityId = -1;
            ticksLeft = 0;
            progress = 0.0F;
            return;
        }
        // Fade de entrada/saida das barras e do zoom
        float target = active() ? 1.0F : 0.0F;
        progress += Mth.clamp(target - progress, -0.06F, 0.045F);
        if (!active()) {
            if (progress <= 0.0F) entityId = -1;
            return;
        }
        ticksLeft--;
        Entity boss = mc.level.getEntity(entityId);
        if (boss == null) {
            // Boss sumiu (ou descarregou): nao prende o jogador
            if (ticksLeft < totalTicks - 25) ticksLeft = Math.min(ticksLeft, 10);
            return;
        }
        // Olhar conduzido suavemente para o corpo do boss cremando.
        // Conforme ele vira po, o foco desce junto.
        double focusHeight = boss.getBbHeight() * 0.62D;
        Vec3 focus = boss.position().add(0, focusHeight, 0);
        Vec3 eye = mc.player.getEyePosition();
        Vec3 to = focus.subtract(eye);
        double horizontal = Math.sqrt(to.x * to.x + to.z * to.z);
        float desiredYaw = (float) Math.toDegrees(Math.atan2(-to.x, to.z));
        float desiredPitch = (float) -Math.toDegrees(Math.atan2(to.y, horizontal));
        float yawDelta = Mth.wrapDegrees(desiredYaw - mc.player.getYRot());
        float strength = 0.10F + progress * 0.10F;
        mc.player.setYRot(mc.player.getYRot() + yawDelta * strength);
        mc.player.setXRot(mc.player.getXRot()
                + (Mth.clamp(desiredPitch, -60.0F, 60.0F) - mc.player.getXRot()) * strength);
        mc.player.setYHeadRot(mc.player.getYRot());
    }

    @SubscribeEvent
    public static void onComputeFov(ViewportEvent.ComputeFov event) {
        if (progress > 0.01F) {
            // Zoom cinematografico leve
            event.setFOV(event.getFOV() * (1.0D - 0.20D * progress));
        }
    }

    /** Nas cutscenes do mod a hotbar some (e volta no fim). */
    @SubscribeEvent
    public static void onRenderOverlay(RenderGuiOverlayEvent.Pre event) {
        if (progress > 0.01F
                && event.getOverlay().id().equals(VanillaGuiOverlay.HOTBAR.id())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onRenderGui(RenderGuiEvent.Post event) {
        if (progress <= 0.01F) return;
        Minecraft mc = Minecraft.getInstance();
        int width = mc.getWindow().getGuiScaledWidth();
        int height = mc.getWindow().getGuiScaledHeight();
        int bar = (int) (height * 0.115F * progress);
        if (bar <= 0) return;
        // Barras pretas de cinema em cima e embaixo
        event.getGuiGraphics().fill(0, 0, width, bar, 0xFF000000);
        event.getGuiGraphics().fill(0, height - bar, width, height, 0xFF000000);
    }
}
