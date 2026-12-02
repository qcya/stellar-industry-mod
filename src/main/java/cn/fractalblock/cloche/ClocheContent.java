package cn.fractalblock.cloche;

import cn.fractalblock.FractalMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ClocheContent {
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("fractalblock", "cloche");
    public static final DeferredBlock<ClocheBlock> BLOCK = FractalMod.BLOCKS.register("cloche", ClocheBlock::new);
    public static final DeferredItem<BlockItem> ITEM = FractalMod.ITEMS.registerSimpleBlockItem("cloche", BLOCK);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ClocheEntity>> ENTITY =
            FractalMod.TYPES.register("cloche", () -> BlockEntityType.Builder.of(ClocheEntity::new, BLOCK.get()).build(null));
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, "fractalblock");
    public static final DeferredHolder<MenuType<?>, MenuType<ClocheMenu>> MENU = MENUS.register("cloche",
            () -> new MenuType<>(ClocheMenu::new, FeatureFlags.DEFAULT_FLAGS));

    private ClocheContent() {}

    public static void init(IEventBus bus) {
        MENUS.register(bus);
        bus.addListener(ClocheContent::registerCapabilities);
        if (!ModList.get().isLoaded("immersiveengineering")) {
            ResourceLocation oldCloche = ResourceLocation.fromNamespaceAndPath("immersiveengineering", "cloche");
            FractalMod.BLOCKS.addAlias(oldCloche, ID);
            FractalMod.ITEMS.addAlias(oldCloche, ID);
            FractalMod.TYPES.addAlias(ResourceLocation.fromNamespaceAndPath("immersiveengineering", "cloche_master"), ID);
            FractalMod.TYPES.addAlias(ResourceLocation.fromNamespaceAndPath("immersiveengineering", "cloche_dummy"), ID);
        }
    }

    private static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, ENTITY.get(), ClocheEntity::itemPort);
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, ENTITY.get(), ClocheEntity::fluidPort);
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, ENTITY.get(), ClocheEntity::energyPort);
    }
}
