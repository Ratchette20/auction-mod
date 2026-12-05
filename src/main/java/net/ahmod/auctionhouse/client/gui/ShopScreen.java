package net.ahmod.auctionhouse.client.gui;

import net.ahmod.auctionhouse.client.ClientAuctionData;
import net.ahmod.auctionhouse.client.ClientShopData;
import net.ahmod.auctionhouse.client.Theme;
import net.ahmod.auctionhouse.network.NetworkHandler;
import net.ahmod.auctionhouse.network.packets.RequestShopDataPacket;
import net.ahmod.auctionhouse.network.packets.ShopBuyPacket;
import net.ahmod.auctionhouse.network.packets.ShopSellPacket;
import net.ahmod.auctionhouse.shop.ShopEntry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.*;

public class ShopScreen extends Screen {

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
    private static final int SIDEBAR_X = 16, SIDEBAR_W = 220, SIDEBAR_ITEM_H = 52, SIDEBAR_GAP = 8;
    private static final int CONTENT_X = SIDEBAR_X + SIDEBAR_W + 20;
    private static final int DETAIL_W = 258;
    private static final int TITLE_Y = HEADER_H + 18;
    private static final int UNDERLINE_Y = TITLE_Y + 16;
    private static final int ROW2_Y = UNDERLINE_Y + 12;
    private static final int ROW2_H = 20;
    private static final int GRID_LABEL_Y = ROW2_Y + ROW2_H + 14;

    private static final int QTY_LABEL_OFF = 88;
    private static final int QTY_BOX_OFF = QTY_LABEL_OFF + 14;
    private static final int TOTAL_OFF = QTY_BOX_OFF + 30;
    private static final int CONFIRM_OFF = TOTAL_OFF + 18;

    private enum Tab { BUY, SELL }

    private Tab currentTab = Tab.BUY;
    private int panelX, panelY, panelW, panelH;
    private int listX, listW, detailX;

    private ItemStack hoveredTooltipStack = ItemStack.EMPTY;

    private EditBox searchBox;
    private EditBox qtyBox;

    private int gridX, gridY, gridCellSize, gridGap, gridCols, gridRows;
    private final List<String> gridKeys = new ArrayList<>();
    private final Map<String, ItemStack> gridTemplates = new LinkedHashMap<>();
    private final Map<String, Double> gridBuyPrices = new HashMap<>();
    private final Map<String, Double> gridSellPrices = new HashMap<>();
    private final Map<String, Integer> gridOwnedCounts = new HashMap<>();
    private String selectedKey;

    private int confirmY;

    public ShopScreen() {
        super(Component.literal("Boutique"));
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

        NetworkHandler.sendToServer(new RequestShopDataPacket());

        listX = panelX + CONTENT_X;
        detailX = panelX + panelW - DETAIL_W - 16;
        listW = detailX - listX - 16;

        searchBox = new EditBox(this.font, listX, panelY + ROW2_Y, listW, ROW2_H, Component.literal("Rechercher un item..."));
        searchBox.setHint(Component.literal("Rechercher un item..."));
        searchBox.setBordered(true);
        addRenderableWidget(searchBox);

        qtyBox = new EditBox(this.font, detailX + 14, panelY + TITLE_Y + QTY_BOX_OFF, DETAIL_W - 28, 20, Component.literal(""));
        qtyBox.setFilter(s -> s.matches("[0-9]*"));
        addRenderableWidget(qtyBox);
    }

    private static String itemKey(ItemStack stack) {
        String id = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
        return stack.hasTag() ? id + "|" + stack.getTag() : id;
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
        renderSidebar(g, mouseX, mouseY);

        searchBox.visible = true;
        qtyBox.visible = selectedKey != null;

        renderGridTab(g, mouseX, mouseY);
        renderDetailPanel(g, mouseX, mouseY);

        super.render(g, mouseX, mouseY, partialTicks);

        String status = ClientAuctionData.getActiveStatusMessage();
        if (status != null) {
            int color = ClientAuctionData.isStatusSuccess() ? GREEN : RED_BRIGHT;
            int w = this.font.width(status) + 20;
            int x = panelX + panelW / 2 - w / 2;
            int y = panelY + panelH - 34;
            g.fill(x, y, x + w, y + 20, 0xEE000000);
            drawBorder(g, x, y, w, 20, color);
            g.drawCenteredString(this.font, status, panelX + panelW / 2, y + 6, color);
        }

        if (!hoveredTooltipStack.isEmpty()) {
            g.renderTooltip(this.font, hoveredTooltipStack, mouseX, mouseY);
        }
    }

