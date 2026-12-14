package pl.dewersee.herobrine.commands

import net.kyori.adventure.text.Component
import net.kyori.adventure.text.format.NamedTextColor
import org.bukkit.Bukkit
import org.bukkit.command.Command
import org.bukkit.command.CommandExecutor
import org.bukkit.command.CommandSender
import org.bukkit.command.TabCompleter
import org.bukkit.entity.Player
import pl.dewersee.herobrine.HerobrinePlugin
import pl.dewersee.herobrine.functions.HerobrineAi

class HerobrineCommand(val plugin: HerobrinePlugin) : CommandExecutor, TabCompleter {

    private val events = listOf(
        "cage", "creeper", "minion", "grave", "drop", "tp",
        "sign", "stalker", "dash", "hallucination",
        "paranoia", "wealth", "tnt", "storm", "blocks"
    )

    override fun onCommand(sender: CommandSender, command: Command, label: String, args: Array<out String>): Boolean {
        if (!sender.hasPermission("herobrine.use")) {
            sender.sendMessage(Component.text("Brak uprawnien.").color(NamedTextColor.RED))
            return true
        }

        if (args.isEmpty() || !args[0].equals("force", ignoreCase = true)) {
            sender.sendMessage(Component.text("Uzycie: /herobrine force <event> [gracz]").color(NamedTextColor.RED))
            return true
        }

        if (args.size < 2) {
            sender.sendMessage(Component.text("Podaj nazwe eventu!").color(NamedTextColor.RED))
            return true
        }

        if (args.size > 3) {
            sender.sendMessage(Component.text("Uzycie: /herobrine force <event> [gracz]").color(NamedTextColor.RED))
            return true
        }

        val eventName = args[1].lowercase()
        if (eventName !in events) {
            sender.sendMessage(Component.text("Nieznany event!").color(NamedTextColor.RED))
            return true
        }

        val ai = HerobrineAi.instance
        if (ai == null || ai.herobrine.isDead) {
            sender.sendMessage(Component.text("Herobrine nie jest aktywny!").color(NamedTextColor.RED))
            return true
        }

        var target: Player? = null
        if (args.size == 3) {
            target = Bukkit.getPlayer(args[2])
            if (target == null) {
                sender.sendMessage(Component.text("Nie znaleziono gracza: ${args[2]}").color(NamedTextColor.RED))
                return true
            }
        }

        when (eventName) {
            "cage" -> ai.triggerCageTrap(target)
            "creeper" -> ai.fakeCreeperEvent(target)
            "minion" -> ai.minionArmyEvent(target)
            "grave" -> ai.buildGraveEvent(target)
            "drop" -> ai.itemDropEvent(target)
            "tp" -> ai.teleportToRandomPlayer(target)
            "sign" -> ai.placeSignNearPlayer(target)
            "stalker" -> ai.stalkerEvent(target)
            "dash" -> ai.dashEvent(target)
            "hallucination" -> ai.hallucinationEvent(target)
            "paranoia" -> ai.paranoiaEvent(target)
            "wealth" -> ai.fakeWealthEvent(target)
            "tnt" -> ai.fakeTntEvent(target)
            "storm" -> ai.stormEvent(target)
            "blocks" -> ai.placeCreepyBlocksNearPlayer(target)
            else -> sender.sendMessage(Component.text("Nieznany event!").color(NamedTextColor.RED))
        }
        return true
    }

    override fun onTabComplete(sender: CommandSender, command: Command, alias: String, args: Array<out String>): List<String>? {
        if (!sender.hasPermission("herobrine.use")) return emptyList()

        if (args.size == 1) {
            return listOf("force").filter { it.startsWith(args[0], true) }
        }

        if (args.size == 2 && args[0].equals("force", true)) {
            return events.filter { it.startsWith(args[1], true) }
        }

        if (args.size == 3 && args[0].equals("force", true)) {
            return Bukkit.getOnlinePlayers().map { it.name }.filter { it.startsWith(args[2], true) }
        }

        return emptyList()
    }
}