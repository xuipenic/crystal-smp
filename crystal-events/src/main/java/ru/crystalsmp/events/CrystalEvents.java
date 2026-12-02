package ru.crystalsmp.events;

import net.milkbowl.vault.economy.Economy;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.plugin.RegisteredServiceProvider;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.*;
import java.util.stream.Collectors;

public final class CrystalEvents extends JavaPlugin {

    private Economy economy;

    private final Set<UUID> participants = new HashSet<>();
    private final Map<UUID, Integer> scores = new HashMap<>();

    private boolean eventActive;
    private String eventName;

    private final String prefix =
            color("&b&lCRYSTAL &fEVENTS &8» ");

    @Override
    public void onEnable() {
        saveDefaultConfig();

        eventActive = getConfig().getBoolean("event.active", false);
        eventName = getConfig().getString("event.name", "CRYSTAL EVENT");

        loadData();

        if (!setupEconomy()) {
            getLogger().severe("Vault economy не найдена!");
        }

        Objects.requireNonNull(getCommand("event"))
                .setExecutor(this);

        getLogger().info("CrystalEvents успешно запущен!");
    }

    @Override
    public void onDisable() {
        saveData();
        getLogger().info("CrystalEvents выключен.");
    }

    private boolean setupEconomy() {
        if (getServer().getPluginManager().getPlugin("Vault") == null) {
            return false;
        }

        RegisteredServiceProvider<Economy> provider =
                getServer().getServicesManager()
                        .getRegistration(Economy.class);

        if (provider == null) {
            return false;
        }

        economy = provider.getProvider();
        return economy != null;
    }

    private void loadData() {
        participants.clear();
        scores.clear();

        for (String value : getConfig().getStringList("participants")) {
            try {
                participants.add(UUID.fromString(value));
            } catch (IllegalArgumentException ignored) {
                getLogger().warning("Некорректный UUID участника: " + value);
            }
        }

        if (getConfig().isConfigurationSection("scores")) {
            for (String key : getConfig().getConfigurationSection("scores")
                    .getKeys(false)) {
                try {
                    UUID uuid = UUID.fromString(key);
                    scores.put(uuid,
                            getConfig().getInt("scores." + key));
                } catch (IllegalArgumentException ignored) {
                    getLogger().warning("Некорректный UUID в таблице очков.");
                }
            }
        }
    }

    private void saveData() {
        getConfig().set("event.active", eventActive);
        getConfig().set("event.name", eventName);

        List<String> participantList = participants.stream()
                .map(UUID::toString)
                .collect(Collectors.toList());

        getConfig().set("participants", participantList);

        getConfig().set("scores", null);

        for (Map.Entry<UUID, Integer> entry : scores.entrySet()) {
            getConfig().set(
                    "scores." + entry.getKey(),
                    entry.getValue()
            );
        }

        saveConfig();
    }

    private String color(String message) {
        return ChatColor.translateAlternateColorCodes('&', message);
    }

    private void send(CommandSender sender, String message) {
        sender.sendMessage(prefix + color(message));
    }

    private boolean isAdmin(CommandSender sender) {
        if (sender.hasPermission("crystalevents.admin")) {
            return true;
        }

        send(sender, "&cУ тебя нет прав на эту команду.");
        return false;
    }

    private Player findPlayer(String name) {
        return Bukkit.getPlayerExact(name);
    }

