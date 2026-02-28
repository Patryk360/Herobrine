package pl.dewersee.herobrine

import org.bukkit.command.CommandSender
import org.bukkit.entity.Zombie
import org.bukkit.plugin.java.JavaPlugin
import pl.dewersee.herobrine.commands.ReloadCommand
import pl.dewersee.herobrine.commands.HerobrineCommand
import pl.dewersee.herobrine.functions.HerobrineDeathListener
import pl.dewersee.herobrine.functions.HerobrineTotem
import pl.dewersee.herobrine.functions.HerobrineAttackListener
import pl.dewersee.herobrine.functions.HerobrineAI
import org.bukkit.command.Command as BukkitCommand

class HerobrinePlugin : JavaPlugin() {
    override fun onEnable() {
        saveDefaultConfig()
        logger.info("Herobrine plugin został włączony!")

        server.commandMap.register("herobrine", object : BukkitCommand("hreload") {
            override fun execute(sender: CommandSender, label: String, args: Array<out String>): Boolean {
                return ReloadCommand(this@HerobrinePlugin).onCommand(sender, this, label, args)
            }
        })
        server.commandMap.register("herobrine", object : BukkitCommand("herobrine") {
            override fun execute(sender: CommandSender, label: String, args: Array<out String>): Boolean {
                return HerobrineCommand(this@HerobrinePlugin).onCommand(sender, this, label, args)
            }
        })

        server.pluginManager.registerEvents(HerobrineTotem(this), this)
        server.pluginManager.registerEvents(HerobrineAttackListener(this), this)
        server.pluginManager.registerEvents(HerobrineDeathListener(this), this)

        restoreHerobrineAI()
    }

    override fun onDisable() {
        logger.info("Herobrine plugin został wyłączony!")
    }

    private fun restoreHerobrineAI() {
        var restoredCount = 0
        for (world in server.worlds) {
            for (entity in world.entities) {
                if (entity is Zombie && entity.scoreboardTags.contains("herobrine")) {
                    HerobrineAI(this, entity).runTaskTimer(this, 0L, 1L)
                    restoredCount++
                }
            }
        }
        if (restoredCount > 0) {
            logger.info("Przywrócono AI dla $restoredCount instancji Herobrine'a.")
        }
    }
}