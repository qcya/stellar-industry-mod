package cn.fractalblock.compat;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Redirect;

@Pseudo
@Mixin(targets = "alabaster.crabbersdelight.client.renderer.FishingSpotRenderer", remap = false)
public abstract class FishingSpotOcclusionMixin {
    @Shadow
    private static void drawFish(VertexConsumer vertices, Matrix4f pose, float x, float y, float z,
            float angle, float alpha) {
        throw new AssertionError();
    }

    @Redirect(method = "render(Lalabaster/crabbersdelight/common/fishingspot/FishingSpotEntity;FF"
            + "Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
        at = @At(value = "INVOKE", target = "Lalabaster/crabbersdelight/client/renderer/FishingSpotRenderer;"
            + "drawFish(Lcom/mojang/blaze3d/vertex/VertexConsumer;Lorg/joml/Matrix4f;FFFFF)V"), require = 1)
    private void stellarIndustry$clipFish(VertexConsumer vertices, Matrix4f matrix, float x, float y, float z,
            float angle, float alpha, @Coerce Entity spot, float yaw, float partialTick,
            PoseStack poseStack, MultiBufferSource buffers, int light) {
        // The upstream renderer offsets the whole display by 0.05 blocks.
        Vec3 center = new Vec3(Mth.lerp(partialTick, spot.xOld, spot.getX()) + x,
            Mth.lerp(partialTick, spot.yOld, spot.getY()) + 0.05 + y,
            Mth.lerp(partialTick, spot.zOld, spot.getZ()) + z);
        var world = spot.level();
        BlockPos water = BlockPos.containing(center);
        if (!world.getFluidState(water).is(FluidTags.WATER)) {
            return;
        }

        var camera = Minecraft.getInstance().getEntityRenderDispatcher().camera;
        var viewer = camera == null ? null : camera.getEntity();
        if (viewer != null && viewer.level() == world) {
            Vec3 eye = camera.getPosition();
            if (eye.distanceToSqr(center) <= 128.0 * 128.0
                    && stellarIndustry$isHidden(world, eye, center, angle)) {
                return;
            }
        }
        drawFish(vertices, matrix, x, y, z, angle, alpha);
    }

    @Unique
    private static boolean stellarIndustry$isHidden(BlockGetter world, Vec3 eye, Vec3 center, float angle) {
        int[] facesTested = {0};
        return BlockGetter.traverseBlocks(eye, center, world, (level, pos) -> {
            if (!level.getBlockState(pos).isSolidRender(level, pos)) {
                return null;
            }
            BlockHitResult hit = Shapes.block().clip(eye, center, pos);
            if (hit != null && !hit.isInside() && stellarIndustry$faceCoversFish(level, eye, center, angle, hit)) {
                return Boolean.TRUE;
            }
            return ++facesTested[0] >= 4 ? Boolean.FALSE : null;
        }, level -> Boolean.FALSE);
    }

    @Unique
    private static boolean stellarIndustry$faceCoversFish(BlockGetter world, Vec3 eye,
            Vec3 center, float angle, BlockHitResult hit) {
        // An opaque rectangle on one plane can hide the whole 7 by 5 fish.
        // Leave every unproven silhouette to the normal depth test.
        Direction face = hit.getDirection();
        Direction.Axis normal = face.getAxis();
        Direction.Axis horizontal = normal == Direction.Axis.X ? Direction.Axis.Z : Direction.Axis.X;
        Direction.Axis vertical = normal == Direction.Axis.Y ? Direction.Axis.Z : Direction.Axis.Y;
        BlockPos block = hit.getBlockPos();
        int layer = normal.choose(block.getX(), block.getY(), block.getZ());
        double plane = layer + (face.getAxisDirection() == Direction.AxisDirection.POSITIVE ? 1 : 0);
        double eyeNormal = eye.get(normal);
        double eyeU = eye.get(horizontal);
        double eyeV = eye.get(vertical);
        double dx = Math.cos(angle) * 0.175;
        double dz = Math.sin(angle) * 0.175;
        int minU = Integer.MAX_VALUE;
        int minV = Integer.MAX_VALUE;
        int maxU = Integer.MIN_VALUE;
        int maxV = Integer.MIN_VALUE;
        for (int side = -1; side <= 1; side += 2) {
            for (int height = -1; height <= 1; height += 2) {
                Vec3 corner = center.add(side * dx, height * 0.125, side * dz);
                double t = (plane - eyeNormal) / (corner.get(normal) - eyeNormal);
                if (!(t > 0.0 && t < 1.0)) {
                    return false;
                }
                int u = Mth.floor(Mth.lerp(t, eyeU, corner.get(horizontal)));
                int v = Mth.floor(Mth.lerp(t, eyeV, corner.get(vertical)));
                minU = Math.min(minU, u);
                maxU = Math.max(maxU, u);
                minV = Math.min(minV, v);
                maxV = Math.max(maxV, v);
            }
        }
        if (maxU - minU > 1 || maxV - minV > 1) {
            return false;
        }
        for (int u = minU; u <= maxU; u++) {
            for (int v = minV; v <= maxV; v++) {
                BlockPos covered = switch (normal) {
                    case X -> new BlockPos(layer, v, u);
                    case Y -> new BlockPos(u, layer, v);
                    case Z -> new BlockPos(u, v, layer);
                };
                if (!world.getBlockState(covered).isSolidRender(world, covered)) {
                    return false;
                }
            }
        }
        return true;
    }
}
