package io.github.lvlahti.customitems;

import com.google.gson.JsonObject;
import java.util.*;
import java.util.concurrent.ThreadLocalRandom;
import org.bukkit.*;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.block.*;
import org.bukkit.event.entity.*;
import org.bukkit.event.enchantment.EnchantItemEvent;
import org.bukkit.event.inventory.*;
import org.bukkit.event.player.*;
import org.bukkit.inventory.*;
import com.destroystokyo.paper.event.player.PlayerJumpEvent;
import static io.github.lvlahti.customitems.Design.*;

final class ItemEvents implements Listener {
    private final CustomItems plugin;
    private final Map<UUID,Shot> shots = new HashMap<>();
    private record Shot(UUID player, String id, JsonObject spec, long time) {}
    ItemEvents(CustomItems plugin) { this.plugin=plugin; }

    boolean allowed(Player p,JsonObject spec) {
        if (spec==null) return true;
        if (Lifetime.remaining(spec,System.currentTimeMillis())<=0) return false;
        if (spec.has("owner") && !text(spec,"owner").equals(p.getUniqueId().toString())) return false;
        if (spec.has("world") && !text(spec,"world").equals(p.getWorld().getName())) return false;
        if (spec.has("dimension") && !text(spec,"dimension").equals(p.getWorld().getEnvironment().name())) return false;
        if (spec.has("group")) {
            if (!Bukkit.getPluginManager().isPluginEnabled("LuckPerms")) return false;
            var user=net.luckperms.api.LuckPermsProvider.get().getUserManager().getUser(p.getUniqueId());
            if (user==null || user.getInheritedGroups(user.getQueryOptions()).stream()
                    .noneMatch(g->g.getName().equalsIgnoreCase(text(spec,"group")))) return false;
        }
        return true;
    }

    void tick() {
        long now=System.currentTimeMillis();
        shots.values().removeIf(shot->now-shot.time()>120000);
        for (var p:Bukkit.getOnlinePlayers()) {
            var inv=p.getInventory();
            for (int i=0;i<inv.getSize();i++) {
                var item=inv.getItem(i);
                var spec=plugin.read(item);
                if (spec==null) continue;
                boolean held=i==inv.getHeldItemSlot() || i==40;
                boolean equipped=i>=36 && i<40;
                long ms=Lifetime.remaining(spec,now);
                if (Lifetime.counts(spec,held,equipped)) {
                    ms-=1000;
                    spec=spec.deepCopy();
                    spec.addProperty("remaining",ms);
                    plugin.save(item,spec);
                } else if (spec.has("ends") && ms/60000!=(ms+1000)/60000) plugin.save(item,spec);
                if (ms<=0) { inv.setItem(i,null); continue; }
                if (held || equipped) {
                    fire(p,item,null,held?"held":"equipped");
                    fire(p,item,null,"low_health");
                }
            }
        }
    }

    private void fire(Player p, ItemStack item,LivingEntity other,String trigger) {
        var spec=plugin.read(item);
        if (spec==null || !allowed(p,spec)) return;
        var updates=run(p,spec,other,trigger);
        if (updates==null) return;
        if (updates.has("usesLeft") && updates.get("usesLeft").getAsInt()<=0) item.setAmount(0);
        else plugin.save(item,updates);
    }

