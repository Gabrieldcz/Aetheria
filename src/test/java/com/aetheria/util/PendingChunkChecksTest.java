package com.aetheria.util;

import org.junit.jupiter.api.Test;
import java.util.ArrayList;
import static org.junit.jupiter.api.Assertions.*;

class PendingChunkChecksTest {
    @Test void chunkLoadInsideCallbackIsDeferredAndNotLost() {
        var queue=new PendingChunkChecks();var seen=new ArrayList<Long>();queue.enqueue(1,0);
        assertDoesNotThrow(()->queue.process(1,32,chunk->{seen.add(chunk);queue.enqueue(2,1);return true;}));
        assertEquals(java.util.List.of(1L),seen);assertEquals(1,queue.size());
        queue.process(2,32,chunk->{seen.add(chunk);return true;});
        assertEquals(java.util.List.of(1L,2L),seen);assertTrue(queue.isEmpty());
    }
    @Test void processingWaitsUntilAfterTheChunkLoadTick() {
        var queue=new PendingChunkChecks();queue.enqueue(1,10);
        queue.process(10,32,chunk->{fail("Generation has not finished this tick");return true;});
        assertEquals(1,queue.size());queue.process(11,32,chunk->true);assertTrue(queue.isEmpty());
    }
    @Test void incompleteChecksStillExpireAfterThreeAttempts() {
        var queue=new PendingChunkChecks();queue.enqueue(1,0);
        queue.process(1,32,chunk->false);queue.process(2,32,chunk->false);assertEquals(1,queue.size());
        queue.process(3,32,chunk->false);assertTrue(queue.isEmpty());
    }
    @Test void repeatedLoadEventsDoNotResetTheRetryLimit() {
        var queue=new PendingChunkChecks();queue.enqueue(1,0);
        for(int tick=1;tick<=3;tick++){final int now=tick;queue.process(tick,32,chunk->{queue.enqueue(chunk,now);return false;});}
        assertTrue(queue.isEmpty());
    }
    @Test void largeChunkBurstsHaveABoundedFairBatch() {
        var queue=new PendingChunkChecks();for(long i=0;i<100;i++)queue.enqueue(i,0);
        var seen=new ArrayList<Long>();queue.process(1,32,chunk->{seen.add(chunk);return true;});
        assertEquals(32,seen.size());assertEquals(0L,seen.getFirst());assertEquals(31L,seen.getLast());assertEquals(68,queue.size());
        queue.process(2,32,chunk->{seen.add(chunk);return true;});assertEquals(32L,seen.get(32));
    }
    @Test void callbackCanEnqueueWhileOriginalCheckNeedsRetry() {
        var queue=new PendingChunkChecks();queue.enqueue(1,0);
        queue.process(1,32,chunk->{queue.enqueue(2,1);return false;});assertEquals(2,queue.size());
        queue.process(2,32,chunk->true);assertTrue(queue.isEmpty());
    }
}
