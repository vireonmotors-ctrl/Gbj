package com.admkit;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Color;
import org.bukkit.DyeColor;
import org.bukkit.FireworkEffect;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.attribute.Attribute;
import org.bukkit.block.Banner;
import org.bukkit.block.banner.Pattern;
import org.bukkit.block.banner.PatternType;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.EquipmentSlotGroup;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ArmorMeta;
import org.bukkit.inventory.meta.BannerMeta;
import org.bukkit.inventory.meta.BlockStateMeta;
import org.bukkit.inventory.meta.EnchantmentStorageMeta;
import org.bukkit.inventory.meta.FireworkMeta;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.inventory.meta.trim.ArmorTrim;
import org.bukkit.inventory.meta.trim.TrimMaterial;
import org.bukkit.inventory.meta.trim.TrimPattern;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;

/** Fabrica de todos os itens do AdmKit. */
public final class Items {

    private Items() {}

    /** Nivel aplicado em todos os encantamentos. */
    public static final int LEVEL = 255;
    /** Encantamentos ignorados: so a Maldicao de Vinculacao (prende a armadura). */
    private static final Set<String> SKIP = Set.of("binding_curse");
    /** Duracao das pocoes (3 horas). */
    private static final int POTION_TICKS = 20 * 60 * 60 * 3;

    private static JavaPlugin plugin;
    private static NamespacedKey idKey;

    public static void init(JavaPlugin p) {
        plugin = p;
        idKey = new NamespacedKey(p, "item_id");
    }

    // ---------- identificacao ----------

    public static String idOf(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return null;
        return item.getItemMeta().getPersistentDataContainer().get(idKey, PersistentDataType.STRING);
    }

    public static boolean is(ItemStack item, String id) {
        return id.equals(idOf(item));
    }

    // ---------- construtores ----------

    public static void enchantAll(ItemMeta meta) {
        for (Enchantment e : Registry.ENCHANTMENT) {
            if (SKIP.contains(e.getKey().getKey())) continue;
            meta.addEnchant(e, LEVEL, true);
        }
    }

    private static Component name(String text, NamedTextColor color) {
        return Component.text(text, color)
                .decoration(TextDecoration.BOLD, true)
                .decoration(TextDecoration.ITALIC, false);
    }

    private static Component line(String text, NamedTextColor color) {
        return Component.text(text, color).decoration(TextDecoration.ITALIC, false);
    }

    /** Item customizado: nome, lore, id, inquebravel e (opcional) todos os encantamentos 255. */
    public static ItemStack make(Material mat, String display, NamedTextColor color, String id,
                                 boolean allEnchants, String... lore) {
        ItemStack item = new ItemStack(mat);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(name(display, color));
        List<Component> lines = new ArrayList<>();
        for (String l : lore) lines.add(line(l, NamedTextColor.GRAY));
        if (allEnchants) lines.add(line("Todos os encantamentos nivel " + LEVEL, NamedTextColor.GOLD));
        meta.lore(lines);
        meta.setUnbreakable(true);
        if (allEnchants) {
            enchantAll(meta);
        } else {
            meta.setEnchantmentGlintOverride(true);
        }
        meta.addItemFlags(ItemFlag.HIDE_ENCHANTS, ItemFlag.HIDE_ATTRIBUTES, ItemFlag.HIDE_UNBREAKABLE);
        meta.getPersistentDataContainer().set(idKey, PersistentDataType.STRING, id);
        item.setItemMeta(meta);
        return item;
    }

    private static ItemStack withDamage(ItemStack item, double damage) {
        ItemMeta meta = item.getItemMeta();
        meta.addAttributeModifier(Attribute.ATTACK_DAMAGE, new AttributeModifier(
                new NamespacedKey(plugin, "dmg_" + idOf(item)), damage,
                AttributeModifier.Operation.ADD_NUMBER, EquipmentSlotGroup.MAINHAND));
        item.setItemMeta(meta);
        return item;
    }