    private JsonObject run(Player p, JsonObject spec, LivingEntity other,String trigger) {
        var rules=rows(spec,"rules");
        long now=System.currentTimeMillis();
        boolean used=false;
        JsonObject changes=null;
        for (int index=0;index<rules.size();index++) {
            var r=rules.get(index).getAsJsonObject();
            if (!text(r,"trigger").equals(trigger)) continue;
            if (trigger.equals("low_health") && p.getHealth()>r.get("threshold").getAsDouble()) continue;
            String k=String.valueOf(index);
            JsonObject timers=spec.getAsJsonObject("cooldowns");
            if (timers!=null && timers.has(k) && timers.get(k).getAsLong()>now) continue;
            int count=r.has("used")?r.get("used").getAsInt():0;
            if (r.has("limit") && count>=r.get("limit").getAsInt()) continue;
            if (r.has("chance") && ThreadLocalRandom.current().nextInt(100)>=r.get("chance").getAsInt()) continue;
            LivingEntity target=text(r,"target").equals("target") ? other : p;
            if (target==null) continue;
            try {
                if (!activate(p,target,r)) continue;
            } catch (IllegalArgumentException | NullPointerException ex) {
                p.sendActionBar(ComponentMsg.INVALID);
                continue;
            }
            used=true;
            int cooldown=r.has("cooldown") ? r.get("cooldown").getAsInt() : 0;
            if (cooldown>0 || r.has("limit")) {
                if (changes==null) changes=spec.deepCopy();
                if (!changes.has("cooldowns")) changes.add("cooldowns",new JsonObject());
                changes.getAsJsonObject("cooldowns").addProperty(k,now+1000L*cooldown);
                if (r.has("limit")) changes.getAsJsonArray("rules").get(index).getAsJsonObject().addProperty("used",count+1);
            }
        }
        if (spec.has("usesLeft") && (used || rules.isEmpty() && Set.of("hit","break","right_click").contains(trigger))) {
            if (changes==null) changes=spec.deepCopy();
            changes.addProperty("usesLeft",spec.get("usesLeft").getAsInt()-1);
        }
        return changes;
    }

    private static final class ComponentMsg {
        static final net.kyori.adventure.text.Component INVALID=colored("&cCheck this item's ability settings.");
    }

    private boolean activate(Player p,LivingEntity target, JsonObject rule) {
        String value=text(rule,"value");
        String action=text(rule,"action");
        switch (action) {
            case "command" -> { return plugin.commands.execute(p,rule); }
            case "effect" -> target.addPotionEffect(CustomItems.effect(rule));
            case "heal" -> target.setHealth(target.getMaxHealth());
            case "particle" -> target.getWorld().spawnParticle(Particle.valueOf(value.toUpperCase(Locale.ROOT)),target.getLocation(),12,.4,.6,.4);
            case "sound" -> p.playSound(p.getLocation(),value,1,1);
            case "message" -> target.sendMessage(colored(value));
            case "action_bar" -> target.sendActionBar(colored(value));
            case "title" -> target.showTitle(net.kyori.adventure.title.Title.title(colored(value),colored("")));
            case "hunger" -> {
                if (!(target instanceof Player player)) return false;
                player.setFoodLevel(20);
            }
            case "ender_chest" -> Bukkit.getScheduler().runTask(plugin,()->p.openInventory(p.getEnderChest()));
            case "crafting" -> Bukkit.getScheduler().runTask(plugin,()->p.openWorkbench(null,true));
            case "home","warp" -> {
                if (!Bukkit.getPluginManager().isPluginEnabled("Essentials") || !value.matches("[a-zA-Z0-9_-]{0,50}")) return false;
                return p.performCommand("essentials:"+action+(value.isEmpty()?"":" "+value));
            }
            case "spawn" -> p.teleportAsync(p.getWorld().getSpawnLocation());
            case "location" -> p.teleportAsync(location(value));
            case "time","weather" -> {
                if (!p.hasPermission("lvlcustomitems.world")) return false;
                if (action.equals("time")) p.getWorld().setTime(number(rule,"value",0,23999));
                else p.getWorld().setStorm(value.equals("rain"));
            }
            default -> { return false; }
        }
        return true;
    }

    private void active(Player p,LivingEntity other,String trigger) {
        var inv=p.getInventory();
        fire(p,inv.getItemInMainHand(),other,trigger);
        fire(p,inv.getItemInOffHand(),other,trigger);
        for (var piece:inv.getArmorContents()) fire(p,piece,other,trigger);
    }

