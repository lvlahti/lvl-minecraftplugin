package io.github.lvlahti.customitems;

import com.google.gson.*;
import java.util.*;
import org.bukkit.*;
import org.bukkit.attribute.*;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.*;
import org.bukkit.inventory.meta.trim.*;
import org.bukkit.block.*;
import org.bukkit.block.banner.Pattern;
import org.bukkit.potion.*;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;

final class Design {
    static String text(JsonObject obj, String key) {
        return obj.has(key) ? obj.get(key).getAsString().strip() : "";
    }

    static int number(JsonObject obj, String key, int min, int max) {
        int value = obj.get(key).getAsBigDecimal().intValueExact();
        if (value < min || value > max) throw new IllegalArgumentException(key);
        return value;
    }

    static boolean flag(JsonObject obj, String key) {
        return obj.has(key) && obj.get(key).getAsBoolean();
    }

    static Component colored(String value) {
        return LegacyComponentSerializer.legacySection().deserialize(value.replace('&', '§'));
    }

    static NamespacedKey key(String name) {
        return Objects.requireNonNull(NamespacedKey.fromString(name.toLowerCase(Locale.ROOT)));
    }

    static JsonArray rows(JsonObject obj, String field) {
        var rows = obj.has(field) ? obj.getAsJsonArray(field) : new JsonArray();
        if (rows.size() > 32) throw new IllegalArgumentException(field);
        return rows;
    }

    static Material material(String name) {
        var type = Material.matchMaterial(name);
        if (type == null || !type.isItem() || type.isAir()) throw new IllegalArgumentException(name);
        return type;
    }

    static void customize(ItemStack item, JsonObject spec) {
        var meta = item.getItemMeta();
        String name = text(spec,"name");
        if (spec.has("name")) meta.customName(name.isEmpty() ? null : colored(name));
        if (spec.has("lore")) {
            var lore = new ArrayList<Component>();
            for (var line : rows(spec,"lore")) lore.add(colored(line.getAsString()));
            meta.lore(lore);
        }
        if (spec.has("unbreakable")) meta.setUnbreakable(flag(spec,"unbreakable"));
        if (spec.has("glow")) meta.setEnchantmentGlintOverride(flag(spec,"glow") ? true : null);
        if (spec.has("rarity")) meta.setRarity(ItemRarity.valueOf(text(spec,"rarity")));
        if (spec.has("stack")) meta.setMaxStackSize(number(spec,"stack",1,99));
        if (spec.has("damage")) {
            if (!(meta instanceof Damageable d) || item.getType().getMaxDurability() == 0) throw new IllegalArgumentException();
            d.setDamage(number(spec,"damage",0,item.getType().getMaxDurability()-1));
        }
        if (spec.has("hide")) {
            meta.removeItemFlags(ItemFlag.values());
            for (var entry : rows(spec,"hide")) meta.addItemFlags(ItemFlag.valueOf(entry.getAsString()));
        }
        if (spec.has("attributes")) {
            if (meta.hasAttributeModifiers()) {
                for (var entry : List.copyOf(meta.getAttributeModifiers().entries())) {
                    if (entry.getValue().getKey().getNamespace().equals("lvl_customitems"))
                        meta.removeAttributeModifier(entry.getKey(),entry.getValue());
                }
            }
            int index = 0;
            for (var row : rows(spec,"attributes")) {
                var a = row.getAsJsonObject();
                var attribute = Objects.requireNonNull(Registry.ATTRIBUTE.get(key(text(a,"attribute"))));
                double amount = a.get("value").getAsDouble();
                if (!Double.isFinite(amount) || Math.abs(amount)>1000000) throw new IllegalArgumentException();
                boolean percent = flag(a,"percent");
                var modifier = new AttributeModifier(new NamespacedKey("lvl_customitems","studio_"+index++),
                        percent ? amount / 100 : amount, percent ? AttributeModifier.Operation.ADD_SCALAR :
                        AttributeModifier.Operation.ADD_NUMBER, Objects.requireNonNull(EquipmentSlotGroup.getByName(text(a,"slot"))));
                meta.addAttributeModifier(attribute, modifier);
            }
        }
        special(meta, spec);
        if (spec.has("enchants")) {
            meta.removeEnchantments();
            for (var entry : spec.getAsJsonObject("enchants").entrySet()) {
                Enchantment ench = Objects.requireNonNull(Registry.ENCHANTMENT.get(key(entry.getKey())));
                int level = number(spec.getAsJsonObject("enchants"),entry.getKey(),1,32767);
                boolean unsafe = flag(spec,"unsafe");
                if (!unsafe && (!ench.canEnchantItem(item) || meta.hasConflictingEnchant(ench) || level>ench.getMaxLevel()))
                    throw new IllegalArgumentException("enchantment");
                if (!meta.addEnchant(ench,level,unsafe)) throw new IllegalArgumentException("enchantment");
            }
        }
        if (!item.setItemMeta(meta)) throw new IllegalArgumentException("metadata");
    }

