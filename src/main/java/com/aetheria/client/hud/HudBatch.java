package com.aetheria.client.hud;

import com.aetheria.client.hud.HudAtlas.Sprite;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.*;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;

/**
 * Draws pieces of the HUD atlas: every quad between two flushes goes to the card in one call. Positions are in the
 * units of the matrix on top of the stack when the piece is added, so a group can be moved and scaled as a whole.
 * Text is kept back and drawn in one go by {@link #finish}, over all the art.
 */
@Environment(EnvType.CLIENT)
public final class HudBatch {
    public static final Identifier ATLAS=Identifier.of("aetheria","textures/gui/hud/atlas.png");
    private static final Sprite WHITE=HudAtlas.get("white");
    private final Identifier texture;
    private DrawContext context;private BufferBuilder buffer;private boolean additive;private int quads;
    public HudBatch(){this(ATLAS);}
    public HudBatch(Identifier texture){this.texture=texture;}
    private record Line(TextRenderer font,String text,net.minecraft.text.OrderedText ordered,float x,float y,float scale,int align,int argb,boolean shadow){}
    private static net.minecraft.client.gl.ShaderProgram soft;
    /**
     * The HUD's own program (assets/aetheria/shaders/core/hud): the game's position_tex_color drops every texel under a
     * tenth of opacity, which cut a hard rim into the vignette and every soft shadow.
     */
    public static void init(){
        net.fabricmc.fabric.api.client.rendering.v1.CoreShaderRegistrationCallback.EVENT.register(context->
            context.register(Identifier.of("aetheria","hud"),VertexFormats.POSITION_TEXTURE_COLOR,program->soft=program));
    }
    private static net.minecraft.client.gl.ShaderProgram program(){return soft!=null?soft:GameRenderer.getPositionTexColorProgram();}
    private static final HudBatch SHARED=new HudBatch();
    /** One batch for the pieces that draw one after the other on the render thread (never inside each other). */
    public static HudBatch shared(){return SHARED;}
    private final java.util.ArrayList<Line> lines=new java.util.ArrayList<>();
    public void begin(DrawContext c){context=c;quads=0;lines.clear();}
    /** Sends what is left of the art, then every line of text queued since {@link #begin}. */
    public void finish(){
        flush();if(lines.isEmpty())return;
        var m=context.getMatrices();
        context.draw(()->{
            for(var l:lines){
                m.push();m.translate(l.x,l.y,0);m.scale(l.scale,l.scale,1);
                if(l.ordered!=null){int w=l.align==0?0:l.font.getWidth(l.ordered);context.drawText(l.font,l.ordered,l.align==0?0:l.align==1?-w/2:-w,0,l.argb,l.shadow);}
                else context.drawText(l.font,l.text,l.align==0?0:l.align==1?-l.font.getWidth(l.text)/2:-l.font.getWidth(l.text),0,l.argb,l.shadow);
                m.pop();
            }
        });
        lines.clear();
    }
    /** Quads sent since {@link #begin} (the cost report of the QA). */
    public int quads(){return quads;}
    private BufferBuilder buffer(boolean add){
        if(buffer!=null&&add!=additive)flush();
        if(buffer==null){context.draw();buffer=Tessellator.getInstance().begin(VertexFormat.DrawMode.QUADS,VertexFormats.POSITION_TEXTURE_COLOR);additive=add;}
        return buffer;
    }
    public void flush(){
        if(buffer==null)return;
        var built=buffer.endNullable();buffer=null;if(built==null)return;
        RenderSystem.setShaderTexture(0,texture);RenderSystem.setShader(HudBatch::program);
        RenderSystem.enableBlend();RenderSystem.disableDepthTest();RenderSystem.disableCull();
        if(additive)RenderSystem.blendFunc(GlStateManager.SrcFactor.SRC_ALPHA,GlStateManager.DstFactor.ONE);else RenderSystem.defaultBlendFunc();
        BufferRenderer.drawWithGlobalProgram(built);
        RenderSystem.defaultBlendFunc();RenderSystem.enableDepthTest();RenderSystem.enableCull();
    }
    private void quad(boolean add,float x0,float y0,float x1,float y1,float x2,float y2,float x3,float y3,float u0,float v0,float u1,float v1,float u2,float v2,float u3,float v3,int argb){
        if((argb>>>24)==0)return;
        var b=buffer(add);var m=context.getMatrices().peek().getPositionMatrix();quads++;
        b.vertex(m,x0,y0,0).texture(u0,v0).color(argb);b.vertex(m,x1,y1,0).texture(u1,v1).color(argb);
        b.vertex(m,x2,y2,0).texture(u2,v2).color(argb);b.vertex(m,x3,y3,0).texture(u3,v3).color(argb);
    }
    /** The whole piece with its origin at (x, y). */
    public void draw(Sprite s,float x,float y,float scale,int argb){crop(s,x,y,scale,0,0,1,1,argb,false);}
    public void glow(Sprite s,float x,float y,float scale,int argb){crop(s,x,y,scale,0,0,1,1,argb,true);}
    /**
     * Part of a piece: {@code l t r b} are in the units of the piece's own sheet, measured from its origin, and are
     * cut down to the piece (so the same numbers work for pieces trimmed differently).
     */
    public void window(Sprite s,float x,float y,float scale,float l,float t,float r,float b,int argb,boolean add){
        crop(s,x,y,scale,(l-s.ox())/s.w(),(t-s.oy())/s.h(),(r-s.ox())/s.w(),(b-s.oy())/s.h(),argb,add);
    }
    /** Part of a piece by fractions of its own picture (0..1 from its left and top). */
    public void crop(Sprite s,float x,float y,float scale,float l,float t,float r,float b,int argb,boolean add){
        l=MathHelper.clamp(l,0,1);r=MathHelper.clamp(r,0,1);t=MathHelper.clamp(t,0,1);b=MathHelper.clamp(b,0,1);
        if(r<=l||b<=t)return;
        float x0=x+(s.ox()+s.w()*l)*scale,x1=x+(s.ox()+s.w()*r)*scale,y0=y+(s.oy()+s.h()*t)*scale,y1=y+(s.oy()+s.h()*b)*scale;
        float u0=MathHelper.lerp(l,s.u0(),s.u1()),u1=MathHelper.lerp(r,s.u0(),s.u1()),v0=MathHelper.lerp(t,s.v0(),s.v1()),v1=MathHelper.lerp(b,s.v0(),s.v1());
        quad(add,x0,y0,x0,y1,x1,y1,x1,y0,u0,v0,u0,v1,u1,v1,u1,v0,argb);
    }
    /** The piece mirrored left to right about its origin. */
    public void mirrored(Sprite s,float x,float y,float scale,int argb){
        float x0=x-(s.ox()+s.w())*scale,x1=x-s.ox()*scale,y0=y+s.oy()*scale,y1=y+(s.oy()+s.h())*scale;
        quad(false,x0,y0,x0,y1,x1,y1,x1,y0,s.u1(),s.v0(),s.u1(),s.v1(),s.u0(),s.v1(),s.u0(),s.v0(),argb);
    }
    /**
     * The part of a piece between two angles round its origin (degrees clockwise from straight up, {@code to} past
     * {@code from}) and between two radii, in the piece's units: how a ring or a wing is filled.
     */
    public void sweep(Sprite s,float x,float y,float scale,float from,float to,float inner,float outer,int argb,boolean add){
        if(to-from<.05F)return;
        int steps=Math.max(1,MathHelper.ceil((to-from)/7.5F));float step=(to-from)/steps;
        float sin=MathHelper.sin(from*MathHelper.RADIANS_PER_DEGREE),cos=MathHelper.cos(from*MathHelper.RADIANS_PER_DEGREE);
        for(int i=1;i<=steps;i++){
            float a=(from+step*i)*MathHelper.RADIANS_PER_DEGREE,nsin=MathHelper.sin(a),ncos=MathHelper.cos(a);
            corner(s,inner*sin,-inner*cos);float ax=px,ay=py,au=pu,av=pv;
            corner(s,outer*sin,-outer*cos);float bx=px,by=py,bu=pu,bv=pv;
            corner(s,outer*nsin,-outer*ncos);float cx=px,cy=py,cu=pu,cv=pv;
            corner(s,inner*nsin,-inner*ncos);
            quad(add,x+ax*scale,y+ay*scale,x+px*scale,y+py*scale,x+cx*scale,y+cy*scale,x+bx*scale,y+by*scale,au,av,pu,pv,cu,cv,bu,bv,argb);
            sin=nsin;cos=ncos;
        }
    }
    private float px,py,pu,pv;
    /** A point of a sweep, held inside the piece's own picture, and the texel under it. */
    private void corner(Sprite s,float x,float y){
        px=MathHelper.clamp(x,s.ox(),s.ox()+s.w());py=MathHelper.clamp(y,s.oy(),s.oy()+s.h());
        pu=MathHelper.lerp((px-s.ox())/s.w(),s.u0(),s.u1());pv=MathHelper.lerp((py-s.oy())/s.h(),s.v0(),s.v1());
    }
    /**
     * The veil of a recovering ability: a square of half-side {@code half} about (x, y), of which the part still to
     * wait is covered, shrinking clockwise from the top as {@code left} goes from 1 to 0.
     */
    public void veil(float x,float y,float half,float left,int argb){
        left=MathHelper.clamp(left,0,1);if(left<=0)return;
        float from=360*(1-left),u=(WHITE.u0()+WHITE.u1())/2,v=(WHITE.v0()+WHITE.v1())/2;
        float a=from;edge(a,half);float lx=px,ly=py;
        while(a<360){
            float next=Math.min(360,(MathHelper.floor((a+45)/90)+1)*90-45);if(next<=a+.01F)next=Math.min(360,a+90);
            edge(next,half);
            quad(false,x,y,x+px,y+py,x+lx,y+ly,x+lx,y+ly,u,v,u,v,u,v,u,v,argb);
            lx=px;ly=py;a=next;
        }
    }
    /** The point of a square's edge in the direction of an angle. */
    private void edge(float degrees,float half){
        float sin=MathHelper.sin(degrees*MathHelper.RADIANS_PER_DEGREE),cos=-MathHelper.cos(degrees*MathHelper.RADIANS_PER_DEGREE),k=half/Math.max(Math.abs(sin),Math.abs(cos));
        px=sin*k;py=cos*k;
    }
    /** A flat rectangle of colour (a veil over the screen, a thin line): never an icon. */
    public void fill(float x0,float y0,float x1,float y1,int argb){
        float u=(WHITE.u0()+WHITE.u1())/2,v=(WHITE.v0()+WHITE.v1())/2;
        quad(false,x0,y0,x0,y1,x1,y1,x1,y0,u,v,u,v,u,v,u,v,argb);
    }
    /** A piece stretched over a rectangle (the screen vignette), a hair inside its edge so that nothing next to it shows. */
    public void stretch(Sprite s,float x0,float y0,float x1,float y1,int argb){
        float du=(s.u1()-s.u0())*.03F,dv=(s.v1()-s.v0())*.03F;
        quad(false,x0,y0,x0,y1,x1,y1,x1,y0,s.u0()+du,s.v0()+dv,s.u0()+du,s.v1()-dv,s.u1()-du,s.v1()-dv,s.u1()-du,s.v0()+dv,argb);
    }
    /**
     * A piece in three slices, centred on x: its ends keep their shape and its middle is stretched so that the whole
     * is {@code extra} units longer than the piece was painted (never shorter).
     */
    public void plate(Sprite s,float x,float y,float extra,float scale,int argb){
        extra=Math.max(0,extra);
        float fe=.42F,end=s.w()*fe,mid=s.w()*(1-2*fe)+extra,left=x-(s.w()+extra)/2*scale,top=y+s.oy()*scale,bottom=top+s.h()*scale;
        float ua=MathHelper.lerp(fe,s.u0(),s.u1()),ub=MathHelper.lerp(1-fe,s.u0(),s.u1());
        float x1=left+end*scale,x2=x1+mid*scale,x3=x2+end*scale;
        quad(false,left,top,left,bottom,x1,bottom,x1,top,s.u0(),s.v0(),s.u0(),s.v1(),ua,s.v1(),ua,s.v0(),argb);
        quad(false,x1,top,x1,bottom,x2,bottom,x2,top,ua,s.v0(),ua,s.v1(),ub,s.v1(),ub,s.v0(),argb);
        quad(false,x2,top,x2,bottom,x3,bottom,x3,top,ub,s.v0(),ub,s.v1(),s.u1(),s.v1(),s.u1(),s.v0(),argb);
    }
    /** Text at a scale, aligned (0 left, 1 centre, 2 right) on x; drawn by {@link #finish}, over the art. */
    public void text(TextRenderer font,String text,float x,float y,float scale,int align,int argb,boolean shadow){
        if((argb>>>24)>=4)lines.add(new Line(font,text,null,x,y,scale,align,argb,shadow));
    }
    public void text(TextRenderer font,net.minecraft.text.OrderedText text,float x,float y,float scale,int align,int argb,boolean shadow){
        if((argb>>>24)>=4)lines.add(new Line(font,null,text,x,y,scale,align,argb,shadow));
    }
    /** The piece turned about its origin, clockwise in degrees. */
    public void turned(Sprite s,float x,float y,float scale,float degrees,int argb){
        float c=MathHelper.cos(degrees*MathHelper.RADIANS_PER_DEGREE),n=MathHelper.sin(degrees*MathHelper.RADIANS_PER_DEGREE);
        float l=s.ox()*scale,t=s.oy()*scale,r=l+s.w()*scale,b=t+s.h()*scale;
        quad(false,x+l*c-t*n,y+l*n+t*c,x+l*c-b*n,y+l*n+b*c,x+r*c-b*n,y+r*n+b*c,x+r*c-t*n,y+r*n+t*c,s.u0(),s.v0(),s.u0(),s.v1(),s.u1(),s.v1(),s.u1(),s.v0(),argb);
    }
    /**
     * A bar of any length centred on x: the track in three slices and, inside it, the white filling tinted, from the
     * left up to {@code fraction} (and a paler {@code ghost} part beyond it, when that is larger).
     */
    public void bar(Sprite track,Sprite fill,float x,float y,float length,float scale,float fraction,float ghost,int tint,int ghostTint,int argb){
        float extra=length-64;plate(track,x,y,extra,scale,argb);
        float left=x-(length/2-1.3F)*scale,span=(length-2.6F)*scale,top=y-1.75F*scale,bottom=y+1.75F*scale,u=(fill.u0()+fill.u1())/2,v0=MathHelper.lerp(.3F,fill.v0(),fill.v1()),v1=MathHelper.lerp(.7F,fill.v0(),fill.v1());
        fraction=MathHelper.clamp(fraction,0,1);ghost=MathHelper.clamp(ghost,0,1);
        if(ghost>fraction)quad(false,left+span*fraction,top,left+span*fraction,bottom,left+span*ghost,bottom,left+span*ghost,top,u,v0,u,v1,u,v1,u,v0,ghostTint);
        if(fraction>0)quad(false,left,top,left,bottom,left+span*fraction,bottom,left+span*fraction,top,u,v0,u,v1,u,v1,u,v0,tint);
    }
    /**
     * A plate in nine slices over a rectangle: corners of {@code corner} units keep their shape. The piece must be
     * painted to the edge of its sheet (tools/generate_hud_textures.py: "panel").
     */
    public void panel(Sprite s,float x0,float y0,float x1,float y1,float corner,int argb){
        float k=Math.min(corner,Math.min((x1-x0)/2,(y1-y0)/2)),fu=corner/s.w(),fv=corner/s.h();
        float[] xs={x0,x0+k,x1-k,x1},ys={y0,y0+k,y1-k,y1};
        float[] us={s.u0(),MathHelper.lerp(fu,s.u0(),s.u1()),MathHelper.lerp(1-fu,s.u0(),s.u1()),s.u1()},vs={s.v0(),MathHelper.lerp(fv,s.v0(),s.v1()),MathHelper.lerp(1-fv,s.v0(),s.v1()),s.v1()};
        for(int j=0;j<3;j++)for(int i=0;i<3;i++){
            if(xs[i+1]<=xs[i]||ys[j+1]<=ys[j])continue;
            quad(false,xs[i],ys[j],xs[i],ys[j+1],xs[i+1],ys[j+1],xs[i+1],ys[j],us[i],vs[j],us[i],vs[j+1],us[i+1],vs[j+1],us[i+1],vs[j],argb);
        }
    }
    public static int alpha(int argb,float alpha){return (MathHelper.clamp(Math.round((argb>>>24)*alpha),0,255)<<24)|(argb&0xffffff);}
    public static int mix(int a,int b,float t){
        t=MathHelper.clamp(t,0,1);int out=0;
        for(int s=0;s<32;s+=8){int ca=a>>>s&255,cb=b>>>s&255;out|=(Math.round(ca+(cb-ca)*t)&255)<<s;}
        return out;
    }
}
