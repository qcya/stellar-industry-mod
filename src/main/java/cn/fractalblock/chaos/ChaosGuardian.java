package cn.fractalblock.chaos;

import com.google.common.primitives.Ints;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

public final class ChaosGuardian extends Mob implements Enemy {
    public static final float MAX_HEALTH = 1_000;
    private static final String BOSS_STATE = "stellar_chaos:guardian_crystals=";
    private static final EntityDataAccessor<Optional<BlockPos>> BEAM_TARGET = SynchedEntityData.defineId(
        ChaosGuardian.class, EntityDataSerializers.OPTIONAL_BLOCK_POS);
    private static final DustParticleOptions SPARK = new DustParticleOptions(new Vector3f(.92f, .05f, .23f), 1.5f);

    private final ServerBossEvent bossBar = new ServerBossEvent(getName(), BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.PROGRESS);
    private final List<Bolt> bolts = new ArrayList<>();
    private final Map<ServerPlayer, Long> nextShieldHint = new WeakHashMap<>();
    private BlockPos arena;
    private Vec3 flight = Vec3.ZERO;
    private long nextDeflect;
    private int lastCrystals = -1;

    public ChaosGuardian(EntityType<? extends ChaosGuardian> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
        setPersistenceRequired();
        xpReward = 250;
    }

