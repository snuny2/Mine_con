package com.example.customskill.managers;

import com.example.customskill.CustomSkillPlugin;
import com.example.customskill.listeners.SkillListener;
import com.example.customskill.managers.CooldownManager.Skill;
import com.example.regulus.RegulusListener;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.ShadowColor;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * 캐릭터 아이템을 든 동안 화면 오른쪽 아래에 쿨타임 표시.
 * 보스바 제목으로 보내고, 리소스팩의 rendertype_text.vsh가 표시용 색을 보고 위치를 옮긴다.
 */
public class CooldownHud implements Listener {

    private static final Key FONT = Key.key("minecraft", "regulus_hud");
    // 셰이더와 약속한 색: #FE01xx, xx = 밝기 (00 검정 ~ FF 원본)
    private static final int MARKER = 0xFE0100;
    private static final TextColor BRIGHT = TextColor.color(MARKER | 0xFF);
    // 쿨타임 동안 밝기 범위. 끝나는 순간이 눈에 띄게 최대 밝기 전에 멈춤
    private static final double MIN_BRIGHTNESS = 0.25;
    private static final double MAX_BRIGHTNESS = 0.80;
    // 밝기를 이 단위로 끊어서 패킷 수를 줄임
    private static final int BRIGHTNESS_STEP = 4;

    /** 한 칸: 아이콘 (font/regulus_hud.json)과 표시할 쿨타임 */
    private record Slot(String icon, Skill skill) {}

    // 1스킬, 2스킬, 최종술식 순서
    private static final Slot[] REGULUS_SLOTS = {
            new Slot("\uE300", Skill.REGULUS_1),
            new Slot("\uE301", Skill.REGULUS_2),
            new Slot("\uE302", Skill.REGULUS_ULTIMATE) };
    private static final Slot[] SONETTO_SLOTS = {
            new Slot("\uE303", Skill.GAUGE),
            new Slot("\uE304", Skill.BUFF),
            new Slot("\uE305", Skill.AOE) };

    private static final long UPDATE_TICKS = 2L;

    private final CustomSkillPlugin plugin;
    private final Map<UUID, BossBar> bars = new HashMap<>();

    public CooldownHud(CustomSkillPlugin plugin) {
        this.plugin = plugin;
        Bukkit.getScheduler().runTaskTimer(plugin, this::update, 1L, UPDATE_TICKS);
    }

    private void update() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            Slot[] slots = slotsFor(player.getInventory().getItemInMainHand());
            if (slots != null)
                show(player, slots);
            else
                hide(player);
        }
    }

    /** 캐릭터 아이템이 아니면 null */
    private static Slot[] slotsFor(ItemStack item) {
        if (RegulusListener.isRegulusItem(item))
            return REGULUS_SLOTS;
        if (SkillListener.isCustomItem(item))
            return SONETTO_SLOTS;
        return null;
    }

    private void show(Player player, Slot[] slots) {
        Component title = title(player, slots);
        BossBar bar = bars.get(player.getUniqueId());
        if (bar != null) {
            bar.name(title); // 내용이 같으면 패킷을 보내지 않음
            return;
        }
        // 흰색 보스바 배경은 리소스팩에서 투명 처리함
        bar = BossBar.bossBar(title, 0f, BossBar.Color.WHITE, BossBar.Overlay.PROGRESS);
        bars.put(player.getUniqueId(), bar);
        player.showBossBar(bar);
    }

    private void hide(Player player) {
        BossBar bar = bars.remove(player.getUniqueId());
        if (bar != null)
            player.hideBossBar(bar);
    }

    /** 리로드 때 화면에 남지 않게 */
    public void removeAll() {
        Bukkit.getOnlinePlayers().forEach(this::hide);
        bars.clear();
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        hide(e.getPlayer());
    }

    private Component title(Player player, Slot[] slots) {
        CooldownManager cdm = plugin.getCooldownManager();
        TextComponent.Builder title = Component.text().font(FONT).shadowColor(ShadowColor.none());
        for (Slot slot : slots)
            appendSlot(title, slot.icon(), cdm.getRemaining(player, slot.skill()),
                    cdm.getProgress(player, slot.skill()));
        return title.build();
    }

    /** 쿨타임이 줄어들수록 밝은 색 */
    private static TextColor brightness(double progress) {
        double value = MIN_BRIGHTNESS + (MAX_BRIGHTNESS - MIN_BRIGHTNESS) * progress;
        return TextColor.color(MARKER | (int) (value * 255) / BRIGHTNESS_STEP * BRIGHTNESS_STEP);
    }

    /** 한 칸의 폭은 항상 28픽셀. 간격 문자의 폭은 font/regulus_hud.json 참고 */
    private static void appendSlot(TextComponent.Builder title, String icon, double remaining, double progress) {
        int seconds = Math.min(99, (int) Math.ceil(remaining));
        if (seconds <= 0) {
            title.append(Component.text(icon + "\uE310", BRIGHT));
            return;
        }
        String number = seconds < 10
                ? "\uE312" + seconds + "\uE311\uE313"
                : "\uE314" + seconds / 10 + "\uE311" + seconds % 10 + "\uE311\uE315";
        title.append(Component.text(icon, brightness(progress))).append(Component.text(number, BRIGHT));
    }
}
