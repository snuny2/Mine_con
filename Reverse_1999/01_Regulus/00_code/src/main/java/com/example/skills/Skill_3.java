package com.example.customskill.skills;

import com.example.customskill.CustomSkillPlugin;
import com.example.customskill.managers.CooldownManager;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.*;
import org.bukkit.entity.*;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.components.CustomModelDataComponent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

import java.util.List;

import com.ticxo.modelengine.api.ModelEngineAPI;
import com.ticxo.modelengine.api.model.ActiveModel;
import com.ticxo.modelengine.api.model.ModeledEntity;

public class Skill_3 {

    private static final double RANGE = 7.0;
    private static final double DAMAGE = 7.0;
    private static final int WEAKNESS_SEC = 3;
    private static final double SPEED = 0.5;

    // ── 피격 대상 머리 위 음표 연출 (MusicNote.bbmodel) ──
    private static final String NOTE_MODEL = "musicnote";
    private static final String NOTE_ANIMATION = "animation.s1_head_hit";
    private static final String NOTE_HOLDER_TAG = "regulus_note_holder";
    private static final long NOTE_LENGTH = 92L; // 4.55초
    private static final double NOTE_HEIGHT = 0.9; // 머리 위 높이
    // 모델 중심이 원점에서 벗어난 만큼 보정 (x 28.6px, z -12px)
    private static final double NOTE_OFFSET_SIDE = 28.6 / 16.0;
    private static final double NOTE_OFFSET_BACK = 12.0 / 16.0;

    // 음표가 바닥에 닿는 틱: 1타, 2타, 3타, 4타(3개), 5타(6개)
    private static final long[] NOTE_TICKS = { 37, 44, 50, 57, 59, 61, 70, 72, 76, 78, 80, 82 };
    // 노트블록 음(0~24), 전부 다른 음이고 마지막이 가장 높은 음
    private static final int[] NOTE_KEYS = { 0, 4, 7, 9, 11, 12, 14, 16, 19, 21, 23, 24 };

    public static void fire(Player player, CustomSkillPlugin plugin) {
        // 투사체 2개가 모두 맞아도 음표 연출은 한 번만
        final boolean[] notePlayed = { false };
        fireProjectile(player, plugin, CustomSkillPlugin.PROJ_1_MODEL, 1, notePlayed, () -> new BukkitRunnable() {
            @Override
            public void run() {
                fireProjectile(player, plugin, CustomSkillPlugin.PROJ_2_MODEL, 2, notePlayed, () -> applyCooldown(player, plugin));
            }
        }.runTaskLater(plugin, 2L));
    }

    private static void fireProjectile(Player player, CustomSkillPlugin plugin,
            String modelString, int projNum, boolean[] notePlayed,
            Runnable onComplete) {
        player.playSound(player.getLocation(), Sound.ENTITY_ARROW_SHOOT, 1f, 0.8f);

        Location eyeLoc = player.getEyeLocation();
        Vector dir = eyeLoc.getDirection().normalize();

        // ItemDisplay 사용 - 정확히 눈높이에서 시작, 파티클 없음
        Location spawnLoc = eyeLoc.clone();
        spawnLoc.setPitch(0f);
        ItemDisplay proj = eyeLoc.getWorld().spawn(eyeLoc, ItemDisplay.class, d -> {
            d.setBillboard(Display.Billboard.FIXED);
            d.setTransformation(new Transformation(
                    new Vector3f(0, 0, 0),
                    new AxisAngle4f(0, 0, 1, 0),
                    new Vector3f(2f, 1f, 0.5f),
                    new AxisAngle4f(0, 0, 1, 0)));
            ItemStack item = new ItemStack(Material.DIAMOND_SWORD);
            ItemMeta meta = item.getItemMeta();
            CustomModelDataComponent cmd = meta.getCustomModelDataComponent();
            cmd.setStrings(List.of(modelString));
            meta.setCustomModelDataComponent(cmd);
            item.setItemMeta(meta);
            d.setItemStack(item);
        });

        final boolean[] done = { false };

        new BukkitRunnable() {
            double traveled = 0;

            @Override
            public void run() {
                if (traveled >= RANGE || proj.isDead()) {
                    proj.remove();
                    cancel();
                    if (!done[0]) {
                        done[0] = true;
                        onComplete.run();
                    }
                    return;
                }

                // 정확히 눈높이 직선으로 이동
                Location pos = eyeLoc.clone().add(dir.clone().multiply(traveled));
                proj.teleport(pos);

                // 충돌 검사
                for (Entity entity : eyeLoc.getWorld()
                        .getNearbyEntities(pos, 0.8, 0.8, 0.8)) {
                    if (!(entity instanceof LivingEntity))
                        continue;
                    if (entity.equals(player))
                        continue;
                    if (entity instanceof ItemDisplay)
                        continue;
                    if (entity.getScoreboardTags().contains(NOTE_HOLDER_TAG))
                        continue; // 음표 모델 홀더 제외

                    LivingEntity target = (LivingEntity) entity;
                    target.setNoDamageTicks(0);
                    target.damage(DAMAGE, player);
                    target.addPotionEffect(new PotionEffect(
                            PotionEffectType.WEAKNESS,
                            WEAKNESS_SEC * 20, 0, false, true, true));

                    target.getWorld().spawnParticle(
                            Particle.POOF, target.getLocation().add(0, 1, 0),
                            15, 0.3, 0.3, 0.3, 0.1);
                    target.getWorld().playSound(
                            target.getLocation(), Sound.ENTITY_PLAYER_HURT, 1f, 1f);

                    player.sendMessage(
                            Component.text("💥 투사체" + projNum + " 데미지: ").color(NamedTextColor.GOLD)
                                    .append(Component.text(String.valueOf(DAMAGE)).color(NamedTextColor.RED))
                                    .append(Component.text(" → " + target.getName()
                                            + " (남은 체력: " + String.format("%.1f", target.getHealth()) + ")")
                                            .color(NamedTextColor.YELLOW)));

                    if (!notePlayed[0]) {
                        notePlayed[0] = true;
                        playNotes(player, target, plugin);
                    }

                    proj.remove();
                    cancel();
                    if (!done[0]) {
                        done[0] = true;
                        onComplete.run();
                    }
                    return;
                }
                traveled += SPEED;
            }
        }.runTaskTimer(plugin, 0L, 1L);

        new BukkitRunnable() {
            @Override
            public void run() {
                if (!proj.isDead())
                    proj.remove();
                if (!done[0]) {
                    done[0] = true;
                    onComplete.run();
                }
            }
        }.runTaskLater(plugin, (long) (RANGE / SPEED) + 2L);
    }

