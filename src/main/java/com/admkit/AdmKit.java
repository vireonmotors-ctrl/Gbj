package com.admkit;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.EntityEffect;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.Tag;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.ShulkerBox;
import org.bukkit.block.data.BlockData;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Fireball;
import org.bukkit.entity.FishHook;
import org.bukkit.entity.Item;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.TNTPrimed;
import org.bukkit.entity.WitherSkull;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerFishEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BlockStateMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Deque;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

/**
 * AdmKit 2.0 - menu /adm em abas com itens OP, Orbital Strike Cannon, Vein Miner e X-Ray.
 */
public class AdmKit extends JavaPlugin implements Listener, CommandExecutor {

    private static final String PERM = "admkit.use";

    // ===== Orbital Strike Cannon =====
    private static final int WAVES = 40;
    private static final int TNT_PER_WAVE = 4;            // 40 x 4 = 160 TNTs
    private static final int LIGHTNING_PER_WAVE = 1;      // 40 raios
    private static final long WAVE_INTERVAL_TICKS = 2L;
    private static final double RADIUS = 14.0;
    private static final double TNT_HEIGHT = 30.0;
    private static final int TNT_FUSE = 40;
    private static final float TNT_YIELD = 3.5f;
    private static final boolean BREAK_BLOCKS = false;    // true = TNT destroi blocos
    private static final double LIGHTNING_DAMAGE = 30.0;
    private static final double LIGHTNING_AREA = 4.0;
    private static final int POISON_TICKS = 200;
    private static final int POISON_LEVEL = 2;
    private static final long ORBITAL_COOLDOWN_MS = 15_000L;
    private static final long ORBITAL_IMMUNITY_MS = 20_000L;

    // ===== Mineracao =====
    private static final int VEIN_MAX_BLOCKS = 1500;
    private static final int VEIN_REACH = 2;              // minerios ate 2 blocos de distancia contam
    private static final int TREE_MAX_BLOCKS = 600;

    // ===== X-Ray =====
    private static final int XRAY_RADIUS = 10;

    private static final Set<DamageCause> SELF_CAUSES = EnumSet.of(
            DamageCause.BLOCK_EXPLOSION, DamageCause.ENTITY_EXPLOSION,
            DamageCause.LIGHTNING, DamageCause.FIRE, DamageCause.FIRE_TICK);

    private static final Set<Material> XRAY_HIDE = EnumSet.of(
            Material.STONE, Material.DEEPSLATE, Material.DIRT, Material.GRASS_BLOCK, Material.GRAVEL,
            Material.SAND, Material.RED_SAND, Material.GRANITE, Material.DIORITE, Material.ANDESITE,
            Material.TUFF, Material.NETHERRACK, Material.BASALT, Material.SMOOTH_BASALT,
            Material.BLACKSTONE, Material.END_STONE, Material.COBBLESTONE, Material.COBBLED_DEEPSLATE,
            Material.SANDSTONE, Material.CLAY, Material.MUD, Material.COARSE_DIRT, Material.PODZOL,
            Material.MYCELIUM, Material.ROOTED_DIRT, Material.CALCITE, Material.DRIPSTONE_BLOCK,
            Material.SOUL_SAND, Material.SOUL_SOIL, Material.TERRACOTTA, Material.MAGMA_BLOCK,
            Material.CRIMSON_NYLIUM, Material.WARPED_NYLIUM, Material.DIRT_PATH);

    private final Random random = new Random();
    private final Map<String, Long> cooldowns = new HashMap<>();
    private final Map<UUID, Long> immunity = new HashMap<>();
    private final Set<UUID> adminMode = new HashSet<>();
    private final Map<UUID, XRaySession> xray = new HashMap<>();
    private NamespacedKey tntKey;
    private NamespacedKey projKey;

    private static final class XRaySession {
        final List<Location> changed = new ArrayList<>();
        Location last;
    }

    // =====================================================================
    // Ciclo de vida
    // =====================================================================

