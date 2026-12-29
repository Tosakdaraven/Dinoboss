package com.jason.dinoboss.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.PacketDistributor;
import com.jason.dinoboss.DinoBossMod;
import com.jason.dinoboss.network.DeathCutscenePacket;
import org.joml.Vector3f;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Tirano de Pedra - boss dinossauro estilo soulslike.
 * Maquina de estados de ataques com telegraph (preparacao), golpe e recuperacao.
 * Nenhum ataque destroi blocos.
 */
public class TiranoDePedraEntity extends Monster {

    // Estados de ataque (sincronizados para a animacao no cliente)
    public static final int STATE_IDLE = 0;
    public static final int STATE_BITE = 1;
    public static final int STATE_TAIL = 2;
    public static final int STATE_LEAP = 3;
    public static final int STATE_ROAR = 4;
    public static final int STATE_CHARGE = 5;
    public static final int STATE_STOMP = 6;
    public static final int STATE_SHOCKWAVE = 7;
    public static final int STATE_STUNNED = 8;
    public static final int STATE_DYING = 9;
    public static final int STATE_SLEEPING = 10;
    public static final int STATE_INTRO = 11;
    /** Duracao da cutscene de entrada: levanta e ruge para o player. */
    public static final int INTRO_TICKS = 78;
    /** Duracao total da cremacao (ticks): tombar, queimar, virar po. */
    public static final int DEATH_TICKS = 175;

