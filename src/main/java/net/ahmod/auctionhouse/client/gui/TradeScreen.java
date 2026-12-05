package net.ahmod.auctionhouse.client.gui;

import net.ahmod.auctionhouse.client.ClientTradeData;
import net.ahmod.auctionhouse.client.Theme;
import net.ahmod.auctionhouse.network.NetworkHandler;
import net.ahmod.auctionhouse.network.packets.TradeAddItemPacket;
import net.ahmod.auctionhouse.network.packets.TradeReadyPacket;
import net.ahmod.auctionhouse.network.packets.TradeRemoveItemPacket;
import net.ahmod.auctionhouse.network.packets.TradeSetMoneyPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.*;

public class TradeScreen extends Screen {

    private static final int BG = 0xFF141414;
    private static final int PANEL = 0xFF1c1c1c;
    private static final int PANEL_LIGHT = 0xFF232323;
    private static final int BORDER = 0xFF2c2c2c;
    private static final int RED = 0xFFb02324;
    private static final int RED_BRIGHT = 0xFFe0342f;
    private static final int GREEN = 0xFF52c76b;
    private static final int TEXT = 0xFFe6e6e6;
    private static final int TEXT_DIM = 0xFF9a9a9a;
    private static final int TEXT_MUTED = 0xFF6e6e6e;

    private static final int MIN_W = 760, MAX_W = 1180, MIN_H = 480, MAX_H = 760;
    private static final int HEADER_H = 70;
    private static final int OFFER_Y = HEADER_H + 16;
    private static final int OFFER_H = 110;
    private static final int SLOT = 32, SLOT_GAP = 6;
    private static final int MONEY_ROW_Y = OFFER_Y + OFFER_H + 14;
    private static final int GRID_LABEL_Y = MONEY_ROW_Y + 40;

    private int panelX, panelY, panelW, panelH;
    private int leftBoxX, rightBoxX, boxW;

    private ItemStack hoveredTooltipStack = ItemStack.EMPTY;

    private EditBox searchBox;
    private EditBox moneyBox;

    private int gridX, gridY, gridCellSize, gridGap, gridCols, gridRows;
    private final List<String> gridKeys = new ArrayList<>();
    private final Map<String, ItemStack> gridTemplates = new LinkedHashMap<>();
    private final Map<String, Integer> gridCounts = new HashMap<>();

    private int readyButtonY, moneyOkButtonY, moneyOkButtonX, cancelButtonY;

    public TradeScreen() {
        super(Component.literal("Échange"));
    }

    private static int clamp(int v, int min, int max) {
        return Math.max(min, Math.min(max, v));
    }

    @Override
    protected void init() {
        panelW = clamp(this.width - 24, MIN_W, MAX_W);
        panelH = clamp(this.height - 24, MIN_H, MAX_H);
        panelX = (this.width - panelW) / 2;
        panelY = (this.height - panelH) / 2;

        boxW = (panelW - 32 - 16) / 2;
        leftBoxX = panelX + 16;
        rightBoxX = leftBoxX + boxW + 16;

        searchBox = new EditBox(this.font, panelX + 16, panelY + GRID_LABEL_Y - 24, panelW - 32, 20,
                Component.literal("Rechercher un item..."));
        searchBox.setHint(Component.literal("Rechercher un item..."));
        searchBox.setBordered(true);
        addRenderableWidget(searchBox);

        moneyOkButtonX = leftBoxX + boxW - 60;
        moneyBox = new EditBox(this.font, leftBoxX, panelY + MONEY_ROW_Y, boxW - 70, 20, Component.literal(""));
        moneyBox.setFilter(s -> s.matches("[0-9]*([.,][0-9]*)?"));
        addRenderableWidget(moneyBox);
    }

