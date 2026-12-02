package cn.fractalblock.compat;

import cn.stellarindustry.backpack.CraftingQuickMove;
import net.minecraft.world.inventory.ResultSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "net.p3pp3rf1y.sophisticatedcore.upgrades.crafting.CraftingUpgradeContainer", remap = false)
abstract class BackpackCraftingRefillMixin implements CraftingQuickMove {
    @Shadow @Final private ResultSlot craftingResultSlot;
    @Unique private boolean stellar$bulkRefill;

    @Override
    public boolean stellar$isCraftingResult(Slot slot) {
        return slot == craftingResultSlot;
    }

    @Override
    public boolean stellar$setBulkRefill(boolean active) {
        boolean wasActive = stellar$bulkRefill;
        stellar$bulkRefill = active;
        return wasActive;
    }

    @Inject(method = "shouldRefillCraftingGrid", at = @At("HEAD"), cancellable = true, require = 1)
    private void stellar$refillDuringBulkCraft(CallbackInfoReturnable<Boolean> callback) {
        if (stellar$bulkRefill) {
            callback.setReturnValue(true);
        }
    }

    @Inject(method = "getRepeatedQuickMoveLimit", at = @At("HEAD"), cancellable = true, require = 1)
    private void stellar$allowUnstackableOutput(Slot slot, ItemStack result, CallbackInfoReturnable<Integer> callback) {
        if (stellar$bulkRefill && slot == craftingResultSlot) {
            // The loop counts recipes, not the number of items that fit in one output stack.
            callback.setReturnValue(64);
        }
    }
}
