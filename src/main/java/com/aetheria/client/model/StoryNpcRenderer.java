package com.aetheria.client.model;

import com.aetheria.entity.StoryNpcEntity;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.BipedEntityRenderer;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.model.EntityModelLayers;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import java.util.Set;

/** Os nove NPCs da história no corpo de jogador com a própria skin pintada (braços finos para as mulheres), piscando de vez em quando. */
public final class StoryNpcRenderer extends BipedEntityRenderer<StoryNpcEntity,PlayerEntityModel<StoryNpcEntity>> {
    private static final Set<String> WOMEN=Set.of("iara","brasa","salvia","vespera","persefone");
    private final PlayerEntityModel<StoryNpcEntity> wide,slim;
    public StoryNpcRenderer(EntityRendererFactory.Context ctx){
        super(ctx,new PlayerEntityModel<>(ctx.getPart(EntityModelLayers.PLAYER),false),.5F);
        wide=model;slim=new PlayerEntityModel<>(ctx.getPart(EntityModelLayers.PLAYER_SLIM),true);
    }
    @Override public void render(StoryNpcEntity npc,float yaw,float delta,MatrixStack m,VertexConsumerProvider v,int light){
        model=WOMEN.contains(npc.identity())?slim:wide;
        super.render(npc,yaw,delta,m,v,light);
    }
    @Override public Identifier getTexture(StoryNpcEntity npc){
        boolean blink=Math.floorMod(npc.age+npc.getUuid().hashCode(),83)<3;
        return Identifier.of("aetheria","textures/entity/story/npc_"+npc.identity()+(blink?"_blink":"")+".png");
    }
    @Override protected void renderLabelIfPresent(StoryNpcEntity npc,Text text,MatrixStack m,VertexConsumerProvider v,int light,float delta){
        super.renderLabelIfPresent(npc,FantasyRenderers.Renderer.cachedLabel(npc),m,v,light,delta);
    }
}
