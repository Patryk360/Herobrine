package pl.dewersee.herobrine

import org.bukkit.command.CommandSender
import org.bukkit.entity.Zombie
import org.bukkit.plugin.java.JavaPlugin
import org.bukkit.attribute.Attribute
import pl.dewersee.herobrine.commands.ReloadCommand
import pl.dewersee.herobrine.commands.HerobrineCommand
import pl.dewersee.herobrine.functions.HerobrineDeathListener
import pl.dewersee.herobrine.functions.HerobrineTotem
import pl.dewersee.herobrine.functions.HerobrineAttackListener
import pl.dewersee.herobrine.functions.HerobrineAi
import org.bukkit.command.Command as BukkitCommand

class HerobrinePlugin : JavaPlugin() {

    override fun onEnable() {
        saveDefaultConfig()
        logger.info("Herobrine plugin zostal wlaczony!")

        server.commandMap.register("herobrine", object : BukkitCommand("hreload") {
            override fun execute(sender: CommandSender, label: String, args: Array<out String>): Boolean {
                return ReloadCommand(this@HerobrinePlugin).onCommand(sender, this, label, args)
            }
        })

        server.commandMap.register("herobrine", object : BukkitCommand("herobrine") {
            val executor = HerobrineCommand(this@HerobrinePlugin)

            override fun execute(sender: CommandSender, label: String, args: Array<out String>): Boolean {
                return executor.onCommand(sender, this, label, args)
            }

            override fun tabComplete(sender: CommandSender, alias: String, args: Array<out String>): List<String> {
                return executor.onTabComplete(sender, this, alias, args) ?: emptyList()
            }
        })

        server.pluginManager.registerEvents(HerobrineTotem(this), this)
        server.pluginManager.registerEvents(HerobrineAttackListener(this), this)
        server.pluginManager.registerEvents(HerobrineDeathListener(this), this)

        restoreHerobrineAI()
    }

    override fun onDisable() {
        logger.info("Herobrine plugin zostal wylaczony!")
    }

    private fun restoreHerobrineAI() {
        var restoredCount = 0
        for (world in server.worlds) {
            for (entity in world.entities) {
                if (entity is Zombie && entity.scoreboardTags.contains("herobrine")) {
                    entity.getAttribute(Attribute.MAX_HEALTH)?.baseValue = 150.0
                    entity.getAttribute(Attribute.ATTACK_DAMAGE)?.baseValue = 8.0
                    entity.getAttribute(Attribute.MOVEMENT_SPEED)?.baseValue = 0.32
                    entity.getAttribute(Attribute.KNOCKBACK_RESISTANCE)?.baseValue = 1.0

                    HerobrineAi(this, entity).runTaskTimer(this, 0L, 1L)
                    restoredCount++
                }
            }
        }
        if (restoredCount > 0) {
            logger.info("Przywrocono AI dla $restoredCount instancji Herobrine'a.")
        }
    }
}