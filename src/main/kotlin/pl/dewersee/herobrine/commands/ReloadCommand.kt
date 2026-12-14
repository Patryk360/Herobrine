package pl.dewersee.herobrine.commands

import net.kyori.adventure.text.Component
import net.kyori.adventure.text.format.NamedTextColor
import org.bukkit.command.Command
import org.bukkit.command.CommandExecutor
import org.bukkit.command.CommandSender
import org.bukkit.plugin.java.JavaPlugin

class ReloadCommand(val plugin: JavaPlugin) : CommandExecutor {
    override fun onCommand(sender: CommandSender, command: Command, label: String, args: Array<out String>): Boolean {
        if (!sender.hasPermission("herobrine.reload")) {
            sender.sendMessage(Component.text("Brak uprawnien.").color(NamedTextColor.RED))
            return true
        }
        plugin.reloadConfig()
        sender.sendMessage(Component.text("Ustawienia zostaly przeladowane!").color(NamedTextColor.GREEN))
        return true
    }
}
