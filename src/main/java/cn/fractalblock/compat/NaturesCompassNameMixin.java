package cn.fractalblock.compat;

import cn.stellarindustry.compass.CompassNames;
import net.minecraft.Util;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "com.chaosthedude.naturescompass.util.BiomeUtils", remap = false)
abstract class NaturesCompassNameMixin {
    @Inject(
        method = "getBiomeName",
        at = @At("RETURN"),
        cancellable = true,
        require = 0
    )
    private static void stellarindustry$readableFallback(Level level, Biome biome, CallbackInfoReturnable<String> result) {
        String name = result.getReturnValue();
        if (name.startsWith("biome.")) {
            ResourceLocation id = CompassNames.biomeId(level, biome);
            if (id != null && name.equals(Util.makeDescriptionId("biome", id))) {
                result.setReturnValue(CompassNames.fallbackName(id));
            }
        }
    }

    @Inject(method = "getBiomeSource", at = @At("HEAD"), cancellable = true, require = 1)
    private static void stellar$translateSource(Level level, Biome biome, CallbackInfoReturnable<String> result) {
        ResourceLocation id = CompassNames.biomeId(level, biome);
        if (id == null) return;
        String label = CompassNames.sourceName(id);
        if (label != null) result.setReturnValue(label);
    }

    @Inject(method = "getBiomeTags", at = @At("HEAD"), cancellable = true, require = 1)
    private static void stellar$translateVisibleTags(Level level, Biome biome, CallbackInfoReturnable<String> result) {
        var registry = level.registryAccess().registryOrThrow(Registries.BIOME);
        var holder = registry.getResourceKey(biome).flatMap(registry::getHolder);
        if (holder.isEmpty()) return;
        var labels = holder.get().tags().map(tag -> tag.location())
                .filter(id -> id.getPath().startsWith("is_") && !id.getPath().equals("is_overworld"))
                .map(id -> {
                    String category = id.getPath().substring(3).split("/", 2)[0];
                    ResourceLocation key = ResourceLocation.fromNamespaceAndPath(id.getNamespace(), category);
                    String translation = Util.makeDescriptionId("category", key);
                    if (I18n.exists(translation)) return I18n.get(translation);
                    String biomeName = Util.makeDescriptionId("biome", key);
                    return I18n.exists(biomeName) ? I18n.get(biomeName) : CompassNames.fallbackName(key);
                }).distinct().sorted().toList();
        if (!labels.isEmpty()) result.setReturnValue(String.join(", ", labels));
    }
}
