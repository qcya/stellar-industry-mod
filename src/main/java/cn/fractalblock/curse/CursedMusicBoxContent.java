package cn.fractalblock.curse;

import cn.fractalblock.FractalMod;
import com.mojang.brigadier.CommandDispatcher;
import java.util.List;
import java.util.UUID;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomModelData;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class CursedMusicBoxContent {
    private static final String ASSETS = "stellar_curse";
    private static final String BINDING = "stellar_music_box";
    private static final CustomModelData OPEN = new CustomModelData(1);
    private static final int LORE_COLOR = 0x9C9C9C;
    private static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, ASSETS);
    public static final DeferredHolder<SoundEvent, SoundEvent> TRACK = sound("cursed_music_box");
    public static final DeferredHolder<SoundEvent, SoundEvent> RINGING = sound("ringing");
    public static final DeferredItem<Item> BOX = FractalMod.ITEMS.register("cursed_music_box",
        () -> new CursedMusicBoxItem(new Item.Properties().stacksTo(1)));

    public static void register(IEventBus bus) {
        SOUNDS.register(bus);
        CursedMusicBoxNetwork.register(bus);
        NeoForge.EVENT_BUS.addListener(CursedMusicBoxContent::registerCommands);
    }

    private static DeferredHolder<SoundEvent, SoundEvent> sound(String path) {
        return SOUNDS.register(path, () -> SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(ASSETS, path)));
    }

    private static void registerCommands(RegisterCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> dispatcher = event.getDispatcher();
        dispatcher.register(Commands.literal("cursed_music_box")
            .requires(source -> source.hasPermission(2))
            .then(Commands.literal("stop").then(Commands.argument("players", EntityArgument.players())
                .executes(context -> {
                    int stopped = 0;
                    for (ServerPlayer player : EntityArgument.getPlayers(context, "players")) {
                        if (CursedMusicBoxCurse.stop(player)) {
                            stopped++;
                        }
                    }
                    if (stopped == 0) {
                        context.getSource().sendFailure(Component.translatable("command.stellar_curse.stop.none"));
                        return 0;
                    }
                    Component message = Component.translatable("command.stellar_curse.stop.success", stopped);
                    context.getSource().sendSuccess(() -> message, true);
                    return stopped;
                }))));
    }

    static void closeAfterCurse(ServerPlayer player) {
        CursedMusicBoxCurse.clearBinding(player);
        var inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (stack.is(BOX.get())) refreshLid(stack, player.serverLevel(), player);
        }
    }

    private static boolean isOpen(ItemStack stack) {
        return OPEN.equals(stack.get(DataComponents.CUSTOM_MODEL_DATA));
    }

    private static void refreshLid(ItemStack stack, ServerLevel level, Entity holder) {
        if (!isOpen(stack)) return;
        var data = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        var binding = data.copyTag().getCompound(BINDING);
        if (binding.hasUUID("Owner") && binding.hasUUID("Session")) {
            if (CursedMusicBoxBindings.isActive(level.getServer(), binding.getUUID("Owner"), binding.getUUID("Session"))) return;
        } else if (holder instanceof ServerPlayer player && CursedMusicBoxCurse.remainingTicks(player) > 0) {
            return;
        }
        stack.remove(DataComponents.CUSTOM_MODEL_DATA);
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.remove(BINDING));
    }

    private static final class CursedMusicBoxItem extends Item {

        CursedMusicBoxItem(Properties properties) {
            super(properties);
        }

        @Override
        public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            ItemStack stack = player.getItemInHand(hand);
            if (level instanceof ServerLevel serverLevel) refreshLid(stack, serverLevel, player);
            if (isOpen(stack)) {
                return InteractionResultHolder.pass(stack);
            }
            if (player instanceof ServerPlayer serverPlayer) {
                if (!CursedMusicBoxCurse.activate(serverPlayer)) return InteractionResultHolder.fail(stack);
                UUID session = UUID.randomUUID();
                CompoundTag binding = new CompoundTag();
                binding.putUUID("Owner", player.getUUID());
                binding.putUUID("Session", session);
                CursedMusicBoxCurse.bindBox(serverPlayer, session);
                CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.put(BINDING, binding));
                stack.set(DataComponents.CUSTOM_MODEL_DATA, OPEN);
                CursedMusicBoxNetwork.sync(serverPlayer);
            }
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
        }

        @Override
        public void inventoryTick(ItemStack stack, Level level, Entity holder, int slot, boolean selected) {
            if (level instanceof ServerLevel serverLevel) refreshLid(stack, serverLevel, holder);
        }

        @Override
        public boolean onEntityItemUpdate(ItemStack stack, ItemEntity entity) {
            if (isOpen(stack) && entity.level() instanceof ServerLevel level) {
                ItemStack updated = stack.copy();
                refreshLid(updated, level, entity);
                if (!isOpen(updated)) entity.setItem(updated);
            }
            return false;
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
            tooltip.add(Component.translatable("item.stellar_curse.cursed_music_box.lore")
                .withStyle(style -> style.withColor(LORE_COLOR)));
        }
    }

    private CursedMusicBoxContent() {}
}
