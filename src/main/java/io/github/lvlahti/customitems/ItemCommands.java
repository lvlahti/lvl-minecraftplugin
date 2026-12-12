package io.github.lvlahti.customitems;

import com.google.gson.JsonObject;
import java.util.*;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;

final class ItemCommands {
    private final CustomItems plugin;
    private final Map<String,Grant> grants=new HashMap<>();
    private final Set<UUID> running=new HashSet<>();

    record Grant(String command,String permission) {
        Grant {
            if (!command.matches("[a-z0-9_.-]+:[a-z0-9_.-]+( .+)?")
                    || !permission.matches("[a-zA-Z0-9_-]+(\\.[a-zA-Z0-9_-]+)+"))
                throw new IllegalArgumentException("Expected a namespaced command and a specific permission");
        }
    }

    ItemCommands(CustomItems plugin) {
        this.plugin=plugin;
        for (var entry:plugin.getConfig().getMapList("command-grants")) {
            try {
                String input=normalize((String)entry.get("input"));
                String command=normalize((String)entry.get("command"));
                var grant=new Grant(command, (String)entry.get("permission"));
                if (!input.equals(command) && !input.equals(command.substring(command.indexOf(':')+1)))
                    throw new IllegalArgumentException("Input must match the command and arguments");
                grants.put(input,grant);
                grants.put(command,grant);
            } catch (RuntimeException ex) { plugin.getLogger().warning("Invalid command-grants entry ignored."); }
        }
    }
    static String normalize(String raw) {
        if (raw==null || raw.length()>256 || raw.codePoints().anyMatch(Character::isISOControl))
            throw new IllegalArgumentException("Invalid command");
        String line=raw.strip();
        if (line.startsWith("/")) line=line.substring(1);
        if (!line.matches("[a-zA-Z0-9_.:-]+( .+)?")) throw new IllegalArgumentException("Invalid command");
        return line;
    }
    static boolean restricted(JsonObject rule) {
        return !rule.has("requirePermission") || !rule.get("requirePermission").isJsonPrimitive()
                || !rule.getAsJsonPrimitive("requirePermission").isBoolean() || rule.get("requirePermission").getAsBoolean();
    }
    String validate(JsonObject rule) {
        String line=normalize(rule.get("value").getAsString());
        if (!restricted(rule) && !grants.containsKey(line)) throw new IllegalArgumentException("No server grant for this command");
        return line;
    }
    boolean execute(Player p,JsonObject rule) {
        if (!p.isOnline() || !running.add(p.getUniqueId())) return false;
        try {
            String line=validate(rule);
            Grant grant=restricted(rule)?null:grants.get(line);
            String dispatch=grant==null?line:grant.command();
            var event=new PlayerCommandPreprocessEvent(p,"/"+dispatch);
            if (!event.callEvent() || !event.getMessage().equals("/"+dispatch) || !p.isOnline()) return false;
            if (grant==null) return p.performCommand(dispatch);
            String[] parts=dispatch.split(" ");
            var command=Bukkit.getPluginCommand(parts[0]);
            if (command==null || !command.getPlugin().isEnabled()
                    || !command.getPlugin().getName().equalsIgnoreCase(parts[0].split(":")[0])) {
                p.sendActionBar(Design.colored("&cItem command plugin unavailable."));
                return false;
            }
            var attachment=p.addAttachment(plugin,grant.permission(),true);
            try {
                if (!p.hasPermission(grant.permission()) || !command.testPermission(p)) return false;
                return command.execute(p,parts[0].split(":")[1],Arrays.copyOfRange(parts,1,parts.length));
            } finally { attachment.remove(); }
        } catch (RuntimeException ex) {
            p.sendActionBar(Design.colored("&cItem command unavailable. Check server settings."));
            return false;
        } finally { running.remove(p.getUniqueId()); }
    }
}
