package com.hwmods.overpressure;

import org.lwjgl.glfw.GLFW;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

public class MultitoolRadialScreen extends AbstractContainerScreen<DrillSettingsMenu> {
    private static final int CX = DrillSettingsMenu.CENTER_X;
    private static final int CY = DrillSettingsMenu.CENTER_Y;
    private static final int SLOT_SIZE = 24;
    private static final int DRILL_X = CX - 55;
    private static final int SAW_X = CX + 31;
    private static final int SLOT_Y = CY - 12;
    private static final int TEXT_COLOR = 0xFFF3E3BC;
    private static final int BRASS = 0xFFBA914F;
    private final InteractionHand hand;

    public MultitoolRadialScreen(DrillSettingsMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        hand = menu.hand;
        imageWidth = CX * 2;
        imageHeight = DrillSettingsMenu.INVENTORY_Y + 81;
    }

    @Override
    protected void init() {
        super.init();
        int initialSpeed = PneumaticMultitoolItem.speedSetting(menu.heldTool());
        addRenderableWidget(new AbstractSliderButton(
                leftPos + CX - 80,
                topPos + 120,
                160,
                24,
                Component.translatable("screen.overpressure.multitool.speed", initialSpeed, "%"),
                (initialSpeed - PneumaticMultitoolItem.MIN_SPEED_SETTING)
                        / (double) (PneumaticMultitoolItem.MAX_SPEED_SETTING
                        - PneumaticMultitoolItem.MIN_SPEED_SETTING)) {
            @Override
            protected void updateMessage() {
                setMessage(Component.translatable(
                        "screen.overpressure.multitool.speed", selectedSpeed(), "%"));
            }

            @Override
            protected void applyValue() {
                int speed = selectedSpeed();
                if (Minecraft.getInstance().player != null) {
                    ItemStack held = Minecraft.getInstance().player.getItemInHand(hand);
                    if (PneumaticMultitoolItem.from(held) != null) {
                        PneumaticMultitoolItem.setSpeedSetting(held, speed);
                    }
                }
                PacketDistributor.sendToServer(new MultitoolSpeedPayload(hand, speed));
            }

            @Override
            public void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
                int x = getX();
                int y = getY();
                drawCenteredText(graphics, getMessage(), x + width / 2, y, TEXT_COLOR);

                int trackLeft = x + 5;
                int trackRight = x + width - 5;
                int trackY = y + 16;
                int handleCenter = trackLeft + (int) Math.round(value * (trackRight - trackLeft));
                graphics.fill(trackLeft, trackY, trackRight, trackY + 2, 0xFF6A5A43);
                graphics.fill(trackLeft, trackY, handleCenter, trackY + 2, 0xFFE0AC4C);
                graphics.fill(handleCenter - 3, trackY - 3, handleCenter + 4, trackY + 5,
                        isHoveredOrFocused() ? 0xFFF2C15C : 0xFFC99138);
            }

            private int selectedSpeed() {
                int range = PneumaticMultitoolItem.MAX_SPEED_SETTING
                        - PneumaticMultitoolItem.MIN_SPEED_SETTING;
                return PneumaticMultitoolItem.MIN_SPEED_SETTING + (int) Math.round(value * range);
            }
        });
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        graphics.pose().pushPose();
        graphics.pose().translate(leftPos, topPos, 0);
        int mx = mouseX - leftPos;
        int my = mouseY - topPos;
        int inventoryY = DrillSettingsMenu.INVENTORY_Y;
        graphics.fill(CX - 87, inventoryY - 35, CX + 87, imageHeight, BRASS);
        graphics.fill(CX - 86, inventoryY - 34, CX + 86, imageHeight - 1, 0xFF302A22);
        graphics.fill(CX - 86, inventoryY - 6, CX + 86, imageHeight - 1, 0xFFD8C8AB);