    private void renderItemWithTooltip(GuiGraphics g, ItemStack stack, int x, int y, int mouseX, int mouseY) {
        g.renderItem(stack, x, y);
        g.renderItemDecorations(this.font, stack, x, y);
        if (mouseX >= x && mouseX < x + 16 && mouseY >= y && mouseY < y + 16) {
            hoveredTooltipStack = stack;
        }
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTicks) {
        g.fill(0, 0, this.width, this.height, 0xAA000000);
        hoveredTooltipStack = ItemStack.EMPTY;

        g.fill(panelX, panelY, panelX + panelW, panelY + panelH, BG);
        drawBorder(g, panelX, panelY, panelW, panelH, BORDER);

        renderHeader(g);
        renderOfferBox(g, mouseX, mouseY, leftBoxX, "VOTRE OFFRE", ClientTradeData.getYourItems(),
                ClientTradeData.getYourMoney(), ClientTradeData.isYourReady(), true);
        renderOfferBox(g, mouseX, mouseY, rightBoxX, "OFFRE DE " + ClientTradeData.getOtherName().toUpperCase(Locale.ROOT),
                ClientTradeData.getTheirItems(), ClientTradeData.getTheirMoney(), ClientTradeData.isTheirReady(), false);

        renderMoneyRow(g);
        renderInventoryGrid(g, mouseX, mouseY);
        renderBottomBar(g);

        super.render(g, mouseX, mouseY, partialTicks);

        if (!hoveredTooltipStack.isEmpty()) {
            g.renderTooltip(this.font, hoveredTooltipStack, mouseX, mouseY);
        }
    }

    private void renderHeader(GuiGraphics g) {
        g.fill(panelX, panelY, panelX + panelW, panelY + HEADER_H, PANEL);
        g.fill(panelX, panelY + HEADER_H, panelX + panelW, panelY + HEADER_H + 2, BORDER);

        g.drawString(this.font, "\u2696", panelX + 18, panelY + 26, RED_BRIGHT, false);
        g.drawString(this.font, "ÉCHANGE AVEC ", panelX + 40, panelY + 20, TEXT, false);
        int w1 = this.font.width("ÉCHANGE AVEC ");
        g.drawString(this.font, ClientTradeData.getOtherName(), panelX + 40 + w1, panelY + 20, RED_BRIGHT, false);
        g.drawString(this.font, "Les deux joueurs doivent cliquer sur PRÊT pour valider l'échange.", panelX + 40, panelY + 36, TEXT_DIM, false);
    }

    private void renderOfferBox(GuiGraphics g, int mouseX, int mouseY, int x, String title, List<ItemStack> items,
                                 double money, boolean ready, boolean mine) {
        int y = panelY + OFFER_Y;
        g.fill(x, y, x + boxW, y + OFFER_H, PANEL);
        drawBorder(g, x, y, boxW, OFFER_H, ready ? Theme.offerBorderReady() : Theme.offerBorder());
        g.drawString(this.font, title, x + 10, y + 8, TEXT, false);
        String readyStr = ready ? "PRÊT" : "EN ATTENTE";
        g.drawString(this.font, readyStr, x + boxW - 10 - this.font.width(readyStr), y + 8, ready ? GREEN : TEXT_MUTED, false);

        int slotY = y + 26;
        for (int i = 0; i < 6; i++) {
            int slotX = x + 10 + i * (SLOT + SLOT_GAP);
            boolean has = i < items.size();
            g.fill(slotX, slotY, slotX + SLOT, slotY + SLOT, PANEL_LIGHT);
            drawBorder(g, slotX, slotY, SLOT, SLOT, Theme.itemBorder());
            if (has) {
                ItemStack stack = items.get(i);
                renderItemWithTooltip(g, stack, slotX + (SLOT - 16) / 2, slotY + (SLOT - 16) / 2, mouseX, mouseY);
                if (mine) {
                    boolean hovered = mouseX >= slotX && mouseX <= slotX + SLOT && mouseY >= slotY && mouseY <= slotY + SLOT;
                    if (hovered) {
                        g.fill(slotX, slotY, slotX + SLOT, slotY + SLOT, 0x66b02324);
                    }
                }
            }
        }

        String moneyStr = String.format(Locale.ROOT, "%,.2f $", money);
        g.drawString(this.font, "Argent proposé : ", x + 10, slotY + SLOT + 8, TEXT_MUTED, false);
        g.drawString(this.font, moneyStr, x + 10 + this.font.width("Argent proposé : "), slotY + SLOT + 8, GREEN, false);
    }

