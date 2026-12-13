package dev.koth.module.misc;

import com.google.gson.JsonParser;
import dev.koth.combat.PortModule;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.PlayerSkinDrawer;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.text.Text;
import net.minecraft.util.Util;
import net.minecraft.util.hit.EntityHitResult;

/**
 * Player Info: look a player up by name. Shows their Minecraft account (Mojang profile: real name and UUID), and,
 * when they are on your server, ping, game mode, health, armor and the items they wear and hold. Buttons open their
 * NameMC and Laby.net pages in your browser.
 */
public final class PlayerInfo extends PortModule {
    private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();

    public PlayerInfo() { super("Player Info"); }

    @Override public void onKey(int key, int action) {
        if (action != 1 || key < 0 || key != key("Open Key") || mc.currentScreen != null || !inGame()) return;
        String start = "";
        if (bool("Use Crosshair Player") && mc.crosshairTarget instanceof EntityHitResult hit && hit.getEntity() instanceof PlayerEntity player)
            start = player.getName().getString();
        mc.setScreen(new InfoScreen(null, start));
    }

    @Override public void onEnable() {
        if (key("Open Key") < 0) notice("Set an Open Key to open the player search");
    }

    /** Opens the search screen (also usable from other menus). */
    public static void open(Screen parent, String name) { MinecraftClient.getInstance().setScreen(new InfoScreen(parent, name)); }

    static final class InfoScreen extends Screen {
        private final Screen parent;
        private final String start;
        private TextFieldWidget field;
        private String searched = "", accountName, uuid, status = "Type a name and press Search";
        private int searchId;

        InfoScreen(Screen parent, String start) {
            super(Text.literal("Player Info"));
            this.parent = parent;
            this.start = start == null ? "" : start;
        }

        @Override protected void init() {
            int x = width / 2 - 150;
            field = new TextFieldWidget(textRenderer, x, 34, 210, 20, Text.literal("Player name"));
            field.setMaxLength(16);
            field.setText(searched.isEmpty() ? start : searched);
            addDrawableChild(field);
            setInitialFocus(field);
            addDrawableChild(ButtonWidget.builder(Text.literal("Search"), b -> search()).dimensions(x + 216, 34, 84, 20).build());
            int by = height - 30;
            addDrawableChild(ButtonWidget.builder(Text.literal("NameMC"), b -> browse("https://namemc.com/profile/")).dimensions(x, by, 72, 20).build());
            addDrawableChild(ButtonWidget.builder(Text.literal("Laby.net"), b -> browse("https://laby.net/@")).dimensions(x + 76, by, 72, 20).build());
            addDrawableChild(ButtonWidget.builder(Text.literal("Copy UUID"), b -> {
                if (uuid != null) client.keyboard.setClipboard(uuid);
            }).dimensions(x + 152, by, 72, 20).build());
            addDrawableChild(ButtonWidget.builder(Text.literal("Back"), b -> close()).dimensions(x + 228, by, 72, 20).build());
            if (searched.isEmpty() && !start.isEmpty()) search();
        }

        @Override public boolean keyPressed(net.minecraft.client.input.KeyInput input) {
            if (input.getKeycode() == org.lwjgl.glfw.GLFW.GLFW_KEY_ENTER && field.isFocused()) { search(); return true; }
            return super.keyPressed(input);
        }

        private String name() { return accountName != null ? accountName : searched; }

        private void browse(String base) {
            if (name().isEmpty()) return;
            Util.getOperatingSystem().open(URI.create(base + URLEncoder.encode(name(), StandardCharsets.UTF_8)));
        }

        private void search() {
            String name = field.getText().strip();
            if (!name.matches("[A-Za-z0-9_]{1,16}")) { status = "Names are 1-16 letters, numbers or _"; return; }
            searched = name;
            accountName = null;
            uuid = null;
            status = "Looking up " + name + "...";
            int id = ++searchId;
            var request = HttpRequest.newBuilder(URI.create("https://api.mojang.com/users/profiles/minecraft/" + name))
                .timeout(Duration.ofSeconds(8)).header("Accept", "application/json").GET().build();
            HTTP.sendAsync(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8)).whenComplete((response, failure) ->
                client.execute(() -> {
                    if (id != searchId) return;
                    if (failure != null) { status = "Couldn't reach Mojang (offline?)"; return; }
                    if (response.statusCode() == 404 || response.statusCode() == 204) { status = "No Minecraft account with that name (cracked or wrong name)"; return; }
                    if (response.statusCode() != 200) { status = "Mojang answered " + response.statusCode() + ", try again later"; return; }
                    try {
                        var json = JsonParser.parseString(response.body()).getAsJsonObject();
                        accountName = json.get("name").getAsString();
                        String raw = json.get("id").getAsString();
                        uuid = raw.length() == 32 ? raw.replaceFirst("(\\w{8})(\\w{4})(\\w{4})(\\w{4})(\\w{12})", "$1-$2-$3-$4-$5") : raw;
                        status = "Premium account found";
                    } catch (RuntimeException malformed) {
                        status = "Unexpected answer from Mojang";
                    }
                }));
        }

