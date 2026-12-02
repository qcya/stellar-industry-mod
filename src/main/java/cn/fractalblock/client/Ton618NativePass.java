package cn.fractalblock.client;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexSorting;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.function.Consumer;
import net.irisshaders.iris.api.v0.IrisApi;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.neoforged.fml.ModList;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11C;
import org.lwjgl.opengl.GL14C;
import org.lwjgl.opengl.GL30C;
import org.lwjgl.system.MemoryStack;

public final class Ton618NativePass {
    private static final Deque<WorldPass> PASSES = new ArrayDeque<>();

    private Ton618NativePass() {}

    public static void renderWorld(Runnable render) {
        if (!ModList.get().isLoaded("ton618") || !ModList.get().isLoaded("iris")
                || !IrisApi.getInstance().isShaderPackInUse()) {
            render.run();
            return;
        }
        // Portal views recursively render to another target. Each view owns its own queue and depth attachment.
        WorldPass pass = new WorldPass(Minecraft.getInstance().getMainRenderTarget(), new ArrayList<>());
        PASSES.push(pass);
        try {
            render.run();
            pass.draw();
        } finally {
            PASSES.pop();
        }
    }

    public static boolean isCapturing() {
        return !PASSES.isEmpty();
    }

    public static boolean isShadowPass() {
        return IrisApi.getInstance().isRenderingShadowPass();
    }

    public static void enqueue(RenderType type, Consumer<VertexConsumer> geometry) {
        PASSES.element().draws().add(new Draw(type, geometry, new Matrix4f(RenderSystem.getModelViewMatrix()),
                new Matrix4f(RenderSystem.getProjectionMatrix()), RenderSystem.getVertexSorting(),
                RenderSystem.getShaderColor().clone()));
    }

    private record Draw(RenderType type, Consumer<VertexConsumer> geometry, Matrix4f modelView,
                        Matrix4f projection, VertexSorting sorting, float[] color) {
        void render() {
            RenderSystem.getModelViewStack().set(modelView);
            RenderSystem.applyModelViewMatrix();
            RenderSystem.setProjectionMatrix(projection, sorting);
            RenderSystem.setShaderColor(color[0], color[1], color[2], color[3]);
            var vertices = Tesselator.getInstance().begin(type.mode(), type.format());
            geometry.accept(vertices);
            try (var mesh = vertices.build()) {
                if (mesh != null) {
                    type.draw(mesh);
                }
            }
        }
    }

    private record WorldPass(RenderTarget target, List<Draw> draws) {
        void draw() {
            if (draws.isEmpty()) {
                return;
            }
            // Iris has composited the world and released control of ShaderInstance. The original shader can
            // now blend into the actual view, still depth-tested against that view's terrain and entities.
            try (MemoryStack memory = MemoryStack.stackPush()) {
                int drawFramebuffer = GL11C.glGetInteger(GL30C.GL_DRAW_FRAMEBUFFER_BINDING);
                int readFramebuffer = GL11C.glGetInteger(GL30C.GL_READ_FRAMEBUFFER_BINDING);
                var viewport = memory.mallocInt(4);
                GL11C.glGetIntegerv(GL11C.GL_VIEWPORT, viewport);
                var colorMask = memory.malloc(4);
                GL11C.glGetBooleanv(GL11C.GL_COLOR_WRITEMASK, colorMask);
                boolean depthWrite = GL11C.glGetBoolean(GL11C.GL_DEPTH_WRITEMASK);
                boolean depthTest = GL11C.glIsEnabled(GL11C.GL_DEPTH_TEST);
                int depthFunc = GL11C.glGetInteger(GL11C.GL_DEPTH_FUNC);
                boolean blend = GL11C.glIsEnabled(GL11C.GL_BLEND);
                int src = GL11C.glGetInteger(GL14C.GL_BLEND_SRC_RGB);
                int dst = GL11C.glGetInteger(GL14C.GL_BLEND_DST_RGB);
                int srcAlpha = GL11C.glGetInteger(GL14C.GL_BLEND_SRC_ALPHA);
                int dstAlpha = GL11C.glGetInteger(GL14C.GL_BLEND_DST_ALPHA);
                boolean cull = GL11C.glIsEnabled(GL11C.GL_CULL_FACE);
                ShaderInstance shader = RenderSystem.getShader();
                float[] shaderColor = RenderSystem.getShaderColor().clone();
                Matrix4f projection = new Matrix4f(RenderSystem.getProjectionMatrix());
                VertexSorting sorting = RenderSystem.getVertexSorting();
                RenderSystem.getModelViewStack().pushMatrix();
                try {
                    target.bindWrite(true);
                    for (Draw draw : draws) {
                        draw.render();
                    }
                } finally {
                    RenderSystem.getModelViewStack().popMatrix();
                    RenderSystem.applyModelViewMatrix();
                    RenderSystem.setProjectionMatrix(projection, sorting);
                    RenderSystem.setShader(() -> shader);
                    RenderSystem.setShaderColor(shaderColor[0], shaderColor[1], shaderColor[2], shaderColor[3]);
                    RenderSystem.colorMask(colorMask.get(0) != 0, colorMask.get(1) != 0,
                            colorMask.get(2) != 0, colorMask.get(3) != 0);
                    RenderSystem.depthMask(depthWrite);
                    RenderSystem.depthFunc(depthFunc);
                    if (depthTest) RenderSystem.enableDepthTest();
                    else RenderSystem.disableDepthTest();
                    RenderSystem.blendFuncSeparate(src, dst, srcAlpha, dstAlpha);
                    if (blend) RenderSystem.enableBlend();
                    else RenderSystem.disableBlend();
                    if (cull) RenderSystem.enableCull();
                    else RenderSystem.disableCull();
                    GlStateManager._glBindFramebuffer(GL30C.GL_DRAW_FRAMEBUFFER, drawFramebuffer);
                    GlStateManager._glBindFramebuffer(GL30C.GL_READ_FRAMEBUFFER, readFramebuffer);
                    RenderSystem.viewport(viewport.get(0), viewport.get(1), viewport.get(2), viewport.get(3));
                }
            }
        }
    }
}
