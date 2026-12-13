package dev.koth.donut;

import dev.koth.combat.PortModule;
import dev.koth.donut.module.Module;
import dev.koth.donut.module.ModuleManager;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientChunkEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.minecraft.client.render.VertexConsumerProvider.Immediate;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.Vec3d;

/**
 * Sus Chunk Scanner, Block Scanner and Deepscan Chunk Finder, copied from the old client.
 * Each one runs as a KOTH module (DonutSMP category); the world drawing is the old client's.
 */
public final class DonutModules {
  private static boolean rendering;

  private DonutModules() {}

  public static void register(Consumer<PortModule> register) {
    ModuleManager modules = ModuleManager.INSTANCE;
    register.accept(new Bridge(modules.susChunkFinderModule));
    register.accept(new Bridge(modules.blockESPModule));
    register.accept(new Bridge(modules.deepscanChunkFinderModule));
    register.accept(new Bridge(modules.antiEspEspModule));
    if (!rendering) {
      rendering = true;
      WorldRenderEvents.END_MAIN.register(DonutModules::renderWorld);
      ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> reset());
      ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> reset());
      ClientChunkEvents.CHUNK_UNLOAD.register((world, chunk) ->
          modules.deepscanChunkFinderModule.deepscanWorker.apply(chunk.getPos().toLong()));
    }
  }

  /** Same as the old client on join / disconnect: forget the light data and finds of the last world. */
  private static void reset() {
    LightSectionCache.getInstance().update();
    ModuleManager.INSTANCE.susChunkFinderModule.suspiciousChunkScanner.update();
    LookupSupport3.update();
    ModuleManager.INSTANCE.antiEspEspModule.scanner.reset();
    AntiEspRenderer.reset();
  }

  private static void renderWorld(WorldRenderContext context) {
    WorldLabelRenderer.update();
    ModuleManager modules = ModuleManager.INSTANCE;
    MatrixStack matrices = context.matrices();
    if (matrices == null || !(context.consumers() instanceof Immediate immediate)) return;
    Vec3d camera = context.worldState().cameraRenderState.pos;
    try {
      if (modules.susChunkFinderModule.isEnabled()) LookupSupport3.apply(immediate, matrices, camera, modules.susChunkFinderModule);
      if (modules.deepscanChunkFinderModule.isEnabled()) DeepscanChunkRenderer.apply(immediate, matrices, camera, modules.deepscanChunkFinderModule);
      if (modules.antiEspEspModule.isEnabled()) AntiEspRenderer.apply(immediate, matrices, camera, modules.antiEspEspModule);
      if (modules.blockESPModule.isEnabled()) {
        BlockEntityScanner.apply(immediate, matrices, camera, modules.blockESPModule);
        WorldLabelRenderer.flush(immediate, matrices, camera);
      }
    } catch (RuntimeException error) {
      ClientInitializer.logger.warn("Donut module render failed", error);
    }
  }

  /** Runs one old-client module inside KOTH. */
  private static final class Bridge extends PortModule {
    private final Module module;

    Bridge(Module module) {
      super(module.name);
      this.module = module;
    }

    @Override
    public void onEnable() {
      module.onEnable();
    }

    @Override
    public void onDisable() {
      module.onDisable();
      if (module == ModuleManager.INSTANCE.susChunkFinderModule) SusFlagRenderer.clearLabels();
    }

    @Override
    public void onTick() {
      module.onTick();
    }

    @Override
    public void onRenderHud(net.minecraft.client.gui.DrawContext context, float tickDelta) {
      if (module == ModuleManager.INSTANCE.susChunkFinderModule) SusFlagRenderer.drawLabels(context, tickDelta);
    }
  }
}