        @Override public void render(DrawContext g, int mouseX, int mouseY, float delta) {
            super.render(g, mouseX, mouseY, delta);
            g.drawCenteredTextWithShadow(textRenderer, title, width / 2, 14, 0xFFFFFFFF);
            int x = width / 2 - 150, y = 64;
            g.fill(x - 6, y - 6, x + 306, height - 40, 0x88000000);
            g.drawTextWithShadow(textRenderer, status, x, y, 0xFFB8B8B8);
            y += 14;
            if (searched.isEmpty()) return;
            List<String[]> rows = new ArrayList<>();
            rows.add(new String[]{"Name", name()});
            if (uuid != null) rows.add(new String[]{"UUID", uuid});

            PlayerListEntry entry = client.getNetworkHandler() == null ? null : client.getNetworkHandler().getPlayerListEntry(name());
            PlayerEntity player = null;
            if (client.world != null)
                for (PlayerEntity candidate : client.world.getPlayers())
                    if (candidate.getName().getString().equalsIgnoreCase(name())) { player = candidate; break; }
            if (entry == null) rows.add(new String[]{"This server", "Not online here"});
            else {
                rows.add(new String[]{"This server", "Online"});
                rows.add(new String[]{"Ping", entry.getLatency() + " ms"});
                if (entry.getGameMode() != null) rows.add(new String[]{"Game mode", pretty(entry.getGameMode().asString())});
                try { PlayerSkinDrawer.draw(g, entry.getSkinTextures(), x + 270, y, 28); } catch (RuntimeException ignored) {}
            }
            if (player != null) {
                rows.add(new String[]{"Health", String.format(Locale.ROOT, "%.1f / %.0f%s", player.getHealth(), player.getMaxHealth(),
                    player.getAbsorptionAmount() > 0 ? String.format(Locale.ROOT, "  (+%.0f absorption)", player.getAbsorptionAmount()) : "")});
                rows.add(new String[]{"Armor", String.format(Locale.ROOT, "%d  ·  toughness %.0f", player.getArmor(), player.getAttributeValue(EntityAttributes.ARMOR_TOUGHNESS))});
                rows.add(new String[]{"Distance", String.format(Locale.ROOT, "%.1f blocks", client.player.distanceTo(player))});
                boolean totem = player.getMainHandStack().isOf(Items.TOTEM_OF_UNDYING) || player.getOffHandStack().isOf(Items.TOTEM_OF_UNDYING);
                rows.add(new String[]{"Totem in hand", totem ? "Yes" : "No"});
            } else if (entry != null) rows.add(new String[]{"Gear", "Too far away to see"});

            for (String[] row : rows) {
                g.drawTextWithShadow(textRenderer, row[0], x, y, 0xFF8F8F8F);
                g.drawTextWithShadow(textRenderer, row[1], x + 90, y, 0xFFFFFFFF);
                y += 12;
            }
            if (player != null) {
                y += 6;
                g.drawTextWithShadow(textRenderer, "Wearing and holding", x, y, 0xFF8F8F8F);
                y += 12;
                EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND};
                int ix = x;
                for (EquipmentSlot slot : slots) {
                    ItemStack stack = player.getEquippedStack(slot);
                    g.fill(ix, y, ix + 18, y + 18, 0x55FFFFFF);
                    if (!stack.isEmpty()) {
                        g.drawItem(stack, ix + 1, y + 1);
                        g.drawStackOverlay(textRenderer, stack, ix + 1, y + 1);
                        if (mouseX >= ix && mouseX < ix + 18 && mouseY >= y && mouseY < y + 18)
                            g.drawItemTooltip(textRenderer, stack, mouseX, mouseY);
                    }
                    ix += 22;
                }
            }
        }

        private static String pretty(String value) {
            return value.isEmpty() ? value : Character.toUpperCase(value.charAt(0)) + value.substring(1).toLowerCase(Locale.ROOT);
        }

        @Override public void close() { client.setScreen(parent); }
    }
}
