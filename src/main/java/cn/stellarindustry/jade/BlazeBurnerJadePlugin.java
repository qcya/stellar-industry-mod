package cn.stellarindustry.jade;

import com.simibubi.create.content.processing.burner.BlazeBurnerBlock;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlockEntity;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaCommonRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.WailaPlugin;
import snownee.jade.api.config.IPluginConfig;

@WailaPlugin("create")
public final class BlazeBurnerJadePlugin implements IWailaPlugin {
    @Override
    public void register(IWailaCommonRegistration registration) {
        registration.registerBlockDataProvider(FuelProvider.INSTANCE, BlazeBurnerBlockEntity.class);
    }

    @Override
    public void registerClient(IWailaClientRegistration registration) {
        registration.registerBlockComponent(FuelProvider.INSTANCE, BlazeBurnerBlock.class);
    }

    private enum FuelProvider implements IBlockComponentProvider, IServerDataProvider<BlockAccessor> {
        INSTANCE;

        private static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("fractalblock", "blaze_burner_fuel");
        private static final String BURN_TICKS = "StellarBurnTicks";

        @Override
        public ResourceLocation getUid() {
            return ID;
        }

        @Override
        public void appendServerData(CompoundTag data, BlockAccessor accessor) {
            if (accessor.getBlockEntity() instanceof BlazeBurnerBlockEntity burner && !burner.isCreative()) {
                data.putInt(BURN_TICKS, burner.getRemainingBurnTime());
            }
        }

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            int ticks = accessor.getServerData().getInt(BURN_TICKS);
            if (ticks <= 0) return;
            int seconds = Math.ceilDiv(ticks, 20);
            String duration = String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60);
            tooltip.add(Component.translatable("tooltip.fractalblock.blaze_burner_fuel", duration)
                    .withStyle(ChatFormatting.GOLD), ID);
        }
    }
}
