package com.jason.dinoboss.client.model;

import com.jason.dinoboss.entity.TiranoDePedraEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * Modelo blocky do Tirano de Pedra (referencia: T-rex de pedra escura,
 * espinhos nas costas, olhos laranja, mandibula com dentes, cauda longa).
 * Animacao 100% procedural: andar, respirar, balanco de cauda e poses
 * de telegraph/golpe/recuperacao de cada ataque soulslike.
 */
public class TiranoModel extends EntityModel<TiranoDePedraEntity> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(
            new ResourceLocation("dinoboss", "tirano_de_pedra"), "main");

    private final ModelPart root;
    private final ModelPart body;
    private final ModelPart neck;
    private final ModelPart head;
    private final ModelPart jaw;
    private final ModelPart armLeft;
    private final ModelPart armRight;
    private final ModelPart forearmLeft;
    private final ModelPart forearmRight;
    private final ModelPart legLeft;
    private final ModelPart legRight;
    private final ModelPart shinLeft;
    private final ModelPart shinRight;
    private final ModelPart footLeft;
    private final ModelPart footRight;
    private final ModelPart tail1;
    private final ModelPart tail2;
    private final ModelPart tail3;
    private final ModelPart tail4;

    public TiranoModel(ModelPart root) {
        this.root = root;
        this.body = root.getChild("body");
        this.neck = this.body.getChild("neck");
        this.head = this.neck.getChild("head");
        this.jaw = this.head.getChild("jaw");
        this.armLeft = this.body.getChild("arm_left");
        this.armRight = this.body.getChild("arm_right");
        this.forearmLeft = this.armLeft.getChild("forearm_left");
        this.forearmRight = this.armRight.getChild("forearm_right");
        this.legLeft = root.getChild("leg_left");
        this.legRight = root.getChild("leg_right");
        this.shinLeft = this.legLeft.getChild("shin_left");
        this.shinRight = this.legRight.getChild("shin_right");
        this.footLeft = this.shinLeft.getChild("foot_left");
        this.footRight = this.shinRight.getChild("foot_right");
        this.tail1 = this.body.getChild("tail1");
        this.tail2 = this.tail1.getChild("tail2");
        this.tail3 = this.tail2.getChild("tail3");
        this.tail4 = this.tail3.getChild("tail4");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();

        // ------------------------------------------------------------ corpo
        CubeListBuilder bodyCubes = CubeListBuilder.create()
                .texOffs(0, 0).addBox(-15, -20, -20, 30, 24, 42)
                .texOffs(208, 16).addBox(-12, -6, -16, 24, 8, 34);
        // Espinhos/placas ao longo das costas
        for (int i = 0; i < 5; i++) {
            int z = -16 + i * 9;
            bodyCubes.texOffs(192, 16).addBox(-3, -29, z, 6, 10, 7);
            bodyCubes.texOffs(192, 16).addBox(-9, -26, z + 3, 5, 7, 6);
            bodyCubes.texOffs(192, 16).addBox(4, -26, z + 3, 5, 7, 6);
        }
        PartDefinition body = root.addOrReplaceChild("body", bodyCubes,
                PartPose.offset(0, -34, 2));

        // ------------------------------------------------------------ pescoco/cabeca
        PartDefinition neck = body.addOrReplaceChild("neck", CubeListBuilder.create()
                        .texOffs(0, 80).addBox(-11, -12, -10, 22, 20, 16)
                        .texOffs(192, 16).addBox(-3, -20, -2, 6, 9, 7)
                        .texOffs(192, 16).addBox(-3, -19, 5, 6, 8, 6),
                PartPose.offset(0, -16, -18));

        CubeListBuilder headCubes = CubeListBuilder.create()
                .texOffs(0, 120).addBox(-11, -14, -24, 22, 16, 30)
                .texOffs(110, 120).addBox(-9, -8, -32, 18, 10, 10)
                // interior da boca (laranja)
                .texOffs(224, 0).addBox(-8, -1, -29, 16, 3, 25)
                // olhos laranja brilhantes
                .texOffs(192, 0).addBox(-12, -10, -20, 2, 4, 6)
                .texOffs(192, 0).addBox(10, -10, -20, 2, 4, 6)
                // sobrancelhas de pedra
                .texOffs(192, 16).addBox(-12, -14, -21, 4, 3, 8)
                .texOffs(192, 16).addBox(8, -14, -21, 4, 3, 8);
        // Dentes superiores
        for (int i = 0; i < 5; i++) {
            int x = -7 + i * 3;
            headCubes.texOffs(208, 0).addBox(x, 2, -30, 3, 6, 3);
        }
        headCubes.texOffs(208, 0).addBox(-10, 2, -22, 3, 7, 3);
        headCubes.texOffs(208, 0).addBox(7, 2, -22, 3, 7, 3);
        headCubes.texOffs(208, 0).addBox(-10, 2, -14, 3, 6, 3);
        headCubes.texOffs(208, 0).addBox(7, 2, -14, 3, 6, 3);
        PartDefinition head = neck.addOrReplaceChild("head", headCubes,
                PartPose.offset(0, -8, -8));

        CubeListBuilder jawCubes = CubeListBuilder.create()
                .texOffs(110, 145).addBox(-9, 0, -28, 18, 6, 30);
        for (int i = 0; i < 5; i++) {
            int x = -7 + i * 3;
            jawCubes.texOffs(208, 0).addBox(x, -5, -27, 3, 5, 3);
        }
        jawCubes.texOffs(208, 0).addBox(-9, -5, -18, 3, 5, 3);
        jawCubes.texOffs(208, 0).addBox(6, -5, -18, 3, 5, 3);
        head.addOrReplaceChild("jaw", jawCubes, PartPose.offset(0, 3, -2));

        // ------------------------------------------------------------ bracinhos
        addArm(body, "arm_left", "forearm_left", 16);
        addArm(body, "arm_right", "forearm_right", -16);

        // ------------------------------------------------------------ pernas
        addLeg(root, "leg_left", "shin_left", "foot_left", 11);
        addLeg(root, "leg_right", "shin_right", "foot_right", -11);

        // ------------------------------------------------------------ cauda segmentada
        PartDefinition tail1 = body.addOrReplaceChild("tail1", CubeListBuilder.create()
                        .texOffs(0, 200).addBox(-10, -9, 0, 20, 18, 24)
                        .texOffs(192, 16).addBox(-3, -17, 4, 6, 8, 7)
                        .texOffs(192, 16).addBox(-3, -16, 14, 6, 7, 6),
                PartPose.offset(0, -12, 22));
        PartDefinition tail2 = tail1.addOrReplaceChild("tail2", CubeListBuilder.create()
                        .texOffs(95, 200).addBox(-8, -7, 0, 16, 14, 22)
                        .texOffs(192, 16).addBox(-2, -14, 5, 5, 7, 6)
                        .texOffs(192, 16).addBox(-2, -13, 14, 5, 6, 5),
                PartPose.offset(0, -1, 24));
        PartDefinition tail3 = tail2.addOrReplaceChild("tail3", CubeListBuilder.create()
                        .texOffs(180, 180).addBox(-6, -5, 0, 12, 10, 20)
                        .texOffs(192, 16).addBox(-2, -11, 6, 4, 6, 5),
                PartPose.offset(0, -1, 22));
        tail3.addOrReplaceChild("tail4", CubeListBuilder.create()
                        .texOffs(180, 215).addBox(-4, -4, 0, 8, 8, 20)
                        .texOffs(192, 16).addBox(-2, -9, 4, 4, 5, 5),
                PartPose.offset(0, -1, 20));

        return LayerDefinition.create(mesh, 256, 256);
    }

    private static void addArm(PartDefinition body, String armName, String forearmName, int x) {
        PartDefinition arm = body.addOrReplaceChild(armName, CubeListBuilder.create()
                        .texOffs(170, 90).addBox(-3, 0, -3, 6, 14, 7),
                PartPose.offset(x, -12, -12));
        arm.addOrReplaceChild(forearmName, CubeListBuilder.create()
                        .texOffs(200, 90).addBox(-2.5F, 0, -2.5F, 5, 12, 6)
                        .texOffs(240, 0).addBox(-2, 11, -6, 2, 4, 3)
                        .texOffs(240, 0).addBox(1, 11, -6, 2, 4, 3),
                PartPose.offset(0, 14, 0));
    }

    private static void addLeg(PartDefinition root, String legName, String shinName,
                               String footName, int x) {
        PartDefinition leg = root.addOrReplaceChild(legName, CubeListBuilder.create()
                        .texOffs(150, 40).addBox(-8, -8, -9, 16, 24, 20),
                PartPose.offset(x, -36, 6));
        PartDefinition shin = leg.addOrReplaceChild(shinName, CubeListBuilder.create()
                        .texOffs(150, 90).addBox(-6, 0, -6, 12, 16, 13),
                PartPose.offset(0, 16, 2));
        CubeListBuilder foot = CubeListBuilder.create()
                .texOffs(90, 90).addBox(-7, 0, -14, 14, 6, 20);
        for (int i = 0; i < 3; i++) {
            foot.texOffs(240, 0).addBox(-6 + i * 5, 1, -19, 3, 3, 5);
        }
        shin.addOrReplaceChild(footName, foot, PartPose.offset(0, 14, -2));
    }

    // ------------------------------------------------------------------ animacao
    private static float ease(float t, float start, float end) {
        float p = Mth.clamp((t - start) / (end - start), 0.0F, 1.0F);
        return p * p * (3.0F - 2.0F * p);
    }

    private void resetPose() {
        ModelPart[] parts = {body, neck, head, jaw, armLeft, armRight, forearmLeft, forearmRight,
                legLeft, legRight, shinLeft, shinRight, footLeft, footRight,
                tail1, tail2, tail3, tail4};
        for (ModelPart part : parts) {
            part.xRot = 0;
            part.yRot = 0;
            part.zRot = 0;
        }
        root.y = 24.0F;
        root.xRot = 0;
        root.yRot = 0;
        root.zRot = 0;
    }

    @Override
    public void setupAnim(TiranoDePedraEntity entity, float limbSwing, float limbSwingAmount,
                          float ageInTicks, float netHeadYaw, float headPitch) {
        resetPose();
        float amount = Mth.clamp(limbSwingAmount, 0.0F, 1.0F);
        float walk = limbSwing * 0.55F;
        boolean enraged = entity.isEnraged();
        float speedFactor = enraged ? 1.35F : 1.0F;

        // --- base: respirar, andar, cauda balancando, cabeca seguindo o alvo
        float breathe = Mth.sin(ageInTicks * 0.06F * speedFactor) * 0.02F;
        body.xRot += 0.06F + breathe;
        root.y += Mth.abs(Mth.cos(walk)) * 1.6F * amount;
        body.zRot += Mth.sin(walk) * 0.05F * amount;
        body.yRot += Mth.sin(walk) * 0.04F * amount;

        float legSwing = Mth.cos(walk) * 0.75F * amount;
        legLeft.xRot += legSwing;
        legRight.xRot -= legSwing;
        shinLeft.xRot += Math.max(0.0F, -Mth.sin(walk)) * 0.9F * amount + 0.08F;
        shinRight.xRot += Math.max(0.0F, Mth.sin(walk)) * 0.9F * amount + 0.08F;
        footLeft.xRot += -legSwing * 0.5F - shinLeft.xRot * 0.4F;
        footRight.xRot += legSwing * 0.5F - shinRight.xRot * 0.4F;

        armLeft.xRot += -legSwing * 0.5F - 0.25F;
        armRight.xRot += legSwing * 0.5F - 0.25F;
        armLeft.zRot += 0.18F;
        armRight.zRot -= 0.18F;
        forearmLeft.xRot += -0.65F + Mth.sin(ageInTicks * 0.08F) * 0.08F;
        forearmRight.xRot += -0.65F - Mth.sin(ageInTicks * 0.08F) * 0.08F;

        float tailSway = Mth.sin(ageInTicks * 0.07F * speedFactor) * 0.10F
                + Mth.sin(walk) * 0.10F * amount;
        tail1.xRot += -0.10F;
        tail2.xRot += -0.06F;
        tail3.xRot += 0.02F;
        tail4.xRot += 0.08F;
        tail1.yRot += tailSway;
        tail2.yRot += tailSway * 1.2F;
        tail3.yRot += tailSway * 1.4F;
        tail4.yRot += tailSway * 1.6F;

        neck.xRot += -0.10F;
        head.yRot += Mth.clamp(netHeadYaw, -45.0F, 45.0F) * Mth.DEG_TO_RAD;
        head.xRot += Mth.clamp(headPitch, -30.0F, 40.0F) * Mth.DEG_TO_RAD
                + Mth.sin(walk * 2.0F) * 0.04F * amount;
        jaw.xRot += 0.08F + breathe * 1.5F + (enraged ? 0.18F : 0.0F);

        // --- poses dos ataques (telegraph -> golpe -> recuperacao)
        int state = entity.getAttackState();
        float t = entity.getAttackTicks();
        if (state == TiranoDePedraEntity.STATE_BITE) {
                float windup = ease(t, 0, 18);
                float strike = ease(t, 18, 23);
                float recover = ease(t, 30, 52);
                float pose = windup * (1.0F - strike);
                head.xRot += -0.55F * pose + 0.65F * strike * (1.0F - recover);
                neck.xRot += -0.30F * pose + 0.35F * strike * (1.0F - recover);
                body.xRot += -0.14F * pose + 0.18F * strike * (1.0F - recover);
                root.y += 3.0F * pose;
                jaw.xRot += 0.95F * pose - 0.08F * strike;
                if (t > 26 && t < 44) {
                    head.yRot += Mth.sin(t * 1.4F) * 0.14F * (1.0F - recover);
                }
            }
        else if (state == TiranoDePedraEntity.STATE_TAIL) {
                float windup = ease(t, 0, 20);
                float spin = ease(t, 20, 26) * (1.0F - ease(t, 40, 56));
                body.yRot += 0.55F * windup * (1.0F - spin);
                body.zRot += 0.16F * spin;
                root.y += 2.5F * windup * (1.0F - spin) + 1.5F * spin;
                float curl = windup * (1.0F - spin);
                tail1.yRot += -0.45F * curl;
                tail2.yRot += -0.50F * curl;
                tail3.yRot += -0.55F * curl;
                tail4.yRot += -0.60F * curl;
                tail1.xRot += -0.08F * spin;
                tail2.xRot += -0.05F * spin;
                jaw.xRot += 0.35F * spin + 0.25F * ease(t, 44, 60);
                head.xRot += 0.20F * windup;
            }
        else if (state == TiranoDePedraEntity.STATE_LEAP) {
                float crouch = ease(t, 0, 26);
                float air = ease(t, 26, 34);
                root.y += 7.0F * crouch * (1.0F - air);
                body.xRot += 0.28F * crouch * (1.0F - air) - 0.22F * air;
                legLeft.xRot += -0.55F * crouch * (1.0F - air) + 0.45F * air;
                legRight.xRot += -0.55F * crouch * (1.0F - air) + 0.45F * air;
                shinLeft.xRot += 0.85F * crouch;
                shinRight.xRot += 0.85F * crouch;
                head.xRot += 0.30F * crouch * (1.0F - air) - 0.15F * air;
                jaw.xRot += 0.55F * crouch;
                tail1.xRot += 0.30F * crouch - 0.25F * air;
                armLeft.xRot += 0.70F * air;
                armRight.xRot += 0.70F * air;
            }
        else if (state == TiranoDePedraEntity.STATE_SHOCKWAVE) {
                float land = 1.0F - ease(t, 0, 26);
                root.y += 6.0F * land;
                body.xRot += 0.30F * land;
                legLeft.xRot += -0.45F * land;
                legRight.xRot += -0.45F * land;
                shinLeft.xRot += 0.70F * land;
                shinRight.xRot += 0.70F * land;
                head.xRot += 0.35F * land;
                jaw.xRot += 0.45F * land + 0.20F * ease(t, 26, 50);
                tail1.xRot += 0.35F * land;
            }
        else if (state == TiranoDePedraEntity.STATE_ROAR) {
                float up = ease(t, 0, 20) * (1.0F - ease(t, 38, 58));
                head.xRot += -0.75F * up;
                neck.xRot += -0.35F * up;
                body.xRot += -0.20F * up;
                jaw.xRot += 1.05F * up;
                armLeft.zRot += 0.95F * up;
                armRight.zRot -= 0.95F * up;
                armLeft.xRot += -0.50F * up;
                armRight.xRot += -0.50F * up;
                root.y += -1.5F * up + Mth.sin(t * 2.2F) * 0.5F * up;
                head.yRot += Mth.sin(t * 1.8F) * 0.06F * up;
            }
        else if (state == TiranoDePedraEntity.STATE_CHARGE) {
                if (t < 30) {
                    float windup = ease(t, 0, 14);
                    body.xRot += 0.22F * windup;
                    head.xRot += 0.38F * windup;
                    neck.xRot += 0.20F * windup;
                    root.y += 3.5F * windup;
                    jaw.xRot += 0.40F * windup;
                    // Raspa a pata direita no chao (telegraph classico)
                    legRight.xRot += Mth.sin(t * 0.85F) * 0.65F * windup;
                    shinRight.xRot += Math.max(0.0F, Mth.cos(t * 0.85F)) * 0.7F * windup;
                    tail1.yRot += Mth.sin(t * 0.5F) * 0.16F * windup;
                } else if (t <= 58) {
                    float gallop = ageInTicks * 0.85F;
                    body.xRot += 0.32F;
                    head.xRot += 0.25F;
                    jaw.xRot += 0.55F;
                    root.y += Mth.abs(Mth.sin(gallop)) * 2.4F;
                    legLeft.xRot += Mth.cos(gallop) * 0.95F;
                    legRight.xRot += Mth.cos(gallop + 0.6F) * 0.95F;
                    shinLeft.xRot += Math.max(0.0F, -Mth.sin(gallop)) * 1.0F;
                    shinRight.xRot += Math.max(0.0F, -Mth.sin(gallop + 0.6F)) * 1.0F;
                    tail1.yRot *= 0.3F;
                    tail2.yRot *= 0.3F;
                    tail3.yRot *= 0.3F;
                    tail4.yRot *= 0.3F;
                } else {
                    float recover = 1.0F - ease(t, 58, 84);
                    body.xRot += 0.15F * recover;
                    jaw.xRot += 0.45F * recover;
                    head.xRot += 0.20F * recover;
                }
            }
        else if (state == TiranoDePedraEntity.STATE_STOMP) {
                float raise = ease(t, 0, 16);
                float slam = ease(t, 16, 19);
                float pose = raise * (1.0F - slam);
                legRight.xRot += -1.15F * pose + 0.12F * slam * (1.0F - ease(t, 26, 46));
                shinRight.xRot += 0.55F * pose;
                body.zRot += 0.14F * pose - 0.10F * slam * (1.0F - ease(t, 26, 46));
                body.xRot += -0.10F * pose + 0.16F * slam * (1.0F - ease(t, 26, 46));
                root.y += -1.0F * pose + 2.5F * slam * (1.0F - ease(t, 26, 46));
                jaw.xRot += 0.40F * pose;
                head.xRot += -0.15F * pose + 0.25F * slam * (1.0F - ease(t, 26, 46));
            }
        else if (state == TiranoDePedraEntity.STATE_STUNNED) {
                float sway = Mth.sin(ageInTicks * 0.12F) * 0.16F;
                head.xRot += 0.62F;
                head.yRot += sway;
                neck.xRot += 0.30F;
                body.xRot += 0.14F;
                body.zRot += sway * 0.5F;
                jaw.xRot += 0.45F;
                armLeft.zRot += 0.45F;
                armRight.zRot -= 0.45F;
                root.y += 2.0F;
            }

        if (entity.isDeadOrDying()) {
            head.xRot += 0.55F;
            jaw.xRot += 0.65F;
            armLeft.zRot += 0.6F;
            armRight.zRot -= 0.6F;
        }
    }

    @Override
    public void renderToBuffer(PoseStack poseStack, VertexConsumer buffer, int packedLight,
                               int packedOverlay, float red, float green, float blue, float alpha) {
        root.render(poseStack, buffer, packedLight, packedOverlay, red, green, blue, alpha);
    }
}
