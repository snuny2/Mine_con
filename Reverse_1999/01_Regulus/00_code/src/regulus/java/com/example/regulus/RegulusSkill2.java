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
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;

import java.util.HashSet;
import java.util.Set;

/** 레굴루스 2스킬 (눈을 밝게): 사과가 에너지를 모아 앞으로 퍼지는 빔을 발사, 1타 */
public final class RegulusSkill2 {

    private static final double DAMAGE = 7.0;
    private static final double RANGE = 10.0; // 빔 길이
    private static final double END_RADIUS = 2.0; // 빔 끝부분 반지름
    private static final double HIT_MARGIN = 0.5;

    private static final String MODEL = "applebeam";
    private static final String ANIMATION = "animation.s2_beam";
    private static final long FIRE_TICK = 36L; // 1.8초 발사, 이때부터 방향 고정
    private static final long HIT_TICK = 43L; // 2.15초 빔이 다 퍼졌을 때
    private static final long LENGTH = 64L; // 3.15초

    private static final double FORWARD = 1.8; // 시전자 앞 거리
    private static final double HEIGHT = 0.8; // 모델 바닥 높이
    private static final double BEAM_HEIGHT = 6.0 / 16.0; // 모델 안에서 빔 중심 높이

    private static final Set<ArmorStand> HOLDERS = new HashSet<>();

    private RegulusSkill2() {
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
            face(modeled, start.getYaw());
            ActiveModel active = ModelEngineAPI.createActiveModel(MODEL);
            // 어두운 곳에서도 빔이 밝게 보이도록
            active.setBlockLight(15);
            active.setSkyLight(15);
            modeled.addModel(active, true);
            active.getAnimationHandler().playAnimation(ANIMATION, 0.0, 0.0, 1.0, true);
        } catch (Exception ex) {
            plugin.getLogger().warning("사과 빔 모델 소환 실패: " + ex.getMessage());
        }

        ModeledEntity model = modeled;
        new BukkitRunnable() {
            long tick = 0;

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
                // 모으는 동안은 시전자를 따라다니고, 발사하면 그 자리에 고정
                if (tick <= FIRE_TICK) {
                    Location loc = holderLocation(player);
                    holder.teleport(loc);
                    if (model != null)
                        face(model, loc.getYaw());
                }
                if (tick == HIT_TICK)
                    hit(player, holder);
                tick++;
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    /** 앞으로 갈수록 넓어지는 원뿔 안의 대상에게 데미지 */
    private static void hit(Player player, ArmorStand holder) {
        Location origin = holder.getLocation().add(0, BEAM_HEIGHT, 0);
        Vector forward = forward(origin.getYaw());
        for (LivingEntity target : origin.getWorld().getNearbyLivingEntities(origin, RANGE + 1.0)) {
            if (target.equals(player) || target instanceof ArmorStand)
                continue;
            Vector to = target.getLocation().toVector().subtract(origin.toVector());
            // 빔 높이에서 대상 몸의 가장 가까운 지점 기준
            to.setY(Math.max(to.getY(), Math.min(0.0, to.getY() + target.getHeight())));
            double distance = to.dot(forward);
            if (distance < 0 || distance > RANGE)
                continue;
            double radius = END_RADIUS * distance / RANGE + HIT_MARGIN;
            if (to.subtract(forward.clone().multiply(distance)).length() > radius
                    || !player.hasLineOfSight(target))
                continue;
            target.setNoDamageTicks(0);
            target.damage(DAMAGE, player);
        }
    }

    /** 플러그인이 꺼질 때 남은 모델 정리 */
    public static void removeAll() {
        HOLDERS.forEach(ArmorStand::remove);
        HOLDERS.clear();
    }

    private static void face(ModeledEntity modeled, float yaw) {
        BodyRotationController rotation = modeled.getBase().getBodyRotationController();
        rotation.setYHeadRot(yaw);
        rotation.setYBodyRot(yaw);
        modeled.setYHeadRotImmediately(yaw);
        modeled.setYBodyRotImmediately(yaw);
    }

    private static Vector forward(float yaw) {
        double rad = Math.toRadians(yaw);
        return new Vector(-Math.sin(rad), 0, Math.cos(rad));
    }

    private static Location holderLocation(Player player) {
        Location loc = player.getLocation();
        loc.setPitch(0f);
        return loc.add(forward(loc.getYaw()).multiply(FORWARD)).add(0, HEIGHT, 0);
    }
}
