package cn.fractalblock.cloche.client;

import cn.fractalblock.cloche.ClocheEntity;
import cn.fractalblock.cloche.ClocheMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor.ARGB32;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;

public final class ClocheScreen extends AbstractContainerScreen<ClocheMenu> {
    private static final ResourceLocation PANEL = ResourceLocation.withDefaultNamespace("textures/gui/container/furnace.png");
    private static final ResourceLocation SLOT = ResourceLocation.withDefaultNamespace("container/slot");
    private static final ResourceLocation ARROW = ResourceLocation.withDefaultNamespace("container/furnace/burn_progress");
    private static final Area TANK = new Area(8, 8, 16, 65);
    private static final Area ENERGY = new Area(158, 22, 7, 46);
    private static final Area PROGRESS = new Area(87, 34, 24, 16);
    private static final int HEADER_HEIGHT = 16;
    private static final int INVENTORY_TOP = 71;
    private static final int SLOT_BORDER = 0xffa7bbcb;
    private static final int SLOT_BACKGROUND = 0xffe5eff8;
    private static final int FLUID_TILE_SIZE = 16;

    public ClocheScreen(ClocheMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        titleLabelX = 30;
        inventoryLabelY = 75;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        Component hint = hintAt(mouseX, mouseY);
        if (hint == null) {
            renderTooltip(graphics, mouseX, mouseY);
        } else {
            graphics.renderTooltip(font, hint, mouseX, mouseY);
        }
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        // Stretch a blank row from the vanilla panel between its title and player inventory.
        graphics.blit(PANEL, leftPos, topPos, 0, 0, imageWidth, HEADER_HEIGHT);
        graphics.blit(PANEL, leftPos, topPos + HEADER_HEIGHT, imageWidth, INVENTORY_TOP - HEADER_HEIGHT,
                0, HEADER_HEIGHT - 1, imageWidth, 1, 256, 256);
        graphics.blit(PANEL, leftPos, topPos + INVENTORY_TOP, 0, INVENTORY_TOP, imageWidth, imageHeight - INVENTORY_TOP);

        for (Slot slot : menu.slots.subList(0, ClocheMenu.MACHINE_SLOT_COUNT)) {
            graphics.blitSprite(SLOT, leftPos + slot.x - 1, topPos + slot.y - 1, 18, 18);
        }
        drawTank(graphics);
        drawMeter(graphics, ENERGY, menu.energy(), ClocheEntity.ENERGY_CAPACITY, 0xfff7b4ce, 0xffd78baf);

        int arrowX = leftPos + PROGRESS.x();
        int arrowY = topPos + PROGRESS.y();
        graphics.setColor(0.48f, 0.48f, 0.48f, 1);
        graphics.blitSprite(ARROW, arrowX, arrowY, PROGRESS.width(), PROGRESS.height());
        graphics.setColor(1, 1, 1, 1);
        int progressWidth = filledPixels(menu.progress(), 100, PROGRESS.width());
        if (progressWidth > 0) {
            graphics.blitSprite(ARROW, PROGRESS.width(), PROGRESS.height(), 0, 0,
                    arrowX, arrowY, progressWidth, PROGRESS.height());
        }
    }

    private Component hintAt(int mouseX, int mouseY) {
        int x = mouseX - leftPos;
        int y = mouseY - topPos;
        if (TANK.contains(x, y)) {
            String key = menu.fluid() == 0 ? "tank_meter" : menu.lava() ? "lava_meter" : "water_meter";
            return label(key, amount(menu.fluid(), ClocheEntity.TANK_CAPACITY));
        }
        if (ENERGY.contains(x, y)) return label("energy_meter", amount(menu.energy(), ClocheEntity.ENERGY_CAPACITY));
        if (PROGRESS.contains(x, y)) {
            return Component.translatable("tooltip.fractalblock.cloche.progress", menu.status().label(), menu.progress());
        }
        if (hoveredSlot == null || hoveredSlot.hasItem()) return null;
        return switch (hoveredSlot.index) {
            case 0 -> label("soil_slot");
            case 1 -> label("seed_slot");
            default -> null;
        };
    }

