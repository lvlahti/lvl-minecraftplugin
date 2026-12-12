package io.github.lvlahti.customitems;

import com.google.gson.*;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.*;
import java.util.*;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.*;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffect;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import static io.github.lvlahti.customitems.Design.*;

public final class CustomItems extends JavaPlugin {
    private final NamespacedKey data = new NamespacedKey(this,"design");
    private final NamespacedKey signature = new NamespacedKey(this,"mac");
    private Mac mac;
    private final Map<String,JsonObject> cache = new LinkedHashMap<>(128,.75f,true);

    ItemCommands commands;
    private CrossEnchants cross;
    @Override public void onDisable() { if (cross!=null) cross.clear(); }

    @Override public void onEnable() {
        try {
            var file = getDataFolder().toPath().resolve("items.key");
            Files.createDirectories(file.getParent());
            if (Files.notExists(file)) {
                byte[] secret = new byte[32];
                new SecureRandom().nextBytes(secret);
                Files.write(file, secret, java.nio.file.StandardOpenOption.CREATE_NEW);
            }
            mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(Files.readAllBytes(file),"HmacSHA256"));
        } catch (IOException | GeneralSecurityException e) {
            throw new IllegalStateException("Cannot open the item signing key", e);
        }
        saveDefaultConfig();
        commands=new ItemCommands(this);
        var events = new ItemEvents(this);
        cross=new CrossEnchants(this,events);
        getServer().getPluginManager().registerEvents(cross,this);
        getServer().getScheduler().runTaskTimer(this,cross::tick,5,5);
        getServer().getPluginManager().registerEvents(events,this);
        getServer().getScheduler().runTaskTimer(this,events::tick,20,20);
    }

    private byte[] sign(ItemStack item,String raw) {
        return mac.doFinal((item.getType().name()+"\n"+raw).getBytes(StandardCharsets.UTF_8));
    }

    JsonObject read(ItemStack item) {
        if (item==null || item.getType().isAir()) return null;
        var pdc = item.getPersistentDataContainer();
        if (!pdc.has(data,PersistentDataType.STRING) || !pdc.has(signature,PersistentDataType.BYTE_ARRAY)) return null;
        String raw = pdc.get(data,PersistentDataType.STRING);
        if (raw==null || raw.length()>24576) return null;
        byte[] proof = pdc.get(signature,PersistentDataType.BYTE_ARRAY);
        if (proof==null || !MessageDigest.isEqual(proof, sign(item,raw))) return null;
        if (cache.size()>=256) cache.remove(cache.keySet().iterator().next());
        return cache.computeIfAbsent(raw,k -> JsonParser.parseString(k).getAsJsonObject());
    }

    void save(ItemStack item,JsonObject spec) {
        String raw = spec.toString();
        if (raw.length()>24576) throw new IllegalArgumentException("Item too large");
        var meta = item.getItemMeta();
        var pdc = meta.getPersistentDataContainer();
        pdc.set(data,PersistentDataType.STRING,raw);
        pdc.set(signature,PersistentDataType.BYTE_ARRAY,sign(item,raw));
        var lore = new ArrayList<Component>();
        for (var line : rows(spec,"lore")) lore.add(colored(line.getAsString()));
        if (spec.has("owner")) lore.add(colored("&bBound to: "+text(spec,"ownerName")));
        if (spec.has("usesLeft")) lore.add(colored("&eUses remaining: "+text(spec,"usesLeft")));
        long ms = Lifetime.remaining(spec,System.currentTimeMillis());
        if (ms!=Long.MAX_VALUE) lore.add(colored("&7Time left: "+Math.max(0,(ms+59999)/60000)+" min"));
        meta.lore(lore);
        item.setItemMeta(meta);
    }

    // Called on the primary server thread by Finder Bridge.
    public ItemStack create(Player recipient, ItemStack base, String json) {
        var input = JsonParser.parseString(json).getAsJsonObject();
        if (json.length()>22000) throw new IllegalArgumentException("Item too large");
        var spec = input.getAsJsonObject("studio").deepCopy();
        JsonObject old = read(base);
        for (String field : List.of("owner","ownerName","id","usesLeft","ends","remaining","cooldowns"))
            spec.remove(field);
        ItemStack item = base.clone();
        if (old!=null) item.editMeta(m -> {
            m.getPersistentDataContainer().remove(data);
            m.getPersistentDataContainer().remove(signature);
        });
        spec.remove("potionEffects");
        spec.add("enchants",input.has("enchantments") ? input.get("enchantments") : new JsonObject());
        if (input.has("customName")) spec.add("name",input.get("customName"));
        if (!spec.has("lore")) spec.add("lore",new JsonArray());
        customize(item,spec);
        if (spec.has("mobName") || spec.has("mobHealth")) {
            var meta=(SpawnEggMeta)item.getItemMeta();
            String mob=item.getType().name().replace("_SPAWN_EGG","");
            var type=org.bukkit.entity.EntityType.valueOf(mob);
            var entity=recipient.getWorld().createEntity(recipient.getLocation(),type.getEntityClass());
            if (spec.has("mobName")) entity.customName(colored(text(spec,"mobName")));
            if (spec.has("mobHealth") && entity instanceof org.bukkit.entity.LivingEntity living) {
                int health=number(spec,"mobHealth",1,1024);
                living.getAttribute(org.bukkit.attribute.Attribute.MAX_HEALTH).setBaseValue(health);
                living.setHealth(health);
            }
            meta.setSpawnedEntity(Objects.requireNonNull(entity.createSnapshot()));
            item.setItemMeta(meta);
        }
        if (spec.has("nutrition") && !item.hasData(io.papermc.paper.datacomponent.DataComponentTypes.CONSUMABLE)) {
            item.setData(io.papermc.paper.datacomponent.DataComponentTypes.CONSUMABLE,
                    io.papermc.paper.datacomponent.item.Consumable.consumable().consumeSeconds(1.6f).build());
        }
        if (!spec.has("rules")) spec.add("rules",new JsonArray());
        if (input.has("effects")) {
            if (item.getItemMeta() instanceof PotionMeta potion) {
                potion.clearCustomEffects();
                item.setItemMeta(potion);
            }
            for (var e : input.getAsJsonObject("effects").entrySet()) {
                var row=e.getValue().getAsJsonObject().deepCopy();
                row.addProperty("value",e.getKey());
                row.addProperty("action","effect");
                String trigger = text(input,"effectTrigger");
                if (trigger.isEmpty() && item.getItemMeta() instanceof PotionMeta potion) {
                    potion.addCustomEffect(effect(row),true);
                    item.setItemMeta(potion);
                } else {
                    row.addProperty("trigger",trigger.isEmpty()?"consume":trigger);
                    row.addProperty("target",trigger.equals("hit")?"target":"self");
                    spec.getAsJsonArray("rules").add(row);
                }
            }
        }
        for (var r : rows(spec,"rules")) {
            var row=r.getAsJsonObject();
            if (text(row,"action").equals("effect")) effect(row);
            if (text(row,"action").equals("command")) {
                if (!text(row,"target").equals("self")) throw new IllegalArgumentException("Command sender");
                commands.validate(row);
            }
            if (text(row,"trigger").equals("consume") && !item.hasData(io.papermc.paper.datacomponent.DataComponentTypes.CONSUMABLE))
                item.setData(io.papermc.paper.datacomponent.DataComponentTypes.CONSUMABLE,
                        io.papermc.paper.datacomponent.item.Consumable.consumable().consumeSeconds(1.6f).build());
            if (row.has("chance")) number(row,"chance",0,100);
            if (row.has("cooldown")) number(row,"cooldown",0,86400);
            if (row.has("limit")) number(row,"limit",1,1000000);
            if (text(row,"trigger").equals("low_health")) number(row,"threshold",1,2048);
            row.remove("used");
        }
        if (flag(spec,"bound")) {
            spec.addProperty("owner",recipient.getUniqueId().toString());
            spec.addProperty("ownerName",recipient.getName());
        }
        Lifetime.initialize(spec,System.currentTimeMillis());

        if (spec.has("uses")) spec.addProperty("usesLeft",number(spec,"uses",1,1000000));
        if (old!=null && input.has("editSlot")) {
            if (text(old,"lifetime").equals(text(spec,"lifetime")) && text(old,"minutes").equals(text(spec,"minutes"))
                    && text(old,"expiry").equals(text(spec,"expiry"))) {
                for (String key : List.of("remaining","ends")) if (old.has(key)) spec.add(key,old.get(key));
            }
            if (text(old,"uses").equals(text(spec,"uses")) && old.has("usesLeft")) spec.add("usesLeft",old.get("usesLeft"));
            var previous=rows(old,"rules").deepCopy();
            for (var rule:previous) rule.getAsJsonObject().remove("used");
            if (previous.equals(spec.get("rules"))) {
                if (old.has("cooldowns")) spec.add("cooldowns",old.get("cooldowns"));
                spec.add("rules",rows(old,"rules"));
            }
        }
        boolean unique = spec.has("usesLeft") || spec.has("remaining") || !rows(spec,"rules").isEmpty();
        if (unique) {
            if (item.getAmount()!=1) throw new IllegalArgumentException("Use one item");
            spec.addProperty("id",old!=null && old.has("id") ? text(old,"id") : UUID.randomUUID().toString());
            item.editMeta(m -> m.setMaxStackSize(1));
        }
        save(item,spec);
        return item;
    }

    public String inspect(ItemStack item) {
        var stored = read(item);
        JsonObject spec = stored==null ? new JsonObject() : stored.deepCopy();
        var meta=item.getItemMeta();
        var format=LegacyComponentSerializer.legacySection();
        if (meta.customName()!=null) spec.addProperty("name",format.serialize(meta.customName()));
        if (stored==null) {
            JsonArray lore=new JsonArray();
            if (meta.hasLore()) for (Component line:meta.lore()) lore.add(format.serialize(line));
            spec.add("lore",lore);
        }
        spec.addProperty("unbreakable",meta.isUnbreakable());
        if (meta instanceof Damageable d && d.hasDamage()) spec.addProperty("damage",d.getDamage());
        if (meta instanceof PotionMeta potion) {
            var effects=new JsonObject();
            for (var effect:potion.getCustomEffects()) {
                var info=new JsonObject();
                info.addProperty("level", effect.getAmplifier()+1);
                info.addProperty("seconds", Math.max(1,effect.getDuration()/20));
                effects.add(effect.getType().getKey().toString(),info);
            }
            spec.add("potionEffects",effects);
        }
        if (meta instanceof LeatherArmorMeta leather) spec.addProperty("color",String.format("#%06x",leather.getColor().asRGB()));
        if (meta instanceof ArmorMeta armor && armor.hasTrim()) {
            spec.addProperty("trim",armor.getTrim().getPattern().getKey().getKey());
            spec.addProperty("trimMaterial",armor.getTrim().getMaterial().getKey().getKey());
        }
        if (meta instanceof BookMeta book && book.hasTitle()) {
            spec.addProperty("title",book.getTitle());
            spec.addProperty("author",book.getAuthor());
            spec.addProperty("pages",String.join("---",book.getPages()));
        }
        if (meta.hasRarity()) spec.addProperty("rarity",meta.getRarity().name());
        if (meta.hasMaxStackSize()) spec.addProperty("stack",meta.getMaxStackSize());
        if (meta.hasEnchantmentGlintOverride()) spec.addProperty("glow",meta.getEnchantmentGlintOverride());
        var flags=new JsonArray();
        meta.getItemFlags().forEach(f->flags.add(f.name()));
        spec.add("hide",flags);
        var ench=new JsonObject();
        item.getEnchantments().forEach((e,v)->ench.addProperty(e.getKey().toString(),v));
        spec.add("enchants",ench);
        if (stored==null) spec.addProperty("unsafe",false);
        return spec.toString();
    }

    static PotionEffect effect(JsonObject r) {
        return new PotionEffect(Objects.requireNonNull(Registry.EFFECT.get(key(text(r,"value")))),
                number(r,"seconds",1,107374182)*20,number(r,"level",1,256)-1,false,
                !flag(r,"hideParticles"),!flag(r,"hideIcon"));
    }
}