    private static final EntityDataAccessor<Integer> DATA_STATE =
            SynchedEntityData.defineId(TiranoDePedraEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_STATE_TICKS =
            SynchedEntityData.defineId(TiranoDePedraEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_ENRAGED =
            SynchedEntityData.defineId(TiranoDePedraEntity.class, EntityDataSerializers.BOOLEAN);

    private final ServerBossEvent bossBar = new ServerBossEvent(
            Component.translatable("entity.dinoboss.tirano_de_pedra"),
            BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.NOTCHED_10);

    private int cooldown;
    private int roarCooldown;
    private boolean phaseTwoTriggered;
    private boolean didHit;
    private boolean leaped;
    private Vec3 leapTarget = Vec3.ZERO;
    private Vec3 chargeDir = Vec3.ZERO;
    private final Set<UUID> hitThisAttack = new HashSet<>();
    private boolean arenaBoss;
    private BlockPos arenaHome;
    private boolean introRoared;
    private int repathTicks;
    private int repositionDir = 1;
    private int repositionTicks;
    private Vec3 repositionGoal;
    private Vec3 stuckCheckPos;
    private int stuckCheckTicks;

    public TiranoDePedraEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        this.xpReward = 0; // nao ganha nada ao matar: sem itens, sem XP
        this.setMaxUpStep(1.5F);
        this.setPersistenceRequired();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 2500.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.48D)
                .add(Attributes.ATTACK_DAMAGE, 18.0D)
                .add(Attributes.ATTACK_KNOCKBACK, 2.0D)
                .add(Attributes.ARMOR, 12.0D)
                .add(Attributes.ARMOR_TOUGHNESS, 8.0D)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0D)
                .add(Attributes.FOLLOW_RANGE, 64.0D);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        // Sem passeio aleatorio: quem manda no movimento e a maquina de
        // estados do boss (o stroll competia e fazia ele andar de lado)
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(DATA_STATE, STATE_IDLE);
        this.entityData.define(DATA_STATE_TICKS, 0);
        this.entityData.define(DATA_ENRAGED, false);
    }

    public int getAttackState() {
        return this.entityData.get(DATA_STATE);
    }

    public int getAttackTicks() {
        return this.entityData.get(DATA_STATE_TICKS);
    }

    public boolean isEnraged() {
        return this.entityData.get(DATA_ENRAGED);
    }

    private void setState(int state) {
        this.entityData.set(DATA_STATE, state);
        this.entityData.set(DATA_STATE_TICKS, 0);
        this.didHit = false;
        this.hitThisAttack.clear();
    }

    // ------------------------------------------------------------------ sons
    @Override
    protected SoundEvent getAmbientSound() {
        int s = getAttackState();
        return (s == STATE_DYING || s == STATE_SLEEPING || s == STATE_INTRO)
                ? null : SoundEvents.RAVAGER_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.RAVAGER_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.WARDEN_DEATH;
    }

    @Override
    protected void playStepSound(BlockPos pos, net.minecraft.world.level.block.state.BlockState state) {
        this.playSound(SoundEvents.RAVAGER_STEP, 1.2F, 0.55F);
    }

    @Override
    public float getVoicePitch() {
        return 0.5F;
    }

    @Override
    protected float getSoundVolume() {
        return 2.0F;
    }

    // ------------------------------------------------------------- barra boss
    @Override
    public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        int s = getAttackState();
        if (s != STATE_DYING && s != STATE_SLEEPING && s != STATE_INTRO) {
            this.bossBar.addPlayer(player);
        }
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        this.bossBar.removePlayer(player);
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        this.bossBar.setProgress(this.getHealth() / this.getMaxHealth());
        this.bossBar.setColor(this.isEnraged() ? BossEvent.BossBarColor.PURPLE : BossEvent.BossBarColor.RED);
    }

    // --------------------------------------------------------------- protecoes
    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    public boolean canBeLeashed(Player player) {
        return false;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        int s = getAttackState();
        if (s == STATE_DYING || s == STATE_SLEEPING || s == STATE_INTRO) {
            return false; // dormindo/cutscene/cremando: invulneravel
        }
        // Atordoado depois de bater na parede: toma dano extra (janela soulslike)
        if (getAttackState() == STATE_STUNNED) {
            amount *= 1.5F;
        }
        // Se o golpe for fatal, die() comeca a cremacao com cutscene
        return super.hurt(source, amount);
    }

    @Override
    protected boolean shouldDropLoot() {
        return false;
    }

    @Override
    protected void dropAllDeathLoot(DamageSource source) {
        // Sem drops: nao ganha nada ao matar
    }

    @Override
    public int getExperienceReward() {
        return 0;
    }

    @Override
    public boolean isPushable() {
        return getAttackState() != STATE_DYING && super.isPushable();
    }

    @Override
    public boolean canBeCollidedWith() {
        return getAttackState() != STATE_DYING && super.canBeCollidedWith();
    }

    @Override
    public void knockback(double strength, double x, double z) {
        // Poise de boss: nao e empurrado
    }

    // ------------------------------------------------------------------- tick
    @Override
    public void tick() {
        float prevYaw = this.getYRot();
        super.tick();

        if (this.level().isClientSide) {
            clientParticles();
            return;
        }

        // Virada pesada e fluida: gira proporcional ao angulo que falta,
        // com teto por tick (inercia soulslike, sem corte seco)
        float maxTurn = this.isEnraged() ? 6.4F : 4.8F;
        if (getAttackState() != STATE_TAIL && getAttackState() != STATE_DYING) {
            float delta = Mth.wrapDegrees(this.getYRot() - prevYaw);
            float turn = Mth.clamp(delta * 0.55F, -maxTurn, maxTurn);
            this.setYRot(prevYaw + turn);
        }
        // Corpo acompanha a direcao do movimento com um atrasinho suave.
        // A cabeca NAO e forcada a seguir o corpo no idle: quem manda nela
        // e o LookControl (olha para o player enquanto o corpo anda na
        // direcao certa). Forcar cabeca=corpo + empurrar de lado era o que
        // fazia ele "andar de lado" bugado na v1.4.0.
        float bodyDelta = Mth.wrapDegrees(this.getYRot() - this.yBodyRot);
        this.yBodyRot += Mth.clamp(bodyDelta * 0.55F, -maxTurn, maxTurn);
        if (getAttackState() != STATE_IDLE) {
            this.yHeadRot = this.getYRot();
        }

        if (this.cooldown > 0) this.cooldown--;
        if (this.roarCooldown > 0) this.roarCooldown--;

        if (getAttackState() == STATE_DYING) {
            int dt = getAttackTicks() + 1;
            this.entityData.set(DATA_STATE_TICKS, dt);
            tickDying(dt);
            return;
        }
        if (getAttackState() == STATE_SLEEPING) {
            this.setTarget(null);
            this.getNavigation().stop();
            this.setDeltaMovement(0, Math.min(0.0D, this.getDeltaMovement().y), 0);
            int st = getAttackTicks() + 1;
            this.entityData.set(DATA_STATE_TICKS, st);
            // Respiracao pesada de vez em quando, sem acordar
            if (st % 90 == 0) {
                this.playSound(SoundEvents.RAVAGER_AMBIENT, 1.1F, 0.32F);
            }
            return;
        }
        if (getAttackState() == STATE_INTRO) {
            int it = getAttackTicks() + 1;
            this.entityData.set(DATA_STATE_TICKS, it);
            tickIntro(it);
            return;
        }

        // Transicao de fase em 50% de vida
        if (!this.phaseTwoTriggered && this.getHealth() <= this.getMaxHealth() * 0.5F && this.isAlive()) {
            this.phaseTwoTriggered = true;
            this.entityData.set(DATA_ENRAGED, true);
            this.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.58D);
            startRoar(true);
            return;
        }

        int state = getAttackState();
        int t = getAttackTicks() + 1;
        this.entityData.set(DATA_STATE_TICKS, t);

        if (state == STATE_IDLE) {
            tickIdle();
        } else if (state == STATE_BITE) {
            tickBite(t);
        } else if (state == STATE_TAIL) {
            tickTail(t);
        } else if (state == STATE_LEAP) {
            tickLeap(t);
        } else if (state == STATE_SHOCKWAVE) {
            tickShockwave(t);
        } else if (state == STATE_ROAR) {
            tickRoar(t);
        } else if (state == STATE_CHARGE) {
            tickCharge(t);
        } else if (state == STATE_STOMP) {
            tickStomp(t);
        } else if (state == STATE_STUNNED) {
            this.getNavigation().stop();
            if (t >= 56) endAttack(8);
        } else {
            setState(STATE_IDLE);
        }
    }

    private void endAttack(int cooldownTicks) {
        setState(STATE_IDLE);
        // Delay de leitura CURTO entre golpes (v1.3.0: bem mais ativo,
        // sem deixar de ser soulslike)
        int delay = cooldownTicks + 2 + this.random.nextInt(5);
        this.cooldown = this.isEnraged() ? (int) (delay * 0.55F) : delay;
    }

    private LivingEntity target() {
        LivingEntity target = this.getTarget();
        if (target != null && (!target.isAlive() || target.distanceToSqr(this) > 64 * 64)) {
            this.setTarget(null);
            return null;
        }
        return target;
    }

    private double angleToTarget(LivingEntity target) {
        Vec3 to = target.position().subtract(this.position());
        double targetYaw = Math.toDegrees(Math.atan2(-to.x, to.z));
        return Math.abs(Mth.wrapDegrees((float) (targetYaw - this.getYRot())));
    }


    /**
     * Ponto em volta do alvo, a "radius" blocos, girado "angleOffset"
     * radianos a partir do lado onde o boss esta. Usado para perseguir,
     * pressionar e reposicionar sempre ANDANDO (pathfinding), nunca
     * deslizando de lado. O ponto e limitado para dentro da arena com
     * folga para o tamanho dele, entao ele nao tenta se enfiar na parede
     * quando o player esta colado nela.
     */
    private Vec3 ringPoint(LivingEntity target, double radius, double angleOffset) {
        double base = Math.atan2(this.getZ() - target.getZ(),
                this.getX() - target.getX());
        double a = base + angleOffset;
        double gx = target.getX() + Math.cos(a) * radius;
        double gz = target.getZ() + Math.sin(a) * radius;
        if (this.arenaBoss && this.arenaHome != null) {
            double cx = this.arenaHome.getX() + 0.5D;
            double cz = this.arenaHome.getZ() + 0.5D;
            // Arena 45x45: parede em +-22; centro dele no maximo em +-19
            // (largura 2,45 + folga), sem encostar/bugar na parede
            gx = Mth.clamp(gx, cx - 19.0D, cx + 19.0D);
            gz = Mth.clamp(gz, cz - 19.0D, cz + 19.0D);
        }
        return new Vec3(gx, target.getY(), gz);
    }

    private void tickIdle() {
        LivingEntity target = target();
        if (target == null) {
            // Boss da arena acordado nunca perde o player de vista:
            // procura o jogador vivo mais perto e volta a cacar
            if (this.arenaBoss) {
                Player nearest = this.level().getNearestPlayer(
                        this.getX(), this.getY(), this.getZ(), 56.0D,
                        e -> e instanceof Player p && p.isAlive()
                                && !p.isCreative() && !p.isSpectator());
                if (nearest != null) {
                    this.setTarget(nearest);
                    target = nearest;
                }
            }
            if (target == null) {
                return;
            }
        }
        double dist = this.distanceTo(target);
        double angle = angleToTarget(target);
        this.getLookControl().setLookAt(target, 22.0F, 22.0F);
        if (this.repathTicks > 0) this.repathTicks--;
        if (this.repositionTicks > 0) this.repositionTicks--;

        // PERSEGUICAO DE VERDADE, sem andar de lado (v1.4.1): todo
        // deslocamento vai pelo pathfinding, entao o corpo sempre vira
        // para onde ele esta andando e a animacao de passada alinha com
        // o movimento real. Nada de empurrar o corpo de lado na mao
        // (era isso que bugava na parede e andava de lado na v1.4.0).
        boolean enraged = this.isEnraged();
        if (dist > 5.2D) {
            // Longe: corre atras do player (mais rapido quanto mais longe)
            double speed = dist > 12.0D ? 1.85D : (dist > 7.0D ? 1.55D : 1.30D);
            if (enraged) speed *= 1.15D;
            this.repositionGoal = null;
            if (this.repathTicks <= 0 || this.getNavigation().isDone()) {
                boolean ok = this.getNavigation().moveTo(target, speed);
                if (!ok) {
                    // Player colado na parede/canto: o caminho direto nao
                    // cabe para o tamanho dele. Vai ate um ponto livre na
                    // frente do player, sem se enfiar na parede.
                    Vec3 goal = ringPoint(target, 4.8D, 0.0D);
                    this.getNavigation().moveTo(goal.x, target.getY(), goal.z, speed);
                }
                this.repathTicks = 5;
            } else {
                this.getNavigation().setSpeedModifier(speed);
            }
        } else if (this.cooldown > 0 || angle > 55) {
            // Perto, entre golpes ou com o player nas costas: reposiciona
            // ANDANDO normalmente ate outro ponto em volta do player
            // (corpo virado para onde anda, cabeca olhando para ele)
            if (this.repositionGoal == null || this.repositionTicks <= 0
                    || this.getNavigation().isDone()) {
                if (this.repositionTicks <= 0) {
                    this.repositionDir = this.random.nextBoolean() ? 1 : -1;
                    this.repositionTicks = 30 + this.random.nextInt(20);
                }
                this.repositionGoal = ringPoint(target, 4.6D,
                        this.repositionDir * 1.05D);
            }
            if (this.repathTicks <= 0 || this.getNavigation().isDone()) {
                double speed = enraged ? 1.45D : 1.25D;
                boolean ok = this.getNavigation().moveTo(
                        this.repositionGoal.x, target.getY(),
                        this.repositionGoal.z, speed);
                if (!ok) {
                    // Ponto escolhido sem caminho (parede): tenta o outro lado
                    this.repositionDir = -this.repositionDir;
                    this.repositionGoal = ringPoint(target, 4.6D,
                            this.repositionDir * 1.05D);
                    this.getNavigation().moveTo(this.repositionGoal.x,
                            target.getY(), this.repositionGoal.z, speed);
                }
                this.repathTicks = 6;
            }
        } else {
            // Na distancia de ataque e pronto: avanca pressionando,
            // parando a uma distancia justa (sem empurrar o player)
            this.repositionGoal = null;
            if (this.repathTicks <= 0 || this.getNavigation().isDone()) {
                Vec3 goal = ringPoint(target, 3.4D, 0.0D);
                this.getNavigation().moveTo(goal.x, target.getY(), goal.z, 1.10D);
                this.repathTicks = 6;
            }
        }

        // Anti-travamento: querendo andar mas sem sair do lugar (preso
        // em parede/canto), abandona a rota e reposiciona para o lado
        if (dist > 4.0D && this.onGround()) {
            if (this.stuckCheckPos == null || this.stuckCheckTicks <= 0) {
                if (this.stuckCheckPos != null
                        && this.position().distanceTo(this.stuckCheckPos) < 0.35D
                        && !this.getNavigation().isDone()) {
                    this.getNavigation().stop();
                    this.repositionDir = -this.repositionDir;
                    this.repositionGoal = ringPoint(target, 5.2D,
                            this.repositionDir * 1.5D);
                    this.repositionTicks = 30;
                    this.getNavigation().moveTo(this.repositionGoal.x,
                            target.getY(), this.repositionGoal.z, 1.35D);
                    this.repathTicks = 8;
                }
                this.stuckCheckPos = this.position();
                this.stuckCheckTicks = 20;
            } else {
                this.stuckCheckTicks--;
            }
        } else {
            this.stuckCheckPos = null;
            this.stuckCheckTicks = 0;
        }

        if (this.cooldown > 0 || !this.onGround()) {
            return;
        }

        // Escolha do golpe conforme distancia e angulo (moveset soulslike)
        float r = this.random.nextFloat();
        if (angle > 100 && dist < 7.2D) {
            startTail();                       // alvo atras: rabada
        } else if (dist < 4.0D && angle > 45 && r < 0.60F) {
            startTail();                       // alvo colado do lado: rabada
        } else if (dist < 3.8D && r < 0.50F) {
            startStomp();                      // alvo embaixo: pisao
        } else if (dist >= 2.4D && dist < 6.6D && angle < 48) {
            startBite();                       // media distancia na frente: mordida
        } else if (dist >= 6.2D && dist < 14.0D && angle < 40) {
            if (r < 0.55F) startLeap(target);  // longe: salto com impacto
            else startCharge();                // ou investida
        } else if (dist >= 14.0D && dist < 24.0D && angle < 34 && r < 0.65F) {
            startLeap(target);
        } else if (dist < 9.0D && this.roarCooldown <= 0 && r < 0.14F) {
            startRoar(false);                  // rugido ocasional
        } else if (dist >= 7.5D && angle < 45) {
            startCharge();                     // fecha a distancia correndo
        } else if (dist < 7.5D && angle < 60) {
            startBite();                       // nunca fica so olhando
        }
    }

    // ---------------------------------------------------------------- mordida
    private void startBite() {
        setState(STATE_BITE);
        this.getNavigation().stop();
        this.playSound(SoundEvents.RAVAGER_AMBIENT, 2.0F, 0.45F);
    }

    private void tickBite(int t) {
        this.getNavigation().stop();
        // Mira so durante a preparacao; no delay final a direcao trava
        // (desviar para o lado funciona de verdade)
        if (t < 14) faceTargetSlowly(2.4F);
        if (t == 19) {
            // Avanco da cabeca: pequeno impulso para frente
            Vec3 look = Vec3.directionFromRotation(0, this.getYRot());
            this.setDeltaMovement(look.x * 0.38D, this.getDeltaMovement().y, look.z * 0.38D);
            this.playSound(SoundEvents.RAVAGER_ATTACK, 2.2F, 0.5F);
        }
        if (t >= 19 && t <= 25) {
            // So acerta quem estiver bem na frente da boca
            Vec3 look = Vec3.directionFromRotation(0, this.getYRot());
            Vec3 mouth = this.position().add(look.x * 2.7D, 0, look.z * 2.7D);
            for (LivingEntity e : entitiesNearPoint(mouth, 1.85D, 2.6D)) {
                if (hitThisAttack.add(e.getUUID())) {
                    damage(e, this.isEnraged() ? 32.0F : 26.0F, 1.5D, 0.45D);
                }
            }
        }
        if (t >= 38) endAttack(10);
    }

    // ----------------------------------------------------------------- rabada
    private void startTail() {
        setState(STATE_TAIL);
        this.getNavigation().stop();
        this.playSound(SoundEvents.RAVAGER_AMBIENT, 2.0F, 0.4F);
    }

    private void tickTail(int t) {
        this.getNavigation().stop();
        if (t >= 21 && t <= 36) {
            // Giro completo de 360 graus com a cauda esticada
            this.setYRot(this.getYRot() + 22.5F);
            this.yBodyRot = this.getYRot();
            if (t == 21 || t == 29) {
                this.playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 2.4F, 0.35F);
            }
            // A cauda aponta para tras e varre o circulo: so acerta quem
            // estiver no anel da cauda E no arco por onde ela esta passando
            Vec3 look = Vec3.directionFromRotation(0, this.getYRot());
            Vec3 tailDir = new Vec3(-look.x, 0, -look.z);
            for (LivingEntity e : nearbyLiving(5.6D)) {
                double d = horizontalDist(e);
                if (d < 1.9D || d > 5.4D) continue; // colado no corpo = seguro
                if (Math.abs(e.getY() - this.getY()) > 2.4D) continue;
                Vec3 to = e.position().subtract(this.position());
                double dot = (to.x * tailDir.x + to.z * tailDir.z) / Math.max(0.001D, d);
                if (dot < 0.55D) continue; // fora do arco da cauda neste instante
                if (hitThisAttack.add(e.getUUID())) {
                    Vec3 away = to.normalize();
                    Vec3 tangent = new Vec3(-away.z, 0, away.x);
                    damage(e, this.isEnraged() ? 26.0F : 21.0F, 0.0D, 0.35D);
                    e.setDeltaMovement(e.getDeltaMovement().add(
                            away.x * 1.0D + tangent.x * 1.2D, 0.35D,
                            away.z * 1.0D + tangent.z * 1.2D));
                    e.hurtMarked = true;
                }
            }
        }
        if (t >= 50) endAttack(12);
    }

    // ------------------------------------------------------- salto + onda choque
    private void startLeap(LivingEntity target) {
        setState(STATE_LEAP);
        this.leaped = false;
        this.leapTarget = target.position();
        this.getNavigation().stop();
        this.playSound(SoundEvents.RAVAGER_ROAR, 2.2F, 0.45F);
    }

    private void tickLeap(int t) {
        if (!this.leaped) {
            this.getNavigation().stop();
            faceTargetSlowly(2.2F);
            if (t >= 25) {
                // Salto em direcao a posicao travada do alvo (da para esquivar)
                Vec3 to = this.leapTarget.subtract(this.position());
                double dist = Math.sqrt(to.x * to.x + to.z * to.z);
                double flight = Math.max(16.0D, Math.min(30.0D, dist * 1.6D));
                double vx = to.x / flight;
                double vz = to.z / flight;
                double vy = 0.75D + dist * 0.012D;
                this.setDeltaMovement(vx, vy, vz);
                this.leaped = true;
                this.playSound(SoundEvents.RAVAGER_STEP, 2.0F, 0.4F);
            }
            return;
        }
        // No ar: espera pousar
        if (t > 32 && this.onGround()) {
            landImpact();
        } else if (t > 85) {
            endAttack(18); // seguranca
        }
    }

    private void landImpact() {
        setState(STATE_SHOCKWAVE);
        this.setDeltaMovement(0, this.getDeltaMovement().y, 0);
        this.playSound(SoundEvents.GENERIC_EXPLODE, 2.6F, 0.5F);
        this.playSound(SoundEvents.ANVIL_LAND, 2.0F, 0.4F);
        if (this.level() instanceof ServerLevel server) {
            server.sendParticles(ParticleTypes.EXPLOSION, this.getX(), this.getY() + 0.5D, this.getZ(),
                    6, 2.0D, 0.4D, 2.0D, 0.05D);
            spawnGroundDebris(server, 3.0D, 60);
        }
        // Dano imediato so em quem estiver bem embaixo dele
        for (LivingEntity e : nearbyLiving(3.2D)) {
            if (hitThisAttack.add(e.getUUID())) {
                damage(e, 28.0F, 1.7D, 0.7D);
            }
        }
    }

    private void tickShockwave(int t) {
        this.getNavigation().stop();
        // Anel que se expande ate 14 blocos; acerta quem estiver na borda do anel
        double radius = 2.0D + t * 0.50D;
        if (this.level() instanceof ServerLevel server && radius <= 12.0D) {
            int points = (int) (radius * 6);
            for (int i = 0; i < points; i++) {
                double a = (Math.PI * 2 * i) / points;
                double x = this.getX() + Math.cos(a) * radius;
                double z = this.getZ() + Math.sin(a) * radius;
                server.sendParticles(ParticleTypes.LARGE_SMOKE, x, this.getY() + 0.3D, z,
                        1, 0.15D, 0.25D, 0.15D, 0.02D);
                if (i % 2 == 0) {
                    server.sendParticles(ParticleTypes.POOF, x, this.getY() + 0.15D, z,
                            1, 0.1D, 0.1D, 0.1D, 0.01D);
                }
            }
            spawnGroundDebris(server, radius, 10);
        }
        if (radius <= 12.0D) {
            for (LivingEntity e : nearbyLiving(13.0D)) {
                double d = horizontalDist(e);
                boolean onGroundish = Math.abs(e.getY() - this.getY()) < 2.0D;
                if (onGroundish && d >= radius - 0.95D && d <= radius + 0.95D
                        && hitThisAttack.add(e.getUUID())) {
                    float dmg = (float) Math.max(10.0D, 26.0D - radius);
                    damage(e, this.isEnraged() ? dmg * 1.25F : dmg, 1.5D, 0.65D);
                }
            }
        }
        if (t >= 38) endAttack(14);
    }

    // ----------------------------------------------------------------- rugido
    private void startRoar(boolean phaseTransition) {
        setState(STATE_ROAR);
        this.getNavigation().stop();
        this.roarCooldown = 280;
        this.playSound(SoundEvents.WARDEN_ROAR, 3.0F, 0.45F);
        this.playSound(SoundEvents.RAVAGER_ROAR, 2.6F, 0.4F);
    }

    private void tickRoar(int t) {
        this.getNavigation().stop();
        if (t == 20) {
            for (LivingEntity e : nearbyLiving(9.5D)) {
                Vec3 away = e.position().subtract(this.position());
                double d = Math.max(1.0D, away.horizontalDistance());
                Vec3 push = away.normalize().scale(10.0D / d * 0.5D);
                e.setDeltaMovement(e.getDeltaMovement().add(push.x, 0.35D, push.z));
                e.hurtMarked = true;
                e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 70, 2));
                e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 70, 1));
            }
            if (this.level() instanceof ServerLevel server) {
                server.sendParticles(ParticleTypes.SONIC_BOOM,
                        this.getX(), this.getY() + 3.6D, this.getZ(), 1, 0, 0, 0, 0);
                spawnGroundDebris(server, 4.0D, 40);
            }
        }
        if (t >= 42) endAttack(10);
    }

    // --------------------------------------------------------------- investida
    private void startCharge() {
        setState(STATE_CHARGE);
        this.getNavigation().stop();
        this.playSound(SoundEvents.RAVAGER_AMBIENT, 2.2F, 0.4F);
    }

    private void tickCharge(int t) {
        if (t < 27) {
            // Telegraph: raspa a pata no chao, cabeca baixa, mira travando
            this.getNavigation().stop();
            faceTargetSlowly(2.6F);
            if (t % 10 == 0 && this.level() instanceof ServerLevel server) {
                spawnGroundDebris(server, 2.0D, 12);
            }
            if (t == 26) {
                this.chargeDir = Vec3.directionFromRotation(0, this.getYRot());
                this.playSound(SoundEvents.RAVAGER_ROAR, 2.4F, 0.5F);
            }
            return;
        }
        if (t <= 50) {
            double speed = this.isEnraged() ? 1.12D : 0.96D;
            this.setDeltaMovement(this.chargeDir.x * speed,
                    this.getDeltaMovement().y, this.chargeDir.z * speed);
            if (t % 3 == 0) {
                this.playSound(SoundEvents.RAVAGER_STEP, 1.6F, 0.45F);
                if (this.level() instanceof ServerLevel server) {
                    spawnGroundDebris(server, 2.4D, 8);
                }
            }
            Vec3 chest = this.position().add(this.chargeDir.x * 2.1D, 0, this.chargeDir.z * 2.1D);
            for (LivingEntity e : entitiesNearPoint(chest, 1.8D, 2.6D)) {
                if (hitThisAttack.add(e.getUUID())) {
                    damage(e, this.isEnraged() ? 34.0F : 28.0F, 2.1D, 0.6D);
                }
            }
            if (this.horizontalCollision) {
                // Bateu na parede: atordoado e vulneravel (janela soulslike)
                setState(STATE_STUNNED);
                this.playSound(SoundEvents.ANVIL_LAND, 2.2F, 0.5F);
                this.playSound(SoundEvents.RAVAGER_STUNNED, 2.4F, 0.45F);
                if (this.level() instanceof ServerLevel server) {
                    spawnGroundDebris(server, 3.0D, 50);
                }
            }
            return;
        }
        if (t >= 60) endAttack(12);
    }

    // ------------------------------------------------------------------ pisao
    private void startStomp() {
        setState(STATE_STOMP);
        this.getNavigation().stop();
        this.playSound(SoundEvents.RAVAGER_AMBIENT, 2.0F, 0.42F);
    }

    private void tickStomp(int t) {
        this.getNavigation().stop();
        if (t < 11) faceTargetSlowly(2.0F); // direcao trava no delay final
        if (t == 17) {
            this.playSound(SoundEvents.GENERIC_EXPLODE, 1.8F, 0.6F);
            this.playSound(SoundEvents.ANVIL_LAND, 1.8F, 0.5F);
            if (this.level() instanceof ServerLevel server) {
                spawnGroundDebris(server, 3.2D, 45);
                server.sendParticles(ParticleTypes.EXPLOSION, this.getX(), this.getY() + 0.4D,
                        this.getZ(), 3, 1.6D, 0.3D, 1.6D, 0.03D);
            }
            // So quem estiver embaixo da pata direita que esmagou
            Vec3 look = Vec3.directionFromRotation(0, this.getYRot());
            Vec3 right = new Vec3(-look.z, 0, look.x);
            Vec3 foot = this.position().add(look.x * 0.7D + right.x * 0.85D, 0,
                    look.z * 0.7D + right.z * 0.85D);
            for (LivingEntity e : entitiesNearPoint(foot, 1.85D, 2.2D)) {
                if (hitThisAttack.add(e.getUUID())) {
                    damage(e, this.isEnraged() ? 26.0F : 21.0F, 1.3D, 0.8D);
                }
            }
        }
        if (t >= 34) endAttack(10);
    }

    // ---------------------------------------------------------------- helpers
    private void faceTargetSlowly(float maxDeg) {
        LivingEntity target = target();
        if (target == null) return;
        Vec3 to = target.position().subtract(this.position());
        float desired = (float) Math.toDegrees(Math.atan2(-to.x, to.z));
        float delta = Mth.wrapDegrees(desired - this.getYRot());
        // Proporcional: chega suave na mira, sem tranco
        this.setYRot(this.getYRot() + Mth.clamp(delta * 0.45F, -maxDeg, maxDeg));
        this.yHeadRot = this.getYRot();
    }

    /**
     * Entidades vivas dentro do raio EXATO (centro a centro, horizontal).
     * Antes o raio somava com a caixa da entidade e o golpe pegava de longe.
     */
    private List<LivingEntity> nearbyLiving(double radius) {
        AABB box = this.getBoundingBox().inflate(radius + 2.0D, 4.0D, radius + 2.0D);
        return this.level().getEntitiesOfClass(LivingEntity.class, box,
                e -> e != this && e.isAlive() && !(e instanceof Player p && p.isCreative())
                        && horizontalDist(e) <= radius
                        && Math.abs(e.getY() - this.getY()) <= 4.0D);
    }

    /** Entidades perto de um ponto especifico (boca, pata, peito). */
    private List<LivingEntity> entitiesNearPoint(Vec3 point, double radius, double maxDy) {
        AABB box = new AABB(point.x - radius - 1.0D, this.getY() - 1.0D, point.z - radius - 1.0D,
                point.x + radius + 1.0D, this.getY() + 5.0D, point.z + radius + 1.0D);
        return this.level().getEntitiesOfClass(LivingEntity.class, box,
                e -> {
                    if (e == this || !e.isAlive()) return false;
                    if (e instanceof Player pl && pl.isCreative()) return false;
                    double dx = e.getX() - point.x;
                    double dz = e.getZ() - point.z;
                    return dx * dx + dz * dz <= radius * radius
                            && Math.abs(e.getY() - this.getY()) <= maxDy;
                });
    }

    private List<LivingEntity> entitiesInFront(double range, double maxAngleDeg) {
        Vec3 look = Vec3.directionFromRotation(0, this.getYRot());
        return nearbyLiving(range).stream().filter(e -> {
            Vec3 to = e.position().subtract(this.position());
            double d = to.horizontalDistance();
            if (d < 0.001D) return true;
            double dot = (to.x * look.x + to.z * look.z) / d;
            return dot > Math.cos(Math.toRadians(maxAngleDeg));
        }).toList();
    }

    private double horizontalDist(Entity e) {
        double dx = e.getX() - this.getX();
        double dz = e.getZ() - this.getZ();
        return Math.sqrt(dx * dx + dz * dz);
    }

    private void damage(LivingEntity e, float amount, double knockback, double up) {
        e.hurt(this.damageSources().mobAttack(this), amount);
        if (knockback > 0) {
            Vec3 away = e.position().subtract(this.position());
            double d = Math.max(0.5D, away.horizontalDistance());
            e.setDeltaMovement(e.getDeltaMovement().add(
                    away.x / d * knockback, up, away.z / d * knockback));
            e.hurtMarked = true;
        }
    }

    private void spawnGroundDebris(ServerLevel server, double radius, int count) {
        BlockPos below = this.blockPosition().below();
        var state = server.getBlockState(below);
        if (state.isAir()) return;
        for (int i = 0; i < count; i++) {
            double a = this.random.nextDouble() * Math.PI * 2;
            double r = radius * (0.6D + this.random.nextDouble() * 0.5D);
            server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state),
                    this.getX() + Math.cos(a) * r, this.getY() + 0.2D,
                    this.getZ() + Math.sin(a) * r,
                    1, 0.2D, 0.35D, 0.2D, 0.12D);
        }
    }

    private void clientParticles() {
        int state = getAttackState();
        int t = getAttackTicks();
        // Poeira nos pes durante telegraphs + fumaca da boca na fase 2
        boolean telegraph = (state == STATE_BITE && t < 19)
                || (state == STATE_TAIL && t < 21)
                || (state == STATE_LEAP && t < 25)
                || (state == STATE_CHARGE && t < 27)
                || (state == STATE_STOMP && t < 17);
        if (telegraph && this.random.nextFloat() < 0.6F) {
            double a = this.random.nextDouble() * Math.PI * 2;
            this.level().addParticle(ParticleTypes.POOF,
                    this.getX() + Math.cos(a) * 2.2D, this.getY() + 0.15D,
                    this.getZ() + Math.sin(a) * 2.2D, 0, 0.03D, 0);
        }
        // Olhos pegando fogo: chamas saindo dos dois olhos o tempo todo
        // (mais intensas na fase 2 e no rugido da entrada)
        if (state != STATE_DYING && state != STATE_SLEEPING) {
            Vec3 lookE = Vec3.directionFromRotation(0, this.getYRot());
            Vec3 sideE = new Vec3(-lookE.z, 0, lookE.x);
            int eyeFlames = this.isEnraged() || state == STATE_INTRO ? 3 : 2;
            for (int i = 0; i < eyeFlames; i++) {
                if (this.random.nextFloat() < 0.75F) {
                    double sgn = this.random.nextBoolean() ? 1.0D : -1.0D;
                    double ex = this.getX() + lookE.x * 3.55D + sideE.x * 0.82D * sgn;
                    double ez = this.getZ() + lookE.z * 3.55D + sideE.z * 0.82D * sgn;
                    double ey = this.getY() + 4.35D + this.random.nextDouble() * 0.25D;
                    this.level().addParticle(ParticleTypes.FLAME, ex, ey, ez,
                            -lookE.x * 0.02D + sideE.x * 0.02D * sgn,
                            0.055D + this.random.nextDouble() * 0.04D,
                            -lookE.z * 0.02D + sideE.z * 0.02D * sgn);
                    if (this.random.nextFloat() < 0.4F) {
                        this.level().addParticle(ParticleTypes.SMALL_FLAME, ex, ey + 0.15D, ez,
                                0, 0.08D, 0);
                    }
                    if (this.random.nextFloat() < 0.25F) {
                        this.level().addParticle(ParticleTypes.LAVA, ex, ey, ez, 0, 0.02D, 0);
                    }
                }
            }
        }
        if (state == STATE_SLEEPING && this.random.nextFloat() < 0.10F) {
            // Dormindo deitado: so um soprinho de fumaca do focinho,
            // olhos fechados e sem chama ate o player entrar na arena
            Vec3 lookS = Vec3.directionFromRotation(0, this.getYRot());
            this.level().addParticle(ParticleTypes.SMOKE,
                    this.getX() + lookS.x * 3.3D, this.getY() + 1.1D,
                    this.getZ() + lookS.z * 3.3D,
                    lookS.x * 0.03D, 0.04D, lookS.z * 0.03D);
        }
        if (this.isEnraged() && this.random.nextFloat() < 0.35F) {
            Vec3 look = Vec3.directionFromRotation(0, this.getYRot());
            this.level().addParticle(ParticleTypes.FLAME,
                    this.getX() + look.x * 3.4D, this.getY() + 3.4D,
                    this.getZ() + look.z * 3.4D,
                    look.x * 0.04D, 0.02D, look.z * 0.04D);
            this.level().addParticle(new DustParticleOptions(new Vector3f(1.0F, 0.45F, 0.05F), 1.4F),
                    this.getX() + look.x * 3.2D, this.getY() + 3.9D,
                    this.getZ() + look.z * 3.2D, 0, 0.03D, 0);
        }
        if (state == STATE_DYING) {
            // Brasas e cinzas subindo do corpo enquanto crema
            float burn = Mth.clamp((t - 25) / 60.0F, 0.0F, 1.0F);
            int count = 2 + (int) (burn * 6);
            for (int i = 0; i < count; i++) {
                double ox = (this.random.nextDouble() - 0.5D) * 3.4D;
                double oz = (this.random.nextDouble() - 0.5D) * 4.6D;
                double oy = this.random.nextDouble() * 3.2D;
                if (t < 115 && this.random.nextFloat() < 0.55F) {
                    this.level().addParticle(ParticleTypes.FLAME,
                            this.getX() + ox, this.getY() + oy, this.getZ() + oz,
                            0, 0.05D, 0);
                } else {
                    // Po/cinza subindo e levado pelo vento
                    this.level().addParticle(this.random.nextBoolean()
                                    ? ParticleTypes.ASH : ParticleTypes.WHITE_ASH,
                            this.getX() + ox, this.getY() + oy, this.getZ() + oz,
                            0.03D, 0.06D + this.random.nextDouble() * 0.05D, 0.01D);
                }
            }
            if (t >= 30 && this.random.nextFloat() < 0.7F) {
                this.level().addParticle(ParticleTypes.CAMPFIRE_COSY_SMOKE,
                        this.getX() + (this.random.nextDouble() - 0.5D) * 2.4D,
                        this.getY() + 2.6D,
                        this.getZ() + (this.random.nextDouble() - 0.5D) * 3.2D,
                        0.01D, 0.05D, 0);
            }
        }
        if (state == STATE_STUNNED && this.random.nextFloat() < 0.4F) {
            this.level().addParticle(ParticleTypes.CRIT,
                    this.getX() + (this.random.nextDouble() - 0.5D) * 2.0D,
                    this.getY() + 4.4D,
                    this.getZ() + (this.random.nextDouble() - 0.5D) * 2.0D, 0, 0.05D, 0);
        }
    }

    @Override
    public void die(DamageSource source) {
        // Nao morre do jeito vanilla: crema e vira po com cutscene.
        // Sem loot e sem XP (o super.die() nem e chamado).
        if (!this.level().isClientSide && getAttackState() != STATE_DYING
                && this.getY() > this.level().getMinBuildHeight()) {
            startDeathSequence();
            return;
        }
        super.die(source);
    }

    @Override
    public void addAdditionalSaveData(net.minecraft.nbt.CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("DinobossDying", getAttackState() == STATE_DYING);
        tag.putBoolean("DinobossEnraged", this.phaseTwoTriggered);
        tag.putBoolean("DinobossArenaBoss", this.arenaBoss);
        tag.putBoolean("DinobossSleeping", getAttackState() == STATE_SLEEPING);
        if (this.arenaHome != null) {
            tag.putLong("DinobossArenaHome", this.arenaHome.asLong());
        }
    }

    @Override
    public void readAdditionalSaveData(net.minecraft.nbt.CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.phaseTwoTriggered = tag.getBoolean("DinobossEnraged");
        if (this.phaseTwoTriggered) {
            this.entityData.set(DATA_ENRAGED, true);
        }
        this.arenaBoss = tag.getBoolean("DinobossArenaBoss");
        if (tag.contains("DinobossArenaHome")) {
            this.arenaHome = BlockPos.of(tag.getLong("DinobossArenaHome"));
        }
        if (tag.getBoolean("DinobossSleeping")) {
            setState(STATE_SLEEPING);
            this.setNoAi(true);
            this.bossBar.removeAllPlayers();
        }
        if (tag.getBoolean("DinobossDying")) {
            setState(STATE_DYING);
            this.setHealth(1.0F);
            this.setInvulnerable(true);
            this.setNoAi(true);
            this.bossBar.removeAllPlayers();
        }
    }

    /** Comeca a cremacao: tomba, queima de dentro pra fora, vira po. */
    private void startDeathSequence() {
        setState(STATE_DYING);
        this.setHealth(1.0F);
        this.setInvulnerable(true);
        this.setNoAi(true);
        this.setTarget(null);
        this.getNavigation().stop();
        this.setDeltaMovement(0, this.getDeltaMovement().y, 0);
        this.bossBar.setProgress(0.0F);
        this.bossBar.removeAllPlayers();
        this.playSound(SoundEvents.WARDEN_DEATH, 3.0F, 0.45F);
        this.playSound(SoundEvents.RAVAGER_DEATH, 2.6F, 0.4F);
        sendCutscenePacket(true);
    }

    /** Cutscene so para quem esta perto (ate 42 blocos); longe nao e afetado. */
    private void sendCutscenePacket(boolean start) {
        if (!(this.level() instanceof ServerLevel server)) return;
        DeathCutscenePacket packet = new DeathCutscenePacket(
                this.getId(), DEATH_TICKS + 12, start);
        for (ServerPlayer player : server.players()) {
            if (player.distanceToSqr(this) <= 42.0D * 42.0D) {
                DinoBossMod.CHANNEL.send(
                        PacketDistributor.PLAYER.with(() -> player), packet);
            }
        }
    }

    private void tickDying(int t) {
        this.getNavigation().stop();
        this.setDeltaMovement(0, Math.min(0.0D, this.getDeltaMovement().y), 0);
        if (this.level() instanceof ServerLevel server) {
            if (t == 12) {
                // Corpo tombando no chao
                this.playSound(SoundEvents.ANVIL_LAND, 2.2F, 0.45F);
                spawnGroundDebris(server, 3.4D, 60);
            }
            if (t == 30) {
                this.playSound(SoundEvents.FIRECHARGE_USE, 2.4F, 0.5F);
                this.playSound(SoundEvents.BLAZE_SHOOT, 2.0F, 0.45F);
            }
            if (t > 30 && t < 150 && t % 14 == 0) {
                this.playSound(SoundEvents.LAVA_POP, 1.8F, 0.6F);
                this.playSound(SoundEvents.CAMPFIRE_CRACKLE, 2.0F, 0.7F);
            }
            if (t > 28 && t < 160) {
                float burn = Mth.clamp((t - 28) / 70.0F, 0.0F, 1.0F);
                int flames = 4 + (int) (burn * 14);
                server.sendParticles(ParticleTypes.FLAME,
                        this.getX(), this.getY() + 1.4D, this.getZ(),
                        flames, 1.5D, 1.3D, 2.1D, 0.03D);
                server.sendParticles(ParticleTypes.LAVA,
                        this.getX(), this.getY() + 1.2D, this.getZ(),
                        2 + (int) (burn * 6), 1.4D, 1.0D, 2.0D, 0.0D);
                if (t > 80) {
                    // Cinzas subindo ao vento enquanto o corpo some
                    server.sendParticles(ParticleTypes.ASH,
                            this.getX(), this.getY() + 1.6D, this.getZ(),
                            10, 1.6D, 1.4D, 2.2D, 0.02D);
                    server.sendParticles(ParticleTypes.WHITE_ASH,
                            this.getX(), this.getY() + 1.2D, this.getZ(),
                            8, 1.5D, 1.2D, 2.1D, 0.02D);
                }
            }
            if (t >= DEATH_TICKS) {
                // Ultimo sopro de po e ele desaparece: a cutscene acaba
                server.sendParticles(ParticleTypes.ASH,
                        this.getX(), this.getY() + 1.0D, this.getZ(),
                        90, 1.8D, 1.2D, 2.4D, 0.05D);
                server.sendParticles(ParticleTypes.POOF,
                        this.getX(), this.getY() + 0.8D, this.getZ(),
                        30, 1.6D, 0.8D, 2.2D, 0.03D);
                this.playSound(SoundEvents.FIRE_EXTINGUISH, 2.0F, 0.6F);
                sendCutscenePacket(false);
                this.discard();
            }
        } else if (t >= DEATH_TICKS + 20) {
            this.discard(); // seguranca
        }
    }

    // ------------------------------------------------------------- arena
    public boolean isArenaBoss() {
        return this.arenaBoss;
    }

    public boolean isSleeping() {
        return getAttackState() == STATE_SLEEPING;
    }

    /** Coloca o boss para dormir no centro da arena, esperando o player. */
    public void setupArenaBoss(BlockPos home) {
        this.arenaBoss = true;
        this.arenaHome = home;
        resetToSleep();
    }

    /** Volta a dormir zerado (player morreu/desistiu: tenta de novo). */
    public void resetToSleep() {
        this.phaseTwoTriggered = false;
        this.entityData.set(DATA_ENRAGED, false);
        this.setHealth(this.getMaxHealth());
        this.setTarget(null);
        this.cooldown = 0;
        this.roarCooldown = 0;
        this.introRoared = false;
        this.setNoAi(true);
        this.setInvulnerable(false);
        this.bossBar.removeAllPlayers();
        this.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.48D);
        if (this.arenaHome != null) {
            this.teleportTo(this.arenaHome.getX() + 0.5D, this.arenaHome.getY(),
                    this.arenaHome.getZ() + 0.5D);
        }
        setState(STATE_SLEEPING);
    }

    /** Player entrou na arena: levanta e ruge (cutscene), depois luta. */
    public void startIntro(LivingEntity intruder) {
        if (getAttackState() != STATE_SLEEPING) return;
        this.introRoared = false;
        this.setNoAi(true);
        this.setTarget(intruder);
        setState(STATE_INTRO);
        sendCutscenePacket(true, INTRO_TICKS + 10);
    }

    private void tickIntro(int t) {
        this.getNavigation().stop();
        this.setDeltaMovement(0, Math.min(0.0D, this.getDeltaMovement().y), 0);
        LivingEntity target = this.getTarget();
        if (target != null && target.isAlive()) {
            faceTargetSlowly(2.0F);
        }
        if (t == 34 && !this.introRoared) {
            this.introRoared = true;
            this.playSound(SoundEvents.WARDEN_ROAR, 3.2F, 0.45F);
            this.playSound(SoundEvents.RAVAGER_ROAR, 2.8F, 0.4F);
            if (this.level() instanceof ServerLevel server) {
                Vec3 look = Vec3.directionFromRotation(0, this.getYRot());
                server.sendParticles(ParticleTypes.SONIC_BOOM,
                        this.getX() + look.x * 3.4D, this.getY() + 4.0D,
                        this.getZ() + look.z * 3.4D, 1, 0, 0, 0, 0);
                server.sendParticles(ParticleTypes.FLAME,
                        this.getX() + look.x * 3.4D, this.getY() + 4.3D,
                        this.getZ() + look.z * 3.4D, 26, 0.7D, 0.4D, 0.7D, 0.04D);
                spawnGroundDebris(server, 4.2D, 55);
            }
        }
        if (t >= INTRO_TICKS) {
            this.setNoAi(false);
            setState(STATE_IDLE);
            this.cooldown = 8;
            // Barra de boss aparece so quando a luta comeca de verdade
            if (this.level() instanceof ServerLevel server) {
                for (ServerPlayer player : server.players()) {
                    if (player.distanceToSqr(this) <= 64.0D * 64.0D) {
                        this.bossBar.addPlayer(player);
                    }
                }
            }
            sendCutscenePacket(false, 12);
        }
    }

    private void sendCutscenePacket(boolean start, int durationTicks) {
        if (!(this.level() instanceof ServerLevel server)) return;
        DeathCutscenePacket packet = new DeathCutscenePacket(
                this.getId(), durationTicks, start);
        for (ServerPlayer player : server.players()) {
            if (player.distanceToSqr(this) <= 48.0D * 48.0D) {
                DinoBossMod.CHANNEL.send(
                        PacketDistributor.PLAYER.with(() -> player), packet);
            }
        }
    }
}
