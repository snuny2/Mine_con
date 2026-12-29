package com.example.customskill.managers;

import org.bukkit.entity.Player;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class CooldownManager {

    // 스킬 enum (캐릭터마다 따로 둬야 쿨타임이 공유되지 않음)
    public enum Skill {
        // 소네트
        GAUGE,  // 우클릭 원거리 (Skill_3)
        BUFF,   // 쉬프트+우클릭 버프 (Skill_2)
        AOE,    // 쉬프트+좌클릭 광역 (Skill_1)
        // 레굴루스
        REGULUS_1,        // 우클릭 1스킬
        REGULUS_2,        // 쉬프트+우클릭 2스킬
        REGULUS_ULTIMATE  // 쉬프트+좌클릭 최종술식
    }

    // 쿨타임 상수 (밀리초)
    // 소네트
    public static final long GAUGE_CD =  5_000L;
    public static final long BUFF_CD  = 15_000L;
    public static final long AOE_CD   = 30_000L;
    // 레굴루스
    public static final long REGULUS_1_CD        =  6_000L;
    public static final long REGULUS_2_CD        =  8_000L;
    public static final long REGULUS_ULTIMATE_CD = 30_000L;

    private final Map<UUID, Map<Skill, Long>> cooldowns = new HashMap<>();
    // 마지막으로 건 쿨타임 길이 (진행률 계산용)
    private final Map<UUID, Map<Skill, Long>> durations = new HashMap<>();

    public boolean isOnCooldown(Player p, Skill skill) {
        var map = cooldowns.get(p.getUniqueId());
        if (map == null || !map.containsKey(skill)) return false;
        return System.currentTimeMillis() < map.get(skill);
    }

    public double getRemaining(Player p, Skill skill) {
        var map = cooldowns.get(p.getUniqueId());
        if (map == null || !map.containsKey(skill)) return 0;
        return Math.max(0,
            (map.get(skill) - System.currentTimeMillis()) / 1000.0);
    }

    public void setCooldown(Player p, Skill skill, long ms) {
        cooldowns
            .computeIfAbsent(p.getUniqueId(), k -> new HashMap<>())
            .put(skill, System.currentTimeMillis() + ms);
        durations
            .computeIfAbsent(p.getUniqueId(), k -> new HashMap<>())
            .put(skill, ms);
    }

    /** 쿨타임 진행률. 방금 사용 0 ~ 사용 가능 1 */
    public double getProgress(Player p, Skill skill) {
        double remaining = getRemaining(p, skill);
        if (remaining <= 0) return 1;
        long total = durations.get(p.getUniqueId()).get(skill);
        return Math.clamp(1 - remaining * 1000 / total, 0.0, 1.0);
    }

    public void resetCooldown(Player p, Skill skill) {
        var map = cooldowns.get(p.getUniqueId());
        if (map != null) map.remove(skill);
    }

    public void resetAll(Player p) {
        cooldowns.remove(p.getUniqueId());
        durations.remove(p.getUniqueId());
    }
}
