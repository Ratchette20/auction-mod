package net.ahmod.auctionhouse.client.gui;

import net.ahmod.auctionhouse.client.ClientJobData;
import net.ahmod.auctionhouse.client.Theme;
import net.ahmod.auctionhouse.job.JobActionPacket;
import net.ahmod.auctionhouse.job.JobNetwork;
import net.ahmod.auctionhouse.job.JobReward;
import net.ahmod.auctionhouse.job.JobsSyncPacket;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.List;
import java.util.Locale;
import java.util.Map;

/** /jobs screen: job cards on the left, reward milestones of the selected job on the right. */
public class JobsScreen extends Screen {

    private final int BG = Theme.background(), PANEL = Theme.panel(), PANEL_LIGHT = Theme.panelLight();
    private final int BORDER = Theme.border(), ACCENT = Theme.accent(), ACCENT_BRIGHT = Theme.accentBright();
    private final int TEXT = Theme.text(), DIM = Theme.textDim(), GREEN = Theme.positive(), BAR_BG = Theme.background();

    private static final int CARD_H = 64, CARD_GAP = 6, BTN_W = 78, BTN_H = 18;

    private int px, py, pw, ph;
    private int listX, listY, listW, listH;
    private int rewX, rewY, rewW, rewH;
    private int selected = 0;
    private int scrollJobs = 0, scrollRewards = 0;

    public JobsScreen() {
        super(Component.literal("Métiers"));
    }

    @Override
    protected void init() {
        pw = Math.max(520, Math.min(900, width - 40));
        ph = Math.max(320, Math.min(520, height - 40));
        px = (width - pw) / 2;
        py = (height - ph) / 2;
        listX = px + 14;
        listY = py + 52;
        listW = Math.min(300, pw / 2 - 20);
        listH = ph - 52 - 14;
        rewX = listX + listW + 14;
        rewY = listY;
        rewW = px + pw - 14 - rewX;
        rewH = listH;
    }

    private List<JobsSyncPacket.Entry> jobs() { return ClientJobData.jobs; }

    // ------------------------------------------------------------------ rendering
    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        renderBackground(g);
        g.fill(px - 1, py - 1, px + pw + 1, py + ph + 1, BORDER);
        Theme.drawPanelBackground(g, px, py, pw, ph, BG);

        g.drawString(font, "Métiers", px + 14, py + 14, ACCENT_BRIGHT, false);
        String info = "Métiers actifs : " + ClientJobData.joinedCount() + " / " + ClientJobData.maxJobs;
        g.drawString(font, info, px + pw - 14 - font.width(info), py + 14, DIM, false);
        g.fill(px + 14, py + 34, px + pw - 14, py + 35, BORDER);

        if (selected >= jobs().size()) selected = Math.max(0, jobs().size() - 1);

