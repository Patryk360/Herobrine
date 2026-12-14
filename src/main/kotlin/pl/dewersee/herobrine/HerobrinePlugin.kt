package pl.dewersee.herobrine

import org.bukkit.attribute.Attribute
import org.bukkit.command.CommandSender
import org.bukkit.entity.Zombie
import org.bukkit.event.EventHandler
import org.bukkit.event.Listener
import org.bukkit.event.world.EntitiesLoadEvent
import org.bukkit.event.world.EntitiesUnloadEvent
import org.bukkit.plugin.java.JavaPlugin
import pl.dewersee.herobrine.commands.HerobrineCommand
import pl.dewersee.herobrine.commands.ReloadCommand
import pl.dewersee.herobrine.functions.HerobrineAi
import pl.dewersee.herobrine.functions.HerobrineAttackListener
import pl.dewersee.herobrine.functions.HerobrineDeathListener
import pl.dewersee.herobrine.functions.HerobrineTotem
import org.bukkit.command.Command as BukkitCommand

class HerobrinePlugin : JavaPlugin(), Listener {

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
        server.pluginManager.registerEvents(this, this)

        restoreLoadedHerobrine()
    }

    override fun onDisable() {
        HerobrineAi.shutdown()
        logger.info("Herobrine plugin zostal wylaczony!")
    }

    @EventHandler
    fun onEntitiesLoad(event: EntitiesLoadEvent) {
        for (entity in event.entities) {
            if (entity is Zombie && entity.scoreboardTags.contains("herobrine")) {
                restoreHerobrine(entity)
            }
        }
    }

    @EventHandler
    fun onEntitiesUnload(event: EntitiesUnloadEvent) {
        val current = HerobrineAi.instance ?: return
        if (event.entities.contains(current.herobrine)) {
            current.cancel()
        }
    }

    private fun restoreLoadedHerobrine() {
        var restoredCount = 0
        for (world in server.worlds) {
            for (entity in world.entities) {
                if (entity is Zombie && entity.scoreboardTags.contains("herobrine")) {
                    if (restoreHerobrine(entity)) {
                        restoredCount++
                    }
                }
            }
        }
        if (restoredCount > 0) {
            logger.info("Przywrocono AI dla $restoredCount instancji Herobrine'a.")
        }
    }

    private fun restoreHerobrine(entity: Zombie): Boolean {
        if (HerobrineAi.isActive()) {
            if (HerobrineAi.instance?.herobrine != entity) {
                logger.warning("Znaleziono dodatkowa instancje Herobrine'a, pomijam przywracanie AI.")
            }
            return false
        }
        entity.getAttribute(Attribute.MAX_HEALTH)?.baseValue = 150.0
        entity.getAttribute(Attribute.ATTACK_DAMAGE)?.baseValue = 8.0
        entity.getAttribute(Attribute.MOVEMENT_SPEED)?.baseValue = 0.32
        entity.getAttribute(Attribute.KNOCKBACK_RESISTANCE)?.baseValue = 1.0
        HerobrineAi(this, entity).runTaskTimer(this, 0L, 1L)
        return true
    }
}
