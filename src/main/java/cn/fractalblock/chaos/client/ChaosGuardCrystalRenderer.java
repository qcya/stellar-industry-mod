package cn.fractalblock.chaos.client;

import cn.fractalblock.chaos.ChaosGuardCrystal;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Quaternionf;

final class ChaosGuardCrystalRenderer extends EntityRenderer<ChaosGuardCrystal> {
    private static final ResourceLocation TEXTURE = ChaosRenderTypes.asset("textures/entity/guardian_crystal.png");
    private static final RenderType BODY = RenderType.entityCutoutNoCull(TEXTURE);
    private static final RenderType GLOW = RenderType.eyes(TEXTURE);
    private static final float DIAGONAL = (float) Math.sqrt(.5);
    private final ModelPart glass;
    private final ModelPart core;
    private final ModelPart base;

    ChaosGuardCrystalRenderer(EntityRendererProvider.Context context) {
        super(context);
        var root = context.bakeLayer(ModelLayers.END_CRYSTAL);
        glass = root.getChild("glass");
        core = root.getChild("cube");
        base = root.getChild("base");
        shadowRadius = .5f;
    }

    @Override
    public void render(ChaosGuardCrystal crystal, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        float clock = crystal.tickCount + partial + (crystal.getId() & 255);
        renderParts(pose, buffers.getBuffer(BODY), light, clock, true, -1);
        if (crystal.isAlive()) {
            // Keep the original red facets emissive through the standard eyes pass, including under Iris.
            int red = 118 + (int) (36 * Mth.sin(clock * .16f));
            renderParts(pose, buffers.getBuffer(GLOW), light, clock, false, 0xFF003030 | (red << 16));
            renderParts(pose, buffers.getBuffer(ChaosRenderTypes.GUARDIAN_SHIELD), light, clock, true, -1);
        }
        super.render(crystal, yaw, partial, pose, buffers, light);
    }

    // The layer, transforms and bobbing follow Draconic Evolution's GuardianCrystalRenderer.
    private void renderParts(PoseStack pose, VertexConsumer buffer, int light, float clock, boolean showBase, int color) {
        float bob = Mth.sin(clock * .2f) * .5f + .5f;
        bob = (bob * bob + bob) * .4f - 1.4f;
        var tilt = new Quaternionf().setAngleAxis((float) (Math.PI / 3), DIAGONAL, 0, DIAGONAL);
        var rotation = Axis.YP.rotationDegrees(clock * 3);
        int overlay = OverlayTexture.NO_OVERLAY;
        pose.pushPose();
        pose.scale(2, 2, 2);
        pose.translate(0, -.5, 0);
        if (showBase) base.render(pose, buffer, light, overlay, color);
        pose.mulPose(rotation);
        pose.translate(0, 1.5f + bob / 2, 0);
        pose.mulPose(tilt);
        glass.render(pose, buffer, LightTexture.FULL_BRIGHT, overlay, color);
        pose.scale(.875f, .875f, .875f);
        pose.mulPose(tilt);
        pose.mulPose(rotation);
        glass.render(pose, buffer, LightTexture.FULL_BRIGHT, overlay, color);
        pose.scale(.875f, .875f, .875f);
        pose.mulPose(tilt);
        pose.mulPose(rotation);
        core.render(pose, buffer, LightTexture.FULL_BRIGHT, overlay, color);
        pose.popPose();
    }

    @Override
    public ResourceLocation getTextureLocation(ChaosGuardCrystal entity) {
        return TEXTURE;
    }
}