        renderJobList(g, mx, my);
        renderRewards(g);
        super.render(g, mx, my, partial);
    }

    private void renderJobList(GuiGraphics g, int mx, int my) {
        g.enableScissor(listX, listY, listX + listW, listY + listH);
        List<JobsSyncPacket.Entry> list = jobs();
        for (int i = 0; i < list.size(); i++) {
            JobsSyncPacket.Entry e = list.get(i);
            int y = listY + i * (CARD_H + CARD_GAP) - scrollJobs;
            if (y + CARD_H < listY || y > listY + listH) continue;

            g.fill(listX - 1, y - 1, listX + listW + 1, y + CARD_H + 1, i == selected ? ACCENT : BORDER);
            g.fill(listX, y, listX + listW, y + CARD_H, i == selected ? PANEL_LIGHT : PANEL);

            g.drawString(font, e.name, listX + 10, y + 8, TEXT, false);
            String lvl = e.level >= e.maxLevel ? "Niveau " + e.level + " (MAX)" : "Niveau " + e.level + " / " + e.maxLevel;
            g.drawString(font, lvl, listX + 10, y + 22, DIM, false);

            // XP bar
            int barX = listX + 10, barY = y + CARD_H - 18, barW = listW - 20, barH = 8;
            g.fill(barX, barY, barX + barW, barY + barH, BAR_BG);
            double ratio = e.level >= e.maxLevel ? 1.0 : (e.xpNeeded <= 0 ? 0 : Math.min(1.0, e.xp / e.xpNeeded));
            g.fill(barX, barY, barX + (int) (barW * ratio), barY + barH, e.joined ? ACCENT_BRIGHT : Theme.textMuted());
            String xpText = e.level >= e.maxLevel ? "MAX" : trim(e.xp) + " / " + trim(e.xpNeeded) + " XP";
            g.drawString(font, xpText, barX, barY - 11, DIM, false);

            // join / leave button
            int bx = listX + listW - BTN_W - 8, by = y + 8;
            boolean hover = mx >= bx && mx < bx + BTN_W && my >= by && my < by + BTN_H
                    && my >= listY && my < listY + listH;
            g.fill(bx, by, bx + BTN_W, by + BTN_H, e.joined ? (hover ? 0xFF7A2A2A : 0xFF5A1E1E) : (hover ? ACCENT_BRIGHT : ACCENT));
            String label = e.joined ? "Quitter" : "Rejoindre";
            g.drawString(font, label, bx + (BTN_W - font.width(label)) / 2, by + 5, TEXT, false);
        }
        g.disableScissor();

        if (list.isEmpty()) {
            g.drawString(font, "Aucun métier n'est configuré.", listX, listY + 4, DIM, false);
        }
    }

    private void renderRewards(GuiGraphics g) {
        g.fill(rewX - 1, rewY - 1, rewX + rewW + 1, rewY + rewH + 1, BORDER);
        g.fill(rewX, rewY, rewX + rewW, rewY + rewH, PANEL);
        if (jobs().isEmpty()) return;

        JobsSyncPacket.Entry e = jobs().get(selected);
        g.drawString(font, "Récompenses - " + e.name, rewX + 10, rewY + 8, ACCENT_BRIGHT, false);
        int top = rewY + 26;

        g.enableScissor(rewX, top, rewX + rewW, rewY + rewH);
        int y = top - scrollRewards;
        if (e.rewards.isEmpty()) {
            g.drawString(font, "Aucune récompense définie.", rewX + 10, y, DIM, false);
        }
        for (Map.Entry<Integer, List<JobReward>> r : e.rewards.entrySet()) {
            boolean reached = r.getKey() <= e.level;
            int color = reached ? GREEN : TEXT;
            g.drawString(font, "Niveau " + r.getKey() + (reached ? "  (obtenu)" : ""), rewX + 10, y, reached ? GREEN : ACCENT_BRIGHT, false);
            y += 12;
            List<FormattedCharSequence> lines = font.split(describe(r.getValue()), rewW - 28);
            for (FormattedCharSequence line : lines) {
                g.drawString(font, line, rewX + 18, y, reached ? GREEN : DIM, false);
                y += 10;
            }
            y += 8;
        }
        contentHeightRewards = y + scrollRewards - top;
        g.disableScissor();
    }

    private int contentHeightRewards = 0;

    private static Component describe(List<JobReward> list) {
        MutableComponent c = Component.empty();
        boolean first = true;
        for (JobReward r : list) {
            if (!first) c.append(Component.literal(", "));
            first = false;
            switch (r.type) {
                case MONEY -> c.append(Component.literal("+" + String.format(Locale.US, "%,.2f", r.amount) + " $"));
                case ITEM -> {
                    ResourceLocation rl = ResourceLocation.tryParse(r.id);
                    Item item = rl == null ? null : ForgeRegistries.ITEMS.getValue(rl);
                    c.append(Component.literal(r.count + "x "));
                    c.append(item == null ? Component.literal(r.id) : new ItemStack(item).getHoverName());
                }
                case COMMAND -> c.append(Component.literal("Récompense spéciale"));
            }
        }
        return c;
    }

    private static String trim(double v) {
        return v == Math.floor(v) ? String.valueOf((long) v) : String.format(Locale.US, "%.1f", v);
    }

    // ------------------------------------------------------------------ input
    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button == 0 && mx >= listX && mx < listX + listW && my >= listY && my < listY + listH) {
            List<JobsSyncPacket.Entry> list = jobs();
            for (int i = 0; i < list.size(); i++) {
                int y = listY + i * (CARD_H + CARD_GAP) - scrollJobs;
                if (my < y || my >= y + CARD_H) continue;
                int bx = listX + listW - BTN_W - 8, by = y + 8;
                if (mx >= bx && mx < bx + BTN_W && my >= by && my < by + BTN_H) {
                    JobsSyncPacket.Entry e = list.get(i);
                    JobNetwork.sendToServer(new JobActionPacket(!e.joined, e.id));
                } else {
                    selected = i;
                    scrollRewards = 0;
                }
                return true;
            }
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double delta) {
        if (mx >= rewX && mx < rewX + rewW && my >= rewY && my < rewY + rewH) {
            int max = Math.max(0, contentHeightRewards - (rewH - 26));
            scrollRewards = (int) Math.max(0, Math.min(max, scrollRewards - delta * 14));
            return true;
        }
        if (mx >= listX && mx < listX + listW && my >= listY && my < listY + listH) {
            int max = Math.max(0, jobs().size() * (CARD_H + CARD_GAP) - listH);
            scrollJobs = (int) Math.max(0, Math.min(max, scrollJobs - delta * 20));
            return true;
        }
        return super.mouseScrolled(mx, my, delta);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
