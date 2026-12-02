package cn.fractalblock.chaos.client;

import cn.fractalblock.chaos.ChaosGuardian;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EnderDragonRenderer;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;

final class ChaosGuardianRenderer extends EntityRenderer<ChaosGuardian> {
    private static final ResourceLocation SKIN = ChaosRenderTypes.asset("textures/entity/chaos_guardian.png");
    private static final ResourceLocation EYES = ResourceLocation.withDefaultNamespace("textures/entity/enderdragon/dragon_eyes.png");
    private static final ResourceLocation DISSOLVE = ResourceLocation.withDefaultNamespace("textures/entity/enderdragon/dragon_exploding.png");
    private static final RenderType BEAM = RenderType.entitySmoothCutout(
        ChaosRenderTypes.asset("textures/entity/guardian_crystal_beam.png"));
    private final EnderDragonRenderer.DragonModel model;
    private final Map<ChaosGuardian, FlightHistory> history = new WeakHashMap<>();
    // The vanilla model takes an EnderDragon for its pose. This client-only pose object never joins the level.
    private EnderDragon poseDragon;

    ChaosGuardianRenderer(EntityRendererProvider.Context context) {
        super(context);
        model = new EnderDragonRenderer.DragonModel(context.bakeLayer(ModelLayers.ENDER_DRAGON));
        shadowRadius = .5f;
    }

    @Override
    public void render(ChaosGuardian guardian, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        if (poseDragon == null || poseDragon.level() != guardian.level()) {
            poseDragon = new EnderDragon(EntityType.ENDER_DRAGON, guardian.level());
        }
        var flight = history.computeIfAbsent(guardian, ignored -> new FlightHistory());
        flight.update(guardian, poseDragon, yaw);
        float angle = (float) poseDragon.getLatencyPos(7, partial)[0];
        float pitch = (float) (poseDragon.getLatencyPos(5, partial)[1] - poseDragon.getLatencyPos(10, partial)[1]) * 10;
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(-angle));
        pose.mulPose(Axis.XP.rotationDegrees(pitch));
        pose.translate(0, 0, 1);
        pose.scale(-1, -1, 1);
        pose.translate(0, -1.501, 0);
        model.prepareMobModel(poseDragon, 0, 0, partial);
        int overlay = OverlayTexture.pack(0, guardian.hurtTime > 0);
        if (guardian.deathTime > 0) {
            int alpha = (int) (255 * Mth.clamp((guardian.deathTime + partial) / 58, 0, 1));
            model.renderToBuffer(pose, buffers.getBuffer(RenderType.dragonExplosionAlpha(DISSOLVE)), light,
                OverlayTexture.NO_OVERLAY, (alpha << 24) | 0xFFFFFF);
            model.renderToBuffer(pose, buffers.getBuffer(RenderType.entityDecal(SKIN)), light, overlay, -1);
        } else {
            model.renderToBuffer(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(SKIN)), light, overlay, -1);
            if (guardian.beamTarget().isPresent()) {
                model.renderToBuffer(pose, buffers.getBuffer(ChaosRenderTypes.GUARDIAN_SHIELD), light, overlay, -1);
            }
        }
        model.renderToBuffer(pose, buffers.getBuffer(RenderType.eyes(EYES)), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, -1);
        pose.popPose();

        guardian.beamTarget().ifPresent(target -> {
            double x = target.getX() + .5 - Mth.lerp(partial, guardian.xo, guardian.getX());
            double y = target.getY() + 1.5 - Mth.lerp(partial, guardian.yo, guardian.getY()) - 2;
            double z = target.getZ() + .5 - Mth.lerp(partial, guardian.zo, guardian.getZ());
            renderBeam((float) x, (float) y, (float) z, guardian.tickCount + partial, pose, buffers, light);
        });
        super.render(guardian, yaw, partial, pose, buffers, light);
    }

    // The upstream eight-sided beam tapers at the dragon, and its UV scrolls along the length.
    private static void renderBeam(float x, float y, float z, float clock, PoseStack pose, MultiBufferSource buffers, int light) {
        float horizontal = Mth.sqrt(x * x + z * z);
        float length = Mth.sqrt(horizontal * horizontal + y * y);
        if (length < .01f) return;
        pose.pushPose();
        pose.translate(0, 2, 0);
        pose.mulPose(Axis.YP.rotation((float) (-Math.atan2(z, x) - Math.PI / 2)));
        pose.mulPose(Axis.XP.rotation((float) (-Math.atan2(horizontal, y) - Math.PI / 2)));
        VertexConsumer beam = buffers.getBuffer(BEAM);
        var transform = pose.last();
        float firstV = -clock * .01f;
        float lastV = firstV + length / 32;
        float previousX = 0;
        float previousY = .75f;
        for (int side = 0; side < 8; side++) {
            float firstU = side / 8f;
            float lastU = (side + 1) / 8f;
            float angle = lastU * Mth.TWO_PI;
            float nextX = Mth.sin(angle) * .75f;
            float nextY = Mth.cos(angle) * .75f;
            beamVertex(beam, transform, previousX * .2f, previousY * .2f, 0, firstU, firstV, light, 0xFF000000);
            beamVertex(beam, transform, previousX, previousY, length, firstU, lastV, light, -1);
            beamVertex(beam, transform, nextX, nextY, length, lastU, lastV, light, -1);
            beamVertex(beam, transform, nextX * .2f, nextY * .2f, 0, lastU, firstV, light, 0xFF000000);
            previousX = nextX;
            previousY = nextY;
        }
        pose.popPose();
    }

    private static void beamVertex(VertexConsumer beam, PoseStack.Pose pose, float x, float y, float z,
                                   float u, float v, int light, int color) {
        beam.addVertex(pose, x, y, z).setColor(color).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY)
            .setLight(light).setNormal(pose, 0, -1, 0);
    }

    @Override
    public ResourceLocation getTextureLocation(ChaosGuardian entity) {
        return SKIN;
    }

    private static final class FlightHistory {
        private final double[][] samples = new double[64][3];
        private int lastTick = -1;

        private void update(ChaosGuardian guardian, EnderDragon pose, float yaw) {
            int now = guardian.tickCount;
            if (lastTick != now) {
                int first = lastTick < 0 ? now - samples.length + 1 : Math.max(lastTick + 1, now - samples.length + 1);
                for (int tick = first; tick <= now; tick++) {
                    var point = samples[tick & 63];
                    point[0] = yaw;
                    point[1] = guardian.getY();
                }
                lastTick = now;
            }
            for (int i = 0; i < samples.length; i++) System.arraycopy(samples[i], 0, pose.positions[i], 0, 3);
            pose.posPointer = now & 63;
            pose.flapTime = now * .135f;
            pose.oFlapTime = (now - 1) * .135f;
        }
    }
}
