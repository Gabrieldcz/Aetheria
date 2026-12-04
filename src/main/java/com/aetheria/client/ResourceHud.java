package com.aetheria.client;

import com.aetheria.client.config.ClientPreferences;
import com.aetheria.client.ui.UiKit;
import com.aetheria.util.LevelCurve;
import net.fabricmc.api.*;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.PlayerSkinDrawer;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.text.Text;

/**
 * Painel de sinais vitais: barras segmentadas (marca menor por pedaço, entalhe dourado por pedaço maior), um fantasma de dano de jogo de luta que segura
 * e depois escoa, um clarão e um fragmento caindo para o pedaço perdido, e atual/máximo ao lado de cada barra. As contas do layout são espelhadas
 * pela simulação em Python nas notas de design do HUD, então mantenha os dois em sincronia ao mexer em pixels.
 */
@Environment(EnvType.CLIENT)
public final class ResourceHud {
    public static final int WIDTH=176, BX=19, BW=104, BH=9, ROW0=23, PITCH=12, HEIGHT=ROW0+4*PITCH+11;
    private static final int HEALTH=0,MANA=1,VIGOR=2,HUNGER=3,AIR=4,N=5,CHIPS=6;
    private static final float HOLD=.45F,CHIP_LIFE=.6F,POP_LIFE=.9F;
    // Estado de animação por barra (frações do máximo); a ordem dos índices bate com as linhas.
    private static final float[] shown=new float[N],ghost=new float[N],target=new float[N],hold=new float[N],flash=new float[N],popAge=new float[N];
    private static final double[] lastValue=new double[N],lastMax=new double[N],popAmount=new double[N];
    private static final float[][] chipA=new float[N][CHIPS],chipB=new float[N][CHIPS],chipAge=new float[N][CHIPS];
    private static final boolean[] ready=new boolean[N];
    private static float shake,clock,small=.75F;
    private static long previous;
    public static void reset(){ java.util.Arrays.fill(ready,false);for(float[] a:chipAge)java.util.Arrays.fill(a,CHIP_LIFE);java.util.Arrays.fill(popAge,POP_LIFE);shake=0;previous=0; }
    public static boolean active(){
        var mc=MinecraftClient.getInstance();
        return ClientPreferences.get().enabled && mc.player!=null && !mc.player.isSpectator() && !mc.options.hudHidden;
    }
    public static void render(DrawContext c,RenderTickCounter ticks){
        if(!active()) return;
        var mc=MinecraftClient.getInstance();
        if(mc.currentScreen instanceof com.aetheria.client.ui.AetheriaScreen) return;
        var prefs=ClientPreferences.get();var p=mc.player;var r=ClientResources.get();var font=mc.textRenderer;
        boolean motion=!prefs.reducedMotion;
        long now=System.nanoTime();float dt=previous==0?.016F:Math.min(.1F,(now-previous)/1e9F);previous=now;clock=(clock+dt)%3600;
        boolean air=p.isSubmergedInWater()||p.getAir()<p.getMaxAir();
        var hunger=p.getHungerManager();
        update(HEALTH,p.getHealth(),p.getMaxHealth(),dt,motion,true);
        update(MANA,r.mana(),r.maxMana(),dt,motion,true);
        update(VIGOR,r.vigor(),r.maxVigor(),dt,motion,true);
        update(HUNGER,hunger.getFoodLevel(),20,dt,motion,true);
        if(air)update(AIR,Math.max(0,p.getAir()),p.getMaxAir(),dt,motion,false);else ready[AIR]=false;
        shake=Math.max(0,shake-dt);

        String lang=mc.getLanguageManager().getLanguage();
        var stats=ClientStats.get();int lv=stats.level();
        if(lv!=levelValue||!LANG.equals(lang)){levelValue=lv;levelText=Text.translatable("hud.aetheria.level",lv).getString();}
        int armor=p.getArmor(),absorb=(int)Math.ceil(p.getAbsorptionAmount());
        if(armor!=extraArmor||absorb!=extraAbsorb||!LANG.equals(lang)){
            extraArmor=armor;extraAbsorb=absorb;String extra="";
            if(armor>0)extra=Text.translatable("hud.aetheria.armor",armor).getString();
            if(absorb>0)extra+=(extra.isEmpty()?"":"  ·  ")+Text.translatable("hud.aetheria.absorption",absorb).getString();
            extraText=extra;
        }
        LANG=lang;String extra=extraText,level=levelText;
        int rows=air?5:4,height=ROW0+rows*PITCH+(extra.isEmpty()?1:11);

        float scale=Math.min(prefs.hudScale,Math.max(.5F,(c.getScaledWindowWidth()-12F)/WIDTH));
        // Abaixo de 2 pixels físicos por unidade, um glifo em escala 0,75 borra, então o texto secundário volta ao tamanho cheio.
        small=mc.getWindow().getScaleFactor()*scale<2?1:.75F;
        var m=c.getMatrices();m.push();m.translate(6,6,0);m.scale(scale,scale,1);
        c.fill(1,2,WIDTH+1,height+2,0x38000000);
        com.mojang.blaze3d.systems.RenderSystem.enableBlend();
        c.setShaderColor(1,1,1,Math.max(.35F,prefs.opacity));
        c.drawGuiTexture(UiKit.FRAME_SMALL,-2,-2,WIDTH+4,height+4);
        c.setShaderColor(1,1,1,1);
        int nameX=7;
        if(prefs.portrait){PlayerSkinDrawer.draw(c,p.getSkinTextures().texture(),6,4,10);nameX=19;}
        int lw=font.getWidth(level);
        c.drawText(font,font.trimToWidth(p.getName().getString(),WIDTH-nameX-lw-14),nameX,5,0xffedddbf,true);
        c.drawText(font,level,WIDTH-7-lw,5,0xffe8c46a,true);
        // O progresso de nível também serve de divisor do cabeçalho; entalhes a cada quarto dão a ele a mesma linguagem de "pedaços" das barras.
        int base=LevelCurve.totalXpForLevel(lv),next=LevelCurve.xpToNextLevel(lv),xx=7,xw=WIDTH-14;
        float xp=next==0?1:Math.clamp((stats.xp()-base)/(float)next,0,1);
        c.fill(xx-1,15,xx+xw+1,18,0xff3a2e20);c.fill(xx,16,xx+xw,17,0xff15110c);
        int xpw=Math.round(xw*xp);if(xpw>0)c.fill(xx,16,xx+xpw,17,0xffe8c46a);
        for(int q=1;q<4;q++)c.fill(xx+xw*q/4,15,xx+xw*q/4+1,18,0xff8f7440);

        float hpFrac=target[HEALTH];
        int hpTop=p.hasStatusEffect(StatusEffects.WITHER)?0xff8d8494:p.hasStatusEffect(StatusEffects.POISON)?0xff9fd860:0xffff6a5c;
        int hpBot=p.hasStatusEffect(StatusEffects.WITHER)?0xff38303e:p.hasStatusEffect(StatusEffects.POISON)?0xff4a7e22:0xffb0202e;
        float speed=(float)(Math.PI*2*(1.1F+Math.max(0,.3F-hpFrac)*3));
        float hpDanger=hpFrac>.3F||hpFrac<=0?0:motion?.45F+.55F*(.5F+.5F*(float)Math.sin(clock*speed)):.7F;
        float beat=hpDanger>0&&motion?(float)Math.pow(Math.max(0,Math.sin(clock*speed)),6):0;
        float foodDanger=hunger.getFoodLevel()>6?0:motion?.25F+.35F*(.5F+.5F*(float)Math.sin(clock*4)):.4F;
        float shakeX=motion&&shake>0?(float)Math.sin(clock*70)*2*shake/.3F:0;
        row(c,font,HEALTH,ROW0,HEART,HEART_PAL,hpTop,hpBot,p.getHealth(),p.getMaxHealth(),hpDanger,beat,shakeX,0,prefs.numbers);
        row(c,font,MANA,ROW0+PITCH,CRYSTAL,CRYSTAL_PAL,0xff6cb4ff,0xff2443b4,r.mana(),r.maxMana(),0,0,0,0,prefs.numbers);
        row(c,font,VIGOR,ROW0+2*PITCH,BOLT,BOLT_PAL,0xffd8e46c,0xff3f9a3a,r.vigor(),r.maxVigor(),0,0,0,0,prefs.numbers);
        row(c,font,HUNGER,ROW0+3*PITCH,DRUMSTICK,DRUMSTICK_PAL,0xffffb45c,0xffbf561c,hunger.getFoodLevel(),20,foodDanger,0,0,hunger.getSaturationLevel()/20F,prefs.numbers);
        if(air)row(c,font,AIR,ROW0+4*PITCH,BUBBLE,BUBBLE_PAL,0xffb4ecf6,0xff3a8aa8,Math.max(0,p.getAir())/20D,p.getMaxAir()/20D,0,0,0,0,prefs.numbers);
        if(!extra.isEmpty()){m.push();m.translate(7,height-(small<1?9:10),0);m.scale(small,small,1);c.drawText(font,extra,0,0,0xffc9bda7,false);m.pop();}
        m.pop();
    }

