package cn.fractalblock.cloche;

import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.items.SlotItemHandler;

public final class ClocheMenu extends AbstractContainerMenu {
    public static final int MACHINE_SLOT_COUNT = ClocheEntity.INPUT_SLOTS + ClocheEntity.SLOTS - ClocheEntity.FIRST_OUTPUT;
    private static final int HOTBAR_START = MACHINE_SLOT_COUNT + 27;
    private static final int PLAYER_END = HOTBAR_START + 9;
    private static final ClocheEntity.Status[] STATUSES = ClocheEntity.Status.values();
    private static final int DATA_COUNT = 5;
    private final ClocheEntity cloche;
    private final ContainerData data;

    public ClocheMenu(int id, Inventory playerInventory) {
        this(id, playerInventory, null, new ItemStackHandler(ClocheEntity.SLOTS));
    }

    ClocheMenu(int id, Inventory playerInventory, ClocheEntity cloche, ItemStackHandler items) {
        super(ClocheContent.MENU.get(), id);
        this.cloche = cloche;
        data = cloche == null ? new SimpleContainerData(DATA_COUNT) : new ContainerData() {
            @Override
            public int get(int index) {
                return switch (index) {
                    case 0 -> cloche.storedEnergy();
                    case 1 -> cloche.tank().getFluidAmount();
                    case 2 -> cloche.tank().getFluid().is(Fluids.LAVA) ? 1 : 0;
                    case 3 -> Math.round(100 * cloche.growthProgress());
                    case 4 -> cloche.status().ordinal();
                    default -> throw new IndexOutOfBoundsException(index);
                };
            }

            @Override
            public void set(int index, int value) {}

            @Override
            public int getCount() {
                return DATA_COUNT;
            }
        };
        addDataSlots(data);

        addSlot(machineSlot(items, ClocheEntity.SOIL, 62, 54));
        addSlot(machineSlot(items, ClocheEntity.SEED, 62, 34));
        for (int slot = ClocheEntity.FIRST_OUTPUT; slot < ClocheEntity.SLOTS; slot++) {
            int index = slot - ClocheEntity.FIRST_OUTPUT;
            addSlot(machineSlot(items, slot, 116 + index % 2 * 18, 34 + index / 2 * 18));
        }
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(playerInventory, col + row * 9 + 9, 8 + col * 18, 85 + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) addSlot(new Slot(playerInventory, col, 8 + col * 18, 143));
    }

    private Slot machineSlot(ItemStackHandler items, int slot, int x, int y) {
        return new SlotItemHandler(items, slot, x, y) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return ClocheEntity.validInput(slot, stack);
            }

            @Override
            public int getMaxStackSize() {
                return slot < ClocheEntity.INPUT_SLOTS ? 1 : super.getMaxStackSize();
            }

            @Override
            public void setChanged() {
                super.setChanged();
                if (cloche != null) cloche.setChanged();
            }
        };
    }

    @Override
    public boolean stillValid(Player player) {
        return cloche == null || !cloche.isRemoved()
                && cloche.getLevel() == player.level() && player.canInteractWithBlock(cloche.getBlockPos(), 4.0);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        ItemStack previous = stack.copy();
        if (index < MACHINE_SLOT_COUNT) {
            if (!moveItemStackTo(stack, MACHINE_SLOT_COUNT, PLAYER_END, true)) return ItemStack.EMPTY;
        } else if (!moveItemStackTo(stack, 0, ClocheEntity.INPUT_SLOTS, false)) {
            boolean moved = index < HOTBAR_START ? moveItemStackTo(stack, HOTBAR_START, PLAYER_END, false)
                    : moveItemStackTo(stack, MACHINE_SLOT_COUNT, HOTBAR_START, false);
            if (!moved) return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        slot.onTake(player, stack);
        return previous;
    }

    public int energy() { return data.get(0); }
    public int fluid() { return data.get(1); }
    public boolean lava() { return data.get(2) == 1; }
    public int progress() { return data.get(3); }
    public ClocheEntity.Status status() { return STATUSES[data.get(4)]; }
}
