package cn.fractalblock.chaos;

import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.registries.RegisterEvent;

/** Shares the persisted collapse deadline with clients independently of chunk tracking. */
@EventBusSubscriber(modid = ChaosContent.MOD_ID, bus = EventBusSubscriber.Bus.MOD)
public final class ChaosImplosionEffects {
    public static final int PRELUDE_TICKS = 700;
    public static final int VISUAL_TICKS = 1_000;
    private static final int VIEW_RANGE = 1_024;
    private static final ResourceLocation BOOM_ID = ResourceLocation.fromNamespaceAndPath("stellar_chaos", "implosion_boom");
    private static final SoundEvent BOOM = SoundEvent.createFixedRangeEvent(BOOM_ID, VIEW_RANGE);
    private static volatile Consumer<Pulse> clientReceiver = ignored -> { };

    static void begin(ServerLevel level, BlockPos center, long detonatesAt, int radius) {
        sendPulse(level, center, detonatesAt - level.getGameTime(), radius, detonatesAt);
    }

    static void tick(ServerLevel level, BlockPos center, long remainingTicks, int radius, long detonatesAt) {
        if (remainingTicks < -VISUAL_TICKS || remainingTicks % 10 != 0) return;
        sendPulse(level, center, remainingTicks, radius, detonatesAt);
    }

    private static void sendPulse(ServerLevel level, BlockPos center, long remainingTicks, int radius, long detonatesAt) {
        var pulse = new Pulse(level.dimension().location(), center, detonatesAt, (int) remainingTicks);
        PacketDistributor.sendToPlayersNear(level, null, center.getX() + .5, center.getY() + .5,
            center.getZ() + .5, Math.max(VIEW_RANGE, radius + 64), pulse);
    }

    public static void onClientPulse(Consumer<Pulse> receiver) {
        clientReceiver = receiver;
    }

    @SubscribeEvent
    public static void registerSound(RegisterEvent event) {
        event.register(Registries.SOUND_EVENT, BOOM_ID, () -> BOOM);
    }

    @SubscribeEvent
    public static void registerPayload(RegisterPayloadHandlersEvent event) {
        event.registrar("chaos-implosion-1").playToClient(Pulse.TYPE, Pulse.CODEC,
            (pulse, context) -> clientReceiver.accept(pulse));
    }

    public record Pulse(ResourceLocation dimension, BlockPos center, long detonatesAt, int remaining) implements CustomPacketPayload {
        private static final Type<Pulse> TYPE = new Type<>(ChaosContent.id("chaos_implosion_visual"));
        private static final StreamCodec<RegistryFriendlyByteBuf, Pulse> CODEC = StreamCodec.composite(
            ResourceLocation.STREAM_CODEC, Pulse::dimension, BlockPos.STREAM_CODEC, Pulse::center,
            ByteBufCodecs.VAR_LONG, Pulse::detonatesAt, ByteBufCodecs.VAR_INT, Pulse::remaining, Pulse::new);

        @Override
        public Type<Pulse> type() {
            return TYPE;
        }
    }

    private ChaosImplosionEffects() { }
}
