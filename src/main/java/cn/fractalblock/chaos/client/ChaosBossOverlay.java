package cn.fractalblock.chaos.client;

import cn.fractalblock.chaos.ChaosContent;
import cn.fractalblock.chaos.ChaosGuardian;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
import java.io.IOException;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.renderer.entity.EndCrystalRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.CustomizeGuiOverlayEvent;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;
import org.joml.Quaternionf;

/** The bar, shield pass, and rotating crystal display from Draconic Evolution's CustomBossInfoHandler. */
@EventBusSubscriber(modid = ChaosContent.MOD_ID, bus = EventBusSubscriber.Bus.GAME, value = Dist.CLIENT)
public final class ChaosBossOverlay extends RenderType {
    private static final int WIDTH = 182;
    private static final int HEALTH_HEIGHT = 5;
    private static final ResourceLocation ATLAS = ChaosRenderTypes.asset("textures/gui/bars.png");
    private static final RenderType CRYSTAL_TEXTURE = RenderType.entityCutoutNoCull(
        ChaosRenderTypes.asset("textures/entity/guardian_crystal.png"));
    private static final RenderType BAR_SHIELD = shieldType("stellar_chaos_boss_bar_shield", true);
    private static final RenderType CRYSTAL_SHIELD = shieldType("stellar_chaos_boss_crystal_shield", false);
    private static final ModelPart CRYSTAL_MODEL = EndCrystalRenderer.createBodyLayer().bakeRoot();
    private static final ModelPart GLASS = CRYSTAL_MODEL.getChild("glass");
    private static final ModelPart CUBE = CRYSTAL_MODEL.getChild("cube");
    private static final float DIAGONAL = (float) Math.sqrt(.5);
    private static ShaderInstance shieldShader;

    private ChaosBossOverlay() {
        super("stellar_chaos_boss", DefaultVertexFormat.POSITION_TEX, VertexFormat.Mode.QUADS, 256, false, false,
            () -> { }, () -> { });
    }

    static void registerShader(RegisterShadersEvent event) throws IOException {
        event.registerShader(new ShaderInstance(event.getResourceProvider(), ChaosRenderTypes.asset("boss_shield"),
            DefaultVertexFormat.POSITION_TEX), shader -> shieldShader = shader);
    }

    @SubscribeEvent
    public static void render(CustomizeGuiOverlayEvent.BossEventProgress event) {
        var boss = event.getBossEvent();
        var name = boss.getName();
        int crystals = ChaosGuardian.bossCrystalCount(name);
        if (crystals < 0) return;
        event.setCanceled(true);

        var graphics = event.getGuiGraphics();
        var font = Minecraft.getInstance().font;
        var pose = graphics.pose();
        int x = event.getX();
        int y = event.getY();
        int atlasRow = boss.getColor().ordinal() * HEALTH_HEIGHT * 2;
        blit(graphics, x, y, atlasRow, WIDTH);
        int healthWidth = (int) (Mth.clamp(boss.getProgress(), 0, 1) * (WIDTH + 1));
        if (healthWidth > 0) blit(graphics, x, y, atlasRow + HEALTH_HEIGHT, healthWidth);

        int titleX = (graphics.guiWidth() - font.width(name)) / 2;
        if (crystals > 0) {
            drawBarShield(graphics, x, y);
            String counter = "x" + crystals;
            int counterX = x + WIDTH - font.width(counter);
            drawCrystalIcon(graphics, counterX - 8, y - 6);
            graphics.drawString(font, counter, counterX, y - 9, 0xFFFFFFFF, false);
            titleX = x;
        }

        pose.pushPose();
        pose.translate(0, 0, 16);
        graphics.drawString(font, name, titleX, y - 9, 0xFFFF0000, false);
        pose.popPose();
    }

    private static void blit(GuiGraphics graphics, int x, int y, int row, int width) {
        graphics.blit(ATLAS, x, y, 0, 0f, row, width, HEALTH_HEIGHT, 256, 256);
    }

    private static void drawBarShield(GuiGraphics graphics, int x, int y) {
        var buffers = graphics.bufferSource();
        var vertices = buffers.getBuffer(BAR_SHIELD);
        var pose = graphics.pose().last();
        int right = x + WIDTH;
        int bottom = y + 6;
        vertices.addVertex(pose, x, bottom, 0).setUv(0, 1);
        vertices.addVertex(pose, right, bottom, 0).setUv(1, 1);
        vertices.addVertex(pose, right, y, 0).setUv(1, 0);
        vertices.addVertex(pose, x, y, 0).setUv(0, 0);
        buffers.endBatch(BAR_SHIELD);
    }

    private static void drawCrystalIcon(GuiGraphics graphics, int x, int y) {
        var pose = graphics.pose();
        var buffers = graphics.bufferSource();
        var rotation = Axis.YP.rotationDegrees(ChaosRenderTypes.time() * 3);
        var tilt = new Quaternionf().setAngleAxis((float) (Math.PI / 3), DIAGONAL, 0, DIAGONAL);
        pose.pushPose();
        pose.translate(x, y, 0);
        pose.scale(14, 14, 14);
        renderIconLayers(pose, buffers.getBuffer(CRYSTAL_TEXTURE), rotation, tilt);
        buffers.endBatch(CRYSTAL_TEXTURE);
        renderIconLayers(pose, buffers.getBuffer(CRYSTAL_SHIELD), rotation, tilt);
        buffers.endBatch(CRYSTAL_SHIELD);
        pose.popPose();
    }

    private static void renderIconLayers(PoseStack pose, VertexConsumer vertices, Quaternionf rotation, Quaternionf tilt) {
        pose.pushPose();
        pose.mulPose(rotation);
        pose.mulPose(tilt);
        GLASS.render(pose, vertices, 240, OverlayTexture.NO_OVERLAY);
        pose.scale(.875f, .875f, .875f);
        pose.mulPose(tilt);
        pose.mulPose(rotation);
        GLASS.render(pose, vertices, 240, OverlayTexture.NO_OVERLAY);
        pose.scale(.875f, .875f, .875f);
        pose.mulPose(tilt);
        pose.mulPose(rotation);
        CUBE.render(pose, vertices, 240, OverlayTexture.NO_OVERLAY);
        pose.popPose();
    }

    private static RenderType shieldType(String name, boolean bar) {
        return create(name, DefaultVertexFormat.POSITION_TEX, VertexFormat.Mode.QUADS, 512, false, false,
            CompositeState.builder().setShaderState(new ShaderStateShard(() -> configureShield(bar)))
                .setTransparencyState(TRANSLUCENT_TRANSPARENCY).setCullState(NO_CULL)
                .setDepthTestState(EQUAL_DEPTH_TEST).setWriteMaskState(COLOR_WRITE).createCompositeState(false));
    }

    private static ShaderInstance configureShield(boolean bar) {
        shieldShader.safeGetUniform("Time").set(ChaosRenderTypes.time() / 20);
        shieldShader.safeGetUniform("Activation").set(1f);
        shieldShader.safeGetUniform("BaseColour").set(1f, 0f, 0f, bar ? 2f : 1.5f);
        shieldShader.safeGetUniform("BarMode").set(bar ? 1 : 0);
        return shieldShader;
    }
}
