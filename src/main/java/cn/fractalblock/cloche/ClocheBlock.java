package cn.fractalblock.cloche;

import com.mojang.serialization.MapCodec;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.fluids.FluidUtil;

public final class ClocheBlock extends BaseEntityBlock {
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    public static final BooleanProperty UPPER = BooleanProperty.create("multiblockslave");
    public static final BooleanProperty CAP = BooleanProperty.create("cap");
    private static final VoxelShape BASE_SHAPE = box(1, 0, 1, 15, 16, 15);
    private static final VoxelShape CHAMBER_SHAPE = box(2, 0, 2, 14, 16, 14);
    private static final VoxelShape CAP_SHAPE = box(2, 0, 2, 14, 7, 14);

    public ClocheBlock() {
        this(Properties.of().strength(3.5f, 6).sound(SoundType.METAL).noOcclusion()
                .requiresCorrectToolForDrops().pushReaction(PushReaction.BLOCK));
    }

    private ClocheBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH)
                .setValue(UPPER, false).setValue(CAP, false));
    }

    @Override
    protected MapCodec<ClocheBlock> codec() {
        return simpleCodec(ClocheBlock::new);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, UPPER, CAP);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockPos pos = context.getClickedPos();
        Level level = context.getLevel();
        if (level.isOutsideBuildHeight(pos.above(2))) return null;
        for (int height = 1; height <= 2; height++) {
            BlockPos upper = pos.above(height);
            if (!level.getBlockState(upper).canBeReplaced(BlockPlaceContext.at(context, upper, Direction.UP))) return null;
        }
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection());
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        if (!level.isClientSide) {
            BlockState chamber = state.setValue(UPPER, true);
            level.setBlock(pos.above(), chamber, UPDATE_ALL);
            level.setBlock(pos.above(2), chamber.setValue(CAP, true), UPDATE_ALL);
        }
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState replacement, boolean moving) {
        if (!level.isClientSide && !replacement.is(this)) {
            ClocheEntity entity = level.getBlockEntity(pos) instanceof ClocheEntity cloche ? cloche : null;
            if (state.getValue(UPPER)) {
                int height = entity == null ? state.getValue(CAP) ? 2 : 1 : entity.height();
                BlockPos base = pos.below(height);
                if (isPart(level.getBlockState(base), state, false)) level.removeBlock(base, false);
            } else {
                if (entity != null) Containers.dropContents(level, pos, entity.contents());
                for (int height = 1; height <= 2; height++) {
                    BlockPos part = pos.above(height);
                    if (isPart(level.getBlockState(part), state, true)
                            && level.getBlockEntity(part) instanceof ClocheEntity upper && upper.height() == height) {
                        level.removeBlock(part, false);
                    }
                }
            }
        }
        super.onRemove(state, level, pos, replacement, moving);
    }

    private boolean isPart(BlockState neighbor, BlockState state, boolean upper) {
        return neighbor.is(this) && neighbor.getValue(UPPER) == upper && neighbor.getValue(FACING) == state.getValue(FACING);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                               Player player, InteractionHand hand, BlockHitResult hit) {
        if (level.getBlockEntity(pos) instanceof ClocheEntity part && FluidUtil.getFluidHandler(stack).isPresent()) {
            ClocheEntity cloche = part.master();
            if (cloche == null) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
            if (level.isClientSide || FluidUtil.interactWithFluidHandler(player, hand, cloche.tank())) {
                return ItemInteractionResult.sidedSuccess(level.isClientSide);
            }
        }
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof ClocheEntity part)) return InteractionResult.PASS;
        ClocheEntity cloche = part.master();
        if (cloche == null) return InteractionResult.PASS;
        if (!level.isClientSide) player.openMenu(cloche);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ClocheEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide || state.getValue(CAP)) return null;
        return createTickerHelper(type, ClocheContent.ENTITY.get(), ClocheEntity::tick);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        if (!state.getValue(UPPER)) return BASE_SHAPE;
        return state.getValue(CAP) ? CAP_SHAPE : CHAMBER_SHAPE;
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.block();
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return rotate(state, mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flags) {
        tooltip.add(Component.translatable("tooltip.fractalblock.cloche.inputs").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.fractalblock.cloche.ports").withStyle(ChatFormatting.DARK_GRAY));
    }
}
