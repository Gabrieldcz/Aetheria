package com.aetheria.client.model;

import com.aetheria.entity.*;
import com.aetheria.wildlife.*;
import com.google.gson.*;
import net.fabricmc.api.*;
import net.fabricmc.fabric.api.client.rendering.v1.*;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.model.*;
import net.minecraft.client.render.entity.*;
import net.minecraft.client.render.entity.model.*;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import java.io.*;
import java.util.*;

/** Modelos importados hierárquicos, substituíveis por resource pack; nenhum renderer externo é necessário. */
@Environment(EnvType.CLIENT)
public final class FantasyRenderers {
    public static void init(){
        for(var spec:CreatureCatalog.SPECS){
            var layer=layer(spec.id());EntityModelLayerRegistry.registerModelLayer(layer,()->load(spec.id()));
            EntityRendererRegistry.register(CreatureCatalog.TYPES.get(spec.id()),context->new Renderer<AetherCreatureEntity>(context,spec.id(),spec.scale(),spec.width()*.4F));
        }
        EntityModelLayerRegistry.registerModelLayer(layer("root_warden"),()->load("root_warden"));
        for(String id:List.of("astral_sentinel","cinder_archon","tide_warden","root_herald","void_echo"))EntityModelLayerRegistry.registerModelLayer(layer(id),()->load(id));
        // Rig clássico de jogador já pronto, também usado pela referência hbmod de domínio público.
        EntityModelLayerRegistry.registerModelLayer(layer("herobrine"),()->TexturedModelData.of(BipedEntityModel.getModelData(Dilation.NONE,0),64,64));
        EntityRendererRegistry.register(com.aetheria.expansion.RealmBosses.HEROBRINE,c->new Renderer<com.aetheria.expansion.RealmBossEntity>(c,"herobrine",1.2F,.5F));
        EntityRendererRegistry.register(com.aetheria.expansion.RealmBosses.ASTRAL,c->new Renderer<com.aetheria.expansion.RealmBossEntity>(c,"astral_sentinel",fit("astral_sentinel",2.8F),.7F));
        EntityRendererRegistry.register(com.aetheria.expansion.RealmBosses.TIDE,c->new Renderer<com.aetheria.expansion.RealmBossEntity>(c,"tide_warden",fit("tide_warden",2.9F),.75F));
        EntityRendererRegistry.register(com.aetheria.expansion.RealmBosses.ROOT,c->new Renderer<com.aetheria.expansion.RealmBossEntity>(c,"root_herald",fit("root_herald",3F),.8F));
        EntityRendererRegistry.register(com.aetheria.expansion.RealmBosses.VOID,c->new Renderer<com.aetheria.expansion.RealmBossEntity>(c,"void_echo",fit("void_echo",3.3F),.85F));
        EntityRendererRegistry.register(com.aetheria.expansion.RealmBosses.CINDER,c->new Renderer<com.aetheria.expansion.RealmBossEntity>(c,"cinder_archon",fit("cinder_archon",2.7F),.7F));
        // O arco do Submundo e os andarilhos: rigs de caixas originais (tools/generate_underworld_models.py).
        for(String id:UnderworldAnimations.RIGS)EntityModelLayerRegistry.registerModelLayer(layer(id),()->load(id));
        EntityRendererRegistry.register(com.aetheria.underworld.UnderworldContent.HADES,c->new Renderer<com.aetheria.underworld.HadesEntity>(c,"hades",fit("hades",3.6F),.9F));
        EntityRendererRegistry.register(com.aetheria.underworld.UnderworldContent.CERBERUS,c->new Renderer<com.aetheria.underworld.MiniBosses.Cerberus>(c,"cerberus",fit("cerberus",2.4F),1.1F));
        EntityRendererRegistry.register(com.aetheria.underworld.UnderworldContent.CHARON,c->new Renderer<com.aetheria.underworld.MiniBosses.Charon>(c,"charon",fit("charon",2.7F),.6F));
        EntityRendererRegistry.register(com.aetheria.underworld.UnderworldContent.BROOD_MOTHER,c->new Renderer<com.aetheria.underworld.MiniBosses.BroodMother>(c,"brood_mother",fit("brood_mother",1.7F),1.4F));
        EntityRendererRegistry.register(com.aetheria.underworld.UnderworldContent.WENDIGO,c->new Renderer<com.aetheria.underworld.MiniBosses.Wendigo>(c,"wendigo",fit("wendigo",3.2F),.7F));
        EntityRendererRegistry.register(com.aetheria.underworld.UnderworldContent.SWAMP_HAG,c->new Renderer<com.aetheria.underworld.MiniBosses.SwampHag>(c,"swamp_hag",fit("swamp_hag",2.3F),.6F));
        EntityRendererRegistry.register(com.aetheria.underworld.UnderworldContent.ZEUS,c->new Renderer<com.aetheria.underworld.ZeusEntity>(c,"zeus",fit("zeus",3.4F),.9F));
        EntityRendererRegistry.register(com.aetheria.underworld.UnderworldContent.CRONOS,c->new Renderer<com.aetheria.underworld.CronosEntity>(c,"cronos",fit("cronos",4.2F),1.1F));
        EntityRendererRegistry.register(com.aetheria.underworld.UnderworldContent.MEDUSA,c->new Renderer<com.aetheria.underworld.MedusaEntity>(c,"medusa",fit("medusa",2.6F),.8F));
        EntityRendererRegistry.register(com.aetheria.underworld.UnderworldContent.SCORPION_KING,c->new Renderer<com.aetheria.underworld.MiniBosses.ScorpionKing>(c,"scorpion_king",fit("scorpion_king",2.1F),1.4F));
        EntityRendererRegistry.register(com.aetheria.underworld.UnderworldContent.HEADLESS_KNIGHT,c->new Renderer<com.aetheria.underworld.MiniBosses.HeadlessKnight>(c,"headless_knight",fit("headless_knight",2.3F),.6F));
        EntityModelLayerRegistry.registerModelLayer(layer("abyssal_leviathan"),()->load("abyssal_leviathan"));
        EntityRendererRegistry.register(com.aetheria.ocean.OceanContent.LEVIATHAN,c->new Renderer<com.aetheria.ocean.LeviathanEntity>(c,"abyssal_leviathan",fit("abyssal_leviathan",2.3F),1F));
        EntityRendererRegistry.register(ModEntities.ROOT_WARDEN,context->new Renderer<RootWardenEntity>(context,"root_warden",fit("root_warden",4.6F),1.2F));
        EntityRendererRegistry.register(com.aetheria.character.ClassCompanions.ECHO,c->new Renderer<com.aetheria.character.ClassCompanions.Companion>(c,"crypt_ghoul",fit("crypt_ghoul",1.1F),.35F));
        EntityRendererRegistry.register(com.aetheria.character.ClassCompanions.GROVE,c->new Renderer<com.aetheria.character.ClassCompanions.Companion>(c,"walking_sapling",fit("walking_sapling",1.1F),.35F));
        for(var id:com.aetheria.quests.StoryNpcs.IDS){
            // Skins de jogador pintadas (tools/generate_story_npc_skins.py), não as antigas figuras de blocos.
            EntityRendererRegistry.register(com.aetheria.quests.StoryNpcs.TYPES.get(id),StoryNpcRenderer::new);
        }
        // Substitui também as duas silhuetas vanilla originais.
        EntityRendererRegistry.register(ModEntities.ROOT_STALKER,context->new Renderer<RootStalkerEntity>(context,"root_scuttler",fit("root_scuttler",1.1F),.4F));
        EntityRendererRegistry.register(ModEntities.CRYSTAL_DEER,context->new Renderer<CrystalDeerEntity>(context,"aurora_reindeer",fit("aurora_reindeer",1.4F),.5F));
    }
    private static float fit(String id,float height){
        try(Reader reader=MinecraftClient.getInstance().getResourceManager().getResourceOrThrow(Identifier.of("aetheria","geometry/"+id+".json")).getReader()){
            return height*JsonParser.parseReader(reader).getAsJsonObject().get("unitHeightScale").getAsFloat();
        }catch(IOException e){throw new IllegalStateException(e);}
    }
    private static EntityModelLayer layer(String id){return new EntityModelLayer(Identifier.of("aetheria","fantasy_"+id),"main");}
    private static TexturedModelData load(String id){
        Identifier resource=Identifier.of("aetheria","geometry/"+id+".json");
        try(Reader reader=MinecraftClient.getInstance().getResourceManager().getResourceOrThrow(resource).getReader()){
            JsonObject json=JsonParser.parseReader(reader).getAsJsonObject();ModelData data=new ModelData();
            EcologyAnimations.load(id,json);
            BestiaryFraming.invalidate();
            append(data.getRoot(),json.getAsJsonArray("nodes"));
            return TexturedModelData.of(data,json.get("width").getAsInt(),json.get("height").getAsInt());
        }catch(Exception e){throw new IllegalStateException("Cannot load licensed creature geometry "+resource,e);}
    }
    private static float f(JsonArray a,int index){return a.get(index).getAsFloat();}
    private static void append(ModelPartData parent,JsonArray nodes){
        int index=0;
        for(JsonElement element:nodes){
            var node=element.getAsJsonObject();ModelPartBuilder builder=ModelPartBuilder.create();
            for(JsonElement boxElement:node.getAsJsonArray("boxes")){
                var box=boxElement.getAsJsonObject();var from=box.getAsJsonArray("from");var size=box.getAsJsonArray("size");var uv=box.getAsJsonArray("uv");
                float inflate=box.has("inflate")?box.get("inflate").getAsFloat():0;
                builder.uv((int)f(uv,0),(int)f(uv,1)).mirrored(box.has("mirror")&&box.get("mirror").getAsBoolean());
                if(box.has("uvSize")){
                    // A sculpted box keeps the face layout of the size its texture was painted for; the Dilation moves its
                    // corners to the sculpted size without moving the texels (tools/f4_uv_sizes.py).
                    var paint=box.getAsJsonArray("uvSize");float ex=(f(size,0)-f(paint,0))/2,ey=(f(size,1)-f(paint,1))/2,ez=(f(size,2)-f(paint,2))/2;
                    builder.cuboid(f(from,0)+ex,f(from,1)+ey,f(from,2)+ez,f(paint,0),f(paint,1),f(paint,2),new Dilation(ex+inflate,ey+inflate,ez+inflate));
                }
                else builder.cuboid(f(from,0),f(from,1),f(from,2),f(size,0),f(size,1),f(size,2),inflate!=0?new Dilation(inflate):Dilation.NONE);
            }
            var p=node.getAsJsonArray("pivot");var r=node.getAsJsonArray("rotation");
            var part=parent.addChild(node.get("name").getAsString()+"#"+index++,builder,ModelTransform.of(f(p,0),f(p,1),f(p,2),f(r,0),f(r,1),f(r,2)));
            append(part,node.getAsJsonArray("children"));
        }
    }
    static final class Renderer<T extends MobEntity> extends MobEntityRenderer<T,ImportedModel<T>>{
        private final Identifier texture;private final float scale;private final boolean champion;
        Renderer(EntityRendererFactory.Context context,String id,float scale,float shadow){
            super(context,new ImportedModel<>(context.getPart(layer(id)),id),shadow);texture=Identifier.of("aetheria","textures/entity/fantasy/"+id+".png");this.scale=scale;
            champion=ChampionAnimations.RIGS.contains(id);
            if(id.equals("mimic_octopus")){overlay("mimic_octopus_overlay",0xffb8a994);overlay("mimic_octopus_eyes",0xffffffff);}
            if(id.equals("herobrine")){overlay("herobrine_eyes",0xffffffff);radiantBody();}
            if(id.equals("void_echo")||id.equals("tide_warden")||id.equals("root_herald")||id.equals("astral_sentinel")||id.equals("cinder_archon")||id.equals("root_warden")||id.equals("abyssal_leviathan")||UnderworldAnimations.RIGS.contains(id))overlay(id+"_glow",0xffffffff);
            if(id.equals("guster"))overlay("guster_eye",0xffffffff);
            // Olhos, núcleos, veios de magma e bioluminescência recortados da própria textura da criatura (tools/generate_creature_glow.py).
            if(com.aetheria.util.CreatureGlow.IDS.contains(id))overlay(id+"_glow",0xffffffff);
            // Os campeões elementais: veios de magma, fogo vivo, luz do mar e luz de tempestade próprios (tools/generate_champion_models.py).
            if(champion)overlay(id+"_glow",0xffffffff);
        }
        private void overlay(String id,int color){
            var layerTexture=Identifier.of("aetheria","textures/entity/fantasy/"+id+".png");boolean emissive=id.equals("herobrine_eyes")||id.endsWith("_glow");
            // As camadas da fauna respiram um pouco; os brilhos modelados dos chefes ficam como estavam.
            boolean breathing=id.endsWith("_glow")&&com.aetheria.util.CreatureGlow.IDS.contains(id.substring(0,id.length()-5));
            // A luz de um campeão cresce durante o aviso dos seus golpes assinatura.
            String body=id.endsWith("_glow")?id.substring(0,id.length()-5):id;boolean swelling=id.endsWith("_glow")&&ChampionAnimations.RIGS.contains(body);
            addFeature(new net.minecraft.client.render.entity.feature.FeatureRenderer<T,ImportedModel<T>>(this){
                @Override public void render(MatrixStack matrices,net.minecraft.client.render.VertexConsumerProvider vertices,int light,T entity,float limb,float amount,float delta,float age,float yaw,float pitch){
                    if(entity.isInvisible())return;
                    if(emissive)light=15728880;
                    int tint=breathing?net.minecraft.util.math.ColorHelper.Argb.withAlpha(com.aetheria.util.CreatureGlow.alpha(age,entity.getId(),com.aetheria.client.config.ClientPreferences.get().reducedMotion),color)
                        :swelling&&entity instanceof AetherCreatureEntity c?net.minecraft.util.math.ColorHelper.Argb.withAlpha(ChampionAnimations.glow(body,c,age,delta),color):color;
                    getContextModel().render(matrices,vertices.getBuffer(net.minecraft.client.render.RenderLayer.getEntityTranslucent(layerTexture)),light,LivingEntityRenderer.getOverlay(entity,0),tint);
                }
            });
        }
        /** Herobrine arde em branco por dentro enquanto a luz jorra dele (veja HerobrineRadiance). */
        private void radiantBody(){
            addFeature(new net.minecraft.client.render.entity.feature.FeatureRenderer<T,ImportedModel<T>>(this){
                @Override public void render(MatrixStack matrices,net.minecraft.client.render.VertexConsumerProvider vertices,int light,T entity,float limb,float amount,float delta,float age,float yaw,float pitch){
                    if(entity.isInvisible()||!(entity instanceof com.aetheria.expansion.RealmBossEntity boss))return;
                    float glow=HerobrineRadiance.bodyGlow(boss,delta);if(glow<.02F)return;
                    getContextModel().render(matrices,vertices.getBuffer(net.minecraft.client.render.RenderLayer.getEntityTranslucentEmissive(texture)),15728880,net.minecraft.client.render.OverlayTexture.DEFAULT_UV,net.minecraft.util.math.ColorHelper.Argb.fromFloats(glow,1F,.97F,.9F));
                }
            });
        }
        @Override public void render(T entity,float yaw,float delta,MatrixStack matrices,net.minecraft.client.render.VertexConsumerProvider vertices,int light){
            super.render(entity,yaw,delta,matrices,vertices,light);
            // Os raios saem do peito: 19 px acima dos pés, mais o quanto a pose levantar a cintura.
            if(entity instanceof com.aetheria.expansion.RealmBossEntity boss&&boss.finalBoss()&&!entity.isInvisible()&&entity.deathTime==0)
                HerobrineRadiance.render(boss,delta,matrices,vertices,(19+12-getModel().getPart().pivotY)*scale/16F);
        }
        @Override protected void renderLabelIfPresent(T entity,net.minecraft.text.Text text,MatrixStack matrices,net.minecraft.client.render.VertexConsumerProvider vertices,int light,float delta){
            if(entity instanceof com.aetheria.entity.StoryNpcEntity npc){
                // O marcador de quest é reavaliado duas vezes por segundo, não a cada frame.
                long now=entity.getWorld().getTime()/10;var cached=LABELS.get(npc.getId());
                if(cached!=null&&cached.time()==now)text=cached.label();
                else {text=label(npc);LABELS.put(npc.getId(),new Label(now,text));}
            }
            super.renderLabelIfPresent(entity,text,matrices,vertices,light,delta);
        }
        static net.minecraft.text.Text cachedLabel(com.aetheria.entity.StoryNpcEntity npc){
            long now=npc.getWorld().getTime()/10;var cached=LABELS.get(npc.getId());
            if(cached!=null&&cached.time()==now)return cached.label();
            var text=label(npc);LABELS.put(npc.getId(),new Label(now,text));return text;
        }
        private record Label(long time,net.minecraft.text.Text label){}
        private static final Map<Integer,Label> LABELS=new LinkedHashMap<>(16,.75F,true){@Override protected boolean removeEldestEntry(Map.Entry<Integer,Label> e){return size()>64;}};
        static net.minecraft.text.Text label(com.aetheria.entity.StoryNpcEntity npc){
            {
                var sync=com.aetheria.client.ClientQuests.get();var data=new com.aetheria.quests.PlayerQuestData(sync.active(),sync.claimed(),sync.progress());
                String indicator="";
                for(var q:com.aetheria.quests.Quests.dataDefinitions())if(com.aetheria.quests.StoryNpcs.giver(q).equals(npc.identity())||data.isActive(q.id())&&com.aetheria.quests.StoryNpcs.recipient(q).equals(npc.identity())){
                    var state=com.aetheria.quests.QuestRules.state(q,data);
                    boolean turnIn=state==com.aetheria.quests.QuestRules.State.COMPLETED&&com.aetheria.quests.StoryNpcs.recipient(q).equals(npc.identity());
                    if(state==com.aetheria.quests.QuestRules.State.ACTIVE)for(int i=0;i<q.objectives().size();i++){
                        var o=q.objectives().get(i);
                        if(com.aetheria.quests.QuestRules.stepOpen(q,data,i)&&data.progress(q.id(),i)<o.count()&&((o.type()==com.aetheria.quests.QuestObjectiveType.TALK_NPC&&o.target().equals(npc.identity()))||(o.type()==com.aetheria.quests.QuestObjectiveType.DELIVER_ITEM&&o.npc().equals(npc.identity())&&MinecraftClient.getInstance().player!=null&&MinecraftClient.getInstance().player.getInventory().count(net.minecraft.registry.Registries.ITEM.get(Identifier.of(o.target())))>=o.count())))turnIn=true;
                    }
                    if(turnIn){indicator=" ?";break;}
                    // "!" when they have something to tell: a quest of theirs under way that they have not explained yet, or one waiting to be asked about.
                    if(state==com.aetheria.quests.QuestRules.State.AVAILABLE||state==com.aetheria.quests.QuestRules.State.ACTIVE&&!data.briefed(q.id())&&com.aetheria.quests.StoryNpcs.giver(q).equals(npc.identity()))indicator=" !";
                }
                return net.minecraft.text.Text.literal(npc.getName().getString()+indicator);
            }
        }
        @Override public Identifier getTexture(T entity){return texture;}
        @Override protected net.minecraft.client.render.RenderLayer getRenderLayer(T entity,boolean visible,boolean translucent,boolean outline){
            if(visible&&entity instanceof AetherCreatureEntity c&&c.ecology().translucent())return net.minecraft.client.render.RenderLayer.getEntityTranslucent(texture);
            return super.getRenderLayer(entity,visible,translucent,outline);
        }
        @Override protected void scale(T entity,MatrixStack matrices,float tickDelta){
            float s=scale*(entity.isBaby()?.5F:1);
            // Os chefes dos reinos se dissolvem em vez de tombar: sobem e encolhem ao longo dos 20 ticks de morte.
            if((champion||entity instanceof com.aetheria.expansion.RealmBossEntity||entity instanceof com.aetheria.underworld.UnderworldBoss)&&entity.deathTime>0){float d=Math.min(1,(entity.deathTime+tickDelta)/20F);matrices.translate(0,d*1.2F,0);s*=1-.6F*d*d;}
            // A blow or a body leap moves the whole drawn body: thrown forward, tipped, squashed and stretched.
            if(entity instanceof AetherCreatureEntity c&&c.action()!=0&&entity.deathTime==0)StrikeAnimations.root(c,tickDelta,matrices,champion,getModel().strike.armed);
            matrices.scale(s,s,s);
        }
        @Override protected float getLyingAngle(T entity){return champion||entity instanceof com.aetheria.expansion.RealmBossEntity||entity instanceof com.aetheria.underworld.UnderworldBoss?0:super.getLyingAngle(entity);}
    }
    private static final class ImportedModel<T extends MobEntity> extends SinglePartEntityModel<T>{
        private final ModelPart root;private final String id;private final Map<String,ModelPart> byName=new LinkedHashMap<>();private final List<Named> parts=new ArrayList<>();private final PoseTransitions transitions=new PoseTransitions();
        private static final java.util.regex.Pattern HEAD=java.util.regex.Pattern.compile("(?:head|headbase|headfront|head1|head_base)");
        private static final java.util.regex.Pattern ARM=java.util.regex.Pattern.compile("(?:arm[lr]|leftarm|rightarm|arm_left|arm_right|left_arm|right_arm|armr|arml)");
        /** Os papéis dos ossos são decididos uma vez por rig, nunca por frame. */
        private record Named(String name,String base,ModelPart part,boolean head,boolean wing,float wingSign,boolean leg,float phase,boolean tail,boolean jaw,boolean arm,boolean body){
            static Named of(String name,ModelPart part){
                String n=name.split("#")[0];
                return new Named(name,n,part,HEAD.matcher(n).matches(),com.aetheria.util.CreaturePoseRules.primaryWing(n),(n.contains("right")||n.contains("_r")||n.contains("wingr"))?-1:1,
                    com.aetheria.util.CreaturePoseRules.primaryLeg(n),com.aetheria.util.CreaturePoseRules.phase(n),n.contains("tail"),n.contains("jaw"),ARM.matcher(n).matches(),n.startsWith("body")||n.startsWith("trunk"));
            }
        }
        private final List<ModelPart> partList,allParts;
        private final boolean tideSerpent,champion;private final StrikeAnimations.Rig strike;
        ImportedModel(ModelPart root,String id){this.root=root;this.id=id;tideSerpent=id.equals("tide_serpent");champion=ChampionAnimations.RIGS.contains(id);collect(root);strike=StrikeAnimations.rig(byName);lifeParts=parts.stream().map(n->new LifeLayer.Part(n.base(),n.part())).toList();partList=parts.stream().map(Named::part).toList();allParts=root.traverse().toList();BossAnimations.invalidate();SeaAnimations.invalidate();}
        private void collect(ModelPart part){
            // Um ModelPart não expõe o próprio nome; percorrer em paralelo com os filhos da hierarquia pronta.
            // Veja o accessor, restrito ao cliente, para a animação por nome dos rigs importados.
            var children=((com.aetheria.mixin.ModelPartAccessor)(Object)part).aetheria$children();
            children.forEach((name,child)->{String key=name.toLowerCase(Locale.ROOT);parts.add(Named.of(key,child));byName.put(key.split("#")[0],child);collect(child);});
        }
        private List<LifeLayer.Part> lifeParts=List.of();
        @Override public ModelPart getPart(){return root;}
        @Override public void setAngles(T e,float limb,float amount,float age,float yaw,float pitch){
            pose(e,limb,amount,age,yaw,pitch);
            // The blow under way, on whatever pose the rig gave itself (the champions have blows of their own).
            if(!champion&&e instanceof AetherCreatureEntity c&&c.action()!=0)StrikeAnimations.pose(id,strike,byName,c,age-e.age);
            // Respiração, peso, inclinação nas curvas, olhadelas e recuos de dano por cima de toda pose (clipes modelados mantêm o próprio passo).
            boolean authored=e instanceof com.aetheria.expansion.RealmBossEntity||e instanceof com.aetheria.underworld.UnderworldBoss||e instanceof com.aetheria.ocean.LeviathanEntity||e instanceof AetherCreatureEntity c&&EcologyAnimations.hasRig(id)||WildAnimations.handles(e)||champion;
            LifeLayer.apply(root,lifeParts,e,limb,amount,age,authored);
            // O estado da pose é empacotado num número (o tipo no byte mais alto), então nada é montado por frame para comparar.
            long state=e instanceof com.aetheria.expansion.RealmBossEntity b?(b.finalBoss()?1L<<56|(long)b.attack()<<16|b.flight()<<8|b.taunt():2L<<56|(long)b.attack()<<8|(amount>.05F?1:0)):e instanceof com.aetheria.ocean.LeviathanEntity b?3L<<56|b.attack():e instanceof RootWardenEntity b?4L<<56|b.visualAttack():e instanceof AetherCreatureEntity b?5L<<56|(champion?(long)b.action()<<8:0)|(b.casting()?2:0)|(b.resting()?1:0):e instanceof com.aetheria.underworld.UnderworldBoss b?6L<<56|b.move():0;
            transitions.apply(e,partList,state,age);
        }
        private void pose(T e,float limb,float amount,float age,float yaw,float pitch){
            // A inclinação de um nadador vem como 0..360 (nariz 25 graus para cima é 335): trazida para -180..180, para que as poses que
            // a limitam inclinem a cabeça para o lado certo.
            pitch=MathHelper.wrapDegrees(pitch);
            for(var p:allParts){p.resetTransform();p.xScale=p.yScale=p.zScale=1;}
            if(champion&&e instanceof AetherCreatureEntity c){ChampionAnimations.pose(id,byName,c,limb,amount,age,yaw,pitch,age-e.age);return;}
            if(e instanceof AetherCreatureEntity c&&EcologyAnimations.pose(id,byName,c,limb,amount,age,yaw,pitch))return;
            if(e instanceof com.aetheria.ocean.LeviathanEntity sea){
                // F5: the jaws gape through the warning and shut as the charge sets off (tick 35); they open full on the
                // whirlpool's first pull and on the jet (tick 40) and stay open while it lasts. Each clip is 3 frames at
                // 3 a second; they used to run from the pick and be over 20 ticks before the blow.
                float secs=sea.animationSeconds(age-e.age);String clip;float time;
                if(sea.attack()==2){clip="Bite";time=Math.max(0,secs-(35/20F-2/3F));}
                else if(sea.attack()==3||sea.attack()==1&&secs<3.5F){clip="Roar";time=Math.max(0,secs-(40/20F-1/3F));}
                else {clip="Swim";time=age/20F;}
                for(var named:parts)SeaAnimations.apply(named.base(),named.part(),clip,time);
                return;
            }
            if(tideSerpent&&e instanceof AetherCreatureEntity c){
                // While it strikes, the long wave of its swimming holds still where it was: a head swinging a block from
                // side to side cannot be seen to bite. StrikeAnimations throws the bite on top of it.
                float swim=c.action()==1?age-c.actionAge(age-e.age):age;
                for(var named:parts)SeaAnimations.apply(named.base(),named.part(),c.casting()?"Roar":"Swim",c.casting()?(age%20)/20F:swim/20F,false);return;
            }
            if(e instanceof com.aetheria.underworld.UnderworldBoss boss){UnderworldAnimations.pose(id,byName,boss,limb,amount,age,yaw,pitch,age-e.age);return;}
            if(e instanceof com.aetheria.expansion.RealmBossEntity boss){
                if(boss.finalBoss()){HerobrineAnimations.pose(root,byName,boss,limb,amount,age,yaw,pitch,age-e.age);return;}
                if(boss.getType()==com.aetheria.expansion.RealmBosses.VOID){VoidEchoAnimations.pose(byName,boss,age,age-e.age);return;}
                if(boss.getType()==com.aetheria.expansion.RealmBosses.TIDE||boss.getType()==com.aetheria.expansion.RealmBosses.ROOT){GuardianAnimations.pose(byName,boss,limb,amount,age,yaw,pitch,age-e.age);return;}
                String clip;float time;boolean own=!boss.magusRig()&&SentinelAnimations.handles(boss.attack());
                if(boss.attack()>=1&&boss.attack()<=6&&!own){
                    // The contact keyframe of each clip falls on the tick the server deals the blow (util/RealmBossClips).
                    int ph=Math.min(3,com.aetheria.util.BossEncounterRules.phase(boss.getHealth(),boss.getMaxHealth()));
                    var frame=com.aetheria.util.RealmBossClips.frame(boss.attack(),boss.magusRig(),boss.animationSeconds(age-e.age)*20,ph);
                    clip=frame.clip();time=frame.seconds();
                }
                // The Sentinela floats and has no walk of her own: the Arconte's walk on her rig popped between poses.
                else if(boss.magusRig()){clip=amount>.05F?"animation.magus.walk_1":"animation.magus.idle";time=amount>.05F?limb*.09F:age/20F;}
                else {clip="animation.awakener.idle";time=age/20F;}
                for(var named:parts)BossAnimations.apply(named.base(),named.part(),clip,time,boss.attack()==0||own);
                if(own)SentinelAnimations.pose(byName,boss,age-e.age);
                return;
            }
            if(e instanceof RootWardenEntity w){
                for(var named:parts){String n=named.base();var p=named.part();
                    if(n.equals("leftleg")||n.equals("rightleg"))p.pitch+=MathHelper.cos(limb*.5F+(n.startsWith("left")?MathHelper.PI:0))*amount*.45F;
                    if(n.equals("body"))p.pivotY+=MathHelper.sin(age*.06F)*.1F;
                    if(n.equals("head")){p.yaw+=MathHelper.clamp(yaw,-30,30)*MathHelper.RADIANS_PER_DEGREE;p.pitch+=MathHelper.clamp(pitch,-15,15)*MathHelper.RADIANS_PER_DEGREE;}
                    RootGuardianAnimations.apply(n,p,w,age-e.age);
                }
                return;
            }
            if(WildAnimations.pose(e,byName,limb,amount,age,yaw,pitch))return;
            boolean fly=e instanceof AetherCreatureEntity c&&c.spec().flying()&&!c.resting();
            boolean swim=e instanceof AetherCreatureEntity c&&c.spec().aquatic();
            boolean cast=e instanceof AetherCreatureEntity c&&c.casting()||e instanceof RootWardenEntity w&&w.casting();
            int tailIndex=0;
            for(var named:parts){
                String n=named.base();ModelPart p=named.part();
                if(named.head()){
                    if(e instanceof AetherCreatureEntity c&&c.resting())p.pitch+=.22F;
                    p.yaw+=MathHelper.clamp(yaw,-35,35)*MathHelper.RADIANS_PER_DEGREE;
                    p.pitch+=MathHelper.clamp(pitch,-25,25)*MathHelper.RADIANS_PER_DEGREE;
                }
                if(named.wing()){
                    float sign=named.wingSign();
                    p.roll+=e instanceof AetherCreatureEntity c&&c.resting()&&c.spec().flying()?sign*.55F:MathHelper.sin(age*(fly?.65F:.12F))*sign*(fly?.5F:.05F);
                }
                if(named.leg()){
                    float phase=named.phase();
                    if(n.startsWith("legtop")){p.yaw+=MathHelper.sin(limb*.8F+phase)*amount*.25F;p.pitch+=MathHelper.cos(limb*.8F+phase)*amount*.18F;}
                    else p.pitch+=MathHelper.cos(limb*.65F+phase)*amount*.55F;
                }
                if(named.tail())p.yaw+=MathHelper.sin(age*(swim?.22F:.08F)-tailIndex++*.55F)*(swim?.08F:.035F);
                if(named.jaw())p.pitch+=cast?.35F:MathHelper.sin(age*.05F)*.02F;
                if(cast&&named.arm())p.pitch-=1.1F;
                if(named.body())p.pivotY+=MathHelper.sin(age*.065F)*.12F;
            }
        }
    }
    private FantasyRenderers(){}
}
