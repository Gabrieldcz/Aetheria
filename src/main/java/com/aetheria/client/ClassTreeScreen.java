package com.aetheria.client;
import com.aetheria.character.*;
import com.aetheria.client.ui.*;
import com.aetheria.network.*;
import com.aetheria.tree.TreeRules;
import com.aetheria.util.AbilityMath;
import net.fabricmc.api.*;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import java.util.*;

/**
 * A árvore da classe (três especializações de doze nós cada) e a árvore compartilhada "Caminhos Comuns" em duas abas. Mova
 * arrastando, aproxime com a roda em torno do cursor, clique duas vezes ou Enter para aprender. Os nós disponíveis pulsam; o painel
 * lateral mostra os números exatos antes e depois de aprender.
 */
@Environment(EnvType.CLIENT)
public final class ClassTreeScreen extends AetheriaScreen {
    private static final int VX=14,VY=76,VW=384,VH=230,ROW=30,BRANCH=150,COL=40;
    private CharacterCatalog.Talent selected,hovered;private boolean general,resetConfirm;
    private float zoom=.8F,camX,camY=118,zoomT=.8F,camXT,camYT=118;private boolean fitted;
    private String lastClick="";private long lastClickTime;
    private static final Map<String,ItemStack> ICONS=new HashMap<>();
    public ClassTreeScreen(){super("screen.aetheria.class_tree",0);}
    private CharacterCatalog.Vocation vocation(){return CharacterCatalog.vocation(ClientCharacter.get().vocation());}
    public void selectNode(String id){var t=CharacterCatalog.talent(id);if(t!=null){selected=t;general=t.general();fitted=false;}}
    private List<CharacterCatalog.Talent> nodes(){var v=vocation();return general?CharacterCatalog.general():v==null?List.of():v.nodes();}
    private float tx(CharacterCatalog.Talent t){return general?(t.branch()-1.5F)*96+t.col()*30:(t.branch()<0?0:(t.branch()-1)*BRANCH)+t.col()*COL;}
    private float ty(CharacterCatalog.Talent t){return general?(t.row()-1)*38+24:t.row()*ROW;}
    private int sx(float x){return Math.round(VX+VW/2F+(x-camX)*zoom);}
    private int sy(float y){return Math.round(VY+18+(VH-18)/2F+(y-camY)*zoom);}
    private void fit(){float h=general?5*38+20:8*ROW+30;camXT=0;camYT=general?100:ROW*4;zoomT=Math.clamp(Math.min((VW-24)/(general?420F:440F),(VH-40)/h),.6F,1.2F);if(!fitted){zoom=zoomT;camX=camXT;camY=camYT;}fitted=true;}
    private Set<String> unlocked(){return Set.copyOf(ClientTree.get().unlocked());}
    private TalentRules.State state(CharacterCatalog.Talent t,Set<String> have){return TalentRules.state(t,ClientCharacter.get().vocation(),have,ClientTree.get().skillPoints(),ClientTree.get().level());}
    private static float radius(CharacterCatalog.Talent t){return switch(t.kind()){case "skill"->13;case "keystone","capstone"->14;case "mastery"->12;default->t.general()?11:10;};}
    @Override protected void renderPage(DrawContext c,int mx,int my,float delta){
        var v=vocation();if(v==null){UiKit.wrapped(c,textRenderer,Text.translatable("ui.aetheria.tree.choose_first"),45,100,450,UiKit.TEXT);UiKit.button(c,180,180,240,28,Text.translatable("ui.aetheria.tree.create_character"),true,true);return;}
        if(!fitted)fit();zoom=UiKit.approach(zoom,zoomT,.3F);camX=UiKit.approach(camX,camXT,.3F);camY=UiKit.approach(camY,camYT,.3F);
        var have=unlocked();int color=0xff000000|v.color();int points=ClientTree.get().skillPoints();
        if(selected==null||!TalentRules.usable(selected,v.id())||selected.general()!=general)selected=general?CharacterCatalog.general().getFirst():v.nodes().get(1);
        // Cabeçalho: abas, contador de pontos e redistribuição.
        UiKit.tab(c,14,50,112,20,Text.literal(CharLang.name(v)),UiKit.inside(mx,my,14,50,112,20),!general);
        UiKit.tab(c,130,50,112,20,Text.translatable("ui.aetheria.tree.common_paths"),UiKit.inside(mx,my,130,50,112,20),general);
        UiKit.text(c,textRenderer,"◆ "+points,252,56,points>0?UiKit.TEXT_GOLD:UiKit.TEXT_MUTED);UiKit.text(c,textRenderer,tr(points==1?"ui.aetheria.tree.point":"ui.aetheria.tree.points"),252+textRenderer.getWidth("◆ "+points)+3,56,UiKit.TEXT_MUTED);
        UiKit.button(c,316,50,82,20,Text.translatable(resetConfirm?"ui.aetheria.tree.reset_confirm":"ui.aetheria.tree.reset"),UiKit.inside(mx,my,316,50,82,20),true);
        // Janela de visualização, recortada em pixels reais da tela (o scissor ignora a transformação de escala da UI).
        c.fill(VX,VY,VX+VW,VY+VH,0xa0060b12);c.drawBorder(VX-1,VY-1,VW+2,VH+2,0xff2a3446);
        c.enableScissor(screenX(VX),screenY(VY),screenX(VX+VW),screenY(VY+VH));
        long ms=net.minecraft.util.Util.getMeasuringTimeMs();float pulse=.5F+.5F*(float)Math.sin(ms/260.0);
        var list=nodes();hovered=null;
        for(var t:list)for(var id:t.requires()){var parent=CharacterCatalog.talent(id);if(parent!=null)link(c,parent,t,have,color,pulse);}
        if(general)for(var t:list)if(t.requires().isEmpty()){int x=sx(tx(t)),y=sy(ty(t));int top=sy(-6);thick(c,x,top,x,y,0xff2a3446);}
        for(var t:list)for(var ex:t.excludes())if(t.id().compareTo(ex)<0){var o=CharacterCatalog.talent(ex);int y=sy(ty(t)),x1=sx(tx(t)),x2=sx(tx(o));for(int x=Math.min(x1,x2)+(int)(radius(t)*zoom)+2;x<Math.max(x1,x2)-radius(o)*zoom-2;x+=5)c.fill(x,y,x+3,y+1,0xffb06a6a);c.drawCenteredTextWithShadow(textRenderer,tr("ui.aetheria.tree.or"),(x1+x2)/2,y-11,0xffd39a9a);}
        for(var t:list){int x=sx(tx(t)),y=sy(ty(t));float r=radius(t)*zoom;if(x<VX-30||x>VX+VW+30||y<VY-30||y>VY+VH+30)continue;
            boolean hover=Math.abs(mx-x)+Math.abs(my-y)<=r+2&&UiKit.inside(mx,my,VX,VY+16,VW,VH-16);if(hover)hovered=t;drawNode(c,t,x,y,state(t,have),hover,color,pulse);}
        // Cabeçalhos fixos de ramo com os pontos gastos em cada ramo.
        c.fill(VX,VY,VX+VW,VY+15,0xe00a1019);
        var names=general?CharLang.generalBranches():CharLang.branches(v);
        for(int b=0;b<names.size();b++){int bb=b;int spent=list.stream().filter(t->t.branch()==bb&&have.contains(t.id())).mapToInt(CharacterCatalog.Talent::cost).sum();
            int x=sx(general?(b-1.5F)*96:(b-1)*BRANCH);String label=names.get(b)+(spent>0?" · "+spent:"");UiKit.centered(c,textRenderer,label,x,VY+4,spent>0?color:UiKit.TEXT_MUTED);}
        c.disableScissor();
        UiKit.text(c,textRenderer,tr("ui.aetheria.tree.controls"),VX+2,VY+VH+4,UiKit.TEXT_MUTED);
        panel(c,mx,my,v,have,color);
        if(hovered!=null)tooltip(c,hovered,have,mx,my,color);
    }
    private int screenX(int ux){return Math.round((float)((ux-uiX(0))*uiScale()));}
    private int screenY(int uy){return Math.round((float)((uy-uiY(0))*uiScale()));}
    private void thick(DrawContext c,int x1,int y1,int x2,int y2,int col){int w=zoom>=1?2:1;if(x1==x2)c.fill(x1-w/2,Math.min(y1,y2),x1-w/2+w,Math.max(y1,y2),col);else c.fill(Math.min(x1,x2),y1-w/2,Math.max(x1,x2),y1-w/2+w,col);}
    private void link(DrawContext c,CharacterCatalog.Talent parent,CharacterCatalog.Talent child,Set<String> have,int color,float pulse){
        int x1=sx(tx(parent)),y1=sy(ty(parent)),x2=sx(tx(child)),y2=sy(ty(child));int mid=y2-Math.round(ROW*zoom*.5F);
        var s=state(child,have);int col=have.contains(child.id())?color:s==TalentRules.State.AVAILABLE?(0xff000000|mix(0x5a4a24,0xe8c46a,pulse)):s==TalentRules.State.NEEDS_POINTS||s==TalentRules.State.NEEDS_LEVEL?0xff4a4632:0xff2a3446;
        thick(c,x1,y1,x1,mid,col);thick(c,x1,mid,x2,mid,col);thick(c,x2,mid,x2,y2,col);
    }
    private static int mix(int a,int b,float t){int r=(int)(((a>>16)&255)*(1-t)+((b>>16)&255)*t),g=(int)(((a>>8)&255)*(1-t)+((b>>8)&255)*t),bl=(int)((a&255)*(1-t)+(b&255)*t);return (r<<16)|(g<<8)|bl;}
    private void drawNode(DrawContext c,CharacterCatalog.Talent t,int x,int y,TalentRules.State s,boolean hover,int color,float pulse){
        var m=c.getMatrices();m.push();m.translate(x,y,0);m.scale(zoom,zoom,1);
        int r=(int)radius(t);boolean have=s==TalentRules.State.UNLOCKED,open=s==TalentRules.State.AVAILABLE;
        int ring=have?color:open?(0xff000000|mix(0x8a6a2a,0xffe9a0,pulse)):s==TalentRules.State.NEEDS_POINTS?0xff8a7a4a:s==TalentRules.State.EXCLUDED?0xff6a3a3a:0xff3d4658;
        int fill=have?(0xff000000|mix(0x101a25,color&0xffffff,.35F)):0xff0d141e;
        if(t==selected||hover)shape(c,t,r+3,t==selected?0xffffffff:0x90ffffff);
        if(open)shape(c,t,r+2+Math.round(pulse*2),(Math.round(90*pulse)<<24)|0xe8c46a);
        if(t.kind().equals("keystone")||t.kind().equals("capstone"))shape(c,t,r+1,0xffe8c46a);
        shape(c,t,r,ring);shape(c,t,r-2,fill);
        float icon=t.kind().equals("skill")||t.kind().equals("keystone")||t.kind().equals("capstone")?16:12;
        m.push();m.translate(-icon/2,-icon/2,0);
        if(t.kind().equals("skill"))com.aetheria.client.hud.AbilityIcons.draw(c,CharacterCatalog.ability(t.skill()),-1,-1,icon+2);
        else com.aetheria.client.hud.TalentIcons.draw(c,t.kind(),-1,-1,icon+2);
        m.pop();
        if(!have&&!open){m.push();m.translate(0,0,200);shape(c,t,r-2,s==TalentRules.State.NEEDS_POINTS?0x50080d15:0x9a080d15);m.pop();}
        if(s==TalentRules.State.EXCLUDED){m.push();m.translate(0,0,210);for(int i=-6;i<=6;i++){c.fill(i,i,i+2,i+1,0xffd06060);c.fill(i,-i,i+2,-i+1,0xffd06060);}m.pop();}
        if(have){m.push();m.translate(0,0,220);c.fill(r-5,-r+1,r,-r+6,0xff1e3a2a);c.drawText(textRenderer,"✔",r-6,-r,0xff6ee8b8,false);m.pop();}
        m.pop();
    }
    /** Habilidades e a árvore compartilhada são quadrados; passivas, losangos; keystones e o ápice, octógonos. */
    private void shape(DrawContext c,CharacterCatalog.Talent t,int r,int col){
        if(r<=0)return;
        if(t.general()){c.fill(-r,-r,r+1,r+1,col);return;}
        switch(t.kind()){
            case "skill"->{int cut=r/3;for(int row=-r;row<=r;row++){int inset=Math.max(0,cut-(r-Math.abs(row)));c.fill(-r+inset,row,r+1-inset,row+1,col);}}
            case "keystone","capstone"->{int cut=r/2;for(int row=-r;row<=r;row++){int inset=Math.max(0,cut-(r-Math.abs(row)));c.fill(-r+inset,row,r+1-inset,row+1,col);}}
            default->UiKit.diamond(c,0,0,r,col);
        }
    }
    private ItemStack item(String id){return ICONS.computeIfAbsent(id,k->new ItemStack(Registries.ITEM.get(Identifier.of(k))));}
    private record Line(String text,int color){}
    private static String tr(String key,Object... args){return Text.translatable(key,args).getString();}
    /** A TalentText line in the player's language. */
    private static String fx(String line){return com.aetheria.dialogue.DialogueService.text(line).getString();}
    /** What sort of node this is, in the player's language (TalentText.kind keeps the Portuguese word for the tests). */
    private static String kind(CharacterCatalog.Talent t){
        String key=switch(t.kind()){case "skill"->t.branch()<0?"origin":"skill";case "capacity","technique","flow","mastery","power","augment","keystone","capstone"->t.kind();default->t.general()?"general":"talent";};
        return tr("ui.aetheria.tree.kind."+key);
    }
    /** Linhas de efeito, depois "agora → depois" para os números que este nó muda, depois os requisitos. */
    private List<Line> details(CharacterCatalog.Talent t,Set<String> have,CharacterCatalog.Vocation v){
        var out=new ArrayList<Line>();for(var s:TalentText.effect(t))out.add(new Line(fx(s),UiKit.TEXT));
        // O estado que uma habilidade deixa no que atinge, na cor desse estado; a lista completa de reações fica em "Detalhes".
        if(t.kind().equals("skill")){var a=CharacterCatalog.ability(t.skill());var state=a==null?null:com.aetheria.util.ComboRules.applies(a.effect());
            if(state!=null)out.add(new Line("✦ "+tr("ui.aetheria.tree.leaves_state",tr("combo.aetheria.state."+state.name().toLowerCase(Locale.ROOT))),0xFF000000|state.color));}
        boolean learned=have.contains(t.id());
        if(!learned){var after=new HashSet<>(have);after.add(t.id());var now=new TalentSummary(v.id(),have);var next=new TalentSummary(v.id(),after);var res=ClientResources.get();var p=client==null?null:client.player;
            switch(t.kind()){
                case "capacity"->{boolean mana=v.mana()>=12;double cur=mana?res.maxMana():res.maxVigor();out.add(new Line(tr(mana?"ui.aetheria.tree.stat.max_mana":"ui.aetheria.tree.stat.max_vigor",n(cur),n(cur+8)),UiKit.TEXT_GOLD));}
                case "power","flow","technique","keystone","capstone"->{for(var a:v.skills())if(a.branch()==t.branch())out.add(new Line(compare(a,now,next,have,after),UiKit.TEXT_GOLD));}
                case "g_health"->{if(p!=null)out.add(new Line(tr("ui.aetheria.tree.stat.max_health",n(p.getMaxHealth()),n(p.getMaxHealth()+t.value())),UiKit.TEXT_GOLD));}
                case "g_armor"->{if(p!=null)out.add(new Line(tr("ui.aetheria.tree.stat.armor",p.getArmor(),n(p.getArmor()+t.value())),UiKit.TEXT_GOLD));}
                case "g_mana"->out.add(new Line(tr("ui.aetheria.tree.stat.max_mana",n(res.maxMana()),n(res.maxMana()+t.value())),UiKit.TEXT_GOLD));
                case "g_vigor"->out.add(new Line(tr("ui.aetheria.tree.stat.max_vigor",n(res.maxVigor()),n(res.maxVigor()+t.value())),UiKit.TEXT_GOLD));
                case "g_cooldown"->out.add(new Line(tr("ui.aetheria.tree.stat.cooldown",pct(now.general("g_cooldown")),pct(Math.min(.3,next.general("g_cooldown")))),UiKit.TEXT_GOLD));
                case "g_power"->out.add(new Line(tr("ui.aetheria.tree.stat.power",pct(now.general("g_power")),pct(next.general("g_power"))),UiKit.TEXT_GOLD));
                case "g_crit"->out.add(new Line(tr("ui.aetheria.tree.stat.crit",pct(now.general("g_crit")),pct(next.general("g_crit"))),UiKit.TEXT_GOLD));
                case "g_regen"->out.add(new Line(tr("ui.aetheria.tree.stat.regen",pct(now.general("g_regen")),pct(next.general("g_regen"))),UiKit.TEXT_GOLD));
                case "g_speed"->out.add(new Line(tr("ui.aetheria.tree.stat.speed",pct(now.general("g_speed")*10),pct(next.general("g_speed")*10)),UiKit.TEXT_GOLD));
                case "g_fall"->out.add(new Line(tr("ui.aetheria.tree.stat.fall",pct(now.general("g_fall")),pct(Math.min(.6,next.general("g_fall")))),UiKit.TEXT_GOLD));
                default->{}
            }
        }
        for(var id:t.requires()){var parent=CharacterCatalog.talent(id);boolean ok=have.contains(id);out.add(new Line((ok?"✔ ":"✘ ")+tr("ui.aetheria.tree.requires",parent==null?id:CharLang.name(parent)),ok?UiKit.TEXT_GREEN:UiKit.TEXT_RED));}
        int level=ClientTree.get().level(),points=ClientTree.get().skillPoints();
        if(!learned){out.add(new Line((level>=t.level()?"✔ ":"✘ ")+tr("ui.aetheria.tree.need_level",t.level(),level),level>=t.level()?UiKit.TEXT_GREEN:UiKit.TEXT_RED));
            out.add(new Line((points>=t.cost()?"✔ ":"✘ ")+tr(t.cost()==1?"ui.aetheria.tree.need_cost_one":"ui.aetheria.tree.need_cost_many",t.cost(),points),points>=t.cost()?UiKit.TEXT_GREEN:UiKit.TEXT_RED));}
        for(var ex:t.excludes()){var o=CharacterCatalog.talent(ex);boolean blocked=have.contains(ex);out.add(new Line(tr(blocked?"ui.aetheria.tree.blocked_by":"ui.aetheria.tree.excludes",o==null?ex:CharLang.name(o)),blocked?UiKit.TEXT_RED:0xffd39a9a));}
        return out;
    }
    private String compare(CharacterCatalog.Ability a,TalentSummary now,TalentSummary next,Set<String> have,Set<String> after){
        var stats=ClientStats.get();var voc=CharacterCatalog.vocation(a.owner());int stat=switch(voc.affinity()){case "strength"->stats.strength();case "vitality"->stats.vitality();case "dexterity"->stats.dexterity();default->stats.arcane();};
        var parts=new ArrayList<String>();
        double d0=AbilityMath.power(a.power(),stat)*now.powerFactor(a.branch()),d1=AbilityMath.power(a.power(),stat)*next.powerFactor(a.branch());float healCap=AbilityMath.healCap(a.effect());if(healCap>0){d0=Math.min(healCap,d0);d1=Math.min(healCap,d1);}if(a.power()>0&&AbilityMath.usesPower(a.effect())&&Math.abs(d1-d0)>.01)parts.add(tr("ui.aetheria.tree.cmp.power",n(d0),n(d1)));
        boolean f0=now.count("flow",a.branch())>0,f1=next.count("flow",a.branch())>0,t0=now.count("technique",a.branch())>0,t1=next.count("technique",a.branch())>0;
        double c0=AbilityMath.cost(a.cost(),f0)*now.costFactor(a.branch()),c1=AbilityMath.cost(a.cost(),f1)*next.costFactor(a.branch());if(Math.abs(c1-c0)>.01)parts.add(tr("ui.aetheria.tree.cmp.cost",n(c0),n(c1)));
        double k0=Math.max(20,AbilityMath.cooldown(a.cooldown(),f0)*now.cooldownFactor(a.branch()))/20.0,k1=Math.max(20,AbilityMath.cooldown(a.cooldown(),f1)*next.cooldownFactor(a.branch()))/20.0;if(Math.abs(k1-k0)>.01)parts.add(tr("ui.aetheria.tree.cmp.cooldown",n(k0),n(k1)));
        double r0=AbilityMath.reach(a.effect(),a.range(),t0),r1=AbilityMath.reach(a.effect(),a.range(),t1);// F2: a capped area shows no range gain it cannot have.
        if(a.range()>0&&AbilityMath.usesRange(a.effect())&&Math.abs(r1-r0)>.01)parts.add(tr("ui.aetheria.tree.cmp.range",n(r0),n(r1)));
        return CharLang.name(a)+": "+(parts.isEmpty()?tr("ui.aetheria.tree.cmp.none"):String.join(" · ",parts));
    }
    private static String n(double v){return UiKit.decimal(v,1);}
    private static String pct(double v){return Math.round(v*100)+"%";}
    private void small(DrawContext c,String text,int x,int y,int width,int color,List<Integer> cursor){
        var m=c.getMatrices();float s=.8F;for(var line:textRenderer.wrapLines(Text.literal(text),(int)(width/s))){m.push();m.translate(x,cursor.get(0),0);m.scale(s,s,1);c.drawText(textRenderer,line,0,0,color,false);m.pop();cursor.set(0,cursor.get(0)+9);}
    }
    private void panel(DrawContext c,int mx,int my,CharacterCatalog.Vocation v,Set<String> have,int color){
        var t=selected;UiKit.card(c,404,50,182,268,color);
        String branch=t.branch()<0?tr("ui.aetheria.tree.origin"):(t.general()?CharLang.generalBranches():CharLang.branches(v)).get(t.branch()).toUpperCase(Locale.ROOT);
        UiKit.text(c,textRenderer,kind(t).toUpperCase(Locale.getDefault())+" · "+branch,414,58,UiKit.TEXT_MUTED);
        var m=c.getMatrices();m.push();m.translate(414,72,0);if(t.kind().equals("skill"))com.aetheria.client.hud.AbilityIcons.draw(c,CharacterCatalog.ability(t.skill()),-2,-2,20);else com.aetheria.client.hud.TalentIcons.draw(c,t.kind(),-2,-2,20);m.pop();
        UiKit.wrapped(c,textRenderer,Text.literal(CharLang.name(t)),436,76,144,color);
        var cursor=new ArrayList<>(List.of(98));
        for(var line:details(t,have,v)){if(cursor.get(0)>246)break;small(c,line.text(),414,0,166,line.color(),cursor);cursor.set(0,cursor.get(0)+2);}
        boolean learned=have.contains(t.id());var result=TalentRules.check(t,v.id(),have,ClientTree.get().skillPoints(),ClientTree.get().level());
        UiKit.button(c,414,252,162,18,learned?Text.translatable("ui.aetheria.learned"):Text.translatable(t.cost()==1?"ui.aetheria.tree.learn_one":"ui.aetheria.tree.learn_many",t.cost()),UiKit.inside(mx,my,414,252,162,18),result==TreeRules.Result.OK);
        if(t.kind().equals("skill")){var a=CharacterCatalog.ability(t.skill());UiKit.button(c,414,274,50,14,Text.translatable("ui.aetheria.tree.details"),UiKit.inside(mx,my,414,274,50,14),true);
            // Dois conjuntos de quatro: as mesmas quatro teclas lançam o conjunto I ou o II, o que a tecla de troca deixar ativo.
            for(int i=0;i<CharacterProfile.SLOTS;i++){int bx=480+(i%CharacterProfile.SET)*24,by=274+(i/CharacterProfile.SET)*16;UiKit.button(c,bx,by,22,14,Text.literal(AetheriaClient.skillKeyLabel(i%CharacterProfile.SET)),ClientCharacter.slot(i).equals(a.id())||UiKit.inside(mx,my,bx,by,22,14),learned);}
            UiKit.text(c,textRenderer,"I",471,277,ClientCharacter.set()==0?UiKit.TEXT_GOLD:UiKit.TEXT_MUTED);UiKit.text(c,textRenderer,"II",468,293,ClientCharacter.set()==1?UiKit.TEXT_GOLD:UiKit.TEXT_MUTED);
            small(c,learned?Text.translatable("ui.aetheria.tree.equip_hint",AetheriaClient.setKeyLabel()).getString():Text.translatable("ui.aetheria.tree.learn_first").getString(),414,0,166,UiKit.TEXT_MUTED,new ArrayList<>(List.of(308)));}
        else UiKit.text(c,textRenderer,tr("ui.aetheria.tree.passive"),414,280,UiKit.TEXT_GREEN);
    }
    private void tooltip(DrawContext c,CharacterCatalog.Talent t,Set<String> have,int mx,int my,int color){
        var s=state(t,have);String why=switch(s){case UNLOCKED->tr("ui.aetheria.learned");case AVAILABLE->tr("ui.aetheria.tree.why.available");case EXCLUDED->tr("ui.aetheria.tree.why.excluded");case NEEDS_LEVEL->tr("ui.aetheria.tree.why.needs_level",t.level());case NEEDS_PREREQUISITE->tr("ui.aetheria.tree.why.needs_prerequisite");case NEEDS_POINTS->tr("ui.aetheria.tree.why.needs_points",t.cost());default->"";};
        var lines=new ArrayList<String>();lines.add(CharLang.name(t));lines.add(kind(t)+" · "+tr(t.cost()==1?"ui.aetheria.tree.cost_one":"ui.aetheria.tree.cost_many",t.cost())+" · "+tr("ui.aetheria.tree.level",t.level()));var fx=TalentText.effect(t).stream().map(ClassTreeScreen::fx).toList();if(!fx.isEmpty())lines.add(t.kind().equals("keystone")?fx.getFirst():fx.getLast());lines.add(why);
        int w=0;for(var l:lines)w=Math.max(w,Math.min(200,textRenderer.getWidth(l)));int h=0;for(var l:lines)h+=textRenderer.wrapLines(Text.literal(l),200).size()*10;
        int x=Math.min(mx+12,VX+VW-w-8),y=Math.min(my+10,330-h-8);var m=c.getMatrices();m.push();m.translate(0,0,400);
        c.fill(x-4,y-4,x+w+4,y+h+3,0xf0080d16);c.drawBorder(x-4,y-4,w+8,h+7,color);int yy=y;
        for(int i=0;i<lines.size();i++){int col=i==0?color:i==lines.size()-1?(s==TalentRules.State.AVAILABLE||s==TalentRules.State.UNLOCKED?UiKit.TEXT_GREEN:UiKit.TEXT_RED):i==1?UiKit.TEXT_MUTED:UiKit.TEXT;for(var l:textRenderer.wrapLines(Text.literal(lines.get(i)),200)){c.drawText(textRenderer,l,x,yy,col,false);yy+=10;}}
        m.pop();
    }
    private void learn(CharacterCatalog.Talent t){if(t!=null)ClientPlayNetworking.send(new UnlockNodePayload(t.id()));}
    @Override protected boolean clickPage(double x,double y,int b){
        var v=vocation();if(v==null){if(b==0&&client!=null)client.setScreen(new CharacterScreen());return true;}
        if(b!=0)return false;
        if(UiKit.inside(x,y,14,50,112,20)){if(general){general=false;fitted=false;}return true;}
        if(UiKit.inside(x,y,130,50,112,20)){if(!general){general=true;fitted=false;}return true;}
        if(UiKit.inside(x,y,316,50,82,20)){if(resetConfirm){ClientPlayNetworking.send(new CharacterActionPayload("reset","",""));resetConfirm=false;}else resetConfirm=true;return true;}
        if(hovered!=null&&UiKit.inside(x,y,VX,VY,VW,VH)){long now=net.minecraft.util.Util.getMeasuringTimeMs();if(hovered==selected&&lastClick.equals(hovered.id())&&now-lastClickTime<350)learn(hovered);selected=hovered;lastClick=hovered.id();lastClickTime=now;return true;}
        if(UiKit.inside(x,y,414,252,162,18)&&selected!=null){learn(selected);return true;}
        if(selected!=null&&selected.kind().equals("skill")){
            if(UiKit.inside(x,y,414,274,50,14)&&client!=null){client.setScreen(new AbilityDetailsScreen(this,CharacterCatalog.ability(selected.skill())));return true;}
            for(int i=0;i<CharacterProfile.SLOTS;i++)if(UiKit.inside(x,y,480+(i%CharacterProfile.SET)*24,274+(i/CharacterProfile.SET)*16,22,14)){ClientPlayNetworking.send(new CharacterActionPayload("equip",selected.skill(),Integer.toString(i)));return true;}}
        return false;
    }
    @Override public boolean mouseScrolled(double x,double y,double horizontal,double vertical){
        double ux=uiX(x),uy=uiY(y);if(!UiKit.inside(ux,uy,VX,VY,VW,VH))return super.mouseScrolled(x,y,horizontal,vertical);
        // Zoom em torno do cursor: o ponto da árvore sob ele continua sob ele.
        float before=zoomT,after=Math.clamp(zoomT*(vertical>0?1.12F:1/1.12F),.55F,1.6F);float px=camXT+(float)(ux-(VX+VW/2F))/before,py=camYT+(float)(uy-(VY+18+(VH-18)/2F))/before;
        zoomT=after;camXT=px-(float)(ux-(VX+VW/2F))/after;camYT=py-(float)(uy-(VY+18+(VH-18)/2F))/after;clamp();return true;
    }
    private void clamp(){camXT=Math.clamp(camXT,-220,220);camYT=Math.clamp(camYT,-20,general?220:260);}
    @Override public boolean mouseDragged(double x,double y,int button,double dx,double dy){
        if(button==0&&UiKit.inside(uiX(x),uiY(y),VX,VY,VW,VH)){camXT-=(float)(dx/uiScale())/zoomT;camYT-=(float)(dy/uiScale())/zoomT;clamp();camX=camXT;camY=camYT;return true;}
        return super.mouseDragged(x,y,button,dx,dy);
    }
    @Override public boolean keyPressed(int key,int scan,int mods){
        switch(key){
            case org.lwjgl.glfw.GLFW.GLFW_KEY_P->{if(client!=null)client.setScreen(new CharacterScreen());return true;}
            case org.lwjgl.glfw.GLFW.GLFW_KEY_ENTER->{learn(selected);return true;}
            case org.lwjgl.glfw.GLFW.GLFW_KEY_LEFT->{camXT-=40;clamp();return true;}
            case org.lwjgl.glfw.GLFW.GLFW_KEY_RIGHT->{camXT+=40;clamp();return true;}
            case org.lwjgl.glfw.GLFW.GLFW_KEY_UP->{camYT-=40;clamp();return true;}
            case org.lwjgl.glfw.GLFW.GLFW_KEY_DOWN->{camYT+=40;clamp();return true;}
            case org.lwjgl.glfw.GLFW.GLFW_KEY_EQUAL,org.lwjgl.glfw.GLFW.GLFW_KEY_KP_ADD->{zoomT=Math.min(1.6F,zoomT*1.12F);return true;}
            case org.lwjgl.glfw.GLFW.GLFW_KEY_MINUS,org.lwjgl.glfw.GLFW.GLFW_KEY_KP_SUBTRACT->{zoomT=Math.max(.55F,zoomT/1.12F);return true;}
            case org.lwjgl.glfw.GLFW.GLFW_KEY_SPACE->{fitted=true;fit();return true;}
            case org.lwjgl.glfw.GLFW.GLFW_KEY_C->{general=!general;fitted=false;return true;}
            default->{return super.keyPressed(key,scan,mods);}
        }
    }
}
