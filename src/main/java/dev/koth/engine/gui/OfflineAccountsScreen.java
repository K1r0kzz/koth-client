package dev.koth.engine.gui;

import dev.koth.engine.mixins.AccessorMinecraftClient;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.session.Session;
import net.minecraft.text.Text;

public final class OfflineAccountsScreen extends Screen {
   private final Screen parent;
   private final ArrayList<String> accounts = new ArrayList<>();
   private final Path path = FabricLoader.getInstance().getConfigDir().resolve("kothengine").resolve("offline-accounts.txt");
   private TextFieldWidget nameField;
   private int selected;
   private String status = "";

   public OfflineAccountsScreen(Screen parent) {
      super(Text.literal("Offline accounts"));
      this.parent = parent;

      try {
         if (Files.isRegularFile(this.path)) {
            for (String name : Files.readAllLines(this.path)) {
               if (valid(name) && !this.accounts.contains(name)) {
                  this.accounts.add(name);
               }
            }
         }
      } catch (IOException var4) {
         this.status = "Could not load saved accounts";
      }
   }

   private static boolean valid(String name) {
      return name != null && name.matches("[A-Za-z0-9_]{3,16}");
   }

   private void save() {
      try {
         Files.createDirectories(this.path.getParent());
         Files.write(this.path, this.accounts, StandardCharsets.UTF_8);
      } catch (IOException var2) {
         this.status = "Could not save accounts";
      }
   }

   private void add(String name) {
      if (!valid(name)) {
         this.status = "Use 3–16 letters, numbers or underscore";
      } else {
         if (!this.accounts.contains(name)) {
            this.accounts.add(name);
         }

         this.selected = this.accounts.indexOf(name);
         this.status = "Selected " + name;
         this.save();
      }
   }

   private void login() {
      if (this.accounts.isEmpty()) {
         this.status = "Create an account first";
      } else {
         String name = this.accounts.get(this.selected);
         UUID id = UUID.nameUUIDFromBytes(("OfflinePlayer:" + name).getBytes(StandardCharsets.UTF_8));
         ((AccessorMinecraftClient)this.client).koth$setSession(new Session(name, id, "", Optional.empty(), Optional.empty()));
         this.status = "Active: " + name + " (offline)";
      }
   }

   protected void init() {
      int x = this.width / 2 - 100;
      int y = this.height / 2 - 70;
      this.nameField = new TextFieldWidget(this.textRenderer, x, y, 200, 20, Text.literal("Username"));
      this.nameField.setMaxLength(16);
      this.addDrawableChild(this.nameField);
      this.addDrawableChild(ButtonWidget.builder(Text.literal("Add"), b -> this.add(this.nameField.getText())).dimensions(x, y + 25, 96, 20).build());
      this.addDrawableChild(ButtonWidget.builder(Text.literal("Generate random"), b -> {
         String n = "Koth" + Integer.toUnsignedString(ThreadLocalRandom.current().nextInt(), 36);
         this.add(n);
         this.nameField.setText(n);
      }).dimensions(x + 104, y + 25, 96, 20).build());
      this.addDrawableChild(ButtonWidget.builder(Text.literal("Previous"), b -> {
         if (!this.accounts.isEmpty()) {
            this.selected = Math.floorMod(this.selected - 1, this.accounts.size());
         }
      }).dimensions(x, y + 55, 96, 20).build());
      this.addDrawableChild(ButtonWidget.builder(Text.literal("Next"), b -> {
         if (!this.accounts.isEmpty()) {
            this.selected = (this.selected + 1) % this.accounts.size();
         }
      }).dimensions(x + 104, y + 55, 96, 20).build());
      this.addDrawableChild(ButtonWidget.builder(Text.literal("Log in offline"), b -> this.login()).dimensions(x, y + 105, 96, 20).build());
      this.addDrawableChild(ButtonWidget.builder(Text.literal("Delete"), b -> {
         if (!this.accounts.isEmpty()) {
            this.accounts.remove(this.selected);
            this.selected = Math.max(0, Math.min(this.selected, this.accounts.size() - 1));
            this.save();
         }
      }).dimensions(x + 104, y + 105, 96, 20).build());
      this.addDrawableChild(ButtonWidget.builder(Text.literal("Done"), b -> this.close()).dimensions(x, y + 130, 200, 20).build());
   }

   public void render(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
      super.render(context, mouseX, mouseY, deltaTicks);
      context.drawCenteredTextWithShadow(this.textRenderer, this.title, this.width / 2, this.height / 2 - 100, 16777215);
      context.drawCenteredTextWithShadow(
         this.textRenderer, this.accounts.isEmpty() ? "No saved accounts" : this.accounts.get(this.selected), this.width / 2, this.height / 2 + 14, 16777215
      );
      context.drawCenteredTextWithShadow(this.textRenderer, this.status, this.width / 2, this.height / 2 + 92, 11184810);
   }

   public void close() {
      this.client.setScreen(this.parent);
   }
}
