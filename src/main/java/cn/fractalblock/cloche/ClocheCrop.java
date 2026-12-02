package cn.fractalblock.cloche;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Predicate;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.Tags;

public record ClocheCrop(Predicate<ItemStack> soil, boolean lava, int ticks, Item output, int count,
                         boolean spareSeed, Block plant, Visual visual) {
    public enum Visual { STAGE, STEM, TALL, STACKING, STATIC }

    private static final Predicate<ItemStack> DIRT = stack -> stack.is(Items.DIRT) || stack.is(Items.FARMLAND);
    private static final Predicate<ItemStack> SAND = stack -> stack.is(Tags.Items.SANDS);
    private static final Predicate<ItemStack> MUSHROOM_SOIL = stack -> stack.is(Items.MYCELIUM) || stack.is(Items.PODZOL);
    private static final Predicate<ItemStack> COARSE_DIRT = stack -> stack.is(Items.COARSE_DIRT);
    private static final Map<ResourceLocation, Float> SOIL_MULTIPLIERS = Map.of(
            ResourceLocation.parse("farmersdelight:rich_soil"), 1.5f,
            ResourceLocation.parse("mynethersdelight:resurgent_soil"), 2.0f);
    private static final Map<Item, ClocheCrop> CROPS = crops();

    public static ClocheCrop forSeed(ItemStack seed) {
        return CROPS.get(seed.getItem());
    }

    static boolean acceptsSoil(ItemStack soil) {
        return boost(soil) > 1.0f || CROPS.values().stream().anyMatch(crop -> crop.soil.test(soil));
    }

    public float growthMultiplier(ItemStack substrate) {
        float multiplier = boost(substrate);
        return multiplier > 1.0f || soil.test(substrate) ? multiplier : 0.0f;
    }

    private static float boost(ItemStack substrate) {
        return SOIL_MULTIPLIERS.getOrDefault(BuiltInRegistries.ITEM.getKey(substrate.getItem()), 1.0f);
    }

    private static Map<Item, ClocheCrop> crops() {
        Map<Item, ClocheCrop> crops = new HashMap<>();
        crops.put(Items.MELON_SEEDS, new ClocheCrop(DIRT, false, 800, Items.MELON, 1, false, Blocks.MELON_STEM, Visual.STEM));
        crops.put(Items.PUMPKIN_SEEDS, new ClocheCrop(DIRT, false, 800, Items.PUMPKIN, 1, false, Blocks.PUMPKIN_STEM, Visual.STEM));
        crops.put(Items.WHEAT_SEEDS, stage(DIRT, 640, Items.WHEAT, 2, true, Blocks.WHEAT));
        crops.put(Items.BEETROOT_SEEDS, stage(DIRT, 800, Items.BEETROOT, 2, true, Blocks.BEETROOTS));
        crops.put(Items.CARROT, stage(DIRT, 800, Items.CARROT, 2, false, Blocks.CARROTS));
        crops.put(Items.POTATO, stage(DIRT, 800, Items.POTATO, 2, false, Blocks.POTATOES));
        crops.put(Items.NETHER_WART, stage(stack -> stack.is(Items.SOUL_SAND), 800, Items.NETHER_WART, 2, false, Blocks.NETHER_WART));
        crops.put(Items.GLOW_BERRIES, stage(stack -> stack.is(Items.MOSS_BLOCK), 640, Items.GLOW_BERRIES, 1, false, Blocks.CAVE_VINES));
        crops.put(Items.SWEET_BERRIES, stage(DIRT, 560, Items.SWEET_BERRIES, 2, false, Blocks.SWEET_BERRY_BUSH));
        crops.put(Items.TORCHFLOWER_SEEDS, stage(DIRT, 1200, Items.TORCHFLOWER, 1, false, Blocks.TORCHFLOWER_CROP));
        crops.put(Items.PITCHER_POD, new ClocheCrop(DIRT, false, 1200, Items.PITCHER_PLANT, 1, false, Blocks.PITCHER_CROP, Visual.TALL));
        crops.put(Items.CHORUS_FLOWER, new ClocheCrop(stack -> stack.is(Items.END_STONE), false,
                480, Items.CHORUS_FRUIT, 1, false, Blocks.CHORUS_FLOWER, Visual.STATIC));
        crops.put(Items.MOSS_BLOCK, new ClocheCrop(stack -> stack.is(Tags.Items.COBBLESTONES), false,
                1200, Items.MOSS_BLOCK, 1, false, Blocks.MOSS_CARPET, Visual.STATIC));
        crops.put(Items.BLUE_ORCHID, plant(stack -> stack.is(Items.MUD), Items.BLUE_ORCHID, Blocks.BLUE_ORCHID, Visual.STATIC));
        crops.put(Items.WITHER_ROSE, plant(stack -> stack.is(Items.SOUL_SOIL), Items.WITHER_ROSE, Blocks.WITHER_ROSE, Visual.STATIC));
        crops.put(Items.FERN, plant(COARSE_DIRT, Items.FERN, Blocks.FERN, Visual.STATIC));
        crops.put(Items.SHORT_GRASS, plant(COARSE_DIRT, Items.SHORT_GRASS, Blocks.SHORT_GRASS, Visual.STATIC));
        crops.put(Items.BROWN_MUSHROOM, plant(MUSHROOM_SOIL, Items.BROWN_MUSHROOM, Blocks.BROWN_MUSHROOM, Visual.STATIC));
        crops.put(Items.RED_MUSHROOM, plant(MUSHROOM_SOIL, Items.RED_MUSHROOM, Blocks.RED_MUSHROOM, Visual.STATIC));
        crops.put(Items.CRIMSON_FUNGUS, fungus(Items.CRIMSON_FUNGUS, Blocks.CRIMSON_FUNGUS, Items.CRIMSON_NYLIUM));
        crops.put(Items.WARPED_FUNGUS, fungus(Items.WARPED_FUNGUS, Blocks.WARPED_FUNGUS, Items.WARPED_NYLIUM));
        crops.put(Items.BAMBOO, stacking(DIRT, Items.BAMBOO, Blocks.BAMBOO));
        crops.put(Items.CACTUS, stacking(SAND, Items.CACTUS, Blocks.CACTUS));
        crops.put(Items.SUGAR_CANE, stacking(SAND, Items.SUGAR_CANE, Blocks.SUGAR_CANE));
        for (Block shortFlower : new Block[]{Blocks.ALLIUM, Blocks.AZURE_BLUET, Blocks.CORNFLOWER, Blocks.DANDELION,
                Blocks.LILY_OF_THE_VALLEY, Blocks.ORANGE_TULIP, Blocks.OXEYE_DAISY, Blocks.PINK_TULIP, Blocks.POPPY,
                Blocks.RED_TULIP, Blocks.WHITE_TULIP}) {
            crops.put(shortFlower.asItem(), plant(DIRT, shortFlower.asItem(), shortFlower, Visual.STATIC));
        }
        for (Block tallFlower : new Block[]{Blocks.LILAC, Blocks.PEONY, Blocks.ROSE_BUSH, Blocks.SUNFLOWER}) {
            crops.put(tallFlower.asItem(), plant(DIRT, tallFlower.asItem(), tallFlower, Visual.TALL));
        }
        return Map.copyOf(crops);
    }

    private static ClocheCrop stage(Predicate<ItemStack> soil, int ticks, Item output, int count, boolean seed, Block crop) {
        return new ClocheCrop(soil, false, ticks, output, count, seed, crop, Visual.STAGE);
    }

    private static ClocheCrop plant(Predicate<ItemStack> soil, Item output, Block crop, Visual visual) {
        return new ClocheCrop(soil, false, 480, output, 1, false, crop, visual);
    }

    private static ClocheCrop fungus(Item output, Block crop, Item soil) {
        return new ClocheCrop(stack -> stack.is(soil), true, 560, output, 1, false, crop, Visual.STATIC);
    }

    private static ClocheCrop stacking(Predicate<ItemStack> soil, Item output, Block crop) {
        return new ClocheCrop(soil, false, 560, output, 1, false, crop, Visual.STACKING);
    }
}
