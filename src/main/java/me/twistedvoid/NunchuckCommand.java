package me.twistedvoid;

import java.util.Arrays;
import java.util.List;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

public final class NunchuckCommand implements TabExecutor {
    private final Nunchucks nunchucks;

    public NunchuckCommand(Nunchucks nunchucks) { this.nunchucks = nunchucks; }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length < 1) return false;
        Player target = args.length > 1 ? Bukkit.getPlayerExact(args[1])
                : sender instanceof Player p ? p : null;
        if (target == null) {
            sender.sendMessage("Player not found.");
            return true;
        }
        String wanted = args[0].toUpperCase();
        if (wanted.equals("GOLD")) wanted = "GOLDEN";
        if (wanted.equals("WOOD")) wanted = "WOODEN";
        boolean gave = false;
        for (NunchuckTier tier : NunchuckTier.values()) {
            if (wanted.equals("ALL") || wanted.equals(tier.name())) {
                for (ItemStack left : target.getInventory().addItem(nunchucks.create(tier)).values()) {
                    target.getWorld().dropItemNaturally(target.getLocation(), left);
                }
                gave = true;
            }
        }
        if (!gave) sender.sendMessage("Unknown type: " + args[0]);
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 1) {
            return java.util.stream.Stream.concat(
                            Arrays.stream(NunchuckTier.values()).map(t -> t.name().toLowerCase()),
                            java.util.stream.Stream.of("all"))
                    .filter(s -> s.startsWith(args[0].toLowerCase())).toList();
        }
        return null; // player names
    }
}
