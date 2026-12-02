package cn.fractalblock.chaos.client;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;

final class ChaosRenderTypes extends RenderType {
    private static final long START = Util.getMillis();
    private static final ResourceLocation CHAOS_TEXTURE = asset("textures/item/equipment/chaos_shader.png");
    static final ResourceLocation CRYSTAL_SURFACE = asset("textures/block/chaos_crystal.png");
    static final RenderType CRYSTAL_INNER = create("stellar_chaos_crystal_inner", DefaultVertexFormat.BLOCK,
        VertexFormat.Mode.TRIANGLES, 8192, false, false, CompositeState.builder()
            .setShaderState(new ShaderStateShard(ChaosRenderTypes::blockShader))
            .setTextureState(new TextureStateShard(CHAOS_TEXTURE, true, false))
            .setCullState(NO_CULL).setLightmapState(LIGHTMAP).createCompositeState(false));
    static final RenderType SHARD_INNER = create("stellar_chaos_shard_inner", DefaultVertexFormat.NEW_ENTITY,
        VertexFormat.Mode.TRIANGLES, 8192, false, false, CompositeState.builder()
            .setShaderState(new ShaderStateShard(ChaosRenderTypes::itemShader))
            .setTextureState(new TextureStateShard(CHAOS_TEXTURE, true, false))
            .setCullState(NO_CULL).setLightmapState(LIGHTMAP).setOverlayState(OVERLAY).createCompositeState(false));
    static final RenderType CRYSTAL_SHELL = create("stellar_chaos_crystal_shell", DefaultVertexFormat.NEW_ENTITY,
        VertexFormat.Mode.TRIANGLES, 8192, false, false, CompositeState.builder()
            .setShaderState(new ShaderStateShard(GameRenderer::getRendertypeEntityTranslucentShader))
            .setTextureState(new TextureStateShard(CRYSTAL_SURFACE, false, false))
            .setTransparencyState(TRANSLUCENT_TRANSPARENCY).setLightmapState(LIGHTMAP).setOverlayState(OVERLAY)
            .createCompositeState(false));
    static final RenderType CRYSTAL_SHIELD = shield("stellar_chaos_crystal_shield", VertexFormat.Mode.TRIANGLES);
    static final RenderType GUARDIAN_SHIELD = shield("stellar_chaos_guardian_shield", VertexFormat.Mode.QUADS);

    private ChaosRenderTypes() {
        super("stellar_chaos", DefaultVertexFormat.POSITION, VertexFormat.Mode.QUADS, 256, false, false,
            () -> { }, () -> { });
    }

    static ResourceLocation asset(String path) {
        return ResourceLocation.fromNamespaceAndPath("stellar_chaos", path);
    }

    static float time() {
        return (Util.getMillis() - START) / 50.0f;
    }

    private static RenderType shield(String name, VertexFormat.Mode mode) {
        return create(name, DefaultVertexFormat.POSITION_TEX, mode, 8192, false, false, CompositeState.builder()
            .setShaderState(new ShaderStateShard(ChaosRenderTypes::shieldShader))
            .setTransparencyState(TRANSLUCENT_TRANSPARENCY).setCullState(NO_CULL).setWriteMaskState(COLOR_WRITE)
            .setDepthTestState(EQUAL_DEPTH_TEST).createCompositeState(false));
    }

    private static ShaderInstance blockShader() {
        ShaderInstance shader = ChaosClient.chaosBlock;
        var camera = Minecraft.getInstance().gameRenderer.getMainCamera();
        shader.safeGetUniform("Time").set(time());
        shader.safeGetUniform("Yaw").set((float) Math.toRadians(camera.getYRot()));
        shader.safeGetUniform("Pitch").set((float) Math.toRadians(-camera.getXRot()));
        return shader;
    }

    private static ShaderInstance itemShader() {
        ShaderInstance shader = ChaosClient.chaosItem;
        shader.safeGetUniform("Time").set(time());
        shader.safeGetUniform("SimpleLight").set(1);
        return shader;
    }

    private static ShaderInstance shieldShader() {
        ShaderInstance shader = ChaosClient.chaosShield;
        shader.safeGetUniform("Time").set(time() / 20);
        shader.safeGetUniform("Activation").set(1f);
        shader.safeGetUniform("BaseColour").set(1f, 0f, 0f, 1f);
        return shader;
    }
}
