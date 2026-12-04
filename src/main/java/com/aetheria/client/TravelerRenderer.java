package com.aetheria.client;

import com.aetheria.entity.TravelerEntity;
import net.minecraft.client.render.entity.BipedEntityRenderer;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.model.EntityModelLayers;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.util.Identifier;

/** Travelers wear one of six original outfits (tools/generate_villager_textures.py paints them). */
public final class TravelerRenderer extends BipedEntityRenderer<TravelerEntity,PlayerEntityModel<TravelerEntity>> {
    public TravelerRenderer(EntityRendererFactory.Context ctx){super(ctx,new PlayerEntityModel<>(ctx.getPart(EntityModelLayers.PLAYER),false),.5F);}
    private static final java.util.Map<String,Identifier> TEX=new java.util.HashMap<>();
    @Override public Identifier getTexture(TravelerEntity t){return TEX.computeIfAbsent(t.kindId(),k->com.aetheria.client.TextureCache.entity("traveler/"+k));}
}
