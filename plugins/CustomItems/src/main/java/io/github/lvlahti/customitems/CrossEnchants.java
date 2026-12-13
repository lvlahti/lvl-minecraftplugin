package io.github.lvlahti.customitems;

import com.google.gson.JsonObject;
import io.papermc.paper.event.player.PrePlayerAttackEntityEvent;
import java.util.*;
import org.bukkit.*;
import org.bukkit.attribute.*;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.entity.*;
import org.bukkit.event.player.*;
import org.bukkit.inventory.*;
import org.bukkit.potion.*;

final class CrossEnchants implements Listener {
    private final CustomItems plugin;
    private final ItemEvents rules;
    private final Map<UUID,Swing> swings=new HashMap<>();
    private record Swing(int tick,UUID target,float strength) {}
    private static final EquipmentSlot[] SLOTS={EquipmentSlot.HAND,EquipmentSlot.OFF_HAND,
        EquipmentSlot.FEET,EquipmentSlot.LEGS,EquipmentSlot.CHEST,EquipmentSlot.HEAD};

    CrossEnchants(CustomItems plugin,ItemEvents rules) { this.plugin=plugin;this.rules=rules; }

    private EnchantLevels levels(Player p,ItemStack used) {
        EnchantLevels result=new EnchantLevels();
        for (var slot:SLOTS) {
            ItemStack item=p.getInventory().getItem(slot);
            if (item==null || item.getType().isAir()) continue;
            var enchants=item.getEnchantments();
            if (enchants.isEmpty()) continue;
            JsonObject spec=plugin.read(item);
            if (spec!=null && !rules.allowed(p,spec)) spec=null;
            for (var e:enchants.entrySet()) {
                String key=e.getKey().getKey().toString();
                boolean nativeSlot=used!=null ? item.equals(used) :
                        e.getKey().getActiveSlotGroups().stream().anyMatch(group->group.test(slot));
                result.collect(key,e.getValue(),nativeSlot,spec);
            }
        }
        return result;
    }

    @EventHandler(ignoreCancelled=true,priority=EventPriority.MONITOR)
    public void swing(PrePlayerAttackEntityEvent e) {
        var p=e.getPlayer();
        swings.put(p.getUniqueId(),new Swing(Bukkit.getCurrentTick(),e.getAttacked().getUniqueId(),p.getAttackCooldown()));
    }

    @EventHandler(ignoreCancelled=true,priority=EventPriority.NORMAL)
    public void attack(EntityDamageByEntityEvent e) {
        if (e.getCause()!=EntityDamageEvent.DamageCause.ENTITY_ATTACK || !(e.getDamager() instanceof Player p)
                || !(e.getEntity() instanceof LivingEntity target) || e.getDamage()<=0) return;
        var swing=swings.remove(p.getUniqueId());
        float strength=swing!=null && swing.tick()==Bukkit.getCurrentTick() && swing.target().equals(target.getUniqueId())
                ?swing.strength():p.getAttackCooldown();
        var l=levels(p,null);
        if (l.borrowed.isEmpty()) return;
        EntityType type=target.getType();
        boolean arthropod=Tag.ENTITY_TYPES_SENSITIVE_TO_BANE_OF_ARTHROPODS.isTagged(type);
        double bonus=l.damage(Tag.ENTITY_TYPES_SENSITIVE_TO_SMITE.isTagged(type),arthropod,
                Tag.ENTITY_TYPES_SENSITIVE_TO_IMPALING.isTagged(type),strength);
        if (p.getFallDistance()>1.5 && !p.isGliding()) bonus+=.5*l.extra("density")*p.getFallDistance();
        if (bonus>0) e.setDamage(e.getDamage()+bonus);
        var armor=EntityDamageEvent.DamageModifier.ARMOR;
        if (l.extra("breach")>0 && e.isApplicable(armor) && e.getDamage(armor)<0)
            e.setDamage(armor,e.getDamage(armor)*Math.max(0,1-.15*l.extra("breach")));
    }

