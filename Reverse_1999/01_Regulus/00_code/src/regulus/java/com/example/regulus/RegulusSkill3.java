package com.example.regulus;

import com.example.customskill.CustomSkillPlugin;
import com.ticxo.modelengine.api.ModelEngineAPI;
import com.ticxo.modelengine.api.model.ActiveModel;
import com.ticxo.modelengine.api.model.ModeledEntity;
import com.ticxo.modelengine.api.nms.entity.wrapper.BodyRotationController;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** 레굴루스 최종술식 (기쁨과 잠 못드는 밤): 디제잉 무대와 사과 5개의 빔으로 광역 5타, 끝나면 투명화 */
public final class RegulusSkill3 {

    // 1~4타 3, 5타 8 (총 20)
    private static final double[] DAMAGE = { 3, 3, 3, 3, 8 };
    private static final long[] HIT_TICKS = { 68, 72, 76, 80, 90 };
    private static final double AREA_RADIUS = 4.0; // 시전자 중심 범위
    private static final double AREA_HEIGHT = 3.0;

    private static final String MODEL = "djstage";
    private static final String ANIMATION = "animation.s3_dj";
    private static final long STAGE_TICK = 29L; // 빛을 쏠 때부터 무대 자리 고정
    private static final long INVISIBLE_TICK = 99L; // 컨트롤러가 다 사라진 뒤
    private static final int INVISIBLE_DURATION = 60; // 3초
    private static final long LENGTH = 107L; // 5.3초

    private static final Set<ArmorStand> HOLDERS = new HashSet<>();
    // 시전 중 움직임이 묶인 플레이어의 원래 {걷기, 비행} 속도
    private static final Map<UUID, float[]> LOCKED = new HashMap<>();
    private static final NamespacedKey JUMP_LOCK = new NamespacedKey("reverse1999", "regulus_ultimate_jump");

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
        lock(player);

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
                    release(player);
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
                playSounds(holder.getLocation(), tick);
                if (hitIndex < HIT_TICKS.length && tick == HIT_TICKS[hitIndex])
                    hit(player, holder, DAMAGE[hitIndex++]);
                if (tick == INVISIBLE_TICK) {
                    player.addPotionEffect(new PotionEffect(PotionEffectType.INVISIBILITY,
                            INVISIBLE_DURATION, 0, false, false, true));
                    release(player);
                }
                tick++;
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    /** 무대 등장 → 쿵짝 비트 → 빔 → 점점 고조 → 폭발 */
    private static void playSounds(Location loc, long tick) {
        switch ((int) tick) {
            case 0 -> RegulusSkill2.play(loc, Sound.ENTITY_ITEM_PICKUP, 0.8f, 0.7f); // 사과 등장
            case 29 -> RegulusSkill2.play(loc, Sound.BLOCK_AMETHYST_BLOCK_RESONATE, 1.0f, 1.0f); // 조명
            case 34 -> RegulusSkill2.play(loc, Sound.BLOCK_PISTON_EXTEND, 0.6f, 0.7f); // 컨트롤러 등장
            // 터지기 직전까지 0.4초마다 쿵-짝
            case 47, 63, 79 -> RegulusSkill2.play(loc, Sound.BLOCK_NOTE_BLOCK_BASEDRUM, 1.0f, 1.0f);
            case 55, 71, 87 -> RegulusSkill2.play(loc, Sound.BLOCK_NOTE_BLOCK_SNARE, 1.0f, 1.0f);
            case 90 -> { // 폭발
                RegulusSkill2.play(loc, Sound.ENTITY_GENERIC_EXPLODE, 1.0f, 1.0f);
                RegulusSkill2.play(loc, Sound.ENTITY_FIREWORK_ROCKET_LARGE_BLAST, 1.0f, 1.0f);
            }
            case (int) INVISIBLE_TICK -> RegulusSkill2.play(loc, Sound.ENTITY_ILLUSIONER_MIRROR_MOVE, 1.0f, 1.0f);
            default -> {
            }
        }
        // 1~4타: 점점 높아지는 전자음 + 작은 폭죽
        for (int i = 0; i < 4; i++) {
            if (tick == HIT_TICKS[i]) {
                RegulusSkill2.play(loc, Sound.BLOCK_NOTE_BLOCK_BIT, 1.0f, 0.8f + 0.15f * i);
                RegulusSkill2.play(loc, Sound.ENTITY_FIREWORK_ROCKET_BLAST, 0.4f, 1.0f);
            }
        }
        // 터지기 전 고조음 3번: 쿵짝 박자에 맞춰 0.4초마다 높아짐
        if (tick == 71 || tick == 79 || tick == 87)
            RegulusSkill2.play(loc, Sound.BLOCK_NOTE_BLOCK_PLING, 1.0f, 1.0f + 0.4f * ((tick - 71) / 8));
    }

    private static void hit(Player player, ArmorStand holder, double damage) {
        Location center = holder.getLocation();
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

    /** 걷기, 비행, 점프를 막음 (시점은 자유롭게 돌릴 수 있음) */
    private static void lock(Player player) {
        if (LOCKED.putIfAbsent(player.getUniqueId(),
                new float[] { player.getWalkSpeed(), player.getFlySpeed() }) != null)
            return;
        player.setWalkSpeed(0f);
        player.setFlySpeed(0f);
        AttributeInstance jump = player.getAttribute(Attribute.JUMP_STRENGTH);
        if (jump != null) {
            jump.removeModifier(JUMP_LOCK);
            jump.addTransientModifier(new AttributeModifier(JUMP_LOCK, -1.0,
                    AttributeModifier.Operation.MULTIPLY_SCALAR_1));
        }
    }

    /** 투명화되거나 술식이 중단되거나 접속을 끊을 때 움직임을 되돌림 */
    static void release(Player player) {
        float[] speed = LOCKED.remove(player.getUniqueId());
        if (speed == null)
            return;
        player.setWalkSpeed(speed[0]);
        player.setFlySpeed(speed[1]);
        AttributeInstance jump = player.getAttribute(Attribute.JUMP_STRENGTH);
        if (jump != null)
            jump.removeModifier(JUMP_LOCK);
    }

    /** 플러그인이 꺼질 때 남은 모델 정리 */
    public static void removeAll() {
        for (UUID id : Set.copyOf(LOCKED.keySet())) {
            Player player = Bukkit.getPlayer(id);
            if (player != null)
                release(player);
        }
        HOLDERS.forEach(ArmorStand::remove);
        HOLDERS.clear();
    }

    private static Location holderLocation(Player player) {
        Location loc = player.getLocation();
        loc.setPitch(0f);
        return loc;
    }
}