    @Override
    public boolean onCommand(
            CommandSender sender,
            Command command,
            String label,
            String[] args
    ) {

        if (args.length == 0 || args[0].equalsIgnoreCase("info")) {
            send(sender, "&bСобытие: &f" + eventName);
            send(sender, "&bСтатус: " +
                    (eventActive ? "&aАктивно" : "&cНеактивно"));
            send(sender, "&bУчастников: &f" + participants.size());
            send(sender, "&bКоманды: &f/event join, /event leave, /event top");
            return true;
        }

        switch (args[0].toLowerCase()) {

            case "join": {
                if (!(sender instanceof Player player)) {
                    send(sender, "&cЭта команда доступна только игрокам.");
                    return true;
                }

                if (!eventActive) {
                    send(sender, "&cСейчас нет активного события.");
                    return true;
                }

                if (!participants.add(player.getUniqueId())) {
                    send(sender, "&eТы уже участвуешь в событии.");
                    return true;
                }

                saveData();
                send(player, "&aТы присоединился к событию!");
                Bukkit.broadcastMessage(prefix +
                        color("&f" + player.getName() +
                                " &aприсоединился к событию!"));
                return true;
            }

            case "leave": {
                if (!(sender instanceof Player player)) {
                    send(sender, "&cЭта команда доступна только игрокам.");
                    return true;
                }

                if (!participants.remove(player.getUniqueId())) {
                    send(player, "&cТы не участвуешь в событии.");
                    return true;
                }

                saveData();
                send(player, "&eТы покинул событие.");
                return true;
            }

            case "top": {
                send(sender, "&b&lТОП УЧАСТНИКОВ");

                List<Map.Entry<UUID, Integer>> ranking =
                        scores.entrySet().stream()
                                .sorted(Map.Entry.<UUID, Integer>comparingByValue()
                                        .reversed())
                                .limit(10)
                                .collect(Collectors.toList());

                if (ranking.isEmpty()) {
                    send(sender, "&7Пока нет результатов.");
                    return true;
                }

                int position = 1;

                for (Map.Entry<UUID, Integer> entry : ranking) {
                    OfflinePlayer offline =
                            Bukkit.getOfflinePlayer(entry.getKey());

                    String name = offline.getName() == null
                            ? "Неизвестный игрок"
                            : offline.getName();

                    send(sender, "&e#" + position +
                            " &f" + name +
                            " &8— &b" + entry.getValue() + " очков");

                    position++;
                }
                return true;
            }

            case "start": {
                if (!isAdmin(sender)) return true;

                eventName = args.length > 1
                        ? String.join(" ", Arrays.copyOfRange(args, 1, args.length))
                        : "CRYSTAL EVENT";

                eventActive = true;
                participants.clear();
                scores.clear();

                saveData();

                Bukkit.broadcastMessage(prefix +
                        color("&aНачалось событие: &b" + eventName));

                return true;
            }

            case "stop": {
                if (!isAdmin(sender)) return true;

                if (!eventActive) {
                    send(sender, "&cСобытие уже остановлено.");
                    return true;
                }

                eventActive = false;
                saveData();

                Bukkit.broadcastMessage(prefix +
                        color("&cСобытие завершено: &f" + eventName));

                return true;
            }

            case "score": {
                if (!isAdmin(sender)) return true;

                if (args.length < 3) {
                    send(sender, "&cИспользование: /event score <игрок> <очки>");
                    return true;
                }

                Player target = findPlayer(args[1]);

                if (target == null) {
                    send(sender, "&cИгрок должен быть онлайн.");
                    return true;
                }

                int points;

                try {
                    points = Integer.parseInt(args[2]);
                } catch (NumberFormatException exception) {
                    send(sender, "&cУкажи целое число.");
                    return true;
                }

                if (points < 0) {
                    send(sender, "&cКоличество очков не может быть отрицательным.");
                    return true;
                }

                scores.put(target.getUniqueId(), points);
                saveData();

                send(sender, "&aОчки игрока " + target.getName() +
                        " установлены: &b" + points);

                send(target, "&aТвои очки обновлены: &b" + points);
                return true;
            }

            case "reward": {
                if (!isAdmin(sender)) return true;

                if (args.length < 3) {
                    send(sender, "&cИспользование: /event reward <игрок> <сумма>");
                    return true;
                }

                if (economy == null) {
                    send(sender, "&cЭкономика Vault недоступна.");
                    return true;
                }

                Player target = findPlayer(args[1]);

                if (target == null) {
                    send(sender, "&cИгрок должен быть онлайн.");
                    return true;
                }

                double amount;

                try {
                    amount = Double.parseDouble(args[2]);
                } catch (NumberFormatException exception) {
                    send(sender, "&cУкажи правильную сумму.");
                    return true;
                }

                if (!Double.isFinite(amount) || amount <= 0) {
                    send(sender, "&cСумма должна быть больше нуля.");
                    return true;
                }

                economy.depositPlayer(target, amount);

                send(sender, "&aНаграда выдана игроку " +
                        target.getName() + ": &b" + amount + " монет");

                send(target, "&aТы получил награду: &b" +
                        amount + " монет!");

                return true;
            }

            default:
                send(sender, "&cНеизвестная команда.");
                send(sender, "&7Используй /event info");
                return true;
        }
    }
}
