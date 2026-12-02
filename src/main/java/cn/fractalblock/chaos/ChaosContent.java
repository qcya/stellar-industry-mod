package cn.fractalblock.chaos;

import com.mojang.serialization.Codec;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

public final class ChaosContent {
    public static final String MOD_ID = "fractalblock";
    private static final ResourceKey<CreativeModeTab> MAIN_TAB = ResourceKey.create(
        Registries.CREATIVE_MODE_TAB, ResourceLocation.fromNamespaceAndPath("xinghai_industry", "main"));

    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MOD_ID);
    private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, MOD_ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, MOD_ID);
    private static final DeferredRegister<Feature<?>> FEATURES = DeferredRegister.create(Registries.FEATURE, MOD_ID);
    private static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, "stellar_chaos");
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
        DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, MOD_ID);

    public static final DeferredBlock<ChaosCoreBlock> CORE = BLOCKS.register("chaos_crystal",
        () -> new ChaosCoreBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_RED)
            .sound(SoundType.AMETHYST_CLUSTER).strength(23, 3_600_000).requiresCorrectToolForDrops()
            .pushReaction(PushReaction.BLOCK).lightLevel(state -> 12).noOcclusion()));
    public static final DeferredBlock<Block> INFUSED_OBSIDIAN = BLOCKS.registerSimpleBlock("infused_obsidian",
        BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).sound(SoundType.STONE)
            .strength(65, 2_400).requiresCorrectToolForDrops());
    public static final DeferredBlock<Block> CHISELED_INFUSED_OBSIDIAN = BLOCKS.registerSimpleBlock("chiseled_infused_obsidian",
        BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).sound(SoundType.STONE)
            .strength(65, 2_400).requiresCorrectToolForDrops());
    private static final DeferredItem<ChaosCoreBlock.CrystalItem> CORE_ITEM = ITEMS.registerItem("chaos_crystal",
        properties -> new ChaosCoreBlock.CrystalItem(CORE.get(), properties, false));
    public static final DeferredItem<Item> DANGEROUS_CORE_ITEM = ITEMS.registerItem("chaos_crystal_dangerous",
        properties -> new ChaosCoreBlock.CrystalItem(CORE.get(), properties, true));
    private static final DeferredItem<?> INFUSED_ITEM = ITEMS.registerSimpleBlockItem(INFUSED_OBSIDIAN);
    // Preserve the registry ID for inventories and End chunks saved by v1.2.9.
    private static final DeferredItem<?> LEGACY_CHISELED_ITEM = ITEMS.registerSimpleBlockItem(CHISELED_INFUSED_OBSIDIAN);
    public static final DeferredItem<Item> SHARD = ITEMS.registerSimpleItem("chaos_shard", new Item.Properties().rarity(Rarity.EPIC));
    public static final DeferredItem<Item> LARGE_FRAGMENT =
        ITEMS.registerSimpleItem("large_chaos_fragment", new Item.Properties().rarity(Rarity.RARE));
    public static final DeferredItem<Item> MEDIUM_FRAGMENT =
        ITEMS.registerSimpleItem("medium_chaos_fragment", new Item.Properties().rarity(Rarity.RARE));
    public static final DeferredItem<Item> SMALL_FRAGMENT =
        ITEMS.registerSimpleItem("small_chaos_fragment", new Item.Properties().rarity(Rarity.RARE));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ChaosCoreBlock.Anchor>> CORE_ANCHOR = BLOCK_ENTITIES.register("chaos_crystal",
        () -> BlockEntityType.Builder.of(ChaosCoreBlock.Anchor::new, CORE.get()).build(null));

    public static final DeferredHolder<EntityType<?>, EntityType<ChaosGuardian>> GUARDIAN = ENTITIES.register("chaos_guardian",
        () -> EntityType.Builder.of(ChaosGuardian::new, MobCategory.MONSTER)
            .sized(8.5f, 3.6f).fireImmune().clientTrackingRange(14).updateInterval(2).build("fractalblock:chaos_guardian"));
    public static final DeferredHolder<EntityType<?>, EntityType<ChaosGuardCrystal>> GUARD_CRYSTAL =
        ENTITIES.register("chaos_guardian_crystal", () -> EntityType.Builder.<ChaosGuardCrystal>of(ChaosGuardCrystal::new, MobCategory.MISC)
            .sized(2.15f, 2.55f).fireImmune().clientTrackingRange(12).updateInterval(10).build("fractalblock:chaos_guardian_crystal"));
    private static final DeferredItem<ChaosTestEntityItem> GUARDIAN_TEST =
        ITEMS.registerItem("chaos_guardian_test", properties -> new ChaosTestEntityItem(properties, GUARDIAN));
    private static final DeferredItem<ChaosTestEntityItem> CRYSTAL_TEST =
        ITEMS.registerItem("chaos_crystal_test", properties -> new ChaosTestEntityItem(properties, GUARD_CRYSTAL));
    private static final DeferredHolder<Feature<?>, ChaosIslandFeature> ISLAND_FEATURE =
        FEATURES.register("chaos_island", ChaosIslandFeature::new);
    static final DeferredHolder<AttachmentType<?>, AttachmentType<Boolean>> CLEARED =
        ATTACHMENTS.register("chaos_island_cleared", () -> AttachmentType.builder(() -> false).serialize(Codec.BOOL).build());
    static final DeferredHolder<SoundEvent, SoundEvent> CHAMBER_AMBIENT = sound("chaos_chamber_ambient");
    static final DeferredHolder<SoundEvent, SoundEvent> GUARDIAN_THONK = sound("guardian_thonk");
    static final DeferredHolder<SoundEvent, SoundEvent> SHIELD_STRIKE = sound("shield_strike");
    static final ResourceKey<DamageType> IMPLOSION_DAMAGE = ResourceKey.create(Registries.DAMAGE_TYPE, id("chaos_implosion"));

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        ENTITIES.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        FEATURES.register(modBus);
        SOUNDS.register(modBus);
        ATTACHMENTS.register(modBus);
        modBus.addListener(ChaosContent::attributes);
        modBus.addListener(ChaosContent::creativeTab);
        NeoForge.EVENT_BUS.addListener(ChaosIslands::onLevelLoad);
        NeoForge.EVENT_BUS.addListener(ChaosIslands::onLevelUnload);
        NeoForge.EVENT_BUS.addListener(ChaosIslands::onChunkLoad);
        NeoForge.EVENT_BUS.addListener(ChaosIslands::onLevelTick);
        NeoForge.EVENT_BUS.addListener(ChaosIslands::onEntityJoin);
        NeoForge.EVENT_BUS.addListener(ChaosCoreBlock::protectBreak);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, ChaosCombat::defend);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, ChaosCoreBlock::protectHandPickup);
        if (ModList.get().isLoaded("mekanism")) ChaosCardboard.register();
    }

    private static void attributes(EntityAttributeCreationEvent event) {
        event.put(GUARDIAN.get(), ChaosGuardian.attributes().build());
    }

    private static void creativeTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey().equals(MAIN_TAB)) {
            event.accept(GUARDIAN_TEST);
            event.accept(CRYSTAL_TEST);
            event.accept(CORE_ITEM);
            event.accept(DANGEROUS_CORE_ITEM);
            event.accept(SHARD);
            event.accept(LARGE_FRAGMENT);
            event.accept(MEDIUM_FRAGMENT);
            event.accept(SMALL_FRAGMENT);
            event.accept(INFUSED_ITEM);
        }
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }

    private static DeferredHolder<SoundEvent, SoundEvent> sound(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(
            ResourceLocation.fromNamespaceAndPath("stellar_chaos", name)));
    }

    private ChaosContent() {}
}