    private void renderHeader(GuiGraphics g) {
        g.fill(panelX, panelY, panelX + panelW, panelY + HEADER_H, PANEL);
        g.fill(panelX, panelY + HEADER_H, panelX + panelW, panelY + HEADER_H + 2, BORDER);

        g.drawString(this.font, "\u2696", panelX + 18, panelY + 26, RED_BRIGHT, false);
        g.drawString(this.font, "BOUTIQUE DU ", panelX + 40, panelY + 20, TEXT, false);
        int w1 = this.font.width("BOUTIQUE DU ");
        g.drawString(this.font, "SERVEUR", panelX + 40 + w1, panelY + 20, RED_BRIGHT, false);
        g.drawString(this.font, "Prix fixes, stock illimité, géré par les administrateurs.", panelX + 40, panelY + 36, TEXT_DIM, false);

        String balanceLabel = "SOLDE";
        String balanceValue = String.format(Locale.ROOT, "%,.2f $", ClientAuctionData.getBalance());
        int boxW = 200, boxH = 42;
        int boxX = panelX + panelW - boxW - 18;
        int boxY = panelY + 14;
        g.fill(boxX, boxY, boxX + boxW, boxY + boxH, PANEL_LIGHT);
        drawBorder(g, boxX, boxY, boxW, boxH, BORDER);
        g.drawString(this.font, balanceLabel, boxX + 12, boxY + 8, TEXT_MUTED, false);
        g.drawString(this.font, balanceValue, boxX + 12, boxY + 22, GREEN, false);
    }

    private record SidebarItem(Tab tab, String title, String desc) {}

    private static final SidebarItem[] SIDEBAR = {
            new SidebarItem(Tab.BUY, "ACHETER", "Acheter des items à la boutique"),
            new SidebarItem(Tab.SELL, "VENDRE", "Vendre des items à la boutique")
    };

    private void renderSidebar(GuiGraphics g, int mouseX, int mouseY) {
        int x = panelX + SIDEBAR_X;
        int y = panelY + TITLE_Y;
        int w = SIDEBAR_W;
        int h = SIDEBAR_ITEM_H;

        for (SidebarItem item : SIDEBAR) {
            boolean active = currentTab == item.tab;
            boolean hovered = mouseX >= x && mouseX <= x + w && mouseY >= y && mouseY <= y + h;
            int bg = active ? 0x33b02324 : (hovered ? PANEL_LIGHT : PANEL);
            g.fill(x, y, x + w, y + h, bg);
            if (active) {
                g.fill(x, y, x + 3, y + h, RED_BRIGHT);
                drawBorder(g, x, y, w, h, RED);
            } else {
                drawBorder(g, x, y, w, h, BORDER);
            }
            g.drawString(this.font, item.title, x + 14, y + 14, TEXT, false);
            g.drawString(this.font, item.desc, x + 14, y + 29, TEXT_MUTED, false);
            y += h + SIDEBAR_GAP;
        }
    }

