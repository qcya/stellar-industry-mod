package cn.stellarindustry.sink;

import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

public final class InfiniteWaterHandler
implements IFluidHandler {
    public int getTanks() {
        return 1;
    }

    public FluidStack getFluidInTank(int tank) {
        return tank == 0 ? new FluidStack((Fluid)Fluids.WATER, Integer.MAX_VALUE) : FluidStack.EMPTY;
    }

    public int getTankCapacity(int tank) {
        return tank == 0 ? Integer.MAX_VALUE : 0;
    }

    public boolean isFluidValid(int tank, FluidStack stack) {
        return tank == 0 && stack.is((Fluid)Fluids.WATER);
    }

    public int fill(FluidStack resource, IFluidHandler.FluidAction action) {
        return 0;
    }

    public FluidStack drain(FluidStack request, IFluidHandler.FluidAction action) {
        return request.is((Fluid)Fluids.WATER) ? this.drain(request.getAmount(), action) : FluidStack.EMPTY;
    }

    public FluidStack drain(int amount, IFluidHandler.FluidAction action) {
        return amount > 0 ? new FluidStack((Fluid)Fluids.WATER, amount) : FluidStack.EMPTY;
    }
}

