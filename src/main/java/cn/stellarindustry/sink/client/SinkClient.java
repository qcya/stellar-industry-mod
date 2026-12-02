package cn.stellarindustry.sink.client;

import cn.stellarindustry.sink.SinkContent;
import cn.stellarindustry.sink.client.SinkRenderer;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.ModelEvent;

@EventBusSubscriber(modid="fractalblock", bus=EventBusSubscriber.Bus.MOD, value={Dist.CLIENT})
public final class SinkClient {
    public static final ModelResourceLocation WATER_MODEL = ModelResourceLocation.standalone((ResourceLocation)ResourceLocation.fromNamespaceAndPath((String)"fractalblock", (String)"block/sink_liquid"));

    @SubscribeEvent
    public static void models(ModelEvent.RegisterAdditional registerAdditional) {
        registerAdditional.register(WATER_MODEL);
    }

    @SubscribeEvent
    public static void renderers(EntityRenderersEvent.RegisterRenderers registerRenderers) {
        registerRenderers.registerBlockEntityRenderer((BlockEntityType)SinkContent.ENTITY.get(), SinkRenderer::new);
    }
}