    @EventHandler(priority=EventPriority.HIGH)
    public void click(PlayerInteractEvent e) {
        if (e.getHand()==null || e.getAction()==Action.PHYSICAL) return;
        var item=e.getPlayer().getInventory().getItem(e.getHand());
        var spec=plugin.read(item);
        if (spec==null) return;
        if (!allowed(e.getPlayer(),spec)) { e.setCancelled(true); return; }
        if (e.useItemInHand()!=Event.Result.DENY)
            fire(e.getPlayer(),item,null,e.getAction().isRightClick()?"right_click":"left_click");
    }

    @EventHandler(ignoreCancelled=true, priority=EventPriority.HIGH)
    public void hit(EntityDamageByEntityEvent e) {
        if (!(e.getDamager() instanceof Player p) || !(e.getEntity() instanceof LivingEntity victim)) return;
        var stack=p.getInventory().getItemInMainHand();
        if (!allowed(p,plugin.read(stack))) { e.setCancelled(true); return; }
        if (e.getFinalDamage()>0) fire(p,stack,victim,"hit");
    }

    @EventHandler(ignoreCancelled=true)
    public void shoot(EntityShootBowEvent e) {
        if (e.getEntity() instanceof Player p) {
            var spec=plugin.read(e.getBow());
            if (!allowed(p,spec)) { e.setCancelled(true); return; }
            if (spec!=null) remember(p,e.getProjectile(),spec);
        }
    }

    private void remember(Player p,Entity projectile,JsonObject spec) {
        if (!rows(spec,"rules").isEmpty())
            shots.put(projectile.getUniqueId(),new Shot(p.getUniqueId(),text(spec,"id"),spec,System.currentTimeMillis()));
    }

    @EventHandler(ignoreCancelled=true)
    public void launch(ProjectileLaunchEvent e) {
        if (!(e.getEntity().getShooter() instanceof Player p)) return;
        ItemStack item=null;
        if (e.getEntity() instanceof ThrowableProjectile thrown) item=thrown.getItem();
        if (e.getEntity() instanceof AbstractArrow arrow) item=arrow.getItemStack();
        var spec=plugin.read(item);
        if (!allowed(p,spec)) { e.setCancelled(true); return; }
        if (spec!=null && !shots.containsKey(e.getEntity().getUniqueId())) remember(p,e.getEntity(),spec);
    }

    @EventHandler(ignoreCancelled=true)
    public void impact(ProjectileHitEvent e) {
        Shot shot=shots.remove(e.getEntity().getUniqueId());
        if (shot==null) return;
        Player p=Bukkit.getPlayer(shot.player());
        if (p==null || !allowed(p,shot.spec())) return;
        LivingEntity victim=e.getHitEntity() instanceof LivingEntity living ? living : null;
        for (var item:p.getInventory().getContents()) {
            var spec=plugin.read(item);
            if (spec!=null && text(spec,"id").equals(shot.id())) {
                fire(p,item,victim,"projectile");
                return;
            }
        }
        run(p,shot.spec(),victim,"projectile");
    }

