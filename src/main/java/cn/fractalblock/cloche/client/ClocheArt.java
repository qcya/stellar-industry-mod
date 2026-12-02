package cn.fractalblock.cloche.client;

import cn.fractalblock.cloche.ClocheContent;
import com.mojang.logging.LogUtils;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.AbstractPackResources;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.PackSelectionConfig;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.server.packs.resources.IoSupplier;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.AddPackFindersEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import org.slf4j.Logger;

@EventBusSubscriber(modid = "fractalblock", bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ClocheArt {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String UPSTREAM = "immersiveengineering";
    private static final String NATIVE = "fractalblock";
    private static final String ITEM_MODEL = "models/item/cloche.json";
    static final ResourceLocation HAND_HARDWARE = name(NATIVE, "item/cloche_hand_hardware");
    static final ResourceLocation HAND_GLASS = name(NATIVE, "item/cloche_hand_glass");
    private static final byte[] PACK_METADATA = utf8("""
            {"pack":{"pack_format":34,"description":"Garden Cloche art from Immersive Engineering, by BluSunrize and contributors"}}
            """);
    private static final byte[] BASE_MODEL = utf8("""
            {
              "parent":"minecraft:block/block",
              "loader":"neoforge:obj",
              "model":"immersiveengineering:models/block/metal_device/cloche.obj.ie",
              "flip_v":true,
              "automatic_culling":false,
              "render_type":"minecraft:translucent",
              "textures":{"particle":"immersiveengineering:block/metal_device/cloche"}
            }
            """);
    // The OBJ covers all three heights. The upper block states retain only their breaking particles.
    private static final byte[] UPPER_MODEL = utf8("""
            {"parent":"minecraft:block/block","textures":{"particle":"immersiveengineering:block/metal_device/cloche"}}
            """);
    private static final String HAND_MODEL = """
            {
              "loader":"neoforge:obj",
              "model":"immersiveengineering:models/block/metal_device/cloche.obj.ie",
              "flip_v":true,
              "render_type":"minecraft:%s",
              "visibility":{"%s":false}
            }
            """;
    private static final long RETRY_DELAY_NANOS = Duration.ofSeconds(30).toNanos();
    private static volatile Map<ResourceLocation, byte[]> loaded = Map.of();
    private static volatile boolean mounted;
    private static boolean reloadRequested;
    private static volatile boolean preparing;
    private static long lastFailure;

    private ClocheArt() {}

    @SubscribeEvent
    public static void addPack(AddPackFindersEvent event) {
        if (event.getPackType() != PackType.CLIENT_RESOURCES) return;
        prepareArchive();
        PackLocationInfo location = new PackLocationInfo("stellar-cloche-art",
                Component.literal("Garden Cloche art · Immersive Engineering"), PackSource.BUILT_IN, Optional.empty());
        Pack.ResourcesSupplier supplier = new Pack.ResourcesSupplier() {
            @Override
            public PackResources openPrimary(PackLocationInfo info) {
                return new ArtResources(info, Map.of());
            }

            @Override
            public PackResources openFull(PackLocationInfo info, Pack.Metadata metadata) {
                prepareArchive();
                var resources = loaded;
                mounted = !resources.isEmpty();
                return new ArtResources(info, resources);
            }
        };
        Pack pack = Pack.readMetaAndCreate(location, supplier, PackType.CLIENT_RESOURCES,
                new PackSelectionConfig(true, Pack.Position.TOP, true));
        if (pack != null) event.addRepositorySource(packs -> packs.accept(pack));
    }

    static boolean isMounted() {
        return mounted;
    }

    private static synchronized void prepareArchive() {
        if (preparing || !loaded.isEmpty() || lastFailure != 0 && System.nanoTime() - lastFailure < RETRY_DELAY_NANOS) return;
        preparing = true;
        Thread worker = new Thread(() -> {
            try {
                Path cache = ClocheArtArchive.cachePath(FMLPaths.GAMEDIR.get());
                Map<String, byte[]> originals = ClocheArtArchive.prepare(cache, ClocheArtArchive.OFFICIAL_SOURCES);
                Map<ResourceLocation, byte[]> replacements = new HashMap<>();
                originals.forEach((path, data) -> replacements.put(name(path.equals(ITEM_MODEL) ? NATIVE : UPSTREAM, path), data));
                replacements.put(name(NATIVE, "models/block/cloche_base.json"), BASE_MODEL);
                replacements.put(name(NATIVE, "models/block/cloche_chamber.json"), UPPER_MODEL);
                replacements.put(name(NATIVE, "models/block/cloche_cap.json"), UPPER_MODEL);
                replacements.put(HAND_HARDWARE.withPath(path -> "models/" + path + ".json"),
                        utf8(HAND_MODEL.formatted("solid", "glass")));
                replacements.put(HAND_GLASS.withPath(path -> "models/" + path + ".json"),
                        utf8(HAND_MODEL.formatted("translucent", "base")));
                loaded = Map.copyOf(replacements);
                LOGGER.info("Prepared Garden Cloche art in {} (Immersive Engineering, by BluSunrize and contributors)", cache.getParent());
            } catch (IOException | SecurityException e) {
                LOGGER.warn("Garden Cloche original art is unavailable. Resource reload can retry after 30 seconds.", e);
                synchronized (ClocheArt.class) {
                    lastFailure = System.nanoTime();
                }
            } finally {
                synchronized (ClocheArt.class) {
                    preparing = false;
                }
            }
        }, "Stellar Industry Cloche Art");
        worker.setDaemon(true);
        worker.start();
    }

    @EventBusSubscriber(modid = "fractalblock", value = Dist.CLIENT)
    public static final class ClientEvents {
        @SubscribeEvent
        public static void tick(ClientTickEvent.Post event) {
            if (mounted || reloadRequested || loaded.isEmpty()) return;
            Minecraft client = Minecraft.getInstance();
            if (!client.isGameLoadFinished()) return;
            reloadRequested = true;
            client.reloadResourcePacks().whenComplete((unused, failure) -> {
                if (failure != null) LOGGER.warn("Unable to reload the Garden Cloche resource pack", failure);
            });
        }

        @SubscribeEvent
        public static void tooltip(ItemTooltipEvent event) {
            if (isMounted() || !event.getItemStack().is(ClocheContent.ITEM.get())) return;
            String state = preparing || !loaded.isEmpty() ? "loading" : "unavailable";
            event.getToolTip().add(Component.translatable("tooltip.fractalblock.cloche.art_" + state)
                    .withStyle(ChatFormatting.GRAY));
        }
    }

    private static ResourceLocation name(String namespace, String path) {
        return ResourceLocation.fromNamespaceAndPath(namespace, path);
    }

    private static byte[] utf8(String text) {
        return text.getBytes(StandardCharsets.UTF_8);
    }

    private static final class ArtResources extends AbstractPackResources {
        private final Map<ResourceLocation, byte[]> resources;

        ArtResources(PackLocationInfo info, Map<ResourceLocation, byte[]> resources) {
            super(info);
            this.resources = resources;
        }

        @Override
        public IoSupplier<InputStream> getRootResource(String... names) {
            return names.length == 1 && PACK_META.equals(names[0]) ? () -> new ByteArrayInputStream(PACK_METADATA) : null;
        }

        @Override
        public IoSupplier<InputStream> getResource(PackType type, ResourceLocation id) {
            byte[] data = type == PackType.CLIENT_RESOURCES ? resources.get(id) : null;
            return data == null ? null : () -> new ByteArrayInputStream(data);
        }

        @Override
        public void listResources(PackType type, String namespace, String directory, ResourceOutput output) {
            if (type != PackType.CLIENT_RESOURCES) return;
            String prefix = directory.isEmpty() ? "" : directory + "/";
            resources.forEach((id, data) -> {
                if (id.getNamespace().equals(namespace) && id.getPath().startsWith(prefix)) {
                    output.accept(id, () -> new ByteArrayInputStream(data));
                }
            });
        }

        @Override
        public Set<String> getNamespaces(PackType type) {
            return type == PackType.CLIENT_RESOURCES && !resources.isEmpty() ? Set.of(NATIVE, UPSTREAM) : Set.of();
        }

        @Override
        public void close() {}
    }
}
