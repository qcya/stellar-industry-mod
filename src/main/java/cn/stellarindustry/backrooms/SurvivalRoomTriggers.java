package cn.stellarindustry.backrooms;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.CommandBlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

@EventBusSubscriber(modid = "fractalblock")
public final class SurvivalRoomTriggers {
    private static final ResourceLocation NOWHERE = ResourceLocation.fromNamespaceAndPath("backrooms", "nowhere");
    private static final int CHUNKS_PER_TICK = 8;
    private static final Map<ServerLevel, LinkedHashSet<ChunkPos>> PENDING = new WeakHashMap<>();
    private static final Set<String> FUNCTIONS = Set.of(
            "room_node_generation", "common_loot", "common_loot_infinite", "rare_loot",
            "spawner_spider", "spawner_cavespider", "spawner_husk", "spawner_creeper",
            "spawner_slime", "ravager", "warden", "weird_chair", "circuit_breaker");
    private static final Set<String> REPAIRS = Set.of(
            "execute if score generation generation matches 1 run setblock ~ ~ ~ air",
            "execute if block ~ ~ ~2 minecraft:air run setblock ~ ~ ~2 kubejs:carpet",
            "execute if block ~ ~ ~-2 minecraft:air run setblock ~ ~ ~-2 kubejs:carpet");
    private static final Map<String, String> ENVIRONMENT = Map.of(
            "particle minecraft:dripping_water ~-2 ~ ~2 2 2 2 0.1 1 force", "stellar_drip",
            "playsound minecraft:custom.beep2 master @a ~ ~-4 ~ 1 1", "stellar_room_beep",
            "execute as @a[distance=..4,gamemode=!creative,gamemode=!spectator] at @s run tp @s ~ ~12 ~",
            "stellar_ender_drain");

    private SurvivalRoomTriggers() {}

    public static boolean isSurvivalRoom(ServerLevel level) {
        return level.dimension().location().equals(NOWHERE);
    }

    @SubscribeEvent
    public static void loadChunk(ChunkEvent.Load event) {
        if (event.getLevel() instanceof ServerLevel level && isSurvivalRoom(level)
                && event.getChunk() instanceof LevelChunk chunk && !chunk.getBlockEntitiesPos().isEmpty()) {
            enqueue(level, chunk.getPos());
        }
    }

    public static void placedTemplate(ServerLevel level, BoundingBox box) {
        synchronized (PENDING) {
            var pending = PENDING.computeIfAbsent(level, ignored -> new LinkedHashSet<>());
            for (int x = box.minX() >> 4; x <= box.maxX() >> 4; x++) {
                for (int z = box.minZ() >> 4; z <= box.maxZ() >> 4; z++) {
                    pending.add(new ChunkPos(x, z));
                }
            }
        }
    }

    private static void enqueue(ServerLevel level, ChunkPos pos) {
        synchronized (PENDING) {
            PENDING.computeIfAbsent(level, ignored -> new LinkedHashSet<>()).add(pos);
        }
    }

    @SubscribeEvent
    public static void afterLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !isSurvivalRoom(level)) {
            return;
        }
        var batch = new ArrayList<ChunkPos>(CHUNKS_PER_TICK);
        synchronized (PENDING) {
            var pending = PENDING.get(level);
            if (pending != null) {
                var iterator = pending.iterator();
                while (iterator.hasNext() && batch.size() < CHUNKS_PER_TICK) {
                    batch.add(iterator.next());
                    iterator.remove();
                }
            }
        }
        for (ChunkPos pos : batch) {
            LevelChunk chunk = level.getChunkSource().getChunkNow(pos.x, pos.z);
            if (chunk != null) {
                for (BlockPos block : new ArrayList<>(chunk.getBlockEntitiesPos())) {
                    if (chunk.getBlockEntity(block) instanceof CommandBlockEntity commandBlock) {
                        convert(level, block, commandBlock);
                    }
                }
            }
        }
        long time = level.getGameTime();
        if (time % 10 == 0 && !level.players().isEmpty()) {
            run(level, Vec3.ZERO, "execute as @e[type=minecraft:marker,tag=stellar_drip] at @s"
                    + " if entity @a[distance=..32] run particle minecraft:dripping_water ~-2 ~ ~2 2 2 2 0.1 1 force");
            run(level, Vec3.ZERO, "execute as @e[type=minecraft:marker,tag=stellar_ender_drain] at @s"
                    + " as @a[distance=..4,gamemode=!creative,gamemode=!spectator] at @s run tp @s ~ ~12 ~");
            if (time % 80 == 0) {
                run(level, Vec3.ZERO, "execute as @e[type=minecraft:marker,tag=stellar_room_beep] at @s"
                        + " run playsound minecraft:custom.beep2 master @a[distance=..24] ~ ~-4 ~ 1 1");
            }
        }
    }

    private static void convert(ServerLevel level, BlockPos pos, CommandBlockEntity block) {
        String command = block.getCommandBlock().getCommand();
        if (command.startsWith("/")) {
            command = command.substring(1);
        }
        Vec3 origin = Vec3.atLowerCornerOf(pos);
        String prefix = "function backrooms:";
        if (command.startsWith(prefix) && FUNCTIONS.contains(command.substring(prefix.length()))) {
            run(level, origin, command);
        } else if (REPAIRS.contains(command)) {
            run(level, origin, command);
        } else if (ENVIRONMENT.containsKey(command)) {
            run(level, origin, "summon minecraft:marker ~ ~ ~ {Tags:[\"" + ENVIRONMENT.get(command) + "\"]}");
        } else {
            return;
        }
        if (level.getBlockEntity(pos) == block) {
            level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
        }
    }

    private static void run(ServerLevel level, Vec3 pos, String command) {
        var server = level.getServer();
        var source = server.createCommandSourceStack().withLevel(level).withPosition(pos).withSuppressedOutput();
        server.getCommands().performPrefixedCommand(source, command);
    }
}
