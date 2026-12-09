package com.aetheria.client;

import com.aetheria.client.ui.AetheriaScreen;
import com.aetheria.client.ui.UiKit;
import com.aetheria.network.QuestActionPayload;
import com.aetheria.quests.PlayerQuestData;
import com.aetheria.quests.QuestDefinition;
import com.aetheria.quests.QuestGroups;
import com.aetheria.quests.QuestObjective;
import com.aetheria.quests.QuestRules;
import com.aetheria.quests.Quests;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.item.ItemStack;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;
import java.util.ArrayList;
import java.util.List;

/**
 * O diário de quests. À esquerda, as quests da aba aberta arquivadas nos seus grupos (história principal, arcos, provações
 * elementais, histórias paralelas, tarefas, a jornada antiga), numa lista que rola. À direita, tudo sobre a quest
 * escolhida num painel que também rola: a descrição inteira, cada passo com seu estado, cada recompensa com seu ícone
 * (passe o mouse sobre uma para ver a dica), ou as falas de quem a dá. Nada é cortado: texto longo quebra a linha e o painel
 * scrolls. A quest under way can be pinned to the tracker (shown or hidden in the HUD menu, H).
 */
@Environment(EnvType.CLIENT)
public final class QuestScreen extends AetheriaScreen {
    /** A lista que rola à esquerda e os detalhes que rolam à direita, em pixels do canvas. */
    private static final int LX=18,LY=82,LW=350,LH=212,LBAR=370,DX=396,DY=120,DW=174,DH=156,DBAR=574;
    private static final int ROW_H=23,ROW_PITCH=26,HEADER_PITCH=16;
    private static final String[] TABS={"ui.aetheria.quest.tab.active","ui.aetheria.quest.tab.done","ui.aetheria.quest.tab.all"};
    private static final String[] LINE_CAPTIONS={"ui.aetheria.quest.line.available","ui.aetheria.quest.line.active","ui.aetheria.quest.line.completed","ui.aetheria.quest.line.claimed"};
    private QuestDefinition selected = Quests.byId("despertar").orElseThrow();
    public QuestScreen() { super("screen.aetheria.quests", 2); }
    private PlayerQuestData data() { var p = ClientQuests.get(); return new PlayerQuestData(p.active(), p.claimed(), p.progress()); }
    private int category,listScroll,detailScroll,detailMax;
    private float listShown;
    private QuestDefinition scrolledQuest;
    private boolean showDialogue,scrolledDialogue,dragList,dragDetail;
    /** Giving a quest up takes two clicks: the quest the first click named, and until when the second counts. */
    private String abandonArmed="";
    private long abandonUntil;
    private static final long ABANDON_WINDOW_MS=4000;
    /**
     * What the button under a quest does. Nobody starts a quest here any more: one under way can be given up, a
     * finished one handed in, and one that was given up picked up again.
     */
    private enum Act{NONE,CLAIM,ABANDON,RESUME}
    private static Act act(QuestDefinition q,PlayerQuestData p){
        return switch(QuestRules.state(q,p)){case COMPLETED->Act.CLAIM;case ACTIVE->Act.ABANDON;case AVAILABLE->p.abandoned(q.id())?Act.RESUME:Act.NONE;default->Act.NONE;};
    }
    /** Where a finished quest pays: in the journal, or with whoever asked for it (the reward is always fetched by hand). */
    static Text claimWhere(QuestDefinition q){
        String who=q.npc().isEmpty()?"":com.aetheria.quests.StoryNpcs.recipient(q);
        if(who.isEmpty())return Text.translatable("ui.aetheria.quest.claim_in_journal");
        if(who.equals("minecraft:villager"))return Text.translatable("ui.aetheria.quest.claim_with.villager");
        if(who.equals("aetheria:traveler"))return Text.translatable("ui.aetheria.quest.claim_with.traveler");
        return Text.translatable("ui.aetheria.quest.claim_with",com.aetheria.quests.StoryNpcs.NAMES.getOrDefault(who,who));
    }
    /**
     * How a quest that has not begun will begin, as much as the hint level allows: off says only that it has not begun;
     * subtle says where to look, never what to do; normal adds the first step.
     */
    static Text beginning(QuestDefinition q,PlayerQuestData p){
        String hints=com.aetheria.client.config.ClientPreferences.get().hints;
        if("off".equals(hints))return Text.translatable("ui.aetheria.quest.begins.off");
        var where=where(q,p);
        if(!"normal".equals(hints)||q.objectives().isEmpty())return where;
        return where.copy().append(" ").append(Text.translatable("ui.aetheria.quest.begins.first",objectiveText(q,0)));
    }
    private static Text where(QuestDefinition q,PlayerQuestData p){
        if(com.aetheria.quests.QuestTriggers.kind(q)==com.aetheria.quests.QuestTriggers.Kind.CONTEXT&&com.aetheria.quests.QuestTriggers.contextLoad(p.active())>=com.aetheria.quests.QuestTriggers.CONTEXT_LIMIT)
            return Text.translatable("ui.aetheria.quest.begins.limit",com.aetheria.quests.QuestTriggers.CONTEXT_LIMIT);
        if(q.npc().equals("minecraft:villager"))return Text.translatable("ui.aetheria.quest.begins.villager");
        if(q.npc().equals("aetheria:traveler"))return Text.translatable("ui.aetheria.quest.begins.traveler");
        if(!q.npc().isEmpty())return Text.translatable("ui.aetheria.quest.begins.npc",com.aetheria.quests.StoryNpcs.NAMES.getOrDefault(q.npc(),q.npc()));
        return Text.translatable("ui.aetheria.quest.begins.discovery");
    }
    /** Uma linha da lista: um título de grupo (quest == null) ou uma quest. */
    private record Row(QuestDefinition quest,QuestGroups.Group group,int y,int done,int total){}
    private final List<Row> rows=new ArrayList<>();
    /** As quests da lista na ordem mostrada (as linhas sem os títulos), e os stacks desenhados como ícones. */
    private final List<QuestDefinition> order=new ArrayList<>();
    private final List<ItemStack> rewards=new ArrayList<>();
    private static final java.util.Map<String,ItemStack> ICONS=new java.util.HashMap<>();
    private static ItemStack icon(String id){return ICONS.computeIfAbsent(id,k->new ItemStack(net.minecraft.registry.Registries.ITEM.get(net.minecraft.util.Identifier.of(k))));}
    private Object rowsFor;private int rowsCategory=-1,rowsCatalog=-1,listHeight;

