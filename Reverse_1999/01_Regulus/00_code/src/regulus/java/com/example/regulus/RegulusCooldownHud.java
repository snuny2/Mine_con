package com.example.regulus;

import com.example.customskill.CustomSkillPlugin;
import com.example.customskill.managers.CooldownManager;
import com.example.customskill.managers.CooldownManager.Skill;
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

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * 레굴루스 아이템을 든 동안 화면 오른쪽 아래에 쿨타임 표시.
 * 보스바 제목으로 보내고, 리소스팩의 rendertype_text.vsh가 표시용 색을 보고 위치를 옮긴다.
 */
public class RegulusCooldownHud implements Listener {

    private static final Key FONT = Key.key("minecraft", "regulus_hud");
    // 셰이더와 약속한 색
    private static final TextColor BRIGHT = TextColor.color(0xFE01F0);
    private static final TextColor DIM = TextColor.color(0xFE01F1);

    private static final long UPDATE_TICKS = 2L;

    private final CustomSkillPlugin plugin;
    private final Map<UUID, BossBar> bars = new HashMap<>();

    public RegulusCooldownHud(CustomSkillPlugin plugin) {
        this.plugin = plugin;
        Bukkit.getScheduler().runTaskTimer(plugin, this::update, 1L, UPDATE_TICKS);
    }

    private void update() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (RegulusListener.isRegulusItem(player.getInventory().getItemInMainHand()))
                show(player);
            else
                hide(player);
        }
    }

    private void show(Player player) {
        Component title = title(player);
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

    private Component title(Player player) {
        CooldownManager cdm = plugin.getCooldownManager();
        TextComponent.Builder title = Component.text().font(FONT).shadowColor(ShadowColor.none());
        appendSlot(title, "\uE300", cdm.getRemaining(player, Skill.GAUGE));
        appendSlot(title, "\uE301", cdm.getRemaining(player, Skill.BUFF));
        appendSlot(title, "\uE302", cdm.getRemaining(player, Skill.AOE));
        return title.build();
    }

    /** 한 칸의 폭은 항상 20픽셀. 간격 문자의 폭은 font/regulus_hud.json 참고 */
    private static void appendSlot(TextComponent.Builder title, String icon, double remaining) {
        int seconds = Math.min(99, (int) Math.ceil(remaining));
        if (seconds <= 0) {
            title.append(Component.text(icon + "\uE310", BRIGHT));
            return;
        }
        String number = seconds < 10
                ? "\uE312" + seconds + "\uE311\uE313"
                : "\uE314" + seconds / 10 + "\uE311" + seconds % 10 + "\uE311\uE315";
        title.append(Component.text(icon, DIM)).append(Component.text(number, BRIGHT));
    }
}
