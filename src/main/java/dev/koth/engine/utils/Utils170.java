package dev.koth.engine.utils;

import dev.koth.engine.gui.VertexGuiUtils;
import dev.koth.engine.render.FlameKothUtils;
import dev.koth.engine.render.GhostBuilderUtils;
import dev.koth.engine.render.KothRoundedUtils;
import dev.koth.engine.render.SamplerBuilderUtils;
import dev.koth.engine.render.TexBuilderUtils;
import dev.koth.engine.render.VertexBuilderUtils;

public class Utils170 {
   public static void update() {
      KothRoundedUtils.updateRegisterBuild();
      VertexGuiUtils.updateTriangleFan();
      VertexBuilderUtils.updateRegisterBuild();
      FlameKothUtils.updateRegisterBuild();
      TexBuilderUtils.update();
      SamplerBuilderUtils.update();
      GhostBuilderUtils.update();
   }
}