    private static ItemStack plain(Material mat, int amount) {
        return new ItemStack(mat, Math.min(amount, mat.getMaxStackSize()));
    }

    private static ItemStack potion(Material type, String display, Color color, PotionEffect... effects) {
        ItemStack item = new ItemStack(type);
        PotionMeta meta = (PotionMeta) item.getItemMeta();
        meta.displayName(name(display, NamedTextColor.LIGHT_PURPLE));
        meta.setColor(color);
        for (PotionEffect e : effects) meta.addCustomEffect(e, true);
        item.setItemMeta(meta);
        return item;
    }

    private static PotionEffect fx(PotionEffectType type, int amp) {
        return new PotionEffect(type, POTION_TICKS, amp);
    }

    // ---------- categorias ----------

    public static List<ItemStack> weapons() {
        List<ItemStack> l = new ArrayList<>();
        l.add(withDamage(make(Material.NETHERITE_SWORD, "Espada do Deus", NamedTextColor.GOLD, "god_sword", true,
                "Dano absurdo."), 1000));
        l.add(withDamage(make(Material.NETHERITE_AXE, "Machado Ceifador", NamedTextColor.DARK_RED, "reaper_axe", true,
                "Quebra escudos e ceifa tudo."), 800));
        l.add(withDamage(make(Material.MACE, "Maca do Trovao", NamedTextColor.YELLOW, "thunder_mace", true,
                "Cada golpe invoca um raio."), 1000));
        Material spear = Material.matchMaterial("NETHERITE_SPEAR");
        l.add(withDamage(make(spear != null ? spear : Material.TRIDENT, "Lanca Infinita", NamedTextColor.AQUA,
                "inf_spear", true, "Alcance e dano de outro mundo."), 800));
        l.add(make(Material.BOW, "Arco Orbital", NamedTextColor.RED, "orbital_bow", true,
                "Flechas explodem e invocam raios."));
        l.add(make(Material.CROSSBOW, "Besta Metralhadora", NamedTextColor.GREEN, "machine_crossbow", true,
                "Recarga instantanea."));
        l.add(make(Material.TRIDENT, "Tridente Zeus", NamedTextColor.BLUE, "zeus_trident", true,
                "Onde cai, cai um raio."));
        l.add(new ItemStack(Material.ARROW, 64));
        l.add(tippedArrows());
        return l;
    }

    private static ItemStack tippedArrows() {
        ItemStack arrows = potion(Material.TIPPED_ARROW, "Flecha de Efeito", Color.PURPLE,
                new PotionEffect(PotionEffectType.SLOWNESS, 600, 5),
                new PotionEffect(PotionEffectType.WEAKNESS, 600, 5),
                new PotionEffect(PotionEffectType.POISON, 600, 5),
                new PotionEffect(PotionEffectType.WITHER, 600, 3));
        arrows.setAmount(64);
        return arrows;
    }

    // ---------- enfeites e variantes ----------

    /** Aplica o molde de ferraria com Pó de Redstone (detalhes vermelhos). */
    private static ItemStack trim(ItemStack item, TrimPattern pattern) {
        ItemMeta meta = item.getItemMeta();
        if (meta instanceof ArmorMeta armor) {
            armor.setTrim(new ArmorTrim(TrimMaterial.REDSTONE, pattern));
            item.setItemMeta(armor);
        }
        return item;
    }

    /** Antes removia os encantamentos de dano; agora todos entram, entao so devolve o item. */
    private static ItemStack noDamage(ItemStack item) {
        return item;
    }

    private static List<Pattern> redPatterns() {
        List<Pattern> list = new ArrayList<>();
        // Listras Verticais (Paly) -> Losango Central (Lozenge) -> Borda Dentada (Bordure Indented)
        for (String key : new String[]{"small_stripes", "rhombus", "curly_border"}) {
            PatternType type = Registry.BANNER_PATTERN.get(NamespacedKey.minecraft(key));
            if (type != null) list.add(new Pattern(DyeColor.RED, type));
        }
        return list;
    }

