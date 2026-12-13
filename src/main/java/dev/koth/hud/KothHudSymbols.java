package dev.koth.hud;

import dev.koth.client.*;
import dev.koth.config.*;
import dev.koth.module.*;
import dev.koth.module.combat.*;
import dev.koth.module.visual.sky.*;
import dev.koth.module.visual.wings.*;
import dev.koth.module.visual.halo.*;
import dev.koth.render.*;
import dev.koth.ui.*;
import dev.koth.ui.screen.*;

import dev.koth.client.KothClient;
import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import net.minecraft.*;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.util.Identifier;
/** Neutral outline symbols, rasterized once at 8x and tinted by the active theme. */
public final class KothHudSymbols {
 public enum Symbol {MONITOR,CLOUD,CLOCK,NAVIGATION,PREVIOUS,PLAY,PAUSE,NEXT,MUSIC}
 private static final Identifier[] ids=new Identifier[Symbol.values().length];
 public static void draw(DrawContext g,Symbol symbol,int x,int y,int size,int tint){
  int index=symbol.ordinal();
  if(ids[index]==null){
   int resolution=192;var bitmap=new BufferedImage(resolution,resolution,BufferedImage.TYPE_INT_ARGB);var p=bitmap.createGraphics();
   try{p.scale(8,8);p.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);p.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL,RenderingHints.VALUE_STROKE_PURE);p.setColor(Color.WHITE);p.setStroke(new BasicStroke(1.7f,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
    switch(symbol){
     case MONITOR->{p.draw(new RoundRectangle2D.Float(2.5f,3,19,13,1.4f,1.4f));p.draw(new Line2D.Float(12,16,12,20));p.draw(new Line2D.Float(7.5f,20,16.5f,20));}
     case CLOCK->{p.draw(new Ellipse2D.Float(3,3,18,18));p.draw(new Line2D.Float(12,6,12,12));p.draw(new Line2D.Float(12,12,16,14));}
     case CLOUD->{var path=new Path2D.Float();path.moveTo(6,18);path.curveTo(0,18,0,10,5.5f,9.5f);path.curveTo(6,2,16,2,17.5f,9.5f);path.curveTo(24,8,25,18,19,18);path.closePath();p.draw(path);}
     case NAVIGATION->{var path=new Path2D.Float();path.moveTo(3,10);path.lineTo(21,3);path.lineTo(14,21);path.lineTo(11,13);path.closePath();p.draw(path);p.draw(new Line2D.Float(11,13,21,3));}
     // Media transport glyphs are filled, so they stay crisp at the small HUD size.
     case PLAY->p.fill(roundedTriangle(7,4.5f,7,19.5f,19.5f,12));
     case PAUSE->{p.fill(new RoundRectangle2D.Float(6,4.5f,4.2f,15,2,2));p.fill(new RoundRectangle2D.Float(13.8f,4.5f,4.2f,15,2,2));}
     case PREVIOUS->{p.fill(new RoundRectangle2D.Float(4.5f,5,3,14,1.6f,1.6f));p.fill(roundedTriangle(19.5f,5,19.5f,19,8.5f,12));}
     // Beamed eighth notes, for the music card when there is no album art.
     case MUSIC->{p.fill(new Ellipse2D.Float(3.5f,15.5f,6.5f,5));p.fill(new Ellipse2D.Float(13.5f,13.5f,6.5f,5));p.draw(new Line2D.Float(9.2f,18,9.2f,5.5f));p.draw(new Line2D.Float(19.2f,16,19.2f,3.5f));p.setStroke(new BasicStroke(2.6f,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));p.draw(new Line2D.Float(9.2f,5.5f,19.2f,3.5f));}
     case NEXT->{p.fill(new RoundRectangle2D.Float(16.5f,5,3,14,1.6f,1.6f));p.fill(roundedTriangle(4.5f,5,4.5f,19,15.5f,12));}
    }
   }finally{p.dispose();}
   var image=new NativeImage(resolution,resolution,false);int[] px=bitmap.getRGB(0,0,resolution,resolution,null,0,resolution);for(int yy=0;yy<resolution;yy++)for(int xx=0;xx<resolution;xx++)image.setColorArgb(xx,yy,px[yy*resolution+xx]);
   ids[index]=Identifier.of("kothclient","hud/symbol_"+index);MinecraftClient.getInstance().getTextureManager().registerTexture(ids[index],new KothUiTexture(()->"KOTH outline HUD symbol",image));
  }
  g.drawTexture(RenderPipelines.GUI_TEXTURED,ids[index],x,y,0,0,size,size,192,192,192,192,tint);
 }
 private static java.awt.Shape roundedTriangle(float ax,float ay,float bx,float by,float cx,float cy){
  var path=new Path2D.Float();path.moveTo(ax,ay);path.lineTo(bx,by);path.lineTo(cx,cy);path.closePath();
  var area=new java.awt.geom.Area(path);area.add(new java.awt.geom.Area(new BasicStroke(1.6f,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND).createStrokedShape(path)));return area;
 }
 public static void close(){for(int i=0;i<ids.length;i++)if(ids[i]!=null){MinecraftClient.getInstance().getTextureManager().destroyTexture(ids[i]);ids[i]=null;}}
}
