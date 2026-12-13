package io.github.lvlahti.customitems;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class EnchantLevelsTest {
    private static JsonObject design() {
        return JsonParser.parseString("{'unsafe':true,'enchants':{'minecraft:smite':5,'minecraft:protection':30}}").getAsJsonObject();
    }
    @Test void bootsBonusOnlyForSensitiveTargets() {
        var levels=new EnchantLevels();
        levels.collect("minecraft:smite",5,false,design());
        assertEquals(12.5,levels.damage(true,false,false,1));
        assertEquals(6.25,levels.damage(true,false,false,.5f));
        assertEquals(0,levels.damage(false,true,true,1));
    }
    @Test void neverDoubleCountsHandOrExtraPieces() {
        var levels=new EnchantLevels();
        levels.collect("minecraft:smite",3,true,null);
        levels.collect("minecraft:smite",5,false,design());
        levels.collect("minecraft:smite",5,false,design());
        assertEquals(5,levels.damage(true,false,false,1));
        levels.collect("minecraft:smite",5,true,null);
        assertEquals(0,levels.damage(true,false,false,1));
    }
    @Test void requiresSignedOptInAndActualEnchantment() {
        var levels=new EnchantLevels();
        var spec=design();
        levels.collect("minecraft:smite",0,false,spec);
        levels.collect("minecraft:smite",5,false,null);
        spec.addProperty("unsafe",false);
        levels.collect("minecraft:smite",5,false,spec);
        assertTrue(levels.borrowed.isEmpty());
        levels.collect("minecraft:smite",250,false,design());
        assertEquals(5,levels.extra("smite"));
        levels.collect("minecraft:protection",30,false,design());
        assertEquals(20,levels.protection("FALL",false));
    }
    @Test void commandDefaultAndValidation() {
        var r=new JsonObject();
        assertTrue(ItemCommands.restricted(r));
        r.addProperty("requirePermission","false");
        assertTrue(ItemCommands.restricted(r));
        r.addProperty("requirePermission",false);
        assertFalse(ItemCommands.restricted(r));
        assertEquals("fireball",ItemCommands.normalize("/fireball"));
        assertEquals("say example",ItemCommands.normalize("say example"));
        assertThrows(IllegalArgumentException.class,()->ItemCommands.normalize("/fireball\nop test"));
        assertThrows(IllegalArgumentException.class,()->new ItemCommands.Grant("essentials:fireball","essentials.*"));
        assertThrows(IllegalArgumentException.class,()->new ItemCommands.Grant("fireball","essentials.fireball"));
    }
}