    /** Avança uma barra: perdas ajustam o preenchimento na hora, congelam um fantasma por HOLD segundos, piscam e soltam um fragmento; ganhos entram suavemente. */
    private static void update(int i,double value,double max,float dt,boolean motion,boolean effects){
        float t=max<=0?0:(float)Math.clamp(value/max,0,1);
        for(int k=0;k<CHIPS;k++)chipAge[i][k]+=dt;
        popAge[i]+=dt;flash[i]=Math.max(0,flash[i]-dt*4);
        if(!ready[i]||max!=lastMax[i]||!motion){
            shown[i]=ghost[i]=target[i]=t;hold[i]=flash[i]=0;lastValue[i]=value;lastMax[i]=max;ready[i]=true;return;
        }
        double lost=lastValue[i]-value;lastValue[i]=value;
        if(t<target[i]-1e-4F){
            float before=Math.max(shown[i],t);
            ghost[i]=Math.max(ghost[i],before);hold[i]=HOLD;flash[i]=1;shown[i]=Math.min(shown[i],t);
            if(effects&&(before-t)*(BW-2)>=1){
                int slot=0;for(int k=1;k<CHIPS;k++)if(chipAge[i][k]>chipAge[i][slot])slot=k;
                chipA[i][slot]=t;chipB[i][slot]=before;chipAge[i][slot]=0;
            }
            // Perdas contínuas (corrida, oscilação da regeneração) nunca abrem um popup; um golpe de verdade abre, e golpes rápidos em sequência somam a ele.
            if(effects&&lost>0&&(popAge[i]<.35F||lost>=Math.max(1,max*.04))){popAmount[i]=popAge[i]<.35F?popAmount[i]+lost:lost;popAge[i]=0;}
            if(i==HEALTH)shake=.3F;
        }else shown[i]=Math.abs(t-shown[i])<.002F?t:shown[i]+(t-shown[i])*(1-(float)Math.exp(-8*dt));
        target[i]=t;
        if(hold[i]>0)hold[i]-=dt;
        else ghost[i]=Math.max(shown[i],ghost[i]-(ghost[i]-shown[i])*(1-(float)Math.exp(-5*dt))-.08F*dt);
    }