    private void renderMoneyRow(GuiGraphics g) {
        int y = panelY + MONEY_ROW_Y;
        g.drawString(this.font, "Modifier votre argent proposé :", leftBoxX, y - 12, TEXT_MUTED, false);

        moneyOkButtonY = y;
        g.fill(moneyOkButtonX, y, moneyOkButtonX + 60, y + 20, RED);
        g.drawCenteredString(this.font, "VALIDER", moneyOkButtonX + 30, y + 6, TEXT);
    }

    private void renderInventoryGrid(GuiGraphics g, int mouseX, int mouseY) {
        int labelY = panelY + GRID_LABEL_Y;
        g.drawString(this.font, "VOTRE INVENTAIRE (cliquez pour proposer tout le stock)", panelX + 16, labelY, TEXT_MUTED, false);

        gridCols = 10;
        gridGap = 6;
        gridCellSize = (panelW - 32 - (gridCols - 1) * gridGap) / gridCols;
        gridX = panelX + 16;
        gridY = labelY + 12;

        int bottomLimit = panelY + panelH - 70;
        gridRows = Math.max(1, (bottomLimit - gridY) / (gridCellSize + gridGap));

        gridKeys.clear();
        gridTemplates.clear();
        gridCounts.clear();

        Minecraft mc = Minecraft.getInstance();
        String query = searchBox != null ? searchBox.getValue().toLowerCase(Locale.ROOT) : "";
        Set<String> alreadyOffered = new HashSet<>();
        for (ItemStack stack : ClientTradeData.getYourItems()) alreadyOffered.add(itemKey(stack));

        if (mc.player != null) {
            for (ItemStack stack : mc.player.getInventory().items) {
                if (stack.isEmpty()) continue;
                String key = itemKey(stack);
                if (alreadyOffered.contains(key)) continue; // already fully in your offer
                if (!query.isEmpty() && !stack.getHoverName().getString().toLowerCase(Locale.ROOT).contains(query)) continue;
                if (!gridTemplates.containsKey(key)) {
                    gridKeys.add(key);
                    ItemStack template = stack.copy();
                    template.setCount(1);
                    gridTemplates.put(key, template);
                }
                gridCounts.merge(key, stack.getCount(), Integer::sum);
            }
        }

        for (int i = 0; i < gridCols * gridRows; i++) {
            int col = i % gridCols;
            int row = i / gridCols;
            int cx = gridX + col * (gridCellSize + gridGap);
            int cy = gridY + row * (gridCellSize + gridGap);
            if (cy + gridCellSize > bottomLimit) break;

            boolean hasItem = i < gridKeys.size();
            boolean hovered = mouseX >= cx && mouseX <= cx + gridCellSize && mouseY >= cy && mouseY <= cy + gridCellSize;
            g.fill(cx, cy, cx + gridCellSize, cy + gridCellSize, (hovered && hasItem) ? PANEL_LIGHT : PANEL);
            drawBorder(g, cx, cy, gridCellSize, gridCellSize, Theme.itemBorder());

            if (hasItem) {
                String key = gridKeys.get(i);
                ItemStack display = gridTemplates.get(key).copy();
                display.setCount(gridCounts.get(key));
                int iconX = cx + (gridCellSize - 16) / 2;
                int iconY = cy + (gridCellSize - 16) / 2;
                renderItemWithTooltip(g, display, iconX, iconY, mouseX, mouseY);
            }
        }
    }

    private void renderBottomBar(GuiGraphics g) {
        int bottom = panelY + panelH - 16;
        boolean ready = ClientTradeData.isYourReady();

        cancelButtonY = bottom - 30;
        g.fill(panelX + 16, cancelButtonY, panelX + 16 + 140, cancelButtonY + 24, 0xFF3a3a3a);
        g.drawCenteredString(this.font, "ANNULER L'ÉCHANGE", panelX + 16 + 70, cancelButtonY + 8, TEXT);

        readyButtonY = cancelButtonY;
        int readyX = panelX + panelW - 16 - 200;
        g.fill(readyX, readyButtonY, readyX + 200, readyButtonY + 24, ready ? GREEN : RED);
        g.drawCenteredString(this.font, ready ? "ANNULER PRÊT" : "JE SUIS PRÊT", readyX + 100, readyButtonY + 8, TEXT);

        String status;
        if (ClientTradeData.isYourReady() && ClientTradeData.isTheirReady()) {
            status = "Validation en cours...";
        } else if (ClientTradeData.isYourReady()) {
            status = "En attente de " + ClientTradeData.getOtherName() + "...";
        } else if (ClientTradeData.isTheirReady()) {
            status = ClientTradeData.getOtherName() + " est prêt, à vous de valider.";
        } else {
            status = "Proposez vos items/argent puis cliquez sur PRÊT.";
        }
        g.drawCenteredString(this.font, status, panelX + panelW / 2, cancelButtonY - 14, TEXT_MUTED);
    }

