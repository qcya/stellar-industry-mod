package cn.fractalblock.chaos.client;

import cn.fractalblock.chaos.ChaosContent;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

final class ChaosItemRenderer extends BlockEntityWithoutLevelRenderer {
    ChaosItemRenderer(Minecraft minecraft) {
        super(minecraft.getBlockEntityRenderDispatcher(), minecraft.getEntityModels());
    }

    @Override
    public void renderByItem(ItemStack stack, ItemDisplayContext context, PoseStack pose, MultiBufferSource buffers,
                             int light, int overlay) {
        boolean core = stack.is(ChaosContent.CORE.asItem()) || stack.is(ChaosContent.DANGEROUS_CORE_ITEM.get());
        ChaosMesh mesh = core ? ChaosClient.coreMesh : ChaosClient.shardMesh;
        float scale = 1;
        if (core) scale = .14f;
        else if (stack.is(ChaosContent.LARGE_FRAGMENT.get())) scale = .75f;
        else if (stack.is(ChaosContent.MEDIUM_FRAGMENT.get())) scale = .5f;
        else if (stack.is(ChaosContent.SMALL_FRAGMENT.get())) scale = .25f;

        pose.pushPose();
        pose.translate(.5, .5, .5);
        pose.scale(scale, scale, scale);
        if (!core) pose.translate(-.5, -.5, -.5);
        mesh.render(pose.last(), buffers.getBuffer(ChaosRenderTypes.SHARD_INNER), light, overlay, -1);

        if (!core) pose.translate(.5, .5, .5);
        pose.scale(1.005f, 1.005f, 1.005f);
        if (!core) pose.translate(-.5, -.5, -.5);
        mesh.render(pose.last(), buffers.getBuffer(ChaosRenderTypes.CRYSTAL_SHELL), light, overlay, 0xF0FFFFFF);
        pose.popPose();
    }
}
