package cn.fractalblock.compat;

import net.minecraft.client.Minecraft;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = {
    "world.landfall.deepspace.render.SpaceSkyboxRenderer",
    "world.landfall.deepspace.render.SunRenderer"
}, remap = false)
abstract class EndCelestialRenderMixin {
    @Inject(method = "render", at = @At("HEAD"), cancellable = true, require = 1)
    private static void stellar$useEndSky(CallbackInfo callback) {
        var level = Minecraft.getInstance().level;
        if (level != null && level.dimension().equals(Level.END)) {
            callback.cancel();
        }
    }
}
