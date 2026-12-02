package cn.stellarindustry.voice;

import de.maxhenkel.voicechat.api.Group.Type;
import de.maxhenkel.voicechat.voice.server.Group;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

public final class PersistentVoiceRooms extends SavedData {
    private static final Factory<PersistentVoiceRooms> FACTORY =
            new Factory<>(PersistentVoiceRooms::new, PersistentVoiceRooms::load);
    private static final Map<String, Type> TYPES = Map.of(
            "NORMAL", Type.NORMAL, "OPEN", Type.OPEN, "ISOLATED", Type.ISOLATED);
    private final Map<UUID, Group> rooms = new LinkedHashMap<>();

    public static PersistentVoiceRooms get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(FACTORY, "stellar_voice_rooms");
    }

    public static Group keepEmpty(Group group) {
        return new Group(group.getId(), group.getName(), group.getPassword(), true, group.isHidden(), group.getType());
    }

    public Collection<Group> groups() {
        return rooms.values();
    }

    public void remember(Group group) {
        rooms.put(group.getId(), group);
        setDirty();
    }

    public void forget(UUID id) {
        if (rooms.remove(id) != null) {
            setDirty();
        }
    }

    private static PersistentVoiceRooms load(CompoundTag tag, HolderLookup.Provider registries) {
        var saved = new PersistentVoiceRooms();
        for (Tag entry : tag.getList("Rooms", Tag.TAG_COMPOUND)) {
            var room = (CompoundTag) entry;
            if (!room.hasUUID("Id") || !room.contains("Name", Tag.TAG_STRING)) {
                continue;
            }
            String password = room.contains("Password", Tag.TAG_STRING) ? room.getString("Password") : null;
            Type type = TYPES.getOrDefault(room.getString("Type"), Type.NORMAL);
            var group = new Group(room.getUUID("Id"), room.getString("Name"), password, true,
                    room.getBoolean("Hidden"), type);
            saved.rooms.put(group.getId(), group);
        }
        return saved;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        var values = new ListTag();
        for (Group group : rooms.values()) {
            var room = new CompoundTag();
            room.putUUID("Id", group.getId());
            room.putString("Name", group.getName());
            room.putString("Type", group.isIsolated() ? "ISOLATED" : group.isOpen() ? "OPEN" : "NORMAL");
            room.putBoolean("Hidden", group.isHidden());
            if (group.getPassword() != null) {
                room.putString("Password", group.getPassword());
            }
            values.add(room);
        }
        tag.put("Rooms", values);
        return tag;
    }
}
