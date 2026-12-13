package dev.koth.hud;

import dev.koth.client.*;
import dev.koth.config.*;
import dev.koth.module.*;
import dev.koth.module.combat.*;
import dev.koth.module.visual.sky.*;
import dev.koth.module.visual.wings.*;
import dev.koth.module.visual.halo.*;
import dev.koth.render.*;
import dev.koth.ui.*;
import dev.koth.ui.screen.*;

import dev.koth.client.KothClient;

import java.util.List;
import java.util.Locale;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.Identifier;

/** The same card geometry and typography drive the live HUD and its editor preview. */
public final class KothHudCards {
    public static final int HEADER = 19;
    public static final int ROW = 18;
    public static final int CARD_WIDTH = 112;
    public static final int STATUS_WIDTH = 155;
    public static final int STATUS_HEIGHT = 20;
    private static final int STATUS_TYPE = 8;
    private static final int STATUS_INSET = 27;
    private static final int HAIRLINE = 0x1FFFFFFF;
    public enum Icon {
        MONITOR(-1,48,48), BRAND(0,48,28), PLAYER(1,42,48), SERVER(2,48,29), CLOCK(3,46,48),
        MODULE(4,47,48), COMBAT(7,48,45), MOVEMENT(8,38,48), REGENERATION(9,48,47),
        STRENGTH(10,48,39), POISON(11,32,48);

        public final Identifier texture;
        public final int width, height;

        Icon(int index, int width, int height) {
            this.texture = Identifier.of("kothclient", index == 0 ? "textures/hud/cards/koth-liquid-brand.png" : "textures/hud/cards/icon-" + index + ".png");
            this.width = index == 0 ? 1280 : width;
            this.height = index == 0 ? 1280 : height;
        }

        public void draw(DrawContext g, int x, int y, int size, int color) {
            if(this==MONITOR||this==SERVER||this==CLOCK){
                KothHudSymbols.draw(g,this==MONITOR?KothHudSymbols.Symbol.MONITOR:this==SERVER?KothHudSymbols.Symbol.CLOUD:KothHudSymbols.Symbol.CLOCK,x,y,size,color);return;
            }
            int w = Math.round(size * width / (float)Math.max(width, height));
            int h = Math.round(size * height / (float)Math.max(width, height));
            g.drawTexture(RenderPipelines.GUI_TEXTURED, texture, x + (size - w) / 2, y + (size - h) / 2,
                0, 0, w, h, width, height, width, height, color);
        }
    }

    public record Entry(Icon icon, String label, String value, Identifier effectTexture) {
        public Entry(Icon icon,String label,String value){this(icon,label,value,null);}
    }
    public record Status(String player, String server, String clock, boolean brand, String performance) {
        public Status(String player,String server,String clock,boolean brand){this(player,server,clock,brand,"");}
        public int performanceWidth(KothTypography type){return performance.isEmpty()?0:fieldWidth(type,performance,54);}
        public int playerWidth(KothTypography type) { return fieldWidth(type, player, 80)+2; }
        public int serverWidth(KothTypography type) { return server.isEmpty() ? 0 : fieldWidth(type, server, 96); }
        public int clockWidth(KothTypography type) {
            return clock.isEmpty() ? 0 : STATUS_INSET + Math.max(type.width(clock, STATUS_TYPE, true),
                type.width("00:00", STATUS_TYPE, true) + 2);
        }
        public int width(KothTypography type) { return (brand ? 23 : 0) + playerWidth(type) + performanceWidth(type) + serverWidth(type) + clockWidth(type); }

        private static int fieldWidth(KothTypography type, String content, int max) {
            return STATUS_INSET + Math.min(max, type.width(content, STATUS_TYPE, true));
        }
    }

    private static Status previewStatus;

    /** Sample status card for the HUD editor, with the name of whoever is playing. */
    public static Status previewStatus() {
        String name = "Player";
        try {
            var session = net.minecraft.client.MinecraftClient.getInstance().getSession();
            if (session != null && session.getUsername() != null && !session.getUsername().isBlank()) name = session.getUsername();
        } catch (RuntimeException ignored) {
        }
        if (previewStatus == null || !previewStatus.player().equals(name))
            previewStatus = new Status(name, "play.example.net", "20:40", false, "187 FPS");
        return previewStatus;
    }

    public static final List<Entry> PREVIEW_POTIONS = List.of(
        new Entry(Icon.REGENERATION, "Regeneration 2", "0:24"), new Entry(Icon.STRENGTH, "Strength 3", "1:46"),
        new Entry(Icon.POISON, "Poison", "0:19"));
    public static final List<Entry> PREVIEW_KEYS = List.of(
        new Entry(Icon.MODULE, "NameTags", "N"), new Entry(Icon.COMBAT, "KillAura", "R"), new Entry(Icon.MOVEMENT, "Speed", "V"));

    private KothHudCards() {}

    public static void fps(DrawContext g, KothTypography type, String value, int accent) {
        g.fill(6, 6, 8, 10, accent);
        type.draw(g, value, 11, 3, 7, 0xFFE7ECEE, true);
    }

    public static void inventoryGrid(DrawContext g) {
        for (int column = 1; column < 9; column++) {
            int x = 4 + column * 17;
            g.fill(x, 5, x + 1, 53, 0x12FFFFFF);
        }
        for (int row = 1; row < 3; row++) {
            int y = 3 + row * 17;
            g.fill(5, y, 157, y + 1, 0x12FFFFFF);
        }
    }

    public static int effectsHeight(int rows){return 13+Math.max(1,rows)*14;}

    public static int height(int rows) { return HEADER + Math.max(1, rows) * ROW; }

