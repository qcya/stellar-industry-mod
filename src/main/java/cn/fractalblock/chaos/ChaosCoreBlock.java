package cn.fractalblock.chaos;

import com.mojang.serialization.MapCodec;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

public final class ChaosCoreBlock extends BaseEntityBlock {
    private static final MapCodec<ChaosCoreBlock> CODEC = simpleCodec(ChaosCoreBlock::new);
    static final BooleanProperty DANGEROUS = BooleanProperty.create("dangerous");
    static final BooleanProperty NATURAL = BooleanProperty.create("natural");
    static final BooleanProperty SEALED = BooleanProperty.create("sealed");
    static final BooleanProperty ORIGINAL_TERRAIN = BooleanProperty.create("original_terrain");
    private static final VoxelShape SHAPE = Shapes.or(box(3, 4, 3, 13, 16, 13), box(5, 0, 5, 11, 20, 11));

    ChaosCoreBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(DANGEROUS, false).setValue(NATURAL, false).setValue(SEALED, false)
            .setValue(ORIGINAL_TERRAIN, false));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.ENTITYBLOCK_ANIMATED;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new Anchor(pos, state);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide || !state.getValue(NATURAL)) return null;
        return createTickerHelper(type, ChaosContent.CORE_ANCHOR.get(), Anchor::playAmbient);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(DANGEROUS, NATURAL, SEALED, ORIGINAL_TERRAIN);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
        return isDangerous(state) ? ChaosContent.DANGEROUS_CORE_ITEM.toStack() : super.getCloneItemStack(level, pos, state);
    }

    @Override
    protected float getDestroyProgress(BlockState state, Player player, BlockGetter level, BlockPos pos) {
        if (state.getValue(SEALED) && !player.isCreative() && isNatural(state, pos)
                && player.level().dimension().equals(Level.END)) return 0;
        return super.getDestroyProgress(state, player, level, pos);
    }

    @Override
    protected void attack(BlockState state, Level level, BlockPos pos, Player player) {
        if (!level.isClientSide && !player.isCreative() && state.getValue(SEALED) && isNatural(state, pos)) locked(player);
    }

    @Override
    public boolean onDestroyedByPlayer(BlockState state, Level level, BlockPos pos, Player player, boolean harvest, FluidState fluid) {
        if (!(level instanceof ServerLevel server) || !level.dimension().equals(Level.END) || !isNatural(state, pos)) {
            return super.onDestroyedByPlayer(state, level, pos, player, harvest, fluid);
        }
        boolean creative = player.isCreative();
        boolean claimable = ChaosIslands.claimable(server, pos, state);
        if (!creative && !claimable) {
            locked(player);
            return false;
        }
        if (!super.onDestroyedByPlayer(state, level, pos, player, harvest, fluid)) return false;
        if (claimable && !isNatural(level.getBlockState(pos), pos)) {
            give(player, new ItemStack(ChaosContent.SHARD.get()));
        }
        return true;
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState replacement, boolean moving) {
        super.onRemove(state, level, pos, replacement, moving);
        if (level instanceof ServerLevel server && isDangerous(state)
                && (!isDangerous(replacement) || (isNatural(state, pos) && !isNatural(replacement, pos)))) {
            ChaosIslands.coreRemoved(server, pos, state);
        }
    }

    static boolean isDangerous(BlockState state) {
        return state.is(ChaosContent.CORE.get()) && (state.getValue(DANGEROUS) || state.getValue(NATURAL));
    }

    static boolean isNatural(BlockState state, BlockPos pos) {
        return state.is(ChaosContent.CORE.get()) && state.getValue(NATURAL) && ChaosIslandLayout.isIslandCenter(pos);
    }

    static void protectBreak(BlockEvent.BreakEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !level.dimension().equals(Level.END)
                || !isNatural(event.getState(), event.getPos()) || event.getPlayer().isCreative()) return;
        if (!ChaosIslands.claimable(level, event.getPos(), event.getState())) {
            event.setCanceled(true);
            locked(event.getPlayer());
        }
    }

    static void protectHandPickup(PlayerInteractEvent.RightClickBlock event) {
        Player player = event.getEntity();
        if (player.isCreative() || !player.getMainHandItem().isEmpty() || !player.getOffhandItem().isEmpty()) return;
        if (!event.getLevel().getBlockState(event.getPos()).is(ChaosContent.CORE.get())) return;
        event.setCancellationResult(InteractionResult.PASS);
        event.setCanceled(true);
    }

    static void locked(Player player) {
        player.displayClientMessage(Component.translatable("block.fractalblock.chaos_crystal.locked"), true);
    }

    static void give(Player player, ItemStack stack) {
        if (player.getInventory().add(stack)) return;
        var item = new ItemEntity(player.level(), player.getX(), player.getEyeY(), player.getZ(), stack);
        item.setNoGravity(true);
        item.setInvulnerable(true);
        item.setTarget(player.getUUID());
        player.level().addFreshEntity(item);
    }

    static final class CrystalItem extends BlockItem {
        private final boolean dangerous;

        CrystalItem(Block block, Item.Properties properties, boolean dangerous) {
            super(block, properties);
            this.dangerous = dangerous;
        }

        @Override
        protected BlockState getPlacementState(BlockPlaceContext context) {
            BlockState state = super.getPlacementState(context);
            return state == null ? null : state.setValue(DANGEROUS, dangerous);
        }

        @Override
        public String getDescriptionId() {
            return dangerous ? "item.fractalblock.chaos_crystal_dangerous" : "item.fractalblock.chaos_crystal";
        }

        @Override
        public void registerBlocks(Map<Block, Item> blockItems, Item item) {
            if (!dangerous) super.registerBlocks(blockItems, item);
        }
    }

    public static final class Anchor extends BlockEntity {
        private int soundDelay;

        Anchor(BlockPos pos, BlockState state) {
            super(ChaosContent.CORE_ANCHOR.get(), pos, state);
        }

        public boolean sealed() {
            return getBlockState().getValue(SEALED);
        }

        private static void playAmbient(Level level, BlockPos pos, BlockState state, Anchor anchor) {
            if (anchor.soundDelay-- > 0) return;
            anchor.soundDelay = 3600 + level.random.nextInt(1200);
            level.playSound(null, pos, ChaosContent.CHAMBER_AMBIENT.get(), SoundSource.AMBIENT,
                1.5f, .8f + level.random.nextFloat() * .4f);
        }
    }
}
