package dev.koth.combatengine.client.modules.impl.world;

import dev.koth.combatengine.client.event.Subscribe;
import dev.koth.combatengine.client.event.input.HotbarKeyEvent;
import dev.koth.combatengine.client.event.input.MouseMovementEvent;
import dev.koth.combatengine.client.event.input.PlayerInputEvent;
import dev.koth.combatengine.client.event.input.UseKeyEvent;
import dev.koth.combatengine.client.event.interaction.BlockInteractEvent;
import dev.koth.combatengine.client.event.movement.MovementPacketEvent;
import dev.koth.combatengine.client.handlers.DeferredActionQueue;
import dev.koth.combatengine.client.handlers.rotation.RotationManager;
import dev.koth.combatengine.client.init.CatalogSettings;
import dev.koth.combatengine.client.init.CatalogText;
import dev.koth.combatengine.client.modules.Module;
import dev.koth.combatengine.client.modules.ModuleCategory;
import dev.koth.combatengine.client.modules.ModuleInfo;
import dev.koth.combatengine.client.settings.BooleanSetting;
import dev.koth.combatengine.client.settings.ChoiceSetting;
import dev.koth.combatengine.client.settings.RegistryListSetting;
import dev.koth.combatengine.client.settings.specialized.ScaffoldBlockListSetting;
import dev.koth.combatengine.client.utils.placement.ScaffoldController;
import java.util.function.Predicate;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.FallingBlock;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Direction.Axis;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.EmptyBlockView;

public class Scaffold extends Module {
   private static final CharSequence modeOption = CatalogText.literal("Legit");
   private static final CharSequence listTypeOption = CatalogText.literal("Whitelist");
   private static final CharSequence listTypeOption2 = CatalogText.literal("Blacklist");
   private static ChoiceSetting mode;
   private static BooleanSetting pitchCheck;
   private static ChoiceSetting listType;
   private static RegistryListSetting<Block> blocks = new ScaffoldBlockListSetting(CatalogText.literal("Blocks Selection"), () -> Registries.BLOCK);
   private ScaffoldController scaffoldController;
   private static String conditionsSection;
   private static String listTypeSection;
   private static String blocksSection;

   public Scaffold() {
      super(new ModuleInfo(CatalogText.literal("Scaffold"), CatalogText.literal("Module to assist with bridging"), ModuleCategory.WORLD));
   }

   @Override
   public void postInitialize() {
      this.scaffoldController = new ScaffoldController(this, new Predicate<Object>() {
         @Override
         public boolean test(Object ignored) {
            return Scaffold.mode.isSelected(Scaffold.modeOption);
         }
      });
      pitchCheck.description(CatalogText.literal("Only assist while looking down"));
      blocks.description(CatalogText.literal("Blocks the list applies to. An empty whitelist allows every block"));
      if (conditionsSection == null) {
         conditionsSection = "Conditions";
      }

      pitchCheck.tooltip(conditionsSection);
      if (listTypeSection == null) {
         listTypeSection = "Blocks";
      }

      listType.tooltip(listTypeSection);
      if (blocksSection == null) {
         blocksSection = "Blocks";
      }

      blocks.tooltip(blocksSection);
      this.settings.addAll(this.scaffoldController.getSettings());
   }

   @Override
   public boolean requiresMovementCorrection() {
      return true;
   }

   @Override
   public CharSequence getSuffix() {
      return mode.getValue();
   }

   public static boolean passesPitchCheck() {
      return !pitchCheck.getValue() || client.player.getPitch() > 0.0F;
   }

   public static boolean isAllowedStack(ItemStack stack) {
      if (!(stack.getItem() instanceof BlockItem blockItem)) {
         return false;
      } else if (!isSuitableBlock(blockItem.getBlock())) {
         return false;
      } else {
         boolean selected = blocks.isEntrySelected(blockItem.getBlock());
         return listType.isSelected(listTypeOption2) ? !selected : blocks.getSelectedCount() == 0 || selected;
      }
   }

