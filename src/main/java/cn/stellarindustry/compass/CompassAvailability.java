package cn.stellarindustry.compass;

import com.google.common.collect.ArrayListMultimap;
import com.google.common.collect.ListMultimap;
import java.util.List;
import net.minecraft.resources.ResourceLocation;

public final class CompassAvailability {
    private CompassAvailability() {}

    public static boolean isListed(ResourceLocation key) {
        return !key.getNamespace().equals("infinity");
    }

    public static ListMultimap<ResourceLocation, ResourceLocation> dimensions(
            ListMultimap<ResourceLocation, ResourceLocation> reported, boolean includeBackrooms) {
        var visible = ArrayListMultimap.<ResourceLocation, ResourceLocation>create();
        for (var entry : reported.entries()) {
            if (isListed(entry.getKey(), includeBackrooms) && isListed(entry.getValue(), includeBackrooms)) {
                visible.put(entry.getKey(), entry.getValue());
            }
        }
        return visible;
    }

    private static boolean isListed(ResourceLocation key, boolean includeBackrooms) {
        return isListed(key) && (includeBackrooms
                || (!key.getNamespace().equals("backrooms") && !key.getNamespace().equals("spb-revamped")));
    }

    public static List<ResourceLocation> entries(List<ResourceLocation> allowed,
            ListMultimap<ResourceLocation, ResourceLocation> visible) {
        return allowed.stream().filter(visible::containsKey).toList();
    }
}
