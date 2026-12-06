package com.admkit;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.List;
import java.util.function.Supplier;

/** Menu /adm com abas e botao de passar pagina. */
public class AdmMenu implements InventoryHolder {

    public static final int PAGE_SIZE = 36;
    public static final int SLOT_PREV = 45;
    public static final int SLOT_XRAY = 49;
    public static final int SLOT_NEXT = 53;
    /** Slots 36..44 = abas. */
    public static final int FIRST_TAB_SLOT = 36;

    public enum Tab {
        ARMAS("Armas", Material.NETHERITE_SWORD, Items::weapons),
        ARMADURAS("Armaduras", Material.NETHERITE_CHESTPLATE, Items::armor),
        FERRAMENTAS("Ferramentas", Material.NETHERITE_PICKAXE, Items::tools),
        RAROS("Raros e Pocoes", Material.ENCHANTED_GOLDEN_APPLE, Items::rares),
        OVOS("Ovos de Spawn", Material.CREEPER_SPAWN_EGG, Items::eggs),
        ESPECIAIS("Especiais", Material.NETHER_STAR, Items::specials),
        ESTILO("Moldes e Estilo", Material.RED_BANNER, Items::style),
        UTILIDADES("Utilidades", Material.CHEST, Items::utilities);

        public final String label;
        public final Material icon;
        private final Supplier<List<ItemStack>> supplier;

        Tab(String label, Material icon, Supplier<List<ItemStack>> supplier) {
            this.label = label;
            this.icon = icon;
            this.supplier = supplier;
        }

        public List<ItemStack> items() {
            return supplier.get();
        }
    }

    private final Tab tab;
    private final int page;
    private final List<ItemStack> items;
    private Inventory inventory;

    private AdmMenu(Tab tab, int page) {
        this.tab = tab;
        this.items = tab.items();
        int pages = pageCount();
        this.page = Math.max(0, Math.min(page, pages - 1));
    }

    public Tab tab() {
        return tab;
    }

    public int page() {
        return page;
    }

    public int pageCount() {
        return Math.max(1, (items.size() + PAGE_SIZE - 1) / PAGE_SIZE);
    }

    /** Item correspondente a um slot da area de itens (ou null). */
    public ItemStack itemAt(int slot) {
        int idx = page * PAGE_SIZE + slot;
        if (slot < 0 || slot >= PAGE_SIZE || idx >= items.size()) return null;
        return items.get(idx).clone();
    }

    public static void open(Player player, Tab tab, int page, boolean xrayOn) {
        AdmMenu menu = new AdmMenu(tab, page);
        Component title = Component.text("AdmKit » " + tab.label + " (" + (menu.page + 1) + "/"
                + menu.pageCount() + ")", NamedTextColor.DARK_RED);
        Inventory inv = Bukkit.createInventory(menu, 54, title);
        menu.inventory = inv;

        int start = menu.page * PAGE_SIZE;
        for (int i = 0; i < PAGE_SIZE && start + i < menu.items.size(); i++) {
            inv.setItem(i, menu.items.get(start + i).clone());
        }

        ItemStack filler = button(Material.BLACK_STAINED_GLASS_PANE, " ", NamedTextColor.BLACK, false);
        for (int i = PAGE_SIZE; i < 54; i++) inv.setItem(i, filler);

        inv.setItem(SLOT_PREV, button(Material.ARROW, "« Pagina anterior", NamedTextColor.YELLOW, false));
        inv.setItem(SLOT_NEXT, button(Material.ARROW, "Proxima pagina »", NamedTextColor.YELLOW, false));
        Tab[] tabs = Tab.values();
        for (int i = 0; i < tabs.length; i++) {
            inv.setItem(FIRST_TAB_SLOT + i, button(tabs[i].icon, tabs[i].label, NamedTextColor.GOLD, tabs[i] == tab));
        }
        inv.setItem(SLOT_XRAY, button(xrayOn ? Material.ENDER_EYE : Material.ENDER_PEARL,
                "X-Ray: " + (xrayOn ? "LIGADO" : "DESLIGADO"),
                xrayOn ? NamedTextColor.GREEN : NamedTextColor.RED, xrayOn));
        player.openInventory(inv);
    }

    private static ItemStack button(Material mat, String text, NamedTextColor color, boolean glow) {
        ItemStack item = new ItemStack(mat);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(Component.text(text, color)
                .decoration(TextDecoration.ITALIC, false)
                .decoration(TextDecoration.BOLD, true));
        if (glow) meta.setEnchantmentGlintOverride(true);
        item.setItemMeta(meta);
        return item;
    }

    @Override
    public Inventory getInventory() {
        return inventory;
    }
}