    private void drawTank(GuiGraphics graphics) {
        drawWell(graphics, TANK, SLOT_BACKGROUND);
        int x = leftPos + TANK.x();
        int bottom = topPos + TANK.y() + TANK.height();
        int right = x + TANK.width();
        int fill = filledPixels(menu.fluid(), ClocheEntity.TANK_CAPACITY, TANK.height());
        if (fill > 0) {
            drawFluid(graphics, x, right, bottom, fill);
        }
        for (int offset = 12; offset < TANK.height(); offset += 12) {
            int y = bottom - offset;
            int color = offset <= fill ? 0x99ffffff : SLOT_BORDER;
            graphics.fill(right - 3, y, right, y + 1, color);
        }
    }

    private void drawFluid(GuiGraphics graphics, int x, int right, int bottom, int fill) {
        IClientFluidTypeExtensions appearance = IClientFluidTypeExtensions.of(menu.lava() ? Fluids.LAVA : Fluids.WATER);
        ResourceLocation texture = appearance.getStillTexture();
        if (texture == null) return;
        TextureAtlasSprite sprite = minecraft.getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(texture);
        int tint = appearance.getTintColor();
        float red = ARGB32.red(tint) / 255f;
        float green = ARGB32.green(tint) / 255f;
        float blue = ARGB32.blue(tint) / 255f;
        float alpha = ARGB32.alpha(tint) / 255f;

        // Keep the texture at its tile scale and clip the top tile at the liquid level.
        int surface = bottom - fill;
        graphics.enableScissor(x, surface, right, bottom);
        try {
            for (int y = bottom - FLUID_TILE_SIZE; y + FLUID_TILE_SIZE > surface; y -= FLUID_TILE_SIZE) {
                graphics.blit(x, y, 0, FLUID_TILE_SIZE, FLUID_TILE_SIZE, sprite, red, green, blue, alpha);
            }
        } finally {
            graphics.disableScissor();
        }
    }

    private void drawMeter(GuiGraphics graphics, Area area, int amount, int capacity, int topColor, int bottomColor) {
        drawWell(graphics, area, ARGB32.lerp(0.22f, SLOT_BACKGROUND, topColor));
        int x = leftPos + area.x();
        int right = x + area.width();
        int bottom = topPos + area.y() + area.height();
        int fill = filledPixels(amount, capacity, area.height());
        if (fill > 0) {
            graphics.fillGradient(x, bottom - fill, right, bottom, topColor, bottomColor);
        }
        for (int offset = 8; offset < area.height(); offset += 8) {
            int y = bottom - offset;
            int color = offset <= fill ? 0x65ffffff : 0x75a7bbcb;
            graphics.fill(x, y, right, y + 1, color);
        }
    }

    private void drawWell(GuiGraphics graphics, Area area, int background) {
        int x = leftPos + area.x();
        int y = topPos + area.y();
        int right = x + area.width();
        int bottom = y + area.height();
        graphics.fill(x - 1, y - 1, right + 1, bottom + 1, SLOT_BORDER);
        graphics.fill(x, y, right, bottom, background);
    }

    private static int filledPixels(int amount, int capacity, int pixels) {
        return Mth.ceil(Mth.clamp(amount, 0, capacity) * (float) pixels / capacity);
    }

    private static String amount(int stored, int capacity) {
        return stored + " / " + capacity;
    }

    private static Component label(String key, Object... args) {
        return Component.translatable("screen.fractalblock.cloche." + key, args);
    }

    private record Area(int x, int y, int width, int height) {
        boolean contains(int px, int py) {
            return px >= x && px < x + width && py >= y && py < y + height;
        }
    }
}
