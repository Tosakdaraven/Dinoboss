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
        super(context, new TiranoModel(context.bakeLayer(TiranoModel.LAYER)), 2.3F);
        this.addLayer(new GlowLayer(this));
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
            this.getParentModel().renderToBuffer(poseStack, consumer, 15728880, 0,
                    boost, boost * 0.72F, boost * 0.45F, 1.0F);
        }
    }
}
