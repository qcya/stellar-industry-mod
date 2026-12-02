package cn.fractalblock.chaos;

import mekanism.common.attachments.BlockData;
import mekanism.common.item.block.ItemBlockCardboardBox;
import mekanism.common.registries.MekanismBlocks;
import mekanism.common.registries.MekanismDataComponents;
import mekanism.common.tile.TileEntityCardboardBox;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

final class ChaosCardboard {
    private static final String CLAIMED = "stellar_chaos_claimed";
    private static final String ORIGIN = "stellar_implosion_box_origin";
    private static final String DIMENSION = "stellar_implosion_box_dimension";
    static void register() {
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, ChaosCardboard::onInteract);
    }

    private static void onInteract(PlayerInteractEvent.RightClickBlock event) {
        BlockPos pos = event.getPos();
        var level = event.getLevel();
        Player player = event.getEntity();
        if (player.isSpectator()) return;
        BlockState state = level.getBlockState(pos);
        ItemStack stack = event.getItemStack();
        if (!player.isShiftKeyDown() && stack.is(MekanismBlocks.CARDBOARD_BOX.asItem())
                && !stack.has(MekanismDataComponents.BLOCK_DATA) && ChaosCoreBlock.isDangerous(state)) {
            event.setCanceled(true);
            if (level.isClientSide) {
                event.setCancellationResult(InteractionResult.SUCCESS);
                return;
            }
            event.setCancellationResult(level instanceof ServerLevel server ? pack(server, pos, state, stack, event)
                : InteractionResult.FAIL);
        } else if (player.isShiftKeyDown() && level.getBlockEntity(pos) instanceof TileEntityCardboardBox box) {
            var data = box.components().get(MekanismDataComponents.BLOCK_DATA.get());
            if (data == null || !data.blockState().is(ChaosContent.CORE.get())) return;
            boolean oldClaim = data.blockEntityTag() != null && data.blockEntityTag().getBoolean(CLAIMED);
            if (!oldClaim && !ChaosCoreBlock.isDangerous(data.blockState())) return;
            event.setCanceled(true);
            if (level.isClientSide) {
                event.setCancellationResult(InteractionResult.SUCCESS);
            } else if (canBreak(event, state) && level.setBlockAndUpdate(pos, ChaosContent.CORE.get().defaultBlockState())) {
                ChaosCoreBlock.give(player, new ItemStack(MekanismBlocks.CARDBOARD_BOX.asItem()));
                if (oldClaim) ChaosCoreBlock.give(player, new ItemStack(ChaosContent.SHARD.get()));
                event.setCancellationResult(InteractionResult.CONSUME);
            } else {
                event.setCancellationResult(InteractionResult.FAIL);
            }
        }
    }

    private static InteractionResult pack(ServerLevel level, BlockPos pos, BlockState state, ItemStack stack,
                                          PlayerInteractEvent.RightClickBlock event) {
        var player = event.getEntity();
        if (level.dimension().equals(Level.END) && ChaosCoreBlock.isNatural(state, pos)
                && !player.isCreative() && !ChaosIslands.claimable(level, pos, state)) {
            ChaosCoreBlock.locked(player);
            return InteractionResult.FAIL;
        }
        var boxItem = (ItemBlockCardboardBox) stack.getItem();
        var result = boxItem.onItemUseFirst(stack, new UseOnContext(player, event.getHand(), event.getHitVec()));
        if (!result.consumesAction() || !(level.getBlockEntity(pos) instanceof TileEntityCardboardBox box)) return result;

        var origin = new CompoundTag();
        origin.putLong(ORIGIN, pos.asLong());
        origin.putString(DIMENSION, level.dimension().location().toString());
        var safe = new BlockData(ChaosContent.CORE.get().defaultBlockState(), origin);
        box.setComponents(DataComponentMap.builder().addAll(box.components()).set(MekanismDataComponents.BLOCK_DATA, safe).build());
        box.setChanged();
        BlockState boxedState = level.getBlockState(pos);
        level.sendBlockUpdated(pos, boxedState, boxedState, Block.UPDATE_CLIENTS);
        return result;
    }

    static boolean keepOriginalBox(ServerLevel level, BlockPos pos) {
        if (!(level.getBlockEntity(pos) instanceof TileEntityCardboardBox box)) return false;
        var data = box.components().get(MekanismDataComponents.BLOCK_DATA.get());
        if (data == null || !data.blockState().is(ChaosContent.CORE.get()) || ChaosCoreBlock.isDangerous(data.blockState())) {
            return false;
        }
        var origin = data.blockEntityTag();
        return origin != null && origin.contains(ORIGIN) && origin.getLong(ORIGIN) == pos.asLong()
            && origin.getString(DIMENSION).equals(level.dimension().location().toString());
    }

    private static boolean canBreak(PlayerInteractEvent.RightClickBlock event, BlockState state) {
        var player = event.getEntity();
        var pos = event.getPos();
        var face = event.getHitVec().getDirection();
        var level = event.getLevel();
        return level.mayInteract(player, pos) && player.mayUseItemAt(pos.relative(face), face, event.getItemStack())
            && !NeoForge.EVENT_BUS.post(new BlockEvent.BreakEvent(level, pos, state, player)).isCanceled();
    }

    private ChaosCardboard() {}
}
