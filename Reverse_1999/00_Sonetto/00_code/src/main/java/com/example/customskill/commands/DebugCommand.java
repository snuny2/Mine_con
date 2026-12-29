package com.example.customskill.commands;

import com.example.customskill.CustomSkillPlugin;
import com.example.customskill.managers.CooldownManager.Skill;
import com.example.customskill.managers.DummyManager;
import com.example.regulus.RegulusListener;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.*;
import org.bukkit.command.*;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.components.CustomModelDataComponent;

import java.util.List;

public class DebugCommand implements CommandExecutor {

    private final CustomSkillPlugin plugin;

    public DebugCommand(CustomSkillPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd,
            String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("플레이어만 사용 가능합니다.");
            return true;
        }

        if (args.length == 0) {
            sendHelp(player);
            return true;
        }

        var cdm = plugin.getCooldownManager();

        switch (args[0].toLowerCase()) {
            case "reset" -> {
                cdm.resetAll(player);
                plugin.getGaugeManager().stopCharging(player);
                player.sendMessage(Component.text("✅ 모든 쿨타임 초기화!").color(NamedTextColor.GREEN));
            }
            case "reset1" -> {
                cdm.resetCooldown(player, Skill.GAUGE);
                cdm.resetCooldown(player, Skill.REGULUS_1);
                player.sendMessage(Component.text("✅ 1스킬 쿨타임 초기화!").color(NamedTextColor.GREEN));
            }
            case "reset2" -> {
                cdm.resetCooldown(player, Skill.BUFF);
                cdm.resetCooldown(player, Skill.REGULUS_2);
                player.sendMessage(Component.text("✅ 2스킬 쿨타임 초기화!").color(NamedTextColor.GREEN));
            }
            case "reset3" -> {
                cdm.resetCooldown(player, Skill.AOE);
                cdm.resetCooldown(player, Skill.REGULUS_ULTIMATE);
                player.sendMessage(Component.text("✅ 최종술식 쿨타임 초기화!").color(NamedTextColor.GREEN));
            }
            case "status" -> {
                player.sendMessage(Component.text("=== 쿨타임 상태 ===").color(NamedTextColor.AQUA));
                sendStatus(player, "소네트", Skill.GAUGE, Skill.BUFF, Skill.AOE);
                sendStatus(player, "레굴루스", Skill.REGULUS_1, Skill.REGULUS_2, Skill.REGULUS_ULTIMATE);
            }
            case "damage" -> {
                double dmg = args.length >= 2 ? Double.parseDouble(args[1]) : 7.0;
                player.damage(dmg);
                player.sendMessage(Component.text("💉 " + dmg + " 데미지. 현재 체력: "
                        + String.format("%.1f", player.getHealth())).color(NamedTextColor.RED));
            }
            case "give" -> {
                boolean regulus = args.length >= 2 && args[1].equalsIgnoreCase("regulus");
                player.getInventory().addItem(regulus ? RegulusListener.makeItem() : makeItem());
                player.sendMessage(Component.text("✅ 커스텀 아이템 지급!").color(NamedTextColor.GREEN));
            }
            case "dummy" -> handleDummy(player, args);
            default -> sendHelp(player);
        }
        return true;
    }

    private void handleDummy(Player player, String[] args) {
        DummyManager dm = plugin.getDummyManager();

        if (args.length >= 2 && args[1].equalsIgnoreCase("remove")) {
            player.sendMessage(Component.text("✅ 더미 " + dm.removeAll() + "개 제거!").color(NamedTextColor.GREEN));
            return;
        }

        double health = DummyManager.DEFAULT_HEALTH;
        if (args.length >= 2) {
            try {
                health = Double.parseDouble(args[1]);
            } catch (NumberFormatException ex) {
                health = Double.NaN;
            }
            if (!(health >= 1 && health <= DummyManager.MAX_HEALTH)) {
                player.sendMessage(Component.text("체력은 1 ~ " + (int) DummyManager.MAX_HEALTH
                        + " 사이 숫자로 입력하세요.").color(NamedTextColor.RED));
                return;
            }
        }
        dm.spawn(player, health);
        player.sendMessage(Component.text("✅ 더미 소환! (체력 " + health + ")").color(NamedTextColor.GREEN));
    }

    private void sendStatus(Player player, String name, Skill first, Skill second, Skill ultimate) {
        var cdm = plugin.getCooldownManager();
        player.sendMessage(Component.text(name + " - 1스킬: " + fmt(cdm.getRemaining(player, first))
                + ", 2스킬: " + fmt(cdm.getRemaining(player, second))
                + ", 최종술식: " + fmt(cdm.getRemaining(player, ultimate))).color(NamedTextColor.YELLOW));
    }

    private String fmt(double sec) {
        return sec <= 0 ? "준비됨" : String.format("%.1f", sec) + "초";
    }

    private void sendHelp(Player player) {
        player.sendMessage(Component.text("=== /skilltest 명령어 ===").color(NamedTextColor.GOLD));
        String[][] cmds = {
                { "reset", "모든 캐릭터 쿨타임 전부 초기화" },
                { "reset1", "모든 캐릭터 1스킬 쿨타임 초기화" },
                { "reset2", "모든 캐릭터 2스킬 쿨타임 초기화" },
                { "reset3", "모든 캐릭터 최종술식 쿨타임 초기화" },
                { "status", "쿨타임 상태 확인" },
                { "damage [n]", "데미지 테스트" },
                { "give", "커스텀 아이템 지급" },
                { "give regulus", "레굴루스 아이템 지급" },
                { "dummy [체력]", "데미지 테스트 더미 소환 (기본 100)" },
                { "dummy remove", "더미 모두 제거" },
        };
        for (String[] c : cmds) {
            player.sendMessage(
                    Component.text("/skilltest " + c[0] + "  ").color(NamedTextColor.YELLOW)
                            .append(Component.text(c[1]).color(NamedTextColor.WHITE)));
        }
    }

    private ItemStack makeItem() {
        ItemStack item = new ItemStack(Material.DIAMOND_SWORD);
        ItemMeta meta = item.getItemMeta();

        // 아이템 이름
        meta.displayName(Component.text("유리펜").color(NamedTextColor.GOLD));

        // 1.21.4+ strings 방식으로 custom_model_data 설정
        CustomModelDataComponent cmd = meta.getCustomModelDataComponent();
        cmd.setStrings(List.of(CustomSkillPlugin.ITEM_MODEL_STRING));
        meta.setCustomModelDataComponent(cmd);

        item.setItemMeta(meta);
        return item;
    }
}