    private static String itemKey(ItemStack stack) {
        String id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
        return stack.hasTag() ? id + "|" + stack.getTag() : id;
    }

    private void drawBorder(GuiGraphics g, int x, int y, int w, int h, int color) {
        g.fill(x, y, x + w, y + 1, color);
        g.fill(x, y + h - 1, x + w, y + h, color);
        g.fill(x, y, x + 1, y + h, color);
        g.fill(x + w - 1, y, x + w, y + h, color);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) {
            if (handleOfferItemClick(mouseX, mouseY)) return true;
            if (handleGridClick(mouseX, mouseY)) return true;

            if (mouseX >= moneyOkButtonX && mouseX <= moneyOkButtonX + 60 && mouseY >= moneyOkButtonY && mouseY <= moneyOkButtonY + 20) {
                double amount = parseDoubleSafe(moneyBox.getValue(), 0);
                NetworkHandler.sendToServer(new TradeSetMoneyPacket(amount));
                return true;
            }

            if (mouseX >= panelX + 16 && mouseX <= panelX + 16 + 140 && mouseY >= cancelButtonY && mouseY <= cancelButtonY + 24) {
                Minecraft mc = Minecraft.getInstance();
                if (mc.getConnection() != null) mc.getConnection().sendCommand("trade cancel");
                return true;
            }

            int readyX = panelX + panelW - 16 - 200;
            if (mouseX >= readyX && mouseX <= readyX + 200 && mouseY >= readyButtonY && mouseY <= readyButtonY + 24) {
                NetworkHandler.sendToServer(new TradeReadyPacket(!ClientTradeData.isYourReady()));
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    private boolean handleOfferItemClick(double mouseX, double mouseY) {
        int y = panelY + OFFER_Y;
        int slotY = y + 26;
        if (mouseY < slotY || mouseY > slotY + SLOT) return false;

        List<ItemStack> yourItems = ClientTradeData.getYourItems();
        for (int i = 0; i < 6; i++) {
            int slotX = leftBoxX + 10 + i * (SLOT + SLOT_GAP);
            if (mouseX >= slotX && mouseX <= slotX + SLOT && i < yourItems.size()) {
                NetworkHandler.sendToServer(new TradeRemoveItemPacket(i));
                return true;
            }
        }
        return false;
    }

    private boolean handleGridClick(double mouseX, double mouseY) {
        if (mouseX < gridX || mouseY < gridY) return false;
        int col = (int) ((mouseX - gridX) / (gridCellSize + gridGap));
        int row = (int) ((mouseY - gridY) / (gridCellSize + gridGap));
        if (col < 0 || col >= gridCols || row < 0 || row >= gridRows) return false;

        double localX = (mouseX - gridX) - col * (gridCellSize + gridGap);
        double localY = (mouseY - gridY) - row * (gridCellSize + gridGap);
        if (localX > gridCellSize || localY > gridCellSize) return false;

        int index = row * gridCols + col;
        if (index >= gridKeys.size()) return false;

        if (ClientTradeData.getYourItems().size() >= 6) return true; // full, ignore silently

        ItemStack template = gridTemplates.get(gridKeys.get(index));
        if (template != null) {
            NetworkHandler.sendToServer(new TradeAddItemPacket(template));
        }
        return true;
    }

    private static double parseDoubleSafe(String s, double fallback) {
        try { return Double.parseDouble(s.trim().replace(",", ".")); } catch (Exception e) { return fallback; }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void onClose() {
        // If the player closes the window (Escape) instead of using the Cancel button, still
        // cancel server-side so items/money aren't stuck in limbo.
        Minecraft mc = Minecraft.getInstance();
        if (mc.getConnection() != null) mc.getConnection().sendCommand("trade cancel");
        super.onClose();
    }
}
