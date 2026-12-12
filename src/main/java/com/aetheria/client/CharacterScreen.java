package com.aetheria.client;
import com.aetheria.character.*;
import com.aetheria.client.ui.*;
import com.aetheria.network.CharacterActionPayload;
import net.fabricmc.api.*;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;
import java.util.*;

/**
 * Criação de personagem: todas as classes e todas as linhagens numa grade rolável de 3 colunas atrás de abas de grupo, com história, traços
 * e o kit da classe. A grade rola com a roda do mouse, com a barra à direita ou com as setas, então o catálogo pode
 * continuar crescendo sem que os cartões saiam do painel.
 */
@Environment(EnvType.CLIENT)
public final class CharacterScreen extends AetheriaScreen {
    /** A janela rolável dos cartões e a barra ao lado, em pixels do canvas. */
    private static final int GX=18,GY=97,GW=354,GH=205,BAR=375,TABS_Y=79,TABS_H=14;
    private static final int CLASS_H=40,CLASS_PITCH=44,LINEAGE_H=70,LINEAGE_PITCH=74;
    private CharacterCatalog.Vocation selected=CharacterCatalog.vocation(ClientCharacter.get().vocation())!=null?CharacterCatalog.vocation(ClientCharacter.get().vocation()):CharacterCatalog.classes().getFirst();
    private CharacterCatalog.Lineage lineage=CharacterCatalog.lineage(ClientCharacter.get().lineage())!=null?CharacterCatalog.lineage(ClientCharacter.get().lineage()):CharacterCatalog.lineages().getFirst();
    private boolean ancestry,waiting,dragging;
    private CharacterGroups.ClassGroup classGroup=CharacterGroups.ClassGroup.ALL;
    private CharacterGroups.LineageGroup lineageGroup=CharacterGroups.LineageGroup.ALL;
    private List<CharacterCatalog.Vocation> classes=CharacterCatalog.classes();
    private List<CharacterCatalog.Lineage> lineages=CharacterCatalog.lineages();
    /** Rolagem desejada e desenhada de cada etapa: [0] classes, [1] linhagens. */
    private final int[] scroll=new int[2];private final float[] shown=new float[2];
    private static final String[] STATS={"strength","vitality","dexterity","arcane","luck"};
    private static final Map<String,ItemStack> ICONS=new HashMap<>();
    public CharacterScreen(){super("screen.aetheria.character_creation",4);reveal();}
    /** Abre com um par definido, cada cartão rolado até ficar à vista. */
    public void preview(String vocation,String lineage){selected=CharacterCatalog.vocation(vocation);this.lineage=CharacterCatalog.lineage(lineage);reveal();}
    /** Qual etapa e qual aba de grupo mostrar (ordinal do enum de grupo da etapa); usado pelas capturas de QA. */
    public void show(boolean lineageStep,int group){
        ancestry=lineageStep;
        if(lineageStep)lineageGroup=CharacterGroups.LineageGroup.values()[Math.floorMod(group,CharacterGroups.LineageGroup.values().length)];
        else classGroup=CharacterGroups.ClassGroup.values()[Math.floorMod(group,CharacterGroups.ClassGroup.values().length)];
        filter();
    }
    /** Leva a etapa atual ao fim da sua lista (capturas de QA das últimas fileiras). */
    public void scrollToEnd(){int m=ancestry?1:0;scroll[m]=max(m);shown[m]=scroll[m];}
    /**
     * A class's or lineage's own emblem from the HUD atlas (the class one is also the orb's clasp), in the 16-pixel
     * square an item icon took: they were shown by game items (an iron sword for two classes, a bone, a book, a
     * cobblestone). The item stays as the fallback for one not painted yet.
     */
    private void emblem(DrawContext c,String piece,String item,int x,int y){
        if(!com.aetheria.client.hud.HudAtlas.has(piece)){c.drawItem(icon(item),x,y);return;}
        var b=com.aetheria.client.hud.HudBatch.shared();b.begin(c);b.draw(com.aetheria.client.hud.HudAtlas.get(piece),x+8,y+8,1.45F,0xFFFFFFFF);b.finish();
    }
    private ItemStack icon(String id){return ICONS.computeIfAbsent(id,k->new ItemStack(Registries.ITEM.get(Identifier.of(k))));}
    /** The colours of the seven elements, as their spells glow (earth, fire, water, air, ice, storm, void). */
    private static final java.util.Map<String,Integer> ELEMENT_COLOR=java.util.Map.of("earth",0xFFD2A866,"fire",0xFFFF8A48,"water",0xFF5AB4FF,
        "air",0xFFBFF4E4,"ice",0xFFAEEBFF,"storm",0xFFC0A4FF,"void",0xFFC79AF0);
    private static String tr(String key,Object... args){return Text.translatable(key,args).getString();}
    private void small(DrawContext c,String text,int x,int y,int width,int color,float scale,int maxLines){
        var m=c.getMatrices();int line=0;for(var l:textRenderer.wrapLines(Text.literal(text),(int)(width/scale))){if(line>=maxLines)break;m.push();m.translate(x,y+line*Math.round(10*scale)+line,0);m.scale(scale,scale,1);c.drawText(textRenderer,l,0,0,color,false);m.pop();line++;}
    }
    /** Uma linha centrada em cx, encolhida só o necessário para caber na largura. */
    private void fitted(DrawContext c,String text,int cx,int y,int width,int color,float scale){
        int w=textRenderer.getWidth(text);float s=Math.min(scale,width/(float)Math.max(1,w));var m=c.getMatrices();m.push();m.translate(cx-w*s/2F,y,0);m.scale(s,s,1);c.drawText(textRenderer,text,0,0,color,false);m.pop();
    }
    private static int cardX(int i){return GX+(i%3)*118;}
    private int sx(int ux){return Math.round((float)((ux-uiX(0))*uiScale()));}
    private int sy(int uy){return Math.round((float)((uy-uiY(0))*uiScale()));}
    /** Scroll end, rounded up to a whole row: stopping between rows left the top row cut under the tabs (F7). */
    private int max(int step){int rows=((step==0?classes.size():lineages.size())+2)/3,pitch=step==0?CLASS_PITCH:LINEAGE_PITCH;return Math.ceilDiv(Math.max(0,rows*pitch-4-GH),pitch)*pitch;}
    private void filter(){
        classes=CharacterCatalog.classes().stream().filter(v->classGroup.holds(v.id())).toList();
        lineages=CharacterCatalog.lineages().stream().filter(l->lineageGroup.holds(l.id())).toList();
        scroll[0]=0;scroll[1]=0;reveal();shown[0]=scroll[0];shown[1]=scroll[1];
    }
    /**
     * The scroll that shows the card at {@code top}: unchanged when it is already in view, else just enough, then moved
     * on to the next row boundary, so the grid never opens on a row cut through the middle (the chosen card's row
     * starts on a boundary, so it stays in view).
     */
    private static int into(int scroll,int top,int height,int pitch,int max){
        if(top>=scroll&&top+height<=scroll+GH)return Math.clamp(scroll,0,max);
        if(top<scroll)scroll=top;else scroll=top+height-GH;
        scroll=Math.ceilDiv(Math.max(0,scroll),pitch)*pitch;
        return Math.clamp(scroll,0,max);
    }
    /** Rola cada etapa só o suficiente para o cartão escolhido ficar inteiro dentro da janela. */
    private void reveal(){
        int i=classes.indexOf(selected);if(i>=0)scroll[0]=into(scroll[0],(i/3)*CLASS_PITCH,CLASS_H,CLASS_PITCH,max(0));
        int j=lineages.indexOf(lineage);if(j>=0)scroll[1]=into(scroll[1],(j/3)*LINEAGE_PITCH,LINEAGE_H,LINEAGE_PITCH,max(1));
    }
    private int tabs(){return ancestry?CharacterGroups.LineageGroup.values().length:CharacterGroups.ClassGroup.values().length;}
    private int tabWidth(){int n=tabs();return (GW-(n-1)*2)/n;}
    @Override protected void renderPage(DrawContext c,int mx,int my,float delta){
        int step=ancestry?1:0,max=max(step);scroll[step]=Math.clamp(scroll[step],0,max);
        float gap=scroll[step]-shown[step];
        shown[step]=com.aetheria.client.config.ClientPreferences.get().reducedMotion||Math.abs(gap)<.5F?scroll[step]:shown[step]+gap*Math.min(1F,delta*.5F);
        int off=Math.round(shown[step]);
        UiKit.button(c,18,54,172,22,Text.translatable("ui.aetheria.character.step_class",CharacterCatalog.classes().size()),!ancestry||UiKit.inside(mx,my,18,54,172,22),true);
        UiKit.button(c,198,54,172,22,Text.translatable("ui.aetheria.character.step_lineage",CharacterCatalog.lineages().size()),ancestry||UiKit.inside(mx,my,198,54,172,22),true);
        // Abas de grupo: um nome e quantos cartões contém.
        int n=tabs(),tw=tabWidth();
        for(int i=0;i<n;i++){
            int x=GX+i*(tw+2);boolean on=i==(ancestry?lineageGroup.ordinal():classGroup.ordinal()),hover=UiKit.inside(mx,my,x,TABS_Y,tw,TABS_H);
            String key;int count;
            if(ancestry){var g=CharacterGroups.LineageGroup.values()[i];key=g.key();count=g==CharacterGroups.LineageGroup.ALL?CharacterCatalog.lineages().size():g.ids().size();}
            else{var g=CharacterGroups.ClassGroup.values()[i];key=g.key();count=g==CharacterGroups.ClassGroup.ALL?CharacterCatalog.classes().size():g.ids().size();}
            c.fill(x,TABS_Y,x+tw,TABS_Y+TABS_H,on?0x70907647:hover?0x50344258:0x38101a25);c.drawBorder(x,TABS_Y,tw,TABS_H,on?UiKit.BORDER:hover?0xff5c7391:0xff344258);
            fitted(c,tr(key)+"  "+count,x+tw/2,TABS_Y+4,tw-6,on?0xffffe9b0:hover?UiKit.TEXT:UiKit.TEXT_MUTED,.85F);
        }
        boolean within=UiKit.inside(mx,my,GX,GY,GW,GH);CharacterCatalog.Ability hoveredAbility=null;
        c.enableScissor(sx(GX),sy(GY),sx(GX+GW),sy(GY+GH));
        if(!ancestry)for(int i=0;i<classes.size();i++){
            var v=classes.get(i);int x=cardX(i),y=GY+(i/3)*CLASS_PITCH-off;if(y+CLASS_H<GY||y>GY+GH)continue;
            int col=0xff000000|v.color();boolean hover=within&&UiKit.inside(mx,my,x,y,114,CLASS_H);
            UiKit.card(c,x,y,114,CLASS_H,v==selected?col:0xff344258);if(v==selected)c.drawGuiTexture(UiKit.CARD_SELECTED,x,y,114,CLASS_H);else if(hover)c.fill(x+2,y+2,x+112,y+CLASS_H-2,0x205CDECE);
            emblem(c,"class_"+v.id(),v.icon(),x+6,y+5);int nw=textRenderer.getWidth(CharLang.name(v));if(nw<=84)UiKit.text(c,textRenderer,CharLang.name(v),x+25,y+8,v==selected?col:UiKit.TEXT);else small(c,CharLang.name(v),x+25,y+9,84,v==selected?col:UiKit.TEXT,84F/nw,1);
            small(c,CharLang.role(v),x+7,y+25,104,UiKit.TEXT_MUTED,.7F,1);
        }else for(int i=0;i<lineages.size();i++){
            var l=lineages.get(i);int x=cardX(i),y=GY+(i/3)*LINEAGE_PITCH-off;if(y+LINEAGE_H<GY||y>GY+GH)continue;
            int col=0xff000000|l.color();boolean hover=within&&UiKit.inside(mx,my,x,y,114,LINEAGE_H);
            UiKit.card(c,x,y,114,LINEAGE_H,l==lineage?col:0xff344258);if(l==lineage)c.drawGuiTexture(UiKit.CARD_SELECTED,x,y,114,LINEAGE_H);else if(hover)c.fill(x+2,y+2,x+112,y+LINEAGE_H-2,0x205CDECE);
            emblem(c,"lineage_"+l.id(),l.icon(),x+6,y+5);int nw=textRenderer.getWidth(CharLang.name(l));if(nw<=84)UiKit.text(c,textRenderer,CharLang.name(l),x+25,y+9,col);else small(c,CharLang.name(l),x+25,y+10,84,col,84F/nw,1);
            small(c,CharLang.trait(l),x+7,y+26,104,UiKit.TEXT_GOLD,.75F,1);
            var bonus=new StringBuilder();for(int s=0;s<5;s++)if(l.stats().get(s)>0)bonus.append("+").append(l.stats().get(s)).append(" ").append(tr("ui.aetheria.character.short."+STATS[s])).append("  ");if(l.mana()>0)bonus.append("+").append(l.mana()).append(" ").append(tr("ui.aetheria.character.mana"));
            small(c,bonus.toString().trim(),x+7,y+38,104,UiKit.TEXT,.7F,1);
            small(c,CharLang.description(l).contains(":")?CharLang.description(l).substring(CharLang.description(l).indexOf(':')+1).trim():CharLang.description(l),x+7,y+48,104,UiKit.TEXT_MUTED,.65F,2);
        }
        c.disableScissor();
        if(max>0){
            // Bordas suaves onde os cartões continuam além da janela, e a barra que mostra o quanto.
            if(off>0)c.fillGradient(GX,GY,GX+GW,GY+9,0xe0101826,0x00101826);
            if(off<max)c.fillGradient(GX,GY+GH-9,GX+GW,GY+GH,0x00101826,0xe0101826);
            int thumb=thumb(max),ty=GY+Math.round((GH-thumb)*shown[step]/max);boolean hot=dragging||UiKit.inside(mx,my,BAR-3,GY,9,GH);
            c.fill(BAR,GY,BAR+3,GY+GH,0x60000000);c.fill(BAR,ty,BAR+3,ty+thumb,hot?UiKit.TEXT_GOLD:UiKit.BORDER);
        }
        small(c,tr(ClientCharacter.chosen()?"ui.aetheria.character.saved":"ui.aetheria.character.pending")+(max>0?"  ·  "+tr("ui.aetheria.character.scroll_hint"):""),20,308,352,UiKit.TEXT_MUTED,.8F,1);
        // Painel de resumo: história à esquerda, o modelo ao vivo à direita, depois os números e o kit.
        int color=0xff000000|selected.color(),lcol=0xff000000|lineage.color();UiKit.card(c,384,54,198,264,ancestry?lcol:color);
        UiKit.text(c,textRenderer,CharLang.name(selected),396,62,color);UiKit.text(c,textRenderer,CharLang.name(lineage),396,73,lcol);
        String tag=tr(ancestry?CharacterGroups.ofLineage(lineage.id()).key():CharacterGroups.ofClass(selected.id()).key());
        small(c,tag,574-Math.round(textRenderer.getWidth(tag)*.7F),63,80,UiKit.TEXT_MUTED,.7F,1);
        // The element the class's abilities carry: the six casters and the Cavaleiro do Vazio, a martial class whose blade is void.
        String element=com.aetheria.util.AbilityMath.CLASS_ELEMENT.get(selected.id());
        if(element!=null){String e=tr("ui.aetheria.character.element",tr("ui.aetheria.element."+element));small(c,e,574-Math.round(textRenderer.getWidth(e)*.7F),74,80,ELEMENT_COLOR.getOrDefault(element,UiKit.TEXT_GOLD),.7F,1);}
        if(!ancestry){small(c,CharLang.role(selected),396,87,116,UiKit.TEXT_GOLD,.75F,2);small(c,CharLang.lore(selected),396,105,116,UiKit.TEXT,.7F,8);}
        else{small(c,CharLang.trait(lineage),396,87,116,UiKit.TEXT_GOLD,.75F,1);small(c,CharLang.description(lineage),396,97,116,UiKit.TEXT,.7F,5);small(c,CharLang.lore(lineage),396,140,116,UiKit.TEXT_MUTED,.7F,4);}
        if(client!=null&&client.player!=null){var p=client.player;float body=p.bodyYaw,head=p.headYaw,yaw=p.getYaw(),pitch=p.getPitch();try{p.bodyYaw=180;p.headYaw=180;p.setYaw(180);p.setPitch(0);InventoryScreen.drawEntity(c,550F,150F,24F,new org.joml.Vector3f(),new org.joml.Quaternionf().rotateZ((float)Math.PI).rotateY(.28F),null,p);}finally{p.bodyYaw=body;p.headYaw=head;p.setYaw(yaw);p.setPitch(pitch);}}
        var stats=CharacterRules.initial(selected,lineage);
        int affinity=switch(selected.affinity()){case "strength"->0;case "vitality"->1;case "dexterity"->2;default->3;};
        for(int i=0;i<5;i++){int y=176+i*11;UiKit.text(c,textRenderer,tr("stat.aetheria."+STATS[i]),398,y,UiKit.TEXT_MUTED);UiKit.text(c,textRenderer,selected.stats().get(i)+" + "+lineage.stats().get(i)+" = "+stats.get(i),492,y,i==affinity?UiKit.TEXT_GOLD:UiKit.TEXT);}
        double mana=CharacterRules.mana(selected,lineage,stats.get(3),0),vigor=CharacterRules.vigor(selected,stats.get(2),stats.get(1),0);
        UiKit.text(c,textRenderer,tr("ui.aetheria.character.resources",(int)mana,(int)vigor),398,233,UiKit.TEXT_GOLD);
        var kit=selected.skills();for(int i=0;i<kit.size();i++){int x=396+i*25,y=248;boolean hover=UiKit.inside(mx,my,x,y,20,20);c.fill(x,y,x+20,y+20,hover?0x60ffffff:0x40101a25);c.drawBorder(x,y,20,20,i==0?UiKit.TEXT_GOLD:color);com.aetheria.client.hud.AbilityIcons.draw(c,kit.get(i),x+1,y+1,18);if(hover)hoveredAbility=kit.get(i);}
        UiKit.text(c,textRenderer,tr("ui.aetheria.character.kit",Math.max(0,kit.size()-1)),398,272,UiKit.TEXT_MUTED);
        UiKit.button(c,398,288,170,22,Text.translatable(ClientCharacter.chosen()?"ui.aetheria.character.defined":waiting?"ui.aetheria.character.confirming":ancestry?"ui.aetheria.character.confirm":"ui.aetheria.character.to_lineage"),UiKit.inside(mx,my,398,288,170,22),!ClientCharacter.chosen()&&!waiting);
        if(hoveredAbility!=null)abilityTip(c,hoveredAbility,mx,my,color);
        if(waiting&&ClientCharacter.chosen()&&client!=null)client.setScreen(new ClassTreeScreen());
    }
    private static int thumb(int max){return Math.max(18,GH*GH/(max+GH));}
    private void abilityTip(DrawContext c,CharacterCatalog.Ability a,int mx,int my,int color){
        var lines=new ArrayList<String>();lines.add(CharLang.name(a));lines.add((a.branch()<0?tr("ui.aetheria.character.initial"):CharLang.branch(selected,a.branch()))+" · "+(int)a.cost()+" "+tr(a.mana()?"ui.aetheria.character.mana":"ui.aetheria.character.vigor").toLowerCase(Locale.ROOT)+" · "+String.format(Locale.ROOT,"%.1f",a.cooldown()/20.0).replace('.',',')+" s");lines.add(a.description());
        int w=180,x=Math.max(20,mx-w-8),y=Math.min(my,320-60);var m=c.getMatrices();m.push();m.translate(0,0,400);int h=0;for(var l:lines)h+=textRenderer.wrapLines(Text.literal(l),w).size()*10;
        c.fill(x-4,y-4,x+w+4,y+h+3,0xf0080d16);c.drawBorder(x-4,y-4,w+8,h+7,color);int yy=y;
        for(int i=0;i<lines.size();i++)for(var l:textRenderer.wrapLines(Text.literal(lines.get(i)),w)){c.drawText(textRenderer,l,x,yy,i==0?color:i==1?UiKit.TEXT_MUTED:UiKit.TEXT,false);yy+=10;}
        m.pop();
    }
    private void confirm(){
        if(ClientCharacter.chosen()||waiting)return;
        if(!ancestry)ancestry=true;else{ClientPlayNetworking.send(new CharacterActionPayload("create",selected.id(),lineage.id()));waiting=true;}
    }
    /** As setas percorrem os cartões da aba aberta: ±1 ao longo da fileira, ±3 entre fileiras. */
    private void move(int by){
        if(!ancestry){if(classes.isEmpty())return;int i=classes.indexOf(selected);selected=classes.get(i<0?0:Math.clamp(i+by,0,classes.size()-1));}
        else{if(lineages.isEmpty())return;int i=lineages.indexOf(lineage);lineage=lineages.get(i<0?0:Math.clamp(i+by,0,lineages.size()-1));}
        reveal();
    }
    private void drag(double y){int step=ancestry?1:0,max=max(step);if(max<=0)return;int thumb=thumb(max);scroll[step]=Math.clamp(Math.round((float)((y-GY-thumb/2.0)/Math.max(1,GH-thumb)*max)),0,max);shown[step]=scroll[step];}
    @Override protected boolean clickPage(double x,double y,int b){if(b!=0)return false;
        if(UiKit.inside(x,y,18,54,172,22)){ancestry=false;return true;}if(UiKit.inside(x,y,198,54,172,22)){ancestry=true;return true;}
        int n=tabs(),tw=tabWidth();
        for(int i=0;i<n;i++)if(UiKit.inside(x,y,GX+i*(tw+2),TABS_Y,tw,TABS_H)){if(ancestry)lineageGroup=CharacterGroups.LineageGroup.values()[i];else classGroup=CharacterGroups.ClassGroup.values()[i];filter();return true;}
        int step=ancestry?1:0;
        if(max(step)>0&&UiKit.inside(x,y,BAR-3,GY,9,GH)){dragging=true;drag(y);return true;}
        if(UiKit.inside(x,y,GX,GY,GW,GH)){int off=Math.round(shown[step]);
            if(!ancestry){for(int i=0;i<classes.size();i++)if(UiKit.inside(x,y,cardX(i),GY+(i/3)*CLASS_PITCH-off,114,CLASS_H)){selected=classes.get(i);reveal();return true;}}
            else for(int i=0;i<lineages.size();i++)if(UiKit.inside(x,y,cardX(i),GY+(i/3)*LINEAGE_PITCH-off,114,LINEAGE_H)){lineage=lineages.get(i);reveal();return true;}
            return false;}
        if(UiKit.inside(x,y,398,288,170,22)&&!ClientCharacter.chosen()&&!waiting){confirm();return true;}return false;
    }
    @Override public boolean mouseDragged(double x,double y,int button,double dx,double dy){if(button==0&&dragging){drag(uiY(y));return true;}return super.mouseDragged(x,y,button,dx,dy);}
    @Override public boolean mouseReleased(double x,double y,int button){dragging=false;return super.mouseReleased(x,y,button);}
    @Override public boolean mouseScrolled(double x,double y,double horizontal,double vertical){
        if(UiKit.inside(uiX(x),uiY(y),GX,GY,GW+12,GH)){int step=ancestry?1:0;scroll[step]=Math.clamp(scroll[step]-(int)Math.round(vertical*(ancestry?LINEAGE_PITCH:CLASS_PITCH)),0,max(step));return true;}
        return super.mouseScrolled(x,y,horizontal,vertical);
    }
    @Override public boolean keyPressed(int key,int scan,int modifiers){
        int by=switch(key){case GLFW.GLFW_KEY_LEFT->-1;case GLFW.GLFW_KEY_RIGHT->1;case GLFW.GLFW_KEY_UP->-3;case GLFW.GLFW_KEY_DOWN->3;default->0;};
        if(by!=0){move(by);return true;}
        if(key==GLFW.GLFW_KEY_ENTER||key==GLFW.GLFW_KEY_KP_ENTER){confirm();return true;}
        if(key==GLFW.GLFW_KEY_PAGE_DOWN||key==GLFW.GLFW_KEY_PAGE_UP){int step=ancestry?1:0;scroll[step]=Math.clamp(scroll[step]+(key==GLFW.GLFW_KEY_PAGE_DOWN?GH-20:20-GH),0,max(step));return true;}
        return super.keyPressed(key,scan,modifiers);
    }
}
