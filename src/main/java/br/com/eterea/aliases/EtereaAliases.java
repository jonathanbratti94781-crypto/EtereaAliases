package br.com.eterea.aliases;

import io.papermc.paper.command.brigadier.BasicCommand;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

public final class EtereaAliases extends JavaPlugin {

    private File aliasesFile;
    private YamlConfiguration aliasesConfig;

    @Override
    public void onEnable() {
        aliasesFile = new File(getDataFolder(), "aliases.yml");

        if (!getDataFolder().exists()) {
            getDataFolder().mkdirs();
        }

        saveResource("aliases.yml", false);
        loadAliases();

        ConfigurationSection aliases = aliasesConfig.getConfigurationSection("aliases");

        if (aliases == null) {
            getLogger().warning("Nenhum alias encontrado em aliases.yml!");
            return;
        }

        for (String name : aliases.getKeys(false)) {
            ConfigurationSection section = aliases.getConfigurationSection(name);

            if (section == null) {
                continue;
            }

            String description = section.getString("description", "Alias personalizado");

            registerCommand(name, description, new AliasCommand(name));
            getLogger().info("Alias registrado: /" + name);
        }

        registerCommand("etereaaliases", new ReloadCommand());

        getLogger().info("EtereaAliases ativado com sucesso!");
    }

    private void loadAliases() {
        aliasesConfig = YamlConfiguration.loadConfiguration(aliasesFile);
    }

    private ConfigurationSection getAlias(String name) {
        return aliasesConfig.getConfigurationSection("aliases." + name);
    }

    private boolean hasPermission(CommandSender sender, ConfigurationSection section) {
        String permission = section.getString("permission", "");

        return permission.isBlank() || sender.hasPermission(permission);
    }

    private class AliasCommand implements BasicCommand {

        private final String aliasName;

        private AliasCommand(String aliasName) {
            this.aliasName = aliasName;
        }

        @Override
        public boolean canUse(CommandSender sender) {
            ConfigurationSection section = getAlias(aliasName);
            return section != null && hasPermission(sender, section);
        }

        @Override
        public void execute(CommandSourceStack source, String[] args) {
            CommandSender sender = source.getSender();

            ConfigurationSection root = getAlias(aliasName);

            if (root == null || !hasPermission(sender, root)) {
                sender.sendMessage("§cVocê não tem permissão para usar este comando.");
                return;
            }

            if (root.isConfigurationSection("subcommands")) {
                executeSubcommand(sender, root, args);
                return;
            }

            executeAction(sender, root, args);
        }

        private void executeSubcommand(
                CommandSender sender,
                ConfigurationSection root,
                String[] args
        ) {
            ConfigurationSection subcommands = root.getConfigurationSection("subcommands");

            if (args.length == 0) {
                sender.sendMessage("§b§lTerrenos §8» §7Subcomandos disponíveis:");

                for (String name : Objects.requireNonNull(subcommands).getKeys(false)) {
                    ConfigurationSection sub = subcommands.getConfigurationSection(name);

                    if (sub != null && hasPermission(sender, sub)) {
                        sender.sendMessage("§8- §b/" + aliasName + " " + name);
                    }
                }

                return;
            }

            String subName = args[0].toLowerCase(Locale.ROOT);
            ConfigurationSection sub = subcommands.getConfigurationSection(subName);

            if (sub == null) {
                sender.sendMessage("§cSubcomando desconhecido. Use /" + aliasName + " para ver a ajuda.");
                return;
            }

            if (!hasPermission(sender, sub)) {
                sender.sendMessage("§cVocê não tem permissão para usar este subcomando.");
                return;
            }

            String[] subArgs = new String[args.length - 1];
            System.arraycopy(args, 1, subArgs, 0, subArgs.length);

            executeAction(sender, sub, subArgs);
        }

