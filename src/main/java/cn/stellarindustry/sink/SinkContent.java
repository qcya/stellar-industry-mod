package cn.stellarindustry.sink;

import cn.fractalblock.FractalMod;
import cn.stellarindustry.sink.SinkBlock;
import cn.stellarindustry.sink.SinkEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;

public final class SinkContent {
    public static final DeferredBlock<SinkBlock> SINK = FractalMod.BLOCKS.register("sink", SinkBlock::new);
    public static final DeferredItem<BlockItem> ITEM = FractalMod.ITEMS.registerSimpleBlockItem("sink", SINK);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SinkEntity>> ENTITY = FractalMod.TYPES.register("sink", () -> BlockEntityType.Builder.of(SinkEntity::new, (Block[])new Block[]{(Block)SINK.get()}).build(null));

    public static void init(IEventBus bus) {
        bus.addListener(SinkContent::capabilities);
    }

    private static void capabilities(RegisterCapabilitiesEvent e) {
        e.registerBlockEntity(Capabilities.FluidHandler.BLOCK, ENTITY.get(), (be, side) -> be.water);
    }
}

