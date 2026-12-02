package cn.stellarindustry.sink;

import cn.stellarindustry.sink.InfiniteWaterHandler;
import cn.stellarindustry.sink.SinkContent;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

public final class SinkEntity
extends BlockEntity {
    public final InfiniteWaterHandler water = new InfiniteWaterHandler();

    public SinkEntity(BlockPos pos, BlockState state) {
        super((BlockEntityType)SinkContent.ENTITY.get(), pos, state);
    }
}

