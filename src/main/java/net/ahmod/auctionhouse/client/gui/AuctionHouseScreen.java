package net.ahmod.auctionhouse.client.gui;

import net.ahmod.auctionhouse.auction.AuctionHouseSavedData;
import net.ahmod.auctionhouse.auction.AuctionListing;
import net.ahmod.auctionhouse.client.ClientAuctionData;
import net.ahmod.auctionhouse.client.Theme;
import net.ahmod.auctionhouse.network.NetworkHandler;
import net.ahmod.auctionhouse.network.packets.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.DiggerItem;
import net.minecraft.world.item.ItemStack;

import java.util.*;
import java.util.stream.Collectors;

public class AuctionHouseScreen extends Screen {

    private static final int BG = Theme.background();
    private static final int PANEL = Theme.panel();
    private static final int PANEL_LIGHT = Theme.panelLight();
    private static final int BORDER = Theme.border();
    private static final int RED = Theme.accent();
    private static final int RED_BRIGHT = Theme.accentBright();
    private static final int GREEN = Theme.positive();
    private static final int TEXT = Theme.text();
    private static final int TEXT_DIM = Theme.textDim();
    private static final int TEXT_MUTED = Theme.textMuted();

    private enum Tab { BROWSE, SELL, MY_LISTINGS }

    private static final String[] CATEGORIES = {"Toutes catégories", "Blocs", "Outils", "Nourriture", "Divers"};

    private static final int MIN_W = 760, MAX_W = 1180, MIN_H = 480, MAX_H = 760;

    private static final int HEADER_H = 70;
    private static final int SIDEBAR_X = 16, SIDEBAR_W = 220, SIDEBAR_ITEM_H = 52, SIDEBAR_GAP = 8;
    private static final int CONTENT_X = SIDEBAR_X + SIDEBAR_W + 20;
    private static final int DETAIL_W = 258;
    private static final int TITLE_Y = HEADER_H + 18;
    private static final int UNDERLINE_Y = TITLE_Y + 16;
    private static final int ROW2_Y = UNDERLINE_Y + 12;
    private static final int ROW2_H = 20;
    private static final int TABLE_HEADER_Y = ROW2_Y + ROW2_H + 14;
    private static final int LIST_Y = TABLE_HEADER_Y + 18;
    private static final int LIST_ROW_H = 46;

    private static final int SELL_QTY_LABEL_OFF = 88;
    private static final int SELL_QTY_BOX_OFF = SELL_QTY_LABEL_OFF + 14;
    private static final int SELL_PRICE_LABEL_OFF = SELL_QTY_BOX_OFF + 20 + 12;
    private static final int SELL_PRICE_BOX_OFF = SELL_PRICE_LABEL_OFF + 14;
    private static final int SELL_FEES_LABEL_OFF = SELL_PRICE_BOX_OFF + 20 + 12;
    private static final int SELL_FEES_VALUE_OFF = SELL_FEES_LABEL_OFF + 12;
    private static final int SELL_CONFIRM_OFF = SELL_FEES_VALUE_OFF + 30;
    private static final int SELL_NOTICE_OFF = SELL_CONFIRM_OFF + 32;

    private static final int BUY_BOX_OFF = 88 + 16 + 16 * 3 + 10 + 14;

    private Tab currentTab = Tab.BROWSE;
    private int categoryIndex = 0;

    private int panelX, panelY, panelW, panelH;
    private int listX, listW, detailX;

    private ItemStack hoveredTooltipStack = ItemStack.EMPTY;

    private EditBox searchBox;
    private EditBox buyQtyBox;
    private final List<AuctionListing> displayedListings = new ArrayList<>();
    private int listScroll = 0;
    private AuctionListing selectedListing;

    private EditBox sellSearchBox;
    private EditBox sellQtyBox;
    private EditBox sellPriceBox;
    private String selectedSellKey;

    private int sellGridX, sellGridY, sellGridCellSize, sellGridGap, sellGridCols, sellGridRows;
    private final List<String> sellGridKeys = new ArrayList<>();
    private final Map<String, Integer> sellGridCounts = new LinkedHashMap<>();
    private final Map<String, ItemStack> sellGridTemplates = new LinkedHashMap<>();

    private int sellConfirmY;

