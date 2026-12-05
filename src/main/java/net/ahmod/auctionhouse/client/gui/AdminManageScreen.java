package net.ahmod.auctionhouse.client.gui;

import net.ahmod.auctionhouse.auction.AuctionListing;
import net.ahmod.auctionhouse.client.Theme;
import net.ahmod.auctionhouse.client.ClientAuctionData;
import net.ahmod.auctionhouse.network.NetworkHandler;
import net.ahmod.auctionhouse.network.packets.AdminRemoveListingPacket;
import net.ahmod.auctionhouse.network.packets.RequestDataPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * Opened via "/ah admin remove" (no arguments). Lists EVERY active listing, regardless of
 * seller, with a "SUPPRIMER" button per row. Admin-owned or infinite listings are just deleted;
 * finite player listings are deleted and the remaining stock is returned to that player.
 */
public class AdminManageScreen extends Screen {

    private final int BG = Theme.background();
    private final int PANEL = Theme.panel();
    private final int PANEL_LIGHT = Theme.panelLight();
    private final int BORDER = Theme.border();
    private final int RED = Theme.accent();
    private final int RED_BRIGHT = Theme.accentBright();
    private final int GREEN = Theme.positive();
    private final int TEXT = Theme.text();
    private final int TEXT_DIM = Theme.textDim();
    private final int TEXT_MUTED = Theme.textMuted();

    private static final ResourceLocation STEVE_SKIN = new ResourceLocation("textures/entity/player/wide/steve.png");

    private static final int MIN_W = 760, MAX_W = 1180, MIN_H = 480, MAX_H = 760;
    private static final int HEADER_H = 70;
    private static final int TITLE_Y = HEADER_H + 18;
    private static final int UNDERLINE_Y = TITLE_Y + 16;
    private static final int ROW2_Y = UNDERLINE_Y + 12;
    private static final int ROW2_H = 20;
    private static final int TABLE_HEADER_Y = ROW2_Y + ROW2_H + 14;
    private static final int LIST_Y = TABLE_HEADER_Y + 18;
    private static final int ROW_H = 44;

    private int panelX, panelY, panelW, panelH;
    private int listX, listW;
    private int listScroll = 0;

    private EditBox searchBox;
    private final List<AuctionListing> displayed = new ArrayList<>();
    private ItemStack hoveredTooltipStack = ItemStack.EMPTY;

    public AdminManageScreen() {
        super(Component.literal("Gestion des enchères"));
    }

    /** Called by the network packet handler — reuses the current screen instance if it's already open. */
    public static void openOrRefresh() {
        Minecraft mc = Minecraft.getInstance();
        if (!(mc.screen instanceof AdminManageScreen)) {
            mc.setScreen(new AdminManageScreen());
        }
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

        listX = panelX + 16;
        listW = panelW - 32;

        searchBox = new EditBox(this.font, listX, panelY + ROW2_Y, listW, ROW2_H, Component.literal("Rechercher un item ou un vendeur..."));
        searchBox.setHint(Component.literal("Rechercher un item ou un vendeur..."));
        searchBox.setBordered(true);
        searchBox.setResponder(s -> refresh());
        addRenderableWidget(searchBox);

        refresh();
    }

    private void refresh() {
        displayed.clear();
        String query = searchBox != null ? searchBox.getValue().toLowerCase(Locale.ROOT) : "";
        for (AuctionListing listing : ClientAuctionData.getListings()) {
            if (!query.isEmpty()
                    && !listing.item.getHoverName().getString().toLowerCase(Locale.ROOT).contains(query)
                    && !listing.sellerName.toLowerCase(Locale.ROOT).contains(query)) continue;
            displayed.add(listing);
        }
        listScroll = 0;
    }

    private static String sellerDisplayName(AuctionListing listing) {
        return listing.isAdmin() ? "Admin" : listing.sellerName;
    }

    private void renderHead(GuiGraphics g, UUID sellerId, int x, int y, int size) {
        ResourceLocation texture = STEVE_SKIN;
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

        Theme.drawPanelBackground(g, panelX, panelY, panelW, panelH, BG);
        drawBorder(g, panelX, panelY, panelW, panelH, BORDER);

        renderHeader(g);
        renderList(g, mouseX, mouseY);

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
        g.drawString(this.font, "GESTION DES ", panelX + 40, panelY + 20, TEXT, false);
        int w1 = this.font.width("GESTION DES ");
        g.drawString(this.font, "ENCHÈRES", panelX + 40 + w1, panelY + 20, RED_BRIGHT, false);
        g.drawString(this.font, "Toutes les enchères, tous vendeurs confondus — outil d'administration.", panelX + 40, panelY + 36, TEXT_DIM, false);
    }

