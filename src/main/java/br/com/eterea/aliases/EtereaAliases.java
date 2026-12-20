package br.com.eterea.aliases;

import io.papermc.paper.command.brigadier.BasicCommand;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextReplacementConfig;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.configuration.InvalidConfigurationException;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import java.io.IOException;
import java.io.File;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;


public final class EtereaAliases extends JavaPlugin {

    private static final int CONFIG_VERSION = 1;
    private File aliasesFile;
    private YamlConfiguration aliasesConfig;
    private File messagesFile;
    private YamlConfiguration messagesConfig;
    private List<String> registeredAliases = new ArrayList<>();
    private long startupTime;
    private List<String> pendingAliases = new ArrayList<>();
    private List<String> removedAliases = new ArrayList<>();
    private CommandDispatcher<CommandSourceStack> commandDispatcher;
    private List<String> disabledAliases = new ArrayList<>();
    private List<String> reactivatedAliases = new ArrayList<>();
    private List<String> conflictedAliases = new ArrayList<>();
    private boolean firstRegistration = true;

    // Mensagens opcionais: se ausentes no messages.yml, o texto padrão abaixo é usado.
    private static final Map<String, String> OPTIONAL_MESSAGES = Map.of(
            "reload-conflict",
            "&eAlias ignorado por conflito com outro comando: &f/{alias}"
    );