   public static boolean isSuitableBlock(Block block) {
      if (block instanceof FallingBlock) {
         return false;
      } else {
         BlockState state = block.getDefaultState();
         if (state.getCollisionShape(EmptyBlockView.INSTANCE, BlockPos.ORIGIN).isEmpty()) {
            return false;
         } else {
            VoxelShape outline = state.getOutlineShape(EmptyBlockView.INSTANCE, BlockPos.ORIGIN);
            return Block.isFaceFullSquare(outline, Direction.DOWN) && outline.getMax(Axis.Y) >= 0.75;
         }
      }
   }

   @Override
   public void onEnable() {
      try {
         Class.forName(ScaffoldController.class.getName(), true, ScaffoldController.class.getClassLoader());
      } catch (ClassNotFoundException var4) {
         throw new IllegalStateException("Resolved class initialization failed", var4);
      }

      ScaffoldController controller = this.scaffoldController;

      try {
         Class.forName(ScaffoldController.class.getName(), true, ScaffoldController.class.getClassLoader());
      } catch (ClassNotFoundException var3) {
         throw new IllegalStateException("Resolved class initialization failed", var3);
      }

      controller.reset();
      super.onEnable();
   }

   @Override
   public void onDisable() {
      DeferredActionQueue.finish(this, false);

      try {
         Class.forName(RotationManager.class.getName(), true, RotationManager.class.getClassLoader());
      } catch (ClassNotFoundException var4) {
         throw new IllegalStateException("Resolved class initialization failed", var4);
      }

      RotationManager rotations = this.rotations();

      try {
         Class.forName(RotationManager.class.getName(), true, RotationManager.class.getClassLoader());
      } catch (ClassNotFoundException var3) {
         throw new IllegalStateException("Resolved class initialization failed", var3);
      }

      rotations.release(this);
      super.onDisable();
   }

   @Subscribe
   private void onPlayerInput(PlayerInputEvent event) {
      if (mode.isSelected(modeOption)) {
         this.scaffoldController.onPlayerInput(event);
      }
   }

   @Subscribe
   private void onMovementPacket(MovementPacketEvent.Post event) {
      if (mode.isSelected(modeOption)) {
         this.scaffoldController.onMovementPacket(event);
      }
   }

   @Subscribe
   private void onMouseMovement(MouseMovementEvent.Post event) {
      if (mode.isSelected(modeOption)) {
         this.scaffoldController.onMouseMovement(event);
      }
   }

   @Subscribe
   private void onHotbarKey(HotbarKeyEvent event) {
      if (mode.isSelected(modeOption)) {
         this.scaffoldController.onHotbarKey(event);
      }
   }

   @Subscribe
   private void onUseKey(UseKeyEvent event) {
      if (mode.isSelected(modeOption)) {
         this.scaffoldController.onUseKey(event);
      }
   }

   @Subscribe
   private void onBlockInteract(BlockInteractEvent.Post event) {
      if (mode.isSelected(modeOption)) {
         this.scaffoldController.onBlockInteract(event);
      }
   }

   public static void appendBootstrapSettings(Scaffold Module) {
      CatalogSettings.append(Module, mode);
      CatalogSettings.append(Module, pitchCheck);
      CatalogSettings.append(Module, listType);
      CatalogSettings.append(Module, blocks);
   }

   public static CharSequence bootstrapModeOption() {
      return modeOption;
   }

   public static CharSequence bootstrapListTypeOption() {
      return listTypeOption;
   }

   public static CharSequence bootstrapListTypeOption2() {
      return listTypeOption2;
   }

   public static void assignBootstrapSettings(Scaffold Module, BooleanSetting preparedPitchCheck, ChoiceSetting preparedMode, ChoiceSetting preparedListType) {
      pitchCheck = preparedPitchCheck;
      mode = preparedMode;
      listType = preparedListType;
   }
}