    public AuctionHouseScreen() {
        super(Component.literal("Maison des Enchères"));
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

        NetworkHandler.sendToServer(new RequestDataPacket());

        listX = panelX + CONTENT_X;
        detailX = panelX + panelW - DETAIL_W - 16;
        listW = detailX - listX - 16;

        int categoryW = 170;
        searchBox = new EditBox(this.font, listX, panelY + ROW2_Y, listW - categoryW - 10, ROW2_H,
                Component.literal("Rechercher un item..."));
        searchBox.setHint(Component.literal("Rechercher un item..."));
        searchBox.setBordered(true);
        searchBox.setResponder(s -> refreshListingList());
        addRenderableWidget(searchBox);

        sellSearchBox = new EditBox(this.font, listX, panelY + ROW2_Y, listW, ROW2_H,
                Component.literal("Rechercher un item..."));
        sellSearchBox.setHint(Component.literal("Rechercher un item..."));
        sellSearchBox.setBordered(true);
        addRenderableWidget(sellSearchBox);

        int dx = detailX, dw = DETAIL_W;
        sellQtyBox = new EditBox(this.font, dx + 14, panelY + TITLE_Y + SELL_QTY_BOX_OFF, dw - 28, 20, Component.literal(""));
        sellQtyBox.setFilter(s -> s.matches("[0-9]*"));
        addRenderableWidget(sellQtyBox);

        sellPriceBox = new EditBox(this.font, dx + 14, panelY + TITLE_Y + SELL_PRICE_BOX_OFF, dw - 28, 20, Component.literal(""));
        sellPriceBox.setFilter(s -> s.matches("[0-9]*([.,][0-9]*)?"));
        addRenderableWidget(sellPriceBox);

        buyQtyBox = new EditBox(this.font, detailX + 14, panelY + TITLE_Y + BUY_BOX_OFF, DETAIL_W - 28, 22, Component.literal(""));
        buyQtyBox.setFilter(s -> s.matches("[0-9]*"));
        buyQtyBox.setValue("1");
        addRenderableWidget(buyQtyBox);

        refreshListingList();
    }

    private void refreshListingList() {
        displayedListings.clear();
        String query = searchBox != null ? searchBox.getValue().toLowerCase(Locale.ROOT) : "";
        String category = CATEGORIES[categoryIndex];

        for (AuctionListing listing : ClientAuctionData.getListings()) {
            String name = listing.item.getHoverName().getString().toLowerCase(Locale.ROOT);
            if (!query.isEmpty() && !name.contains(query) && !listing.sellerName.toLowerCase(Locale.ROOT).contains(query))
                continue;
            if (!category.equals("Toutes catégories") && !categoryOf(listing.item).equals(category)) continue;
            displayedListings.add(listing);
        }
        listScroll = 0;
    }

    private static String categoryOf(ItemStack stack) {
        if (stack.getItem() instanceof BlockItem) return "Blocs";
        if (stack.getItem() instanceof DiggerItem) return "Outils";
        FoodProperties food = stack.getItem().getFoodProperties(stack, null);
        if (food != null) return "Nourriture";
        return "Divers";
    }

    private static String itemKey(ItemStack stack) {
        String id = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
        return stack.hasTag() ? id + "|" + stack.getTag() : id;
    }

    private static String sellerDisplayName(AuctionListing listing) {
        return listing.isAdmin() ? "Admin" : listing.sellerName;
    }

