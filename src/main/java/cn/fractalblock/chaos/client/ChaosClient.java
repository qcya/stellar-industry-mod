package cn.fractalblock.chaos.client;

import cn.fractalblock.chaos.ChaosContent;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import java.io.IOException;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;

@EventBusSubscriber(modid = ChaosContent.MOD_ID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ChaosClient {
    static ShaderInstance chaosBlock;
    static ShaderInstance chaosItem;
    static ShaderInstance chaosShield;
    static ChaosMesh coreMesh;
    static ChaosMesh shardMesh;

    @SubscribeEvent
    public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ChaosContent.GUARDIAN.get(), ChaosGuardianRenderer::new);
        event.registerEntityRenderer(ChaosContent.GUARD_CRYSTAL.get(), ChaosGuardCrystalRenderer::new);
        event.registerBlockEntityRenderer(ChaosContent.CORE_ANCHOR.get(), ChaosCoreRenderer::new);
    }

    @SubscribeEvent
    public static void reloadMeshes(RegisterClientReloadListenersEvent event) {
        ChaosImplosionRenderer.connect(event);
        event.registerReloadListener((ResourceManagerReloadListener) manager -> {
            coreMesh = ChaosMesh.load(manager, ChaosRenderTypes.asset("models/block/chaos_crystal.obj"));
            shardMesh = ChaosMesh.load(manager, ChaosRenderTypes.asset("models/item/chaos_shard.obj"));
        });
    }

    @SubscribeEvent
    public static void registerShaders(RegisterShadersEvent event) throws IOException {
        var resources = event.getResourceProvider();
        event.registerShader(new ShaderInstance(resources, ChaosRenderTypes.asset("chaos_block"),
            DefaultVertexFormat.BLOCK), shader -> chaosBlock = shader);
        event.registerShader(new ShaderInstance(resources, ChaosRenderTypes.asset("chaos_entity"),
            DefaultVertexFormat.NEW_ENTITY), shader -> chaosItem = shader);
        event.registerShader(new ShaderInstance(resources, ChaosRenderTypes.asset("shield"),
            DefaultVertexFormat.POSITION_TEX), shader -> chaosShield = shader);
        ChaosBossOverlay.registerShader(event);
    }

    @SubscribeEvent
    public static void registerItemRenderer(RegisterClientExtensionsEvent event) {
        event.registerItem(new IClientItemExtensions() {
            private ChaosItemRenderer renderer;

            @Override
            public BlockEntityWithoutLevelRenderer getCustomRenderer() {
                if (renderer == null) renderer = new ChaosItemRenderer(Minecraft.getInstance());
                return renderer;
            }
        }, ChaosContent.CORE.asItem(), ChaosContent.DANGEROUS_CORE_ITEM.get(), ChaosContent.SHARD.get(), ChaosContent.LARGE_FRAGMENT.get(),
            ChaosContent.MEDIUM_FRAGMENT.get(), ChaosContent.SMALL_FRAGMENT.get());
    }

    private ChaosClient() {}
}
