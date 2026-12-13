package dev.koth.donut.module;

/** The three old-client modules that were brought into KOTH. */
public final class ModuleManager {
  public static final ModuleManager INSTANCE = new ModuleManager();
  public final SusChunkFinderModule susChunkFinderModule = new SusChunkFinderModule();
  public final BlockESPModule blockESPModule = new BlockESPModule();
  public final DeepscanChunkFinderModule deepscanChunkFinderModule = new DeepscanChunkFinderModule();
  public final AntiEspEspModule antiEspEspModule = new AntiEspEspModule();

  private ModuleManager() {}
}
