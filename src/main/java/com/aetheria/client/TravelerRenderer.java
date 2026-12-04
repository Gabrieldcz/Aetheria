package com.aetheria.client;

import com.aetheria.entity.TravelerEntity;
import net.minecraft.client.render.entity.BipedEntityRenderer;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.model.EntityModelLayers;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.util.Identifier;

/** Os viajantes usam uma de seis roupas originais (tools/generate_villager_textures.py as pinta). */
public final class TravelerRenderer extends BipedEntityRenderer<TravelerEntity,PlayerEntityModel<TravelerEntity>> {
    public TravelerRenderer(EntityRendererFactory.Context ctx){super(ctx,new PlayerEntityModel<>(ctx.getPart(EntityModelLayers.PLAYER),false),.5F);}
    private static final java.util.Map<String,Identifier> TEX=new java.util.HashMap<>();
    @Override public Identifier getTexture(TravelerEntity t){return TEX.computeIfAbsent(t.kindId(),k->com.aetheria.client.TextureCache.entity("traveler/"+k));}
}
