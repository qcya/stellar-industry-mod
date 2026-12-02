package cn.fractalblock;

import cn.fractalblock.chaos.ChaosContent;
import cn.fractalblock.cloche.ClocheContent;
import cn.fractalblock.curse.CursedMusicBoxContent;
import cn.stellarindustry.sink.SinkContent;
import cn.stellarindustry.threshold.LiminalThreshold;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

@Mod(value="fractalblock")
public class FractalMod {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks((String)"fractalblock");
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems((String)"fractalblock");
    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create((ResourceKey)Registries.CREATIVE_MODE_TAB, (String)"xinghai_industry");
    public static final DeferredRegister<BlockEntityType<?>> TYPES = DeferredRegister.create((ResourceKey)Registries.BLOCK_ENTITY_TYPE, (String)"fractalblock");
    public static final DeferredBlock<Block> BLOCK = BLOCKS.register("fractal", () -> new FractalBlock(BlockBehaviour.Properties.of().strength(0.0f).sound(SoundType.STONE).noOcclusion()));
    public static final DeferredItem<BlockItem> ITEM = ITEMS.registerSimpleBlockItem("fractal", BLOCK);
    public static final DeferredItem<Item> TAB_ICON = ITEMS.registerSimpleItem("tab_icon");
    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> TAB = TABS.register("main", () -> CreativeModeTab.builder().title((Component)Component.translatable((String)"itemGroup.xinghai_industry.main")).icon(() -> new ItemStack((ItemLike)TAB_ICON.get())).displayItems((itemDisplayParameters, output) -> {
        output.accept((ItemLike)ITEM.get());
        output.accept((ItemLike)SinkContent.ITEM.get());
        output.accept(ClocheContent.ITEM.get());
        output.accept(CursedMusicBoxContent.BOX.get());
    }).build());
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<FractalEntity>> ENTITY = TYPES.register("fractal", () -> BlockEntityType.Builder.of(FractalEntity::new, (Block[])new Block[]{(Block)BLOCK.get()}).build(null));

    public FractalMod(IEventBus iEventBus) {
        SinkContent.init(iEventBus);
        ClocheContent.init(iEventBus);
        ChaosContent.register(iEventBus);
        CursedMusicBoxContent.register(iEventBus);
        new LiminalThreshold(iEventBus);
        BLOCKS.register(iEventBus);
        ITEMS.register(iEventBus);
        TYPES.register(iEventBus);
        TABS.register(iEventBus);
    }

    public static class FractalBlock
    extends BaseEntityBlock {
        public FractalBlock(BlockBehaviour.Properties p) {
            super(p);
        }

        protected MapCodec<? extends BaseEntityBlock> codec() {
            return FractalBlock.simpleCodec(FractalBlock::new);
        }

        public RenderShape getRenderShape(BlockState s) {
            return RenderShape.INVISIBLE;
        }

        public BlockEntity newBlockEntity(BlockPos p, BlockState s) {
            return new FractalEntity(p, s);
        }
    }

    public static class FractalEntity
    extends BlockEntity {
        public FractalEntity(BlockPos p, BlockState s) {
            super((BlockEntityType)ENTITY.get(), p, s);
        }
    }
}

