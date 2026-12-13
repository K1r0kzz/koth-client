package dev.koth.mixin;

import net.minecraft.client.option.KeyBinding;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** chat-v4 KeyBinding.onTick(n) writes pressTime (Yarn timesPressed). */
@Mixin(KeyBinding.class)
public interface SimonKeyBindingAccessor {
    @Accessor("timesPressed")
    void simon$setTimesPressed(int timesPressed);

    @Accessor("timesPressed")
    int simon$getTimesPressed();

    /**
     * Raw KeyBinding.pressed. kothcombat's KeyBindingMixin makes isPressed() of the movement keys return the last
     * processed PlayerInput; chat-v4 reads the binding's own state.
     */
    @Accessor("pressed")
    boolean simon$isPressedRaw();
}
