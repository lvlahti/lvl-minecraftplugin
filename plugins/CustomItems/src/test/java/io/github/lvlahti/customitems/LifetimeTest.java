package io.github.lvlahti.customitems;

import com.google.gson.JsonObject;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class LifetimeTest {
    @Test void wallClockSurvivesStorage() {
        var s=new JsonObject();
        s.addProperty("lifetime","wall");
        s.addProperty("minutes",2);
        Lifetime.initialize(s,1000);
        assertEquals(120000,Lifetime.remaining(s,1000));
        assertEquals(0,Lifetime.remaining(s,121000));
        assertFalse(Lifetime.counts(s,true,true));
    }

    @Test void onlyCountsActiveSlots() {
        var s=new JsonObject();
        s.addProperty("lifetime","held");
        assertTrue(Lifetime.counts(s,true,false));
        assertFalse(Lifetime.counts(s,false,true));
        s.addProperty("lifetime","equipped");
        assertTrue(Lifetime.counts(s,false,true));
        assertFalse(Lifetime.counts(s,true,false));
        s.addProperty("lifetime","inventory");
        assertTrue(Lifetime.counts(s,false,false));
    }

    @Test void unlimitedAndExpiredDates() {
        var s=new JsonObject();
        Lifetime.initialize(s,2000);
        assertEquals(Long.MAX_VALUE,Lifetime.remaining(s,2000));
        s.addProperty("lifetime","date");
        s.addProperty("expiry",1000);
        assertThrows(IllegalArgumentException.class,()->Lifetime.initialize(s,2000));
        s.addProperty("expiry",3000);
        Lifetime.initialize(s,2000);
        assertEquals(1000,Lifetime.remaining(s,2000));
    }
}
