package cn.fractalblock.chaos.client;

import cn.fractalblock.chaos.ChaosContent;
import cn.fractalblock.chaos.ChaosImplosionEffects;
import cn.fractalblock.chaos.ChaosImplosionEffects.Pulse;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11C;
import org.lwjgl.opengl.GL14C;
import org.lwjgl.opengl.GL30C;

/** Native rendering of the wave stages preserved in Draconic Evolution's ParticleChaosImplosion. */
@EventBusSubscriber(modid = ChaosContent.MOD_ID, bus = EventBusSubscriber.Bus.GAME, value = Dist.CLIENT)
public final class ChaosImplosionRenderer extends RenderType {
    private static final int WAVE_TICKS = 50;
    private static final int CONTRACTION_TICK = 100;
    private static final float WAVE_HEIGHT = .5f;
    private static final int EMITTER_INTERVAL = 5;
    private static final int EMITTER_LAST_START = 25;
    private static final int EMITTER_LIFE = 20;
    private static final int TRACER_START = 100;
    private static final int TRACER_END = 600;
    private static final int TRACER_LIFETIME = 200;
    private static final float TRACER_UV_SIZE = 1f / 8;
    private static final float TRACER_SPEED = .5f;
    private static final ResourceLocation SPHERE = ChaosRenderTypes.asset("models/block/reactor/reactor_core_model.obj");
    private static final ResourceLocation TRACER_ATLAS = ChaosRenderTypes.asset("textures/particle/todo/particles.png");
    private static final RenderType SPHERE_TYPE = create("stellar_chaos_implosion_sphere", DefaultVertexFormat.POSITION_COLOR,
        VertexFormat.Mode.TRIANGLES, 2048, false, false, CompositeState.builder()
            .setShaderState(new ShaderStateShard(GameRenderer::getPositionColorShader))
            .setTransparencyState(TRANSLUCENT_TRANSPARENCY).setCullState(NO_CULL)
            .setDepthTestState(LEQUAL_DEPTH_TEST).setWriteMaskState(COLOR_WRITE).createCompositeState(false));
    private static final RenderType TRACER_TYPE = create("stellar_chaos_implosion_tracer", DefaultVertexFormat.NEW_ENTITY,
        VertexFormat.Mode.QUADS, 4096, false, false, CompositeState.builder()
            .setShaderState(new ShaderStateShard(GameRenderer::getRendertypeEntityTranslucentEmissiveShader))
            .setTextureState(new TextureStateShard(TRACER_ATLAS, false, false))
            .setTransparencyState(TRANSLUCENT_TRANSPARENCY).setCullState(NO_CULL)
            .setDepthTestState(LEQUAL_DEPTH_TEST).setWriteMaskState(COLOR_WRITE).setOverlayState(OVERLAY)
            .createCompositeState(false));
    private static final Map<Key, Sample> EFFECTS = new HashMap<>();
    private static VertexBuffer sphere;
    private static VertexBuffer tracers;

    private ChaosImplosionRenderer() {
        super("stellar_chaos_implosion", DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.TRIANGLES,
            2048, false, false, () -> { }, () -> { });
    }

    static void connect(RegisterClientReloadListenersEvent event) {
        ChaosImplosionEffects.onClientPulse(ChaosImplosionRenderer::update);
        event.registerReloadListener((ResourceManagerReloadListener) ChaosImplosionRenderer::loadMesh);
    }

    private static void loadMesh(ResourceManager manager) {
        var model = ChaosMesh.load(manager, SPHERE);
        if (sphere != null) sphere.close();
        if (tracers != null) tracers.close();
        sphere = new VertexBuffer(VertexBuffer.Usage.STATIC);
        var builder = Tesselator.getInstance().begin(SPHERE_TYPE.mode(), SPHERE_TYPE.format());
        model.render(new PoseStack().last(), builder, 0, 0, -1);
        sphere.bind();
        sphere.upload(builder.buildOrThrow());
        VertexBuffer.unbind();
        tracers = new VertexBuffer(VertexBuffer.Usage.DYNAMIC);
    }

