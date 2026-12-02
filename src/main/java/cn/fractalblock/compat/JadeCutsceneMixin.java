package cn.fractalblock.compat;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.HitResult;
import net.neoforged.fml.ModList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "snownee.jade.overlay.RayTracing", remap = false)
public abstract class JadeCutsceneMixin {
    @Unique
    private static final MethodHandle stellarIndustry$cutsceneActive = stellarIndustry$findCutsceneState();

    @Inject(method = "rayTrace", at = @At("HEAD"), cancellable = true, remap = false, require = 1)
    private void stellarIndustry$skipCinematicCamera(Entity camera, double blockReach, double entityReach,
            CallbackInfoReturnable<HitResult> result) {
        if (stellarIndustry$cutsceneActive == null) {
            return;
        }
        try {
            // Jade adds the camera-to-player distance to its reach. Film cameras can travel far beyond the world.
            if ((boolean) stellarIndustry$cutsceneActive.invokeExact()) {
                result.setReturnValue(null);
            }
        } catch (RuntimeException | Error e) {
            throw e;
        } catch (Throwable e) {
            throw new IllegalStateException("Failed to query RimuLib's cutscene state", e);
        }
    }

    @Unique
    private static MethodHandle stellarIndustry$findCutsceneState() {
        if (!ModList.get().isLoaded("rimulib")) {
            return null;
        }
        try {
            Class<?> director = Class.forName("cyou.rimuru.rimulib.mc1211.client.cinematic.CutsceneDirector");
            return MethodHandles.lookup().findStatic(director, "active", MethodType.methodType(boolean.class));
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Unable to link Jade to RimuLib's cutscene state", e);
        }
    }
}