        disc(graphics, CX, CY, 55, 0xFF947140);
        disc(graphics, CX, CY, 54, 0xFF302A22);
        line(graphics, CX - 43, CY, CX + 43, CY);
        for (Slot slot : menu.slots) {
            if (menu.isUpgradeSlot(slot.index)) {
                line(graphics, CX, CY, slot.x + 8, slot.y + 8);
            }
        }
        drawBranches(graphics);
        for (Slot slot : menu.slots) {
            if (!slot.isActive()) continue;
            if (slot.y >= inventoryY) {
                graphics.fill(slot.x - 1, slot.y - 1, slot.x + 16, slot.y + 16, 0xFF8A765A);
                graphics.fill(slot.x, slot.y, slot.x + 16, slot.y + 16, 0xFFAE9B7E);
            } else {
                graphics.fill(slot.x - 2, slot.y - 2, slot.x + 18, slot.y + 18, BRASS);
                graphics.fill(slot.x - 1, slot.y - 1, slot.x + 17, slot.y + 17, 0xFF25211C);
            }
        }
        ItemStack tool = menu.heldTool();
        var selected = PneumaticMultitoolItem.selected(tool);
        disc(graphics, CX, CY, 16, BRASS);
        disc(graphics, CX, CY, 15, 0xFF423629);
        graphics.renderItem(tool, CX - 8, CY - 8);
        drawSlot(graphics, DRILL_X, SLOT_Y, ModBlocks.PNEUMATIC_DRILL_ATTACHMENT.toStack(), menu.hasDrill(),
                selected == PneumaticMultitoolItem.Attachment.DRILL, inside(mx, my, DRILL_X, SLOT_Y));
        drawSlot(graphics, SAW_X, SLOT_Y, ModBlocks.PNEUMATIC_CHAINSAW_ATTACHMENT.toStack(),
                PneumaticMultitoolItem.isInstalled(tool, PneumaticMultitoolItem.Attachment.SAW),
                selected == PneumaticMultitoolItem.Attachment.SAW, inside(mx, my, SAW_X, SLOT_Y));
        graphics.pose().popPose();
    }

    private void drawBranches(GuiGraphics graphics) {
        Slot filter = menu.moduleSlot(DrillModule.FILTERED_VACUUM);
        Slot dock = menu.moduleSlot(DrillModule.CARGO_DOCK);
        if (filter != null) {
            int side = filter.x + 8 > CX ? 1 : -1;
            int x = CX + side * 105;
            int y = CY + (filter.y < CY ? -12 : 12);
            drawBranchLink(graphics, filter, x, y);
            disc(graphics, x, y, 44, 0xFF947140);
            disc(graphics, x, y, 43, 0xFF302A22);
            menu.positionBranch(0, x, y);
            for (int i = 1; i < DrillSettingsMenu.CARGO_SLOT; i++) {
                double angle = (i - 1) * Math.PI / 4;
                menu.positionBranch(i, x + (int) Math.round(30 * Math.cos(angle)),
                        y + (int) Math.round(30 * Math.sin(angle)));
            }
        }
        if (dock != null) {
            int side = dock.x + 8 < CX ? -1 : 1;
            if (filter != null) side = filter.x + 8 > CX ? -1 : 1;
            int x = CX + side * 77;
            int y = dock.y + 8;
            drawBranchLink(graphics, dock, x, y);
            menu.positionBranch(DrillSettingsMenu.CARGO_SLOT, x, y);
        }
    }

    private static void drawBranchLink(GuiGraphics graphics, Slot parent, int x, int y) {
        int outerY = parent.y < CY ? CY - 55 : CY + 55;
        int bendX = CX + (x < CX ? -48 : 48);
        line(graphics, parent.x + 8, parent.y + 8, parent.x + 8, outerY);
        line(graphics, parent.x + 8, outerY, bendX, outerY);
        line(graphics, bendX, outerY, x, y);
    }

    private static void disc(GuiGraphics graphics, int x, int y, int radius, int color) {
        for (int dy = -radius; dy <= radius; dy++) {
            int span = (int) Math.sqrt(radius * radius - dy * dy);
            graphics.hLine(x - span, x + span, y + dy, color);
        }
    }

    private static void line(GuiGraphics graphics, int x, int y, int endX, int endY) {
        int steps = Math.max(Math.abs(endX - x), Math.abs(endY - y));
        for (int i = 0; i < steps; i++) {
            int px = x + (endX - x) * i / steps;
            int py = y + (endY - y) * i / steps;
            graphics.fill(px, py, px + 1, py + 1, BRASS);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        // The radial controls and inventory are identified by their icons.
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);
        int x = mouseX - leftPos;
        int y = mouseY - topPos;
        String key = null;
        if (inside(x, y, DRILL_X, SLOT_Y)) {
            key = "multitool.drill";
        } else if (inside(x, y, SAW_X, SLOT_Y)) {
            key = "multitool.saw";
        } else if (inside(x, y, CX - 12, SLOT_Y)) {
            key = "multitool.hint";
        } else if (hoveredSlot != null && !hoveredSlot.hasItem()) {
            int index = hoveredSlot.index;
            if (index < DrillSettingsMenu.CARGO_SLOT) key = "drill_settings.filter_tip";
            else if (index == DrillSettingsMenu.CARGO_SLOT) key = "drill_settings.cargo_tip";
            else if (menu.isUpgradeSlot(index)) key = "drill_settings.upgrade_tip";
        }
        if (key != null) {
            Component tip = key.equals("multitool.hint")
                    ? Component.translatable("screen.overpressure.multitool.hint", MultitoolClient.CYCLE.getTranslatedKeyMessage())
                    : Component.translatable("screen.overpressure." + key);
            graphics.renderTooltip(font, tip, mouseX, mouseY);
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && menu.getCarried().isEmpty()) {
            int x = leftPos;
            int y = topPos + SLOT_Y;
            if (inside(mouseX, mouseY, x + CX - 12, y)) {
                PacketDistributor.sendToServer(new MultitoolActionPayload(hand, MultitoolActionPayload.Action.CYCLE));
                return true;
            }
            if (inside(mouseX, mouseY, x + DRILL_X, y)) {
                PacketDistributor.sendToServer(new MultitoolActionPayload(
                        hand, MultitoolActionPayload.Action.TOGGLE_DRILL));
                return true;
            }
            if (inside(mouseX, mouseY, x + SAW_X, y)) {
                PacketDistributor.sendToServer(new MultitoolActionPayload(
                        hand, MultitoolActionPayload.Action.TOGGLE_SAW));
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
        if (isDragging() && getFocused() instanceof AbstractSliderButton slider) {
            return slider.mouseDragged(x, y, button, dx, dy);
        }
        return super.mouseDragged(x, y, button, dx, dy);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_R) {
            PacketDistributor.sendToServer(new MultitoolActionPayload(hand, MultitoolActionPayload.Action.CYCLE));
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    private void drawSlot(GuiGraphics graphics, int x, int y, ItemStack stack, boolean installed,
                          boolean selected, boolean hovered) {
        int color = selected || hovered ? 0xFFE9C46A : installed ? 0xFF9B7A38 : 0xFF6A5A43;
        graphics.fill(x, y, x + SLOT_SIZE, y + SLOT_SIZE, color);
        graphics.fill(x + 1, y + 1, x + SLOT_SIZE - 1, y + SLOT_SIZE - 1, 0xFF25211C);
        graphics.renderItem(stack, x + 4, y + 4);
        if (!installed) {
            graphics.fill(x + 4, y + 4, x + SLOT_SIZE - 4, y + SLOT_SIZE - 4, 0x7025211C);
        }
    }

    private static boolean inside(double mouseX, double mouseY, int x, int y) {
        return mouseX >= x && mouseX < x + SLOT_SIZE
                && mouseY >= y && mouseY < y + SLOT_SIZE;
    }

    private void drawCenteredText(GuiGraphics graphics, Component text, int x, int y, int color) {
        graphics.drawString(font, text, x - font.width(text) / 2, y, color, false);
    }
}
