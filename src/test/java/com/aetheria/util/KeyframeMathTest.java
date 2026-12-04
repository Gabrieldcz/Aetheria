package com.aetheria.util;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class KeyframeMathTest {
    @Test void handlesBeforeFirstAndAfterLast(){assertEquals(0,KeyframeMath.fraction(-1,0,2));assertEquals(1,KeyframeMath.fraction(3,0,2));}
    @Test void preservesTiming(){assertEquals(.25F,KeyframeMath.fraction(2,1,5));assertEquals(0,KeyframeMath.fraction(2,2,2));}
}
