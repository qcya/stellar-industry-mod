package cn.fractalblock.chaos;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;

public final class ChaosGuardCrystal extends Entity {
    private static final float MAX_HEALTH = 24;
    private static final EntityDataAccessor<Float> HEALTH = SynchedEntityData.defineId(ChaosGuardCrystal.class,
        EntityDataSerializers.FLOAT);
    private BlockPos arena;
    private int index = -1;
    private long deflectedAt = -20;

    public ChaosGuardCrystal(EntityType<? extends ChaosGuardCrystal> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    void prepare(BlockPos center, int index, UUID uuid, BlockPos anchor) {
        arena = center;
        this.index = index;
        setUUID(uuid);
        setPos(anchor.getX() + .5, anchor.getY(), anchor.getZ() + .5);
    }

    BlockPos arena() {
        return arena;
    }

    int index() {
        return index;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(HEALTH, MAX_HEALTH);
    }

    public float crystalHealth() {
        return entityData.get(HEALTH);
    }

    @Override
    public void tick() {
        super.tick();
        if (arena != null && level() instanceof ServerLevel level
                && !ChaosIslands.crystalIntact(level, arena, index)) discard();
    }

    @Override
    public boolean isPickable() {
        return isAlive();
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (!(level() instanceof ServerLevel level) || !isAlive() || amount <= 0) return false;
        if (!ChaosCombat.canDamage(source)) {
            if (level.getGameTime() - deflectedAt > 12) {
                deflectedAt = level.getGameTime();
                level.playSound(null, blockPosition(), ChaosContent.GUARDIAN_THONK.get(), SoundSource.HOSTILE, 1.2f, .95f);
                level.sendParticles(ParticleTypes.ENCHANT, getX(), getY() + 1.4, getZ(), 12, 1, .9, 1, .03);
            }
            return false;
        }
        float left = Math.max(0, crystalHealth() - amount * 2);
        entityData.set(HEALTH, left);
        if (left > 0) {
            level.playSound(null, blockPosition(), SoundEvents.AMETHYST_CLUSTER_HIT, SoundSource.HOSTILE, 1.6f, .6f);
            level.sendParticles(ParticleTypes.CRIT, getX(), getY() + 1.4, getZ(), 16, .7, .7, .7, .24);
        } else {
            if (arena != null) ChaosIslands.destroyCrystal(level, arena, index);
            level.playSound(null, blockPosition(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 4, .8f);
            level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, getX(), getY() + 1, getZ(), 1, 0, 0, 0, 0);
            discard();
        }
        return true;
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        if (tag.contains("Arena")) arena = BlockPos.of(tag.getLong("Arena"));
        if (tag.contains("Crystal")) index = tag.getInt("Crystal");
        if (tag.contains("CrystalHealth")) entityData.set(HEALTH, Math.clamp(tag.getFloat("CrystalHealth"), 0, MAX_HEALTH));
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        if (arena != null) tag.putLong("Arena", arena.asLong());
        tag.putInt("Crystal", index);
        tag.putFloat("CrystalHealth", crystalHealth());
    }
}
