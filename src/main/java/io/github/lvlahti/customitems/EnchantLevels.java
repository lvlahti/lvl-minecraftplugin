package io.github.lvlahti.customitems;

import com.google.gson.JsonObject;
import java.util.HashMap;
import java.util.Map;

// Only grant the difference above the strongest native source, never multiply by item count.
final class EnchantLevels {
    final Map<String,Integer> nativeLevels=new HashMap<>(), borrowed=new HashMap<>();
    void collect(String key,int actual,boolean nativeSlot,JsonObject design) {
        if (actual<=0 || !key.startsWith("minecraft:")) return;
        String name=key.substring(10);
        if (nativeSlot) nativeLevels.merge(name,actual,Math::max);
        else if (design!=null && design.has("unsafe") && design.get("unsafe").getAsBoolean()
                && design.has("enchants") && design.getAsJsonObject("enchants").has(key)) {
            int signed=design.getAsJsonObject("enchants").get(key).getAsInt();
            borrowed.merge(name,Math.min(actual,signed),Math::max);
        }
    }
    int extra(String key) {
        return Math.max(0,borrowed.getOrDefault(key,0)-nativeLevels.getOrDefault(key,0));
    }
    double damage(boolean undead,boolean arthropod,boolean aquatic,float strength) {
        int sharp=extra("sharpness");
        double bonus=sharp==0?0:0.5*sharp+(nativeLevels.containsKey("sharpness")?0:0.5);
        if (undead) bonus+=2.5*extra("smite");
        if (arthropod) bonus+=2.5*extra("bane_of_arthropods");
        if (aquatic) bonus+=2.5*extra("impaling");
        return bonus*Math.clamp(strength,0f,1f);
    }
    int protection(String cause,boolean projectile) {
        int points=extra("protection")+(projectile?2*extra("projectile_protection"):0);
        return Math.min(20,points+switch(cause) {
            case "FIRE","FIRE_TICK","LAVA","HOT_FLOOR","CAMPFIRE" -> 2*extra("fire_protection");
            case "FALL","FLY_INTO_WALL" -> 3*extra("feather_falling");
            case "BLOCK_EXPLOSION","ENTITY_EXPLOSION" -> 2*extra("blast_protection");
            default -> 0;
        });
    }
}
