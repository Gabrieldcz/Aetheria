package com.aetheria.client;

import com.aetheria.client.ui.*;
import com.aetheria.wildlife.*;
import net.fabricmc.api.*;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import java.util.*;

@Environment(EnvType.CLIENT)
public final class BestiaryScreen extends AetheriaScreen {
    private int selected,page,discovery,role,biomePage;private boolean materials,biomePicker;
    private String biomeFilter="",query="";private MobEntity preview;private long previewTick=-1;private int renderedIndex=-1;
    private TextFieldWidget search;private float angle=.95F;
    private String filterKey="";private List<Integer> filterCache=List.of();
    private static final String[] ROLES={"all","passive","neutral","hostile","elite"};
    private static final List<CreatureCatalog.Spec> ENTRIES=entries();
    private static final List<String> BIOMES=EcologyCatalog.BIOMES.keySet().stream().sorted().toList();
    public int renderedIndex(){return renderedIndex;}
    /** F4 gait shots (HorizonViewSmokeTest): the preview walks at full stride instead of the page's gentle 12%. */
    private static final boolean QA_STRIDE=System.getProperty("aetheria.bestiaryShots")!=null;
    public static int entryCount(){return ENTRIES.size();}
    public int filteredEntryCount(){return filtered().size();}
    public String activeBiomeFilter(){return biomeFilter;}
    private static List<CreatureCatalog.Spec> entries(){
        var all=new ArrayList<>(CreatureCatalog.SPECS);
        for(String[] v:new String[][]{
            {"astral_sentinel","prism_forest","elite","630","2.8","MIT","cleannrooster"},
            {"cinder_archon","cinder_forest","elite","690","2.7","MIT","cleannrooster"},
            {"tide_warden","ocean","elite","720","2.9","MIT","cleannrooster"},
            {"root_herald","forest","elite","750","3","MIT","cleannrooster"},
            {"void_echo","the_end","elite","810","3.3","MIT","cleannrooster"},
            {"abyssal_leviathan","ocean","elite","520","2.3","LGPL-3.0","Ice and Fire"},
            {"root_stalker","forest","hostile","30","1.1","LGPL-3.0-only","Ice and Fire"},
            {"crystal_deer","forest","passive","14","1.4","CC-BY-4.0","FrenchKrab"},
            {"songbird","forest","passive","6","0.45","MIT","Aetheria"},
            {"glowfinch","forest","passive","6","0.45","MIT","Aetheria"},
            {"root_warden","forest","elite","360","4.6","LGPL-3.0-only","Ice and Fire"},
            {"hades","nether","elite","900","3.6","Original","Aetheria"},
            {"cerberus","nether","elite","440","2.4","Original","Aetheria"},
            {"charon","nether","elite","380","2.7","Original","Aetheria"},
            {"zeus","mountains","elite","1000","3.4","Original","Aetheria"},
            {"brood_mother","caves","elite","300","1.7","Original","Aetheria"},
            {"headless_knight","plains","elite","320","2.3","Original","Aetheria"},
            {"scorpion_king","desert","elite","360","2.1","Original","Aetheria"},
            {"wendigo","snowy_plains","elite","340","3.2","Original","Aetheria"},
            {"swamp_hag","swamp","elite","280","2.3","Original","Aetheria"},
            {"cronos","nether","elite","1300","4.2","Original","Aetheria"},
            {"medusa","beach","elite","320","2.6","Original","Aetheria"},
            // The last foe: listed only once he has been seen (see filtered), so the page never spoils the ending.
            {"herobrine","the_end","elite","840","1.8","Public domain","hbmod"}})
            all.add(new CreatureCatalog.Spec(v[0],v[0],v[1],v[0].equals("abyssal_leviathan")?"swim":Set.of("songbird","glowfinch").contains(v[0])?"fly":"ground",v[2],"guard",1,Float.parseFloat(v[4]),1,Float.parseFloat(v[3]),6,.25F,v[5],v[6]));
        // Variantes de um tipo de entidade: os dragões elementais e as feras dos covis ganham cada um sua página.
        for(String el:com.aetheria.dragon.ElementalDragonEntity.ELEMENTS)
            all.add(new CreatureCatalog.Spec("dragon_"+el,"dragon_"+el,"mountains","fly","elite","guard",3.2F,2.6F,1,320,10,.3F,"MIT","Aetheria"));
        for(String kind:com.aetheria.lair.BeastBossEntity.KINDS)
            all.add(new CreatureCatalog.Spec("beast_"+kind,"beast_"+kind,kind.equals("bellringer")?"caves":"forest","ground","elite","guard",1.6F,3.4F,1,kind.equals("naja")?360:kind.equals("bellringer")?380:kind.equals("abyss")?460:420,12,.25F,"MIT","Aetheria"));
        return List.copyOf(all);
    }
    public static int indexOf(String id){for(int i=0;i<ENTRIES.size();i++)if(ENTRIES.get(i).id().equals(id))return i;return -1;}
    /** A entidade de prévia: as páginas de variante montam seu tipo de entidade e definem o elemento ou o tipo. */
    private MobEntity createPreview(String id){
        if(id.startsWith("dragon_")){var d=com.aetheria.dragon.Dragons.DRAGON.create(client.world);if(d!=null)d.setElement(java.util.Arrays.asList(com.aetheria.dragon.ElementalDragonEntity.ELEMENTS).indexOf(id.substring(7)));return d;}
        if(id.startsWith("beast_")){var b=com.aetheria.lair.BeastLairs.BEAST.create(client.world);if(b!=null)b.setup(java.util.Arrays.asList(com.aetheria.lair.BeastBossEntity.KINDS).indexOf(id.substring(6)),null,0);return b;}
        return Registries.ENTITY_TYPE.get(Identifier.of("aetheria",id)).create(client.world) instanceof MobEntity mob?mob:null;
    }
    public BestiaryScreen(){super("screen.aetheria.bestiary",3);}
    @Override protected void init(){
        // the game's field inside the carved box of the mod (UiKit.field), drawn without its own frame
        super.init();search=new TextFieldWidget(textRenderer,25,61,176,9,text("search"));search.setDrawsBackground(false);search.setEditableColor(UiKit.TEXT);
        search.setMaxLength(80);search.setText(query);search.setPlaceholder(text("search").copy().withColor(UiKit.TEXT_MUTED&0xFFFFFF));search.setChangedListener(s->{query=s;page=0;});addSelectableChild(search);
    }
    private boolean hasActiveFilters(){return !query.isBlank()||role>0||discovery>0||!biomeFilter.isEmpty();}
    public void clearFilters(){query="";role=0;discovery=0;biomeFilter="";page=0;if(search!=null)search.setText("");}
    public void select(int index){selected=Math.clamp(index,0,ENTRIES.size()-1);page=selected/8;preview=null;}
    private static String name(CreatureCatalog.Spec s){return Text.translatable("entity.aetheria."+s.id()).getString();}
    private static String biomeName(String id){var p=Identifier.of(id);return Text.translatable("biome."+p.getNamespace()+"."+p.getPath()).getString();}
    private static Text text(String key,Object... args){return Text.translatable("bestiary.aetheria."+key,args);}
    private static String normalized(String value){return java.text.Normalizer.normalize(value,java.text.Normalizer.Form.NFD).replaceAll("\\p{M}+","").toLowerCase(Locale.ROOT);}
    private List<Integer> filtered(){
        String key=query+"|"+role+"|"+discovery+"|"+biomeFilter+"|"+ClientFieldNotes.revision();if(key.equals(filterKey))return filterCache;
        String q=normalized(query);var result=new ArrayList<Integer>();
        for(int i=0;i<ENTRIES.size();i++){
            var s=ENTRIES.get(i);if(s.id().equals("herobrine")&&!ClientFieldNotes.discovered("herobrine"))continue;
            if(!biomeFilter.isEmpty()&&!EcologyCatalog.matches(s.id(),Identifier.of(biomeFilter))||role>0&&!s.role().equals(ROLES[role])||discovery==1&&!ClientFieldNotes.discovered(s.id())||discovery==2&&!ClientFieldNotes.defeated(s.id()))continue;
            boolean match=q.isBlank()||normalized(name(s)).contains(q)||s.id().contains(q)||normalized(text("role."+s.role()).getString()).contains(q)
                ||s.id().startsWith("dragon_")&&(q.contains("drag")||q.contains("mount"))
                ||championElement(s.id())!=null&&(q.contains("camp")||q.contains("champ")||q.contains("elem"));
            if(!match)match=EcologyCatalog.BIOMES.values().stream().anyMatch(b->b.species().contains(s.id())&&normalized(biomeName(b.id())).contains(q));
            if(match)result.add(i);
        }filterKey=key;filterCache=List.copyOf(result);return filterCache;
    }
    @Override protected void renderPage(DrawContext c,int mx,int my,float delta){
        UiKit.field(c,18,56,186,18,search.isFocused());search.render(c,mx,my,delta);
        UiKit.button(c,208,56,30,18,Text.literal("✕"),UiKit.inside(mx,my,208,56,30,18),hasActiveFilters());
        var list=filtered();page=Math.clamp(page,0,Math.max(0,(list.size()-1)/8));
        if(!list.isEmpty()&&!list.contains(selected)){selected=list.getFirst();preview=null;}
        UiKit.button(c,18,79,106,18,text("role."+ROLES[role]),UiKit.inside(mx,my,18,79,106,18),true);
        UiKit.button(c,130,79,108,18,text("discovery."+discovery),UiKit.inside(mx,my,130,79,108,18),true);
        for(int row=0;row<8;row++){
            int offset=page*8+row;if(offset>=list.size())break;int index=list.get(offset);var s=ENTRIES.get(index);int y=103+row*22;
            UiKit.card(c,18,y,220,20,selected==index?UiKit.TEXT_GOLD:0xff34445c);
            String mark=ClientFieldNotes.defeated(s.id())?"◆ ":ClientFieldNotes.discovered(s.id())?"• ":"";
            UiKit.text(c,textRenderer,textRenderer.trimToWidth(mark+name(s),204),26,y+6,selected==index?UiKit.TEXT_GOLD:UiKit.TEXT);
        }
        if(list.isEmpty())UiKit.wrapped(c,textRenderer,text("empty"),28,117,196,UiKit.TEXT_MUTED);
        UiKit.button(c,18,282,40,18,Text.literal("←"),UiKit.inside(mx,my,18,282,40,18),page>0);
        UiKit.centered(c,textRenderer,(page+1)+" / "+Math.max(1,(list.size()+7)/8)+"  ·  "+list.size(),128,288,UiKit.TEXT_MUTED);
        UiKit.button(c,198,282,40,18,Text.literal("→"),UiKit.inside(mx,my,198,282,40,18),page<(list.size()-1)/8);
        UiKit.button(c,18,304,220,18,Text.literal(textRenderer.trimToWidth(biomeFilter.isEmpty()?text("biomes").getString():biomeName(biomeFilter),208)),UiKit.inside(mx,my,18,304,220,18),true);
        var s=ENTRIES.get(selected);UiKit.card(c,250,55,332,267,UiKit.TEXT_GOLD);UiKit.centered(c,textRenderer,name(s),416,64,UiKit.TEXT_GOLD);
        String status=ClientFieldNotes.defeated(s.id())?"won":ClientFieldNotes.discovered(s.id())?"seen":"unknown";
        UiKit.centered(c,textRenderer,text(status).getString()+"  ·  "+text("role."+s.role()).getString(),416,80,s.hostile()?0xffe59d9f:0xff8ed6b2);
        renderModel(c,s);boolean spinHover=UiKit.inside(mx,my,548,180,24,18);UiKit.button(c,548,180,24,18,Text.empty(),spinHover,true);UiKit.turnArrow(c,553,182,spinHover?0xFFFFF4D2:UiKit.TEXT);
        UiKit.button(c,264,201,144,18,text("creature"),!materials,true);UiKit.button(c,418,201,150,18,text("materials"),materials,true);
        if(materials)renderMaterials(c,mx,my,s);else renderEcology(c,s);renderedIndex=selected;
        if(biomePicker)renderBiomes(c,mx,my);
    }
    private void renderModel(DrawContext c,CreatureCatalog.Spec s){
        if(client==null||client.world==null)return;
        if(preview==null)preview=createPreview(s.id());
        if(preview==null)return;
        if(previewTick!=client.world.getTime()){preview.limbAnimator.updateLimbs(QA_STRIDE?.9F:.12F,.25F);previewTick=client.world.getTime();}
        preview.age=(int)(client.world.getTime()%100000);preview.bodyYaw=preview.prevBodyYaw=180;preview.setYaw(180);preview.headYaw=preview.prevHeadYaw=180;preview.setPitch(0);
        String geometry=s.id().equals("root_stalker")?"root_scuttler":s.id().equals("crystal_deer")?"aurora_reindeer":s.id();
        float pitch=s.flying()&&!Set.of("songbird","glowfinch").contains(s.id())?.25F:.12F;
        boolean fitted=Set.of("astral_sentinel","cinder_archon","tide_warden","root_herald","void_echo","abyssal_leviathan","root_stalker","crystal_deer","root_warden").contains(s.id())||com.aetheria.client.model.UnderworldRigs.contains(s.id());
        var frame=Set.of("songbird","glowfinch").contains(s.id())?new com.aetheria.client.model.BestiaryFraming.Frame(90,0,s.height()/2)
            :s.id().startsWith("dragon_")?new com.aetheria.client.model.BestiaryFraming.Frame(21,0,1.7F)
            :s.id().startsWith("beast_")?new com.aetheria.client.model.BestiaryFraming.Frame(s.id().equals("beast_naja")?24:17,0,s.id().equals("beast_naja")?2F:3F)
            :com.aetheria.client.model.BestiaryFraming.get(geometry,s.scale(),s.height(),fitted,angle,pitch);
        float previewY=fitted?140F:146F;
        InventoryScreen.drawEntity(c,416F,previewY,Math.round(frame.pixels()*.82F),new org.joml.Vector3f(frame.offsetX(),frame.offsetY(),0),new org.joml.Quaternionf().rotateZ((float)Math.PI).rotateX(pitch).rotateY(angle),null,preview);
    }
    /** O elemento da página de um campeão, ou null para qualquer outra criatura. */
    private static String championElement(String id){for(var e:com.aetheria.util.WorldEventRules.CHAMPION_SPECIES.entrySet())if(e.getValue().equals(id))return e.getKey();return null;}
    private void renderEcology(DrawContext c,CreatureCatalog.Spec s){
        var p=EcologyCatalog.profile(s.id());
        if(p!=null&&championElement(s.id())!=null){
            // Um campeão não pertence a nenhum habitat: de onde vem, como se leem seus dois golpes, e sua vida.
            UiKit.text(c,textRenderer,textRenderer.trimToWidth(text("champion_origin").getString(),300),266,230,UiKit.TEXT_MUTED);
            UiKit.wrapped(c,textRenderer,text("champion."+s.id()),266,244,296,UiKit.TEXT);
            UiKit.text(c,textRenderer,text("health",(int)s.health()).getString(),266,296,UiKit.TEXT_MUTED);
        }else if(p!=null){
            UiKit.text(c,textRenderer,textRenderer.trimToWidth(text("activity."+p.activity()).getString()+"  ·  "+text("ecology."+p.ecology()).getString(),300),266,230,UiKit.TEXT_MUTED);
            // Its own page (where it lives, what it does, how to face it) in up to four lines; the generic tip otherwise.
            String lore="bestiary.aetheria.lore."+s.id();
            if(net.minecraft.util.Language.getInstance().hasTranslation(lore)){
                UiKit.wrapped(c,textRenderer,Text.translatable(lore),266,246,296,UiKit.TEXT);
                String vitals=text("health",(int)s.health()).getString()+(p.food().isEmpty()?"":"  ·  "+text("food",Registries.ITEM.get(Identifier.of(p.food())).getName()).getString());
                UiKit.text(c,textRenderer,textRenderer.trimToWidth(vitals,300),266,296,UiKit.TEXT_MUTED);
            }else{
                UiKit.wrapped(c,textRenderer,text(s.role().equals("passive")?"peaceful_tip":p.mundane()?"physical_tip":"ability."+s.ability()),266,246,296,UiKit.TEXT);
                UiKit.text(c,textRenderer,text("health",(int)s.health()).getString(),266,278,UiKit.TEXT_MUTED);
                if(!p.food().isEmpty())UiKit.text(c,textRenderer,textRenderer.trimToWidth(text("food",Registries.ITEM.get(Identifier.of(p.food())).getName()).getString(),300),266,294,UiKit.TEXT_MUTED);
            }
        }else UiKit.wrapped(c,textRenderer,text("legacy."+s.id()),266,230,296,UiKit.TEXT);
        UiKit.text(c,textRenderer,textRenderer.trimToWidth(text("source",s.source()).getString(),300),266,309,UiKit.TEXT_MUTED);
    }
    private void renderMaterials(DrawContext c,int mx,int my,CreatureCatalog.Spec s){
        var m=EcologyContent.BY_SPECIES.get(s.id());
        String element=m==null?championElement(s.id()):null;
        if(element!=null){
            var essence=new ItemStack(Registries.ITEM.get(Identifier.of("aetheria","essence_"+element)));
            c.drawItem(essence,268,229);UiKit.text(c,textRenderer,textRenderer.trimToWidth(essence.getName().getString(),264),290,234,UiKit.TEXT_GOLD);
            UiKit.wrapped(c,textRenderer,text("champion_loot"),266,252,296,UiKit.TEXT);
            if(UiKit.inside(mx,my,268,229,16,16))c.drawItemTooltip(textRenderer,essence,mx,my);
            return;
        }
        if(m==null){UiKit.wrapped(c,textRenderer,text("boss_loot"),266,236,296,UiKit.TEXT);return;}
        var stack=new ItemStack(EcologyContent.ITEMS.get(m.id()));var result=new ItemStack(Registries.ITEM.get(Identifier.of("aetheria",m.result())),m.result_count());
        c.drawItem(stack,268,229);UiKit.text(c,textRenderer,textRenderer.trimToWidth(stack.getName().getString(),264),290,234,UiKit.TEXT_GOLD);
        UiKit.wrapped(c,textRenderer,text(s.hostile()?"drop_hostile":"drop_peaceful"),266,252,296,UiKit.TEXT);
        c.drawItem(result,268,284);UiKit.text(c,textRenderer,textRenderer.trimToWidth(text("crafts",m.result_count(),result.getName()).getString(),264),290,289,UiKit.TEXT);
        UiKit.text(c,textRenderer,text("recipe_hint").getString(),266,309,UiKit.TEXT_MUTED);
        if(UiKit.inside(mx,my,268,229,16,16))c.drawItemTooltip(textRenderer,stack,mx,my);
        if(UiKit.inside(mx,my,268,284,16,16))c.drawItemTooltip(textRenderer,result,mx,my);
    }
    private void renderBiomes(DrawContext c,int mx,int my){
        UiKit.panel(c,48,62,504,250);UiKit.text(c,textRenderer,text("choose_biome").getString(),64,76,UiKit.TEXT_GOLD);
        UiKit.button(c,394,70,138,18,text("biomes"),UiKit.inside(mx,my,394,70,138,18),true);
        for(int n=0;n<27;n++){int i=biomePage*27+n;if(i>=BIOMES.size())break;int x=62+n%3*160,y=100+n/3*21;UiKit.button(c,x,y,156,18,Text.literal(textRenderer.trimToWidth(biomeName(BIOMES.get(i)),146)),UiKit.inside(mx,my,x,y,156,18),true);}
        UiKit.button(c,64,292,40,16,Text.literal("←"),false,biomePage>0);UiKit.button(c,496,292,40,16,Text.literal("→"),false,(biomePage+1)*27<BIOMES.size());UiKit.centered(c,textRenderer,(biomePage+1)+" / "+((BIOMES.size()+26)/27),300,296,UiKit.TEXT_MUTED);
    }
    @Override protected boolean clickPage(double x,double y,int button){
        if(button!=0)return false;
        if(biomePicker){
            if(UiKit.inside(x,y,394,70,138,18)){biomeFilter="";biomePicker=false;page=0;return true;}
            for(int n=0;n<27;n++){int i=biomePage*27+n;if(i<BIOMES.size()&&UiKit.inside(x,y,62+n%3*160,100+n/3*21,156,18)){biomeFilter=BIOMES.get(i);page=0;biomePicker=false;return true;}}
            if(UiKit.inside(x,y,64,292,40,16)&&biomePage>0)biomePage--;if(UiKit.inside(x,y,496,292,40,16)&&(biomePage+1)*27<BIOMES.size())biomePage++;
            if(!UiKit.inside(x,y,48,62,504,250))biomePicker=false;return true;
        }
        if(UiKit.inside(x,y,208,56,30,18)&&hasActiveFilters()){clearFilters();return true;}
        if(UiKit.inside(x,y,18,56,186,18)){setFocused(search);search.setFocused(true);search.mouseClicked(Math.max(25,Math.min(200,x)),65,button);return true;}search.setFocused(false);
        if(UiKit.inside(x,y,18,79,106,18)){role=(role+1)%ROLES.length;page=0;return true;}
        if(UiKit.inside(x,y,130,79,108,18)){discovery=(discovery+1)%3;page=0;return true;}
        var list=filtered();for(int row=0;row<8;row++)if(page*8+row<list.size()&&UiKit.inside(x,y,18,103+row*22,220,20)){selected=list.get(page*8+row);preview=null;return true;}
        if(UiKit.inside(x,y,18,282,40,18)&&page>0){page--;return true;}
        if(UiKit.inside(x,y,198,282,40,18)&&page<(list.size()-1)/8){page++;return true;}
        if(UiKit.inside(x,y,18,304,220,18)){biomePicker=true;return true;}
        if(UiKit.inside(x,y,264,201,144,18)){materials=false;return true;}
        if(UiKit.inside(x,y,418,201,150,18)){materials=true;return true;}
        if(UiKit.inside(x,y,548,180,24,18)){angle=.95F+(Math.round((angle-.95F)/((float)Math.PI/4))+1)%8*((float)Math.PI/4);return true;}return false;
    }
    @Override public boolean keyPressed(int key,int scan,int mods){
        if(key==256&&biomePicker){biomePicker=false;return true;}
        if(search.isFocused()&&key!=256)return search.keyPressed(key,scan,mods);return super.keyPressed(key,scan,mods);
    }
    @Override public boolean mouseDragged(double x,double y,int button,double dx,double dy){
        return search.isFocused()&&search.mouseDragged(uiX(x),uiY(y),button,dx/uiScale(),dy/uiScale())||super.mouseDragged(x,y,button,dx,dy);
    }
}