    static AttributeSupplier.Builder attributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, MAX_HEALTH)
            .add(Attributes.FOLLOW_RANGE, 158).add(Attributes.KNOCKBACK_RESISTANCE, 1);
    }

    void prepare(BlockPos center, UUID uuid, BlockPos position, float health) {
        arena = center;
        setUUID(uuid);
        moveTo(position.getX() + .5, position.getY(), position.getZ() + .5);
        setHealth(Math.clamp(health, 1, MAX_HEALTH));
    }

    BlockPos arena() {
        return arena;
    }

    public Optional<BlockPos> beamTarget() {
        return entityData.get(BEAM_TARGET);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(BEAM_TARGET, Optional.empty());
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel level) || arena == null || !isAlive()) return;
        if (!level.dimension().equals(Level.END)) {
            discard();
            return;
        }
        int crystals = ChaosIslands.remainingCrystals(level, arena);
        updateBar(crystals);
        if (tickCount % 10 == 0 || crystals == 0) chooseBeam(level, crystals);
        flyAndAttack(level, crystals > 0);
        updateBolts(level);
        ChaosIslands.rememberGuardian(level, this);
    }

    private void updateBar(int crystals) {
        if (lastCrystals != crystals) {
            lastCrystals = crystals;
            // The synchronized component keeps the translated title and carries the HUD count in its non-visible style.
            bossBar.setName(getName().copy().withStyle(style -> style.withInsertion(BOSS_STATE + crystals)));
            bossBar.setColor(crystals > 0 ? BossEvent.BossBarColor.PURPLE : BossEvent.BossBarColor.RED);
        }
        bossBar.setProgress(getHealth() / getMaxHealth());
    }

    public static int bossCrystalCount(Component title) {
        String state = title.getStyle().getInsertion();
        if (state == null || !state.startsWith(BOSS_STATE)) return -1;
        Integer crystals = Ints.tryParse(state.substring(BOSS_STATE.length()));
        return crystals != null && crystals >= 0 && crystals <= ChaosIslandLayout.CRYSTAL_COUNT ? crystals : -1;
    }

    private void chooseBeam(ServerLevel level, int count) {
        BlockPos closest = null;
        double distance = Double.MAX_VALUE;
        for (int i = 0; count > 0 && i < ChaosIslandLayout.CRYSTAL_COUNT; i++) {
            if (!ChaosIslands.crystalIntact(level, arena, i)) continue;
            BlockPos pos = ChaosIslandLayout.crystalPosition(arena, i);
            double candidate = distanceToSqr(Vec3.atCenterOf(pos));
            if (candidate < distance) {
                closest = pos;
                distance = candidate;
            }
        }
        entityData.set(BEAM_TARGET, Optional.ofNullable(closest));
    }

    private void flyAndAttack(ServerLevel level, boolean shielded) {
        ServerPlayer target = level.players().stream().filter(this::withinFight)
            .min(Comparator.comparingDouble(this::distanceToSqr)).orElse(null);
        Vec3 center = Vec3.atCenterOf(arena);
        int phase = (tickCount + 100) % 300;
        double arc = tickCount * .012;
        Vec3 destination = center.add(67 * Math.sin(arc), 58 + 13 * Math.sin(arc * 1.3), 67 * Math.cos(arc));
        double speed = .74;
        if (target != null && phase >= 185) {
            Vec3 approach = target.position().subtract(center);
            double radius = approach.horizontalDistance();
            if (radius > 104) approach = approach.multiply(104 / radius, 1, 104 / radius);
            double altitude = Math.clamp(approach.y + 1.3, -9, 72);
            destination = center.add(approach.x, altitude, approach.z);
            speed = phase >= 250 ? .36 : 1.15;
            if (distanceToSqr(target) < 95 && phase % 19 == 0) attack(level, target, 15);
        } else if (target != null && tickCount % (shielded ? 48 : 39) == 0) {
            fireVolley(level, target, shielded ? 2 : 3);
        }

        Vec3 offset = destination.subtract(position());
        Vec3 intended = offset.normalize().scale(Math.min(speed, offset.length() * .22));
        flight = flight.lerp(intended, .16);
        Vec3 next = position().add(flight);
        if (level.hasChunkAt(BlockPos.containing(next))) setPos(next.x, next.y, next.z);
        if (flight.horizontalDistanceSqr() > .0004) {
            float yaw = (float) (Math.atan2(flight.x, -flight.z) * (180 / Math.PI));
            setYRot(Mth.approachDegrees(getYRot(), yaw, 9));
            setYBodyRot(getYRot());
            setYHeadRot(getYRot());
        }
        setDeltaMovement(Vec3.ZERO);
    }

    private boolean withinFight(ServerPlayer player) {
        if (!player.isAlive() || player.isCreative() || player.isSpectator()) return false;
        return player.distanceToSqr(Vec3.atCenterOf(arena)) < 168 * 168;
    }

    private void fireVolley(ServerLevel level, ServerPlayer player, int count) {
        Vec3 origin = position().add(0, 1.8, 0);
        Vec3 direction = player.getEyePosition().add(player.getDeltaMovement().scale(7)).subtract(origin).normalize();
        for (int i = 0; i < count; i++) {
            double spread = (i - (count - 1) * .5) * .09;
            bolts.add(new Bolt(origin, direction.yRot((float) spread).scale(1.86)));
        }
        level.playSound(null, blockPosition(), SoundEvents.ENDER_DRAGON_SHOOT, SoundSource.HOSTILE, 2.1f, .63f);
        level.sendParticles(ParticleTypes.DRAGON_BREATH, origin.x, origin.y, origin.z, 32, 1.2, .85, 1.2, .21);
    }

    private void updateBolts(ServerLevel level) {
        bolts.removeIf(bolt -> bolt.advance(level));
    }

    private void attack(ServerLevel level, ServerPlayer player, float damage) {
        var type = level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(ChaosCombat.GUARDIAN_ATTACK);
        var source = new DamageSource(type, this);
        player.hurt(source, damage);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (!(level() instanceof ServerLevel level) || amount <= 0 || !isAlive()) return false;
        int crystals = arena == null ? 0 : ChaosIslands.remainingCrystals(level, arena);
        if (crystals > 0 || !ChaosCombat.canDamage(source)) {
            deflect(level, source, crystals);
            return false;
        }
        boolean damaged = super.hurt(source, Math.min(45, amount * 2.35f));
        if (damaged) {
            bossBar.setProgress(getHealth() / getMaxHealth());
            ChaosIslands.rememberGuardian(level, this);
        }
        return damaged;
    }

    private void deflect(ServerLevel level, DamageSource source, int crystals) {
        long now = level.getGameTime();
        if (now >= nextDeflect) {
            nextDeflect = now + 12;
            level.playSound(null, blockPosition(), ChaosContent.SHIELD_STRIKE.get(), SoundSource.HOSTILE,
                2, .9f + random.nextFloat() * .2f);
            level.sendParticles(SPARK, getX(), getY() + 1.7, getZ(), 28, 3.2, 1, 3.2, .03);
        }
        if (crystals > 0 && source.getEntity() instanceof ServerPlayer player
                && now >= nextShieldHint.getOrDefault(player, Long.MIN_VALUE)) {
            nextShieldHint.put(player, now + 60);
            player.displayClientMessage(Component.translatable("entity.fractalblock.chaos_guardian.break_crystals", crystals), true);
        }
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        bossBar.removeAllPlayers();
        if (arena != null && level() instanceof ServerLevel level) {
            ChaosIslands.win(level, arena);
            level.playSound(null, blockPosition(), SoundEvents.ENDER_DRAGON_DEATH, SoundSource.HOSTILE, 5, .72f);
        }
    }

    @Override
    protected void tickDeath() {
        if (++deathTime >= 58 && !level().isClientSide()) remove(RemovalReason.KILLED);
        if (level() instanceof ServerLevel level && deathTime % 4 == 0) {
            level.sendParticles(ParticleTypes.EXPLOSION, getX(), getY() + 1.8, getZ(), 7, 3.3, 1.7, 3.3, .03);
        }
    }

    @Override
    public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        if (arena != null && isAlive()) {
            updateBar(ChaosIslands.remainingCrystals(player.serverLevel(), arena));
            bossBar.addPlayer(player);
        }
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        bossBar.removePlayer(player);
    }

    @Override
    public void remove(RemovalReason reason) {
        super.remove(reason);
        bossBar.removeAllPlayers();
    }

    @Override
    public SoundSource getSoundSource() {
        return SoundSource.HOSTILE;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.ENDER_DRAGON_GROWL;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.ENDER_DRAGON_HURT;
    }

    @Override
    protected float getSoundVolume() {
        return 1.7f;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (arena != null) tag.putLong("Arena", arena.asLong());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("Arena")) arena = BlockPos.of(tag.getLong("Arena"));
    }

    private final class Bolt {
        private Vec3 position;
        private final Vec3 velocity;
        private int life = 90;

        private Bolt(Vec3 start, Vec3 velocity) {
            position = start;
            this.velocity = velocity;
        }

        private boolean advance(ServerLevel level) {
            if (--life <= 0) return true;
            Vec3 next = position.add(velocity);
            if (!level.hasChunkAt(BlockPos.containing(next))) return true;
            var hit = level.clip(new ClipContext(position, next, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, ChaosGuardian.this));
            Vec3 pathEnd = hit.getLocation();
            var blockers = level.getEntitiesOfClass(ServerPlayer.class, new AABB(position, pathEnd).inflate(1.25),
                ChaosGuardian.this::withinFight);
            level.sendParticles(SPARK, pathEnd.x, pathEnd.y, pathEnd.z, 6, .28, .28, .28, .03);
            level.sendParticles(ParticleTypes.DRAGON_BREATH, pathEnd.x, pathEnd.y, pathEnd.z, 4, .35, .35, .35, .08);
            if (hit.getType() == HitResult.Type.MISS && blockers.isEmpty()) {
                position = next;
                return false;
            }
            level.sendParticles(ParticleTypes.EXPLOSION, pathEnd.x, pathEnd.y, pathEnd.z, 3, 1.1, .7, 1.1, .05);
            level.playSound(null, BlockPos.containing(pathEnd), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 1.45f, .92f);
            var blast = new AABB(pathEnd, pathEnd).inflate(3.4);
            for (var player : level.getEntitiesOfClass(ServerPlayer.class, blast, ChaosGuardian.this::withinFight)) {
                attack(level, player, 18);
            }
            return true;
        }
    }
}
