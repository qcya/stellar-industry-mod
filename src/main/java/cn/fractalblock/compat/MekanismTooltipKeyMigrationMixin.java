package cn.fractalblock.compat;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Options;
import net.neoforged.neoforge.client.settings.KeyModifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Options.class)
abstract class MekanismTooltipKeyMigrationMixin {
    @Shadow public KeyMapping[] keyMappings;

    @Inject(method = "load(Z)V", at = @At("RETURN"), require = 1)
    private void stellar$migrateDuplicateMekanismKeys(boolean skipForgeOptions, CallbackInfo callback) {
        KeyMapping details = null;
        KeyMapping description = null;
        for (var mapping : keyMappings) {
            switch (mapping.getName()) {
                case "key.mekanism.details" -> details = mapping;
                case "key.mekanism.description" -> description = mapping;
            }
        }
        if (details == null || description == null) return;
        var shift = InputConstants.getKey("key.keyboard.left.shift");
        if (details.getKey().equals(shift) && description.getKey().equals(shift)
                && details.getKeyModifier() == KeyModifier.NONE && description.getKeyModifier() == KeyModifier.NONE) {
            details.setKey(details.getDefaultKey());
            KeyMapping.resetMapping();
        }
    }
}