    private static void row(DrawContext c,TextRenderer font,int i,int y,String[] icon,int[] pal,int top,int bot,double value,double max,
                            float danger,float beat,float shakeX,float saturation,boolean full){
        var m=c.getMatrices();m.push();m.translate(shakeX,0,0);
        m.push();m.translate(6+4.5F,y+4.5F,0);m.scale(1+.2F*beat,1+.2F*beat,1);m.translate(-4.5F,-4.5F,0);
        icon(c,icon,pal,flash[i]*.8F);m.pop();
        int x=BX,w=BW,h=BH,ix=x+1,iy=y+1,iw=w-2,ih=h-2;
        c.fill(x-1,y-1,x+w+1,y+h+1,danger>0?lerp(0xff5a4630,0xffff3a30,danger):0xff5a4630);
        c.fill(x,y,x+w,y+h,0xff09080c);
        c.fillGradient(ix,iy,ix+iw,iy+ih,0xff221c18,0xff2e2620);
        c.fill(ix,iy,ix+iw,iy+1,0x66000000);
        int fp=Math.round(iw*shown[i]),gp=Math.round(iw*Math.max(ghost[i],shown[i])),tp=Math.round(iw*target[i]);
        // O fantasma é branco quente enquanto congelado e esfria para um tom pálido da barra conforme escoa.
        if(gp>fp)c.fill(ix+fp,iy,ix+gp,iy+ih,lerp(0xfff6e2c8,lerp(top,0xffffffff,.45F),Math.clamp(1-hold[i]/HOLD,0,1)*.8F));
        if(tp>fp)c.fill(ix+fp,iy,ix+tp,iy+ih,top&0xffffff|0x60000000);
        if(fp>0){
            c.fillGradient(ix,iy,ix+fp,iy+ih,top,bot);
            c.fill(ix,iy,ix+fp,iy+1,0x55ffffff);c.fill(ix,iy+ih-1,ix+fp,iy+ih,0x40000000);c.fill(ix+fp-1,iy,ix+fp,iy+ih,0x50ffffff);
        }
        if(saturation>0)c.fill(ix,iy+ih-1,ix+Math.round(iw*Math.min(1,saturation)),iy+ih,0xc0fff0a0);
        if(flash[i]>0&&gp>tp)c.fill(ix+tp,iy,ix+gp,iy+ih,(int)(flash[i]*230)<<24|0xffffff);
        double step=tickStep(max,iw),major=max/(step*5)>=1.5?step*5:0;
        for(double k=step;k<max-1e-4;k+=step){
            int px=ix+(int)Math.round(iw*k/max);
            if(major>0&&Math.abs(k/major-Math.round(k/major))<1e-4){
                c.fill(px,y-1,px+1,y,0xffe8c46a);c.fill(px,y+h,px+1,y+h+1,0xffe8c46a);
                c.fill(px,iy,px+1,iy+ih,0xd0000000);c.fill(px+1,iy,px+2,iy+ih,0x22ffffff);
            }else{
                c.fill(px,iy,px+1,iy+ih,0x90000000);c.fill(px+1,iy,px+2,iy+ih,0x18ffffff);c.fill(px,y+h,px+1,y+h+1,0xffa8875a);
            }
        }
        // O pedaço perdido se parte em até 4 cacos que caem rolando e somem (um vão de 1 px os separa).
        for(int k=0;k<CHIPS;k++){
            float age=chipAge[i][k];if(age>=CHIP_LIFE)continue;float life=age/CHIP_LIFE;
            int x0=ix+Math.round(iw*chipA[i][k]),x1=ix+Math.round(iw*chipB[i][k]),n=Math.max(1,Math.min(4,Math.round((x1-x0)/6F)));
            int col=(int)(Math.pow(1-life,1.5)*255)<<24|lerp(0xfffff2e0,top,life)&0xffffff;
            for(int j=0;j<n;j++){
                m.push();m.translate(((j-(n-1)/2F)*5+2)*age,(16+8*(j%2))*age*age+3*age,0);
                c.fill(x0+(x1-x0)*j/n,iy,x0+(x1-x0)*(j+1)/n-(n>1?1:0),iy+Math.round(ih*(1-life*.6F)),col);
                m.pop();
            }
        }
        int color=lerp(0xfff8f0e0,0xffff5a4a,danger);if(flash[i]>0)color=lerp(color,0xffffffff,flash[i]);
        int right=WIDTH-7;float tw=0;
        if(full){
            String tail="/"+(int)Math.ceil(max);tw=font.getWidth(tail)*small;
            m.push();m.translate(right-tw,small<1?y+3:y+1,0);m.scale(small,small,1);c.drawText(font,tail,0,0,0xff9a8c76,false);m.pop();
        }
        String cur=String.valueOf((int)Math.ceil(value));c.drawText(font,cur,Math.round(right-tw-font.getWidth(cur)),y+1,color,true);
        m.pop();
        float pop=popAge[i]/POP_LIFE;long amount=Math.round(popAmount[i]);
        if(pop<1&&amount>=1){
            m.push();m.translate(0,-8*popAge[i],0);
            c.drawText(font,"-"+amount,WIDTH+4,y+1,Math.max(4,(int)((1-pop*pop)*255))<<24|0xff6a5a,true);m.pop();
        }
    }

