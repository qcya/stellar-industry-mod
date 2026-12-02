package cn.fractalblock.compat;

import cn.stellarindustry.backrooms.SurvivalRoomTriggers;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(StructureTemplate.class)
abstract class SurvivalRoomTemplateMixin {
    @Shadow
    public abstract net.minecraft.world.level.levelgen.structure.BoundingBox getBoundingBox(
            StructurePlaceSettings settings, BlockPos origin);

    @Inject(method = "placeInWorld", at = @At("RETURN"), require = 1)
    private void stellar$queueRoomTriggers(ServerLevelAccessor access, BlockPos origin, BlockPos pivot,
                                           StructurePlaceSettings settings, RandomSource random, int flags,
                                           CallbackInfoReturnable<Boolean> result) {
        if (result.getReturnValueZ() && access instanceof ServerLevel level && SurvivalRoomTriggers.isSurvivalRoom(level)) {
            SurvivalRoomTriggers.placedTemplate(level, getBoundingBox(settings, origin));
        }
    }
}
