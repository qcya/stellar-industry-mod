package cn.fractalblock.cloche;

import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.material.Fluids;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaCommonRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.WailaPlugin;
import snownee.jade.api.config.IPluginConfig;

@WailaPlugin
public final class ClocheJadePlugin implements IWailaPlugin {
    @Override
    public void register(IWailaCommonRegistration registration) {
        registration.registerBlockDataProvider(Provider.INSTANCE, ClocheEntity.class);
    }

    @Override
    public void registerClient(IWailaClientRegistration registration) {
        registration.registerBlockComponent(Provider.INSTANCE, ClocheBlock.class);
    }

    private enum Provider implements IBlockComponentProvider, IServerDataProvider<BlockAccessor> {
        INSTANCE;

        private static final ResourceLocation UID = ResourceLocation.fromNamespaceAndPath("fractalblock", "cloche_status");
        private static final ClocheEntity.Status[] STATUSES = ClocheEntity.Status.values();

        @Override
        public ResourceLocation getUid() {
            return UID;
        }

        @Override
        public void appendServerData(CompoundTag data, BlockAccessor accessor) {
            if (!(accessor.getBlockEntity() instanceof ClocheEntity part)) return;
            ClocheEntity cloche = part.master();
            if (cloche == null) return;
            data.putInt("ClocheStatus", cloche.status().ordinal());
            data.putInt("ClocheGrowth", Math.round(100 * cloche.growthProgress()));
            data.putInt("ClocheEnergy", cloche.storedEnergy());
            data.putInt("ClocheFluid", cloche.tank().getFluidAmount());
            data.putBoolean("ClocheLava", cloche.tank().getFluid().is(Fluids.LAVA));
        }

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            CompoundTag data = accessor.getServerData();
            if (!data.contains("ClocheStatus")) return;
            ClocheEntity.Status status = STATUSES[data.getInt("ClocheStatus")];
            tooltip.add(Component.translatable("tooltip.fractalblock.cloche.progress", status.label(), data.getInt("ClocheGrowth")));
            String fluid = data.getBoolean("ClocheLava") ? "lava_meter" : "water_meter";
            tooltip.add(Component.translatable("screen.fractalblock.cloche." + fluid, data.getInt("ClocheFluid"))
                    .withStyle(ChatFormatting.AQUA).append("  ·  ")
                    .append(Component.translatable("screen.fractalblock.cloche.energy_meter", data.getInt("ClocheEnergy"))
                            .withStyle(ChatFormatting.GOLD)));
        }
    }
}