    private List<QuestDefinition> entries(){
        var p = data();
        return Quests.all().stream().filter(q -> switch(category){
            case 0 -> p.isActive(q.id()); case 1 -> p.isClaimed(q.id()); default -> true;
        }).toList();
    }
    /** Arquiva as quests da aba nos seus grupos; só é refeito quando a aba, o catálogo ou o estado sincronizado mudam. */
    private void rows(PlayerQuestData p){
        var sync=ClientQuests.get();int catalog=Quests.all().size();
        if(rowsFor==sync&&rowsCategory==category&&rowsCatalog==catalog)return;
        rowsFor=sync;rowsCategory=category;rowsCatalog=catalog;rows.clear();order.clear();
        var list=entries();int y=0;
        for(var group:QuestGroups.Group.values()){
            var members=list.stream().filter(q->QuestGroups.of(q.id())==group).toList();
            if(members.isEmpty())continue;
            if(y>0)y+=4;
            rows.add(new Row(null,group,y,(int)members.stream().filter(q->p.isClaimed(q.id())).count(),members.size()));y+=HEADER_PITCH;
            for(var q:members){rows.add(new Row(q,group,y,0,0));order.add(q);y+=ROW_PITCH;}
        }
        listHeight=Math.max(0,y-3);
    }
    private int listMax(){return Math.max(0,listHeight-LH);}
    private List<QuestDefinition> listed(){return order;}
    /** Rola a lista só o suficiente para a linha da quest escolhida (e o título do grupo, quando ela é a primeira) aparecer. */
    private void reveal(){
        for(int i=0;i<rows.size();i++){var r=rows.get(i);if(r.quest()!=selected)continue;
            int top=i>0&&rows.get(i-1).quest()==null?rows.get(i-1).y():r.y();
            if(top<listScroll)listScroll=top;
            if(r.y()+ROW_H>listScroll+LH)listScroll=r.y()+ROW_H-LH;
            listScroll=Math.clamp(listScroll,0,listMax());return;}
    }
    public void selectQuest(String id){
        selected=Quests.byId(id).orElseThrow();category=data().isActive(id)?0:data().isClaimed(id)?1:2;
        rowsFor=null;rows(data());reveal();listShown=listScroll;
    }
    public static Text questTitle(QuestDefinition q) { return com.aetheria.quests.QuestText.title(q); }
    /** A step in the reader's language: its own words when it has them, else described from its type and target. */
    public static Text objectiveText(QuestDefinition q,int index) { var t=com.aetheria.quests.QuestText.step(q,index); return t!=null?t:objectiveText(q.objectives().get(index)); }
    public static Text objectiveText(QuestObjective objective) {
        if (!objective.label().isEmpty()) return Text.literal(objective.label());
        String id = objective.target().replace(':', '.');
        return switch (objective.type()) {
            case KILL_MOB, DEFEAT_BOSS -> Text.translatable("ui.aetheria.objective.kill", objective.count(), Text.translatable("entity." + id));
            case COLLECT_ITEM -> Text.translatable("ui.aetheria.objective.collect", objective.count(), net.minecraft.registry.Registries.ITEM.get(net.minecraft.util.Identifier.of(objective.target())).getName());
            case CRAFT_ITEM -> Text.translatable("ui.aetheria.objective.craft", objective.count(), net.minecraft.registry.Registries.ITEM.get(net.minecraft.util.Identifier.of(objective.target())).getName());
            case USE_ABILITY -> Text.translatable("ui.aetheria.objective.ability", objective.count());
            case TRIGGER_COMBO -> Text.translatable("ui.aetheria.objective.combo", objective.count());
            case INTERACT_RITUAL -> Text.translatable("ui.aetheria.objective.ritual");
            case OBSERVE_CREATURE -> Text.translatable("ui.aetheria.objective.observe", objective.count());
            case DEFEND_POINT -> Text.translatable("ui.aetheria.objective.defend", objective.count());
            case REACH_LEVEL -> Text.translatable("ui.aetheria.objective.level", objective.target());
            case CLEAR_TRIAL -> Text.translatable(objective.target().equals("abyssal_leviathan")?"ui.aetheria.objective.trial_leviathan":"ui.aetheria.objective.trial");
            case VISIT_BIOME -> Text.translatable("ui.aetheria.objective.biome_above");
            case VISIT_STRUCTURE -> Text.translatable("ui.aetheria.objective.abyssal_sanctuary");
            default -> Text.literal(objective.describe());
        };
    }
    private int color(QuestRules.State s) {
        return switch (s) {
            case LOCKED -> 0xFF5B6779; case AVAILABLE -> UiKit.TEXT_GOLD;
            case ACTIVE -> 0xFF80BDF2; case COMPLETED -> 0xFFFFD582; case CLAIMED -> UiKit.TEXT_GREEN;
        };
    }
    private int sx(int ux){return Math.round((float)((ux-uiX(0))*uiScale()));}
    private int sy(int uy){return Math.round((float)((uy-uiY(0))*uiScale()));}
    /** Uma linha, encolhida até 70% para caber na largura; só passando disso ela é cortada, com reticências. */
    private void fitted(DrawContext c,String text,int x,int y,int width,int color){
        int w=textRenderer.getWidth(text);float s=Math.max(.7F,Math.min(1F,width/(float)Math.max(1,w)));
        if(w*s>width)text=textRenderer.trimToWidth(text,(int)(width/s)-textRenderer.getWidth("…"))+"…";
        var m=c.getMatrices();m.push();m.translate(x,y+(1-s)*4,0);m.scale(s,s,1);c.drawText(textRenderer,text,0,0,color,false);m.pop();
    }
    /** Texto quebrado na posição do cursor; devolve o cursor depois dele. Linhas fora da área visível são puladas, não medidas à toa. */
    private int flow(DrawContext c,Text text,int x,int y,int width,int color,int top,int bottom){
        for(OrderedText line:textRenderer.wrapLines(text,width)){if(y+9>=top&&y<=bottom)c.drawText(textRenderer,line,x,y,color,false);y+=10;}
        return y;
    }
    private static int thumb(int view,int max){return Math.max(18,view*view/(max+view));}
    private void bar(DrawContext c,int x,int y,int view,int max,float shown,boolean hot){
        if(max<=0)return;int t=thumb(view,max),ty=y+Math.round((view-t)*shown/max);
        c.fill(x,y,x+3,y+view,0x60000000);c.fill(x,ty,x+3,ty+t,hot?UiKit.TEXT_GOLD:UiKit.BORDER);
    }
    @Override
    protected void renderPage(DrawContext c, int mx, int my, float delta) {
        var p = data();
        rows(p);
        var list=listed();
        if (!list.contains(selected)) selected=list.isEmpty()?null:list.getFirst();
        for(int i=0;i<3;i++)UiKit.button(c,18+i*92,54,88,22,Text.translatable(TABS[i]),category==i||UiKit.inside(mx,my,18+i*92,54,88,22),true);
        UiKit.button(c,298,54,72,22,Text.translatable("ui.aetheria.quest.contracts"),UiKit.inside(mx,my,298,54,72,22),true);
        // ---- a lista: títulos de grupo e quests, recortados na sua área visível
        listScroll=Math.clamp(listScroll,0,listMax());
        float gap=listScroll-listShown;
        listShown=com.aetheria.client.config.ClientPreferences.get().reducedMotion||Math.abs(gap)<.5F?listScroll:listShown+gap*Math.min(1F,delta*.5F);
        int off=Math.round(listShown);boolean inList=UiKit.inside(mx,my,LX,LY,LW,LH);String pinned=QuestTracker.pinned();
        c.enableScissor(sx(LX),sy(LY),sx(LX+LW),sy(LY+LH));
        for(var r:rows){
            int y=LY+r.y()-off;if(y>LY+LH||y+ROW_H<LY)continue;
            if(r.quest()==null){
                // Título: o nome do grupo na sua cor, um filete, e quanto dele já foi concluído.
                String name=Text.translatable(r.group().key()).getString(),count=r.done()+" / "+r.total();
                c.fill(LX,y+5,LX+3,y+8,r.group().color);
                UiKit.text(c,textRenderer,name,LX+7,y+2,r.group().color);
                int from=LX+11+textRenderer.getWidth(name),to=LX+LW-8-textRenderer.getWidth(count);
                if(to>from)c.fill(from,y+6,to,y+7,(r.group().color&0xFFFFFF)|0x50000000);
                UiKit.text(c,textRenderer,count,LX+LW-4-textRenderer.getWidth(count),y+2,UiKit.TEXT_MUTED);
                continue;
            }
            var q=r.quest();var state=QuestRules.state(q,p);boolean hover=inList&&UiKit.inside(mx,my,LX,y,LW,ROW_H);
            UiKit.card(c,LX,y,LW,ROW_H,r.group().color);if(selected==q)c.drawGuiTexture(UiKit.CARD_SELECTED,LX,y,LW,ROW_H);else if(hover)c.fill(LX+4,y+2,LX+LW-2,y+ROW_H-2,0x185CDECE);
            c.drawItem(icon(q.rewardItem()),LX+7,y+3);
            fitted(c,questTitle(q).getString(),LX+29,y+7,206,color(state));
            String label=Text.translatable(state==QuestRules.State.AVAILABLE&&p.abandoned(q.id())?"ui.aetheria.quest.abandoned":"ui.aetheria.quest."+state.name().toLowerCase(java.util.Locale.ROOT)).getString();
            fitted(c,label,LX+254,y+7,q.id().equals(pinned)?78:90,color(state));
            if(q.id().equals(pinned))UiKit.diamond(c,LX+LW-9,y+11,4,UiKit.TEXT_GOLD);
        }
        c.disableScissor();
        if(listMax()>0){
            if(off>0)c.fillGradient(LX,LY,LX+LW,LY+8,0xe0101826,0x00101826);
            if(off<listMax())c.fillGradient(LX,LY+LH-8,LX+LW,LY+LH,0x00101826,0xe0101826);
            bar(c,LBAR,LY,LH,listMax(),listShown,dragList||UiKit.inside(mx,my,LBAR-3,LY,9,LH));
        }
        UiKit.centered(c,textRenderer,Text.translatable("ui.aetheria.quest.summary",list.size(),p.claimed().size(),Quests.all().size()).getString(),194,304,UiKit.TEXT_MUTED);
        // ---- os detalhes da quest escolhida
        UiKit.button(c,384,54,198,22,Text.translatable(showDialogue?"ui.aetheria.quest.objective":"ui.aetheria.quest.lines"),UiKit.inside(mx,my,384,54,198,22),selected!=null);
        UiKit.card(c,384,80,198,238,selected==null?UiKit.TEXT_MUTED:color(QuestRules.state(selected,p)));
        if (selected==null) { flow(c,Text.translatable("ui.aetheria.quest.empty"),398,94,170,UiKit.TEXT_MUTED,80,318);return; }
        var group=QuestGroups.of(selected.id());
        var titleLines=textRenderer.wrapLines(questTitle(selected),170);
        for(int i=0;i<Math.min(2,titleLines.size());i++)c.drawText(textRenderer,titleLines.get(i),398,88+i*10,UiKit.TEXT_GOLD,false);
        UiKit.text(c,textRenderer,Text.translatable(group.key()).getString(),398,109,group.color);
        if(scrolledQuest!=selected||scrolledDialogue!=showDialogue){
            detailScroll=0;scrolledQuest=selected;scrolledDialogue=showDialogue;rewards.clear();
            for(var reward:selected.items())rewards.add(new ItemStack(net.minecraft.registry.Registries.ITEM.get(net.minecraft.util.Identifier.of(reward.item())),reward.count()));
        }
        detailScroll=Math.clamp(detailScroll,0,detailMax);
        ItemStack hovered=ItemStack.EMPTY;boolean inDetail=UiKit.inside(mx,my,DX,DY,DW,DH);
        int top=DY,bottom=DY+DH,y=DY-detailScroll;
        c.enableScissor(sx(DX),sy(DY),sx(DX+DW),sy(DY+DH));
        if(showDialogue){
            var said=selected.dialogue();
            if(said.isEmpty())y=flow(c,Text.translatable("ui.aetheria.quest.no_lines"),DX,y,DW,UiKit.TEXT,top,bottom);
            for(int i=0;i<said.size();i++){
                // Quests da história trazem quatro falas (oferta, lembrete, entrega, memória); tarefas podem trazer menos.
                if(said.size()==4){if(y+9>=top&&y<=bottom)UiKit.text(c,textRenderer,Text.translatable(LINE_CAPTIONS[i]).getString(),DX,y,UiKit.TEXT_GOLD);y+=11;}
                y=flow(c,com.aetheria.quests.QuestText.dialogue(selected,i),DX,y,DW,UiKit.TEXT,top,bottom)+6;
            }
        }else{
            y=flow(c,com.aetheria.quests.QuestText.description(selected),DX,y,DW,UiKit.TEXT,top,bottom)+4;
            if(y+1>=top&&y<=bottom)UiKit.divider(c,DX,y,DW);y+=7;
            // Cada passo, em ordem: concluídos, o que está em andamento (com sua barra) e os que ainda estão fechados.
            int current=0;
            while(current<selected.objectives().size()-1 && p.progress(selected.id(),current)>=selected.objectives().get(current).count())current++;
            boolean started=p.isActive(selected.id())||p.isClaimed(selected.id());
            for(int i=0;i<selected.objectives().size();i++){
                var objective=selected.objectives().get(i);int progress=QuestRules.objectiveProgress(p,selected,i);
                boolean done=p.isClaimed(selected.id())||started&&progress>=objective.count(),now=started&&!done&&i==current;
                int tint=done?UiKit.TEXT_GREEN:now?UiKit.TEXT:UiKit.TEXT_MUTED;
                if(y+9>=top&&y<=bottom)UiKit.text(c,textRenderer,done?"✔":now?"▶":(i+1)+".",DX,y,done?UiKit.TEXT_GREEN:now?UiKit.TEXT_GOLD:UiKit.TEXT_MUTED);
                y=flow(c,objectiveText(selected,i),DX+12,y,DW-12,tint,top,bottom);
                if(now){
                    if(y+8>=top&&y<=bottom){UiKit.bar(c,DX+14,y+2,DW-62,5,progress/(float)objective.count(),UiKit.VIGOR_A,UiKit.VIGOR_B);
                        String count=progress+" / "+objective.count();UiKit.text(c,textRenderer,count,DX+DW-textRenderer.getWidth(count)-2,y,UiKit.TEXT);}
                    y+=12;
                }
                y+=3;
            }
            y+=2;if(y+1>=top&&y<=bottom)UiKit.divider(c,DX,y,DW);y+=7;
            if(y+9>=top&&y<=bottom)UiKit.text(c,textRenderer,Text.translatable("ui.aetheria.quest.rewards",selected.rewardXp(),selected.rewardPoints()).getString(),DX,y,UiKit.TEXT_GOLD);y+=13;
            // Cada item da recompensa, com sua quantidade; a dica do que está sob o mouse é desenhada por último, por cima de tudo.
            var items=rewards;
            for(int i=0;i<items.size();i++){
                var stack=items.get(i);
                int ix=DX+(i%8)*21,iy=y+(i/8)*21;
                if(iy+18>=top&&iy<=bottom){
                    boolean over=inDetail&&UiKit.inside(mx,my,ix,iy,18,18);
                    c.fill(ix,iy,ix+18,iy+18,over?0x60ffffff:0x40101a25);c.drawBorder(ix,iy,18,18,over?UiKit.TEXT_GOLD:0xff435063);
                    c.drawItem(stack,ix+1,iy+1);c.drawItemInSlot(textRenderer,stack,ix+1,iy+1);
                    if(over)hovered=stack;
                }
            }
            if(!items.isEmpty())y+=((items.size()+7)/8)*21;
        }
        c.disableScissor();
        detailMax=Math.max(0,y+detailScroll-DY-DH+2);
        // Soft edges where the page goes on past the window, as in the list and the creation grid.
        // (above the item icons, which the game draws 150 deep)
        c.getMatrices().push();c.getMatrices().translate(0,0,250);
        if(detailScroll>0)c.fillGradient(DX,DY,DX+DW,DY+8,0xe0101826,0x00101826);
        if(detailScroll<detailMax)c.fillGradient(DX,DY+DH-8,DX+DW,DY+DH,0x00101826,0xe0101826);
        c.getMatrices().pop();
        if(detailMax>0){
            if(detailScroll>0)c.fillGradient(DX,DY,DX+DW,DY+7,0xe0101826,0x00101826);
            if(detailScroll<detailMax)c.fillGradient(DX,DY+DH-7,DX+DW,DY+DH,0x00101826,0xe0101826);
            bar(c,DBAR,DY,DH,detailMax,detailScroll,dragDetail||UiKit.inside(mx,my,DBAR-3,DY,9,DH));
        }
        var state=QuestRules.state(selected,p);
        var act=act(selected,p);
        boolean armed=act==Act.ABANDON&&selected.id().equals(abandonArmed)&&System.currentTimeMillis()<abandonUntil,overAct=UiKit.inside(mx,my,398,283,124,23);
        UiKit.button(c,398,283,124,23,Text.translatable(switch(act){case CLAIM->"ui.aetheria.claim";case ABANDON->armed?"ui.aetheria.quest.abandon_confirm":"ui.aetheria.quest.abandon";case RESUME->"ui.aetheria.quest.resume";
            default->state==QuestRules.State.CLAIMED?"ui.aetheria.claimed":state==QuestRules.State.LOCKED?"ui.aetheria.quest.locked":"ui.aetheria.quest.not_begun";}),overAct,act!=Act.NONE);
        // Fixar: o rastreador segue esta quest enquanto ela estiver em andamento.
        boolean isPinned=selected.id().equals(QuestTracker.pinned()),canPin=p.isActive(selected.id());
        UiKit.button(c,526,283,44,23,Text.translatable(isPinned?"ui.aetheria.quest.unpin":"ui.aetheria.quest.pin"),isPinned||UiKit.inside(mx,my,526,283,44,23),canPin||isPinned);
        if(!hovered.isEmpty())c.drawItemTooltip(textRenderer,hovered,mx,my);
        // The button explains itself: what giving up costs, and how a quest that has not begun will begin.
        else if(overAct&&act==Act.ABANDON)c.drawOrderedTooltip(textRenderer,textRenderer.wrapLines(Text.translatable("ui.aetheria.quest.abandon_hint"),170),mx,my);
        else if(overAct&&act==Act.RESUME)c.drawOrderedTooltip(textRenderer,textRenderer.wrapLines(Text.translatable("ui.aetheria.quest.resume_hint"),170),mx,my);
        else if(overAct&&state==QuestRules.State.AVAILABLE)c.drawOrderedTooltip(textRenderer,textRenderer.wrapLines(beginning(selected,p),170),mx,my);
        else if(UiKit.inside(mx,my,526,283,44,23))c.drawOrderedTooltip(textRenderer,textRenderer.wrapLines(Text.translatable(canPin||isPinned?"ui.aetheria.quest.pin_hint":"ui.aetheria.quest.pin_locked"),150),mx,my);
    }
    private void dragTo(double y,boolean listBar){
        if(listBar){int max=listMax();if(max<=0)return;int t=thumb(LH,max);listScroll=Math.clamp(Math.round((float)((y-LY-t/2.0)/Math.max(1,LH-t)*max)),0,max);listShown=listScroll;}
        else{if(detailMax<=0)return;int t=thumb(DH,detailMax);detailScroll=Math.clamp(Math.round((float)((y-DY-t/2.0)/Math.max(1,DH-t)*detailMax)),0,detailMax);}
    }
    @Override public boolean mouseScrolled(double x,double y,double horizontal,double vertical){
        double ux=uiX(x),uy=uiY(y);
        if(UiKit.inside(ux,uy,LX,LY,LW+8,LH)&&listMax()>0){listScroll=Math.clamp(listScroll-(int)Math.round(vertical*ROW_PITCH),0,listMax());return true;}
        if(UiKit.inside(ux,uy,384,80,198,200)&&detailMax>0){detailScroll=Math.clamp(detailScroll-(int)Math.round(vertical*20),0,detailMax);return true;}
        return super.mouseScrolled(x,y,horizontal,vertical);
    }
    @Override public boolean mouseDragged(double x,double y,int button,double dx,double dy){
        if(button==0&&(dragList||dragDetail)){dragTo(uiY(y),dragList);return true;}
        return super.mouseDragged(x,y,button,dx,dy);
    }
    @Override public boolean mouseReleased(double x,double y,int button){dragList=dragDetail=false;return super.mouseReleased(x,y,button);}
    private void act() {
        if(selected==null)return;
        switch (act(selected, data())) {
            case CLAIM -> ClientPlayNetworking.send(new QuestActionPayload(selected.id(), QuestActionPayload.CLAIM));
            case RESUME -> ClientPlayNetworking.send(new QuestActionPayload(selected.id(), QuestActionPayload.RESUME));
            case ABANDON -> {
                // The first click only asks; the second, within a few seconds and on the same quest, gives it up.
                if (selected.id().equals(abandonArmed) && System.currentTimeMillis() < abandonUntil) {
                    ClientPlayNetworking.send(new QuestActionPayload(selected.id(), QuestActionPayload.ABANDON));
                    abandonArmed = "";
                } else { abandonArmed = selected.id(); abandonUntil = System.currentTimeMillis() + ABANDON_WINDOW_MS; }
            }
            default -> { }
        }
    }
    @Override
    protected boolean clickPage(double x, double y, int button) {
        if (button != 0) return false;
        if(UiKit.inside(x,y,384,54,198,22)){showDialogue=!showDialogue;return true;}
        if(UiKit.inside(x,y,298,54,72,22)){client.setScreen(new GuildContractScreen());return true;}
        for(int i=0;i<3;i++)if(UiKit.inside(x,y,18+i*92,54,88,22)){category=i;listScroll=0;listShown=0;rowsFor=null;rows(data());var list=listed();selected=list.isEmpty()?null:list.getFirst();return true;}
        if(listMax()>0&&UiKit.inside(x,y,LBAR-3,LY,9,LH)){dragList=true;dragTo(y,true);return true;}
        if(detailMax>0&&UiKit.inside(x,y,DBAR-3,DY,9,DH)){dragDetail=true;dragTo(y,false);return true;}
        if(UiKit.inside(x,y,LX,LY,LW,LH)){
            int off=Math.round(listShown);
            for(var r:rows)if(r.quest()!=null&&UiKit.inside(x,y,LX,LY+r.y()-off,LW,ROW_H)){selected=r.quest();reveal();return true;}
            return false;
        }
        if (UiKit.inside(x, y, 398, 283, 124, 23)) { act(); return true; }
        if (UiKit.inside(x, y, 526, 283, 44, 23) && selected != null) {
            boolean isPinned=selected.id().equals(QuestTracker.pinned());
            if(isPinned)QuestTracker.pin("");else if(data().isActive(selected.id()))QuestTracker.pin(selected.id());
            return true;
        }
        return false;
    }
    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if(key==GLFW.GLFW_KEY_PAGE_DOWN||key==GLFW.GLFW_KEY_PAGE_UP){detailScroll=Math.clamp(detailScroll+(key==GLFW.GLFW_KEY_PAGE_DOWN?30:-30),0,detailMax);return true;}
        if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) { act(); return true; }
        if (key == GLFW.GLFW_KEY_RIGHT || key == GLFW.GLFW_KEY_LEFT || key == GLFW.GLFW_KEY_DOWN || key == GLFW.GLFW_KEY_UP) {
            rows(data());var all = listed();
            if(all.isEmpty())return true;
            boolean forward=key == GLFW.GLFW_KEY_RIGHT || key == GLFW.GLFW_KEY_DOWN;
            selected = all.get(Math.floorMod(all.indexOf(selected) + (forward ? 1 : -1), all.size())); reveal(); return true;
        }
        return super.keyPressed(key, scan, modifiers);
    }
}
