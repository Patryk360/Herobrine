package pl.dewersee.herobrine.functions

import net.kyori.adventure.text.Component
import net.kyori.adventure.text.format.NamedTextColor
import org.bukkit.Particle
import org.bukkit.Sound
import org.bukkit.entity.Player
import org.bukkit.entity.Zombie
import org.bukkit.event.EventHandler
import org.bukkit.event.Listener
import org.bukkit.event.entity.EntityDamageByEntityEvent
import org.bukkit.plugin.java.JavaPlugin
import org.bukkit.potion.PotionEffect
import org.bukkit.potion.PotionEffectType

class HerobrineAttackListener(val plugin: JavaPlugin) : Listener {
    @EventHandler
    fun onZombieAttack(event: EntityDamageByEntityEvent) {
        val damager = event.damager
        val victim = event.entity

        if (damager is Zombie && damager.scoreboardTags.contains("herobrine")) {
            val loc = damager.location
            val world = loc.world

            world.playSound(loc, Sound.ENTITY_PHANTOM_BITE, 1.0f, 0.5f)
            world.spawnParticle(Particle.CRIT, loc.add(0.0, 1.0, 0.0), 10, 0.3, 0.3, 0.3, 0.01)

            if (victim is Player) {
                victim.addPotionEffect(PotionEffect(PotionEffectType.WITHER, 100, 1)) // 5 sekund Wither II
            }
        }
    }

    @EventHandler
    fun onHerobrineDamaged(event: EntityDamageByEntityEvent) {
        val entity = event.entity
        val attacker = event.damager

        if (entity is Zombie && entity.scoreboardTags.contains("herobrine") && attacker is Player) {

            if (Math.random() <= 0.25) {
                event.isCancelled = true

                val world = entity.world
                world.playSound(entity.location, Sound.ENTITY_ENDERMAN_TELEPORT, 1.0f, 0.5f)
                world.spawnParticle(Particle.SMOKE, entity.location.add(0.0, 1.0, 0.0), 20, 0.5, 0.5, 0.5, 0.0)

                val backLoc = attacker.location.clone().subtract(attacker.location.direction.multiply(2))
                val highestY = world.getHighestBlockYAt(backLoc.blockX, backLoc.blockZ).toDouble()
                backLoc.y = highestY + 1.0

                backLoc.direction = attacker.location.toVector().subtract(backLoc.toVector())

                entity.teleport(backLoc)
                world.playSound(backLoc, Sound.ENTITY_ENDERMAN_TELEPORT, 1.0f, 0.5f)
                attacker.sendMessage(Component.text("TOO SLOW.").color(NamedTextColor.DARK_RED))
            }
        }
    }
}