    @Override
    public void onEnable() {
        Items.init(this);
        tntKey = new NamespacedKey(this, "orbital_tnt");
        projKey = new NamespacedKey(this, "special_projectile");
        getServer().getPluginManager().registerEvents(this, this);
        if (getCommand("adm") != null) getCommand("adm").setExecutor(this);
        if (getCommand("orbital") != null) getCommand("orbital").setExecutor(this);

        // atualizacao do X-Ray
        new BukkitRunnable() {
            @Override
            public void run() {
                for (UUID id : new ArrayList<>(xray.keySet())) {
                    Player p = Bukkit.getPlayer(id);
                    if (p == null || !p.isOnline()) {
                        xray.remove(id);
                        continue;
                    }
                    XRaySession s = xray.get(id);
                    Location now = p.getLocation();
                    if (s.last == null || s.last.getWorld() != now.getWorld()
                            || s.last.distanceSquared(now) >= 16) {
                        xrayRefresh(p, s);
                    }
                }
            }
        }.runTaskTimer(this, 10L, 10L);

        getLogger().info("AdmKit 2.0 ativado. Use /adm.");
    }

    @Override
    public void onDisable() {
        for (UUID id : new ArrayList<>(xray.keySet())) {
            Player p = Bukkit.getPlayer(id);
            if (p != null) xrayRestore(p, xray.get(id));
        }
        xray.clear();
    }