    private static ItemStack redBanner() {
        ItemStack banner = new ItemStack(Material.BLACK_BANNER);
        BannerMeta meta = (BannerMeta) banner.getItemMeta();
        meta.setPatterns(redPatterns());
        meta.displayName(name("Estandarte Preto e Vermelho", NamedTextColor.RED));
        banner.setItemMeta(meta);
        return banner;
    }

    private static ItemStack redShield(boolean infinite) {
        ItemStack shield = make(Material.SHIELD,
                infinite ? "Escudo Infinito" : "Escudo Preto e Vermelho", NamedTextColor.RED,
                infinite ? "inf_shield" : "red_shield", true);
        ItemMeta meta = shield.getItemMeta();
        if (meta instanceof BlockStateMeta bsm && bsm.getBlockState() instanceof Banner state) {
            state.setBaseColor(DyeColor.BLACK);
            state.setPatterns(redPatterns());
            bsm.setBlockState(state);
            shield.setItemMeta(bsm);
        }
        return infinite ? noDamage(shield) : shield;
    }

    // ---------- categorias: armaduras ----------

    public static List<ItemStack> armor() {
        List<ItemStack> l = new ArrayList<>();
        l.add(trim(make(Material.NETHERITE_HELMET, "Elmo do Admin", NamedTextColor.GOLD, "admin_helmet", true,
                "Molde: Sentinela + Redstone"), TrimPattern.SENTRY));
        l.add(trim(make(Material.NETHERITE_CHESTPLATE, "Peitoral Fenix", NamedTextColor.RED, "phoenix_chest", true,
                "Renasce ao receber dano mortal (30s).", "Molde: Silencio + Redstone"), TrimPattern.SILENCE));
        l.add(trim(make(Material.NETHERITE_LEGGINGS, "Calcas do Admin", NamedTextColor.GOLD, "admin_legs", true,
                "Molde: Costela + Redstone"), TrimPattern.RIB));
        l.add(trim(make(Material.NETHERITE_BOOTS, "Botas Flash", NamedTextColor.AQUA, "flash_boots", true,
                "Molde: Espiral + Redstone"), TrimPattern.SPIRE));
        l.add(trim(make(Material.NETHERITE_LEGGINGS, "Calcas do Admin (Duna)", NamedTextColor.GOLD, "admin_legs", true,
                "Molde: Duna + Redstone"), TrimPattern.DUNE));
        l.add(trim(make(Material.NETHERITE_BOOTS, "Botas Flash (Focinho)", NamedTextColor.AQUA, "flash_boots", true,
                "Molde: Focinho + Redstone"), TrimPattern.SNOUT));
        l.add(make(Material.ELYTRA, "Elytra Divina", NamedTextColor.LIGHT_PURPLE, "god_elytra", true));
        l.add(redShield(false));
        l.add(make(Material.TURTLE_HELMET, "Capacete Tartaruga Divino", NamedTextColor.GREEN, "god_turtle", true));
        return l;
    }

    /** Moldes de ferraria, estandartes e itens de estilo. */
    public static List<ItemStack> style() {
        List<ItemStack> l = new ArrayList<>();
        l.add(redBanner());
        l.add(redShield(false));
        l.add(plain(Material.BLACK_BANNER, 16));
        l.add(plain(Material.RED_DYE, 64));
        l.add(plain(Material.REDSTONE, 64));
        l.addAll(byNameSuffix("_SMITHING_TEMPLATE"));
        l.addAll(byNameSuffix("_BANNER_PATTERN"));
        return l;
    }

