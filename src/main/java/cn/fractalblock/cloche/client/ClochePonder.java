package cn.fractalblock.cloche.client;

import cn.fractalblock.cloche.ClocheContent;
import net.createmod.ponder.api.registration.PonderPlugin;
import net.createmod.ponder.api.registration.PonderSceneRegistrationHelper;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.createmod.ponder.foundation.PonderIndex;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;

final class ClochePonder implements PonderPlugin {
    static void register() {
        PonderIndex.addPlugin(new ClochePonder());
    }

    @Override
    public String getModId() {
        return "fractalblock";
    }

    @Override
    public void registerScenes(PonderSceneRegistrationHelper<ResourceLocation> helper) {
        helper.addStoryBoard(ClocheContent.ID, "cloche", ClochePonder::growing);
    }

    private static void growing(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title("cloche", I18n.get("block.fractalblock.cloche"));
        scene.configureBasePlate(0, 0, 5);
        scene.scaleSceneView(0.86f);
        scene.showBasePlate();
        scene.idle(12);
        scene.world().showSection(util.select().fromTo(2, 1, 2, 2, 3, 2), Direction.DOWN);
        scene.idle(16);
        scene.overlay().showText(105).text(I18n.get("guide.fractalblock.cloche.plant"))
                .pointAt(util.vector().centerOf(2, 2, 2)).placeNearTarget().attachKeyFrame();
        scene.idle(115);
        scene.overlay().showText(110).text(I18n.get("guide.fractalblock.cloche.supply"))
                .pointAt(util.vector().centerOf(2, 1, 2)).placeNearTarget().attachKeyFrame();
        scene.idle(120);
        scene.world().showSection(util.select().position(2, 2, 3), Direction.NORTH);
        scene.idle(12);
        scene.overlay().showText(105).text(I18n.get("guide.fractalblock.cloche.harvest"))
                .pointAt(util.vector().centerOf(2, 2, 3)).placeNearTarget().attachKeyFrame();
        scene.idle(110);
        scene.markAsFinished();
    }
}