    @Override
    public void onEnable() {
        aliasesFile = new File(getDataFolder(), "aliases.yml");
        messagesFile = new File(getDataFolder(), "messages.yml");
        startupTime = System.nanoTime();
        
        if (!getDataFolder().exists() && !getDataFolder().mkdirs()) {
            getLogger().severe("Não foi possível criar a pasta do plugin!");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        if (!aliasesFile.exists()) {
            saveResource("aliases.yml", false);
        }

        if (!messagesFile.exists()) {
            saveResource("messages.yml", false);
        }

        if (!loadConfigurations()) {
            getLogger().severe("Plugin desativado devido a erros nas configurações.");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS, event -> {

            Commands commands = event.registrar();
            commandDispatcher = commands.getDispatcher();
            
            ConfigurationSection aliases = aliasesConfig.getConfigurationSection("aliases");
            registeredAliases.clear();
            disabledAliases.clear();

            int registeredCount = 0;
            int conflictCount = 0;

            if (aliases != null) {
                for (String name : aliases.getKeys(false)) {
                    ConfigurationSection section = aliases.getConfigurationSection(name);

                    if (section == null) {
                        continue;
                    }

                    // Verifica se o comando já existe no dispatcher.
                    if (commands.getDispatcher().getRoot().getChild(name) != null) {
                        getLogger().warning(
                                "Conflito de comando: /" + name
                                        + " já está registrado. Alias ignorado."
                        );

                        conflictCount++;
                        continue;
                    }

                    String description = section.getString(
                            "description",
                            "Alias personalizado"
                    );

                    try {
                        java.util.Set<String> registeredLabels = commands.register(
                                name,
                                description,
                                new AliasCommand(name)
                        );

                        if (registeredLabels.contains(name)) {
                            registeredAliases.add(name);
                            registeredCount++;

                            getLogger().info("Alias registrado: /" + name);
                        } else {
                            getLogger().warning(
                                    "Não foi possível registrar /" + name
                                            + ". O comando foi ignorado."
                            );

                            conflictCount++;
                        }

                    } catch (RuntimeException exception) {
                        getLogger().log(
                                java.util.logging.Level.SEVERE,
                                "Erro ao registrar o alias /" + name,
                                exception
                        );

                        conflictCount++;
                    }
                }
            }

            // Registra o comando administrativo.
            if (commands.getDispatcher().getRoot().getChild("etereaaliases") == null) {
                try {
                    commands.register("etereaaliases", new ReloadCommand());
                    getLogger().info("Comando administrativo registrado.");
                } catch (RuntimeException exception) {
                    getLogger().log(
                            java.util.logging.Level.SEVERE,
                            "Erro ao registrar /etereaaliases.",
                            exception
                    );
                }
            } else {
                getLogger().severe(
                        "Conflito: /etereaaliases já está registrado. "
                                + "O comando administrativo não foi registrado."
                );
            }

            if (!firstRegistration) {
                getLogger().info(
                        "Comandos registrados novamente: " + registeredCount
                                + " aliases ativos e " + conflictCount
                                + " conflitos."
                );
                return;
            }

            firstRegistration = false;

            ConfigurationSection aliasesSection =
                    aliasesConfig.getConfigurationSection("aliases");

            int configuredAliases = aliasesSection != null
                    ? aliasesSection.getKeys(false).size()
                    : 0;

            long elapsedMillis = (System.nanoTime() - startupTime) / 1_000_000;

            getLogger().info("========================================");
            getLogger().info("          EtereaAliases");
            getLogger().info("========================================");
            getLogger().info("Inicialização concluída com sucesso!");
            getLogger().info("Versão: " + getPluginMeta().getVersion());
            getLogger().info(
                    "Versão aliases.yml: "
                            + aliasesConfig.getInt("config-version", 0)
            );
            getLogger().info(
                    "Versão messages.yml: "
                            + messagesConfig.getInt("config-version", 0)
            );
            getLogger().info("Aliases configurados: " + configuredAliases);
            getLogger().info("Aliases registrados: " + registeredCount);
            getLogger().info("Aliases ignorados: " + (configuredAliases - registeredCount));
            getLogger().info("Conflitos encontrados: " + conflictCount);
            getLogger().info("Tempo de inicialização: " + elapsedMillis + " ms");
            getLogger().info("========================================");
        });

        getLogger().info("EtereaAliases ativado com sucesso!");
    }

    @Override
    public void onDisable() {
        getLogger().info("========================================");
        getLogger().info("EtereaAliases foi desativado.");
        getLogger().info("========================================");
    }

    private boolean loadConfigurations() {
        try {
            YamlConfiguration newAliases = new YamlConfiguration();
            YamlConfiguration newMessages = new YamlConfiguration();

            try {
                newAliases.load(aliasesFile);
            } catch (IOException | InvalidConfigurationException exception) {
                getLogger().log(
                        java.util.logging.Level.SEVERE,
                        "Erro ao carregar aliases.yml.",
                        exception
                );
                logPreservedConfigurations();
                return false;
            }

            try {
                newMessages.load(messagesFile);
            } catch (IOException | InvalidConfigurationException exception) {
                getLogger().log(
                        java.util.logging.Level.SEVERE,
                        "Erro ao carregar messages.yml.",
                        exception
                );
                logPreservedConfigurations();
                return false;
            }

            int originalAliasesVersion = getConfigVersion(newAliases);
            int originalMessagesVersion = getConfigVersion(newMessages);

            List<String> aliasErrors = new ArrayList<>();
            List<String> messageErrors = new ArrayList<>();

            migrateConfiguration(newAliases, "aliases.yml", aliasErrors);
            migrateConfiguration(newMessages, "messages.yml", messageErrors);

            aliasErrors.addAll(validateAliases(newAliases));
            messageErrors.addAll(validateMessages(newMessages));

            validateConfigVersion(newAliases, "aliases.yml", aliasErrors);
            validateConfigVersion(newMessages, "messages.yml", messageErrors);

            if (!aliasErrors.isEmpty() || !messageErrors.isEmpty()) {
                if (!aliasErrors.isEmpty()) {
                    getLogger().severe("A configuração aliases.yml contém erros:");

                    for (String error : aliasErrors) {
                        getLogger().severe(" - " + error);
                    }
                }

                if (!messageErrors.isEmpty()) {
                    getLogger().severe("A configuração messages.yml contém erros:");

                    for (String error : messageErrors) {
                        getLogger().severe(" - " + error);
                    }
                }

                logPreservedConfigurations();
                return false;
            }

            boolean migrateAliases = originalAliasesVersion >= 0
                    && originalAliasesVersion < CONFIG_VERSION;

            boolean migrateMessages = originalMessagesVersion >= 0
                    && originalMessagesVersion < CONFIG_VERSION;

            if ((migrateAliases || migrateMessages)
                    && !saveMigratedConfigurations(
                            newAliases,
                            newMessages,
                            migrateAliases,
                            migrateMessages
                    )) {
                getLogger().severe(
                        "Migração cancelada. Os arquivos originais foram mantidos."
                );
                return false;
            }

            ConfigurationSection loadedAliases = newAliases.getConfigurationSection("aliases");

            if (loadedAliases != null && loadedAliases.getKeys(false).isEmpty()) {
                getLogger().warning("Nenhum alias configurado em aliases.yml.");
            }

            aliasesConfig = newAliases;
            messagesConfig = newMessages;

            getLogger().info("aliases.yml carregado e validado com sucesso.");
            getLogger().info("messages.yml carregado e validado com sucesso.");
            getLogger().info("Todas as configurações foram atualizadas.");

            return true;

        } catch (RuntimeException exception) {
            getLogger().log(
                    java.util.logging.Level.SEVERE,
                    "Erro inesperado durante o carregamento das configurações.",
                    exception
            );
            logPreservedConfigurations();
            return false;
        }
    }
    private void logPreservedConfigurations() {
        // No primeiro carregamento ainda não existe configuração anterior.
        if (aliasesConfig != null) {
            getLogger().severe("Configurações anteriores preservadas.");
        }
    }

    private List<String> validateMessages(YamlConfiguration config) {
        List<String> errors = new ArrayList<>();

        ConfigurationSection messages = config.getConfigurationSection("messages");

        if (messages == null) {
            errors.add("A seção principal 'messages' não existe ou é inválida.");
            return errors;
        }

        List<String> requiredMessages = List.of(
                "no-permission",
                "no-subcommand-permission",
                "player-only",
                "player-required",
                "invalid-argument-type",
                "invalid-execution-type",
                "insufficient-arguments",
                "player-not-found",
                "unknown-subcommand",
                "help-title",
                "help-entry",
                "no-action",
                "missing-command",
                "reload-success",
                "reload-failure",
                "reload-usage"
        );

        List<String> allowedMessages = new ArrayList<>(requiredMessages);
        allowedMessages.addAll(OPTIONAL_MESSAGES.keySet());

        validateAllowedKeys(messages, "messages", allowedMessages, errors);

        Map<String, List<String>> requiredPlaceholders = Map.of(
                "invalid-argument-type", List.of("index", "type", "value"),
                "invalid-execution-type", List.of("type"),
                "insufficient-arguments", List.of("required"),
                "player-not-found", List.of("player"),
                "unknown-subcommand", List.of("alias"),
                "help-entry", List.of("alias", "subcommand"),
                "reload-conflict", List.of("alias")
        );

        for (String key : allowedMessages) {
            if (!messages.contains(key)) {
                if (!OPTIONAL_MESSAGES.containsKey(key)) {
                    errors.add("messages." + key + ": mensagem obrigatória ausente.");
                }
                continue;
            }

            Object value = messages.get(key);

            if (!(value instanceof String)) {
                errors.add("messages." + key + ": deve ser um texto.");
                continue;
            }

            String message = (String) value;

            if (message.isBlank()) {
                errors.add("messages." + key + ": não pode estar vazia.");
                continue;
            }

            List<String> placeholders = requiredPlaceholders.getOrDefault(
                    key,
                    List.of()
            );

            Pattern placeholderPattern = Pattern.compile("\\{([^{}]*)\\}");
            Matcher matcher = placeholderPattern.matcher(message);

            while (matcher.find()) {
                String placeholder = matcher.group(1);

                if (!placeholders.contains(placeholder)) {
                    errors.add(
                            "messages." + key
                                    + ": placeholder desconhecido '{"
                                    + placeholder + "}'."
                    );
                }
            }

            String remaining = placeholderPattern.matcher(message).replaceAll("");

            if (remaining.contains("{") || remaining.contains("}")) {
                errors.add(
                        "messages." + key
                                + ": existem chaves incompletas ou malformadas."
                );
            }

            for (String placeholder : placeholders) {
                if (!message.contains("{" + placeholder + "}")) {
                    errors.add(
                            "messages." + key
                                    + ": placeholder obrigatório '{" + placeholder + "}' ausente."
                    );
                }
            }
        }

        return errors;
    }
    private Component getMessage(String key, String... replacements) {
        String message = messagesConfig.getString(
                "messages." + key,
                OPTIONAL_MESSAGES.getOrDefault(
                        key,
                        "&cMensagem não encontrada: " + key
                )
        );

        Map<String, String> values = new HashMap<>();

        for (int i = 0; i + 1 < replacements.length; i += 2) {
            values.put(replacements[i], replacements[i + 1]);
        }

        Component component = LegacyComponentSerializer.legacyAmpersand().deserialize(message);

        if (values.isEmpty()) {
            return component;
        }

        // Os valores entram como texto puro, em uma única passada: códigos de cor
        // digitados pelo jogador (&c, &k...) não são interpretados e um valor não
        // pode injetar outro placeholder.
        return component.replaceText(
                TextReplacementConfig.builder()
                        .match(Pattern.compile("\\{([a-z-]+)\\}"))
                        .replacement((result, builder) -> {
                            String value = values.get(result.group(1));

                            if (value == null) {
                                return builder;
                            }

                            return Component.text(value);
                        })
                        .build()
        );
    }
    private List<String> validateAliases(YamlConfiguration config) {
        List<String> errors = new ArrayList<>();

        ConfigurationSection aliases = config.getConfigurationSection("aliases");

        if (aliases == null) {
            errors.add("A seção principal 'aliases' não existe ou é inválida.");
            return errors;
        }

        for (String name : aliases.getKeys(false)) {
            String path = "aliases." + name;
            ConfigurationSection section = aliases.getConfigurationSection(name);

            if (!name.matches("[a-z0-9_-]+")) {
                errors.add(path + ": nome inválido. Use letras minúsculas, números, '_' ou '-'.");
            }

            if (name.equalsIgnoreCase("etereaaliases")) {
                errors.add(path + ": este nome é reservado pelo próprio plugin.");
            }
            if (section == null) {
                errors.add(path + ": configuração inválida.");
                continue;
            }

            validateAllowedKeys(
                    section,
                    path,
                    List.of(
                            "permission",
                            "description",
                            "execute",
                            "subcommands",
                            "player-only",
                            "arguments"
                    ),
                    errors
            );

            validateOptionalString(section, "permission", path, errors);
            validateOptionalString(section, "description", path, errors);

            if (section.contains("subcommands")) {
                if (!section.isConfigurationSection("subcommands")) {
                    errors.add(path + ".subcommands: deve ser uma seção YAML.");
                    continue;
                }

                if (section.contains("execute")) {
                    errors.add(path + ": não pode possuir 'execute' e 'subcommands' ao mesmo tempo.");
                }

                if (section.contains("player-only")) {
                    errors.add(path + ".player-only: não tem efeito em aliases com 'subcommands'. "
                            + "Defina 'player-only' em cada subcomando.");
                }

                if (section.contains("arguments")) {
                    errors.add(path + ".arguments: não tem efeito em aliases com 'subcommands'. "
                            + "Defina 'arguments' em cada subcomando.");
                }

                ConfigurationSection subcommands = section.getConfigurationSection("subcommands");

                if (subcommands.getKeys(false).isEmpty()) {
                    errors.add(path + ".subcommands: nenhum subcomando configurado.");
                }

                for (String subName : subcommands.getKeys(false)) {
                    String subPath = path + ".subcommands." + subName;
                    ConfigurationSection sub = subcommands.getConfigurationSection(subName);

                    if (!subName.matches("[a-z0-9_-]+")) {
                        errors.add(subPath + ": nome de subcomando inválido.");
                    }

                    if (sub == null) {
                        errors.add(subPath + ": configuração inválida.");
                        continue;
                    }

                    validateAllowedKeys(
                            sub,
                            subPath,
                            List.of(
                                    "permission",
                                    "execute",
                                    "player-only",
                                    "arguments"
                            ),
                            errors
                    );

                    validateOptionalString(sub, "permission", subPath, errors);
                    validateAction(sub, subPath, errors);
                }
            } else {
                validateAction(section, path, errors);
            }
        }

        return errors;
    }

    private void validateOptionalString(
            ConfigurationSection section,
            String key,
            String path,
            List<String> errors
    ) {
        if (section.contains(key) && !(section.get(key) instanceof String)) {
            errors.add(path + "." + key + ": deve ser um texto.");
        }
    }



    private void validateAction(
            ConfigurationSection section,
            String path,
            List<String> errors
    ) {
        ConfigurationSection execute = section.getConfigurationSection("execute");

        if (execute == null) {
            errors.add(path + ".execute: seção de execução ausente ou inválida.");
            return;
        }

        validateAllowedKeys(
                execute,
                path + ".execute",
                List.of("as", "command"),
                errors
        );

        Object command = execute.get("command");

        if (!(command instanceof String) || ((String) command).isBlank()) {
            errors.add(path + ".execute.command: comando ausente ou inválido.");
        }

        String commandText = command instanceof String
                ? (String) command
                : null;

        Object executionType = execute.get("as");

        if (executionType != null) {
            if (!(executionType instanceof String)) {
                errors.add(path + ".execute.as: deve ser PLAYER ou CONSOLE.");
            } else {
                String type = ((String) executionType).toUpperCase(Locale.ROOT);

                if (!type.equals("PLAYER") && !type.equals("CONSOLE")) {
                    errors.add(path + ".execute.as: tipo inválido. Use PLAYER ou CONSOLE.");
                }
            }
        }

        boolean consoleExecution = executionType instanceof String consoleType
                && consoleType.equalsIgnoreCase("CONSOLE");

        if (section.contains("player-only")
                && !(section.get("player-only") instanceof Boolean)) {
            errors.add(path + ".player-only: deve ser true ou false.");
        }

        if (section.contains("arguments")
                && !section.isConfigurationSection("arguments")) {
            errors.add(path + ".arguments: deve ser uma seção YAML.");
            return;
        }

        ConfigurationSection arguments = section.getConfigurationSection("arguments");

        if (arguments == null) {
            if (consoleExecution && commandText != null && commandText.contains("{args}")) {
                errors.add(path + ".execute.command: '{args}' não é permitido em execução como CONSOLE. "
                        + "Use {arg:N} com tipo explícito em arguments.types ou arguments.players.");
            }

            if (commandText != null) {
                validateCommandPlaceholders(
                        commandText,
                        path,
                        0,
                        List.of(),
                        errors
                );
            }

            return;
        }

        validateAllowedKeys(
                arguments,
                path + ".arguments",
                List.of("required", "defaults", "players", "types"),
                errors
        );

        // Validação da quantidade de argumentos obrigatórios.
        Object required = arguments.get("required");

        int requiredCount = required instanceof Number number
                && number.doubleValue() >= 0
                && number.doubleValue() <= Integer.MAX_VALUE
                && number.doubleValue() == Math.floor(number.doubleValue())
                ? number.intValue()
                : 0;

        if (required != null) {
            if (!(required instanceof Number number)
                    || number.doubleValue() < 0
                    || number.doubleValue() > Integer.MAX_VALUE
                    || number.doubleValue() != Math.floor(number.doubleValue())) {
                errors.add(path + ".arguments.required: deve ser um número inteiro igual ou maior que zero.");
            }
        }

        // Validação dos valores padrão.
        List<Integer> defaultIndexes = new ArrayList<>();
        ConfigurationSection defaults = null;

        Object defaultsObject = arguments.get("defaults");

        if (defaultsObject != null) {
            if (!(defaultsObject instanceof ConfigurationSection)) {
                errors.add(path + ".arguments.defaults: deve ser uma seção YAML.");
            } else {
                defaults = (ConfigurationSection) defaultsObject;

                for (String key : defaults.getKeys(false)) {
                    int index;

                    try {
                        index = Integer.parseInt(key);
                    } catch (NumberFormatException exception) {
                        errors.add(path + ".arguments.defaults." + key
                                + ": a posição deve ser um número inteiro positivo.");
                        continue;
                    }

                    if (index < 1) {
                        errors.add(path + ".arguments.defaults." + key
                                + ": a posição deve ser positiva.");
                        continue;
                    }

                    Object value = defaults.get(key);

                    if (!(value instanceof String) || ((String) value).isBlank()) {
                        errors.add(path + ".arguments.defaults." + key
                                + ": o valor padrão deve ser um texto não vazio.");
                        continue;
                    }

                    if (index <= requiredCount) {
                        errors.add(path + ".arguments.defaults." + key
                                + ": não pode definir valor padrão para argumento obrigatório.");
                        continue;
                    }

                    defaultIndexes.add(index);
                }

                if (!defaultIndexes.isEmpty()) {
                    int maxIndex = 0;

                    for (int index : defaultIndexes) {
                        if (index > maxIndex) {
                            maxIndex = index;
                        }
                    }

                    for (int i = requiredCount + 1; i <= maxIndex; i++) {
                        if (!defaultIndexes.contains(i)) {
                            errors.add(path + ".arguments.defaults: falta definir o argumento " + i + ".");
                        }
                    }
                }
            }
        }

        // Validação das posições de jogadores.
        List<Integer> playerIndexes = new ArrayList<>();
        Object players = arguments.get("players");

        if (players != null) {
            if (!(players instanceof List<?> playerList)) {
                errors.add(path + ".arguments.players: deve ser uma lista de posições.");
            } else {
                for (Object value : playerList) {
                    if (!(value instanceof Number number)
                            || number.doubleValue() < 1
                            || number.doubleValue() > Integer.MAX_VALUE
                            || number.doubleValue() != Math.floor(number.doubleValue())) {
                        errors.add(path + ".arguments.players: todas as posições devem ser números inteiros positivos.");
                        break;
                    }

                    int index = number.intValue();

                    if (playerIndexes.contains(index)) {
                        errors.add(path + ".arguments.players: posição duplicada: " + index + ".");
                        continue;
                    }

                    playerIndexes.add(index);
                    if (index > requiredCount && !defaultIndexes.contains(index)) {
                        errors.add(path + ".arguments.players: posição "
                                + index + " não possui argumento obrigatório ou valor padrão correspondente.");
                    }
                }
            }
        }

        // Validação dos tipos de argumentos.
        Set<Integer> typedIndexes = new HashSet<>(playerIndexes);
        ConfigurationSection types = null;
        List<String> allowedTypes = List.of(
                "PLAYER",
                "INTEGER",
                "BOOLEAN",
                "TEXT"
        );

        Object typesObject = arguments.get("types");

        if (typesObject != null) {
            if (!(typesObject instanceof ConfigurationSection)) {
                errors.add(path + ".arguments.types: deve ser uma seção YAML.");
            } else {
                types = (ConfigurationSection) typesObject;

                for (String key : types.getKeys(false)) {
                    int index;

                    try {
                        index = Integer.parseInt(key);
                    } catch (NumberFormatException exception) {
                        errors.add(path + ".arguments.types." + key
                                + ": a posição deve ser um número inteiro positivo.");
                        continue;
                    }

                    if (index < 1) {
                        errors.add(path + ".arguments.types." + key
                                + ": a posição deve ser positiva.");
                        continue;
                    }

                    if (index > requiredCount && !defaultIndexes.contains(index)) {
                        errors.add(path + ".arguments.types." + key
                                + ": posição não possui argumento obrigatório ou valor padrão correspondente.");
                    }

                    Object value = types.get(key);

                    if (!(value instanceof String)) {
                        errors.add(path + ".arguments.types." + key
                                + ": o tipo deve ser PLAYER, INTEGER, BOOLEAN ou TEXT.");
                        continue;
                    }

                    String argumentType = ((String) value).toUpperCase(Locale.ROOT);

                    if (!allowedTypes.contains(argumentType)) {
                        errors.add(path + ".arguments.types." + key
                                + ": tipo inválido. Use PLAYER, INTEGER, BOOLEAN ou TEXT.");
                        continue;
                    }

                    typedIndexes.add(index);

                    if (playerIndexes.contains(index) && !argumentType.equals("PLAYER")) {
                        errors.add(path + ".arguments.types." + key
                                + ": conflito com arguments.players. Utilize PLAYER ou remova a posição de players.");
                    }

                    // Valida o valor padrão de acordo com o tipo.
                    if (defaults != null && defaults.contains(key)) {
                        String defaultValue = defaults.getString(key, "");

                        boolean valid = switch (argumentType) {
                            case "INTEGER" -> defaultValue.matches("-?\\d+");
                            case "BOOLEAN" -> defaultValue.equalsIgnoreCase("true")
                                    || defaultValue.equalsIgnoreCase("false");
                            default -> true;
                        };

                        if (!valid) {
                            errors.add(path + ".arguments.defaults." + key
                                    + ": valor padrão incompatível com o tipo " + argumentType + ".");
                        }
                    }
                }
            }
        }

        // Segurança: em CONSOLE o jogador nunca pode alimentar o comando com texto não tipado.
        if (consoleExecution && commandText != null) {
            if (commandText.contains("{args}")) {
                errors.add(path + ".execute.command: '{args}' não é permitido em execução como CONSOLE. "
                        + "Use {arg:N} com tipo explícito em arguments.types ou arguments.players.");
            }

            Set<Integer> reported = new HashSet<>();
            Matcher consoleMatcher = Pattern.compile("\\{arg:([1-9]\\d*)\\}").matcher(commandText);

            while (consoleMatcher.find()) {
                int index;

                try {
                    index = Integer.parseInt(consoleMatcher.group(1));
                } catch (NumberFormatException exception) {
                    continue;
                }

                if (!typedIndexes.contains(index) && reported.add(index)) {
                    errors.add(path + ".execute.command: execução como CONSOLE exige tipo explícito "
                            + "(arguments.types ou arguments.players) para o argumento " + index + ".");
                }
            }
        }

        // Valida os placeholders utilizados no comando.
        if (commandText != null) {
            validateCommandPlaceholders(
                    commandText,
                    path,
                    requiredCount,
                    defaultIndexes,
                    errors
            );
        }

    }



    private ConfigurationSection getAlias(String name) {
        return aliasesConfig.getConfigurationSection("aliases." + name);
    }

    // Só aceita nomes válidos: evita que "claim.execute" seja lido como caminho YAML.
    private ConfigurationSection getSubcommand(ConfigurationSection subcommands, String rawName) {
        String name = rawName.toLowerCase(Locale.ROOT);

        if (!name.matches("[a-z0-9_-]+")) {
            return null;
        }

        return subcommands.getConfigurationSection(name);
    }

    private boolean hasPermission(CommandSender sender, ConfigurationSection section) {
        String permission = section.getString("permission", "");

        return permission.isBlank() || sender.hasPermission(permission);
    }

    private boolean registerDynamicAlias(String name) {
        if (commandDispatcher == null) {
            getLogger().severe("Dispatcher de comandos não inicializado.");
            return false;
        }

        if (commandDispatcher.getRoot().getChild(name) != null) {
            getLogger().warning(
                    "Não foi possível registrar /" + name
                            + ": já existe um comando com esse nome."
            );
            return false;
        }

        AliasCommand aliasCommand = new AliasCommand(name);

        LiteralArgumentBuilder<CommandSourceStack> command =
                LiteralArgumentBuilder.literal(name);

        command.requires(source ->
                aliasCommand.canUse(source.getSender())
        );

        command.executes(context -> {
            aliasCommand.execute(context.getSource(), new String[0]);
            return 1;
        });

        command.then(
                RequiredArgumentBuilder.<CommandSourceStack, String>argument(
                        "args",
                        StringArgumentType.greedyString()
                )
                .suggests((context, builder) -> {
                    String remaining = builder.getRemaining();

                    String[] args = remaining.isEmpty()
                            ? new String[]{""}
                            : remaining.split(" ", -1);

                    // As sugestões substituem apenas a última palavra digitada.
                    int lastSpace = remaining.lastIndexOf(' ');
                    SuggestionsBuilder wordBuilder =
                            builder.createOffset(builder.getStart() + lastSpace + 1);
                    String partial = remaining
                            .substring(lastSpace + 1)
                            .toLowerCase(Locale.ROOT);

                    for (String suggestion : aliasCommand.suggest(
                            context.getSource(),
                            args
                    )) {
                        if (suggestion.toLowerCase(Locale.ROOT).startsWith(partial)) {
                            wordBuilder.suggest(suggestion);
                        }
                    }

                    return wordBuilder.buildFuture();
                })
                .executes(context -> {
                    String input = context.getArgument("args", String.class);

                    String[] args = input.isBlank()
                            ? new String[0]
                            : input.trim().split("\\s+");

                    aliasCommand.execute(context.getSource(), args);
                    return 1;
                })
        );

        commandDispatcher.register(command);

        return true;
    }

    private void refreshPlayerCommands() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            player.updateCommands();
        }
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
                sender.sendMessage(getMessage("no-permission"));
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
                sender.sendMessage(getMessage("help-title"));

