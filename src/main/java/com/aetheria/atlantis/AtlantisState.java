package com.aetheria.atlantis;

import net.minecraft.nbt.*;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.PersistentState;
import java.util.*;

/** Onde fica Atlântida neste mundo (escolhida uma vez, pela seed), se ela está de pé, e quem já foi recebido. */
public final class AtlantisState extends PersistentState {
 private static final Type<AtlantisState> TYPE=new Type<>(AtlantisState::new,AtlantisState::read,null);
 /** Incrementado quando o layout muda o bastante para que as cidades já de pé devam ser erguidas de novo. */
 public static final int VERSION=1;
 public BlockPos center;public int depth;public boolean built,building;public int version;
 public final Set<UUID> blessed=new HashSet<>(),royalGift=new HashSet<>();
 /** Jogador -> a tarefa da oráculo: 1 pedida, 2 concluída. */
 public final Map<UUID,Integer> oracle=new HashMap<>();
 public static AtlantisState get(ServerWorld overworld){return overworld.getPersistentStateManager().getOrCreate(TYPE,"aetheria_atlantis");}
 @Override public NbtCompound writeNbt(NbtCompound n,RegistryWrapper.WrapperLookup lookup){
  if(center!=null)n.putLong("center",center.asLong());n.putInt("depth",depth);n.putBoolean("built",built);n.putBoolean("building",building);n.putInt("version",version);
  n.put("blessed",uuids(blessed));n.put("royalGift",uuids(royalGift));
  var o=new NbtCompound();oracle.forEach((k,v)->o.putInt(k.toString(),v));n.put("oracle",o);return n;
 }
 private static AtlantisState read(NbtCompound n,RegistryWrapper.WrapperLookup lookup){
  var s=new AtlantisState();if(n.contains("center"))s.center=BlockPos.fromLong(n.getLong("center"));
  s.depth=n.getInt("depth");s.built=n.getBoolean("built");s.building=n.getBoolean("building");s.version=n.getInt("version");
  read(n.getList("blessed",NbtElement.INT_ARRAY_TYPE),s.blessed);read(n.getList("royalGift",NbtElement.INT_ARRAY_TYPE),s.royalGift);
  var o=n.getCompound("oracle");for(var k:o.getKeys())try{s.oracle.put(UUID.fromString(k),o.getInt(k));}catch(IllegalArgumentException ignored){}
  return s;
 }
 private static NbtList uuids(Set<UUID> set){var l=new NbtList();for(var u:set)l.add(NbtHelper.fromUuid(u));return l;}
 private static void read(NbtList l,Set<UUID> into){for(var e:l)into.add(NbtHelper.toUuid(e));}
}
