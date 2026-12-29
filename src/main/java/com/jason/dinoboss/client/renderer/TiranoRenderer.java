package com.jason.dinoboss.client.renderer;

import com.jason.dinoboss.client.model.TiranoModel;
import com.jason.dinoboss.entity.TiranoDePedraEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.resources.ResourceLocation;

public class TiranoRenderer extends MobRenderer<TiranoDePedraEntity, TiranoModel> {
    private static final ResourceLocation TEXTURE =
            new ResourceLocation("dinoboss", "textures/entity/tirano_de_pedra.png");
    private static final ResourceLocation GLOW_TEXTURE =
            new ResourceLocation("dinoboss", "textures/entity/tirano_de_pedra_glow.png");

    public TiranoRenderer(EntityRendererProvider.Context context) {
        super(context, new TiranoModel(context.bakeLayer(TiranoModel.LAYER)), 2.15F);
        this.addLayer(new GlowLayer(this));
    }

    @Override
    protected void scale(TiranoDePedraEntity entity, PoseStack poseStack, float partialTick) {
        // v1.3.0: um pouquinho maior de tamanho
        poseStack.scale(1.12F, 1.12F, 1.12F);
        // No fim da cremacao o corpo se desfaz: encolhe virando po
        if (entity.getAttackState() == TiranoDePedraEntity.STATE_DYING) {
            float t = entity.getAttackTicks() + partialTick;
            float ash = net.minecraft.util.Mth.clamp((t - 110.0F) / 60.0F, 0.0F, 1.0F);
            float scale = 1.0F - ash * ash * 0.55F;
            poseStack.scale(scale, scale, scale);
        }
    }

    @Override
    public ResourceLocation getTextureLocation(TiranoDePedraEntity entity) {
        return TEXTURE;
    }

    /** Olhos e interior da boca brilhando no escuro; mais fortes na fase 2. */
    private static class GlowLayer extends RenderLayer<TiranoDePedraEntity, TiranoModel> {
        GlowLayer(TiranoRenderer renderer) {
            super(renderer);
        }

        @Override
        public void render(PoseStack poseStack, MultiBufferSource buffer, int packedLight,
                           TiranoDePedraEntity entity, float limbSwing, float limbSwingAmount,
                           float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
            VertexConsumer consumer = buffer.getBuffer(RenderType.eyes(GLOW_TEXTURE));
            float boost = entity.isEnraged() ? 1.0F : 0.75F;
            if (entity.getAttackState() == TiranoDePedraEntity.STATE_DYING) {
                // Olhos e boca incandescentes enquanto queima, apagando no po
                float t = entity.getAttackTicks();
                float burn = net.minecraft.util.Mth.clamp((t - 25.0F) / 60.0F, 0.0F, 1.0F);
                float ash = net.minecraft.util.Mth.clamp((t - 115.0F) / 55.0F, 0.0F, 1.0F);
                boost = (0.8F + burn * 0.7F) * (1.0F - ash);
            }
            this.getParentModel().renderToBuffer(poseStack, consumer, 15728880, 0,
                    boost, boost * 0.72F, boost * 0.45F, 1.0F);
        }
    }
}
