package cn.fractalblock.curse;

import java.util.UUID;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@EventBusSubscriber(modid = "fractalblock")
public final class CursedMusicBoxCurse {
    public static final int RECOVERY_TICKS = 20 * 10;
    public static final int FULL_EFFECT_TICKS = 20 * 5;
    private static final String REMAINING = "stellar_cursed_music_box_ticks";
    private static final String RECOVERING = "stellar_cursed_music_box_recovery";
    private static final String BOUND_BOX = "stellar_cursed_music_box_binding";
    private static final ResourceKey<DamageType> COMPLETION = ResourceKey.create(Registries.DAMAGE_TYPE,
        ResourceLocation.fromNamespaceAndPath("fractalblock", "cursed_music_box"));
    private static final ThreadLocal<Expiry> EXPIRY = new ThreadLocal<>();

    private CursedMusicBoxCurse() {}

    public static boolean activate(ServerPlayer player) {
        var expiry = EXPIRY.get();
        if (!player.isAlive() || remainingTicks(player) > 0 || (expiry != null && expiry.player == player)) return false;
        var persisted = player.getPersistentData();
        var data = persisted.getCompound(Player.PERSISTED_NBT_TAG);
        data.putInt(REMAINING, CursedMusicBoxTrack.TOTAL_TICKS);
        persisted.put(Player.PERSISTED_NBT_TAG, data);
        return true;
    }

    public static boolean stop(ServerPlayer player) {
        var data = data(player);
        if (data.getInt(REMAINING) <= 0) return false;
        data.remove(REMAINING);
        data.remove(RECOVERING);
        if (player.getHealth() < 1) player.setHealth(1);
        CursedMusicBoxContent.closeAfterCurse(player);
        CursedMusicBoxNetwork.recoveryEnded(player, false);
        return true;
    }

    public static int remainingTicks(ServerPlayer player) {
        return Math.max(0, data(player).getInt(REMAINING));
    }

    public static int recoveryTicks(ServerPlayer player) {
        return Math.max(0, data(player).getInt(RECOVERING));
    }

    static void bindBox(ServerPlayer player, UUID session) {
        data(player).putUUID(BOUND_BOX, session);
        CursedMusicBoxBindings.update(player, session);
    }

    static void clearBinding(ServerPlayer player) {
        data(player).remove(BOUND_BOX);
        CursedMusicBoxBindings.update(player, null);
    }

    static void restoreBinding(ServerPlayer player) {
        var data = data(player);
        var session = data.getInt(REMAINING) > 0 && data.hasUUID(BOUND_BOX) ? data.getUUID(BOUND_BOX) : null;
        CursedMusicBoxBindings.update(player, session);
    }

    public static boolean isRecovering(Player player) {
        if (player.isRemoved()) return false;
        if (player instanceof ServerPlayer serverPlayer) return recoveryTicks(serverPlayer) > 0;
        return player.level().isClientSide() && CursedMusicBoxNetwork.isClientRecovering(player);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void ignoreDamageAtZero(LivingIncomingDamageEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && isRecovering(player)) event.setCanceled(true);
    }

    public static float healthDuringRecovery(ServerPlayer player, float requested) {
        var data = data(player);
        if (data.getInt(REMAINING) <= 0) return requested;
        int recovery = data.getInt(RECOVERING);
        if (recovery > 0) return 0;
        if (requested > 0 || player.isRemoved()) return requested;

        // Tell the owner and observers before the zero-health value is written and synchronized.
        data.putInt(RECOVERING, RECOVERY_TICKS);
        CursedMusicBoxNetwork.recoveryStarted(player);
        return 0;
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        for (var player : event.getServer().getPlayerList().getPlayers()) {
            if (player.isRemoved()) continue;
            var data = data(player);
            int remaining = data.getInt(REMAINING);
            if (remaining > 1) {
                data.putInt(REMAINING, remaining - 1);
                advanceRecovery(player, data);
            } else if (remaining == 1) {
                expire(player, data);
            }
        }
    }

    private static CompoundTag data(ServerPlayer player) {
        return player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
    }

    private static void advanceRecovery(ServerPlayer player, CompoundTag data) {
        int recovery = data.getInt(RECOVERING);
        if (recovery > 1) {
            data.putInt(RECOVERING, recovery - 1);
        } else if (recovery == 1) {
            data.remove(RECOVERING);
            player.setHealth(1);
            CursedMusicBoxNetwork.recoveryEnded(player, false);
        } else if (player.getHealth() <= 0) {
            player.setHealth(0);
        }
    }

    private static void expire(ServerPlayer player, CompoundTag data) {
        var damageType = player.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(COMPLETION);
        var source = new DamageSource(damageType);
        EXPIRY.set(new Expiry(player, source));
        try {
            player.getCombatTracker().recordDamage(source, Math.max(1, player.getHealth()));
            data.remove(REMAINING);
            data.remove(RECOVERING);
            CursedMusicBoxContent.closeAfterCurse(player);
            CursedMusicBoxNetwork.recoveryEnded(player, true);
            player.setHealth(0);
            player.die(source);
        } finally {
            EXPIRY.remove();
        }
    }

    public static boolean preventsDeath(ServerPlayer player, DamageSource source) {
        if (remainingTicks(player) > 0) {
            player.setHealth(0);
            return true;
        }
        var expiry = EXPIRY.get();
        if (expiry == null || expiry.player != player) return false;
        if (expiry.source != source || expiry.deathStarted) return true;
        expiry.deathStarted = true;
        return false;
    }

    public static boolean isCompletion(LivingEntity entity, DamageSource source) {
        var expiry = EXPIRY.get();
        return expiry != null && expiry.player == entity && expiry.source == source;
    }

    private static final class Expiry {
        private final ServerPlayer player;
        private final DamageSource source;
        private boolean deathStarted;

        private Expiry(ServerPlayer player, DamageSource source) {
            this.player = player;
            this.source = source;
        }
    }
}