    private static List<ItemStack> byNameSuffix(String suffix) {
        List<Material> mats = new ArrayList<>();
        for (Material m : Material.values()) {
            if (!m.isLegacy() && m.isItem() && m.name().endsWith(suffix)) mats.add(m);
        }
        mats.sort((a, b) -> a.name().compareTo(b.name()));
        List<ItemStack> l = new ArrayList<>();
        for (Material m : mats) l.add(plain(m, 64));
        return l;
    }

    /** Itens uteis para admin (so entram os que existem na versao). */
    public static List<ItemStack> utilities() {
        String[] names = {
                "ENDER_PEARL", "ENDER_EYE", "WIND_CHARGE", "FIRE_CHARGE", "EXPERIENCE_BOTTLE", "BONE_MEAL",
                "WATER_BUCKET", "LAVA_BUCKET", "POWDER_SNOW_BUCKET", "MILK_BUCKET", "TNT", "TNT_MINECART",
                "END_CRYSTAL", "RESPAWN_ANCHOR", "GLOWSTONE", "REDSTONE_BLOCK", "PISTON", "STICKY_PISTON",
                "SLIME_BLOCK", "HONEY_BLOCK", "OBSIDIAN", "CRYING_OBSIDIAN", "OBSERVER", "DISPENSER",
                "DROPPER", "HOPPER", "ENCHANTING_TABLE", "ANVIL", "SMITHING_TABLE", "LOOM", "BREWING_STAND",
                "GRINDSTONE", "BOOKSHELF", "SADDLE", "NAME_TAG", "LEAD", "SPYGLASS", "MINECART",
                "DIAMOND", "EMERALD", "GOLD_INGOT", "IRON_INGOT", "NETHERITE_SCRAP", "ANCIENT_DEBRIS",
                "SCULK_SHRIEKER", "SCULK_CATALYST", "ECHO_SHARD", "NETHERITE_UPGRADE_SMITHING_TEMPLATE",
                "OMINOUS_TRIAL_KEY", "TRIAL_KEY", "VAULT", "OMINOUS_BOTTLE", "MUSIC_DISC_PIGSTEP",
                "MUSIC_DISC_OTHERSIDE", "GOAT_HORN", "RECOVERY_COMPASS", "ENCHANTED_BOOK"
        };
        List<ItemStack> l = new ArrayList<>();
        for (String n : names) {
            Material m = Material.matchMaterial(n);
            if (m != null && m.isItem()) l.add(plain(m, 64));
        }
        return l;
    }

    public static List<ItemStack> tools() {
        List<ItemStack> l = new ArrayList<>();
        l.add(make(Material.NETHERITE_PICKAXE, "Picareta Mineradora", NamedTextColor.GOLD, "god_pickaxe", true,
                "Quebra 5x5 em blocos comuns.", "Em minerios: Vein Miner automatico."));
        l.add(make(Material.NETHERITE_AXE, "Machado Lenhador", NamedTextColor.DARK_GREEN, "lumber_axe", true,
                "Derruba a arvore inteira."));
        l.add(make(Material.NETHERITE_SHOVEL, "Pa Divina", NamedTextColor.GOLD, "god_shovel", true));
        l.add(make(Material.NETHERITE_HOE, "Enxada Divina", NamedTextColor.GOLD, "god_hoe", true));
        l.add(make(Material.SHEARS, "Tesoura Divina", NamedTextColor.GOLD, "god_shears", true));
        l.add(make(Material.FISHING_ROD, "Vara Tesouro", NamedTextColor.AQUA, "treasure_rod", true,
                "So pesca itens raros."));
        l.add(make(Material.FLINT_AND_STEEL, "Isqueiro Divino", NamedTextColor.GOLD, "god_flint", true));
        return l;
    }

