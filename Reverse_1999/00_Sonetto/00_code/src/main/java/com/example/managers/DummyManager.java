package com.example.customskill.managers;

import com.destroystokyo.paper.event.entity.EntityRemoveFromWorldEvent;
import com.example.customskill.CustomSkillPlugin;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Location;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Display;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.entity.Villager;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** 데미지 테스트용 더미 소환/제거 + 머리 위 체력 표시 */
public class DummyManager implements Listener {

    public static final double DEFAULT_HEALTH = 100.0;
    public static final double MAX_HEALTH = 1024.0; // 마인크래프트 최대 체력 한도

    private static final int BAR_LENGTH = 20;
    private static final double SPAWN_DISTANCE = 3.0;

    private static class Dummy {
        final LivingEntity entity;
        final TextDisplay label;
        double lastDamage = 0;
        double totalDamage = 0;

        Dummy(LivingEntity entity, TextDisplay label) {
            this.entity = entity;
            this.label = label;
        }
    }

    private final CustomSkillPlugin plugin;
    private final Map<UUID, Dummy> dummies = new HashMap<>();

    public DummyManager(CustomSkillPlugin plugin) {
        this.plugin = plugin;
    }

    public void spawn(Player player, double maxHealth) {
        Location loc = findSpawnLocation(player);

        // ArmorStand는 Skill_1 타격 대상에서 제외되고, 좀비류는 기본 방어력이 있어서 주민 사용
        Villager entity = loc.getWorld().spawn(loc, Villager.class, v -> {
            v.setAdult();
            v.setProfession(Villager.Profession.NITWIT); // 우클릭 거래창 방지
            v.setAI(false);
            v.setSilent(true);
            v.setCanPickupItems(false);
            v.setPersistent(false); // 월드에 저장하지 않음 (재시작 후 잔여물 방지)
            v.customName(Component.text("더미"));
            setAttribute(v, Attribute.MAX_HEALTH, maxHealth);
            setAttribute(v, Attribute.ARMOR, 0);
            v.setHealth(maxHealth);
        });

        TextDisplay label = loc.getWorld().spawn(loc, TextDisplay.class, d -> {
            d.setBillboard(Display.Billboard.CENTER);
            d.setPersistent(false);
            d.setTransformation(new Transformation(
                    new Vector3f(0, 0.5f, 0),
                    new AxisAngle4f(0, 0, 1, 0),
                    new Vector3f(1, 1, 1),
                    new AxisAngle4f(0, 0, 1, 0)));
        });
        entity.addPassenger(label);

        Dummy dummy = new Dummy(entity, label);
        dummies.put(entity.getUniqueId(), dummy);
        updateLabel(dummy);
    }

    /** @return 제거한 더미 수 */
    public int removeAll() {
        List<Dummy> targets = new ArrayList<>(dummies.values());
        dummies.clear();
        for (Dummy dummy : targets) {
            dummy.label.remove();
            dummy.entity.remove();
        }
        return targets.size();
    }

    // ── 데미지 기록 (방어/버프 적용 후 최종 데미지) ────────
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent e) {
        Dummy dummy = dummies.get(e.getEntity().getUniqueId());
        if (dummy == null)
            return;
        dummy.lastDamage = e.getFinalDamage();
        dummy.totalDamage += e.getFinalDamage();
        // 체력은 이벤트가 끝난 뒤 깎이므로 다음 틱에 갱신
        plugin.getServer().getScheduler().runTask(plugin, () -> updateLabel(dummy));
    }

    // ── 체력이 0이 되면 죽지 않고 완전 회복 ────────────────
    @EventHandler(ignoreCancelled = true)
    public void onDeath(EntityDeathEvent e) {
        Dummy dummy = dummies.get(e.getEntity().getUniqueId());
        if (dummy == null)
            return;

        EntityDamageEvent last = e.getEntity().getLastDamageCause();
        if (last != null && (last.getCause() == DamageCause.KILL
                || last.getCause() == DamageCause.VOID)) {
            e.getDrops().clear();
            e.setDroppedExp(0);
            return; // /kill, 공허는 그대로 제거
        }

        e.setReviveHealth(maxHealth(dummy.entity));
        e.setCancelled(true);
    }

    // ── 사망/청크 언로드 등으로 더미가 사라지면 표시도 정리 ──
    @EventHandler
    public void onRemove(EntityRemoveFromWorldEvent e) {
        Dummy dummy = dummies.remove(e.getEntity().getUniqueId());
        if (dummy != null)
            plugin.getServer().getScheduler().runTask(plugin, dummy.label::remove);
    }

    private void updateLabel(Dummy dummy) {
        if (!dummy.entity.isValid() || !dummy.label.isValid())
            return;

        double max = maxHealth(dummy.entity);
        double health = dummy.entity.getHealth();
        double ratio = health / max;
        int filled = (int) Math.ceil(ratio * BAR_LENGTH);
        NamedTextColor color = ratio > 0.5 ? NamedTextColor.GREEN
                : ratio > 0.25 ? NamedTextColor.YELLOW : NamedTextColor.RED;

        dummy.label.text(Component.text()
                .append(Component.text(String.format("❤ %.1f / %.1f", health, max), color))
                .appendNewline()
                .append(Component.text("|".repeat(filled), color))
                .append(Component.text("|".repeat(BAR_LENGTH - filled), NamedTextColor.DARK_GRAY))
                .appendNewline()
                .append(Component.text(String.format("최근 %.1f  누적 %.1f",
                        dummy.lastDamage, dummy.totalDamage), NamedTextColor.GOLD))
                .build());
    }

    /** 플레이어 앞 3블록. 막혀 있으면 (질식 방지) 플레이어 위치 */
    private static Location findSpawnLocation(Player player) {
        Location base = player.getLocation();
        base.setPitch(0f);
        Vector forward = base.getDirection();
        Location front = base.clone().add(forward.clone().multiply(SPAWN_DISTANCE));
        boolean open = front.getBlock().isPassable()
                && front.clone().add(0, 1, 0).getBlock().isPassable();
        Location loc = open ? front : base;
        loc.setDirection(forward.multiply(-1)); // 플레이어를 바라보게
        return loc;
    }

    private static double maxHealth(LivingEntity entity) {
        return entity.getAttribute(Attribute.MAX_HEALTH).getValue();
    }

    private static void setAttribute(LivingEntity entity, Attribute attribute, double value) {
        AttributeInstance instance = entity.getAttribute(attribute);
        if (instance != null)
            instance.setBaseValue(value);
    }
}