    /** 대상 머리 위에 음표 모델을 띄우고, 음표가 떨어질 때마다 다른 음을 재생한다. */
    private static void playNotes(Player player, LivingEntity target, CustomSkillPlugin plugin) {
        final float yaw = player.getLocation().getYaw();
        final ArmorStand holder = target.getWorld().spawn(noteLocation(target, yaw), ArmorStand.class, as -> {
            as.setInvisible(true);
            as.setGravity(false);
            as.setMarker(true);
            as.setInvulnerable(true);
            as.setPersistent(false);
            as.addScoreboardTag(NOTE_HOLDER_TAG);
        });

        try {
            ModeledEntity modeled = ModelEngineAPI.createModeledEntity(holder);
            ActiveModel active = ModelEngineAPI.createActiveModel(NOTE_MODEL);
            modeled.addModel(active, true);
            active.getAnimationHandler().playAnimation(NOTE_ANIMATION, 0.0, 0.0, 1.0, true);
        } catch (Exception ex) {
            // 모델이 없어도 소리는 계속 진행
            plugin.getLogger().warning("음표 모델 소환 실패: " + ex.getMessage());
        }

        new BukkitRunnable() {
            long tick = 0;
            int next = 0;

            @Override
            public void run() {
                if (tick >= NOTE_LENGTH || holder.isDead()) {
                    holder.remove();
                    cancel();
                    return;
                }
                // 대상이 죽으면 마지막 위치에 그대로 둔다
                if (target.isValid() && target.getWorld().equals(holder.getWorld()))
                    holder.teleport(noteLocation(target, yaw));

                if (next < NOTE_TICKS.length && tick == NOTE_TICKS[next]) {
                    float pitch = (float) Math.pow(2.0, (NOTE_KEYS[next] - 12) / 12.0);
                    holder.getWorld().playSound(holder.getLocation(),
                            Sound.BLOCK_NOTE_BLOCK_HARP, SoundCategory.PLAYERS, 1.5f, pitch);
                    next++;
                }
                tick++;
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    /** 시전자가 봤을 때 물결 가운데가 대상 머리 위에 오는 홀더 위치 */
    private static Location noteLocation(LivingEntity target, float yaw) {
        double rad = Math.toRadians(yaw);
        Vector forward = new Vector(-Math.sin(rad), 0, Math.cos(rad));
        Vector right = new Vector(-Math.cos(rad), 0, -Math.sin(rad));
        Location loc = target.getLocation().add(0, target.getHeight() + NOTE_HEIGHT, 0);
        loc.subtract(right.multiply(NOTE_OFFSET_SIDE));
        loc.subtract(forward.multiply(NOTE_OFFSET_BACK));
        loc.setYaw(yaw);
        loc.setPitch(0f);
        return loc;
    }

    private static void applyCooldown(Player player, CustomSkillPlugin plugin) {
        plugin.getCooldownManager().setCooldown(
                player, CooldownManager.Skill.GAUGE, CooldownManager.GAUGE_CD);
    }
}
