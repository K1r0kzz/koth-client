package dev.koth.mixin;

import dev.koth.client.*;
import dev.koth.config.*;
import dev.koth.hud.*;
import dev.koth.module.*;
import dev.koth.module.combat.*;
import dev.koth.module.visual.sky.*;
import dev.koth.module.visual.wings.*;
import dev.koth.module.visual.halo.*;
import dev.koth.render.*;
import dev.koth.ui.*;
import dev.koth.ui.screen.*;

import dev.koth.client.KothClient;
import dev.koth.module.KothSpotifyBridge;
import java.io.BufferedReader;
import java.io.IOException;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
@Pseudo
@Mixin(targets="dev.koth.engine.categories.visuals.SpotifyHUD$SpotifyDetector",remap=false) // relocation renames it in the release jar
abstract class SpotifyDetectorMixin {
 @Redirect(method="handleNoneUtf",at=@At(value="INVOKE",target="Ljava/io/BufferedReader;readLine()Ljava/lang/String;"),require=0)
 private static String koth$observeMedia(BufferedReader reader)throws IOException{
  String line=reader.readLine();KothSpotifyBridge.observe(line);return line;
 }
}
