package com.aetheria.client;

import com.aetheria.client.config.ClientPreferences;
import com.aetheria.entity.EarthBoulderEntity;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.block.BlockRenderType;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.block.BlockRenderManager;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.texture.SpriteAtlasTexture;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;

/**
 * Desenha a rocha do Geomante como o próprio bloco de onde foi arrancada (a entidade sincroniza o block state): o modelo do
 * próprio bloco, girando em dois eixos enquanto voa e virando devagar enquanto paira ao lado da mão, iluminado conforme onde está.
 */
@Environment(EnvType.CLIENT)
public final class EarthBoulderRenderer extends EntityRenderer<EarthBoulderEntity> {
    private final BlockRenderManager blocks;
    public EarthBoulderRenderer(EntityRendererFactory.Context context){super(context);blocks=context.getBlockRenderManager();shadowRadius=.45F;}
    @Override public void render(EarthBoulderEntity rock,float yaw,float tickDelta,MatrixStack matrices,VertexConsumerProvider vertexConsumers,int light){
        var state=rock.blockState();
        if(state.getRenderType()!=BlockRenderType.MODEL)return;
        float age=rock.age+tickDelta,size=rock.size()*.8F;boolean calm=ClientPreferences.get().reducedMotion;
        matrices.push();
        if(rock.isHeld()&&rock.lifted()>0&&rock.getOwner()!=null){
            // Drawn where the lift and the hand are this very frame, not where the server last put it: a held rock keeps
            // to the hand of a player who is turning, and comes up out of its hole without stepping.
            var want=rock.heldPos(rock.getOwner(),tickDelta);var have=rock.getLerpedPos(tickDelta);
            matrices.translate(want.x-have.x,want.y-have.y,want.z-have.z);
            // Seen through its holder's own eyes it is drawn a little smaller and lower, clear of what is being aimed at.
            var mc=net.minecraft.client.MinecraftClient.getInstance();
            if(rock.getOwner()==mc.getCameraEntity()&&mc.options.getPerspective().isFirstPerson()){matrices.translate(0,-.1,0);size*=.84F;}
        }
        matrices.translate(0,rock.getHeight()*.5,0);
        if(rock.isHeld()){
            // Subindo até a mão, ela balança e gira devagar, como se pesasse alguma coisa.
            if(!calm)matrices.translate(0,MathHelper.sin(age*.25F)*.05F,0);
            matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(calm?0:age*9));
            matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(18));
        }else{
            float spin=calm?0:age*(rock.shard()?31:23)+rock.getId()*47;
            matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(spin*.6F));
            matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(spin));
        }
        matrices.scale(size,size,size);
        matrices.translate(-.5,-.5,-.5);
        blocks.renderBlockAsEntity(state,matrices,vertexConsumers,light,OverlayTexture.DEFAULT_UV);
        matrices.pop();
        super.render(rock,yaw,tickDelta,matrices,vertexConsumers,light);
    }
    @Override public Identifier getTexture(EarthBoulderEntity rock){return SpriteAtlasTexture.BLOCK_ATLAS_TEXTURE;}
}