    public static List<ItemStack> rares() {
        List<ItemStack> l = new ArrayList<>();
        l.add(godBook());
        l.add(plain(Material.ENCHANTED_GOLDEN_APPLE, 64));
        l.add(plain(Material.GOLDEN_CARROT, 64));
        l.add(plain(Material.COOKED_BEEF, 64));
        l.add(plain(Material.TOTEM_OF_UNDYING, 1));
        l.add(rockets());
        l.add(potion(Material.POTION, "Pocao Divina", Color.FUCHSIA,
                fx(PotionEffectType.STRENGTH, 255), fx(PotionEffectType.RESISTANCE, 255),
                fx(PotionEffectType.REGENERATION, 255), fx(PotionEffectType.ABSORPTION, 255),
                fx(PotionEffectType.SPEED, 10), fx(PotionEffectType.JUMP_BOOST, 10),
                fx(PotionEffectType.HASTE, 10), fx(PotionEffectType.FIRE_RESISTANCE, 0),
                fx(PotionEffectType.WATER_BREATHING, 0), fx(PotionEffectType.NIGHT_VISION, 0),
                fx(PotionEffectType.SATURATION, 255)));
        l.add(potion(Material.SPLASH_POTION, "Pocao Divina (Arremesso)", Color.FUCHSIA,
                fx(PotionEffectType.STRENGTH, 255), fx(PotionEffectType.RESISTANCE, 255),
                fx(PotionEffectType.REGENERATION, 255), fx(PotionEffectType.ABSORPTION, 255),
                fx(PotionEffectType.SPEED, 10), fx(PotionEffectType.JUMP_BOOST, 10)));
        l.add(potion(Material.LINGERING_POTION, "Pocao Divina (Persistente)", Color.FUCHSIA,
                fx(PotionEffectType.STRENGTH, 255), fx(PotionEffectType.RESISTANCE, 255),
                fx(PotionEffectType.REGENERATION, 255), fx(PotionEffectType.ABSORPTION, 255)));
        l.add(potion(Material.POTION, "Pocao de Cura Total", Color.RED,
                new PotionEffect(PotionEffectType.INSTANT_HEALTH, 1, 255),
                fx(PotionEffectType.ABSORPTION, 255)));
        l.add(potion(Material.SPLASH_POTION, "Pocao de Dano Total", Color.BLACK,
                new PotionEffect(PotionEffectType.INSTANT_DAMAGE, 1, 255),
                new PotionEffect(PotionEffectType.WITHER, 600, 10),
                new PotionEffect(PotionEffectType.POISON, 600, 10)));
        Material[] blocks = {
                Material.SPAWNER, Material.COMMAND_BLOCK, Material.CHAIN_COMMAND_BLOCK,
                Material.REPEATING_COMMAND_BLOCK, Material.BARRIER, Material.STRUCTURE_BLOCK,
                Material.LIGHT, Material.JIGSAW, Material.STRUCTURE_VOID, Material.DEBUG_STICK,
                Material.BEDROCK, Material.END_PORTAL_FRAME, Material.REINFORCED_DEEPSLATE,
                Material.DRAGON_EGG, Material.BEACON, Material.NETHER_STAR, Material.HEART_OF_THE_SEA,
                Material.NETHERITE_BLOCK, Material.DIAMOND_BLOCK, Material.EMERALD_BLOCK,
                Material.NETHERITE_INGOT, Material.DRAGON_HEAD, Material.WITHER_SKELETON_SKULL,
                Material.ENDER_CHEST, Material.SHULKER_BOX, Material.CONDUIT, Material.SPONGE
        };
        for (Material m : blocks) l.add(plain(m, 64));
        return l;
    }

    private static ItemStack godBook() {
        ItemStack book = new ItemStack(Material.ENCHANTED_BOOK);
        EnchantmentStorageMeta meta = (EnchantmentStorageMeta) book.getItemMeta();
        meta.displayName(name("Livro Divino", NamedTextColor.LIGHT_PURPLE));
        for (Enchantment e : Registry.ENCHANTMENT) {
            if (SKIP.contains(e.getKey().getKey())) continue;
            meta.addStoredEnchant(e, LEVEL, true);
        }
        book.setItemMeta(meta);
        return book;
    }

