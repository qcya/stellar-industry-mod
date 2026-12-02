package cn.fractalblock.cloche.client;

import cn.fractalblock.cloche.ClocheContent;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelBakery;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.BakedModelWrapper;

@EventBusSubscriber(modid = "fractalblock", bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ClocheHandModels {
    public enum Pass { ORIGINAL, HARDWARE, GLASS }

    private static final ModelResourceLocation CLOCHE = ModelResourceLocation.inventory(ClocheContent.ID);
    private static final ModelResourceLocation HARDWARE = ModelResourceLocation.standalone(ClocheArt.HAND_HARDWARE);
    private static final ModelResourceLocation GLASS = ModelResourceLocation.standalone(ClocheArt.HAND_GLASS);
    private static Pass handPass = Pass.ORIGINAL;

    private ClocheHandModels() {}

    @SubscribeEvent
    public static void registerAdditional(ModelEvent.RegisterAdditional event) {
        if (!ClocheArt.isMounted()) return;
        event.register(HARDWARE);
        event.register(GLASS);
    }

    @SubscribeEvent
    public static void replaceBakedModel(ModelEvent.ModifyBakingResult event) {
        var models = event.getModels();
        BakedModel missing = models.get(ModelBakery.MISSING_MODEL_VARIANT);
        BakedModel original = models.get(CLOCHE);
        BakedModel hardware = models.get(HARDWARE);
        BakedModel glass = models.get(GLASS);
        if (original != null && original != missing && hardware != null && hardware != missing && glass != null && glass != missing) {
            models.put(CLOCHE, new SplitHandModel(original, hardware, glass));
        }
    }

    public static void usePass(Pass pass) {
        handPass = pass;
    }

    public static boolean drawsHardware() {
        return handPass == Pass.HARDWARE && Minecraft.getInstance().getModelManager().getModel(CLOCHE) instanceof SplitHandModel;
    }

    private static final class SplitHandModel extends BakedModelWrapper<BakedModel> {
        private final BakedModel hardware;
        private final BakedModel glass;

        SplitHandModel(BakedModel original, BakedModel hardware, BakedModel glass) {
            super(original);
            this.hardware = hardware;
            this.glass = glass;
        }

        @Override
        public BakedModel applyTransform(ItemDisplayContext context, PoseStack pose, boolean leftHand) {
            BakedModel transformed = originalModel.applyTransform(context, pose, leftHand);
            if (!context.firstPerson()) return transformed;
            return switch (handPass) {
                case HARDWARE -> hardware;
                case GLASS -> glass;
                case ORIGINAL -> transformed;
            };
        }
    }
}