        private void executeAction(
                CommandSender sender,
                ConfigurationSection section,
                String[] args
        ) {
            if (section.getBoolean("player-only", false) && !(sender instanceof Player)) {
                sender.sendMessage("§cEste comando só pode ser executado por um jogador.");
                return;
            }

            int required = section.getInt("arguments.required", 0);

            if (args.length < required) {
                sender.sendMessage("§cArgumentos insuficientes. Quantidade necessária: " + required);
                return;
            }

            List<Integer> playerArguments = section.getIntegerList("arguments.players");

            for (int index : playerArguments) {
                if (index < 1 || index > args.length) {
                    continue;
                }

                if (Bukkit.getPlayerExact(args[index - 1]) == null) {
                    sender.sendMessage("§cJogador não encontrado ou offline: §f" + args[index - 1]);
                    return;
                }
            }

            ConfigurationSection execute = section.getConfigurationSection("execute");

            if (execute == null) {
                sender.sendMessage("§cEste alias não possui uma ação configurada.");
                return;
            }

            String command = execute.getString("command", "");

            if (command.isBlank()) {
                sender.sendMessage("§cComando de destino não configurado.");
                return;
            }

            String arguments = String.join(" ", args);

            command = command.replace("{args}", arguments);

            for (int i = 0; i < args.length; i++) {
                command = command.replace("{arg:" + (i + 1) + "}", args[i]);
            }

            command = command.trim();

            if (command.startsWith("/")) {
                command = command.substring(1);
            }

            String executionType = execute.getString("as", "PLAYER").toUpperCase(Locale.ROOT);

            switch (executionType) {
                case "PLAYER" -> {
                    if (!(sender instanceof Player player)) {
                        sender.sendMessage("§cEste alias precisa ser executado por um jogador.");
                        return;
                    }

                    player.performCommand(command);
                }

                case "CONSOLE" -> Bukkit.dispatchCommand(Bukkit.getConsoleSender(), command);

                default -> sender.sendMessage("§cTipo de execução inválido: " + executionType);
            }
        }

        @Override
        public Collection<String> suggest(CommandSourceStack source, String[] args) {
            CommandSender sender = source.getSender();
            List<String> suggestions = new ArrayList<>();

            ConfigurationSection root = getAlias(aliasName);

            if (root == null || !hasPermission(sender, root)) {
                return suggestions;
            }

            ConfigurationSection subcommands = root.getConfigurationSection("subcommands");

            if (subcommands == null) {
                return suggestions;
            }

            if (args.length <= 1) {
                String partial = args.length == 0 ? "" : args[0].toLowerCase(Locale.ROOT);

                for (String name : subcommands.getKeys(false)) {
                    ConfigurationSection sub = subcommands.getConfigurationSection(name);

                    if (sub != null
                            && hasPermission(sender, sub)
                            && name.toLowerCase(Locale.ROOT).startsWith(partial)) {
                        suggestions.add(name);
                    }
                }

                return suggestions;
            }

            ConfigurationSection sub = subcommands.getConfigurationSection(args[0]);

            if (sub == null || !hasPermission(sender, sub)) {
                return suggestions;
            }

            List<Integer> playerArguments = sub.getIntegerList("arguments.players");
            int currentArgument = args.length - 1;

            if (playerArguments.contains(currentArgument)) {
                String partial = args[args.length - 1].toLowerCase(Locale.ROOT);

                for (Player player : Bukkit.getOnlinePlayers()) {
                    if (player.getName().toLowerCase(Locale.ROOT).startsWith(partial)) {
                        suggestions.add(player.getName());
                    }
                }
            }

            return suggestions;
        }
    }

    private class ReloadCommand implements BasicCommand {

        @Override
        public String permission() {
            return "etereaaliases.admin";
        }

        @Override
        public void execute(CommandSourceStack source, String[] args) {
            if (args.length != 1 || !args[0].equalsIgnoreCase("reload")) {
                source.getSender().sendMessage("§bUso: /etereaaliases reload");
                return;
            }

            loadAliases();
            source.getSender().sendMessage("§aAliases recarregados!");
            getLogger().info("aliases.yml recarregado.");
        }

        @Override
        public Collection<String> suggest(CommandSourceStack source, String[] args) {
            if (args.length <= 1 && source.getSender().hasPermission("etereaaliases.admin")) {
                return List.of("reload");
            }

            return List.of();
        }
    }
}