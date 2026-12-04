package com.aetheria.util;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.LongPredicate;

/** Bounded deferred work; callbacks may enqueue chunks without changing the current batch. */
public final class PendingChunkChecks {
    private record Check(long firstTick,int attempts) { }
    private final Map<Long,Check> pending=new LinkedHashMap<>();

    public void enqueue(long chunk,long tick) { pending.putIfAbsent(chunk,new Check(tick,0)); }
    public boolean isEmpty() { return pending.isEmpty(); }
    public int size() { return pending.size(); }

    public void process(long tick,int budget,LongPredicate completed) {
        if(budget<=0)return;
        var batch=pending.entrySet().stream().limit(budget).map(entry->Map.entry(entry.getKey(),entry.getValue())).toList();
        for(var entry:batch) {
            var check=entry.getValue();
            if(tick<=check.firstTick())continue;
            boolean done=completed.test(entry.getKey());
            int attempts=check.attempts()+1;
            if(done||attempts>=3)pending.remove(entry.getKey(),check);
            else pending.replace(entry.getKey(),check,new Check(check.firstTick(),attempts));
        }
    }
}
