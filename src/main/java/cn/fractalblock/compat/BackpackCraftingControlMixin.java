package cn.fractalblock.compat;

import cn.stellarindustry.backpack.CraftingQuickMove;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.ResultSlot;
import net.minecraft.world.inventory.Slot;
import net.p3pp3rf1y.sophisticatedbackpacks.client.gui.BackpackScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Pseudo
@Mixin(targets = "net.p3pp3rf1y.sophisticatedcore.client.gui.StorageScreenBase", remap = false)
abstract class BackpackCraftingControlMixin {
    @ModifyVariable(method = "slotClicked", at = @At("HEAD"), argsOnly = true, require = 1)
    private ClickType stellar$quickMoveWithControl(ClickType click, Slot slot, int slotIndex, int button) {
        if (click == ClickType.PICKUP && button == 0 && Screen.hasControlDown()
                && slot instanceof ResultSlot && (Object) this instanceof BackpackScreen backpack
                && backpack.getMenu().getCarried().isEmpty()
                && backpack.getMenu().getSlotUpgradeContainer(slot).orElse(null) instanceof CraftingQuickMove crafting
                && crafting.stellar$isCraftingResult(slot)) {
            return ClickType.QUICK_MOVE;
        }
        return click;
    }
}
