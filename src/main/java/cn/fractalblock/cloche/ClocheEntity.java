package cn.fractalblock.cloche;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.util.Mth;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.items.wrapper.RangedWrapper;

public final class ClocheEntity extends BlockEntity implements MenuProvider {
    public static final int TANK_CAPACITY = 10_000;
    public static final int ENERGY_CAPACITY = 16_000;
    public static final int ENERGY_PER_TICK = 8;
    private static final int FLUID_PER_BATCH = 250;
    private static final int BATCH_TICKS = 6_000;
    static final int SOIL = 0;
    static final int SEED = 1;
    static final int INPUT_SLOTS = 2;
    // Keep the old fertilizer index reserved so existing output slots decode in place.
    private static final int LEGACY_FERTILIZER = 2;
    static final int FIRST_OUTPUT = 3;
    static final int SLOTS = 7;

    public enum Status {
        EMPTY("empty"), SOIL("soil"), FLUID("fluid"), ENERGY("energy"), FULL("full"), GROWING("ready");

        private final String key;

        Status(String key) {
            this.key = key;
        }

        public Component label() {
            return Component.translatable("screen.fractalblock.cloche." + key);
        }
    }

    private final NonNullList<ItemStack> contents = NonNullList.withSize(SLOTS, ItemStack.EMPTY);
    private final ItemStackHandler items = new ItemStackHandler(contents) {
        @Override
        public int getSlotLimit(int slot) {
            return slot < INPUT_SLOTS ? 1 : super.getSlotLimit(slot);
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return validInput(slot, stack);
        }

        @Override
        protected void onContentsChanged(int slot) {
            if (slot < INPUT_SLOTS) {
                growth = 0;
                syncPlant();
            }
            setChanged();
        }
    };
    private final IItemHandler inputs = new RangedWrapper(items, 0, INPUT_SLOTS) {
        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            return ItemStack.EMPTY;
        }
    };
    private final IItemHandler outputs = new RangedWrapper(items, FIRST_OUTPUT, SLOTS);
    private final FluidTank tank = new FluidTank(TANK_CAPACITY, stack -> stack.is(Fluids.WATER) || stack.is(Fluids.LAVA)) {
        @Override
        protected void onContentsChanged() {
            setChanged();
        }
    };
    private final IEnergyStorage energyInput = new IEnergyStorage() {
        @Override
        public int receiveEnergy(int maximum, boolean simulate) {
            int received = Math.max(0, Math.min(Math.min(256, maximum), ENERGY_CAPACITY - energy));
            if (!simulate && received > 0) {
                energy += received;
                setChanged();
            }
            return received;
        }

        @Override
        public int extractEnergy(int maximum, boolean simulate) {
            return 0;
        }

        @Override
        public int getEnergyStored() {
            return energy;
        }

        @Override
        public int getMaxEnergyStored() {
            return ENERGY_CAPACITY;
        }

        @Override
        public boolean canExtract() {
            return false;
        }

        @Override
        public boolean canReceive() {
            return true;
        }
    };

    private int height;
    private int energy;
    private int fluidTicks;
    private boolean batchLava;
    private float growth;
    private Status status = Status.EMPTY;
    private ItemStack renderSeed = ItemStack.EMPTY;
    private ItemStack renderSoil = ItemStack.EMPTY;
    private float renderGrowth;

    public ClocheEntity(BlockPos pos, BlockState state) {
        super(ClocheContent.ENTITY.get(), pos, state);
        height = !state.getValue(ClocheBlock.UPPER) ? 0 : state.getValue(ClocheBlock.CAP) ? 2 : 1;
    }

    public int height() {
        return getBlockState().getValue(ClocheBlock.CAP) ? 2 : height;
    }

    public ClocheEntity master() {
        int segment = height();
        if (segment == 0) return this;
        if (level != null && level.getBlockEntity(worldPosition.below(segment)) instanceof ClocheEntity base
                && base.height == 0 && base.facing() == facing()) return base;
        return null;
    }

    public Direction facing() {
        return getBlockState().getValue(ClocheBlock.FACING);
    }

    NonNullList<ItemStack> contents() {
        return contents;
    }

    public FluidTank tank() {
        return tank;
    }

    public ItemStack item(int slot) {
        return contents.get(slot);
    }

    public int storedEnergy() {
        return energy;
    }

    public Status status() {
        return status;
    }

    public float growthProgress() {
        ClocheCrop crop = ClocheCrop.forSeed(item(SEED));
        return crop == null ? 0 : Mth.clamp(growth / crop.ticks(), 0, 1);
    }

    public ItemStack renderSeed() {
        return renderSeed;
    }

    public ItemStack renderSoil() {
        return renderSoil;
    }

    public float renderGrowth() {
        return renderGrowth;
    }

    static boolean validInput(int slot, ItemStack stack) {
        return switch (slot) {
            case SOIL -> ClocheCrop.acceptsSoil(stack);
            case SEED -> ClocheCrop.forSeed(stack) != null;
            default -> false;
        };
    }

    IItemHandler itemPort(Direction side) {
        if (height == 0 && (side == null || side.getAxis() != facing().getClockWise().getAxis())) return inputs;
        if (height == 1 && side == facing().getOpposite()) {
            ClocheEntity master = master();
            return master == null ? null : master.outputs;
        }
        return null;
    }

    IFluidHandler fluidPort(Direction side) {
        return height == 0 && (side == null || side.getAxis() != facing().getClockWise().getAxis()) ? tank : null;
    }

    IEnergyStorage energyPort(Direction side) {
        if (height == 0 && (side == null || side.getAxis() == facing().getClockWise().getAxis())) return energyInput;
        if (height == 2 && side == Direction.UP) {
            ClocheEntity master = master();
            return master == null ? null : master.energyInput;
        }
        return null;
    }

    static void tick(Level level, BlockPos pos, BlockState state, ClocheEntity cloche) {
        if (cloche.height > 0) {
            // Old chunks used the same block state for both upper sections and kept their heights in NBT.
            if (cloche.height == 2 && !state.getValue(ClocheBlock.CAP)) {
                level.setBlock(pos, state.setValue(ClocheBlock.CAP, true), Block.UPDATE_ALL);
            }
            return;
        }
        if ((level.getGameTime() & 7) == 0) {
            cloche.pushOutputs();
            cloche.recoverLegacyFertilizer();
        }
        Status previous = cloche.status;
        cloche.status = cloche.advanceCrop();
        if (previous != cloche.status || cloche.status == Status.GROWING
                && (level.getGameTime() & 15) == ((pos.getX() ^ pos.getZ()) & 15)) {
            cloche.syncPlant();
        }
    }

    private Status advanceCrop() {
        ItemStack seed = item(SEED);
        ClocheCrop crop = ClocheCrop.forSeed(seed);
        if (crop == null) return Status.EMPTY;
        float multiplier = crop.growthMultiplier(item(SOIL));
        if (multiplier == 0.0f) return Status.SOIL;
        if (growth >= crop.ticks()) {
            if (!storeHarvest(crop, seed)) return Status.FULL;
            // Keep fractional progress from the last growth tick for the next harvest.
            growth = Math.min(growth - crop.ticks(), multiplier);
            syncPlant();
        }
        if (energy < ENERGY_PER_TICK) return Status.ENERGY;
        if (fluidTicks == 0 || batchLava != crop.lava()) {
            if (tank.getFluidAmount() < FLUID_PER_BATCH
                    || !tank.getFluid().is(crop.lava() ? Fluids.LAVA : Fluids.WATER)) return Status.FLUID;
            tank.drain(FLUID_PER_BATCH, IFluidHandler.FluidAction.EXECUTE);
            fluidTicks = BATCH_TICKS;
            batchLava = crop.lava();
        }
        energy -= ENERGY_PER_TICK;
        fluidTicks--;
        growth += multiplier;
        setChanged();
        return Status.GROWING;
    }

    private boolean storeHarvest(ClocheCrop crop, ItemStack seed) {
        ItemStack[] planned = copyOutputs();
        if (!planInsertion(planned, new ItemStack(crop.output(), crop.count()))) return false;
        if (crop.spareSeed()) {
            ItemStack[] withSeed = new ItemStack[planned.length];
            for (int i = 0; i < planned.length; i++) withSeed[i] = planned[i].copy();
            if (!planInsertion(withSeed, seed.copyWithCount(1))) return false;
            if (level.random.nextFloat() < 0.25f) planned = withSeed;
        }
        writeOutputs(planned);
        return true;
    }

    private void recoverLegacyFertilizer() {
        ItemStack legacy = item(LEGACY_FERTILIZER);
        if (legacy.isEmpty()) return;
        ItemStack[] planned = copyOutputs();
        if (!planInsertion(planned, legacy)) return;
        contents.set(LEGACY_FERTILIZER, ItemStack.EMPTY);
        writeOutputs(planned);
    }

    private ItemStack[] copyOutputs() {
        ItemStack[] copy = new ItemStack[SLOTS - FIRST_OUTPUT];
        for (int i = 0; i < copy.length; i++) copy[i] = item(i + FIRST_OUTPUT).copy();
        return copy;
    }

    private void writeOutputs(ItemStack[] outputs) {
        for (int i = 0; i < outputs.length; i++) contents.set(i + FIRST_OUTPUT, outputs[i]);
        setChanged();
    }

    private static boolean planInsertion(ItemStack[] storage, ItemStack addition) {
        int remaining = addition.getCount();
        for (ItemStack stack : storage) {
            if (remaining == 0) return true;
            if (!ItemStack.isSameItemSameComponents(stack, addition)) continue;
            int moved = Math.min(remaining, stack.getMaxStackSize() - stack.getCount());
            if (moved <= 0) continue;
            stack.grow(moved);
            remaining -= moved;
        }
        if (remaining == 0) return true;
        for (int i = 0; i < storage.length; i++) {
            if (storage[i].isEmpty()) {
                storage[i] = addition.copyWithCount(remaining);
                return true;
            }
        }
        return false;
    }

    private void pushOutputs() {
        if (contents.subList(FIRST_OUTPUT, SLOTS).stream().allMatch(ItemStack::isEmpty)) return;
        Direction facing = facing();
        BlockPos destination = worldPosition.above().relative(facing.getOpposite());
        if (!level.getChunkSource().hasChunk(destination.getX() >> 4, destination.getZ() >> 4)) return;
        IItemHandler target = level.getCapability(Capabilities.ItemHandler.BLOCK, destination, facing);
        if (target == null) return;
        for (int slot = FIRST_OUTPUT; slot < SLOTS; slot++) {
            ItemStack stack = item(slot);
            if (stack.isEmpty()) continue;
            int offered = Math.min(stack.getCount(), 16);
            ItemStack remaining = ItemHandlerHelper.insertItemStacked(target, stack.copyWithCount(offered), false);
            int inserted = offered - remaining.getCount();
            if (inserted > 0) items.extractItem(slot, inserted, false);
        }
    }

    private void syncPlant() {
        if (level != null && !level.isClientSide && height == 0) {
            BlockState state = getBlockState();
            level.sendBlockUpdated(worldPosition, state, state, Block.UPDATE_CLIENTS);
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (getBlockState().getValue(ClocheBlock.UPPER)) {
            if (tag.getInt("dummy") == 2) height = 2;
            return;
        }
        contents.clear();
        ContainerHelper.loadAllItems(tag, contents, registries);
        tank.readFromNBT(registries, tag.getCompound("tank"));
        energy = Mth.clamp(tag.getInt(tag.contains("ifluxEnergy", Tag.TAG_ANY_NUMERIC) ? "ifluxEnergy" : "energy"), 0, ENERGY_CAPACITY);
        fluidTicks = Math.max(0, tag.getInt(tag.contains("fluidTicks") ? "fluidTicks" : "fertilizerAmount"));
        ClocheCrop crop = ClocheCrop.forSeed(item(SEED));
        batchLava = tag.contains("batchLava") ? tag.getBoolean("batchLava")
                : tank.getFluid().is(Fluids.LAVA) || tank.isEmpty() && crop != null && crop.lava();
        float savedGrowth = tag.getFloat("growth");
        growth = Float.isFinite(savedGrowth) ? Math.max(0, savedGrowth) : 0;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("dummy", height);
        if (height != 0) return;
        ContainerHelper.saveAllItems(tag, contents, registries);
        tag.put("tank", tank.writeToNBT(registries, new CompoundTag()));
        tag.putInt("energy", energy);
        tag.putInt("fluidTicks", fluidTicks);
        tag.putBoolean("batchLava", batchLava);
        tag.putFloat("growth", growth);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.putInt("dummy", height);
        if (height == 0) {
            tag.put("seed", item(SEED).saveOptional(registries));
            tag.put("soil", item(SOIL).saveOptional(registries));
            tag.putFloat("progress", growthProgress());
        }
        return tag;
    }

    @Override
    public void handleUpdateTag(CompoundTag tag, HolderLookup.Provider registries) {
        if (getBlockState().getValue(ClocheBlock.UPPER) && tag.getInt("dummy") == 2) height = 2;
        renderSeed = ItemStack.parseOptional(registries, tag.getCompound("seed"));
        renderSoil = ItemStack.parseOptional(registries, tag.getCompound("soil"));
        renderGrowth = Mth.clamp(tag.getFloat("progress"), 0, 1);
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.fractalblock.cloche");
    }

    @Override
    public AbstractContainerMenu createMenu(int id, Inventory playerInventory, Player player) {
        return new ClocheMenu(id, playerInventory, this, items);
    }
}
