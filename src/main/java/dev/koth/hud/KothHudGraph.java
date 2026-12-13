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
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.util.Arrays;
import net.minecraft.*;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.util.Identifier;

/** Two bounded, reusable graph textures. Rasterization occurs only when samples change; fractional UV scroll is evaluated every frame. */
public final class KothHudGraph implements AutoCloseable {
    private static final int RESOLUTION=4;
    private final Identifier[] ids=new Identifier[2];
    private final KothUiTexture[] textures=new KothUiTexture[2];
    private final int[] signatures=new int[2];
    private static int instances;
    public KothHudGraph(){int instance=instances++;for(int i=0;i<2;i++)ids[i]=Identifier.of("kothclient","hud/graph_"+instance+"_"+i);}
    public void draw(DrawContext g,int slot,float[] samples,int cursor,boolean preview,int x,int y,int w,int h,float maximum,int color,long sampledAt,boolean motion){
        int signature=31*(31*Arrays.hashCode(samples)+cursor)+color+(preview?1:0);
        if(textures[slot]==null||signatures[slot]!=signature){
            int rasterWidth=(w+2)*RESOLUTION;
            BufferedImage raster=new BufferedImage(rasterWidth,h*RESOLUTION,BufferedImage.TYPE_INT_ARGB);
            Graphics2D pen=raster.createGraphics();
            try{
                pen.scale(RESOLUTION,RESOLUTION);
                pen.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
                pen.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL,RenderingHints.VALUE_STROKE_PURE);
                Path2D.Float path=new Path2D.Float();boolean connected=false;
                float priorX=0,priorY=0;
                for(int i=0;i<=samples.length;i++){
                    float value=preview?maximum*(.5f+.05f*(float)Math.sin(i*.2)):samples[(cursor+Math.min(i,samples.length-1))%samples.length];
                    if(!Float.isFinite(value)){connected=false;continue;}
                    float px=.6f+(w-1.2f)*i/(samples.length-1f),py=.6f+(h-1.2f)*(1-Math.clamp(value/maximum,0,1));
                    if(!connected){path.moveTo(px,py);connected=true;}
                    else {float mid=(priorX+px)*.5f;path.curveTo(mid,priorY,mid,py,px,py);}
                    priorX=px;priorY=py;
                }
                pen.setColor(new Color(color,true));
                pen.setStroke(new BasicStroke(.9f,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));pen.draw(path);
            }finally{pen.dispose();}
            if(textures[slot]==null){
                textures[slot]=new KothUiTexture(()->"KOTH smooth HUD graph",new NativeImage(rasterWidth,h*RESOLUTION,false));
                MinecraftClient.getInstance().getTextureManager().registerTexture(ids[slot],textures[slot]);
            }
            NativeImage image=textures[slot].getImage();
            int[] pixels=raster.getRGB(0,0,rasterWidth,h*RESOLUTION,null,0,rasterWidth);
            for(int py=0;py<h*RESOLUTION;py++)for(int px=0;px<rasterWidth;px++)image.setColorArgb(px,py,pixels[py*rasterWidth+px]);
            textures[slot].upload();signatures[slot]=signature;
        }
        float phase=preview||!motion?0:scrollPhase(System.nanoTime(),sampledAt);
        float offset=phase*(w-1.2f)/(samples.length-1f)*RESOLUTION;
        g.drawTexture(RenderPipelines.GUI_TEXTURED,ids[slot],x,y,offset,0,w,h,w*RESOLUTION,h*RESOLUTION,(w+2)*RESOLUTION,h*RESOLUTION);
    }
    // Render-clock interpolation: no 10 Hz/tick cap; supports 120/144/240 Hz frame submission.
    public static float scrollPhase(long now,long sampledAt){return Math.clamp((now-sampledAt)/100_000_000f,0,1);}
    public void close(){for(int i=0;i<2;i++)if(textures[i]!=null){MinecraftClient.getInstance().getTextureManager().destroyTexture(ids[i]);textures[i]=null;}}
}
