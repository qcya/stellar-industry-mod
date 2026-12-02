package cn.stellarindustry.sink.client;

import cn.stellarindustry.sink.SinkEntity;
import cn.stellarindustry.sink.client.SinkClient;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BiomeColors;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockAndTintGetter;

public final class SinkRenderer
implements BlockEntityRenderer<SinkEntity> {
    public SinkRenderer(BlockEntityRendererProvider.Context context) {
    }

    public void render(SinkEntity sinkEntity, float f, PoseStack poseStack, MultiBufferSource multiBufferSource, int n, int n2) {
        if (sinkEntity.getLevel() == null || sinkEntity.water.getFluidInTank(0).isEmpty()) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        int n3 = BiomeColors.getAverageWaterColor((BlockAndTintGetter)sinkEntity.getLevel(), (BlockPos)sinkEntity.getBlockPos());
        minecraft.getBlockRenderer().getModelRenderer().renderModel(poseStack.last(), multiBufferSource.getBuffer(Sheets.translucentCullBlockSheet()), sinkEntity.getBlockState(), minecraft.getModelManager().getModel(SinkClient.WATER_MODEL), (float)(n3 >> 16 & 0xFF) / 255.0f, (float)(n3 >> 8 & 0xFF) / 255.0f, (float)(n3 & 0xFF) / 255.0f, n, n2);
    }
}

