package dev.koth.mixin;

import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.screen.slot.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Pvp GuiHelper / FieldAccessor: the hovered slot and the screen origin of a handled screen. */
@Mixin(HandledScreen.class)
public interface HandledScreenAccessor {
    @Accessor("focusedSlot") Slot kothPort$focusedSlot();
    @Accessor("x") int kothPort$x();
    @Accessor("y") int kothPort$y();
}
