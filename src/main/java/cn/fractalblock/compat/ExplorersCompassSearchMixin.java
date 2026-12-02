package cn.fractalblock.compat;

import cn.stellarindustry.compass.CompassNames;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "com.chaosthedude.explorerscompass.gui.ExplorersCompassScreen", remap = false)
abstract class ExplorersCompassSearchMixin {
    @ModifyExpressionValue(
        method = "processSearchTerm()V",
        // The first contains call belongs to the mod-source filter.
        at = {
            @At(value = "INVOKE", target = "Ljava/lang/String;contains(Ljava/lang/CharSequence;)Z", ordinal = 1),
            @At(value = "INVOKE", target = "Lme/towdium/jecharacters/utils/Match;contains(Ljava/lang/String;Ljava/lang/CharSequence;)Z", ordinal = 1)
        },
        require = 0
    )
    private boolean stellarindustry$matchAliases(boolean matches, @Local String searchTerm, @Local ResourceLocation key) {
        return matches || CompassNames.matchesAlias("structure", key, searchTerm);
    }
}
