package cn.fractalblock.compat;

import cn.stellarindustry.compass.CompassAvailability;
import com.google.common.collect.ListMultimap;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "com.chaosthedude.explorerscompass.network.SyncPacket", remap = false)
abstract class ExplorerCompassCatalogMixin {
    @Shadow @Final @Mutable private List<ResourceLocation> allowedStructureKeys;
    @Shadow @Final @Mutable private ListMultimap<ResourceLocation, ResourceLocation> dimensionKeysForAllowedStructureKeys;

    @Inject(method = "<init>", at = @At("RETURN"), require = 1)
    private void stellar$filterCatalog(CallbackInfo callback) {
        dimensionKeysForAllowedStructureKeys = CompassAvailability.dimensions(dimensionKeysForAllowedStructureKeys, true);
        allowedStructureKeys = CompassAvailability.entries(allowedStructureKeys, dimensionKeysForAllowedStructureKeys);
    }
}