                for (String name : Objects.requireNonNull(subcommands).getKeys(false)) {
                    ConfigurationSection sub = subcommands.getConfigurationSection(name);

                    if (sub != null && hasPermission(sender, sub)) {
                        sender.sendMessage(getMessage(
                            "help-entry",
                            "alias", aliasName,
                            "subcommand", name
                        ));
                    }
                }

                return;
            }

            ConfigurationSection sub = getSubcommand(subcommands, args[0]);

            if (sub == null) {
                sender.sendMessage(getMessage(
                    "unknown-subcommand",
                    "alias", aliasName
                ));
                return;
            }

            if (!hasPermission(sender, sub)) {
                sender.sendMessage(getMessage("no-subcommand-permission"));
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
                sender.sendMessage(getMessage("player-only"));
                return;
            }

            // Valida os argumentos antes de aplicar os valores padrão.
            int required = section.getInt("arguments.required", 0);

            if (args.length < required) {
                sender.sendMessage(getMessage(
                        "insufficient-arguments",
                        "required", String.valueOf(required)
                ));
                return;
            }

            // Aplica os valores padrão.
            ConfigurationSection defaults = section.getConfigurationSection("arguments.defaults");

            if (defaults != null) {
                int maxIndex = args.length;

                for (String key : defaults.getKeys(false)) {
                    int index = Integer.parseInt(key);

                    if (index > maxIndex) {
                        maxIndex = index;
                    }
                }

                String[] finalArgs = new String[maxIndex];

                System.arraycopy(args, 0, finalArgs, 0, args.length);

                for (String key : defaults.getKeys(false)) {
                    int index = Integer.parseInt(key);

                    if (index > args.length) {
                        finalArgs[index - 1] = defaults.getString(key);
                    }
                }

                args = finalArgs;
            }

            // Valida os tipos dos argumentos.
            ConfigurationSection types = section.getConfigurationSection("arguments.types");

            if (types != null) {
                for (String key : types.getKeys(false)) {
                    int index = Integer.parseInt(key);

                    if (index < 1 || index > args.length) {
                        continue;
                    }

                    String value = args[index - 1];
                    String type = types.getString(key, "TEXT").toUpperCase(Locale.ROOT);

                    boolean valid = switch (type) {
                        case "PLAYER" -> Bukkit.getPlayerExact(value) != null;
                        case "INTEGER" -> value.matches("-?\\d+");
                        case "BOOLEAN" -> value.equalsIgnoreCase("true")
                                || value.equalsIgnoreCase("false");
                        case "TEXT" -> true;
                        default -> false;
                    };

                    if (!valid) {
                        sender.sendMessage(getMessage(
                                "invalid-argument-type",
                                "index", String.valueOf(index),
                                "type", type,
                                "value", value
                        ));
                        return;
                    }
                }
            }

            // Valida os jogadores.
            List<Integer> playerArguments = section.getIntegerList("arguments.players");

            for (int index : playerArguments) {
                if (index < 1 || index > args.length) {
                    continue;
                }

                String playerName = args[index - 1];

                if (Bukkit.getPlayerExact(playerName) == null) {
                    sender.sendMessage(getMessage(
                            "player-not-found",
                            "player", playerName
                    ));
                    return;
                }
            }

            ConfigurationSection execute = section.getConfigurationSection("execute");

            if (execute == null) {
                sender.sendMessage(getMessage("no-action"));
                return;
            }

            String command = execute.getString("command", "");

            if (command.isBlank()) {
                sender.sendMessage(getMessage("missing-command"));
                return;
            }

            // Substitui os placeholders sem interpretar o conteúdo dos argumentos.
            Pattern placeholderPattern =
                    Pattern.compile("\\{(args|arg:([1-9]\\d*))}");

            Matcher commandMatcher = placeholderPattern.matcher(command);
            StringBuffer expandedCommand = new StringBuffer();

            while (commandMatcher.find()) {
                String replacement;

                if (commandMatcher.group(1).equals("args")) {
                    replacement = String.join(" ", args);
                } else {
                    int index;

                    try {
                        index = Integer.parseInt(commandMatcher.group(2));
                    } catch (NumberFormatException exception) {
                        getLogger().warning(
                                "Placeholder com índice inválido em: "
                                        + section.getCurrentPath()
                        );
                        return;
                    }

                    if (index > args.length) {
                        getLogger().warning(
                                "Placeholder sem argumento correspondente: "
                                        + commandMatcher.group()
                                        + " em "
                                        + section.getCurrentPath()
                        );
                        return;
                    }

                    replacement = args[index - 1];
                }

                commandMatcher.appendReplacement(
                        expandedCommand,
                        Matcher.quoteReplacement(replacement)
                );
            }

            commandMatcher.appendTail(expandedCommand);
            command = expandedCommand.toString();

            command = command.trim();

            if (command.startsWith("/")) {
                command = command.substring(1);
            }

            String executionType = execute.getString("as", "PLAYER").toUpperCase(Locale.ROOT);

            try {
                switch (executionType) {
                    case "PLAYER" -> {
                        if (!(sender instanceof Player player)) {
                            sender.sendMessage(getMessage("player-required"));
                            return;
                        }

                        if (!player.isOnline()) {
                            getLogger().warning(
                                    "Execução cancelada: jogador desconectado. Alias: "
                                            + section.getCurrentPath()
                            );
                            return;
                        }

                        player.performCommand(command);
                    }

                    case "CONSOLE" -> {
                        boolean executed = Bukkit.dispatchCommand(
                                Bukkit.getConsoleSender(),
                                command
                        );

                        if (!executed) {
                            getLogger().warning(
                                    "O comando de destino não foi encontrado ou não pôde ser executado: "
                                            + section.getCurrentPath()
                            );
                        }
                    }

                    default -> sender.sendMessage(getMessage(
                            "invalid-execution-type",
                            "type", executionType
                    ));
                }

            } catch (RuntimeException exception) {
                getLogger().log(
                        java.util.logging.Level.SEVERE,
                        "Erro ao executar o alias: " + section.getCurrentPath(),
                        exception
                );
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

            String partial = args.length == 0 ? "" : args[args.length - 1];
            ConfigurationSection subcommands = root.getConfigurationSection("subcommands");

            // Alias sem subcomandos: a posição do argumento é o tamanho de args.
            if (subcommands == null) {
                if (args.length > 0) {
                    suggestArgument(root, args.length, partial, suggestions);
                }

                return suggestions;
            }

            // Sugestões dos subcomandos.
            if (args.length <= 1) {
                String lowerPartial = partial.toLowerCase(Locale.ROOT);

                for (String name : subcommands.getKeys(false)) {
                    ConfigurationSection sub = subcommands.getConfigurationSection(name);

                    if (sub != null
                            && hasPermission(sender, sub)
                            && name.toLowerCase(Locale.ROOT).startsWith(lowerPartial)) {
                        suggestions.add(name);
                    }
                }

                return suggestions;
            }

            ConfigurationSection sub = getSubcommand(subcommands, args[0]);

            if (sub == null || !hasPermission(sender, sub)) {
                return suggestions;
            }

            // args[0] é o subcomando; os argumentos começam na posição 1.
            suggestArgument(sub, args.length - 1, partial, suggestions);

            return suggestions;
        }

        private void suggestArgument(
                ConfigurationSection section,
                int index,
                String partial,
                List<String> suggestions
        ) {
            String lowerPartial = partial.toLowerCase(Locale.ROOT);

            ConfigurationSection types = section.getConfigurationSection("arguments.types");
            String type = types != null
                    ? types.getString(String.valueOf(index), "")
                    : "";

            boolean playerArgument = section.getIntegerList("arguments.players").contains(index)
                    || "PLAYER".equalsIgnoreCase(type);

            if (playerArgument) {
                for (Player player : Bukkit.getOnlinePlayers()) {
                    if (player.getName().toLowerCase(Locale.ROOT).startsWith(lowerPartial)) {
                        suggestions.add(player.getName());
                    }
                }
            }

            if ("BOOLEAN".equalsIgnoreCase(type)) {
                suggestBoolean(suggestions, partial);
            }

            // Sugere o valor padrão configurado para a posição.
            String defaultValue = section.getString("arguments.defaults." + index);

            if (defaultValue != null
                    && defaultValue.toLowerCase(Locale.ROOT).startsWith(lowerPartial)
                    && !suggestions.contains(defaultValue)) {
                suggestions.add(defaultValue);
            }
        }

        private void suggestBoolean(
                List<String> suggestions,
                String partial
        ) {
            String normalized = partial.toLowerCase(Locale.ROOT);

            if ("true".startsWith(normalized)) {
                suggestions.add("true");
            }

            if ("false".startsWith(normalized)) {
                suggestions.add("false");
            }
        }

    }
    private void validateCommandPlaceholders(
            String command,
            String path,
            int requiredCount,
            List<Integer> defaultIndexes,
            List<String> errors
    ) {
        Pattern pattern = Pattern.compile("\\{([^{}]*)\\}");
        Matcher matcher = pattern.matcher(command);

        while (matcher.find()) {
            String placeholder = matcher.group(1);

            if (placeholder.equals("args")) {
                continue;
            }

            if (placeholder.matches("arg:[1-9]\\d*")) {
                int index;

                try {
                    index = Integer.parseInt(placeholder.substring(4));
                } catch (NumberFormatException exception) {
                    errors.add(path + ".execute.command: placeholder '{" + placeholder
                            + "}' possui uma posição muito grande.");
                    continue;
                }

                if (index > requiredCount && !defaultIndexes.contains(index)) {
                    errors.add(path + ".execute.command: placeholder '{" + placeholder
                            + "}' utiliza uma posição de argumento inexistente.");
                }

                continue;
            }

            errors.add(path + ".execute.command: placeholder desconhecido '{" 
                    + placeholder + "}'.");
        }

        String remaining = pattern.matcher(command).replaceAll("");

        if (remaining.contains("{") || remaining.contains("}")) {
            errors.add(path + ".execute.command: existem chaves incompletas ou malformadas.");
        }
    }

    private class ReloadCommand implements BasicCommand {

        @Override
        public String permission() {
            return "etereaaliases.admin";
        }

        @Override
        public void execute(CommandSourceStack source, String[] args) {
            CommandSender sender = source.getSender();

            if (args.length != 1 || !args[0].equalsIgnoreCase("reload")) {
                sender.sendMessage(EtereaAliases.this.getMessage("reload-usage"));
                return;
            }

            try {
                if (!loadConfigurations()) {
                    sender.sendMessage(EtereaAliases.this.getMessage("reload-failure"));
                    return;
                }

                updateAliasChanges();

                sender.sendMessage(EtereaAliases.this.getMessage("reload-success"));

                for (String conflict : conflictedAliases) {
                    sender.sendMessage(EtereaAliases.this.getMessage(
                            "reload-conflict",
                            "alias", conflict
                    ));
                }

                getLogger().info("Configurações recarregadas com sucesso.");

                if (!pendingAliases.isEmpty()) {
                    getLogger().info(
                            "Aliases adicionados dinamicamente: "
                                    + String.join(", ", pendingAliases)
                    );
                }

                if (!removedAliases.isEmpty()) {
                    getLogger().info(
                            "Aliases desativados: "
                                    + String.join(", ", removedAliases)
                    );
                }

                if (!reactivatedAliases.isEmpty()) {
                    getLogger().info(
                            "Aliases reativados: "
                                    + String.join(", ", reactivatedAliases)
                    );
                }

                if (pendingAliases.isEmpty()
                        && removedAliases.isEmpty()
                        && reactivatedAliases.isEmpty()) {
                    getLogger().info(
                            "Nenhuma alteração estrutural nos aliases."
                    );
                }

            } catch (RuntimeException exception) {
                sender.sendMessage(EtereaAliases.this.getMessage("reload-failure"));

                getLogger().log(
                        java.util.logging.Level.SEVERE,
                        "Erro inesperado durante o reload do EtereaAliases.",
                        exception
                );
            }
        }

        @Override
        public Collection<String> suggest(CommandSourceStack source, String[] args) {
            if (args.length <= 1 && source.getSender().hasPermission("etereaaliases.admin")) {
                return List.of("reload");
            }

            return List.of();
        }
    }
    
    private void validateConfigVersion(
            YamlConfiguration config,
            String fileName,
            List<String> errors
    ) {
        Object versionObject = config.get("config-version");

        if (!(versionObject instanceof Number number)
                || number.doubleValue() < 1
                || number.doubleValue() != Math.floor(number.doubleValue())) {
            errors.add(fileName + ": 'config-version' deve ser um número inteiro positivo.");
            return;
        }

        int version = number.intValue();

        if (version > CONFIG_VERSION) {
            errors.add(fileName + ": versão " + version
                    + " incompatível. Versão máxima suportada: " + CONFIG_VERSION + ".");
        } else if (version < CONFIG_VERSION) {
            errors.add(fileName + ": configuração desatualizada. Versão atual: "
                    + version + ". Versão necessária: " + CONFIG_VERSION + ".");
        }
    }

    private int getConfigVersion(YamlConfiguration config) {
        if (!config.contains("config-version")) {
            return 0;
        }

        Object version = config.get("config-version");

        if (!(version instanceof Number number)
                || number.doubleValue() < 0
                || number.doubleValue() != Math.floor(number.doubleValue())
                || number.doubleValue() > Integer.MAX_VALUE) {
            return -1;
        }

        return number.intValue();
    }

    private boolean migrateConfiguration(
            YamlConfiguration config,
            String fileName,
            List<String> errors
    ) {
        int version = getConfigVersion(config);

        if (version == -1) {
            errors.add(fileName + ": versão de configuração inválida.");
            return false;
        }

        if (version > CONFIG_VERSION) {
            return true;
        }

        while (version < CONFIG_VERSION) {
            switch (version) {
                case 0 -> {
                    config.set("config-version", 1);
                    version = 1;

                    getLogger().info(
                            fileName + ": configuração migrada para a versão 1."
                    );
                }

                default -> {
                    errors.add(
                            fileName + ": não existe migração disponível da versão "
                                    + version + "."
                    );
                    return false;
                }
            }
        }

        return true;
    }

    private boolean saveMigratedConfigurations(
            YamlConfiguration aliases,
            YamlConfiguration messages,
            boolean migrateAliases,
            boolean migrateMessages
    ) {
        List<File> files = new ArrayList<>();
        List<File> temporaryFiles = new ArrayList<>();
        List<File> rollbackFiles = new ArrayList<>();
        List<File> committedFiles = new ArrayList<>();

        if (migrateAliases) {
            files.add(aliasesFile);
            temporaryFiles.add(new File(getDataFolder(), "aliases.yml.tmp"));
            rollbackFiles.add(new File(getDataFolder(), "aliases.yml.rollback"));
        }

        if (migrateMessages) {
            files.add(messagesFile);
            temporaryFiles.add(new File(getDataFolder(), "messages.yml.tmp"));
            rollbackFiles.add(new File(getDataFolder(), "messages.yml.rollback"));
        }

        try {
            // Prepara os arquivos temporários e as cópias de recuperação.
            for (int i = 0; i < files.size(); i++) {
                File original = files.get(i);
                File temporary = temporaryFiles.get(i);
                File rollback = rollbackFiles.get(i);

                YamlConfiguration config = original.equals(aliasesFile)
                        ? aliases
                        : messages;

                config.save(temporary);

                java.nio.file.Files.copy(
                        original.toPath(),
                        rollback.toPath(),
                        java.nio.file.StandardCopyOption.REPLACE_EXISTING
                );

                File backup = new File(
                        getDataFolder(),
                        original.getName() + ".backup"
                );

                if (!backup.exists()) {
                    java.nio.file.Files.copy(
                            original.toPath(),
                            backup.toPath()
                    );
                }
            }

            // Substitui os originais somente depois de preparar tudo.
            for (int i = 0; i < files.size(); i++) {
                try {
                    java.nio.file.Files.move(
                            temporaryFiles.get(i).toPath(),
                            files.get(i).toPath(),
                            java.nio.file.StandardCopyOption.REPLACE_EXISTING,
                            java.nio.file.StandardCopyOption.ATOMIC_MOVE
                    );
                } catch (java.nio.file.AtomicMoveNotSupportedException exception) {
                    java.nio.file.Files.move(
                            temporaryFiles.get(i).toPath(),
                            files.get(i).toPath(),
                            java.nio.file.StandardCopyOption.REPLACE_EXISTING
                    );
                }

                committedFiles.add(files.get(i));
            }

            return true;

        } catch (IOException exception) {
            getLogger().severe(
                    "Falha ao salvar configurações migradas: "
                            + exception.getMessage()
            );

            // Restaura os arquivos que já foram substituídos.
            for (int i = 0; i < committedFiles.size(); i++) {
                try {
                    java.nio.file.Files.copy(
                            rollbackFiles.get(i).toPath(),
                            committedFiles.get(i).toPath(),
                            java.nio.file.StandardCopyOption.REPLACE_EXISTING
                    );
                } catch (IOException rollbackException) {
                    getLogger().severe(
                            "ERRO CRÍTICO: não foi possível restaurar "
                                    + committedFiles.get(i).getName()
                    );
                }
            }

            return false;

        } finally {
            for (File file : temporaryFiles) {
                try {
                    java.nio.file.Files.deleteIfExists(file.toPath());
                } catch (IOException ignored) {
                }
            }

            for (File file : rollbackFiles) {
                try {
                    java.nio.file.Files.deleteIfExists(file.toPath());
                } catch (IOException ignored) {
                }
            }
        }
    }

    private void validateAllowedKeys(
            ConfigurationSection section,
            String path,
            List<String> allowedKeys,
            List<String> errors
    ) {
        for (String key : section.getKeys(false)) {
            if (!allowedKeys.contains(key)) {
                errors.add(
                        path + "." + key + ": propriedade desconhecida."
                );
            }
        }
    }

    private void updateAliasChanges() {
        pendingAliases.clear();
        removedAliases.clear();
        reactivatedAliases.clear();
        conflictedAliases.clear();

        if (commandDispatcher == null) {
            getLogger().severe("Dispatcher de comandos não inicializado.");
            return;
        }

        ConfigurationSection aliases =
                aliasesConfig.getConfigurationSection("aliases");

        List<String> configuredAliases = aliases != null
                ? new ArrayList<>(aliases.getKeys(false))
                : new ArrayList<>();

        boolean commandsChanged = false;

        for (String name : configuredAliases) {
            // Alias que já teve nó registrado e voltou para o arquivo.
            if (disabledAliases.remove(name)) {
                reactivatedAliases.add(name);
                commandsChanged = true;

                getLogger().info("Alias reativado: /" + name);
                continue;
            }

            if (registeredAliases.contains(name)) {
                continue;
            }

            if (registerDynamicAlias(name)) {
                registeredAliases.add(name);
                pendingAliases.add(name);
                commandsChanged = true;

                getLogger().info("Alias registrado dinamicamente: /" + name);
            } else {
                conflictedAliases.add(name);
            }
        }

        // Os nós do Brigadier não podem ser removidos: o alias fica oculto
        // (canUse retorna false) até voltar para o arquivo.
        for (String name : registeredAliases) {
            if (!configuredAliases.contains(name) && !disabledAliases.contains(name)) {
                disabledAliases.add(name);
                removedAliases.add(name);
                commandsChanged = true;
            }
        }

        // Atualiza os comandos enviados aos jogadores.
        if (commandsChanged) {
            refreshPlayerCommands();
        }
    }

}