    private void renderGridTab(GuiGraphics g, int mouseX, int mouseY) {
        String title = currentTab == Tab.BUY ? "ACHETER À LA BOUTIQUE" : "VENDRE À LA BOUTIQUE";
        g.drawString(this.font, title, listX, panelY + TITLE_Y, TEXT, false);
        g.fill(listX, panelY + UNDERLINE_Y, listX + listW, panelY + UNDERLINE_Y + 2, RED);

        int gridLabelY = panelY + GRID_LABEL_Y;
        g.drawString(this.font, currentTab == Tab.BUY ? "CATALOGUE" : "VOTRE INVENTAIRE", listX, gridLabelY, TEXT_MUTED, false);

        gridCols = 6;
        gridRows = 6;
        gridGap = 6;
        gridCellSize = (listW - (gridCols - 1) * gridGap) / gridCols;
        gridX = listX;
        gridY = gridLabelY + 12;

        gridKeys.clear();
        gridTemplates.clear();
        gridBuyPrices.clear();
        gridSellPrices.clear();
        gridOwnedCounts.clear();

        String query = searchBox != null ? searchBox.getValue().toLowerCase(Locale.ROOT) : "";

        if (currentTab == Tab.BUY) {
            for (ShopEntry entry : ClientShopData.getEntries()) {
                if (!entry.isBuyable()) continue;
                if (!query.isEmpty() && !entry.item.getHoverName().getString().toLowerCase(Locale.ROOT).contains(query)) continue;
                String key = itemKey(entry.item);
                gridKeys.add(key);
                gridTemplates.put(key, entry.item);
                gridBuyPrices.put(key, entry.buyPrice);
                gridSellPrices.put(key, entry.sellPrice);
            }
        } else {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player != null) {
                for (ItemStack stack : mc.player.getInventory().items) {
                    if (stack.isEmpty()) continue;
                    String key = itemKey(stack);
                    ShopEntry entry = findShopEntry(key);
                    if (entry == null || !entry.isSellable()) continue;
                    if (!query.isEmpty() && !stack.getHoverName().getString().toLowerCase(Locale.ROOT).contains(query)) continue;
                    if (!gridTemplates.containsKey(key)) {
                        gridKeys.add(key);
                        ItemStack template = stack.copy();
                        template.setCount(1);
                        gridTemplates.put(key, template);
                        gridSellPrices.put(key, entry.sellPrice);
                    }
                    gridOwnedCounts.merge(key, stack.getCount(), Integer::sum);
                }
            }
        }

        for (int i = 0; i < gridCols * gridRows; i++) {
            int col = i % gridCols;
            int row = i / gridCols;
            int cx = gridX + col * (gridCellSize + gridGap);
            int cy = gridY + row * (gridCellSize + gridGap);
            if (cy + gridCellSize > panelY + panelH - 16) break;

            boolean hasItem = i < gridKeys.size();
            String key = hasItem ? gridKeys.get(i) : null;
            boolean selected = hasItem && key.equals(selectedKey);
            boolean hovered = mouseX >= cx && mouseX <= cx + gridCellSize && mouseY >= cy && mouseY <= cy + gridCellSize;

            g.fill(cx, cy, cx + gridCellSize, cy + gridCellSize, selected ? 0x33b02324 : (hovered && hasItem ? PANEL_LIGHT : PANEL));
            drawBorder(g, cx, cy, gridCellSize, gridCellSize, selected ? Theme.itemBorderSelected() : Theme.itemBorder());

            if (hasItem) {
                ItemStack display = gridTemplates.get(key).copy();
                if (currentTab == Tab.SELL) display.setCount(gridOwnedCounts.getOrDefault(key, 1));
                int iconX = cx + (gridCellSize - 16) / 2;
                int iconY = cy + (gridCellSize - 16) / 2 - 6;
                renderItemWithTooltip(g, display, iconX, iconY, mouseX, mouseY);
                double price = currentTab == Tab.BUY ? gridBuyPrices.get(key) : gridSellPrices.get(key);
                String priceStr = String.format(Locale.ROOT, "%.2f $", price);
                g.drawCenteredString(this.font, priceStr, cx + gridCellSize / 2, cy + gridCellSize - 12, GREEN);
            }
        }

