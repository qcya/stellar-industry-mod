package cn.fractalblock.curse;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;

final class CursedMusicBoxBindings extends SavedData {
    private static final Factory<CursedMusicBoxBindings> FACTORY =
        new Factory<>(CursedMusicBoxBindings::new, CursedMusicBoxBindings::load);
    private final Map<UUID, UUID> sessions = new HashMap<>();

    static boolean isActive(MinecraftServer server, UUID owner, UUID session) {
        return session.equals(get(server).sessions.get(owner));
    }

    static void update(ServerPlayer player, UUID session) {
        var bindings = get(player.server);
        var owner = player.getUUID();
        UUID previous = session == null ? bindings.sessions.remove(owner) : bindings.sessions.put(owner, session);
        if (!Objects.equals(previous, session)) bindings.setDirty();
    }

    private static CursedMusicBoxBindings get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(FACTORY, "stellar_cursed_music_boxes");
    }

    private static CursedMusicBoxBindings load(CompoundTag tag, HolderLookup.Provider registries) {
        var bindings = new CursedMusicBoxBindings();
        for (Tag entry : tag.getList("Sessions", Tag.TAG_COMPOUND)) {
            var binding = (CompoundTag) entry;
            if (binding.hasUUID("Owner") && binding.hasUUID("Session")) {
                bindings.sessions.put(binding.getUUID("Owner"), binding.getUUID("Session"));
            }
        }
        return bindings;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        var values = new ListTag();
        sessions.forEach((owner, session) -> {
            var binding = new CompoundTag();
            binding.putUUID("Owner", owner);
            binding.putUUID("Session", session);
            values.add(binding);
        });
        tag.put("Sessions", values);
        return tag;
    }
}
