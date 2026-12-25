package com.example.regulus;

import com.example.customskill.CustomSkillPlugin;
import com.ticxo.modelengine.api.ModelEngineAPI;
import com.ticxo.modelengine.api.model.ActiveModel;
import com.ticxo.modelengine.api.model.ModeledEntity;
import com.ticxo.modelengine.api.nms.entity.wrapper.BodyRotationController;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.util.HashSet;
import java.util.Set;

/** 레굴루스 1스킬 (귀를 즐겁게): 대상 머리 위 물결에서 음표가 떨어지며 5타 */
public final class RegulusSkill1 {

    private static final double RANGE = 10.0;
    // 1타 ~ 5타 데미지
    private static final double[] DAMAGE = { 1.5, 1.5, 1.5, 1.5, 1.5 };
    // 각 타격이 들어가는 틱 (4타, 5타는 마지막 음표가 닿을 때)
    private static final long[] DAMAGE_TICKS = { 27, 34, 40, 51, 72 };

    // 음표가 바닥에 닿는 틱: 1타, 2타, 3타, 4타(3개), 5타(6개)
    private static final long[] NOTE_TICKS = { 27, 34, 40, 47, 49, 51, 60, 62, 66, 68, 70, 72 };
    // 노트블록 음(0~24). 2타는 1타보다 한 음 낮게, 3타는 다시 한 음 높게, 5타는 3번째만 낮아짐
    private static final int[] NOTE_KEYS = { 7, 5, 7, 9, 11, 12, 14, 19, 16, 21, 23, 24 };

    private static final String MODEL = "musicnote";
    private static final String ANIMATION = "animation.s1_head_hit";
    private static final long LENGTH = 92L; // 4.55초
    private static final double HEIGHT = 0.9; // 머리 위 높이
    // 모델 중심이 원점에서 벗어난 만큼 보정 (음표가 떨어지는 x 28.2px, z -12px)
    private static final double OFFSET_SIDE = 28.2 / 16.0;
    private static final double OFFSET_BACK = 12.0 / 16.0;

    private static final Set<ArmorStand> HOLDERS = new HashSet<>();

    private RegulusSkill1() {
    }

    /** @return 바라보는 대상이 있어서 스킬이 나갔으면 true */
    public static boolean cast(Player player, CustomSkillPlugin plugin) {
        RayTraceResult hit = player.getWorld().rayTrace(player.getEyeLocation(),
                player.getEyeLocation().getDirection(), RANGE,
                org.bukkit.FluidCollisionMode.NEVER, true, 0.3,
                e -> e instanceof LivingEntity && !(e instanceof ArmorStand) && !e.equals(player));
        if (hit == null || !(hit.getHitEntity() instanceof LivingEntity target))
            return false;

        float yaw = player.getLocation().getYaw();
        ArmorStand holder = target.getWorld().spawn(holderLocation(target, yaw), ArmorStand.class, as -> {
            as.setInvisible(true);
            as.setGravity(false);
            as.setMarker(true);
            as.setInvulnerable(true);
            as.setPersistent(false);
            as.setBodyYaw(yaw);
        });
        HOLDERS.add(holder);

        try {
            ModeledEntity modeled = ModelEngineAPI.createModeledEntity(holder);
            // 처음에 비스듬히 나왔다가 돌아가지 않도록 몸 방향을 시전자 방향에 고정
            BodyRotationController rotation = modeled.getBase().getBodyRotationController();
            rotation.setMaxBodyAngle(0f);
            rotation.setMinBodyAngle(0f);
            rotation.setYHeadRot(yaw);
            rotation.setYBodyRot(yaw);
            modeled.setYHeadRotImmediately(yaw);
            modeled.setYBodyRotImmediately(yaw);
            ActiveModel active = ModelEngineAPI.createActiveModel(MODEL);
            modeled.addModel(active, true);
            active.getAnimationHandler().playAnimation(ANIMATION, 0.0, 0.0, 1.0, true);
        } catch (Exception ex) {
            // 모델이 없어도 소리와 데미지는 계속 진행
            plugin.getLogger().warning("음표 모델 소환 실패: " + ex.getMessage());
        }

        new BukkitRunnable() {
            long tick = 0;
            int note = 0;
            int hitIndex = 0;

            @Override
            public void run() {
                if (tick >= LENGTH || holder.isDead()) {
                    HOLDERS.remove(holder);
                    holder.remove();
                    cancel();
                    return;
                }
                boolean alive = target.isValid() && !target.isDead()
                        && target.getWorld().equals(holder.getWorld());
                if (alive)
                    holder.teleport(holderLocation(target, yaw));

                if (note < NOTE_TICKS.length && tick == NOTE_TICKS[note]) {
                    float pitch = (float) Math.pow(2.0, (NOTE_KEYS[note] - 12) / 12.0);
                    holder.getWorld().playSound(holder.getLocation(),
                            Sound.BLOCK_NOTE_BLOCK_HARP, SoundCategory.PLAYERS, 1.5f, pitch);
                    note++;
                }
                if (hitIndex < DAMAGE_TICKS.length && tick == DAMAGE_TICKS[hitIndex]) {
                    if (alive && player.isOnline()) {
                        Vector velocity = target.getVelocity();
                        target.setNoDamageTicks(0);
                        target.damage(DAMAGE[hitIndex], player);
                        target.setVelocity(velocity); // 연타 중 밀려나지 않게
                    }
                    hitIndex++;
                }
                tick++;
            }
        }.runTaskTimer(plugin, 0L, 1L);
        return true;
    }

    /** 플러그인이 꺼질 때 남은 모델 정리 */
    public static void removeAll() {
        HOLDERS.forEach(ArmorStand::remove);
        HOLDERS.clear();
    }

    /** 시전자가 봤을 때 물결 가운데가 대상 머리 위에 오는 위치 */
    private static Location holderLocation(LivingEntity target, float yaw) {
        double rad = Math.toRadians(yaw);
        Vector forward = new Vector(-Math.sin(rad), 0, Math.cos(rad));
        Vector right = new Vector(-Math.cos(rad), 0, -Math.sin(rad));
        Location loc = target.getLocation().add(0, target.getHeight() + HEIGHT, 0);
        loc.subtract(right.multiply(OFFSET_SIDE));
        loc.subtract(forward.multiply(OFFSET_BACK));
        loc.setYaw(yaw);
        loc.setPitch(0f);
        return loc;
    }
}
