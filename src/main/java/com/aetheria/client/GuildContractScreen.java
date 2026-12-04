package com.aetheria.client;
import com.aetheria.client.ui.*;
import com.aetheria.exploration.ContractBoard;
import com.aetheria.network.*;
import net.fabricmc.api.*;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import java.util.*;
/** Os quadros da guilda: o da vila (três ofertas diárias) e, em Valcoroa, o quadro mais difícil da coroa. */
@Environment(EnvType.CLIENT)
public final class GuildContractScreen extends AetheriaScreen {
    private static ContractSyncPayload state=ContractSyncPayload.empty();
    /** Uma sincronização com {@code open} ligado vem do diálogo de um cidadão da capital: mostrar aquele quadro agora. */
    public static void update(ContractSyncPayload p){state=p.opening("");if(!p.open().isEmpty())MinecraftClient.getInstance().setScreen(new GuildContractScreen(p.open()));}
    public static void reset(){state=ContractSyncPayload.empty();}
    private boolean capital;
    public GuildContractScreen(){this(activeCapital()?"capital":"village");}
    public GuildContractScreen(String board){super("screen.aetheria.contracts",2);capital=board.equals("capital");}
    private static boolean activeCapital(){var o=ContractBoard.offer(state.active());return o!=null&&o.board()==ContractBoard.Board.CAPITAL;}
    private static boolean capitalReachable(){return state.capitalOpen()||activeCapital();}
    private List<ContractBoard.Offer> offers(){return (capital?state.capital():state.village()).stream().map(ContractBoard::offer).filter(Objects::nonNull).limit(ContractBoard.SIZE).toList();}
    /** Contratos da capital só são aceitos e entregues dentro de Valcoroa; cancelar funciona em qualquer lugar. */
    private boolean locked(){return capital&&!state.capitalOpen();}
    private static String tr(String key,Object... args){return Text.translatable(key,args).getString();}
    @Override protected void init(){super.init();ClientPlayNetworking.send(new ContractActionPayload("refresh",""));}
    @Override protected void renderPage(DrawContext c,int mx,int my,float delta){
        UiKit.text(c,textRenderer,tr(capital?"ui.aetheria.contract.board_capital":"ui.aetheria.contract.board_village",state.day()+1),20,57,UiKit.TEXT_GOLD);
        UiKit.text(c,textRenderer,capital?tr(locked()?"ui.aetheria.contract.capital_locked":"ui.aetheria.contract.capital_open"):tr("ui.aetheria.contract.village_rule",state.total()),20,76,locked()?UiKit.TEXT_RED:UiKit.TEXT_MUTED);
        UiKit.tab(c,424,52,80,20,Text.translatable("ui.aetheria.contract.village"),UiKit.inside(mx,my,424,52,80,20),!capital);
        if(capitalReachable()||capital)UiKit.tab(c,508,52,80,20,Text.translatable("ui.aetheria.contract.capital"),UiKit.inside(mx,my,508,52,80,20),capital);
        var offers=offers();
        if(offers.isEmpty())UiKit.text(c,textRenderer,tr("ui.aetheria.contract.loading"),20,110,UiKit.TEXT_MUTED);
        for(int i=0;i<offers.size();i++){var o=offers.get(i);int x=18+i*190;boolean claimed=state.claimed().contains(o.id()),active=state.active().equals(o.id());int color=claimed?UiKit.TEXT_GREEN:active?UiKit.TEXT_GOLD:0xff788b9c;UiKit.card(c,x,98,184,207,color);
            c.drawItem(new ItemStack(Registries.ITEM.get(Identifier.of(o.icon()))),x+14,111);UiKit.wrapped(c,textRenderer,Text.translatableWithFallback("contract.aetheria."+o.id()+".title",o.title()),x+38,111,134,color);UiKit.wrapped(c,textRenderer,Text.translatableWithFallback("contract.aetheria."+o.id()+".desc",o.description()),x+14,148,155,UiKit.TEXT);
            UiKit.text(c,textRenderer,o.xp()+" XP · "+(o.defence()?Text.translatable("ui.aetheria.contract.defence").getString():tr(o.kill()?"ui.aetheria.contract.hunt":"ui.aetheria.contract.delivery")),x+14,199,UiKit.TEXT_GOLD);var reward=new ItemStack(Registries.ITEM.get(Identifier.of(o.reward())));c.drawItem(reward,x+14,218);UiKit.text(c,textRenderer,textRenderer.trimToWidth(o.rewardCount()+" × "+reward.getName().getString(),132),x+35,222,UiKit.TEXT_GREEN);
            if(active)UiKit.text(c,textRenderer,(o.kind()==ContractBoard.Kind.DEFEND?Text.translatable("ui.aetheria.contract.defended").getString():o.kind()==ContractBoard.Kind.RAID?Text.translatable("ui.aetheria.contract.raiders").getString():tr(o.kill()?"ui.aetheria.contract.kills":"ui.aetheria.contract.in_hand"))+state.progress()+" / "+o.count(),x+14,247,UiKit.TEXT);
            boolean complete=active&&state.progress()>=o.count();
            String label=claimed?"ui.aetheria.contract.done":complete?(locked()?"ui.aetheria.contract.deliver_capital":"ui.aetheria.contract.deliver"):active?"ui.aetheria.contract.cancel":locked()?"ui.aetheria.contract.capital_only":"ui.aetheria.contract.accept";
            UiKit.button(c,x+14,274,156,21,Text.translatable(label),UiKit.inside(mx,my,x+14,274,156,21),usable(o,claimed,active,complete));
        }
    }
    private boolean usable(ContractBoard.Offer o,boolean claimed,boolean active,boolean complete){return !claimed&&(active?!(complete&&locked()):state.active().isEmpty()&&!locked());}
    @Override protected boolean clickPage(double x,double y,int button){if(button!=0)return false;
        if(UiKit.inside(x,y,424,52,80,20)){capital=false;return true;}
        if(UiKit.inside(x,y,508,52,80,20)&&(capitalReachable()||capital)){capital=true;return true;}
        var offers=offers();
        for(int i=0;i<offers.size();i++)if(UiKit.inside(x,y,32+i*190,274,156,21)){var o=offers.get(i);boolean claimed=state.claimed().contains(o.id()),active=state.active().equals(o.id()),complete=active&&state.progress()>=o.count();
            if(usable(o,claimed,active,complete))ClientPlayNetworking.send(new ContractActionPayload(active?(complete?"claim":"cancel"):"accept",o.id()));return true;}
        return false;}
}
