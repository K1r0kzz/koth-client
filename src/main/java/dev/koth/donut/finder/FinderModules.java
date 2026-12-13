package dev.koth.donut.finder;

import dev.koth.addon.fx.event.impl.BlockUpdateEvent;
import dev.koth.addon.fx.event.impl.PacketReceiveNettyEvent;
import dev.koth.combat.PortModule;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientChunkEvents;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.minecraft.client.render.VertexConsumerProvider.Immediate;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.Vec3d;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Amethyst Bypass, Anti ESP Bypass, Player Bypass and Mei Mei: their chunk events, packets and world drawing. */
public final class FinderModules {
  private static final Logger LOG = LoggerFactory.getLogger("koth-finders");
  private static AmethystBypass amethyst;
  private static AntiEspBypass antiEsp;
  private static PlayerBypass players;
  private static MeiMei meiMei;
  private static boolean hooked;

  private FinderModules() {}

  public static void register(Consumer<PortModule> register) {
    amethyst = new AmethystBypass();
    antiEsp = new AntiEspBypass();
    players = new PlayerBypass();
    meiMei = new MeiMei();
    register.accept(amethyst);
    register.accept(antiEsp);
    register.accept(players);
    register.accept(meiMei);
    if (hooked) return;
    hooked = true;
    ClientChunkEvents.CHUNK_LOAD.register((world, chunk) -> {
      try {
        if (amethyst.isEnabled()) amethyst.dirty(chunk.getPos().x, chunk.getPos().z);
        if (players.isEnabled()) players.chunkLoaded(chunk);
        if (meiMei.isEnabled()) meiMei.dirty(chunk.getPos().x, chunk.getPos().z);
      } catch (RuntimeException error) {
        LOG.warn("Finder chunk load failed", error);
      }
    });
    ClientChunkEvents.CHUNK_UNLOAD.register((world, chunk) -> {
      try {
        if (amethyst.isEnabled()) amethyst.unloaded(chunk.getPos().x, chunk.getPos().z);
        if (players.isEnabled()) players.chunkUnloaded(chunk.getPos());
      } catch (RuntimeException error) {
        LOG.warn("Finder chunk unload failed", error);
      }
    });
    BlockUpdateEvent.TYPE.listen(FinderModules.class, event -> {
      if (event.pos == null) return;
      if (amethyst.isEnabled()) amethyst.dirty(event.pos.getX() >> 4, event.pos.getZ() >> 4);
      if (meiMei.isEnabled()) meiMei.dirty(event.pos.getX() >> 4, event.pos.getZ() >> 4);
    });
    PacketReceiveNettyEvent.TYPE.listen(FinderModules.class, event -> {
      try {
        if (event.packet != null && meiMei.isEnabled()) meiMei.packet(event.packet);
      } catch (RuntimeException error) {
        LOG.warn("Mei Mei packet failed", error);
      }
    });
    WorldRenderEvents.END_MAIN.register(FinderModules::render);
  }

  private static void render(WorldRenderContext context) {
    MatrixStack matrices = context.matrices();
    if (matrices == null || !(context.consumers() instanceof Immediate immediate)) return;
    boolean a = amethyst.isEnabled(), e = antiEsp.isEnabled(), p = players.isEnabled(), m = meiMei.isEnabled();
    if (!a && !e && !p && !m) return;
    Vec3d camera = context.worldState().cameraRenderState.pos;
    try {
      FinderRenderer.tick();
      if (a) amethyst.prepare();
      if (e) antiEsp.prepare();
      if (p) players.prepare();
      if (m) meiMei.prepare();
      FinderRenderer.draw(immediate, matrices, camera, glow -> {
        if (m) meiMei.draw(glow);
        if (p) players.draw(glow);
        if (e) antiEsp.draw(glow);
        if (a) amethyst.draw(glow);
      });
      if (m) meiMei.drawPictures(immediate, matrices, camera);
      if (p) players.drawBases(immediate, matrices, camera);
    } catch (RuntimeException error) {
      LOG.warn("Finder render failed", error);
    }
  }
}
