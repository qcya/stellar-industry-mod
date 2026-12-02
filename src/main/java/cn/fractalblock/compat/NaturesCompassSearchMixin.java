package cn.fractalblock.compat;

import cn.stellarindustry.compass.CompassNames;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "com.chaosthedude.naturescompass.gui.NaturesCompassScreen", remap = false)
abstract class NaturesCompassSearchMixin {
    @Shadow
    public Level level;

    @ModifyExpressionValue(
        method = "processSearchTerm()V",
        // The first two contains calls belong to the tag and mod-source filters.
        at = {
            @At(value = "INVOKE", target = "Ljava/lang/String;contains(Ljava/lang/CharSequence;)Z", ordinal = 2),
            @At(value = "INVOKE", target = "Lme/towdium/jecharacters/utils/Match;contains(Ljava/lang/String;Ljava/lang/CharSequence;)Z", ordinal = 2)
        },
        require = 0
    )
    private boolean stellarindustry$matchAliases(boolean matches, @Local String searchTerm, @Local Biome biome) {
        return matches || CompassNames.matchesAlias("biome", CompassNames.biomeId(level, biome), searchTerm);
    }
}
