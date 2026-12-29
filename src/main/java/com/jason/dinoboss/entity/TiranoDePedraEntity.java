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
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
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

    public TiranoDePedraEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        this.xpReward = 500;
        this.setMaxUpStep(1.5F);
        this.setPersistenceRequired();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 2500.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.30D)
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
        this.goalSelector.addGoal(7, new WaterAvoidingRandomStrollGoal(this, 0.55D));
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
        return SoundEvents.RAVAGER_AMBIENT;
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
        this.bossBar.addPlayer(player);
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
        // Atordoado depois de bater na parede: toma dano extra (janela soulslike)
        if (getAttackState() == STATE_STUNNED) {
            amount *= 1.5F;
        }
        // Durante o rugido de transicao de fase ele nao pode ser interrompido
        return super.hurt(source, amount);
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

        // Virada pesada: limita quantos graus ele gira por tick (soulslike)
        float maxTurn = this.isEnraged() ? 5.0F : 3.2F;
        if (getAttackState() != STATE_TAIL) {
            float delta = Mth.wrapDegrees(this.getYRot() - prevYaw);
            if (Math.abs(delta) > maxTurn) {
                this.setYRot(prevYaw + Math.signum(delta) * maxTurn);
            }
        }
        this.yBodyRot = this.getYRot();
        this.yHeadRot = this.getYRot();

        if (this.cooldown > 0) this.cooldown--;
        if (this.roarCooldown > 0) this.roarCooldown--;

        // Transicao de fase em 50% de vida
        if (!this.phaseTwoTriggered && this.getHealth() <= this.getMaxHealth() * 0.5F && this.isAlive()) {
            this.phaseTwoTriggered = true;
            this.entityData.set(DATA_ENRAGED, true);
            this.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.38D);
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
            if (t >= 70) endAttack(30);
        } else {
            setState(STATE_IDLE);
        }
    }

    private void endAttack(int cooldownTicks) {
        setState(STATE_IDLE);
        this.cooldown = this.isEnraged() ? (int) (cooldownTicks * 0.6F) : cooldownTicks;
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

    private void tickIdle() {
        LivingEntity target = target();
        if (target == null) {
            return;
        }
        double dist = this.distanceTo(target);
        double angle = angleToTarget(target);

        // Perseguicao: anda mais devagar enquanto ainda esta virando (peso)
        double speed = angle > 60 ? 0.45D : (angle > 25 ? 0.75D : 1.0D);
        if (dist > 3.6D) {
            this.getNavigation().moveTo(target, speed);
        } else {
            this.getNavigation().stop();
            this.getLookControl().setLookAt(target, 10.0F, 10.0F);
        }

        if (this.cooldown > 0 || !this.onGround()) {
            return;
        }

        // Escolha do golpe conforme distancia e angulo (moveset soulslike)
        float r = this.random.nextFloat();
        if (angle > 110 && dist < 8.5D) {
            startTail();                       // alvo atras: rabada
        } else if (dist < 4.2D && angle > 55 && r < 0.55F) {
            startTail();                       // alvo colado do lado: rabada
        } else if (dist < 4.6D && r < 0.45F) {
            startStomp();                      // alvo embaixo: pisao
        } else if (dist >= 3.4D && dist < 8.0D && angle < 45) {
            startBite();                       // media distancia na frente: mordida
        } else if (dist >= 8.0D && dist < 15.0D && angle < 35) {
            if (r < 0.55F) startLeap(target);  // longe: salto com impacto
            else startCharge();                // ou investida
        } else if (dist >= 15.0D && dist < 26.0D && angle < 30 && r < 0.5F) {
            startLeap(target);
        } else if (dist < 11.0D && this.roarCooldown <= 0 && r < 0.18F) {
            startRoar(false);                  // rugido ocasional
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
        faceTargetSlowly(2.0F);
        if (t == 18) {
            // Avanco da cabeca: pequeno impulso para frente
            Vec3 look = Vec3.directionFromRotation(0, this.getYRot());
            this.setDeltaMovement(look.x * 0.45D, this.getDeltaMovement().y, look.z * 0.45D);
            this.playSound(SoundEvents.RAVAGER_ATTACK, 2.2F, 0.5F);
        }
        if (t >= 18 && t <= 26 && !this.didHit) {
            for (LivingEntity e : entitiesInFront(7.6D, 55.0D)) {
                damage(e, this.isEnraged() ? 32.0F : 26.0F, 1.6D, 0.45D);
                this.didHit = true;
            }
        }
        if (t >= 52) endAttack(45);
    }

    // ----------------------------------------------------------------- rabada
    private void startTail() {
        setState(STATE_TAIL);
        this.getNavigation().stop();
        this.playSound(SoundEvents.RAVAGER_AMBIENT, 2.0F, 0.4F);
    }

    private void tickTail(int t) {
        this.getNavigation().stop();
        if (t >= 20 && t <= 40) {
            // Giro completo de 360 graus com a cauda esticada
            this.setYRot(this.getYRot() + 18.0F);
            if (t == 20 || t == 30) {
                this.playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 2.4F, 0.35F);
            }
            for (LivingEntity e : nearbyLiving(8.0D)) {
                if (hitThisAttack.add(e.getUUID())) {
                    Vec3 away = e.position().subtract(this.position()).normalize();
                    // Empurrao tangencial (segue o giro) + para fora
                    Vec3 tangent = new Vec3(-away.z, 0, away.x);
                    damage(e, this.isEnraged() ? 26.0F : 21.0F, 0.0D, 0.35D);
                    e.setDeltaMovement(e.getDeltaMovement().add(
                            away.x * 1.1D + tangent.x * 1.3D, 0.35D,
                            away.z * 1.1D + tangent.z * 1.3D));
                    e.hurtMarked = true;
                }
            }
        }
        if (t >= 66) endAttack(50);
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
            faceTargetSlowly(1.5F);
            if (t >= 26) {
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
        if (t > 34 && this.onGround()) {
            landImpact();
        } else if (t > 90) {
            endAttack(40); // seguranca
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
        // Dano imediato em quem estiver colado
        for (LivingEntity e : nearbyLiving(4.2D)) {
            if (hitThisAttack.add(e.getUUID())) {
                damage(e, 30.0F, 1.8D, 0.7D);
            }
        }
    }

    private void tickShockwave(int t) {
        this.getNavigation().stop();
        // Anel que se expande ate 14 blocos; acerta quem estiver na borda do anel
        double radius = 2.0D + t * 0.45D;
        if (this.level() instanceof ServerLevel server && radius <= 14.5D) {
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
        if (radius <= 14.5D) {
            for (LivingEntity e : nearbyLiving(15.5D)) {
                double d = horizontalDist(e);
                boolean onGroundish = Math.abs(e.getY() - this.getY()) < 2.2D;
                if (onGroundish && d >= radius - 1.4D && d <= radius + 1.4D
                        && hitThisAttack.add(e.getUUID())) {
                    float dmg = (float) Math.max(10.0D, 26.0D - radius);
                    damage(e, this.isEnraged() ? dmg * 1.25F : dmg, 1.5D, 0.65D);
                }
            }
        }
        if (t >= 62) endAttack(55);
    }

    // ----------------------------------------------------------------- rugido
    private void startRoar(boolean phaseTransition) {
        setState(STATE_ROAR);
        this.getNavigation().stop();
        this.roarCooldown = 500;
        this.playSound(SoundEvents.WARDEN_ROAR, 3.0F, 0.45F);
        this.playSound(SoundEvents.RAVAGER_ROAR, 2.6F, 0.4F);
    }

    private void tickRoar(int t) {
        this.getNavigation().stop();
        if (t == 22) {
            for (LivingEntity e : nearbyLiving(13.0D)) {
                Vec3 away = e.position().subtract(this.position());
                double d = Math.max(1.0D, away.horizontalDistance());
                Vec3 push = away.normalize().scale(14.0D / d * 0.55D);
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
        if (t >= 58) endAttack(35);
    }

    // --------------------------------------------------------------- investida
    private void startCharge() {
        setState(STATE_CHARGE);
        this.getNavigation().stop();
        this.playSound(SoundEvents.RAVAGER_AMBIENT, 2.2F, 0.4F);
    }

    private void tickCharge(int t) {
        if (t < 30) {
            // Telegraph: raspa a pata no chao, cabeca baixa, mira travando
            this.getNavigation().stop();
            faceTargetSlowly(1.8F);
            if (t % 10 == 0 && this.level() instanceof ServerLevel server) {
                spawnGroundDebris(server, 2.0D, 12);
            }
            if (t == 29) {
                this.chargeDir = Vec3.directionFromRotation(0, this.getYRot());
                this.playSound(SoundEvents.RAVAGER_ROAR, 2.4F, 0.5F);
            }
            return;
        }
        if (t <= 58) {
            double speed = this.isEnraged() ? 1.0D : 0.85D;
            this.setDeltaMovement(this.chargeDir.x * speed,
                    this.getDeltaMovement().y, this.chargeDir.z * speed);
            if (t % 3 == 0) {
                this.playSound(SoundEvents.RAVAGER_STEP, 1.6F, 0.45F);
                if (this.level() instanceof ServerLevel server) {
                    spawnGroundDebris(server, 2.4D, 8);
                }
            }
            for (LivingEntity e : entitiesInFront(5.2D, 60.0D)) {
                if (hitThisAttack.add(e.getUUID())) {
                    damage(e, this.isEnraged() ? 34.0F : 28.0F, 2.2D, 0.6D);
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
        if (t >= 84) endAttack(55);
    }

    // ------------------------------------------------------------------ pisao
    private void startStomp() {
        setState(STATE_STOMP);
        this.getNavigation().stop();
        this.playSound(SoundEvents.RAVAGER_AMBIENT, 2.0F, 0.42F);
    }

    private void tickStomp(int t) {
        this.getNavigation().stop();
        faceTargetSlowly(1.5F);
        if (t == 17) {
            this.playSound(SoundEvents.GENERIC_EXPLODE, 1.8F, 0.6F);
            this.playSound(SoundEvents.ANVIL_LAND, 1.8F, 0.5F);
            if (this.level() instanceof ServerLevel server) {
                spawnGroundDebris(server, 3.2D, 45);
                server.sendParticles(ParticleTypes.EXPLOSION, this.getX(), this.getY() + 0.4D,
                        this.getZ(), 3, 1.6D, 0.3D, 1.6D, 0.03D);
            }
            for (LivingEntity e : nearbyLiving(6.2D)) {
                if (Math.abs(e.getY() - this.getY()) < 2.5D) {
                    damage(e, this.isEnraged() ? 26.0F : 21.0F, 1.4D, 0.8D);
                }
            }
        }
        if (t >= 46) endAttack(42);
    }

    // ---------------------------------------------------------------- helpers
    private void faceTargetSlowly(float maxDeg) {
        LivingEntity target = target();
        if (target == null) return;
        Vec3 to = target.position().subtract(this.position());
        float desired = (float) Math.toDegrees(Math.atan2(-to.x, to.z));
        float delta = Mth.wrapDegrees(desired - this.getYRot());
        this.setYRot(this.getYRot() + Mth.clamp(delta, -maxDeg, maxDeg));
    }

    private List<LivingEntity> nearbyLiving(double radius) {
        AABB box = this.getBoundingBox().inflate(radius, 3.0D, radius);
        return this.level().getEntitiesOfClass(LivingEntity.class, box,
                e -> e != this && e.isAlive() && !(e instanceof Player p && p.isCreative()));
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
        boolean telegraph = (state == STATE_BITE && t < 18)
                || (state == STATE_TAIL && t < 20)
                || (state == STATE_LEAP && t < 26)
                || (state == STATE_CHARGE && t < 30)
                || (state == STATE_STOMP && t < 17);
        if (telegraph && this.random.nextFloat() < 0.6F) {
            double a = this.random.nextDouble() * Math.PI * 2;
            this.level().addParticle(ParticleTypes.POOF,
                    this.getX() + Math.cos(a) * 2.2D, this.getY() + 0.15D,
                    this.getZ() + Math.sin(a) * 2.2D, 0, 0.03D, 0);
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
        if (state == STATE_STUNNED && this.random.nextFloat() < 0.4F) {
            this.level().addParticle(ParticleTypes.CRIT,
                    this.getX() + (this.random.nextDouble() - 0.5D) * 2.0D,
                    this.getY() + 4.4D,
                    this.getZ() + (this.random.nextDouble() - 0.5D) * 2.0D, 0, 0.05D, 0);
        }
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (this.level() instanceof ServerLevel server) {
            server.sendParticles(ParticleTypes.EXPLOSION_EMITTER,
                    this.getX(), this.getY() + 2.0D, this.getZ(), 3, 1.5D, 1.0D, 1.5D, 0.0D);
        }
        this.bossBar.setProgress(0.0F);
    }
}