    private void renderHead(GuiGraphics g, UUID sellerId, int x, int y, int size) {
        ResourceLocation texture = Theme.fallbackHead();
        if (!sellerId.equals(AuctionListing.ADMIN_UUID)) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.getConnection() != null) {
                PlayerInfo info = mc.getConnection().getPlayerInfo(sellerId);
                if (info != null) texture = info.getSkinLocation();
            }
        }
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        float scale = size / 8f;
        g.pose().scale(scale, scale, 1f);
        g.blit(texture, 0, 0, 8, 8, 8, 8, 64, 64);
        g.blit(texture, 0, 0, 40, 8, 8, 8, 64, 64);
        g.pose().popPose();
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

        searchBox.visible = currentTab == Tab.BROWSE;
        buyQtyBox.visible = currentTab == Tab.BROWSE && selectedListing != null;
        sellSearchBox.visible = currentTab == Tab.SELL;
        sellQtyBox.visible = currentTab == Tab.SELL && selectedSellKey != null;
        sellPriceBox.visible = currentTab == Tab.SELL && selectedSellKey != null;

        switch (currentTab) {
            case BROWSE -> renderBrowseTab(g, mouseX, mouseY);
            case SELL -> renderSellTab(g, mouseX, mouseY);
            case MY_LISTINGS -> renderMyListingsTab(g, mouseX, mouseY);
        }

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

        g.drawString(this.font, "\u2692", panelX + 18, panelY + 26, RED_BRIGHT, false);
        g.drawString(this.font, "MAISON DES ", panelX + 40, panelY + 20, TEXT, false);
        int w1 = this.font.width("MAISON DES ");
        g.drawString(this.font, "ENCHÈRES", panelX + 40 + w1, panelY + 20, RED_BRIGHT, false);
        g.drawString(this.font, "Achetez, vendez et échangez avec les joueurs.", panelX + 40, panelY + 36, TEXT_DIM, false);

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
            new SidebarItem(Tab.BROWSE, "PARCOURIR", "Voir toutes les enchères"),
            new SidebarItem(Tab.SELL, "VENDRE", "Mettre un item en vente"),
            new SidebarItem(Tab.MY_LISTINGS, "MES VENTES", "Gérer mes ventes")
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

    private void renderBrowseTab(GuiGraphics g, int mouseX, int mouseY) {
        g.drawString(this.font, "PARCOURIR LES ENCHÈRES", listX, panelY + TITLE_Y, TEXT, false);
        g.fill(listX, panelY + UNDERLINE_Y, listX + listW, panelY + UNDERLINE_Y + 2, RED);

        int categoryW = 170;
        int catBoxX = listX + listW - categoryW;
        int catBoxY = panelY + ROW2_Y;
        g.fill(catBoxX, catBoxY, catBoxX + categoryW, catBoxY + ROW2_H, PANEL_LIGHT);
        drawBorder(g, catBoxX, catBoxY, categoryW, ROW2_H, BORDER);
        g.drawString(this.font, CATEGORIES[categoryIndex], catBoxX + 8, catBoxY + 6, TEXT_DIM, false);

        int headerY = panelY + TABLE_HEADER_Y;
        g.drawString(this.font, "ITEM", listX + 44, headerY, TEXT_MUTED, false);
        g.drawString(this.font, "VENDEUR", listX + listW - 260, headerY, TEXT_MUTED, false);
        g.drawString(this.font, "QTÉ", listX + listW - 175, headerY, TEXT_MUTED, false);
        g.drawString(this.font, "PRIX", listX + listW - 120, headerY, TEXT_MUTED, false);
        g.drawString(this.font, "FIN", listX + listW - 55, headerY, TEXT_MUTED, false);

        renderDetailPanel(g, mouseX, mouseY);
        renderListingRows(g, mouseX, mouseY);
    }

    private void renderListingRows(GuiGraphics g, int mouseX, int mouseY) {
        int top = panelY + LIST_Y;
        int bottom = panelY + panelH - 16;
        if (bottom <= top) return;

        g.enableScissor(listX, top, listX + listW, bottom);
        int y = top - listScroll;
        for (AuctionListing listing : displayedListings) {
            if (y + LIST_ROW_H >= top && y <= bottom) {
                boolean hovering = mouseX >= listX && mouseX <= listX + listW && mouseY >= Math.max(y, top)
                        && mouseY <= Math.min(y + LIST_ROW_H, bottom);
                boolean selected = listing == selectedListing;
                if (hovering || selected) {
                    g.fill(listX, y, listX + listW, y + LIST_ROW_H, selected ? 0x33b02324 : PANEL_LIGHT);
                }
                renderItemWithTooltip(g, listing.item, listX + 6, y + (LIST_ROW_H - 16) / 2, mouseX, mouseY);
                g.drawString(this.font, listing.item.getHoverName().getString(), listX + 44, y + 4, TEXT, false);

                renderHead(g, listing.sellerId, listX + 44, y + 17, 12);
                g.drawString(this.font, sellerDisplayName(listing), listX + 60, y + 19, TEXT_DIM, false);

                String qtyStr = listing.infinite ? "\u221e" : String.valueOf(listing.quantity);
                g.drawString(this.font, qtyStr, listX + listW - 175, y + 16, TEXT_DIM, false);
                g.drawString(this.font, String.format(Locale.ROOT, "%.2f $", listing.pricePerUnit), listX + listW - 120, y + 16, GREEN, false);
                String endStr = listing.permanent ? "\u221e" : formatDuration(remainingTicks(listing));
                g.drawString(this.font, endStr, listX + listW - 55, y + 16, TEXT_DIM, false);
            }
            y += LIST_ROW_H;
        }
        g.disableScissor();

        if (displayedListings.isEmpty()) {
            g.drawString(this.font, "Aucune enchère ne correspond à ta recherche.", listX, top + 4, TEXT_MUTED, false);
        }
    }

    private void renderDetailPanel(GuiGraphics g, int mouseX, int mouseY) {
        int x = detailX;
        int y = panelY + TITLE_Y;
        int w = DETAIL_W;
        int bottom = panelY + panelH - 16;
        g.fill(x, y, x + w, bottom, PANEL);
        drawBorder(g, x, y, w, bottom - y, BORDER);
        g.drawString(this.font, "DÉTAIL DE L'ITEM", x + 14, y + 12, TEXT, false);

        if (selectedListing == null) {
            g.drawString(this.font, "Sélectionnez un item", x + 14, y + 38, TEXT_MUTED, false);
            return;
        }

        int boxSize = 44;
        int boxX = x + 10, boxY = y + 30;
        g.fill(boxX, boxY, boxX + boxSize, boxY + boxSize, PANEL_LIGHT);
        drawBorder(g, boxX, boxY, boxSize, boxSize, Theme.itemBorder());
        int iconX = boxX + (boxSize - 16) / 2, iconY = boxY + (boxSize - 16) / 2;
        renderItemWithTooltip(g, selectedListing.item, iconX, iconY, mouseX, mouseY);

        g.drawString(this.font, selectedListing.item.getHoverName().getString(), boxX + boxSize + 6, boxY + 4, TEXT, false);
        g.drawString(this.font, "Minecraft", boxX + boxSize + 6, boxY + 16, TEXT_MUTED, false);

        int rowY = y + 88;
        g.drawString(this.font, "VENDEUR", x + 14, rowY, TEXT_MUTED, false);
        renderHead(g, selectedListing.sellerId, x + 148, rowY - 2, 12);
        g.drawString(this.font, sellerDisplayName(selectedListing), x + 164, rowY, TEXT, false);
        rowY += 16;

        rowY = infoRow(g, x + 14, rowY, "QUANTITÉ DISPO.", selectedListing.infinite ? "\u221e" : String.valueOf(selectedListing.quantity));
        rowY = infoRow(g, x + 14, rowY, "PRIX UNITAIRE", String.format(Locale.ROOT, "%.2f $", selectedListing.pricePerUnit));
        rowY = infoRow(g, x + 14, rowY, "FIN DANS", selectedListing.permanent ? "\u221e" : formatDuration(remainingTicks(selectedListing)));

        rowY += 10;
        g.drawString(this.font, "QUANTITÉ À ACHETER", x + 14, rowY, TEXT_MUTED, false);
        rowY += 14;

        int qtyBoxY = rowY;

        int qty = parseIntSafe(buyQtyBox.getValue(), 1);
        double total = qty * selectedListing.pricePerUnit;
        String totalStr = String.format(Locale.ROOT, "Total : %d x %.2f $ = %.2f $", qty, selectedListing.pricePerUnit, total);
        g.drawCenteredString(this.font, totalStr, x + w / 2, qtyBoxY + 30, TEXT_DIM);

        int buyY = qtyBoxY + 48;
        boolean canAfford = ClientAuctionData.getBalance() >= total && qty > 0;
        int buyColor = canAfford ? RED : 0xFF3a3a3a;
        g.fill(x + 14, buyY, x + w - 14, buyY + 24, buyColor);
        g.drawCenteredString(this.font, "ACHETER", x + w / 2, buyY + 8, TEXT);

        g.drawCenteredString(this.font, "Vous recevrez l'item immédiatement.", x + w / 2, buyY + 32, TEXT_MUTED);
    }

    private int infoRow(GuiGraphics g, int x, int y, String label, String value) {
        g.drawString(this.font, label, x, y, TEXT_MUTED, false);
        g.drawString(this.font, value, x + 148, y, TEXT, false);
        return y + 16;
    }

    private long remainingTicks(AuctionListing listing) {
        long now = Minecraft.getInstance().level != null ? Minecraft.getInstance().level.getGameTime() : 0;
        return Math.max(0, listing.expiryGameTime - now);
    }

    private static String formatDuration(long ticks) {
        long totalSeconds = ticks / 20;
        long hours = totalSeconds / 3600;
        long minutes = (totalSeconds % 3600) / 60;
        if (hours > 0) return hours + "h " + minutes + "m";
        return minutes + "m";
    }

    private void renderSellTab(GuiGraphics g, int mouseX, int mouseY) {
        g.drawString(this.font, "METTRE UN ITEM EN VENTE", listX, panelY + TITLE_Y, TEXT, false);
        g.fill(listX, panelY + UNDERLINE_Y, listX + listW, panelY + UNDERLINE_Y + 2, RED);

        int gridLabelY = panelY + TABLE_HEADER_Y;
        g.drawString(this.font, "INVENTAIRE DE VENTE (clique un item pour sélectionner tout le stock)", listX, gridLabelY, TEXT_MUTED, false);

        UUID myId = Minecraft.getInstance().player != null ? Minecraft.getInstance().player.getUUID() : null;
        long activeCount = ClientAuctionData.getListings().stream().filter(l -> l.sellerId.equals(myId)).count();
        int limit = ClientAuctionData.getSellLimit();
        String limitStr = "Ventes actives : " + activeCount + " / " + (limit < 0 ? "\u221e" : String.valueOf(limit));
        int limitColor = (limit >= 0 && activeCount >= limit) ? RED_BRIGHT : TEXT_MUTED;
        g.drawString(this.font, limitStr, listX + listW - this.font.width(limitStr), gridLabelY, limitColor, false);

        sellGridCols = 6;
        sellGridRows = 6;
        sellGridGap = 6;
        sellGridCellSize = (listW - (sellGridCols - 1) * sellGridGap) / sellGridCols;
        sellGridX = listX;
        sellGridY = gridLabelY + 12;

        sellGridKeys.clear();
        sellGridCounts.clear();
        sellGridTemplates.clear();

        Minecraft mc = Minecraft.getInstance();
        String query = sellSearchBox != null ? sellSearchBox.getValue().toLowerCase(Locale.ROOT) : "";
        if (mc.player != null) {
            for (ItemStack stack : mc.player.getInventory().items) {
                if (stack.isEmpty()) continue;
                if (!query.isEmpty() && !stack.getHoverName().getString().toLowerCase(Locale.ROOT).contains(query)) continue;
                String key = itemKey(stack);
                if (!sellGridCounts.containsKey(key)) {
                    sellGridKeys.add(key);
                    ItemStack template = stack.copy();
                    template.setCount(1);
                    sellGridTemplates.put(key, template);
                }
                sellGridCounts.merge(key, stack.getCount(), Integer::sum);
            }
        }

        for (int i = 0; i < sellGridCols * sellGridRows; i++) {
            int col = i % sellGridCols;
            int row = i / sellGridCols;
            int cx = sellGridX + col * (sellGridCellSize + sellGridGap);
            int cy = sellGridY + row * (sellGridCellSize + sellGridGap);
            if (cy + sellGridCellSize > panelY + panelH - 16) break;

            boolean hasItem = i < sellGridKeys.size();
            String key = hasItem ? sellGridKeys.get(i) : null;
            boolean selected = hasItem && key.equals(selectedSellKey);
            boolean hovered = mouseX >= cx && mouseX <= cx + sellGridCellSize && mouseY >= cy && mouseY <= cy + sellGridCellSize;

            g.fill(cx, cy, cx + sellGridCellSize, cy + sellGridCellSize, selected ? 0x33b02324 : (hovered && hasItem ? PANEL_LIGHT : PANEL));
            drawBorder(g, cx, cy, sellGridCellSize, sellGridCellSize, selected ? Theme.itemBorderSelected() : Theme.itemBorder());

            if (hasItem) {
                ItemStack template = sellGridTemplates.get(key);
                ItemStack display = template.copy();
                display.setCount(sellGridCounts.get(key));
                int iconX = cx + (sellGridCellSize - 16) / 2;
                int iconY = cy + (sellGridCellSize - 16) / 2;
                renderItemWithTooltip(g, display, iconX, iconY, mouseX, mouseY);
            }
        }

        renderSellDetailPanel(g, mouseX, mouseY);
    }

    private void renderSellDetailPanel(GuiGraphics g, int mouseX, int mouseY) {
        int x = detailX;
        int y = panelY + TITLE_Y;
        int w = DETAIL_W;
        int bottom = panelY + panelH - 16;
        g.fill(x, y, x + w, bottom, PANEL);
        drawBorder(g, x, y, w, bottom - y, BORDER);
        g.drawString(this.font, "DÉTAILS DE LA VENTE", x + 14, y + 12, TEXT, false);

        ItemStack template = selectedSellKey != null ? sellGridTemplates.get(selectedSellKey) : null;
        Integer available = selectedSellKey != null ? sellGridCounts.get(selectedSellKey) : null;

        if (template == null || available == null) {
            g.drawString(this.font, "Sélectionnez un item à vendre", x + 14, y + 38, TEXT_MUTED, false);
            return;
        }

        int boxSize = 44;
        int boxX = x + 10, boxY = y + 30;
        g.fill(boxX, boxY, boxX + boxSize, boxY + boxSize, PANEL_LIGHT);
        drawBorder(g, boxX, boxY, boxSize, boxSize, Theme.itemBorder());
        ItemStack display = template.copy();
        display.setCount(available);
        int iconX = boxX + (boxSize - 16) / 2, iconY = boxY + (boxSize - 16) / 2;
        renderItemWithTooltip(g, display, iconX, iconY, mouseX, mouseY);

        g.drawString(this.font, template.getHoverName().getString(), boxX + boxSize + 6, boxY + 4, TEXT, false);
        g.drawString(this.font, "Minecraft", boxX + boxSize + 6, boxY + 16, TEXT_MUTED, false);

        int base = y;
        String hint = "Disponible : " + available;
        g.drawString(this.font, "QUANTITÉ À VENDRE", x + 14, base + SELL_QTY_LABEL_OFF, TEXT_MUTED, false);
        g.drawString(this.font, hint, x + w - 14 - this.font.width(hint), base + SELL_QTY_LABEL_OFF, TEXT_MUTED, false);

        g.drawString(this.font, "PRIX UNITAIRE ($)", x + 14, base + SELL_PRICE_LABEL_OFF, TEXT_MUTED, false);

        int qty = parseIntSafe(sellQtyBox.getValue(), 0);
        double price = parseDoubleSafe(sellPriceBox.getValue(), 0);
        double total = qty * price;
        double tax = AuctionHouseSavedData.computeListingTax(total);
        boolean canAffordTax = ClientAuctionData.getBalance() >= tax;

        g.drawString(this.font, "TAXE DE MISE EN VENTE (à votre charge)", x + 14, base + SELL_FEES_LABEL_OFF, TEXT_MUTED, false);
        String feeStr = String.format(Locale.ROOT, "%.2f $", tax);
        g.drawString(this.font, feeStr, x + 14, base + SELL_FEES_VALUE_OFF, RED_BRIGHT, false);
        String taxRuleStr = total < 100 ? "(forfait < 100 $)" : total <= 1_000_000 ? "(10 % du total)" : "(5 % du total)";
        g.drawString(this.font, taxRuleStr, x + 14 + this.font.width(feeStr) + 6, base + SELL_FEES_VALUE_OFF, TEXT_MUTED, false);
        if (!canAffordTax) {
            g.drawString(this.font, "Fonds insuffisants pour payer cette taxe.", x + 14, base + SELL_FEES_VALUE_OFF + 12, RED_BRIGHT, false);
        }

        sellConfirmY = base + SELL_CONFIRM_OFF;
        boolean valid = price > 0 && qty >= 1 && qty <= available && canAffordTax;
        g.fill(x + 14, sellConfirmY, x + w - 14, sellConfirmY + 24, valid ? RED : 0xFF3a3a3a);
        g.drawCenteredString(this.font, "+ CONFIRMER LA VENTE", x + w / 2, sellConfirmY + 8, TEXT);

        int noticeY = base + SELL_NOTICE_OFF;
        if (noticeY <= bottom - 10) {
            g.drawCenteredString(this.font, "Mise en ligne pendant 48 heures.", x + w / 2, noticeY, TEXT_MUTED);
        }
    }

    private static int parseIntSafe(String s, int fallback) {
        try { return Integer.parseInt(s.trim()); } catch (Exception e) { return fallback; }
    }

    private static double parseDoubleSafe(String s, double fallback) {
        try { return Double.parseDouble(s.trim().replace(",", ".")); } catch (Exception e) { return fallback; }
    }

    private void renderMyListingsTab(GuiGraphics g, int mouseX, int mouseY) {
        g.drawString(this.font, "MES VENTES ACTIVES", listX, panelY + TITLE_Y, TEXT, false);
        g.fill(listX, panelY + UNDERLINE_Y, listX + listW, panelY + UNDERLINE_Y + 2, RED);

        UUID myId = Minecraft.getInstance().player != null ? Minecraft.getInstance().player.getUUID() : null;
        List<AuctionListing> mine = ClientAuctionData.getListings().stream()
                .filter(l -> l.sellerId.equals(myId)).collect(Collectors.toList());

        if (mine.isEmpty()) {
            g.drawString(this.font, "Vous n'avez aucune enchère active.", listX, panelY + ROW2_Y, TEXT_MUTED, false);
            return;
        }

        int rowY = panelY + ROW2_Y;
        int bottom = panelY + panelH - 16;
        for (AuctionListing l : mine) {
            if (rowY + 40 > bottom) break;
            g.fill(listX, rowY, listX + listW, rowY + 40, PANEL);
            drawBorder(g, listX, rowY, listW, 40, BORDER);
            renderItemWithTooltip(g, l.item, listX + 8, rowY + 12, mouseX, mouseY);
            g.drawString(this.font, l.item.getHoverName().getString(), listX + 44, rowY + 6, TEXT, false);
            String qtyStr = l.infinite ? "\u221e" : l.quantity + "x";
            String endStr = l.permanent ? "\u221e" : formatDuration(remainingTicks(l));
            g.drawString(this.font, qtyStr + "  •  " + String.format(Locale.ROOT, "%.2f $", l.pricePerUnit)
                    + "  •  " + endStr, listX + 44, rowY + 20, TEXT_MUTED, false);
            g.fill(listX + listW - 90, rowY + 8, listX + listW - 10, rowY + 32, RED);
            g.drawCenteredString(this.font, "ANNULER", listX + listW - 50, rowY + 15, TEXT);
            rowY += 48;
        }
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
                    return true;
                }
                y += h + SIDEBAR_GAP;
            }

            if (currentTab == Tab.BROWSE) {
                int categoryW = 170;
                int catBoxX = listX + listW - categoryW;
                if (mouseX >= catBoxX && mouseX <= catBoxX + categoryW && mouseY >= panelY + ROW2_Y && mouseY <= panelY + ROW2_Y + ROW2_H) {
                    categoryIndex = (categoryIndex + 1) % CATEGORIES.length;
                    refreshListingList();
                    return true;
                }
                if (handleListingRowClick(mouseX, mouseY)) return true;
                if (handleDetailClick(mouseX, mouseY)) return true;
            } else if (currentTab == Tab.SELL) {
                if (handleSellGridClick(mouseX, mouseY)) return true;
                if (handleSellDetailClick(mouseX, mouseY)) return true;
            } else if (currentTab == Tab.MY_LISTINGS) {
                if (handleCancelClick(mouseX, mouseY)) return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    private boolean handleListingRowClick(double mouseX, double mouseY) {
        int top = panelY + LIST_Y, bottom = panelY + panelH - 16;
        if (mouseX < listX || mouseX > listX + listW || mouseY < top || mouseY > bottom) return false;
        int y = top - listScroll;
        for (AuctionListing listing : displayedListings) {
            if (mouseY >= Math.max(y, top) && mouseY <= Math.min(y + LIST_ROW_H, bottom) && y + LIST_ROW_H >= top && y <= bottom) {
                selectedListing = listing;
                buyQtyBox.setValue("1");
                return true;
            }
            y += LIST_ROW_H;
        }
        return false;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        int top = panelY + LIST_Y, bottom = panelY + panelH - 16;
        if (currentTab == Tab.BROWSE && mouseX >= listX && mouseX <= listX + listW && mouseY >= top && mouseY <= bottom) {
            int totalHeight = displayedListings.size() * LIST_ROW_H;
            int maxScroll = Math.max(0, totalHeight - (bottom - top));
            listScroll = Math.max(0, Math.min(maxScroll, (int) (listScroll - delta * 24)));
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, delta);
    }

    private boolean handleDetailClick(double mouseX, double mouseY) {
        if (selectedListing == null) return false;
        int x = detailX;
        int w = DETAIL_W;
        int boxY = panelY + TITLE_Y + BUY_BOX_OFF;
        int buyY = boxY + 48;

        if (mouseX >= x + 14 && mouseX <= x + w - 14 && mouseY >= buyY && mouseY <= buyY + 24) {
            int qty = parseIntSafe(buyQtyBox.getValue(), 0);
            if (qty > 0) {
                NetworkHandler.sendToServer(new BuyListingPacket(selectedListing.id, qty));
            }
            return true;
        }
        return false;
    }

    private boolean handleSellGridClick(double mouseX, double mouseY) {
        if (mouseX < sellGridX || mouseY < sellGridY) return false;
        int col = (int) ((mouseX - sellGridX) / (sellGridCellSize + sellGridGap));
        int row = (int) ((mouseY - sellGridY) / (sellGridCellSize + sellGridGap));
        if (col < 0 || col >= sellGridCols || row < 0 || row >= sellGridRows) return false;

        double cellLocalX = (mouseX - sellGridX) - col * (sellGridCellSize + sellGridGap);
        double cellLocalY = (mouseY - sellGridY) - row * (sellGridCellSize + sellGridGap);
        if (cellLocalX > sellGridCellSize || cellLocalY > sellGridCellSize) return false;

        int index = row * sellGridCols + col;
        if (index >= sellGridKeys.size()) return false;

        String key = sellGridKeys.get(index);
        selectedSellKey = key;
        Integer count = sellGridCounts.get(key);
        sellQtyBox.setValue(String.valueOf(count != null ? count : 1));
        sellPriceBox.setValue("1.00");
        return true;
    }

    private boolean handleSellDetailClick(double mouseX, double mouseY) {
        if (selectedSellKey == null) return false;
        int x = detailX, w = DETAIL_W;

        if (mouseY >= sellConfirmY && mouseY <= sellConfirmY + 24 && mouseX >= x + 14 && mouseX <= x + w - 14) {
            submitSell();
            return true;
        }
        return false;
    }

    private void submitSell() {
        if (selectedSellKey == null) {
            ClientAuctionData.setStatusMessage("Sélectionnez un item à vendre.", false);
            return;
        }
        ItemStack template = sellGridTemplates.get(selectedSellKey);
        int qty = parseIntSafe(sellQtyBox.getValue(), 0);
        double price = parseDoubleSafe(sellPriceBox.getValue(), 0);

        if (template == null || price <= 0 || qty < 1) {
            ClientAuctionData.setStatusMessage("Quantité ou prix invalide.", false);
            return;
        }
        NetworkHandler.sendToServer(new CreateListingPacket(template, qty, price));
        selectedSellKey = null;
    }

    private boolean handleCancelClick(double mouseX, double mouseY) {
        UUID myId = Minecraft.getInstance().player != null ? Minecraft.getInstance().player.getUUID() : null;
        List<AuctionListing> mine = ClientAuctionData.getListings().stream()
                .filter(l -> l.sellerId.equals(myId)).collect(Collectors.toList());
        int rowY = panelY + ROW2_Y;
        for (AuctionListing l : mine) {
            int btnX1 = listX + listW - 90, btnX2 = listX + listW - 10, btnY1 = rowY + 8, btnY2 = rowY + 32;
            if (mouseX >= btnX1 && mouseX <= btnX2 && mouseY >= btnY1 && mouseY <= btnY2) {
                NetworkHandler.sendToServer(new CancelListingPacket(l.id));
                return true;
            }
            rowY += 48;
        }
        return false;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
