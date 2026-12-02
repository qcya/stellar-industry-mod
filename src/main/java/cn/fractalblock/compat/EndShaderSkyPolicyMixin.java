package cn.fractalblock.compat;

import net.minecraft.client.Minecraft;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "world.landfall.deepspace.client.PlanetCloudPolicy", remap = false)
abstract class EndShaderSkyPolicyMixin {
    @Inject(method = "suppressClouds", at = @At("HEAD"), cancellable = true, require = 1)
    private static void stellar$useShaderPacksEndSky(CallbackInfoReturnable<Boolean> callback) {
        var level = Minecraft.getInstance().level;
        if (level != null && level.dimension().equals(Level.END)) {
            // The shader presets use this signal to composite the Deep Space skybox.
            callback.setReturnValue(false);
        }
    }
}
