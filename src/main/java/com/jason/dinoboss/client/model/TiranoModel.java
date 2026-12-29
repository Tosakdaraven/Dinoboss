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
                .texOffs(208, 16).addBox(-12, -6, -16, 24, 8, 34)
                // peitoral e placas dos ombros/quadril (volume da referencia)
                .texOffs(0, 0).addBox(-13, -18, -23, 26, 20, 6)
                .texOffs(192, 16).addBox(-18, -22, -18, 6, 12, 14)
                .texOffs(192, 16).addBox(12, -22, -18, 6, 12, 14)
                .texOffs(192, 16).addBox(-18, -20, 8, 6, 11, 13)
                .texOffs(192, 16).addBox(12, -20, 8, 6, 11, 13);
        // Espinhos/placas ao longo das costas (fileira central maior,
        // duas fileiras laterais desencontradas, como na referencia)
        for (int i = 0; i < 6; i++) {
            int z = -18 + i * 8;
            int h = 12 - Math.abs(i - 2);
            bodyCubes.texOffs(192, 16).addBox(-3, -20 - h, z, 6, h, 7);
            bodyCubes.texOffs(192, 16).addBox(-10, -27, z + 4, 5, 8, 6);
            bodyCubes.texOffs(192, 16).addBox(5, -27, z + 4, 5, 8, 6);
            bodyCubes.texOffs(192, 16).addBox(-15, -23, z + 1, 4, 6, 5);
            bodyCubes.texOffs(192, 16).addBox(11, -23, z + 1, 4, 6, 5);
        }
        PartDefinition body = root.addOrReplaceChild("body", bodyCubes,
                PartPose.offset(0, -40, 2));

        // ------------------------------------------------------------ pescoco/cabeca
        PartDefinition neck = body.addOrReplaceChild("neck", CubeListBuilder.create()
                        .texOffs(0, 80).addBox(-11, -12, -10, 22, 20, 16)
                        .texOffs(192, 16).addBox(-3, -21, -4, 6, 10, 7)
                        .texOffs(192, 16).addBox(-3, -20, 4, 6, 9, 6)
                        .texOffs(192, 16).addBox(-14, -16, -2, 5, 8, 8)
                        .texOffs(192, 16).addBox(9, -16, -2, 5, 8, 8),
                PartPose.offset(0, -16, -18));

        CubeListBuilder headCubes = CubeListBuilder.create()
                .texOffs(0, 120).addBox(-11, -14, -24, 22, 16, 30)
                .texOffs(110, 120).addBox(-9, -8, -32, 18, 10, 10)
                // focinho afunilando + ponte do nariz em placas
                .texOffs(110, 120).addBox(-7, -6, -36, 14, 8, 5)
                .texOffs(192, 16).addBox(-4, -12, -30, 8, 4, 12)
                .texOffs(192, 16).addBox(-3, -15, -20, 6, 4, 9)
                // bochechas/mandibula larga e espinhos atras da cabeca
                .texOffs(0, 120).addBox(-13, -6, -14, 4, 10, 14)
                .texOffs(0, 120).addBox(9, -6, -14, 4, 10, 14)
                .texOffs(192, 16).addBox(-12, -16, -4, 4, 7, 6)
                .texOffs(192, 16).addBox(8, -16, -4, 4, 7, 6)
                .texOffs(192, 16).addBox(-2, -19, -6, 5, 7, 6)
                // interior da boca (laranja)
                .texOffs(224, 0).addBox(-8, -1, -29, 16, 3, 25)
                // olhos laranja brilhantes
                .texOffs(192, 0).addBox(-12, -10, -21, 2, 5, 7)
                .texOffs(192, 0).addBox(10, -10, -21, 2, 5, 7)
                // sobrancelhas de pedra pesadas (olhar de boss)
                .texOffs(192, 16).addBox(-13, -15, -22, 5, 4, 10)
                .texOffs(192, 16).addBox(8, -15, -22, 5, 4, 10);
        // Dentes superiores: frente + fileiras laterais, presas maiores
        for (int i = 0; i < 5; i++) {
            int x = -7 + i * 3;
            headCubes.texOffs(208, 0).addBox(x, 2, -33, 3, 6, 3);
        }
        for (int i = 0; i < 4; i++) {
            int z = -28 + i * 6;
            int len = i == 0 ? 8 : 6;
            headCubes.texOffs(208, 0).addBox(-10, 2, z, 3, len, 3);
            headCubes.texOffs(208, 0).addBox(7, 2, z, 3, len, 3);
        }
        PartDefinition head = neck.addOrReplaceChild("head", headCubes,
                PartPose.offset(0, -8, -8));

        CubeListBuilder jawCubes = CubeListBuilder.create()
                .texOffs(110, 145).addBox(-9, 0, -28, 18, 6, 30)
                // queixo afunilado + interior da boca na mandibula
                .texOffs(110, 145).addBox(-7, 1, -33, 14, 5, 6)
                .texOffs(224, 0).addBox(-7, -1, -27, 14, 2, 23);
        for (int i = 0; i < 5; i++) {
            int x = -7 + i * 3;
            jawCubes.texOffs(208, 0).addBox(x, -5, -30, 3, 5, 3);
        }
        for (int i = 0; i < 3; i++) {
            int z = -24 + i * 7;
            jawCubes.texOffs(208, 0).addBox(-9, -5, z, 3, 5, 3);
            jawCubes.texOffs(208, 0).addBox(6, -5, z, 3, 5, 3);
        }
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
                        .texOffs(192, 16).addBox(-2, -9, 4, 4, 5, 5)
                        .texOffs(192, 16).addBox(-2, -8, 12, 4, 5, 5)
                        // ponta da cauda afunilando com espinhos laterais
                        .texOffs(180, 215).addBox(-3, -3, 20, 6, 6, 8)
                        .texOffs(192, 16).addBox(-6, -2, 22, 3, 4, 5)
                        .texOffs(192, 16).addBox(3, -2, 22, 3, 4, 5),
                PartPose.offset(0, -1, 20));

        return LayerDefinition.create(mesh, 256, 256);
    }

    private static void addArm(PartDefinition body, String armName, String forearmName, int x) {
        PartDefinition arm = body.addOrReplaceChild(armName, CubeListBuilder.create()
                        .texOffs(170, 90).addBox(-3, 0, -3, 6, 14, 7),
                PartPose.offset(x, -12, -12));
        // Garras das maos afiadas: camadas cada vez menores e mais
        // baixas, terminando em ponta (nada de unha quadrada)
        CubeListBuilder forearm = CubeListBuilder.create()
                .texOffs(200, 90).addBox(-2.5F, 0, -2.5F, 5, 12, 6);
        for (int claw = 0; claw < 2; claw++) {
            float cx = claw == 0 ? -2.0F : 1.0F;
            forearm.texOffs(240, 0).addBox(cx, 10.5F, -5.5F, 2, 3.5F, 3)
                    .texOffs(240, 0).addBox(cx + 0.3F, 12.0F, -7.5F, 1.4F, 2.4F, 2.4F)
                    .texOffs(240, 0).addBox(cx + 0.6F, 13.2F, -9.2F, 0.8F, 1.4F, 2.0F);
        }
        arm.addOrReplaceChild(forearmName, forearm, PartPose.offset(0, 14, 0));
    }

    private static void addLeg(PartDefinition root, String legName, String shinName,
                               String footName, int x) {
        // Perna longa e articulada (v1.2.0): coxa musculosa, joelho,
        // canela afunilando, tornozelo e pe digitigrado com dedos.
        // Pivo do quadril 6px mais alto que na v1.1.0 (perna mais longa,
        // corpo acompanha) e o pe continua plantando no chao (y=24).
        PartDefinition leg = root.addOrReplaceChild(legName, CubeListBuilder.create()
                        .texOffs(150, 40).addBox(-8, -8, -9, 16, 27, 20)
                        // placa da coxa, musculo traseiro e joelho de pedra
                        .texOffs(192, 16).addBox(-9, -6, -11, 18, 10, 5)
                        .texOffs(150, 40).addBox(-7, 2, 8, 14, 16, 6)
                        .texOffs(192, 16).addBox(-7, 13, -12, 14, 8, 5),
                PartPose.offset(x, -42, 6));
        PartDefinition shin = leg.addOrReplaceChild(shinName, CubeListBuilder.create()
                        .texOffs(150, 90).addBox(-6, 0, -6, 12, 19, 13)
                        // panturrilha e tornozelo mais fino (articulacao visivel)
                        .texOffs(150, 90).addBox(-5, 1, 4, 10, 11, 5)
                        .texOffs(192, 16).addBox(-5, 15, -7, 10, 5, 4),
                PartPose.offset(0, 19, 2));
        CubeListBuilder foot = CubeListBuilder.create()
                .texOffs(90, 90).addBox(-7, 0, -14, 14, 6, 20)
                // metatarso elevado: o pe apoia nos dedos, nao na sola toda
                .texOffs(90, 90).addBox(-6, -3, -4, 12, 4, 10);
        // Garras dos pes afiadas e curvas: base grossa, meio menor e
        // ponta fina descendo para frente (sem unha quadrada)
        for (int i = 0; i < 3; i++) {
            float cx = -6 + i * 5;
            foot.texOffs(240, 0).addBox(cx, 0.5F, -19, 3.4F, 4.5F, 5)
                    .texOffs(240, 0).addBox(cx + 0.4F, 1.2F, -23, 2.6F, 3.4F, 4)
                    .texOffs(240, 0).addBox(cx + 0.8F, 2.2F, -26.2F, 1.7F, 2.2F, 3.4F)
                    .texOffs(240, 0).addBox(cx + 1.15F, 3.4F, -28.8F, 0.9F, 1.2F, 2.8F);
        }
        // garra traseira tambem pontiaguda
        foot.texOffs(240, 0).addBox(-2, 1, 5, 3, 3, 3.5F)
                .texOffs(240, 0).addBox(-1.5F, 1.8F, 8.2F, 2, 2, 2.8F)
                .texOffs(240, 0).addBox(-1.1F, 2.8F, 10.6F, 1.1F, 1.2F, 2.2F);
        shin.addOrReplaceChild(footName, foot, PartPose.offset(0, 17, -2));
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
        body.x = 0;
        root.y = 24.0F;
        root.xRot = 0;
        root.yRot = 0;
        root.zRot = 0;
    }

    // Suavizacao entre frames: a pose alvo e calculada por tick, mas o que
    // aparece na tela desliza ate ela (sem o movimento duro de 20 fps)
    private int smoothEntityId = -1;
    private float smoothAge = -1.0F;
    private float[][] smoothPose;
    private float charFactor; // 0 = normal, 1 = carbonizado/cinza (morte)

    private ModelPart[] allParts() {
        return new ModelPart[]{root, body, neck, head, jaw, armLeft, armRight,
                forearmLeft, forearmRight, legLeft, legRight, shinLeft, shinRight,
                footLeft, footRight, tail1, tail2, tail3, tail4};
    }

    private void applySmoothing(TiranoDePedraEntity entity, float ageInTicks) {
        ModelPart[] parts = allParts();
        if (smoothPose == null || smoothEntityId != entity.getId()
                || ageInTicks < smoothAge || ageInTicks - smoothAge > 4.0F) {
            smoothPose = new float[parts.length][4];
            for (int i = 0; i < parts.length; i++) {
                smoothPose[i][0] = parts[i].xRot;
                smoothPose[i][1] = parts[i].yRot;
                smoothPose[i][2] = parts[i].zRot;
                smoothPose[i][3] = parts[i].y;
            }
            smoothEntityId = entity.getId();
            smoothAge = ageInTicks;
            return;
        }
        float dt = Math.max(0.0F, ageInTicks - smoothAge);
        smoothAge = ageInTicks;
        // Constante de tempo curta: fluido sem ficar "atrasado" no golpe
        float alpha = 1.0F - (float) Math.exp(-dt * 1.35F);
        for (int i = 0; i < parts.length; i++) {
            smoothPose[i][0] += (parts[i].xRot - smoothPose[i][0]) * alpha;
            smoothPose[i][1] += (parts[i].yRot - smoothPose[i][1]) * alpha;
            smoothPose[i][2] += (parts[i].zRot - smoothPose[i][2]) * alpha;
            smoothPose[i][3] += (parts[i].y - smoothPose[i][3]) * alpha;
            parts[i].xRot = smoothPose[i][0];
            parts[i].yRot = smoothPose[i][1];
            parts[i].zRot = smoothPose[i][2];
            parts[i].y = smoothPose[i][3];
        }
    }

    /**
     * Um ciclo completo de passada de uma perna (fase 0..1):
     * apoio (0 a 0,55) com o pe plantado empurrando o corpo, depois
     * balanco (0,55 a 1): sai do chao pelos dedos, dobra joelho e
     * tornozelo, avanca e planta o pe de novo. Devolve o peso de
     * apoio (0..1) para o corpo transferir o peso para esta perna.
     */
    private float animateLeg(ModelPart thigh, ModelPart shin, ModelPart foot,
                             float phase, float gait) {
        final float stanceEnd = 0.55F;
        final float hipAmp = 0.50F * gait;
        float hip;
        float knee;
        float ankle;
        float support;
        if (phase < stanceEnd) {
            // APOIO: pe plantado, quadril vai de frente para tras quase
            // em velocidade constante (e o que nao deixa o pe patinar)
            float s = phase / stanceEnd;
            hip = Mth.lerp(s - 0.10F * Mth.sin(s * (float) Math.PI) * (1.0F - s),
                    -hipAmp, hipAmp);
            // Joelho: cede um pouco ao receber o peso, estica empurrando
            knee = 0.10F + 0.16F * Mth.sin(Mth.clamp(s * 1.6F, 0.0F, 1.0F)
                    * (float) Math.PI) * gait
                    - 0.08F * ease(s, 0.7F, 1.0F) * gait;
            // Tornozelo: pe plano no chao e, no fim, empurra com os dedos
            ankle = -(hip + knee) + 0.55F * ease(s, 0.78F, 1.0F) * gait
                    - 0.12F * (1.0F - ease(s, 0.0F, 0.18F)) * gait;
            support = Mth.sin(Mth.clamp(s, 0.0F, 1.0F) * (float) Math.PI);
        } else {
            // BALANCO: levanta, dobra, avanca e prepara para plantar
            float s = (phase - stanceEnd) / (1.0F - stanceEnd);
            float swing = s * s * (3.0F - 2.0F * s);
            hip = Mth.lerp(swing, hipAmp, -hipAmp);
            // Joelho dobra forte no meio para o pe nao arrastar no chao
            knee = 0.10F + (float) Math.pow(Mth.sin(s * (float) Math.PI), 1.3F)
                    * 1.25F * gait;
            // Dedos apontam para baixo ao sair, depois o pe nivela
            // para plantar plano no toque seguinte
            ankle = 0.45F * (1.0F - ease(s, 0.0F, 0.45F)) * gait
                    - (hip + knee) * ease(s, 0.55F, 1.0F)
                    - 0.10F * ease(s, 0.8F, 1.0F) * gait;
            support = 0.0F;
        }
        thigh.xRot += hip;
        shin.xRot += knee;
        foot.xRot += ankle;
        // Quadril gira de leve acompanhando a passada
        thigh.yRot += Mth.sin(phase * 2.0F * (float) Math.PI) * 0.05F * gait;
        return support;
    }

    @Override
    public void setupAnim(TiranoDePedraEntity entity, float limbSwing, float limbSwingAmount,
                          float ageInTicks, float netHeadYaw, float headPitch) {
        resetPose();
        float amount = Mth.clamp(limbSwingAmount, 0.0F, 1.0F);
        float walk = limbSwing * 0.38F;
        boolean enraged = entity.isEnraged();
        float speedFactor = enraged ? 1.3F : 1.0F;
        int state = entity.getAttackState();
        // Tempo continuo do ataque (tick + fracao do frame): poses deslizam
        float t = entity.getAttackTicks() + (ageInTicks - Mth.floor(ageInTicks));

        // --- base: respirar e andar com ciclo de passada por fases,
        //     no estilo dos dinossauros bem animados (Fossils and
        //     Archeology, Alex's Mobs): cada perna tem apoio (pe plantado
        //     empurrando o corpo) e balanco (levanta, dobra o joelho,
        //     avanca e planta de novo), uma de cada vez.
        //
        //     Pe sem patinar: o limbSwing do jogo avanca ~4 por bloco
        //     andado. Com a perna longa e amplitude de quadril de
        //     0,50 rad, um ciclo completo cobre ~4 blocos, entao a fase
        //     avanca ~2*PI/(4*4) por unidade de limbSwing: o pe de apoio
        //     anda para tras na mesma velocidade que o corpo vai para
        //     frente, plantado no chao.
        float breathe = Mth.sin(ageInTicks * 0.055F * speedFactor) * 0.02F;
        body.xRot += 0.06F + breathe;

        float gait = Mth.clamp(amount * 1.5F, 0.0F, 1.0F);
        float cycle = walk / (2.0F * (float) Math.PI);
        float phaseLeft = cycle - Mth.floor(cycle);
        float phaseRight = phaseLeft + 0.5F;
        if (phaseRight >= 1.0F) {
            phaseRight -= 1.0F;
        }
        float stanceLeft = animateLeg(legLeft, shinLeft, footLeft, phaseLeft, gait);
        float stanceRight = animateLeg(legRight, shinRight, footRight, phaseRight, gait);

        // Peso do corpo: transfere para a perna de apoio (rola e desloca
        // o quadril para o lado dela) e o corpo sobe/desce a cada passo:
        // baixo no apoio duplo, alto empurrado pela perna esticada.
        float weight = (stanceLeft - stanceRight) * gait;
        body.zRot += weight * 0.075F;
        body.x += weight * 1.6F;
        body.yRot += Mth.sin(walk) * 0.055F * gait;
        float bob = (0.5F - 0.5F * Mth.cos(walk * 2.0F)) * 1.9F * gait;
        root.y += (bob * 0.7F - 0.65F) * gait;
        body.xRot += Mth.sin(walk * 2.0F - 0.6F) * 0.028F * gait;
        // Parado: balanco de peso bem leve, respirando (nunca estatua)
        body.zRot += Mth.sin(ageInTicks * 0.021F) * 0.012F * (1.0F - gait);
        body.x += Mth.sin(ageInTicks * 0.021F) * 0.5F * (1.0F - gait);

        // Bracinhos balancam contra a perna do mesmo lado
        armLeft.xRot += Mth.sin(walk) * 0.38F * gait - 0.25F;
        armRight.xRot += -Mth.sin(walk) * 0.38F * gait - 0.25F;
        armLeft.zRot += 0.18F + Mth.sin(walk) * 0.05F * gait;
        armRight.zRot -= 0.18F - Mth.sin(walk) * 0.05F * gait;
        forearmLeft.xRot += -0.65F + Mth.sin(ageInTicks * 0.07F) * 0.08F
                + Math.max(0.0F, Mth.sin(walk)) * 0.18F * gait;
        forearmRight.xRot += -0.65F - Mth.sin(ageInTicks * 0.07F) * 0.08F
                + Math.max(0.0F, -Mth.sin(walk)) * 0.18F * gait;

        // Cauda contra-balanca o quadril, com atraso de segmento em
        // segmento (chicote suave), e sobe/desce contra o bob do corpo
        float swayBase = ageInTicks * 0.065F * speedFactor;
        tail1.xRot += -0.10F - Mth.sin(walk * 2.0F - 0.6F) * 0.045F * gait;
        tail2.xRot += -0.06F - Mth.sin(walk * 2.0F - 1.1F) * 0.04F * gait;
        tail3.xRot += 0.02F - Mth.sin(walk * 2.0F - 1.6F) * 0.035F * gait;
        tail4.xRot += 0.08F - Mth.sin(walk * 2.0F - 2.1F) * 0.03F * gait;
        tail1.yRot += Mth.sin(swayBase) * 0.09F - Mth.sin(walk - 0.5F) * 0.11F * gait;
        tail2.yRot += Mth.sin(swayBase - 0.55F) * 0.12F - Mth.sin(walk - 1.0F) * 0.13F * gait;
        tail3.yRot += Mth.sin(swayBase - 1.1F) * 0.14F - Mth.sin(walk - 1.5F) * 0.15F * gait;
        tail4.yRot += Mth.sin(swayBase - 1.65F) * 0.16F - Mth.sin(walk - 2.0F) * 0.17F * gait;

        // Cabeca estabilizada: compensa o bob e o balanco do corpo
        neck.xRot += -0.10F - Mth.sin(walk * 2.0F - 0.6F) * 0.04F * gait;
        neck.zRot += -weight * 0.05F;
        head.yRot += Mth.clamp(netHeadYaw, -45.0F, 45.0F) * Mth.DEG_TO_RAD;
        head.xRot += Mth.clamp(headPitch, -30.0F, 40.0F) * Mth.DEG_TO_RAD
                - Mth.sin(walk * 2.0F - 0.6F) * 0.055F * gait;
        jaw.xRot += 0.08F + breathe * 1.5F + (enraged ? 0.18F : 0.0F);

        charFactor = 0.0F;

        // --- poses dos ataques: preparacao -> delay de leitura -> golpe
        //     -> recuperacao (tudo com easing, sem corte)
        if (state == TiranoDePedraEntity.STATE_BITE) {
            float windup = ease(t, 0, 14);
            float hold = ease(t, 14, 19);
            float strike = ease(t, 19, 23);
            float recover = ease(t, 27, 44);
            float pose = windup * (1.0F - strike);
            float tremble = Mth.sin(t * 2.4F) * 0.012F * hold * (1.0F - strike);
            head.xRot += -0.55F * pose + 0.65F * strike * (1.0F - recover) + tremble;
            neck.xRot += -0.30F * pose + 0.35F * strike * (1.0F - recover);
            body.xRot += -0.14F * pose + 0.18F * strike * (1.0F - recover);
            root.y += 3.0F * pose;
            jaw.xRot += 0.95F * pose - 0.08F * strike;
            if (t > 24 && t < 36) {
                head.yRot += Mth.sin(t * 1.3F) * 0.13F * (1.0F - recover);
            }
        } else if (state == TiranoDePedraEntity.STATE_TAIL) {
            float windup = ease(t, 0, 16);
            float spin = ease(t, 21, 26) * (1.0F - ease(t, 36, 48));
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
            jaw.xRot += 0.35F * spin + 0.25F * ease(t, 40, 52);
            head.xRot += 0.20F * windup;
        } else if (state == TiranoDePedraEntity.STATE_LEAP) {
            float crouch = ease(t, 0, 20);
            float air = ease(t, 25, 32);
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
        } else if (state == TiranoDePedraEntity.STATE_SHOCKWAVE) {
            float land = 1.0F - ease(t, 0, 20);
            root.y += 6.0F * land;
            body.xRot += 0.30F * land;
            legLeft.xRot += -0.45F * land;
            legRight.xRot += -0.45F * land;
            shinLeft.xRot += 0.70F * land;
            shinRight.xRot += 0.70F * land;
            head.xRot += 0.35F * land;
            jaw.xRot += 0.45F * land + 0.20F * ease(t, 20, 40);
            tail1.xRot += 0.35F * land;
        } else if (state == TiranoDePedraEntity.STATE_ROAR) {
            float up = ease(t, 0, 17) * (1.0F - ease(t, 32, 48));
            head.xRot += -0.75F * up;
            neck.xRot += -0.35F * up;
            body.xRot += -0.20F * up;
            jaw.xRot += 1.05F * up;
            armLeft.zRot += 0.95F * up;
            armRight.zRot -= 0.95F * up;
            armLeft.xRot += -0.50F * up;
            armRight.xRot += -0.50F * up;
            root.y += -1.5F * up + Mth.sin(t * 2.0F) * 0.5F * up;
            head.yRot += Mth.sin(t * 1.6F) * 0.06F * up;
        } else if (state == TiranoDePedraEntity.STATE_CHARGE) {
            if (t < 27) {
                float windup = ease(t, 0, 13);
                body.xRot += 0.22F * windup;
                head.xRot += 0.38F * windup;
                neck.xRot += 0.20F * windup;
                root.y += 3.5F * windup;
                jaw.xRot += 0.40F * windup;
                // Raspa a pata direita no chao (telegraph classico)
                legRight.xRot += Mth.sin(t * 0.8F) * 0.65F * windup;
                shinRight.xRot += Math.max(0.0F, Mth.cos(t * 0.8F)) * 0.7F * windup;
                tail1.yRot += Mth.sin(t * 0.45F) * 0.16F * windup;
            } else if (t <= 50) {
                float gallop = ageInTicks * 0.8F;
                body.xRot += 0.32F;
                head.xRot += 0.25F;
                jaw.xRot += 0.55F;
                root.y += Mth.abs(Mth.sin(gallop)) * 2.4F;
                // Corrida da investida usa o mesmo ciclo de passada,
                // so que maior e mais rapido (substitui o andar)
                float runCycle = gallop / (2.0F * (float) Math.PI);
                float runPhase = runCycle - Mth.floor(runCycle);
                legLeft.xRot = 0; shinLeft.xRot = 0; footLeft.xRot = 0;
                legRight.xRot = 0; shinRight.xRot = 0; footRight.xRot = 0;
                animateLeg(legLeft, shinLeft, footLeft, runPhase, 1.45F);
                animateLeg(legRight, shinRight, footRight,
                        runPhase < 0.5F ? runPhase + 0.5F : runPhase - 0.5F, 1.45F);
                tail1.yRot *= 0.3F;
                tail2.yRot *= 0.3F;
                tail3.yRot *= 0.3F;
                tail4.yRot *= 0.3F;
            } else {
                float recover = 1.0F - ease(t, 50, 68);
                body.xRot += 0.15F * recover;
                jaw.xRot += 0.45F * recover;
                head.xRot += 0.20F * recover;
            }
        } else if (state == TiranoDePedraEntity.STATE_STOMP) {
            float raise = ease(t, 0, 13);
            float slam = ease(t, 17, 20);
            float pose = raise * (1.0F - slam);
            float tremble = Mth.sin(t * 2.6F) * 0.02F * ease(t, 13, 17) * (1.0F - slam);
            legRight.xRot += -1.15F * pose + tremble
                    + 0.12F * slam * (1.0F - ease(t, 25, 40));
            shinRight.xRot += 0.55F * pose;
            body.zRot += 0.14F * pose - 0.10F * slam * (1.0F - ease(t, 25, 40));
            body.xRot += -0.10F * pose + 0.16F * slam * (1.0F - ease(t, 25, 40));
            root.y += -1.0F * pose + 2.5F * slam * (1.0F - ease(t, 25, 40));
            jaw.xRot += 0.40F * pose;
            head.xRot += -0.15F * pose + 0.25F * slam * (1.0F - ease(t, 25, 40));
        } else if (state == TiranoDePedraEntity.STATE_STUNNED) {
            float sway = Mth.sin(ageInTicks * 0.11F) * 0.16F;
            head.xRot += 0.62F;
            head.yRot += sway;
            neck.xRot += 0.30F;
            body.xRot += 0.14F;
            body.zRot += sway * 0.5F;
            jaw.xRot += 0.45F;
            armLeft.zRot += 0.45F;
            armRight.zRot -= 0.45F;
            root.y += 2.0F;
        } else if (state == TiranoDePedraEntity.STATE_SLEEPING) {
            // Dormindo deitado no centro da arena: corpo baixo, cabeca
            // no chao, pernas dobradas, cauda enrolada, respirando devagar
            float sleepBreath = Mth.sin(ageInTicks * 0.028F) * 0.018F;
            root.y += 13.0F;
            body.xRot += 0.30F + sleepBreath;
            body.zRot += 0.10F;
            neck.xRot += 0.55F + sleepBreath * 1.5F;
            head.xRot += 0.48F;
            head.zRot += 0.16F;
            jaw.xRot = 0.02F;
            legLeft.xRot += -0.95F;
            legRight.xRot += -0.75F;
            shinLeft.xRot += 1.35F;
            shinRight.xRot += 1.15F;
            footLeft.xRot += -0.35F;
            footRight.xRot += -0.25F;
            armLeft.xRot += 0.55F;
            armRight.xRot += 0.40F;
            forearmLeft.xRot += -0.25F;
            forearmRight.xRot += -0.35F;
            tail1.yRot += 0.55F;
            tail2.yRot += 0.60F;
            tail3.yRot += 0.65F;
            tail4.yRot += 0.70F;
            tail1.xRot += 0.22F;
        } else if (state == TiranoDePedraEntity.STATE_INTRO) {
            // Cutscene de entrada: levanta do sono, encara o player e
            // ruge com os olhos pegando fogo
            float rise = ease(t, 4, 34);
            float roar = ease(t, 32, 42) * (1.0F - ease(t, 62, 78));
            float down = 1.0F - rise;
            root.y += 13.0F * down - 1.5F * roar;
            body.xRot += 0.30F * down - 0.22F * roar;
            body.zRot += 0.10F * down;
            neck.xRot += 0.55F * down - 0.38F * roar;
            head.xRot += 0.48F * down - 0.80F * roar;
            head.zRot += 0.16F * down;
            jaw.xRot += 0.02F * down + 1.10F * roar + 0.25F * rise * (1.0F - roar);
            legLeft.xRot += -0.95F * down;
            legRight.xRot += -0.75F * down;
            shinLeft.xRot += 1.35F * down;
            shinRight.xRot += 1.15F * down;
            footLeft.xRot += -0.35F * down;
            footRight.xRot += -0.25F * down;
            armLeft.xRot += 0.55F * down - 0.55F * roar;
            armRight.xRot += 0.40F * down - 0.55F * roar;
            armLeft.zRot += 1.0F * roar;
            armRight.zRot -= 1.0F * roar;
            tail1.yRot += 0.55F * down + Mth.sin(t * 0.35F) * 0.18F * roar;
            tail2.yRot += 0.60F * down + Mth.sin(t * 0.35F - 0.5F) * 0.20F * roar;
            tail3.yRot += 0.65F * down + Mth.sin(t * 0.35F - 1.0F) * 0.22F * roar;
            tail4.yRot += 0.70F * down + Mth.sin(t * 0.35F - 1.5F) * 0.24F * roar;
            tail1.xRot += 0.22F * down - 0.12F * roar;
            head.yRot += Mth.sin(t * 1.4F) * 0.05F * roar;
            root.y += Mth.sin(t * 2.0F) * 0.45F * roar;
        } else if (state == TiranoDePedraEntity.STATE_DYING) {
            // Cremacao: tomba de lado, queima tremendo, depois afunda
            // e se desfaz em po (o encolhimento fica no renderer)
            float collapse = ease(t, 0, 36);
            float burn = ease(t, 30, 110);
            float ash = ease(t, 110, 175);
            root.zRot += 0.62F * collapse;
            root.xRot += 0.10F * collapse;
            root.y += 9.0F * collapse + 14.0F * ash;
            body.xRot += 0.22F * collapse;
            neck.xRot += 0.35F * collapse;
            head.xRot += 0.55F * collapse;
            head.zRot += 0.30F * collapse;
            jaw.xRot += 0.70F * ease(t, 0, 20) * (1.0F - ease(t, 60, 120));
            legLeft.xRot += -0.50F * collapse;
            legRight.xRot += 0.35F * collapse;
            shinLeft.xRot += 0.80F * collapse;
            shinRight.xRot += 0.45F * collapse;
            armLeft.zRot += 0.70F * collapse;
            armRight.zRot -= 0.40F * collapse;
            tail1.yRot += 0.35F * collapse;
            tail2.yRot += 0.30F * collapse;
            tail3.yRot += 0.25F * collapse;
            tail4.yRot += 0.20F * collapse;
            // Tremor do fogo consumindo o corpo
            float tremble = burn * (1.0F - ash);
            body.zRot += Mth.sin(t * 1.9F) * 0.02F * tremble;
            head.yRot += Mth.sin(t * 1.5F) * 0.03F * tremble;
            charFactor = Math.max(burn, ash);
        }

        if (entity.isDeadOrDying() && state != TiranoDePedraEntity.STATE_DYING) {
            head.xRot += 0.55F;
            jaw.xRot += 0.65F;
            armLeft.zRot += 0.6F;
            armRight.zRot -= 0.6F;
        }

        applySmoothing(entity, ageInTicks);
    }

    @Override
    public void renderToBuffer(PoseStack poseStack, VertexConsumer buffer, int packedLight,
                               int packedOverlay, float red, float green, float blue, float alpha) {
        if (charFactor > 0.01F && packedLight != 15728880) {
            // Queimando de dentro pra fora: escurece e avermelha,
            // depois vira cinza de po (a camada de brilho nao e afetada)
            float dark = 1.0F - charFactor * 0.78F;
            red *= dark * (1.0F + charFactor * 0.35F);
            green *= dark;
            blue *= dark * (1.0F - charFactor * 0.25F);
        }
        root.render(poseStack, buffer, packedLight, packedOverlay, red, green, blue, alpha);
    }
}