    private static ItemStack rockets() {
        ItemStack item = new ItemStack(Material.FIREWORK_ROCKET, 64);
        FireworkMeta meta = (FireworkMeta) item.getItemMeta();
        meta.setPower(3);
        meta.addEffect(FireworkEffect.builder().with(FireworkEffect.Type.STAR)
                .withColor(Color.RED, Color.YELLOW).withFade(Color.ORANGE).trail(true).flicker(true).build());
        item.setItemMeta(meta);
        return item;
    }

    public static List<ItemStack> eggs() {
        List<Material> mats = new ArrayList<>();
        for (Material m : Material.values()) {
            if (!m.isLegacy() && m.isItem() && m.name().endsWith("_SPAWN_EGG")) mats.add(m);
        }
        mats.sort((a, b) -> a.name().compareTo(b.name()));
        List<ItemStack> l = new ArrayList<>();
        l.add(plain(Material.SPAWNER, 64));
        l.add(plain(Material.TRIAL_SPAWNER, 64));
        for (Material m : mats) l.add(plain(m, 64));
        return l;
    }

    public static List<ItemStack> specials() {
        List<ItemStack> l = new ArrayList<>();
        l.add(make(Material.FISHING_ROD, "Orbital Strike Cannon", NamedTextColor.DARK_RED, "orbital_rod", true,
                "Lance o anzol no alvo.", "Chuva de TNT e raios com veneno."));
        l.add(make(Material.BREEZE_ROD, "Cajado de Congelamento", NamedTextColor.AQUA, "freeze_staff", false,
                "Clique direito: congela tudo por perto."));
        l.add(make(Material.BLAZE_ROD, "Cajado do Raio", NamedTextColor.YELLOW, "lightning_staff", false,
                "Clique direito: raio onde voce olha."));
        l.add(make(Material.COMPASS, "Bussola de Teleporte", NamedTextColor.GREEN, "tp_compass", false,
                "Clique direito: teleporta para onde olha.", "Agachado: vai ate o jogador mais proximo."));
        l.add(make(Material.BOOK, "Livro de Comandos", NamedTextColor.LIGHT_PURPLE, "cmd_book", false,
                "Clique direito: liga/desliga modo admin", "(voo, invisibilidade, vida cheia)."));
        l.add(make(Material.ENDER_CHEST, "Mochila Infinita", NamedTextColor.DARK_PURPLE, "backpack", false,
                "Clique direito: abre seu bau do Ender."));
        l.add(make(Material.FIRE_CHARGE, "Varinha de Bola de Fogo", NamedTextColor.GOLD, "fire_wand", false,
                "Clique direito: lanca uma bola de fogo."));
        l.add(make(Material.WITHER_SKELETON_SKULL, "Varinha Wither", NamedTextColor.DARK_GRAY, "wither_wand", false,
                "Clique direito: lanca uma caveira do Wither."));
        return l;
    }

    /** Lista usada pelo X-Ray / drops: itens raros que a Vara Tesouro pesca. */
    public static List<ItemStack> fishLoot() {
        return Arrays.asList(
                new ItemStack(Material.NETHERITE_INGOT, 8), new ItemStack(Material.ENCHANTED_GOLDEN_APPLE, 4),
                new ItemStack(Material.TOTEM_OF_UNDYING), new ItemStack(Material.NETHER_STAR, 2),
                new ItemStack(Material.ELYTRA), new ItemStack(Material.BEACON),
                new ItemStack(Material.DIAMOND_BLOCK, 16), new ItemStack(Material.TRIDENT),
                new ItemStack(Material.HEART_OF_THE_SEA), new ItemStack(Material.DRAGON_EGG),
                new ItemStack(Material.NETHERITE_BLOCK, 4), godBook());
    }
}