    private void renderList(GuiGraphics g, int mouseX, int mouseY) {
        g.drawString(this.font, "TOUTES LES ENCHÈRES ACTIVES", listX, panelY + TITLE_Y, TEXT, false);
        g.fill(listX, panelY + UNDERLINE_Y, listX + listW, panelY + UNDERLINE_Y + 2, RED);

        int headerY = panelY + TABLE_HEADER_Y;
        g.drawString(this.font, "ITEM", listX + 44, headerY, TEXT_MUTED, false);
        g.drawString(this.font, "VENDEUR", listX + listW - 400, headerY, TEXT_MUTED, false);
        g.drawString(this.font, "QTÉ", listX + listW - 260, headerY, TEXT_MUTED, false);
        g.drawString(this.font, "PRIX", listX + listW - 190, headerY, TEXT_MUTED, false);
        g.drawString(this.font, "FIN", listX + listW - 110, headerY, TEXT_MUTED, false);

        int top = panelY + LIST_Y;
        int bottom = panelY + panelH - 16;
        if (bottom <= top) return;

        g.enableScissor(listX, top, listX + listW, bottom);
        int y = top - listScroll;
        for (AuctionListing listing : displayed) {
            if (y + ROW_H >= top && y <= bottom) {
                boolean hovering = mouseX >= listX && mouseX <= listX + listW && mouseY >= Math.max(y, top)
                        && mouseY <= Math.min(y + ROW_H, bottom);
                if (hovering) g.fill(listX, y, listX + listW, y + ROW_H, PANEL_LIGHT);

                renderItemWithTooltip(g, listing.item, listX + 6, y + (ROW_H - 16) / 2, mouseX, mouseY);
                g.drawString(this.font, listing.item.getHoverName().getString(), listX + 44, y + 4, TEXT, false);

                renderHead(g, listing.sellerId, listX + 44, y + 17, 12);
                g.drawString(this.font, sellerDisplayName(listing), listX + 60, y + 19, TEXT_DIM, false);

                String qtyStr = listing.infinite ? "\u221e" : String.valueOf(listing.quantity);
                g.drawString(this.font, qtyStr, listX + listW - 260, y + 16, TEXT_DIM, false);
                g.drawString(this.font, String.format(Locale.ROOT, "%.2f $", listing.pricePerUnit), listX + listW - 190, y + 16, GREEN, false);
                String endStr = listing.permanent ? "\u221e" : "actif";
                g.drawString(this.font, endStr, listX + listW - 110, y + 16, TEXT_DIM, false);

                g.fill(listX + listW - 80, y + 6, listX + listW - 6, y + 32, RED);
                g.drawCenteredString(this.font, "SUPPRIMER", listX + listW - 43, y + 13, TEXT);
            }
            y += ROW_H;
        }
        g.disableScissor();

        if (displayed.isEmpty()) {
            g.drawString(this.font, "Aucune enchère active.", listX, top + 4, TEXT_MUTED, false);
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
        if (button == 0 && handleRemoveClick(mouseX, mouseY)) return true;
        return super.mouseClicked(mouseX, mouseY, button);
    }

    private boolean handleRemoveClick(double mouseX, double mouseY) {
        int top = panelY + LIST_Y, bottom = panelY + panelH - 16;
        if (mouseX < listX || mouseX > listX + listW || mouseY < top || mouseY > bottom) return false;

        int y = top - listScroll;
        for (AuctionListing listing : displayed) {
            int btnX1 = listX + listW - 80, btnX2 = listX + listW - 6, btnY1 = y + 6, btnY2 = y + 32;
            if (mouseX >= btnX1 && mouseX <= btnX2 && mouseY >= btnY1 && mouseY <= btnY2 && y + ROW_H >= top && y <= bottom) {
                NetworkHandler.sendToServer(new AdminRemoveListingPacket(listing.id));
                return true;
            }
            y += ROW_H;
        }
        return false;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        int top = panelY + LIST_Y, bottom = panelY + panelH - 16;
        if (mouseX >= listX && mouseX <= listX + listW && mouseY >= top && mouseY <= bottom) {
            int totalHeight = displayed.size() * ROW_H;
            int maxScroll = Math.max(0, totalHeight - (bottom - top));
            listScroll = Math.max(0, Math.min(maxScroll, (int) (listScroll - delta * 24)));
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, delta);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
