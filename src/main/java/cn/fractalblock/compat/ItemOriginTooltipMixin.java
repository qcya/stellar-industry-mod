package cn.fractalblock.compat;

import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.neoforged.fml.ModList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ItemStack.class)
abstract class ItemOriginTooltipMixin {
    @Inject(method = "getTooltipLines", at = @At("RETURN"), order = 1100, require = 1)
    private void stellar$describeItemOrigin(Item.TooltipContext context, Player player, TooltipFlag flag,
                                            CallbackInfoReturnable<List<Component>> callback) {
        ItemStack stack = (ItemStack) (Object) this;
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        String label = switch (id.toString()) {
            case "stellar_threshold:wallpaper", "stellar_threshold:wall_dust_block",
                 "stellar_threshold:pressed_wall", "stellar_threshold:carpet_dust_block",
                 "stellar_threshold:imitation_carpet" -> "tooltip.fractalblock.origin.backrooms";
            case "fractalblock:chaos_shard", "fractalblock:large_chaos_fragment",
                 "fractalblock:medium_chaos_fragment", "fractalblock:small_chaos_fragment",
                 "fractalblock:chaos_crystal", "fractalblock:infused_obsidian",
                 "fractalblock:chiseled_infused_obsidian" -> "tooltip.fractalblock.origin.draconic_evolution";
            default -> null;
        };
        List<Component> lines = callback.getReturnValue();
        if (label == null || lines.size() < 2) return;

        // EMI appends the blue italic mod name. Replace that line in place.
        String packName = ModList.get().getModContainerById("fractalblock").orElseThrow()
                .getModInfo().getDisplayName();
        for (int index = lines.size() - 1; index > 0; index--) {
            Component line = lines.get(index);
            Style style = line.getStyle();
            if (!style.isItalic() || !TextColor.fromLegacyFormat(ChatFormatting.BLUE).equals(style.getColor())) continue;
            String name = line.getString();
            if (name.equals(packName) || name.equals("Stellar Threshold")) {
                lines.set(index, Component.translatable(label).setStyle(style));
                break;
            }
        }
    }
}
