package com.example.regulus;

import com.example.customskill.CustomSkillPlugin;
import com.example.customskill.managers.CooldownManager;
import com.example.customskill.managers.CooldownManager.Skill;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import io.papermc.paper.event.player.PrePlayerAttackEntityEvent;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.components.CustomModelDataComponent;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** 레굴루스 아이템 입력 처리 (우클릭 1스킬, 쉬프트+우클릭 2스킬, 쉬프트+좌클릭 최종술식) */
public class RegulusListener implements Listener {

    public static final String ITEM_MODEL_STRING = "regulus";

    private final CustomSkillPlugin plugin;
    private final Map<UUID, Integer> lastClick = new HashMap<>();

    public RegulusListener(CustomSkillPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onInteract(PlayerInteractEvent e) {
        if (e.getHand() == EquipmentSlot.HAND && e.getAction().isRightClick()
                && isRegulusItem(e.getPlayer().getInventory().getItemInMainHand())) {
            e.setCancelled(true);
            cast(e.getPlayer());
        }
    }

    @EventHandler
    public void onInteractEntity(PlayerInteractEntityEvent e) {
        if (e.getHand() == EquipmentSlot.HAND
                && isRegulusItem(e.getPlayer().getInventory().getItemInMainHand())) {
            e.setCancelled(true);
            cast(e.getPlayer());
        }
    }

    /** 최종술식 도중 나가도 멈춘 상태로 저장되지 않게 */
    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        RegulusSkill3.release(e.getPlayer());
    }

    /** 쉬프트+좌클릭 (허공, 블록) */
    @EventHandler
    public void onLeftClick(PlayerInteractEvent e) {
        if (e.getAction().isLeftClick() && isUltimateInput(e.getPlayer())) {
            e.setCancelled(true);
            castUltimate(e.getPlayer());
        }
    }

    /** 쉬프트+좌클릭 (대상). 스킬 데미지로는 발생하지 않는 이벤트 */
    @EventHandler
    public void onAttack(PrePlayerAttackEntityEvent e) {
        if (isUltimateInput(e.getPlayer())) {
            e.setCancelled(true);
            castUltimate(e.getPlayer());
        }
    }

    private static boolean isUltimateInput(Player player) {
        return player.isSneaking() && isRegulusItem(player.getInventory().getItemInMainHand());
    }

    private void castUltimate(Player player) {
        if (isRepeatedClick(player))
            return;
        CooldownManager cdm = plugin.getCooldownManager();
        if (cdm.isOnCooldown(player, Skill.REGULUS_ULTIMATE)) {
            player.sendMessage(Component.text("최종술식 쿨타임: ").color(NamedTextColor.RED)
                    .append(Component.text(String.format("%.1f초", cdm.getRemaining(player, Skill.REGULUS_ULTIMATE)))
                            .color(NamedTextColor.YELLOW)));
            return;
        }
        RegulusSkill3.cast(player, plugin);
        cdm.setCooldown(player, Skill.REGULUS_ULTIMATE, CooldownManager.REGULUS_ULTIMATE_CD);
    }

    /** 클릭 한 번에 이벤트가 두 번 오는 경우 */
    private boolean isRepeatedClick(Player player) {
        int now = Bukkit.getCurrentTick();
        Integer last = lastClick.put(player.getUniqueId(), now);
        return last != null && now - last <= 2;
    }

    private void cast(Player player) {
        if (isRepeatedClick(player))
            return;

        boolean second = player.isSneaking();
        Skill skill = second ? Skill.REGULUS_2 : Skill.REGULUS_1;
        CooldownManager cdm = plugin.getCooldownManager();
        if (cdm.isOnCooldown(player, skill)) {
            player.sendMessage(Component.text((second ? "2" : "1") + "스킬 쿨타임: ").color(NamedTextColor.RED)
                    .append(Component.text(String.format("%.1f초", cdm.getRemaining(player, skill)))
                            .color(NamedTextColor.YELLOW)));
            return;
        }
        if (second) {
            RegulusSkill2.cast(player, plugin);
            cdm.setCooldown(player, Skill.REGULUS_2, CooldownManager.REGULUS_2_CD);
            return;
        }
        if (RegulusSkill1.cast(player, plugin))
            cdm.setCooldown(player, Skill.REGULUS_1, CooldownManager.REGULUS_1_CD);
        else
            player.sendMessage(Component.text("바라보는 대상이 없습니다.").color(NamedTextColor.GRAY));
    }

    public static ItemStack makeItem() {
        ItemStack item = new ItemStack(Material.DIAMOND_SWORD);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(Component.text("레코드판").color(NamedTextColor.GOLD));
        CustomModelDataComponent cmd = meta.getCustomModelDataComponent();
        cmd.setStrings(List.of(ITEM_MODEL_STRING));
        meta.setCustomModelDataComponent(cmd);
        item.setItemMeta(meta);
        return item;
    }

    public static boolean isRegulusItem(ItemStack item) {
        return item.hasItemMeta() && item.getItemMeta().getCustomModelDataComponent()
                .getStrings().contains(ITEM_MODEL_STRING);
    }
}
