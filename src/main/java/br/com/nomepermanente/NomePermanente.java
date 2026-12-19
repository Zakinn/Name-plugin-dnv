package br.com.nomepermanente;

import net.md_5.bungee.api.chat.ClickEvent;
import net.md_5.bungee.api.chat.HoverEvent;
import net.md_5.bungee.api.chat.TextComponent;
import net.md_5.bungee.api.chat.hover.content.Text;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.OfflinePlayer;
import org.bukkit.Sound;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;

import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

public class NomePermanente extends JavaPlugin implements Listener, CommandExecutor {

    private File nomesFile;
    private FileConfiguration nomesConfig;

    private final Set<UUID> semNome = new HashSet<>();
    private final Map<UUID, String> confirmacaoPendente = new HashMap<>();
    private final Map<UUID, BukkitTask> tarefasTitulo = new HashMap<>();

    private int tamanhoMinimo;
    private int tamanhoMaximo;
    private Pattern regexPermitido;
    private boolean bloquearDuplicados;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        carregarConfiguracoes();
        carregarArquivoNomes();

        getServer().getPluginManager().registerEvents(this, this);

        registrarComando("nome");
        registrarComando("nomeconfirmar");
        registrarComando("nomenegar");
        registrarComando("nomereset");

        // Caso o plugin seja recarregado com jogadores online
        for (Player player : Bukkit.getOnlinePlayers()) {
            verificarJogador(player);
        }

