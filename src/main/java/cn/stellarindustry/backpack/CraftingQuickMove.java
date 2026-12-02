package cn.stellarindustry.backpack;

import net.minecraft.world.inventory.Slot;

public interface CraftingQuickMove {
    boolean stellar$isCraftingResult(Slot slot);

    boolean stellar$setBulkRefill(boolean active);
}
