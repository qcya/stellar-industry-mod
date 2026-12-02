package cn.fractalblock;

import cn.fractalblock.FractalMod;
import cn.fractalblock.FractalRenderer;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import java.io.IOException;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;

@EventBusSubscriber(modid="fractalblock", bus=EventBusSubscriber.Bus.MOD, value={Dist.CLIENT})
public class FractalClient {
    public static ShaderInstance shader;

    @SubscribeEvent
    public static void register(EntityRenderersEvent.RegisterRenderers e) {
        e.registerBlockEntityRenderer((BlockEntityType)FractalMod.ENTITY.get(), FractalRenderer::new);
    }

    @SubscribeEvent
    public static void shader(RegisterShadersEvent e) throws IOException {
        e.registerShader(new ShaderInstance(e.getResourceProvider(), ResourceLocation.fromNamespaceAndPath((String)"fractalblock", (String)"fractal"), DefaultVertexFormat.NEW_ENTITY), s -> {
            shader = s;
        });
    }
}