        getLogger().info("NomePermanente ativado com sucesso!");
    }

    @Override
    public void onDisable() {
        for (BukkitTask task : tarefasTitulo.values()) {
            if (task != null) {
                task.cancel();
            }
        }
        tarefasTitulo.clear();
        salvarArquivoNomes();
    }

    private void registrarComando(String nome) {
        if (getCommand(nome) != null) {
            getCommand(nome).setExecutor(this);
        }
    }

    private void carregarConfiguracoes() {
        FileConfiguration cfg = getConfig();
        tamanhoMinimo = cfg.getInt("tamanho-minimo", 3);
        tamanhoMaximo = cfg.getInt("tamanho-maximo", 16);
        String regex = cfg.getString("regex-permitido", "^[\\p{L}0-9_ ]+$");
        regexPermitido = Pattern.compile(regex);
        bloquearDuplicados = cfg.getBoolean("bloquear-duplicados", true);
    }

    private void carregarArquivoNomes() {
        if (!getDataFolder().exists()) {
            getDataFolder().mkdirs();
        }
        nomesFile = new File(getDataFolder(), "nomes.yml");
        if (!nomesFile.exists()) {
            try {
                nomesFile.createNewFile();
            } catch (IOException e) {
                getLogger().severe("Nao foi possivel criar nomes.yml: " + e.getMessage());
            }
        }
        nomesConfig = YamlConfiguration.loadConfiguration(nomesFile);
    }

    private void salvarArquivoNomes() {
        try {
            if (nomesConfig != null && nomesFile != null) {
                nomesConfig.save(nomesFile);
            }
        } catch (IOException e) {
            getLogger().severe("Nao foi possivel salvar nomes.yml: " + e.getMessage());
        }
    }

    private String msg(String chave) {
        String raw = getConfig().getString("mensagens." + chave, "");
        return ChatColor.translateAlternateColorCodes('&', raw);
    }

    private String getNomeSalvo(UUID uuid) {
        return nomesConfig.getString("nomes." + uuid.toString());
    }

    private boolean nomeEmUso(String nomeEscolhido, UUID ignorarUuid) {
        if (!bloquearDuplicados) {
            return false;
        }
        ConfigurationSection section = nomesConfig.getConfigurationSection("nomes");
        if (section == null) {
            return false;
        }
        for (String key : section.getKeys(false)) {
            if (ignorarUuid != null && key.equalsIgnoreCase(ignorarUuid.toString())) {
                continue;
            }
            String salvo = section.getString(key);
            if (salvo != null && salvo.equalsIgnoreCase(nomeEscolhido)) {
                return true;
            }
        }
        return false;
    }

    private void aplicarNome(Player player, String nome) {
        // Mantem o UUID e o icone da skin no Tab, alterando apenas o texto exibido
        player.setPlayerListName(nome);
        player.setDisplayName(nome);
    }

    private void verificarJogador(Player player) {
        UUID uuid = player.getUniqueId();
        String salvo = getNomeSalvo(uuid);

        if (salvo != null && !salvo.isBlank()) {
            semNome.remove(uuid);
            confirmacaoPendente.remove(uuid);
            pararTitulo(uuid);
            aplicarNome(player, salvo);
        } else {
            semNome.add(uuid);
            player.sendMessage(msg("aviso-entrada"));
            iniciarTituloPendente(player);
        }
    }

    private void iniciarTituloPendente(Player player) {
        UUID uuid = player.getUniqueId();
        pararTitulo(uuid);

        BukkitTask task = new BukkitRunnable() {
            @Override
            public void run() {
                if (!player.isOnline() || !semNome.contains(uuid)) {
                    cancel();
                    tarefasTitulo.remove(uuid);
                    return;
                }
                player.sendTitle(
                        msg("titulo-escolher"),
                        msg("subtitulo-escolher"),
                        0,
                        50,
                        10
                );
            }
        }.runTaskTimer(this, 5L, 40L);

        tarefasTitulo.put(uuid, task);
    }

    private void pararTitulo(UUID uuid) {
        BukkitTask anterior = tarefasTitulo.remove(uuid);
        if (anterior != null) {
            anterior.cancel();
        }
    }

    private void enviarConfirmacao(Player player, String nomeEscolhido) {
        String textoTopo = msg("confirmacao-titulo").replace("%nome%", nomeEscolhido);
        player.sendMessage("");
        player.sendMessage(textoTopo);

        TextComponent confirmar = new TextComponent(msg("botao-confirmar"));
        confirmar.setClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/nomeconfirmar"));
        confirmar.setHoverEvent(new HoverEvent(
                HoverEvent.Action.SHOW_TEXT,
                new Text(msg("botao-confirmar-hover").replace("%nome%", nomeEscolhido))
        ));

        TextComponent espaco = new TextComponent("    ");

        TextComponent negar = new TextComponent(msg("botao-negar"));
        negar.setClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/nomenegar"));
        negar.setHoverEvent(new HoverEvent(
                HoverEvent.Action.SHOW_TEXT,
                new Text(msg("botao-negar-hover"))
        ));

        player.spigot().sendMessage(confirmar, espaco, negar);
        player.sendMessage("");
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        String cmd = command.getName().toLowerCase();

        if (cmd.equals("nomereset")) {
            if (!sender.hasPermission("nomepermanente.admin")) {
                sender.sendMessage(ChatColor.RED + "Você não tem permissão para usar este comando.");
                return true;
            }
            if (args.length < 1) {
                sender.sendMessage(ChatColor.RED + "Use: /nomereset <jogador>");
                return true;
            }
            String alvoNome = args[0];
            Player online = Bukkit.getPlayerExact(alvoNome);
            UUID alvoUuid;

            if (online != null) {
                alvoUuid = online.getUniqueId();
            } else {
                @SuppressWarnings("deprecation")
                OfflinePlayer offline = Bukkit.getOfflinePlayer(alvoNome);
                alvoUuid = offline.getUniqueId();
            }

            if (getNomeSalvo(alvoUuid) == null) {
                sender.sendMessage(ChatColor.YELLOW + "Esse jogador ainda não tinha um nome permanente salvo.");
                return true;
            }

            nomesConfig.set("nomes." + alvoUuid.toString(), null);
            salvarArquivoNomes();

            if (online != null) {
                online.setPlayerListName(online.getName());
                online.setDisplayName(online.getName());
                verificarJogador(online);
            }

            sender.sendMessage(ChatColor.GREEN + "Nome permanente de " + alvoNome + " resetado com sucesso.");
            return true;
        }

        if (!(sender instanceof Player player)) {
            sender.sendMessage("Este comando só pode ser usado por jogadores.");
            return true;
        }

        UUID uuid = player.getUniqueId();

        if (cmd.equals("nome")) {
            String salvo = getNomeSalvo(uuid);
            if (salvo != null && !salvo.isBlank()) {
                player.sendMessage(msg("ja-possui-nome").replace("%nome%", salvo));
                return true;
            }

            if (args.length == 0) {
                player.sendMessage(msg("uso-correto"));
                return true;
            }

            String escolhido = String.join(" ", args).trim();

            if (escolhido.length() < tamanhoMinimo || escolhido.length() > tamanhoMaximo) {
                player.sendMessage(
                        msg("tamanho-invalido")
                                .replace("%min%", String.valueOf(tamanhoMinimo))
                                .replace("%max%", String.valueOf(tamanhoMaximo))
                );
                return true;
            }

            if (!regexPermitido.matcher(escolhido).matches()) {
                player.sendMessage(msg("caracteres-invalidos"));
                return true;
            }

            if (nomeEmUso(escolhido, uuid)) {
                player.sendMessage(msg("nome-em-uso").replace("%nome%", escolhido));
                return true;
            }

            confirmacaoPendente.put(uuid, escolhido);
            enviarConfirmacao(player, escolhido);
            return true;
        }

        if (cmd.equals("nomeconfirmar")) {
            String pendente = confirmacaoPendente.get(uuid);
            if (pendente == null) {
                player.sendMessage(msg("sem-pendente"));
                return true;
            }

            if (getNomeSalvo(uuid) != null) {
                confirmacaoPendente.remove(uuid);
                player.sendMessage(msg("ja-possui-nome").replace("%nome%", getNomeSalvo(uuid)));
                return true;
            }

            if (nomeEmUso(pendente, uuid)) {
                confirmacaoPendente.remove(uuid);
                player.sendMessage(msg("nome-em-uso").replace("%nome%", pendente));
                return true;
            }

            nomesConfig.set("nomes." + uuid.toString(), pendente);
            salvarArquivoNomes();

            confirmacaoPendente.remove(uuid);
            semNome.remove(uuid);
            pararTitulo(uuid);

            aplicarNome(player, pendente);
            player.sendMessage(msg("sucesso-chat").replace("%nome%", pendente));
            player.sendTitle(
                    msg("sucesso-titulo"),
                    msg("sucesso-subtitulo").replace("%nome%", pendente),
                    5,
                    50,
                    15
            );
            player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.8f, 1.0f);
            return true;
        }

        if (cmd.equals("nomenegar")) {
            if (!confirmacaoPendente.containsKey(uuid)) {
                player.sendMessage(msg("sem-pendente"));
                return true;
            }

            confirmacaoPendente.remove(uuid);
            player.sendMessage(msg("negado-chat"));
            player.sendTitle(
                    msg("titulo-escolher"),
                    msg("subtitulo-escolher"),
                    0,
                    60,
                    10
            );
            player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, 0.8f, 0.8f);
            return true;
        }

        return false;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        // Pequeno atraso garante que o Tab ja esteja carregado ao aplicar o nome
        Bukkit.getScheduler().runTaskLater(this, () -> {
            if (player.isOnline()) {
                verificarJogador(player);
            }
        }, 5L);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        UUID uuid = event.getPlayer().getUniqueId();
        pararTitulo(uuid);
        confirmacaoPendente.remove(uuid);
        semNome.remove(uuid);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {
        Player player = event.getPlayer();
        if (!semNome.contains(player.getUniqueId())) {
            return;
        }

        Location from = event.getFrom();
        Location to = event.getTo();
        if (to == null) {
            return;
        }

        // Bloqueia deslocamento (X, Y, Z), permitindo apenas girar a camera
        if (from.getX() != to.getX() || from.getY() != to.getY() || from.getZ() != to.getZ()) {
            Location travado = from.clone();
            travado.setYaw(to.getYaw());
            travado.setPitch(to.getPitch());
            event.setTo(travado);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onCommand(PlayerCommandPreprocessEvent event) {
        Player player = event.getPlayer();
        if (!semNome.contains(player.getUniqueId())) {
            return;
        }

        String msg = event.getMessage().toLowerCase().trim();
        if (msg.equals("/nome")
                || msg.startsWith("/nome ")
                || msg.equals("/nomeconfirmar")
                || msg.equals("/nomenegar")) {
            return;
        }

        event.setCancelled(true);
        player.sendMessage(msg("comando-bloqueado"));
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onChat(AsyncPlayerChatEvent event) {
        Player player = event.getPlayer();
        UUID uuid = player.getUniqueId();

        if (semNome.contains(uuid)) {
            event.setCancelled(true);
            player.sendMessage(msg("comando-bloqueado"));
            return;
        }

        String salvo = getNomeSalvo(uuid);
        if (salvo != null && !salvo.isBlank()) {
            event.setFormat("<" + salvo + "> %2$s");
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onBlockBreak(BlockBreakEvent event) {
        if (semNome.contains(event.getPlayer().getUniqueId())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onBlockPlace(BlockPlaceEvent event) {
        if (semNome.contains(event.getPlayer().getUniqueId())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onDrop(PlayerDropItemEvent event) {
        if (semNome.contains(event.getPlayer().getUniqueId())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onDamage(EntityDamageEvent event) {
        if (event.getEntity() instanceof Player player && semNome.contains(player.getUniqueId())) {
            event.setCancelled(true);
        }
    }
}