    // =====================================================================
    // Comandos
    // =====================================================================

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Apenas jogadores.");
            return true;
        }
        if (!player.hasPermission(PERM)) {
            player.sendMessage(Component.text("Você não tem permissão.", NamedTextColor.RED));
            return true;
        }
        if (command.getName().equalsIgnoreCase("orbital")) {
            give(player, Items.specials().get(0));
            player.sendMessage(Component.text("Você recebeu o Orbital Strike Cannon!", NamedTextColor.GREEN));
            return true;
        }
        if (args.length > 0 && args[0].equalsIgnoreCase("xray")) {
            toggleXray(player);
            return true;
        }
        if (args.length > 0 && args[0].equalsIgnoreCase("todas")) {
            giveAllShulkers(player);
            player.sendMessage(Component.text("Você recebeu todas as shulker boxes!", NamedTextColor.GREEN));
            return true;
        }
        AdmMenu.open(player, AdmMenu.Tab.ARMAS, 0, xray.containsKey(player.getUniqueId()));
        return true;
    }

    private void give(Player player, ItemStack item) {
        Map<Integer, ItemStack> left = player.getInventory().addItem(item);
        for (ItemStack rest : left.values()) {
            player.getWorld().dropItemNaturally(player.getLocation(), rest);
        }
    }

    private void giveAllShulkers(Player player) {
        for (AdmMenu.Tab tab : AdmMenu.Tab.values()) {
            List<ItemStack> items = tab.items();
            int n = 1;
            for (int i = 0; i < items.size(); i += 27) {
                ItemStack box = new ItemStack(Material.BLACK_SHULKER_BOX);
                BlockStateMeta meta = (BlockStateMeta) box.getItemMeta();
                ShulkerBox state = (ShulkerBox) meta.getBlockState();
                Inventory inv = state.getInventory();
                for (int j = i; j < Math.min(i + 27, items.size()); j++) {
                    inv.setItem(j - i, items.get(j).clone());
                }
                meta.setBlockState(state);
                meta.displayName(Component.text("AdmKit - " + tab.label + " " + n++, NamedTextColor.GOLD));
                box.setItemMeta(meta);
                give(player, box);
            }
        }
    }

    // =====================================================================
    // Menu
    // =====================================================================

    @EventHandler
    public void onMenuClick(InventoryClickEvent event) {
        if (!(event.getView().getTopInventory().getHolder() instanceof AdmMenu menu)) return;
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player)) return;
        if (!player.hasPermission(PERM)) return;
        if (event.getClickedInventory() == null
                || !(event.getClickedInventory().getHolder() instanceof AdmMenu)) return;

        int slot = event.getRawSlot();
        boolean xrayOn = xray.containsKey(player.getUniqueId());
        if (slot >= 0 && slot < AdmMenu.PAGE_SIZE) {
            ItemStack item = menu.itemAt(slot);
            if (item != null) {
                give(player, item);
                player.sendMessage(Component.text("Item recebido!", NamedTextColor.GREEN));
            }
        } else if (slot == AdmMenu.SLOT_PREV) {
            int target = menu.page() - 1;
            if (target < 0) target = menu.pageCount() - 1;
            AdmMenu.open(player, menu.tab(), target, xrayOn);
        } else if (slot == AdmMenu.SLOT_NEXT) {
            int target = menu.page() + 1;
            if (target >= menu.pageCount()) target = 0;
            AdmMenu.open(player, menu.tab(), target, xrayOn);
        } else if (slot == AdmMenu.SLOT_XRAY) {
            toggleXray(player);
            AdmMenu.open(player, menu.tab(), menu.page(), xray.containsKey(player.getUniqueId()));
        } else if (slot >= AdmMenu.FIRST_TAB_SLOT && slot < AdmMenu.FIRST_TAB_SLOT + AdmMenu.Tab.values().length) {
            AdmMenu.open(player, AdmMenu.Tab.values()[slot - AdmMenu.FIRST_TAB_SLOT], 0, xrayOn);
        }
    }

    @EventHandler
    public void onMenuDrag(InventoryDragEvent event) {
        if (event.getView().getTopInventory().getHolder() instanceof AdmMenu) {
            event.setCancelled(true);
        }
    }

    // =====================================================================
    // X-Ray (server-side: esconde blocos comuns com vidro, so para o jogador)
    // =====================================================================

    private void toggleXray(Player player) {
        UUID id = player.getUniqueId();
        XRaySession s = xray.remove(id);
        if (s != null) {
            xrayRestore(player, s);
            player.sendMessage(Component.text("X-Ray desligado.", NamedTextColor.RED));
        } else {
            XRaySession ns = new XRaySession();
            xray.put(id, ns);
            xrayRefresh(player, ns);
            player.sendMessage(Component.text("X-Ray ligado! Blocos comuns viram vidro.", NamedTextColor.GREEN));
        }
    }

    private void xrayRestore(Player player, XRaySession s) {
        for (Location loc : s.changed) {
            player.sendBlockChange(loc, loc.getBlock().getBlockData());
        }
        s.changed.clear();
    }

    private void xrayRefresh(Player player, XRaySession s) {
        xrayRestore(player, s);
        World w = player.getWorld();
        Location c = player.getLocation();
        s.last = c.clone();
        BlockData glass = Material.GLASS.createBlockData();
        int minY = Math.max(w.getMinHeight(), c.getBlockY() - XRAY_RADIUS);
        int maxY = Math.min(w.getMaxHeight() - 1, c.getBlockY() + XRAY_RADIUS);
        for (int x = c.getBlockX() - XRAY_RADIUS; x <= c.getBlockX() + XRAY_RADIUS; x++) {
            for (int z = c.getBlockZ() - XRAY_RADIUS; z <= c.getBlockZ() + XRAY_RADIUS; z++) {
                if (!w.isChunkLoaded(x >> 4, z >> 4)) continue;
                for (int y = minY; y <= maxY; y++) {
                    if (XRAY_HIDE.contains(w.getType(x, y, z))) {
                        Location loc = new Location(w, x, y, z);
                        player.sendBlockChange(loc, glass);
                        s.changed.add(loc);
                    }
                }
            }
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        xray.remove(event.getPlayer().getUniqueId());
        adminMode.remove(event.getPlayer().getUniqueId());
    }

    // =====================================================================
    // Picareta (5x5 + Vein Miner) e Machado Lenhador
    // =====================================================================

    private static boolean isOre(Material m) {
        return m.name().endsWith("_ORE") || m == Material.ANCIENT_DEBRIS;
    }

    private static boolean breakable(Block b) {
        Material m = b.getType();
        return !m.isAir() && m.getHardness() >= 0 && !b.isLiquid();
    }

    @EventHandler(ignoreCancelled = true)
    public void onBlockBreak(BlockBreakEvent event) {
        Player p = event.getPlayer();
        ItemStack tool = p.getInventory().getItemInMainHand();
        String id = Items.idOf(tool);
        if (id == null || !p.hasPermission(PERM)) return;
        Block origin = event.getBlock();

        if (id.equals("god_pickaxe")) {
            if (isOre(origin.getType())) {
                // minerio: Vein Miner automatico (sem precisar agachar)
                for (Block b : veinOf(origin)) breakExtra(p, tool, b);
            } else {
                // qualquer outro bloco: 5x5
                BlockFace face = p.getTargetBlockFace(8);
                if (face == null) face = BlockFace.UP;
                for (Block b : area5x5(origin, face)) breakExtra(p, tool, b);
            }
        } else if (id.equals("lumber_axe") && Tag.LOGS.isTagged(origin.getType())) {
            for (Block b : treeOf(origin)) breakExtra(p, tool, b);
        }
    }

    private List<Block> area5x5(Block center, BlockFace face) {
        List<Block> list = new ArrayList<>();
        for (int a = -2; a <= 2; a++) {
            for (int b = -2; b <= 2; b++) {
                if (a == 0 && b == 0) continue;
                Block t;
                switch (face) {
                    case UP, DOWN -> t = center.getRelative(a, 0, b);
                    case NORTH, SOUTH -> t = center.getRelative(a, b, 0);
                    default -> t = center.getRelative(0, b, a);
                }
                if (breakable(t)) list.add(t);
            }
        }
        return list;
    }

    private List<Block> veinOf(Block start) {
        List<Block> found = new ArrayList<>();
        Set<Block> seen = new HashSet<>();
        Deque<Block> queue = new ArrayDeque<>();
        seen.add(start);
        queue.add(start);
        while (!queue.isEmpty() && found.size() < VEIN_MAX_BLOCKS) {
            Block cur = queue.poll();
            for (int dx = -VEIN_REACH; dx <= VEIN_REACH; dx++) {
                for (int dy = -VEIN_REACH; dy <= VEIN_REACH; dy++) {
                    for (int dz = -VEIN_REACH; dz <= VEIN_REACH; dz++) {
                        if (dx == 0 && dy == 0 && dz == 0) continue;
                        Block n = cur.getRelative(dx, dy, dz);
                        if (!isOre(n.getType()) || !seen.add(n)) continue;
                        found.add(n);
                        queue.add(n);
                        if (found.size() >= VEIN_MAX_BLOCKS) return found;
                    }
                }
            }
        }
        return found;
    }

    private List<Block> treeOf(Block start) {
        List<Block> found = new ArrayList<>();
        Set<Block> seen = new HashSet<>();
        Deque<Block> queue = new ArrayDeque<>();
        seen.add(start);
        queue.add(start);
        while (!queue.isEmpty() && found.size() < TREE_MAX_BLOCKS) {
            Block cur = queue.poll();
            for (int dx = -1; dx <= 1; dx++) {
                for (int dy = -1; dy <= 1; dy++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        if (dx == 0 && dy == 0 && dz == 0) continue;
                        Block n = cur.getRelative(dx, dy, dz);
                        if (!Tag.LOGS.isTagged(n.getType()) || !seen.add(n)) continue;
                        found.add(n);
                        queue.add(n);
                    }
                }
            }
        }
        return found;
    }

    /** Quebra um bloco extra e entrega os drops direto no inventario. */
    private void breakExtra(Player p, ItemStack tool, Block b) {
        if (!breakable(b)) return;
        Collection<ItemStack> drops = p.getGameMode() == GameMode.CREATIVE
                ? List.of() : b.getDrops(tool, p);
        b.setType(Material.AIR);
        for (ItemStack d : drops) give(p, d);
    }

    // =====================================================================
    // Orbital Strike Cannon (vara) + armas especiais
    // =====================================================================

    private boolean onCooldown(Player p, String key, long ms, boolean warn) {
        String k = p.getUniqueId() + key;
        long now = System.currentTimeMillis();
        Long until = cooldowns.get(k);
        if (until != null && until > now) {
            if (warn) {
                p.sendMessage(Component.text("Recarregando... " + ((until - now + 999) / 1000) + "s",
                        NamedTextColor.YELLOW));
            }
            return true;
        }
        cooldowns.put(k, now + ms);
        return false;
    }

    private void grantImmunity(Player p, long ms) {
        long until = System.currentTimeMillis() + ms;
        immunity.merge(p.getUniqueId(), until, Math::max);
    }

    @EventHandler
    public void onProjectileLaunch(ProjectileLaunchEvent event) {
        if (event.getEntity() instanceof FishHook) return;
        if (!(event.getEntity().getShooter() instanceof Player p)) return;
        String id = Items.idOf(p.getInventory().getItemInMainHand());
        if ("orbital_bow".equals(id) || "zeus_trident".equals(id)) {
            event.getEntity().getPersistentDataContainer().set(projKey, PersistentDataType.BYTE, (byte) 1);
        }
    }

    @EventHandler
    public void onProjectileHit(ProjectileHitEvent event) {
        // Vara Orbital
        if (event.getEntity() instanceof FishHook hook) {
            if (!(hook.getShooter() instanceof Player player)) return;
            ItemStack held = player.getInventory().getItemInMainHand();
            if (!Items.is(held, "orbital_rod")) held = player.getInventory().getItemInOffHand();
            if (!Items.is(held, "orbital_rod") || !player.hasPermission(PERM)) return;
            if (onCooldown(player, "orbital", ORBITAL_COOLDOWN_MS, true)) return;
            Location target = event.getHitBlock() != null
                    ? event.getHitBlock().getLocation().add(0.5, 1, 0.5)
                    : hook.getLocation();
            hook.remove();
            fireOrbital(player, target);
            return;
        }
        // Arco Orbital e Tridente Zeus
        if (event.getEntity().getPersistentDataContainer().has(projKey, PersistentDataType.BYTE)
                && event.getEntity().getShooter() instanceof Player p && p.hasPermission(PERM)) {
            Location loc = event.getEntity().getLocation();
            grantImmunity(p, 5_000L);
            strike(p, loc, 5.0);
            loc.getWorld().createExplosion(loc, 4f, false, false);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onMaceHit(EntityDamageByEntityEvent event) {
        if (!(event.getDamager() instanceof Player p) || !p.hasPermission(PERM)) return;
        if (!Items.is(p.getInventory().getItemInMainHand(), "thunder_mace")) return;
        grantImmunity(p, 5_000L);
        Location loc = event.getEntity().getLocation();
        loc.getWorld().strikeLightning(loc);
    }

    private void fireOrbital(Player shooter, Location target) {
        World world = target.getWorld();
        grantImmunity(shooter, ORBITAL_IMMUNITY_MS);
        world.playSound(target, Sound.ENTITY_LIGHTNING_BOLT_THUNDER, 4f, 0.7f);
        shooter.sendMessage(Component.text("Ataque orbital iniciado!", NamedTextColor.DARK_RED));

        new BukkitRunnable() {
            int wave = 0;

            @Override
            public void run() {
                if (wave++ >= WAVES) {
                    cancel();
                    return;
                }
                for (int i = 0; i < TNT_PER_WAVE; i++) spawnTnt(shooter, target);
                for (int i = 0; i < LIGHTNING_PER_WAVE; i++) {
                    Location loc = randomPoint(target);
                    loc.setY(world.getHighestBlockYAt(loc) + 1);
                    strike(shooter, loc, LIGHTNING_AREA);
                }
            }
        }.runTaskTimer(this, 0L, WAVE_INTERVAL_TICKS);
    }

    private Location randomPoint(Location center) {
        double angle = random.nextDouble() * Math.PI * 2;
        double r = RADIUS * Math.sqrt(random.nextDouble());
        return center.clone().add(Math.cos(angle) * r, 0, Math.sin(angle) * r);
    }

    private void spawnTnt(Player shooter, Location target) {
        World world = target.getWorld();
        Location loc = randomPoint(target);
        loc.setY(Math.min(target.getY() + TNT_HEIGHT, world.getMaxHeight() - 2));
        world.spawn(loc, TNTPrimed.class, tnt -> {
            tnt.setFuseTicks(TNT_FUSE);
            tnt.setYield(TNT_YIELD);
            tnt.setSource(shooter);
            tnt.setVelocity(new Vector(0, -0.8, 0));
            tnt.getPersistentDataContainer().set(tntKey, PersistentDataType.BYTE, (byte) 1);
        });
    }

    /** Raio real + dano alto + veneno em quem estiver perto (exceto o atirador). */
    private void strike(Player shooter, Location loc, double area) {
        World world = loc.getWorld();
        world.strikeLightning(loc);
        for (Entity entity : world.getNearbyEntities(loc, area, area, area)) {
            if (!(entity instanceof LivingEntity living) || entity instanceof ArmorStand) continue;
            if (entity.getUniqueId().equals(shooter.getUniqueId())) continue;
            living.damage(LIGHTNING_DAMAGE, shooter);
            living.addPotionEffect(new PotionEffect(PotionEffectType.POISON, POISON_TICKS, POISON_LEVEL));
        }
    }

    @EventHandler
    public void onExplode(EntityExplodeEvent event) {
        if (BREAK_BLOCKS) return;
        if (event.getEntity().getPersistentDataContainer().has(tntKey, PersistentDataType.BYTE)) {
            event.blockList().clear();
        }
    }

    // =====================================================================
    // Dano: imunidade de quem usa + Peitoral Fenix
    // =====================================================================

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player player)) return;

        Long until = immunity.get(player.getUniqueId());
        if (until != null) {
            if (until < System.currentTimeMillis()) {
                immunity.remove(player.getUniqueId());
            } else if (SELF_CAUSES.contains(event.getCause())) {
                event.setCancelled(true);
                return;
            }
        }

        if (Items.is(player.getInventory().getChestplate(), "phoenix_chest")
                && event.getFinalDamage() >= player.getHealth()
                && !onCooldown(player, "phoenix", 30_000L, false)) {
            event.setCancelled(true);
            AttributeInstance max = player.getAttribute(Attribute.MAX_HEALTH);
            player.setHealth(max != null ? max.getValue() : 20.0);
            player.setFireTicks(0);
            player.playEffect(EntityEffect.TOTEM_RESURRECT);
            player.sendMessage(Component.text("O Peitoral Fênix te reviveu!", NamedTextColor.GOLD));
        }
    }

    // =====================================================================
    // Efeitos passivos de armadura
    // =====================================================================

    // =====================================================================
    // Itens de clique direito
    // =====================================================================

    @EventHandler
    public void onInteract(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) return;
        if (event.getAction() != Action.RIGHT_CLICK_AIR && event.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        String id = Items.idOf(event.getItem());
        if (id == null) return;
        Player p = event.getPlayer();
        if (!p.hasPermission(PERM)) return;

        switch (id) {
            case "freeze_staff" -> {
                event.setCancelled(true);
                if (!onCooldown(p, id, 1_500L, true)) freeze(p);
            }
            case "lightning_staff" -> {
                event.setCancelled(true);
                if (onCooldown(p, id, 700L, false)) return;
                Block target = p.getTargetBlockExact(120);
                Location loc = target != null
                        ? target.getLocation().add(0.5, 1, 0.5)
                        : p.getEyeLocation().add(p.getEyeLocation().getDirection().multiply(60));
                grantImmunity(p, 5_000L);
                strike(p, loc, 4.0);
            }
            case "tp_compass" -> {
                event.setCancelled(true);
                if (onCooldown(p, id, 500L, false)) return;
                teleportCompass(p);
            }
            case "cmd_book" -> {
                event.setCancelled(true);
                if (!onCooldown(p, id, 500L, false)) toggleAdminMode(p);
            }
            case "fire_wand" -> {
                event.setCancelled(true);
                if (onCooldown(p, id, 400L, false)) return;
                grantImmunity(p, 5_000L);
                Fireball fb = p.launchProjectile(Fireball.class, p.getEyeLocation().getDirection());
                fb.setYield(4f);
                fb.setIsIncendiary(false);
            }
            case "wither_wand" -> {
                event.setCancelled(true);
                if (onCooldown(p, id, 400L, false)) return;
                grantImmunity(p, 5_000L);
                p.launchProjectile(WitherSkull.class, p.getEyeLocation().getDirection());
            }
            case "backpack" -> {
                event.setCancelled(true);
                p.openInventory(p.getEnderChest());
            }
            default -> { }
        }
    }

    private void freeze(Player p) {
        Location c = p.getLocation();
        p.getWorld().playSound(c, Sound.BLOCK_GLASS_BREAK, 2f, 0.6f);
        p.getWorld().spawnParticle(Particle.SNOWFLAKE, c.clone().add(0, 1, 0), 300, 5, 1.5, 5, 0.02);
        for (Entity e : p.getNearbyEntities(10, 10, 10)) {
            if (!(e instanceof LivingEntity le) || e instanceof ArmorStand) continue;
            le.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 200, 10));
            le.addPotionEffect(new PotionEffect(PotionEffectType.WEAKNESS, 200, 5));
            le.setFreezeTicks(le.getMaxFreezeTicks() + 200);
        }
    }

    private void teleportCompass(Player p) {
        if (p.isSneaking()) {
            Player nearest = null;
            double best = Double.MAX_VALUE;
            for (Player other : p.getWorld().getPlayers()) {
                if (other.equals(p)) continue;
                double d = other.getLocation().distanceSquared(p.getLocation());
                if (d < best) {
                    best = d;
                    nearest = other;
                }
            }
            if (nearest == null) {
                p.sendMessage(Component.text("Nenhum jogador por perto.", NamedTextColor.RED));
                return;
            }
            p.teleport(nearest.getLocation());
            return;
        }
        Block target = p.getTargetBlockExact(300);
        if (target == null) {
            p.sendMessage(Component.text("Nenhum bloco no alcance.", NamedTextColor.RED));
            return;
        }
        Location dest = target.getLocation().add(0.5, 1, 0.5);
        dest.setYaw(p.getLocation().getYaw());
        dest.setPitch(p.getLocation().getPitch());
        p.teleport(dest);
    }

    private void toggleAdminMode(Player p) {
        UUID id = p.getUniqueId();
        if (adminMode.remove(id)) {
            if (p.getGameMode() != GameMode.CREATIVE && p.getGameMode() != GameMode.SPECTATOR) {
                p.setAllowFlight(false);
                p.setFlying(false);
            }
            p.removePotionEffect(PotionEffectType.INVISIBILITY);
            p.sendMessage(Component.text("Modo admin desligado.", NamedTextColor.RED));
        } else {
            adminMode.add(id);
            p.setAllowFlight(true);
            AttributeInstance max = p.getAttribute(Attribute.MAX_HEALTH);
            p.setHealth(max != null ? max.getValue() : 20.0);
            p.setFoodLevel(20);
            p.setSaturation(20f);
            p.setFireTicks(0);
            p.addPotionEffect(new PotionEffect(PotionEffectType.INVISIBILITY,
                    PotionEffect.INFINITE_DURATION, 0, true, false));
            p.sendMessage(Component.text("Modo admin ligado: voo, invisibilidade e vida cheia.",
                    NamedTextColor.GREEN));
        }
    }

    // =====================================================================
    // Vara Tesouro
    // =====================================================================

    @EventHandler
    public void onFish(PlayerFishEvent event) {
        if (event.getState() != PlayerFishEvent.State.CAUGHT_FISH) return;
        Player p = event.getPlayer();
        if (!p.hasPermission(PERM)) return;
        ItemStack held = p.getInventory().getItemInMainHand();
        if (!Items.is(held, "treasure_rod")) held = p.getInventory().getItemInOffHand();
        if (!Items.is(held, "treasure_rod")) return;
        if (event.getCaught() instanceof Item caught) {
            List<ItemStack> loot = Items.fishLoot();
            caught.setItemStack(loot.get(random.nextInt(loot.size())).clone());
        }
    }
}
