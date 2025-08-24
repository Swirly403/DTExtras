package net.swirly.dtessentialsnf.lives;

import it.unimi.dsi.fastutil.objects.Object2IntMap;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.UUID;

public class LivesSavedData extends SavedData {
    public static final String DATA_NAME = "dt_lives";

    private final Object2IntMap<UUID> lives = new Object2IntOpenHashMap<>();

    public LivesSavedData() {}

    // --- Persistence (MC 1.21 / NeoForge 21) ---
    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider provider) {
        ListTag list = new ListTag();
        for (Object2IntMap.Entry<UUID> e : lives.object2IntEntrySet()) {
            CompoundTag entry = new CompoundTag();
            entry.putUUID("id", e.getKey());
            entry.putInt("lives", e.getIntValue());
            list.add(entry);
        }
        tag.put("entries", list);
        return tag;
    }

    public static LivesSavedData load(CompoundTag tag, HolderLookup.Provider provider) {
        LivesSavedData data = new LivesSavedData();
        if (tag.contains("entries")) {
            ListTag list = tag.getList("entries", CompoundTag.TAG_COMPOUND);
            for (int i = 0; i < list.size(); i++) {
                CompoundTag entry = list.getCompound(i);
                if (entry.contains("id") && entry.contains("lives")) {
                    UUID id = entry.getUUID("id");
                    int value = entry.getInt("lives");
                    data.lives.put(id, value);
                }
            }
        }
        return data;
    }

    public static LivesSavedData get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(LivesSavedData::new, LivesSavedData::load),
                DATA_NAME
        );
    }

    // --- Convenience ---
    public static LivesSavedData getFor(ServerPlayer player) {
        return get(player.serverLevel());
    }

    public boolean contains(UUID id) {
        return lives.containsKey(id);
    }

    public int getLives(UUID id) {
        return lives.getOrDefault(id, 0);
    }

    public void setLives(UUID id, int value) {
        lives.put(id, value);
        setDirty();
    }

    public void addLives(UUID id, int delta) {
        setLives(id, getLives(id) + delta);
    }
}
