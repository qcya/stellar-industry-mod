package cn.fractalblock.cloche.client;

import cn.fractalblock.cloche.ClocheCrop;
import cn.fractalblock.cloche.ClocheEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.PitcherCropBlock;
import net.minecraft.world.level.block.StemBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;

public final class ClocheRenderer implements BlockEntityRenderer<ClocheEntity> {
    private static final double CROP_BOTTOM = 17.0 / 16 + 1.0 / 1024;
    private final BlockRenderDispatcher blocks;

    public ClocheRenderer(BlockEntityRendererProvider.Context context) {
        blocks = context.getBlockRenderDispatcher();
    }

    @Override
    public void render(ClocheEntity entity, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (entity.height() != 0 || entity.getLevel() == null) return;
        ClocheCrop crop = ClocheCrop.forSeed(entity.renderSeed());
        ItemStack substrate = entity.renderSoil();
        int gardenLight = LevelRenderer.getLightColor(entity.getLevel(), entity.getBlockPos().above());
        pose.pushPose();
        pose.translate(0.5, 0, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(-entity.facing().toYRot()));
        if (substrate.getItem() instanceof BlockItem soil) {
            BlockState surface = substrate.is(Items.DIRT)
                    ? Blocks.FARMLAND.defaultBlockState().setValue(BlockStateProperties.MOISTURE, 7) : soil.getBlock().defaultBlockState();
            float depth = 1 / 32f;
            double surfaceHeight = surface.is(Blocks.FARMLAND) ? 15.0 / 16 : 1;
            block(surface, pose, buffers, gardenLight, overlay, 0, CROP_BOTTOM - depth * surfaceHeight, 0, 14 / 16f, depth);
        }
        if (crop != null && crop.growthMultiplier(substrate) > 0) {
            renderCrop(crop, entity.renderGrowth(), CROP_BOTTOM, pose, buffers, gardenLight, overlay);
        }
        pose.popPose();
    }

    private void renderCrop(ClocheCrop crop, float progress, double bottom, PoseStack pose, MultiBufferSource buffers,
                            int light, int overlay) {
        BlockState state = crop.plant().defaultBlockState();
        switch (crop.visual()) {
            case STEM -> {
                boolean melon = crop.plant() == Blocks.MELON_STEM;
                if (progress < 0.875f) {
                    BlockState stem = state.setValue(StemBlock.AGE, Mth.floor(progress * 8));
                    block(stem, pose, buffers, light, overlay, 0, bottom, 0, 0.68f, 0.72f);
                } else {
                    BlockState attached = (melon ? Blocks.ATTACHED_MELON_STEM : Blocks.ATTACHED_PUMPKIN_STEM).defaultBlockState()
                            .setValue(HorizontalDirectionalBlock.FACING, Direction.EAST);
                    block(attached, pose, buffers, light, overlay, -0.20, bottom, 0, 0.45f, 0.60f);
                    BlockState fruit = (melon ? Blocks.MELON : Blocks.PUMPKIN).defaultBlockState();
                    float size = 0.24f + (progress - 0.875f) * 2.1f;
                    block(fruit, pose, buffers, light, overlay, 0.15, bottom, 0, size, size);
                }
            }
            case STAGE -> block(age(state, progress), pose, buffers, light, overlay, 0, bottom, 0, 0.66f, 0.84f);
            case TALL -> {
                state = age(state, progress);
                float size = 0.27f + progress * 0.17f;
                block(state, pose, buffers, light, overlay, 0, bottom, 0, size, size);
                if (state.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)
                        && (state.getBlock() != Blocks.PITCHER_CROP || state.getValue(PitcherCropBlock.AGE) >= 3)) {
                    BlockState upper = state.setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.UPPER);
                    block(upper, pose, buffers, light, overlay, 0, bottom + size, 0, size, size);
                }
            }
            case STACKING -> {
                float lower = Math.min(0.63f, 0.17f + progress);
                block(state, pose, buffers, light, overlay, 0, bottom, 0, 0.51f, lower);
                if (progress > 0.46f) {
                    block(state, pose, buffers, light, overlay, 0, bottom + lower, 0, 0.51f, progress - 0.46f);
                }
            }
            case STATIC -> {
                float size = 0.28f + progress * 0.40f;
                block(state, pose, buffers, light, overlay, 0, bottom, 0, size, size);
            }
        }
    }

    private static BlockState age(BlockState state, float progress) {
        if (state.getBlock() instanceof CropBlock crop) {
            return crop.getStateForAge(Math.min(crop.getMaxAge(), Mth.floor(progress * (crop.getMaxAge() + 1))));
        }
        if (state.hasProperty(BlockStateProperties.BERRIES)) {
            return state.setValue(BlockStateProperties.BERRIES, progress > 0.55f);
        }
        if (state.getBlock().getStateDefinition().getProperty("age") instanceof IntegerProperty age) {
            int max = age.getPossibleValues().size() - 1;
            return state.setValue(age, Math.min(max, Mth.floor(progress * (max + 1))));
        }
        return state;
    }

    private void block(BlockState state, PoseStack pose, MultiBufferSource buffers, int light, int overlay,
                       double x, double y, double z, float width, float height) {
        pose.pushPose();
        pose.translate(x - width / 2, y, z - width / 2);
        pose.scale(width, height, width);
        // The vanilla dispatcher applies each stem stage's BlockColors tint to its tinted quads.
        blocks.renderSingleBlock(state, pose, buffers, light, overlay);
        pose.popPose();
    }

    @Override
    public AABB getRenderBoundingBox(ClocheEntity entity) {
        return new AABB(entity.getBlockPos()).expandTowards(0, 2, 0);
    }
}
