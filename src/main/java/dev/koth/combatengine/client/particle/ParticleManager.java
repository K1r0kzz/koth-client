package dev.koth.combatengine.client.particle;

import dev.koth.combatengine.client.gfx.texture.TextureView;
import java.util.ArrayList;
import java.util.List;

public final class ParticleManager {
   private final List<Particle> particles = new ArrayList<>();
   private TextureView texture;

   public void initialize() {
   }

   public void add(Particle particle) {
      this.particles.add(particle);
   }

   public void tick(float tickDelta) {
      this.particles.removeIf(p -> {
         p.tick(tickDelta);
         return p.isDead();
      });
   }

   public List<Particle> getParticles() {
      return this.particles;
   }

   public TextureView getTexture() {
      return this.texture;
   }

   public void setTexture(TextureView texture) {
      this.texture = texture;
   }

   public void clear() {
      this.particles.clear();
   }
}
