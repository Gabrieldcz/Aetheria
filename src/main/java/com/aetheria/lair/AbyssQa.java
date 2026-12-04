package com.aetheria.lair;

import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.block.Blocks;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.structure.PoolStructurePiece;
import net.minecraft.structure.StructurePiece;
import net.minecraft.structure.StructureStart;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import static net.minecraft.server.command.CommandManager.argument;
import static net.minecraft.server.command.CommandManager.literal;

/**
 * QA do Santuário Abissal (tools/generate_abyss.py): `/aetheria abyss report` lista as peças do santuário
 * mais próximo e conta a água do mar que entrou onde não devia; `/aetheria abyss tp <outside|hatch|gate|heart|room N>`
 * põe a câmera dentro dele.
 */
public final class AbyssQa {
    private static final Identifier ABYSS=Identifier.of("aetheria","santuario_abissal");
    /** Peças que têm água própria de propósito (paredes de aquário, o reservatório, a câmara de vidro, o santuário afogado). */
    private static final Set<String> WATERED=Set.of("entrance","heart","aquarium_gallery","reservoir","corner");
    private static final Set<String> PASSAGES=Set.of("corridor","corner","collapse","sealed","sealed_barrel","entrance","descent","heart");

    static void init(){
        CommandRegistrationCallback.EVENT.register((d,r,e)->d.register(literal("aetheria").requires(s->s.hasPermissionLevel(2)).then(literal("abyss")
            .then(literal("report").executes(c->report(c.getSource().getWorld(),c.getSource().getPlayerOrThrow())))
            .then(literal("tp").then(argument("where",com.mojang.brigadier.arguments.StringArgumentType.word()).executes(c->tp(c.getSource().getWorld(),c.getSource().getPlayerOrThrow(),com.mojang.brigadier.arguments.StringArgumentType.getString(c,"where"),0))
                .then(argument("n",com.mojang.brigadier.arguments.IntegerArgumentType.integer(0)).executes(c->tp(c.getSource().getWorld(),c.getSource().getPlayerOrThrow(),
                    com.mojang.brigadier.arguments.StringArgumentType.getString(c,"where"),com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c,"n")))))))));
    }

    private static StructureStart nearest(ServerWorld w,ServerPlayerEntity p){
        var structure=w.getRegistryManager().get(RegistryKeys.STRUCTURE).get(ABYSS);if(structure==null)return null;
        StructureStart best=null;double bestD=Double.MAX_VALUE;
        for(int dx=-8;dx<=8;dx++)for(int dz=-8;dz<=8;dz++){var cp=new ChunkPos(p.getChunkPos().x+dx,p.getChunkPos().z+dz);
            if(!w.isChunkLoaded(cp.x,cp.z))continue;
            var st=w.getChunk(cp.x,cp.z).getStructureStart(structure);
            if(st==null||!st.hasChildren())continue;
            double dd=st.getBoundingBox().getCenter().getSquaredDistance(p.getPos());if(dd<bestD){bestD=dd;best=st;}}
        return best;
    }
    static String template(StructurePiece piece){
        if(!(piece instanceof PoolStructurePiece pool))return "?";
        String s=pool.getPoolElement().toString();int i=s.indexOf("aetheria:abyss/");if(i<0)return s;
        String loc=s.substring(i+"aetheria:abyss/".length());int end=0;while(end<loc.length()&&(Character.isLetterOrDigit(loc.charAt(end))||loc.charAt(end)=='_'||loc.charAt(end)=='/'))end++;
        return loc.substring(0,end);
    }
    private static String kind(StructurePiece piece){String t=template(piece);return t.substring(t.lastIndexOf('/')+1);}
    private static List<StructurePiece> rooms(StructureStart st){var out=new ArrayList<StructurePiece>();for(var pc:st.getChildren())if(!PASSAGES.contains(kind(pc)))out.add(pc);return out;}

    /** Nível lido de volta pelo cliente de QA: peças, +1000 com a descida e o Coração, +10000 se o mar entrou em algum lugar. */
    private static int report(ServerWorld w,ServerPlayerEntity p){
        var st=nearest(w,p);
        if(st==null){p.addExperienceLevels(-p.experienceLevel);com.aetheria.Aetheria.LOGGER.info("[Abyss] none near {}",p.getBlockPos());return 0;}
        var names=new ArrayList<String>();for(var pc:st.getChildren())names.add(template(pc));
        boolean heart=names.contains("heart"),descent=names.contains("descent");int leaks=0;
        var entrance=st.getChildren().get(0).getBoundingBox();
        for(var pc:st.getChildren()){var b=pc.getBoundingBox();int flowing=0,standing=0;boolean own=WATERED.contains(kind(pc));
            for(var at:BlockPos.iterate(b.getMinX(),b.getMinY(),b.getMinZ(),b.getMaxX(),b.getMaxY(),b.getMaxZ())){
                if(!w.isChunkLoaded(at))continue;var fluid=w.getFluidState(at);if(fluid.isEmpty())continue;
                // O santuário afogado fica em mar aberto: a água acima do fundo do mar é o oceano, não um vazamento.
                if(pc==st.getChildren().get(0)&&at.getY()>=entrance.getMinY()+26)continue;
                if(!fluid.isStill())flowing++;else if(!own)standing++;}
            if(flowing>0||standing>0){leaks+=flowing+standing;com.aetheria.Aetheria.LOGGER.info("[Abyss] piece {} box={} flowing={} standing={}",template(pc),b,flowing,standing);}}
        p.addExperienceLevels(names.size()+(heart&&descent?1000:0)+(leaks>0?10000:0)-p.experienceLevel);
        com.aetheria.Aetheria.LOGGER.info("[Abyss] box={} pieces={} rooms={} heart={} descent={} leaks={} list={}",st.getBoundingBox(),names.size(),rooms(st).size(),heart,descent,leaks,names);
        return names.size();
    }

    private static BlockPos centroid(ServerWorld w,BlockBox b,int minY,int maxY,net.minecraft.block.Block block){
        long x=0,y=0,z=0,n=0;
        for(var at:BlockPos.iterate(b.getMinX(),Math.max(minY,b.getMinY()),b.getMinZ(),b.getMaxX(),Math.min(maxY,b.getMaxY()),b.getMaxZ()))
            if(w.getBlockState(at).isOf(block)){x+=at.getX();y+=at.getY();z+=at.getZ();n++;}
        return n==0?null:new BlockPos((int)(x/n),(int)(y/n),(int)(z/n));
    }
    private static int tp(ServerWorld w,ServerPlayerEntity p,String where,int n){
        var st=nearest(w,p);if(st==null)return 0;
        StructurePiece start=st.getChildren().get(0);var sb=start.getBoundingBox();int floor=sb.getMinY()+26;
        switch(where){
            case "outside"->p.teleport(w,(sb.getMinX()+sb.getMaxX()+1)/2.0,floor+12,(sb.getMinZ()+sb.getMaxZ()+1)/2.0-16,Set.of(),0,35);
            case "hatch"->{var c=centroid(w,sb,floor,floor,Blocks.DARK_OAK_TRAPDOOR);if(c==null)return 0;
                p.teleport(w,c.getX()+.5,c.getY()+3,c.getZ()-2.5,Set.of(),0,50);}
            case "gate"->p.teleport(w,(sb.getMinX()+sb.getMaxX()+1)/2.0,sb.getMinY()+1,sb.getMaxZ()-9.5,Set.of(),180,10);
            case "heart"->{var hall=st.getChildren().stream().filter(pc->kind(pc).equals("heart")).findFirst().orElse(null);if(hall==null)return 0;look(w,p,hall.getBoundingBox());}
            default->{var rooms=rooms(st);if(rooms.isEmpty())return 0;var pc=rooms.get(n%rooms.size());look(w,p,pc.getBoundingBox());
                com.aetheria.Aetheria.LOGGER.info("[Abyss] room {} = {} box={}",n,template(pc),pc.getBoundingBox());}
        }
        return 1;
    }
    /** Fica logo para dentro de uma das pontas de uma peça, acima do piso (a passarela do reservatório fica quatro blocos acima), e olha ao longo dela. */
    private static void look(ServerWorld w,ServerPlayerEntity p,BlockBox b){
        double cx=(b.getMinX()+b.getMaxX()+1)/2.0,cz=(b.getMinZ()+b.getMaxZ()+1)/2.0;int y=b.getMinY()+1;
        while(y<b.getMaxY()-1&&!(w.getBlockState(BlockPos.ofFloored(cx,y,cz)).isAir()&&w.getBlockState(BlockPos.ofFloored(cx,y+1,cz)).isAir()))y++;
        if(b.getBlockCountX()>=b.getBlockCountZ())p.teleport(w,b.getMinX()+1.6,y+.2,cz,Set.of(),-90,14);
        else p.teleport(w,cx,y+.2,b.getMinZ()+1.6,Set.of(),0,14);
    }
    private AbyssQa(){}
}
