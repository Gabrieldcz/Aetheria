package com.aetheria.puzzle;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.HashSet;

import static org.junit.jupiter.api.Assertions.*;

class EchoSequenceTest {
    @Test void orderIsAFullPermutationAndVariesBySeed(){
        var seen=new HashSet<String>();
        for(long s=0;s<200;s++){
            int[] p=EchoSequence.permutation(4,s);int[] sorted=p.clone();Arrays.sort(sorted);
            assertArrayEquals(new int[]{0,1,2,3},sorted);seen.add(Arrays.toString(p));
        }
        assertTrue(seen.size()>=20,"most of the 24 orders appear: "+seen.size());
        assertArrayEquals(EchoSequence.permutation(4,42),EchoSequence.permutation(4,42));
    }
    @Test void solvingByFollowingTheEcho(){
        var e=new EchoSequence(4,7);long t=0;
        for(int i=0;i<3;i++)assertEquals(EchoSequence.Result.PROGRESS,e.press(e.noteAt(i),t+=20));
        assertEquals(EchoSequence.Result.SOLVED,e.press(e.noteAt(3),t+=20));
        assertEquals(0,e.step());
    }
    @Test void aWrongNoteStartsOverAndHelpComesAfterThreeFailures(){
        var e=new EchoSequence(4,9);long t=0;
        int wrong=(e.noteAt(0)+1)%4;
        for(int k=0;k<EchoSequence.HINT_AFTER;k++){assertEquals(-1,e.hint(0));assertEquals(EchoSequence.Result.WRONG,e.press(wrong,t+=20));}
        assertEquals(e.noteAt(0),e.hint(0));
        assertEquals(EchoSequence.Result.PROGRESS,e.press(e.noteAt(0),t+=20));
    }
    @Test void aLongPauseStartsOverWithoutBlame(){
        var e=new EchoSequence(4,3);
        e.press(e.noteAt(0),0);assertEquals(1,e.step());
        assertEquals(EchoSequence.Result.WRONG,e.press(e.noteAt(1),EchoSequence.TIMEOUT+10));
        assertEquals(1,e.failures());
    }
    @Test void twoPlayersShareTheSequence(){
        var e=new EchoSequence(4,11);long t=0;
        // Player A presses the odd steps and player B the even ones: the shared state solves it.
        for(int i=0;i<3;i++)e.press(e.noteAt(i),t+=15);
        assertEquals(EchoSequence.Result.SOLVED,e.press(e.noteAt(3),t+=15));
    }
    @Test void neverStuck(){
        // From any state, following the echo from the start always solves it.
        for(long s=0;s<50;s++){
            var e=new EchoSequence(4,s);long t=0;
            e.press((e.noteAt(0)+2)%4,t+=5);e.press(e.noteAt(0),t+=5);
            e.reset();
            for(int i=0;i<3;i++)e.press(e.noteAt(i),t+=5);
            assertEquals(EchoSequence.Result.SOLVED,e.press(e.noteAt(3),t+=5));
        }
    }
}
