package cn.stellarindustry.compass;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import net.minecraft.Util;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.client.resources.language.ClientLanguage;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import org.apache.commons.lang3.StringUtils;

@EventBusSubscriber(modid = "fractalblock", value = Dist.CLIENT)
public final class CompassNames {
    private record Aliases(Map<String, String> english, Map<String, String> chinese) {}

    private static volatile Aliases aliases = new Aliases(Map.of(), Map.of());

    private CompassNames() {}

    @SubscribeEvent
    public static void registerReloadListener(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener(new SimplePreparableReloadListener<Aliases>() {
            @Override
            protected Aliases prepare(ResourceManager resources, ProfilerFiller profiler) {
                return new Aliases(loadNames(resources, "en_us"), loadNames(resources, "zh_cn"));
            }

            @Override
            protected void apply(Aliases prepared, ResourceManager resources, ProfilerFiller profiler) {
                aliases = prepared;
            }
        });
    }

    private static Map<String, String> loadNames(ResourceManager resources, String locale) {
        Map<String, String> names = new HashMap<>();
        ClientLanguage.loadFrom(resources, List.of(locale), false).getLanguageData().forEach((key, name) -> {
            if (key.startsWith("structure.") || key.startsWith("biome.")) {
                names.put(key, name.toLowerCase(Locale.ROOT));
            }
        });
        return Map.copyOf(names);
    }

    public static boolean matchesAlias(String kind, ResourceLocation id, String searchTerm) {
        if (id == null) {
            return false;
        }
        String key = Util.makeDescriptionId(kind, id);
        String query = searchTerm.toLowerCase(Locale.ROOT).strip();
        String readablePath = id.getPath().replace('_', ' ');
        Aliases current = aliases;
        return id.toString().contains(query)
            || readablePath.contains(query)
            || readablePath.replace('/', ' ').contains(query)
            || current.english().getOrDefault(key, "").contains(query)
            || current.chinese().getOrDefault(key, "").contains(query);
    }

    public static ResourceLocation biomeId(Level level, Biome biome) {
        return level.registryAccess().registry(Registries.BIOME).map(registry -> registry.getKey(biome)).orElse(null);
    }

    public static String fallbackName(ResourceLocation id) {
        return Stream.of(id.getPath().split("_")).map(StringUtils::capitalize).collect(Collectors.joining(" "));
    }

    public static String sourceName(ResourceLocation id) {
        String key = "label.stellar_compass.source." + id.getNamespace();
        return I18n.exists(key) ? I18n.get(key) : null;
    }

    public static String dimensionSummary(List<ResourceLocation> dimensions) {
        List<String> names = dimensions.stream().filter(CompassAvailability::isListed).map(id -> {
            String key = Util.makeDescriptionId("dimension", id);
            return I18n.exists(key) ? I18n.get(key) : fallbackName(id);
        }).distinct().sorted().toList();
        if (names.size() <= 3) {
            return String.join(", ", names);
        }
        return String.join(", ", names.subList(0, 2))
                + I18n.get("label.stellar_compass.extra_dimensions", names.size() - 2);
    }
}
