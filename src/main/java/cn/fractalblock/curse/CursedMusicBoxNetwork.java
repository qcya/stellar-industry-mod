package cn.fractalblock.curse;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

public final class CursedMusicBoxNetwork {
    private static final Map<UUID, Boolean> CLIENT_RECOVERING = new HashMap<>();
    private static volatile Consumer<State> clientReceiver = ignored -> {};

    static void register(IEventBus bus) {
        bus.addListener(CursedMusicBoxNetwork::registerPayloads);
        NeoForge.EVENT_BUS.addListener(CursedMusicBoxNetwork::onLogin);
        NeoForge.EVENT_BUS.addListener(CursedMusicBoxNetwork::onDimensionChange);
        NeoForge.EVENT_BUS.addListener(CursedMusicBoxNetwork::onRespawn);
        NeoForge.EVENT_BUS.addListener(CursedMusicBoxNetwork::onTick);
    }

    public static void sync(ServerPlayer player) {
        PacketDistributor.sendToPlayer(player,
            new State(CursedMusicBoxCurse.remainingTicks(player), CursedMusicBoxCurse.recoveryTicks(player)));
    }

    public static void recoveryStarted(ServerPlayer player) {
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, new RecoveryPose(player.getUUID(), true, false));
        sync(player);
    }

    public static void recoveryEnded(ServerPlayer player, boolean terminal) {
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, new RecoveryPose(player.getUUID(), false, terminal));
        sync(player);
    }

    public static boolean isClientRecovering(Player player) {
        Boolean recovering = CLIENT_RECOVERING.get(player.getUUID());
        if (recovering == null) return false;
        // The end packet and the next tracked health update can arrive in different ticks.
        if (recovering || player.getHealth() <= 0) return true;
        CLIENT_RECOVERING.remove(player.getUUID());
        return false;
    }

    public static void clearClientRecovery() {
        CLIENT_RECOVERING.clear();
    }

    public static void onClientState(Consumer<State> receiver) {
        clientReceiver = receiver;
    }

    private static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        CursedMusicBoxCurse.restoreBinding(player);
        if (CursedMusicBoxCurse.recoveryTicks(player) > 0) recoveryStarted(player);
        else if (CursedMusicBoxCurse.remainingTicks(player) > 0) sync(player);
    }

    private static void onDimensionChange(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && CursedMusicBoxCurse.remainingTicks(player) > 0) {
            if (CursedMusicBoxCurse.recoveryTicks(player) > 0) recoveryStarted(player);
            else sync(player);
        }
    }

    private static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) sync(player);
    }

    public static void beforeTracking(ServerPlayer watcher, ServerPlayer target) {
        if (CursedMusicBoxCurse.recoveryTicks(target) > 0) {
            PacketDistributor.sendToPlayer(watcher, new RecoveryPose(target.getUUID(), true, false));
        }
    }

    private static void onTick(ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % 100 != 0) return;
        for (ServerPlayer player : event.getServer().getPlayerList().getPlayers()) {
            if (CursedMusicBoxCurse.remainingTicks(player) > 0) sync(player);
        }
    }

    private static void registerPayloads(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("cursed-music-box-1");
        registrar.playToClient(State.TYPE, State.CODEC, (message, context) -> clientReceiver.accept(message));
        registrar.playToClient(RecoveryPose.TYPE, RecoveryPose.CODEC, (message, context) -> {
            if (message.terminal()) CLIENT_RECOVERING.remove(message.player());
            else if (message.recovering() || CLIENT_RECOVERING.containsKey(message.player())) {
                CLIENT_RECOVERING.put(message.player(), message.recovering());
            }
        });
    }

    public record State(int remainingTicks, int recoveryTicks) implements CustomPacketPayload {
        private static final Type<State> TYPE = new Type<>(id("cursed_music_box_state"));
        private static final StreamCodec<RegistryFriendlyByteBuf, State> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, State::remainingTicks, ByteBufCodecs.VAR_INT, State::recoveryTicks, State::new);

        @Override
        public Type<State> type() {
            return TYPE;
        }
    }

    private record RecoveryPose(UUID player, boolean recovering, boolean terminal) implements CustomPacketPayload {
        private static final Type<RecoveryPose> TYPE = new Type<>(id("cursed_music_box_pose"));
        private static final StreamCodec<RegistryFriendlyByteBuf, RecoveryPose> CODEC = StreamCodec.of(
            (buffer, message) -> {
                buffer.writeUUID(message.player());
                buffer.writeBoolean(message.recovering());
                buffer.writeBoolean(message.terminal());
            },
            buffer -> new RecoveryPose(buffer.readUUID(), buffer.readBoolean(), buffer.readBoolean()));

        @Override
        public Type<RecoveryPose> type() {
            return TYPE;
        }
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath("fractalblock", path);
    }

    private CursedMusicBoxNetwork() {}
}
