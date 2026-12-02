package cn.fractalblock.compat;

import cn.stellarindustry.backpack.CraftingQuickMove;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.ResultSlot;
import net.p3pp3rf1y.sophisticatedbackpacks.common.gui.BackpackContainer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

@Pseudo
@Mixin(targets = "net.p3pp3rf1y.sophisticatedcore.common.gui.StorageContainerMenuBase", remap = false)
abstract class BackpackCraftingQuickMoveMixin {
    @WrapMethod(method = "doClick", require = 1)
    private void stellar$batchCraft(int slotIndex, int button, ClickType click, Player player, Operation<Void> original) {
        if (click == ClickType.QUICK_MOVE && (Object) this instanceof BackpackContainer backpack
                && slotIndex >= 0 && slotIndex < backpack.getTotalSlotsNumber()
                && backpack.getSlot(slotIndex) instanceof ResultSlot result
                && backpack.getSlotUpgradeContainer(result).orElse(null) instanceof CraftingQuickMove crafting
                && crafting.stellar$isCraftingResult(result)) {
            // Use the upgrade's bounded quick-move loop and its normal ingredient and remainder handling.
            boolean wasActive = crafting.stellar$setBulkRefill(true);
            try {
                original.call(slotIndex, button, click, player);
            } finally {
                crafting.stellar$setBulkRefill(wasActive);
            }
            return;
        }
        original.call(slotIndex, button, click, player);
    }
}