    @EventHandler(ignoreCancelled=true)
    public void consume(PlayerItemConsumeEvent e) {
        Player p=e.getPlayer();
        ItemStack stack=p.getInventory().getItem(e.getHand());
        if (!allowed(p,plugin.read(stack))) e.setCancelled(true);
        else fire(p,stack,p,"consume");
    }
    @EventHandler(ignoreCancelled=true)
    public void sneak(PlayerToggleSneakEvent e) { if(e.isSneaking()) active(e.getPlayer(),null,"sneak"); }
    @EventHandler(ignoreCancelled=true)
    public void jump(PlayerJumpEvent e) { active(e.getPlayer(),null,"jump"); }
    @EventHandler(ignoreCancelled=true)
    public void damage(EntityDamageEvent e) {
        if(e.getEntity() instanceof Player p && e.getFinalDamage()>0) active(p,null,"damage");
    }
    @EventHandler
    public void kill(EntityDeathEvent e) {
        Player p=e.getEntity().getKiller();
        if (p!=null) active(p,e.getEntity(),"kill");
    }
    @EventHandler(ignoreCancelled=true)
    public void mine(BlockBreakEvent e) {
        var item=e.getPlayer().getInventory().getItemInMainHand();
        if(!allowed(e.getPlayer(),plugin.read(item))) e.setCancelled(true);
        else fire(e.getPlayer(),item,null,"break");
    }
    @EventHandler(ignoreCancelled=true)
    public void place(BlockPlaceEvent e) {
        var item=e.getPlayer().getInventory().getItem(e.getHand());
        if(!allowed(e.getPlayer(),plugin.read(item))) e.setCancelled(true);
        else active(e.getPlayer(),null,"place");
    }
    @EventHandler(ignoreCancelled=true)
    public void pickup(EntityPickupItemEvent e) {
        if (e.getEntity() instanceof Player p && !allowed(p,plugin.read(e.getItem().getItemStack()))) e.setCancelled(true);
    }
    @EventHandler(ignoreCancelled=true)
    public void drop(PlayerDropItemEvent e) {
        var spec=plugin.read(e.getItemDrop().getItemStack());
        if (spec!=null && (flag(spec,"noDrop") || flag(spec,"noTransfer"))) e.setCancelled(true);
    }
    @EventHandler(ignoreCancelled=true)
    public void mend(PlayerItemMendEvent e) {
        var spec=plugin.read(e.getItem());
        if (spec!=null && flag(spec,"noRepair")) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled=true)
    public void move(InventoryMoveItemEvent e) {
        var spec=plugin.read(e.getItem());
        if (spec!=null && (flag(spec,"noChest") || flag(spec,"noTransfer"))) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled=true)
    public void enchant(EnchantItemEvent e) {
        var spec=plugin.read(e.getItem());
        if (spec!=null && flag(spec,"noEnchant")) e.setCancelled(true);
    }
    @EventHandler
    public void death(PlayerDeathEvent e) {
        if(e.getKeepInventory()) return;
        e.getDrops().removeIf(item->{
            var spec=plugin.read(item);
            if(spec==null || !flag(spec,"keep")) return false;
            e.getItemsToKeep().add(item);
            return true;
        });
    }

    private boolean blocked(ItemStack item,InventoryType type) {
        var s=plugin.read(item);
        if (s==null) return false;
        return switch(type) {
            case ANVIL -> flag(s,"noRepair") || flag(s,"noRename") || flag(s,"noEnchant");
            case GRINDSTONE, CRAFTING, WORKBENCH, SMITHING -> flag(s,"noRepair") || flag(s,"noEnchant");
            case ENCHANTING -> flag(s,"noEnchant");
            default -> flag(s,"noChest") || flag(s,"noTransfer");
        };
    }

    @EventHandler(ignoreCancelled=true)
    public void inventory(InventoryClickEvent e) {
        Inventory top=e.getView().getTopInventory();
        if(e.getClickedInventory()!=top && !e.isShiftClick()) return;
        var type=top.getType();
        if(blocked(e.getCurrentItem(),type) || blocked(e.getCursor(),type)
                || e.getHotbarButton()>=0 && blocked(e.getWhoClicked().getInventory().getItem(e.getHotbarButton()),type)
                || e.getClick()==ClickType.SWAP_OFFHAND && blocked(e.getWhoClicked().getInventory().getItemInOffHand(),type))
            e.setCancelled(true);
    }
    @EventHandler(ignoreCancelled=true)
    public void drag(InventoryDragEvent e) {
        Inventory top=e.getView().getTopInventory();
        if(blocked(e.getOldCursor(),top.getType()) && e.getRawSlots().stream().anyMatch(i->i<top.getSize())) e.setCancelled(true);
    }
}