    static void special(ItemMeta meta, JsonObject s) {
        if (s.has("color")) {
            var color = Color.fromRGB(Integer.parseInt(text(s,"color").replace("#",""),16));
            if (meta instanceof LeatherArmorMeta leather) leather.setColor(color);
            else if (meta instanceof PotionMeta potion) potion.setColor(color);
            else if (meta instanceof FireworkMeta rocket) {
                rocket.clearEffects();
                rocket.addEffect(FireworkEffect.builder().with(FireworkEffect.Type.valueOf(text(s,"shape")))
                        .withColor(color).build());
            } else throw new IllegalArgumentException("color");
        }
        if (s.has("power")) ((FireworkMeta)meta).setPower(number(s,"power",0,127));
        if (s.has("title")) {
            BookMeta book = (BookMeta)meta;
            if (!book.setTitle(text(s,"title"))) throw new IllegalArgumentException("title");
            book.setAuthor(text(s,"author"));
            book.pages(Arrays.stream(text(s,"pages").split("---")).map(Design::colored).toList());
        }
        if (s.has("head")) {
            var player = Bukkit.getOfflinePlayerIfCached(text(s,"head"));
            if (player == null) throw new IllegalArgumentException("unknown profile");
            ((SkullMeta)meta).setOwningPlayer(player);
        }
        if (s.has("trim")) {
            ((ArmorMeta)meta).setTrim(new ArmorTrim(Registry.TRIM_MATERIAL.get(key(text(s,"trimMaterial"))),
                    Registry.TRIM_PATTERN.get(key(text(s,"trim")))));
        }
        if (s.has("compass")) {
            CompassMeta compass = (CompassMeta)meta;
            compass.setLodestoneTracked(false);
            compass.setLodestone(location(text(s,"compass")));
        }
        if (s.has("nutrition")) {
            var food = meta.getFood();
            food.setNutrition(number(s,"nutrition",0,100));
            food.setSaturation(number(s,"saturation",0,100));
            meta.setFood(food);
        }
        if (s.has("patterns")) {
            List<Pattern> patterns = new ArrayList<>();
            for (var part : text(s,"patterns").split(",")) {
                var pair = part.strip().split(" +");
                patterns.add(new Pattern(DyeColor.valueOf(pair[0].toUpperCase(Locale.ROOT)),
                        Registry.BANNER_PATTERN.get(key(pair[1]))));
            }
            if (meta instanceof BannerMeta banner) banner.setPatterns(patterns);
            else {
                var state = (BlockStateMeta)meta;
                var banner = (Banner)state.getBlockState();
                banner.setPatterns(patterns);
                state.setBlockState(banner);
            }
        }
        if (s.has("contents")) {
            var state = (BlockStateMeta)meta;
            var box = (ShulkerBox)state.getBlockState();
            box.getInventory().clear();
            for (var row : rows(s,"contents")) {
                var c = row.getAsJsonObject();
                Material type = material(text(c,"item"));
                if (type.name().endsWith("SHULKER_BOX")) throw new IllegalArgumentException();
                box.getInventory().setItem(number(c,"slot",1,27)-1,new ItemStack(type,number(c,"amount",1,type.getMaxStackSize())));
            }
            state.setBlockState(box);
        }
    }

    static Location location(String raw) {
        var parts = raw.strip().split(" +");
        World world = Objects.requireNonNull(Bukkit.getWorld(parts[0]));
        var point = new Location(world,Integer.parseInt(parts[1])+.5,Integer.parseInt(parts[2]),Integer.parseInt(parts[3])+.5);
        if (!world.getWorldBorder().isInside(point) || point.getY()<world.getMinHeight() || point.getY()>=world.getMaxHeight())
            throw new IllegalArgumentException("location");
        return point;
    }
}
