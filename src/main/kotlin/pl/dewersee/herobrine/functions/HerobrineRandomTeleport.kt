package pl.dewersee.herobrine.functions

import org.bukkit.Location
import org.bukkit.Particle
import org.bukkit.Sound
import org.bukkit.entity.Zombie
import org.bukkit.plugin.java.JavaPlugin
import kotlin.math.cos
import kotlin.math.sin

class HerobrineRandomTeleport {
    fun tp(plugin: JavaPlugin) {
        val players = plugin.server.onlinePlayers.toList()
        if (players.isEmpty()) return

        val herobrine = plugin.server.worlds
            .flatMap { it.entities }
            .filterIsInstance<Zombie>()
            .firstOrNull { it.scoreboardTags.contains("herobrine") } ?: return

        val player = players.random()
        val targetWorld = player.world

        val distance = (5..15).random()
        val angle = Math.random() * 2 * Math.PI
        val dx = (cos(angle) * distance).toInt()
        val dz = (sin(angle) * distance).toInt()

        val x = player.location.blockX + dx
        val z = player.location.blockZ + dz
        val y = targetWorld.getHighestBlockYAt(x, z) + 1

        val newLocation = Location(targetWorld, x.toDouble(), y.toDouble(), z.toDouble())

        val direction = player.location.toVector().subtract(newLocation.toVector())
        newLocation.direction = direction

        herobrine.world.playSound(herobrine.location, Sound.ENTITY_ENDERMAN_TELEPORT, 1.0f, 0.5f)
        herobrine.world.spawnParticle(Particle.SMOKE, herobrine.location, 10, 0.5, 1.0, 0.5, 0.0)

        herobrine.teleport(newLocation)

        targetWorld.playSound(newLocation, Sound.ENTITY_ENDERMAN_TELEPORT, 1.0f, 0.5f)
    }
}