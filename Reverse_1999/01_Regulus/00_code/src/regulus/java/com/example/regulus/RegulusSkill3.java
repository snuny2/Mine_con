package com.example.regulus;

import com.example.customskill.CustomSkillPlugin;
import com.ticxo.modelengine.api.ModelEngineAPI;
import com.ticxo.modelengine.api.model.ActiveModel;
import com.ticxo.modelengine.api.model.ModeledEntity;
import com.ticxo.modelengine.api.nms.entity.wrapper.BodyRotationController;
import org.bukkit.Location;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.HashSet;
import java.util.Set;

/** 레굴루스 최종술식 (기쁨과 잠 못드는 밤): 디제잉 무대와 사과 5개의 빔으로 광역 5타, 끝나면 투명화 */
public final class RegulusSkill3 {

    // 1~4타 3, 5타 8 (총 20)
    private static final double[] DAMAGE = { 3, 3, 3, 3, 8 };
    private static final long[] HIT_TICKS = { 68, 72, 76, 80, 90 };
    private static final double AREA_FORWARD = 6.0; // 빔이 모이는 곳까지 거리
    private static final double AREA_RADIUS = 4.0;
    private static final double AREA_HEIGHT = 3.0;

    private static final String MODEL = "djstage";
    private static final String ANIMATION = "animation.s3_dj";
    private static final long STAGE_TICK = 29L; // 빛을 쏠 때부터 무대 자리 고정
    private static final long INVISIBLE_TICK = 94L; // 컨트롤러가 다 사라진 뒤
    private static final int INVISIBLE_DURATION = 60; // 3초
    private static final long LENGTH = 103L; // 5.1초

    private static final Set<ArmorStand> HOLDERS = new HashSet<>();

    private RegulusSkill3() {
    }

    public static void cast(Player player, CustomSkillPlugin plugin) {
        Location start = holderLocation(player);
        ArmorStand holder = player.getWorld().spawn(start, ArmorStand.class, as -> {
            as.setInvisible(true);
            as.setGravity(false);
            as.setMarker(true);
            as.setInvulnerable(true);
            as.setPersistent(false);
            as.setBodyYaw(start.getYaw());
        });
        HOLDERS.add(holder);

        ModeledEntity modeled = null;
        try {
            modeled = ModelEngineAPI.createModeledEntity(holder);
            BodyRotationController rotation = modeled.getBase().getBodyRotationController();
            rotation.setMaxBodyAngle(0f);
            rotation.setMinBodyAngle(0f);
            RegulusSkill2.face(modeled, start.getYaw());
            ActiveModel active = ModelEngineAPI.createActiveModel(MODEL);
            active.setBlockLight(15);
            active.setSkyLight(15);
            modeled.addModel(active, true);
            active.getAnimationHandler().playAnimation(ANIMATION, 0.0, 0.0, 1.0, true);
        } catch (Exception ex) {
            plugin.getLogger().warning("디제이 무대 모델 소환 실패: " + ex.getMessage());
        }

        ModeledEntity model = modeled;
        new BukkitRunnable() {
            long tick = 0;
            int hitIndex = 0;

            @Override
            public void run() {
                boolean casterGone = !player.isOnline() || player.isDead()
                        || !player.getWorld().equals(holder.getWorld());
                if (tick >= LENGTH || holder.isDead() || casterGone) {
                    HOLDERS.remove(holder);
                    holder.remove();
                    cancel();
                    return;
                }
                // 사과가 도는 동안은 시전자를 따라다니고, 이후 무대는 그 자리에 고정
                if (tick <= STAGE_TICK) {
                    Location loc = holderLocation(player);
                    holder.teleport(loc);
                    if (model != null)
                        RegulusSkill2.face(model, loc.getYaw());
                }
                if (hitIndex < HIT_TICKS.length && tick == HIT_TICKS[hitIndex])
                    hit(player, holder, DAMAGE[hitIndex++]);
                if (tick == INVISIBLE_TICK)
                    player.addPotionEffect(new PotionEffect(PotionEffectType.INVISIBILITY,
                            INVISIBLE_DURATION, 0, false, false, true));
                tick++;
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    private static void hit(Player player, ArmorStand holder, double damage) {
        Location center = holder.getLocation();
        center.add(RegulusSkill2.forward(center.getYaw()).multiply(AREA_FORWARD));
        for (LivingEntity target : center.getWorld().getNearbyLivingEntities(center, AREA_RADIUS, AREA_HEIGHT)) {
            if (target.equals(player) || target instanceof ArmorStand)
                continue;
            double dx = target.getX() - center.getX();
            double dz = target.getZ() - center.getZ();
            if (dx * dx + dz * dz > AREA_RADIUS * AREA_RADIUS || !player.hasLineOfSight(target))
                continue;
            var velocity = target.getVelocity();
            target.setNoDamageTicks(0);
            target.damage(damage, player);
            target.setVelocity(velocity); // 연타 중 범위 밖으로 밀려나지 않게
        }
    }

    /** 플러그인이 꺼질 때 남은 모델 정리 */
    public static void removeAll() {
        HOLDERS.forEach(ArmorStand::remove);
        HOLDERS.clear();
    }

    private static Location holderLocation(Player player) {
        Location loc = player.getLocation();
        loc.setPitch(0f);
        return loc;
    }
}
