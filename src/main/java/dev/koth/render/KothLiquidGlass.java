package dev.koth.render;

import dev.koth.client.*;
import dev.koth.config.*;
import dev.koth.hud.*;
import dev.koth.module.*;
import dev.koth.module.combat.*;
import dev.koth.module.visual.sky.*;
import dev.koth.module.visual.wings.*;
import dev.koth.module.visual.halo.*;
import dev.koth.ui.*;
import dev.koth.ui.screen.*;

import dev.koth.client.KothClient;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.TextureFormat;
import net.minecraft.*;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.texture.AbstractTexture;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.util.Identifier;

/** One GPU-only scene copy per HUD frame at half resolution with a light, even blur, sampled only inside glass panels. */
public final class KothLiquidGlass {
    private static final Identifier IMAGE=Identifier.of("kothclient","hud/liquid_scene");
    private static final RenderPipeline PIPELINE=RenderPipeline.builder(RenderPipelines.POSITION_TEX_COLOR_SNIPPET)
        .withLocation(Identifier.of("kothclient","pipeline/liquid_hud"))
        .withVertexShader(Identifier.of("kothclient","core/liquid_hud"))
        .withFragmentShader(Identifier.of("kothclient","core/liquid_hud")).build();
    private static final Identifier PREVIEW_IMAGE=Identifier.of("kothclient","hud/liquid_preview");
    private static final RenderPipeline PREVIEW_PIPELINE=RenderPipeline.builder(RenderPipelines.POSITION_TEX_COLOR_SNIPPET)
        .withLocation(Identifier.of("kothclient","pipeline/liquid_hud_preview"))
        .withVertexShader(Identifier.of("kothclient","core/liquid_hud"))
        .withFragmentShader(Identifier.of("kothclient","core/liquid_hud"))
        .withShaderDefine("STATIC_SCENE").build();
    private static String previewKey, pendingPreviewKey;
    private static long previewStableSince;
    private static boolean preview;
    private static final RenderPipeline ARTWORK_PIPELINE=RenderPipeline.builder(RenderPipelines.POSITION_TEX_COLOR_SNIPPET)
        .withLocation(Identifier.of("kothclient","pipeline/hud_artwork"))
        .withVertexShader(Identifier.of("kothclient","core/liquid_hud"))
        .withFragmentShader(Identifier.of("kothclient","core/hud_artwork")).build();
    private static SceneTexture scene,blurX,filtered,previewBlurX,previewFiltered;
    private static KothUiTexture previewSource;
    private static final RenderPipeline BLUR_X=blurPipeline(true),BLUR_Y=blurPipeline(false);
    private static RenderPipeline blurPipeline(boolean horizontal){
        var p=RenderPipeline.builder().withLocation(Identifier.of("kothclient","pipeline/hud_blur_"+(horizontal?"x":"y")))
            .withVertexShader(Identifier.of("kothclient","core/hud_blur")).withFragmentShader(Identifier.of("kothclient","core/hud_blur"))
            .withSampler("Sampler0").withoutBlend().withDepthWrite(false).withDepthTestFunction(com.mojang.blaze3d.platform.DepthTestFunction.NO_DEPTH_TEST)
            .withCull(false).withVertexFormat(VertexFormats.EMPTY,com.mojang.blaze3d.vertex.VertexFormat.DrawMode.TRIANGLES);
        if(horizontal)p.withShaderDefine("HORIZONTAL");return p.build();
    }
    private static void blur(com.mojang.blaze3d.textures.GpuTextureView source,SceneTexture horizontal,SceneTexture output){
        var encoder=RenderSystem.getDevice().createCommandEncoder();var sampler=RenderSystem.getSamplerCache().get(FilterMode.LINEAR);
        try(var pass=encoder.createRenderPass(()->"KOTH HUD blur horizontal",horizontal.getGlTextureView(),java.util.OptionalInt.empty())){
            pass.setPipeline(BLUR_X);pass.bindTexture("Sampler0",source,sampler);pass.draw(0,3);
        }
        try(var pass=encoder.createRenderPass(()->"KOTH HUD blur vertical",output.getGlTextureView(),java.util.OptionalInt.empty())){
            pass.setPipeline(BLUR_Y);pass.bindTexture("Sampler0",horizontal.getGlTextureView(),sampler);pass.draw(0,3);
        }
    }
    /** open: between begin() and end(); the scene is only copied and blurred once a panel really uses it. */
    private static boolean open,available,failed;
    public static long copies;
    public static void begin() {
        available=false;preview=false;open=!failed;
        if(RenderCompat.limited()){failed=true;open=false;}
    }
    /** Copies and blurs the scene on the first panel of the frame. Nothing of the HUD is on it yet: GUI elements are drawn later. */
    private static void capture() {
        if(!open||available)return;
        open=false;
        // macOS / mobile: translucent material instead of live scene
        try {
            var client=MinecraftClient.getInstance();
            var source=client.getFramebuffer().getColorAttachment();
            if(source==null)return;
            int w=source.getWidth(0),h=source.getHeight(0);
            if(scene==null || scene.getGlTexture().getWidth(0)!=w || scene.getGlTexture().getHeight(0)!=h) {
                if(scene!=null){scene.close();blurX.close();client.getTextureManager().destroyTexture(IMAGE);}
                scene=new SceneTexture(w,h);blurX=new SceneTexture((w+1)/2,(h+1)/2);filtered=new SceneTexture((w+1)/2,(h+1)/2);
                client.getTextureManager().registerTexture(IMAGE,filtered);
            }
            RenderSystem.getDevice().createCommandEncoder().copyTextureToTexture(source,scene.getGlTexture(),0,0,0,0,0,w,h);
            blur(scene.getGlTextureView(),blurX,filtered);copies++;available=true;
        } catch(RuntimeException|LinkageError error) {
            failed=true;
            org.slf4j.LoggerFactory.getLogger("KOTH").warn("Liquid HUD scene unavailable; using translucent material",error);
        }
    }
    public static boolean draw(DrawContext g,int x,int y,int w,int h,int radius,int fill,int border,int opacity) {
        if(!preview)capture();
        if(!available && !preview)return false;
        int alpha=Math.round((fill>>>24)*opacity/255f);
        int curve=physicalRadius(g,radius),padding=2;
        int physicalPadding=Math.min(63,physicalRadius(g,padding));
        int metadata=physicalPadding+((border>>>24)>190?64:0);
        g.drawTexture(preview?PREVIEW_PIPELINE:PIPELINE,preview?PREVIEW_IMAGE:IMAGE,x-padding,y-padding,curve*2f,metadata*2f,w+padding*2,h+padding*2,1,1,1,1,alpha<<24|(fill&0xFFFFFF));
        return true;
    }
    private static int physicalRadius(DrawContext g,int radius){
        var pose=g.getMatrices();double scale=Math.max(Math.hypot(pose.m00(),pose.m01()),Math.hypot(pose.m10(),pose.m11()));
        double framebuffer=MinecraftClient.getInstance().getWindow().getFramebufferWidth()/(double)Math.max(1,g.getScaledWindowWidth());
        return Math.max(0,(int)Math.round(radius*scale*framebuffer));
    }
    public static void artwork(DrawContext g,Identifier image,int x,int y,int w,int h,int radius){
        g.drawTexture(ARTWORK_PIPELINE,image,x,y,physicalRadius(g,radius)*2f,0,w,h,1,1,1,1,0xFFFFFFFF);
    }
    public static void end() { open=false;available=false;preview=false; }
    /** True while panels drawn now sample the live scene (between begin() and end()). */
    public static boolean active() { if(!preview)capture(); return available && !preview; }
    /** Back to the live scene after a static preview ended inside the same frame (dashboard HUD editor). */
    public static void resume() { preview=false; available=scene!=null && !failed; }
    public static void usePreview() { preview=previewKey!=null; }
    public static void preparePreview(DrawContext g, java.awt.image.BufferedImage stage,int x,int y,int w,int h) {
        if(stage==null)return;
        var client=MinecraftClient.getInstance();
        int fw=client.getFramebuffer().getColorAttachment().getWidth(0),fh=client.getFramebuffer().getColorAttachment().getHeight(0);
        float ratio=fw/(float)g.getScaledWindowWidth();var pose=g.getMatrices();
        int px=Math.round((pose.m00()*x+pose.m10()*y+pose.m20())*ratio);
        int py=Math.round((pose.m01()*x+pose.m11()*y+pose.m21())*ratio);
        int pw=Math.round(w*pose.m00()*ratio),ph=Math.round(h*pose.m11()*ratio);
        String key=fw+":"+fh+":"+px+":"+py+":"+pw+":"+ph+":"+System.identityHashCode(stage);
        if(key.equals(previewKey))return;
        long now=System.nanoTime();
        // Window entrance/drag/resize must not upload a framebuffer-sized image every frame.
        if(!key.equals(pendingPreviewKey)){pendingPreviewKey=key;previewStableSince=now;return;}
        if(now-previewStableSince<100_000_000L)return;
        var bitmap=new java.awt.image.BufferedImage(fw,fh,java.awt.image.BufferedImage.TYPE_INT_ARGB);
        var pen=bitmap.createGraphics();
        pen.setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION,java.awt.RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        pen.drawImage(stage,px,py,pw,ph,null);pen.dispose();
        var image=new NativeImage(fw,fh,false);int[] pixels=bitmap.getRGB(0,0,fw,fh,null,0,fw);
        for(int iy=0;iy<fh;iy++)for(int ix=0;ix<fw;ix++)image.setColorArgb(ix,iy,pixels[iy*fw+ix]);
        if(previewSource!=null)previewSource.close();
        previewSource=new KothUiTexture(()->"KOTH static HUD preview",image);
        if(previewFiltered==null||previewFiltered.getGlTexture().getWidth(0)!=(fw+1)/2||previewFiltered.getGlTexture().getHeight(0)!=(fh+1)/2){
            if(previewFiltered!=null){previewBlurX.close();client.getTextureManager().destroyTexture(PREVIEW_IMAGE);}
            previewBlurX=new SceneTexture((fw+1)/2,(fh+1)/2);previewFiltered=new SceneTexture((fw+1)/2,(fh+1)/2);
            client.getTextureManager().registerTexture(PREVIEW_IMAGE,previewFiltered);
        }
        blur(previewSource.getGlTextureView(),previewBlurX,previewFiltered);
        previewKey=key;
    }
    public static void close() {
        available=false;open=false;
        if(scene!=null)MinecraftClient.getInstance().getTextureManager().destroyTexture(IMAGE);
        if(scene!=null)scene.close();if(blurX!=null)blurX.close();
        scene=null;blurX=null;filtered=null;failed=false;preview=false;
        if(previewKey!=null)MinecraftClient.getInstance().getTextureManager().destroyTexture(PREVIEW_IMAGE);
        if(previewSource!=null)previewSource.close();if(previewBlurX!=null)previewBlurX.close();
        previewSource=null;previewBlurX=null;previewFiltered=null;previewKey=null;pendingPreviewKey=null;
    }
    private static final class SceneTexture extends AbstractTexture {
        public SceneTexture(int w,int h) {
            var device=RenderSystem.getDevice();
            glTexture=device.createTexture(()->"KOTH Liquid HUD scene",GpuTexture.USAGE_COPY_DST|GpuTexture.USAGE_TEXTURE_BINDING|GpuTexture.USAGE_RENDER_ATTACHMENT,TextureFormat.RGBA8,w,h,1,1);
            glTextureView=device.createTextureView(glTexture);
            sampler=RenderSystem.getSamplerCache().get(FilterMode.LINEAR);
        }
    }
}
