package cn.fractalblock;

import cn.fractalblock.FractalClient;
import cn.fractalblock.FractalMod;
import cn.fractalblock.FractalRenderType;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector3f;

public class FractalRenderer
implements BlockEntityRenderer<FractalMod.FractalEntity> {
    private static final float[][][] FACES = new float[][][]{new float[][]{{-1.0f, -1.0f, 1.0f}, {1.0f, -1.0f, 1.0f}, {1.0f, 1.0f, 1.0f}, {-1.0f, 1.0f, 1.0f}}, new float[][]{{1.0f, -1.0f, -1.0f}, {-1.0f, -1.0f, -1.0f}, {-1.0f, 1.0f, -1.0f}, {1.0f, 1.0f, -1.0f}}, new float[][]{{1.0f, -1.0f, 1.0f}, {1.0f, -1.0f, -1.0f}, {1.0f, 1.0f, -1.0f}, {1.0f, 1.0f, 1.0f}}, new float[][]{{-1.0f, -1.0f, -1.0f}, {-1.0f, -1.0f, 1.0f}, {-1.0f, 1.0f, 1.0f}, {-1.0f, 1.0f, -1.0f}}, new float[][]{{-1.0f, 1.0f, 1.0f}, {1.0f, 1.0f, 1.0f}, {1.0f, 1.0f, -1.0f}, {-1.0f, 1.0f, -1.0f}}, new float[][]{{-1.0f, -1.0f, -1.0f}, {1.0f, -1.0f, -1.0f}, {1.0f, -1.0f, 1.0f}, {-1.0f, -1.0f, 1.0f}}};
    private static final float[][] NORMALS = new float[][]{{0.0f, 0.0f, 1.0f}, {0.0f, 0.0f, -1.0f}, {1.0f, 0.0f, 0.0f}, {-1.0f, 0.0f, 0.0f}, {0.0f, 1.0f, 0.0f}, {0.0f, -1.0f, 0.0f}};

    public FractalRenderer(BlockEntityRendererProvider.Context context) {
    }

    public void render(FractalMod.FractalEntity entity, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (entity.getLevel() == null || FractalClient.shader == null) {
            return;
        }
        pose.pushPose();
        pose.translate(0.5, 0.5, 0.5);
        FractalRenderer.renderVolume(pose, buffers);
        pose.popPose();
    }

    public static void renderVolume(PoseStack pose, MultiBufferSource buffers) {
        if (FractalClient.shader == null) {
            return;
        }
        Matrix4f inverse = new Matrix4f((Matrix4fc)pose.last().pose()).invert();
        Vector3f camera = inverse.transformPosition(new Vector3f());
        int cameraZBits = Math.round(Math.max(-512.0f, Math.min(511.984f, camera.z)) * 64.0f) + 32768;
        VertexConsumer vertices = buffers.getBuffer(FractalRenderType.TYPE);
        for (int face = 0; face < FACES.length; ++face) {
            float[] normal = NORMALS[face];
            for (float[] p : FACES[face]) {
                vertices.addVertex(pose.last(), p[0] * 0.5f, p[1] * 0.5f, p[2] * 0.5f).setColor(p[0] > 0.0f ? 255 : 0, p[1] > 0.0f ? 255 : 0, p[2] > 0.0f ? 255 : 0, 255).setUv(camera.x, camera.y).setOverlay(cameraZBits).setLight(0xF000F0).setNormal(pose.last(), normal[0], normal[1], normal[2]);
            }
        }
    }
}

