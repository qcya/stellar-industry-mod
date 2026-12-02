package cn.stellarindustry.compass;

import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.neoforged.fml.ModList;

public final class CompassStructureReplacement {
    private CompassStructureReplacement() {}

    public static boolean isDisabled(Structure structure) {
        if (structure == null) return false;
        var type = structure.type();
        // YUNG cancels these structure types inside tryGenerateStructure, after placement registration.
        if (type == StructureType.STRONGHOLD) return ModList.get().isLoaded("betterstrongholds");
        return type == StructureType.MINESHAFT && ModList.get().isLoaded("bettermineshafts")
                && mineshaftsDisabled();
    }

    private static boolean mineshaftsDisabled() {
        try {
            // Query the live setting used by the generation mixin. Keep this dependency optional.
            Class<?> common = Class.forName("com.yungnickyoung.minecraft.bettermineshafts.BetterMineshaftsCommon");
            Object config = common.getField("CONFIG").get(null);
            return config.getClass().getField("disableVanillaMineshafts").getBoolean(config);
        } catch (ReflectiveOperationException | LinkageError unavailable) {
            return false;
        }
    }
}