    @EventHandler(ignoreCancelled=true,priority=EventPriority.MONITOR)
    public void afterHit(EntityDamageByEntityEvent e) {
        if (e.getCause()!=EntityDamageEvent.DamageCause.ENTITY_ATTACK || e.getFinalDamage()<=0
                || !(e.getEntity() instanceof LivingEntity target)) return;
        if (e.getDamager() instanceof Player p) {
            var l=levels(p,null);
            if (l.extra("lunge")>0 && p.getInventory().getItemInMainHand().getType().name().endsWith("_SPEAR")
                    && !p.isFlying() && !p.isInsideVehicle() && p.getFoodLevel()>=6) {
                var push=p.getLocation().getDirection().setY(0).multiply(Math.min(2,.4*l.extra("lunge")));
                p.setVelocity(p.getVelocity().add(push));
                p.setExhaustion(p.getExhaustion()+1);
            }
            int fire=l.extra("fire_aspect"), knock=l.extra("knockback"), bane=l.extra("bane_of_arthropods");
            if (fire>0) target.setFireTicks(Math.max(target.getFireTicks(),80*fire));
            if (knock>0) {
                var v=p.getLocation().getDirection();
                target.knockback(Math.min(4,knock*.5),-v.getX(),-v.getZ());
            }
            if (bane>0 && Tag.ENTITY_TYPES_SENSITIVE_TO_BANE_OF_ARTHROPODS.isTagged(target.getType()))
                target.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS,20+5*bane,3));
            if (l.extra("wind_burst")>0 && p.getFallDistance()>1.5 && !p.isGliding()) {
                int lift=l.extra("wind_burst");
                Bukkit.getScheduler().runTask(plugin,()->{
                    if (p.isOnline() && !p.isDead()) p.setVelocity(p.getVelocity().setY(Math.min(3,.7+lift*.45)));
                });
            }
        }
        if (target instanceof Player p && e.getDamager() instanceof LivingEntity attacker && attacker!=p) {
            int thorns=levels(p,null).extra("thorns");
            if (thorns>0 && Math.random()<.15*thorns) attacker.damage(1+new Random().nextInt(4));
        }
    }

    @EventHandler(ignoreCancelled=true,priority=EventPriority.HIGH)
    public void protect(EntityDamageEvent e) {
        if (!(e.getEntity() instanceof Player p) || e.getDamage()<=0) return;
        switch (e.getCause()) {
            case VOID,SUICIDE,KILL,CUSTOM,STARVATION,SONIC_BOOM -> {return;}
            default -> {}
        }
        int points=levels(p,null).protection(e.getCause().name(),e.getCause()==EntityDamageEvent.DamageCause.PROJECTILE);
        if (points>0) e.setDamage(e.getDamage()*(1-.04*points));
    }

    @EventHandler(ignoreCancelled=true,priority=EventPriority.HIGH)
    public void shoot(EntityShootBowEvent e) {
        if (!(e.getEntity() instanceof Player p) || e.getBow()==null || !(e.getProjectile() instanceof AbstractArrow a)) return;
        var l=levels(p,e.getBow());
        if (l.borrowed.isEmpty()) return;
        var weapon=e.getBow().clone();
        boolean changed=false;
        for (String name:List.of("power","punch","flame","piercing")) {
            if (l.extra(name)==0) continue;
            var ench=Registry.ENCHANTMENT.get(NamespacedKey.minecraft(name));
            if (ench!=null) {
                weapon.addUnsafeEnchantment(ench,l.borrowed.get(name));
                changed=true;
            }
        }
        if (changed) a.setWeapon(weapon);
        if (l.extra("flame")>0) a.setFireTicks(Math.max(a.getFireTicks(),100));
        if (l.extra("piercing")>0) a.setPierceLevel(Math.min(127,l.borrowed.get("piercing")));
        if (l.extra("infinity")>0 && e.getBow().getType()==Material.BOW && e.getConsumable()!=null
                && e.getConsumable().getType()==Material.ARROW && !e.getConsumable().hasItemMeta()) {
            e.setConsumeItem(false);
            a.setPickupStatus(AbstractArrow.PickupStatus.CREATIVE_ONLY);
        }
    }

    @EventHandler(ignoreCancelled=true)
    public void fish(PlayerFishEvent e) {
        if (e.getState()!=PlayerFishEvent.State.FISHING || e.getHand()==null) return;
        var p=e.getPlayer();
        int lure=levels(p,p.getInventory().getItem(e.getHand())).extra("lure");
        if (lure>0) {
            var hook=e.getHook();
            hook.setWaitTime(Math.max(1,hook.getMinWaitTime()-100*lure),Math.max(1,hook.getMaxWaitTime()-100*lure));
        }
    }


    @EventHandler(ignoreCancelled=true)
    public void launch(ProjectileLaunchEvent e) {
        if (!(e.getEntity() instanceof Trident t) || !(t.getShooter() instanceof Player p)) return;
        var l=levels(p,t.getItemStack());
        if (l.extra("loyalty")>0) t.setLoyaltyLevel(Math.min(127,Math.max(t.getLoyaltyLevel(),l.borrowed.get("loyalty"))));
        if (l.extra("channeling")>0 || l.extra("impaling")>0) {
            var weapon=t.getItemStack().clone();
            for (String name:List.of("channeling","impaling")) if (l.extra(name)>0)
                weapon.addUnsafeEnchantment(Registry.ENCHANTMENT.get(NamespacedKey.minecraft(name)),l.borrowed.get(name));
            t.setWeapon(weapon);
        }
    }

    @EventHandler(ignoreCancelled=true,priority=EventPriority.HIGH)
    public void mine(org.bukkit.event.block.BlockDropItemEvent e) {
        if (e.getItems().isEmpty() || e.getBlockState() instanceof org.bukkit.block.TileState) return;
        if (e.getItems().stream().anyMatch(drop->drop.getItemStack().hasItemMeta())) return;
        Player p=e.getPlayer();
        var tool=p.getInventory().getItemInMainHand();
        var l=levels(p,tool);
        String name=l.extra("silk_touch")>0?"silk_touch":"fortune";
        if (l.extra(name)==0 || tool.containsEnchantment(org.bukkit.enchantments.Enchantment.SILK_TOUCH)) return;
        ItemStack virtual=tool.getType().isAir()?new ItemStack(Material.STICK):tool.clone();
        if (name.equals("silk_touch")) virtual.removeEnchantment(org.bukkit.enchantments.Enchantment.FORTUNE);
        virtual.addUnsafeEnchantment(Registry.ENCHANTMENT.get(NamespacedKey.minecraft(name)),Math.min(255,l.borrowed.get(name)));
        var drops=new ArrayList<>(e.getBlockState().getDrops(virtual,p));
        if (drops.isEmpty() || drops.size()>e.getItems().size() || drops.stream().anyMatch(i->i.hasItemMeta())) return;
        for (int i=0;i<drops.size();i++) e.getItems().get(i).setItemStack(drops.get(i));
        e.getItems().subList(drops.size(),e.getItems().size()).clear();
    }

    @EventHandler(ignoreCancelled=true,priority=EventPriority.HIGH)
    public void blockXP(org.bukkit.event.block.BlockBreakEvent e) {
        if (e.getExpToDrop()>0 && levels(e.getPlayer(),null).extra("silk_touch")>0
                && e.getBlock().getType().name().endsWith("_ORE")) e.setExpToDrop(0);
    }

    @EventHandler(ignoreCancelled=true,priority=EventPriority.HIGH)
    public void extraArrows(EntityShootBowEvent e) {
        if (!(e.getEntity() instanceof Player p) || !(e.getProjectile() instanceof Arrow arrow)
                || e.getBow()==null || e.getConsumable()==null || e.getConsumable().getType()!=Material.ARROW
                || e.getConsumable().hasItemMeta() || levels(p,e.getBow()).extra("multishot")==0) return;
        var velocity=arrow.getVelocity();
        var location=arrow.getLocation();
        var weapon=arrow.getWeapon();
        int fire=arrow.getFireTicks(),pierce=arrow.getPierceLevel();
        boolean critical=arrow.isCritical();
        Bukkit.getScheduler().runTask(plugin,()->{
            if (e.isCancelled() || !p.isOnline() || p.getWorld()!=location.getWorld() || !location.isChunkLoaded()) return;
            for (int side:new int[]{-1,1}) {
                location.getWorld().spawn(location,Arrow.class,a->{
                    a.setShooter(p);
                    a.setPickupStatus(AbstractArrow.PickupStatus.CREATIVE_ONLY);
                    a.setVelocity(velocity.clone().rotateAroundY(Math.toRadians(10*side)));
                    a.setCritical(critical);
                    a.setFireTicks(fire);
                    a.setPierceLevel(pierce);
                    if (weapon!=null) a.setWeapon(weapon);
                });
            }
        });
    }

    private void frost(Player p,int level) {
        if (!p.isOnGround() || p.isFlying() || p.isInsideVehicle()) return;
        var base=p.getLocation().getBlock().getRelative(0,-1,0);
        int radius=Math.min(8,level+2);
        for (int dx=-radius;dx<=radius;dx++) for (int dz=-radius;dz<=radius;dz++) {
            if (dx*dx+dz*dz>radius*radius || !p.getWorld().isChunkLoaded((base.getX()+dx)>>4,(base.getZ()+dz)>>4)) continue;
            var b=base.getRelative(dx,0,dz);
            if (b.getType()!=Material.WATER || !b.getRelative(0,1,0).getType().isAir()
                    || !(b.getBlockData() instanceof org.bukkit.block.data.Levelled water) || water.getLevel()!=0) continue;
            var state=b.getState();
            state.setType(Material.FROSTED_ICE);
            if (new org.bukkit.event.block.EntityBlockFormEvent(p,b,state).callEvent() && b.getType()==Material.WATER) {
                state.update(true);
                Bukkit.getScheduler().runTaskLater(plugin,()->{
                    if (b.getWorld().isChunkLoaded(b.getX()>>4,b.getZ()>>4) && b.getType()==Material.FROSTED_ICE)
                        b.setType(Material.WATER);
                },80);
            }
        }
    }

    private static final Set<Material> COMMON_DROPS=EnumSet.of(Material.ROTTEN_FLESH,Material.BONE,
            Material.ARROW,Material.STRING,Material.GUNPOWDER,Material.ENDER_PEARL,Material.BLAZE_ROD,
            Material.LEATHER,Material.FEATHER,Material.BEEF,Material.CHICKEN,Material.PORKCHOP,
            Material.MUTTON,Material.RABBIT,Material.SLIME_BALL,Material.MAGMA_CREAM,Material.PRISMARINE_SHARD,
            Material.COOKED_BEEF,Material.COOKED_PORKCHOP,Material.COOKED_CHICKEN,Material.COOKED_MUTTON);
    @EventHandler(ignoreCancelled=true)
    public void loot(EntityDeathEvent e) {
        Player p=e.getEntity().getKiller();
        if (p==null || e.getEntity() instanceof Player) return;
        int bonus=levels(p,null).extra("looting");
        if (bonus<=0) return;
        Set<Material> seen=EnumSet.noneOf(Material.class);
        for (ItemStack drop:e.getDrops()) {
            if (COMMON_DROPS.contains(drop.getType()) && !drop.hasItemMeta() && seen.add(drop.getType()))
                drop.setAmount(Math.min(drop.getMaxStackSize(),drop.getAmount()+(int)Math.round(Math.random()*bonus)));
        }
    }

    @EventHandler(priority=EventPriority.HIGH)
    public void useTrident(PlayerInteractEvent e) {
        if (e.getHand()==null || !e.getAction().isRightClick() || e.useItemInHand()==Event.Result.DENY
                || e.getMaterial()!=Material.TRIDENT || e.getItem()==null) return;
        var p=e.getPlayer();
        if (!p.isInWaterOrRain() || p.hasCooldown(Material.TRIDENT)
                || !rules.allowed(p,plugin.read(e.getItem()))
                || e.getItem().containsEnchantment(org.bukkit.enchantments.Enchantment.RIPTIDE)) return;
        int level=levels(p,e.getItem()).extra("riptide");
        if (level<=0) return;
        var velocity=p.getLocation().getDirection().multiply(.75*(1+Math.min(level,4)));
        if (!new PlayerRiptideEvent(p,e.getItem(),velocity).callEvent()) return;
        e.setUseItemInHand(Event.Result.DENY);
        p.setCooldown(Material.TRIDENT,20);
        p.setVelocity(velocity);
        p.startRiptideAttack(20,8f,e.getItem());
        p.damageItemStack(e.getHand(),1);
    }

    private void charge(Player p,EnchantLevels l) {
        if (l.extra("quick_charge")<=0 || !p.hasActiveItem() || p.getActiveItem().getType()!=Material.CROSSBOW) return;
        var item=p.getActiveItem();
        int speed=l.borrowed.get("quick_charge")-item.getEnchantmentLevel(org.bukkit.enchantments.Enchantment.QUICK_CHARGE);
        if (speed<=0 || p.getActiveItemUsedTime()<=0) return;
        // Shorten the charge by advancing the active use counter, never replace the player's stack.
        int target=Math.max(1,25-5*Math.min(5,l.borrowed.get("quick_charge")));
        if (p.getActiveItemUsedTime()>=target && p.getActiveItemUsedTime()<25)
            p.setActiveItemRemainingTime(Math.max(1,p.getActiveItemRemainingTime()-(25-p.getActiveItemUsedTime())));
    }
    private record Passive(String name,Attribute attribute,double factor) {}
    private static final List<Passive> PASSIVE=List.of(
        new Passive("swift_sneak",Attribute.SNEAKING_SPEED,.15),
        new Passive("respiration",Attribute.OXYGEN_BONUS,1),
        new Passive("depth_strider",Attribute.WATER_MOVEMENT_EFFICIENCY,1.0/3),
        new Passive("aqua_affinity",Attribute.SUBMERGED_MINING_SPEED,.8),
        new Passive("efficiency",Attribute.MINING_EFFICIENCY,1),
        new Passive("sweeping_edge",Attribute.SWEEPING_DAMAGE_RATIO,1),
        new Passive("luck_of_the_sea",Attribute.LUCK,1),
        new Passive("soul_speed",Attribute.MOVEMENT_SPEED,.0105)
    );
    private final Set<UUID> modified=new HashSet<>();
    void update(Player p,EnchantLevels l) {
        if (l.borrowed.isEmpty() && !modified.contains(p.getUniqueId())) return;
        boolean active=false;
        for (var passive:PASSIVE) {
            var attr=p.getAttribute(passive.attribute());
            if (attr==null) continue;
            var key=new NamespacedKey(plugin,"borrowed_"+passive.name());
            int level=l.extra(passive.name());
            double amount=level*passive.factor();
            if (level>0) switch(passive.name()) {
                case "soul_speed" -> {
                    var block=p.getLocation().subtract(0,.2,0).getBlock().getType();
                    amount=block==Material.SOUL_SAND || block==Material.SOUL_SOIL ? Math.min(.2,amount+.03):0;
                }
                case "luck_of_the_sea" -> {if(p.getFishHook()==null) amount=0;}
                case "efficiency" -> amount=(double)level*level+1;
                case "sweeping_edge" -> amount=level/(1.0+level);
                case "aqua_affinity" -> amount=.8;
            }
            if (amount>0) active=true;
            var old=attr.getModifier(key);
            if (old!=null && old.getAmount()==amount) continue;
            if (old!=null) attr.removeModifier(key);
            if (amount>0) attr.addTransientModifier(new AttributeModifier(key,amount,AttributeModifier.Operation.ADD_NUMBER));
        }
        if (active) modified.add(p.getUniqueId()); else modified.remove(p.getUniqueId());
    }
    void tick() {
        swings.clear();
        for (Player p:Bukkit.getOnlinePlayers()) {
            var l=levels(p,null);
            update(p,l);
            charge(p,l);
            if (l.extra("frost_walker")>0) frost(p,l.extra("frost_walker"));
        }
    }
    void clear() {
        for (Player p:Bukkit.getOnlinePlayers()) update(p,new EnchantLevels());
    }
    @EventHandler
    public void quit(PlayerQuitEvent e) {update(e.getPlayer(),new EnchantLevels());}
}