    public static void list(DrawContext g, KothPaint paint, KothTypography type, String title, List<Entry> entries,
                     int accent, int opacity, boolean selected) {
        boolean effects=title.equals("Potions");
        int width=effects?80:CARD_WIDTH,header=effects?13:HEADER,row=effects?14:ROW;
        int h=header+Math.max(1,entries.size())*row;
        int surface = surface(accent, opacity);
        int line = effects?0x45FFFFFF:0x14FFFFFF;
        int icon = mix(0xFFE1E7E7, accent, .78f);
        int muted = mix(0xFFADB7BA, accent, .21f);
        paint.hudPlate(g, 0, 0, width, h, effects?6:8, surface, selected ? accent : HAIRLINE, 255);
        if(effects)ink(g,type,"EFFECTS LIST",4,2,6,0xFFF8F7FC,true);
        else {Icon.MODULE.draw(g,7,6,7,accent|0xFF000000);ink(g,type,title,20,3,8,0xFFF8F7FC,true);}
        for (int i = 0; i < entries.size(); i++) {
            Entry entry = entries.get(i);
            int y = header + i * row;
            g.fill(4, y, width - 4, y + 1, line);
            if(effects&&entry.effectTexture!=null)g.drawTexture(RenderPipelines.GUI_TEXTURED,entry.effectTexture,4,y+3,0,0,8,8,18,18,18,18);
            else if (entry.icon != null) entry.icon.draw(g, effects?4:7, y + 4, effects?6:7, icon);
            int font=effects?6:7;
            String value = type.fit(entry.value, effects?25:35, font, false);
            int valueWidth = type.width(value, font, false);
            String label = type.fit(entry.label, width - (effects?15:20) - valueWidth - (effects?6:12), font, true);
            ink(g,type,label,effects?14:20,y+3,font,0xFFF6F4FA,true);
            if (!effects && title.equals("Keybinds") && !value.isEmpty()) {
                // Bound key as a keycap in the accent colour (every listed module is switched on).
                int capX = width - 8 - valueWidth - 4;
                paint.hudPlate(g, capX, y + 2, valueWidth + 8, ROW - 4, 3, surface(accent, 30), accent | 0xFF000000, 255);
                type.draw(g, value, capX + 4, y + 3, font, mix(accent | 0xFF000000, 0xFFFFFFFF, .35f), true);
            } else
            type.draw(g, value, width - (effects?4:8) - valueWidth, y + 3, font, effects?accent:muted, false);
        }
    }

    public static void status(DrawContext g, KothPaint paint, KothTypography type, Status status,
                       int accent, int opacity, boolean selected) {
        int surface = surface(accent, opacity);
        int icon = accent | 0xFF000000;
        paint.hudPlate(g, 0, 0, status.width(type), STATUS_HEIGHT, 8, surface, selected ? accent : HAIRLINE, 255);
        int x = 0;
        if (status.brand) {
            segment(g, type, x, 23, Icon.BRAND, "", icon);
            x += 23;
        }
        int nameWidth = status.playerWidth(type);
        segment(g, type, x, nameWidth, Icon.PLAYER, status.player, icon);
        x += nameWidth;
        int performanceWidth=status.performanceWidth(type);
        if(performanceWidth>0){segment(g,type,x,performanceWidth,Icon.MONITOR,status.performance,icon);x+=performanceWidth;}
        int serverWidth = status.serverWidth(type);
        if (serverWidth > 0) segment(g, type, x, serverWidth, Icon.SERVER, status.server, icon);
        int clockWidth = status.clockWidth(type);
        if (clockWidth > 0) segment(g, type, x + serverWidth, clockWidth, Icon.CLOCK, status.clock, icon);
    }

    private static void segment(DrawContext g, KothTypography type, int x, int width, Icon glyph, String text, int accent) {
        if (x != 0) g.fill(x, 4, x + 1, STATUS_HEIGHT - 4, 0x3DFFFFFF);
        int iconX = text.isEmpty() ? x + (width - 9) / 2 : x + 7;
        if(glyph==Icon.PLAYER){
            var client=net.minecraft.client.MinecraftClient.getInstance();
            if(client.player!=null){
                var entry=client.getNetworkHandler()==null?null:client.getNetworkHandler().getPlayerListEntry(client.player.getUuid());
                var skin=entry==null?net.minecraft.client.util.DefaultSkinHelper.getSkinTextures(client.player.getUuid()):entry.getSkinTextures();
                net.minecraft.client.gui.PlayerSkinDrawer.draw(g,skin,x+6,4,12);
            }else glyph.draw(g,iconX,5,9,accent);
        }else glyph.draw(g, iconX, 5, 9, accent);
        int inset=glyph==Icon.PLAYER?22:20;
        ink(g,type,type.fit(text,width-inset-7,STATUS_TYPE,true),x+inset,4,STATUS_TYPE,0xFFF8F6FC,true);
    }

    public static void ink(DrawContext g,KothTypography type,String text,int x,int y,int size,int color,boolean bold) {
        type.draw(g,text,x,y+1,size,0x60000000,bold);
        type.draw(g,text,x,y,size,color,bold);
    }

    public static String shortKey(String key) {
        return key.replace("Right", "R").replace("Left", "L").replace("Control", "Ctrl").toUpperCase(Locale.ROOT);
    }

    public static int surface(int accent, int opacity) {
        return Math.round(opacity * 2.55f) << 24 | (accent & 0xFFFFFF);
    }

    public static int mix(int a, int b, float amount) {
        int r = Math.round((a >> 16 & 255) * (1 - amount) + (b >> 16 & 255) * amount);
        int g = Math.round((a >> 8 & 255) * (1 - amount) + (b >> 8 & 255) * amount);
        int bl = Math.round((a & 255) * (1 - amount) + (b & 255) * amount);
        return 0xFF000000 | r << 16 | g << 8 | bl;
    }
}