    private static void update(Pulse pulse) {
        var level = Minecraft.getInstance().level;
        if (level == null || !level.dimension().location().equals(pulse.dimension())) return;
        EFFECTS.put(new Key(pulse.dimension(), pulse.center(), pulse.detonatesAt()), new Sample(level.getGameTime(), pulse.remaining()));
    }

    @SubscribeEvent
    public static void disconnect(ClientPlayerNetworkEvent.LoggingOut event) {
        EFFECTS.clear();
    }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        // AFTER_LEVEL runs after Iris composites the world and still supplies the world camera and projection.
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_LEVEL || EFFECTS.isEmpty() || sphere == null) return;
        var minecraft = Minecraft.getInstance();
        var level = minecraft.level;
        if (level == null) return;
        long now = level.getGameTime();
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        ResourceLocation dimension = level.dimension().location();
        Vec3 camera = event.getCamera().getPosition();
        EFFECTS.entrySet().removeIf(entry -> entry.getValue().expired(now));
        for (var entry : EFFECTS.entrySet()) {
            Key key = entry.getKey();
            if (!key.dimension.equals(dimension)) continue;
            float age = entry.getValue().age(now, partial);
            if (age < -ChaosImplosionEffects.PRELUDE_TICKS || age >= ChaosImplosionEffects.VISUAL_TICKS) continue;
            Vec3 position = Vec3.atCenterOf(key.center).subtract(camera);
            Matrix4f view = new Matrix4f(event.getModelViewMatrix()).translate((float) position.x,
                (float) position.y, (float) position.z);
            float legacyAge = age + ChaosImplosionEffects.PRELUDE_TICKS;
            boolean waves = age >= 0 || (legacyAge < CONTRACTION_TICK + EMITTER_LAST_START + EMITTER_LIFE + WAVE_TICKS
                && position.lengthSqr() < 512 * 512);
            boolean sparks = legacyAge >= TRACER_START && legacyAge < TRACER_END + TRACER_LIFETIME
                && position.lengthSqr() < 512 * 512;
            if (waves || sparks) {
                var state = new RenderState();
                try {
                    minecraft.getMainRenderTarget().bindWrite(true);
                    if (waves) renderSpheres(view, event.getProjectionMatrix(), age);
                    if (sparks) renderTracers(key, event, position, legacyAge);
                } finally {
                    state.restore();
                }
            }
        }
    }

    private static void renderSpheres(Matrix4f view, Matrix4f projection, float age) {
        float legacyAge = age + ChaosImplosionEffects.PRELUDE_TICKS;
        float[] color = RenderSystem.getShaderColor().clone();
        // The original raw GL particles leave scene depth testing on and only disable depth writes.
        SPHERE_TYPE.setupRenderState();
        sphere.bind();
        try {
            ShaderInstance shader = RenderSystem.getShader();
            view.rotateY(legacyAge / 40);
            if (age >= 0) {
                drawBlast(view, projection, shader, age);
            } else {
                drawWaves(view, projection, shader, legacyAge, false);
                drawWaves(view, projection, shader, legacyAge - CONTRACTION_TICK, true);
            }
        } finally {
            VertexBuffer.unbind();
            SPHERE_TYPE.clearRenderState();
            RenderSystem.setShaderColor(color[0], color[1], color[2], color[3]);
        }
    }

    private static void drawBlast(Matrix4f view, Matrix4f projection, ShaderInstance shader, float age) {
        // The original particle mixes forty copies of the flattened sphere and starts fading after tick 600.
        float alpha = age <= 600 ? .4f : .4f * Math.max(0, 1f - (age - 400) / 400);
        if (alpha <= 0) return;
        for (int layer = 40; layer > 0; layer--) {
            drawSphere(view, projection, shader, age * 4 / layer, alpha);
        }
    }

    private static void drawWaves(Matrix4f view, Matrix4f projection, ShaderInstance shader, float tick,
                                  boolean contract) {
        for (int born = EMITTER_INTERVAL; born <= EMITTER_LAST_START + EMITTER_LIFE; born += EMITTER_INTERVAL) {
            float age = tick - born;
            if (age < 0 || age > WAVE_TICKS) continue;
            // Origins begin at 0, 5, ..., 25. Each emits at ages 5, 10, 15 and 20.
            int firstEmitter = Math.max(0, born - EMITTER_LIFE);
            int lastEmitter = Math.min(EMITTER_LAST_START, born - EMITTER_INTERVAL);
            int copies = (lastEmitter - firstEmitter) / EMITTER_INTERVAL + 1;
            float size = contract ? WAVE_TICKS - age : age;
            float singleAlpha = (contract ? age : WAVE_TICKS - age) / (2 * WAVE_TICKS);
            // Equal birth ticks produce coincident white draws; compose their opacity once.
            float alpha = 1 - (float) Math.pow(1 - singleAlpha, copies);
            drawSphere(view, projection, shader, size * 8, alpha);
        }
    }

    private static void drawSphere(Matrix4f view, Matrix4f projection, ShaderInstance shader, float size, float alpha) {
        if (size <= 0 || alpha <= 0) return;
        RenderSystem.setShaderColor(1, 1, 1, alpha);
        sphere.drawWithShader(new Matrix4f(view).scale(size, size * WAVE_HEIGHT, size), projection, shader);
    }

    private static void renderTracers(Key key, RenderLevelStageEvent event, Vec3 position, float legacyAge) {
        var right = new Vec3(.15, 0, 0).yRot(-event.getCamera().getYRot() * Mth.DEG_TO_RAD);
        var up = new Vec3(0, .15, 0).xRot(event.getCamera().getXRot() * Mth.DEG_TO_RAD)
            .yRot(-event.getCamera().getYRot() * Mth.DEG_TO_RAD);
        var builder = Tesselator.getInstance().begin(TRACER_TYPE.mode(), TRACER_TYPE.format());
        var random = RandomSource.create();
        int latest = Math.min(TRACER_END - 1, (int) legacyAge);
        for (int birth = Math.max(TRACER_START, (int) legacyAge - TRACER_LIFETIME + 1); birth <= latest; birth++) {
            random.setSeed(key.center.asLong() ^ key.detonatesAt ^ (birth * 97_681L));
            for (int i = 0; i < 10; i++) {
                var offset = new Vec3(36 * random.nextDouble() - 18, 16 * random.nextDouble() - 8,
                    36 * random.nextDouble() - 18);
                double distance = offset.length();
                double remaining = tracerPosition(distance, legacyAge - birth);
                if (Double.isNaN(remaining)) continue;
                var p = position.add(offset.scale(remaining / distance));
                tracerVertex(builder, p.subtract(right).subtract(up), TRACER_UV_SIZE, TRACER_UV_SIZE);
                tracerVertex(builder, p.subtract(right).add(up), TRACER_UV_SIZE, 0);
                tracerVertex(builder, p.add(right).add(up), 0, 0);
                tracerVertex(builder, p.add(right).subtract(up), 0, TRACER_UV_SIZE);
            }
        }
        var mesh = builder.build();
        if (mesh == null) return;
        TRACER_TYPE.setupRenderState();
        tracers.bind();
        try {
            tracers.upload(mesh);
            tracers.drawWithShader(event.getModelViewMatrix(), event.getProjectionMatrix(), RenderSystem.getShader());
        } finally {
            VertexBuffer.unbind();
            TRACER_TYPE.clearRenderState();
        }
    }

    private static void tracerVertex(VertexConsumer builder, Vec3 pos, float u, float v) {
        builder.addVertex((float) pos.x, (float) pos.y, (float) pos.z).setColor(-1).setUv(u, v)
            .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 1, 0);
    }

    private static double tracerPosition(double distance, float age) {
        if (distance < .1) return Double.NaN;
        int steps = (int) (distance / TRACER_SPEED);
        double near = distance - steps * TRACER_SPEED;
        if (age <= steps) return distance - age * TRACER_SPEED;
        if ((near < .1 && age >= steps + 1) || (TRACER_SPEED - near < .1 && age >= steps + 2)) {
            return Double.NaN;
        }
        // The un-clamped legacy step can pass the center, then reverse on its next tick.
        double cycle = (age - steps) % 2;
        return near - Math.min(cycle, 2 - cycle) * TRACER_SPEED;
    }

    @SubscribeEvent
    public static void shake(ViewportEvent.ComputeCameraAngles event) {
        var level = Minecraft.getInstance().level;
        if (level == null || EFFECTS.isEmpty()) return;
        float strongest = 0;
        long seed = 0;
        double partial = event.getPartialTick();
        for (var entry : EFFECTS.entrySet()) {
            Key key = entry.getKey();
            if (!key.dimension.equals(level.dimension().location())
                    || Vec3.atCenterOf(key.center).distanceToSqr(event.getCamera().getPosition()) > 200 * 200) continue;
            float age = entry.getValue().age(level.getGameTime(), (float) partial) + ChaosImplosionEffects.PRELUDE_TICKS;
            if (age <= 130 || age >= TRACER_END) continue;
            float intensity = Math.min(1, (age - 130) / 100);
            if (intensity > strongest) {
                strongest = intensity;
                seed = key.center.asLong() ^ key.detonatesAt;
            }
        }
        if (strongest == 0) return;
        long clock = level.getGameTime();
        var random = RandomSource.create(seed ^ (clock / 2));
        event.setYaw(event.getYaw() + (random.nextFloat() * 4 - 2) * strongest);
        event.setPitch(event.getPitch() + (random.nextFloat() * 4 - 2) * strongest);
    }

    private record Key(ResourceLocation dimension, BlockPos center, long detonatesAt) { }

    private static final class RenderState {
        private final ShaderInstance shader = RenderSystem.getShader();
        private final boolean depth = GL11C.glIsEnabled(GL11C.GL_DEPTH_TEST);
        private final int depthFunc = GL11C.glGetInteger(GL11C.GL_DEPTH_FUNC);
        private final boolean writeDepth = GL11C.glGetBoolean(GL11C.GL_DEPTH_WRITEMASK);
        private final boolean cull = GL11C.glIsEnabled(GL11C.GL_CULL_FACE);
        private final boolean blend = GL11C.glIsEnabled(GL11C.GL_BLEND);
        private final int src = GL11C.glGetInteger(GL14C.GL_BLEND_SRC_RGB);
        private final int dst = GL11C.glGetInteger(GL14C.GL_BLEND_DST_RGB);
        private final int srcAlpha = GL11C.glGetInteger(GL14C.GL_BLEND_SRC_ALPHA);
        private final int dstAlpha = GL11C.glGetInteger(GL14C.GL_BLEND_DST_ALPHA);
        private final int drawFramebuffer = GL11C.glGetInteger(GL30C.GL_DRAW_FRAMEBUFFER_BINDING);
        private final int readFramebuffer = GL11C.glGetInteger(GL30C.GL_READ_FRAMEBUFFER_BINDING);
        private final int[] viewport = new int[4];

        private RenderState() {
            GL11C.glGetIntegerv(GL11C.GL_VIEWPORT, viewport);
        }

        void restore() {
            RenderSystem.setShader(() -> shader);
            RenderSystem.depthMask(writeDepth);
            RenderSystem.depthFunc(depthFunc);
            if (depth) RenderSystem.enableDepthTest();
            else RenderSystem.disableDepthTest();
            if (cull) RenderSystem.enableCull();
            else RenderSystem.disableCull();
            RenderSystem.blendFuncSeparate(src, dst, srcAlpha, dstAlpha);
            if (blend) RenderSystem.enableBlend();
            else RenderSystem.disableBlend();
            GlStateManager._glBindFramebuffer(GL30C.GL_DRAW_FRAMEBUFFER, drawFramebuffer);
            GlStateManager._glBindFramebuffer(GL30C.GL_READ_FRAMEBUFFER, readFramebuffer);
            RenderSystem.viewport(viewport[0], viewport[1], viewport[2], viewport[3]);
        }
    }

    private record Sample(long receivedAt, int remaining) {
        float age(long now, float partial) {
            float age = now - receivedAt + partial - remaining;
            return remaining > 0 ? Math.min(-.001f, age) : age;
        }

        boolean expired(long now) {
            return now - receivedAt - remaining > ChaosImplosionEffects.VISUAL_TICKS;
        }
    }
}