    /** Menor pedaço "redondo" que mantém no máximo 12 segmentos, cada um com pelo menos 5 px de largura (2 HP = um coração com 20 HP). */
    private static double tickStep(double max,int width){
        for(int s:STEPS)if(max/s<=12&&width*s/max>=5)return s;
        return Math.max(1,max);
    }
    private static final int[] STEPS={1,2,4,5,10,20,25,50,100,200,250,500,1000,2000,5000};

    private static void icon(DrawContext c,String[] rows,int[] pal,float flash){
        for(int y=0;y<rows.length;y++){
            String row=rows[y];
            for(int i=0;i<row.length();){
                char ch=row.charAt(i);int j=i;while(j<row.length()&&row.charAt(j)==ch)j++;
                int idx="oabc".indexOf(ch);
                if(idx>=0){int col=pal[idx];if(flash>0&&idx>0)col=lerp(col,0xffffffff,flash);c.fill(i,y,j,y+1,col);}
                i=j;
            }
        }
    }
    private static int lerp(int a,int b,float t){
        t=Math.clamp(t,0,1);int out=0;
        for(int s=0;s<32;s+=8){int ca=a>>>s&255,cb=b>>>s&255;out|=(Math.round(ca+(cb-ca)*t)&255)<<s;}
        return out;
    }
    // Ícones de 9x9 pixels: o contorno, a base, b realce, c sombra.
    private static final String[] HEART={"",".oo...oo.","obbo.oaao","obaaoaaco","oaaaaaaco",".oaaaaco.","..oaaco..","...oco...","....o...."},
            CRYSTAL={"....o....","...obo...","..obbao..",".obbaaco.","obaaaaaco",".oaaaaco.","..oaaco..","...oco...","....o...."},
            BOLT={"....oooo.","...obbo..","..obao...",".obaaoooo",".oaaaaaco","..oooaco.","....oco..","...oco...","...oo...."},
            DRUMSTICK={"....ooo..","...obbao.","..obaaaco","..oaaaaco","..oaaacco",".obocco..","obbo.....","obo......",".o......."},
            BUBBLE={"..ooooo..",".obbaaao.","obbaaaaco","obaaaaaco","oaaaaaaco","oaaaaacco",".oaaccco.","..ooooo.."};
    private static final int[] HEART_PAL={0xff2a0a0c,0xffe8414a,0xffffb3a8,0xff9c1a26},CRYSTAL_PAL={0xff0a1430,0xff4c8fff,0xffc4e4ff,0xff2346a8},
            BOLT_PAL={0xff1e1a06,0xffe8c84a,0xfffff4b0,0xff6aa63a},DRUMSTICK_PAL={0xff2a1406,0xffd9803a,0xffffc890,0xff9a4a1c},
            BUBBLE_PAL={0xff0a2430,0xff8fd6ea,0xffffffff,0xff3f8eb0};
    // O texto traduzido é resolvido quando muda (valor ou idioma), não a cada frame.
    private static String LANG="",levelText="",extraText="";private static int levelValue=-1,extraArmor=-1,extraAbsorb=-1;
    private ResourceHud(){}
}
