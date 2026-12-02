package cn.fractalblock.chaos.client;

import cn.fractalblock.chaos.ChaosCoreBlock;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.phys.AABB;

final class ChaosCoreRenderer implements BlockEntityRenderer<ChaosCoreBlock.Anchor> {
    ChaosCoreRenderer(BlockEntityRendererProvider.Context context) { }

    @Override
    public void render(ChaosCoreBlock.Anchor core, float partial, PoseStack pose, MultiBufferSource buffers,
                       int light, int overlay) {
        ChaosMesh mesh = ChaosClient.coreMesh;
        pose.pushPose();
        pose.translate(.5, .5, .5);
        pose.mulPose(Axis.YP.rotation(ChaosRenderTypes.time() / 180));
        pose.scale(.75f, .75f, .75f);
        mesh.render(pose.last(), buffers.getBuffer(ChaosRenderTypes.CRYSTAL_INNER), light, overlay, -1);
        mesh.render(pose.last(), buffers.getBuffer(ChaosRenderTypes.CRYSTAL_SHELL), light, overlay, 0xF0FFFFFF);
        if (core.sealed()) {
            mesh.render(pose.last(), buffers.getBuffer(ChaosRenderTypes.CRYSTAL_SHIELD), light, overlay, -1);
        }
        pose.popPose();
    }

    @Override
    public AABB getRenderBoundingBox(ChaosCoreBlock.Anchor core) {
        return new AABB(core.getBlockPos()).inflate(.25, 3, .25);
    }

    @Override
    public int getViewDistance() {
        return 256;
    }
}