        if (gridKeys.isEmpty()) {
            String empty = currentTab == Tab.BUY ? "Aucun item en vente." : "Aucun item de votre inventaire n'est achetable par la boutique.";
            g.drawString(this.font, empty, gridX, gridY + 4, TEXT_MUTED, false);
        }
    }

    private ShopEntry findShopEntry(String key) {
        for (ShopEntry e : ClientShopData.getEntries()) {
            if (itemKey(e.item).equals(key)) return e;
        }
        return null;
    }

    private void renderDetailPanel(GuiGraphics g, int mouseX, int mouseY) {
        int x = detailX;
        int y = panelY + TITLE_Y;
        int w = DETAIL_W;
        int bottom = panelY + panelH - 16;
        g.fill(x, y, x + w, bottom, PANEL);
        drawBorder(g, x, y, w, bottom - y, BORDER);
        g.drawString(this.font, "DÉTAIL", x + 14, y + 12, TEXT, false);

        ItemStack template = selectedKey != null ? gridTemplates.get(selectedKey) : null;
        if (template == null) {
            g.drawString(this.font, "Sélectionnez un item", x + 14, y + 38, TEXT_MUTED, false);
            return;
        }

        int boxSize = 44;
        int boxX = x + 10, boxY = y + 30;
        g.fill(boxX, boxY, boxX + boxSize, boxY + boxSize, PANEL_LIGHT);
        int iconX = boxX + (boxSize - 16) / 2, iconY = boxY + (boxSize - 16) / 2;
        renderItemWithTooltip(g, template, iconX, iconY, mouseX, mouseY);
        g.drawString(this.font, template.getHoverName().getString(), boxX + boxSize + 6, boxY + 4, TEXT, false);
        g.drawString(this.font, "Minecraft", boxX + boxSize + 6, boxY + 16, TEXT_MUTED, false);

        double unitPrice = currentTab == Tab.BUY ? gridBuyPrices.get(selectedKey) : gridSellPrices.get(selectedKey);
        int base = y;

        String label = currentTab == Tab.BUY ? "QUANTITÉ À ACHETER" : "QUANTITÉ À VENDRE";
        g.drawString(this.font, label, x + 14, base + QTY_LABEL_OFF, TEXT_MUTED, false);
        if (currentTab == Tab.SELL) {
            String avail = "Disponible : " + gridOwnedCounts.getOrDefault(selectedKey, 0);
            g.drawString(this.font, avail, x + w - 14 - this.font.width(avail), base + QTY_LABEL_OFF, TEXT_MUTED, false);
        }

        int qty = parseIntSafe(qtyBox.getValue(), 0);
        double total = qty * unitPrice;
        String totalStr = String.format(Locale.ROOT, "Total : %d x %.2f $ = %.2f $", qty, unitPrice, total);
        g.drawCenteredString(this.font, totalStr, x + w / 2, base + TOTAL_OFF, TEXT_DIM);

        confirmY = base + CONFIRM_OFF;
        boolean valid;
        if (currentTab == Tab.BUY) {
            valid = qty >= 1 && ClientAuctionData.getBalance() >= total;
        } else {
            valid = qty >= 1 && qty <= gridOwnedCounts.getOrDefault(selectedKey, 0);
        }
        g.fill(x + 14, confirmY, x + w - 14, confirmY + 24, valid ? RED : 0xFF3a3a3a);
        g.drawCenteredString(this.font, currentTab == Tab.BUY ? "ACHETER" : "VENDRE", x + w / 2, confirmY + 8, TEXT);

        String notice = currentTab == Tab.BUY ? "Vous recevrez l'item immédiatement." : "Vous recevrez l'argent immédiatement.";
        g.drawCenteredString(this.font, notice, x + w / 2, confirmY + 32, TEXT_MUTED);
    }

    private static int parseIntSafe(String s, int fallback) {
        try { return Integer.parseInt(s.trim()); } catch (Exception e) { return fallback; }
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
            int x = panelX + SIDEBAR_X, y = panelY + TITLE_Y, w = SIDEBAR_W, h = SIDEBAR_ITEM_H;
            for (SidebarItem item : SIDEBAR) {
                if (mouseX >= x && mouseX <= x + w && mouseY >= y && mouseY <= y + h) {
                    currentTab = item.tab;
                    selectedKey = null;
                    return true;
                }
                y += h + SIDEBAR_GAP;
            }

            if (handleGridClick(mouseX, mouseY)) return true;
            if (handleConfirmClick(mouseX, mouseY)) return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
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

        selectedKey = gridKeys.get(index);
        int defaultQty = currentTab == Tab.SELL ? gridOwnedCounts.getOrDefault(selectedKey, 1) : 1;
        qtyBox.setValue(String.valueOf(defaultQty));
        return true;
    }

    private boolean handleConfirmClick(double mouseX, double mouseY) {
        if (selectedKey == null) return false;
        int x = detailX, w = DETAIL_W;
        if (mouseY >= confirmY && mouseY <= confirmY + 24 && mouseX >= x + 14 && mouseX <= x + w - 14) {
            int qty = parseIntSafe(qtyBox.getValue(), 0);
            if (qty <= 0) return true;
            if (currentTab == Tab.BUY) {
                NetworkHandler.sendToServer(new ShopBuyPacket(selectedKey, qty));
            } else {
                ItemStack template = gridTemplates.get(selectedKey);
                if (template != null) NetworkHandler.sendToServer(new ShopSellPacket(template, qty));
            }
            return true;
        }
        return false;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
