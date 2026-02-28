package pl.dewersee.herobrine.functions

import net.kyori.adventure.text.Component
import net.kyori.adventure.text.format.NamedTextColor
import org.bukkit.Location
import org.bukkit.Material
import org.bukkit.Particle
import org.bukkit.Sound
import org.bukkit.block.Sign
import org.bukkit.block.sign.Side
import org.bukkit.entity.EntityType
import org.bukkit.entity.Player
import org.bukkit.entity.Zombie
import org.bukkit.inventory.ItemStack
import org.bukkit.plugin.java.JavaPlugin
import org.bukkit.potion.PotionEffect
import org.bukkit.potion.PotionEffectType
import org.bukkit.scheduler.BukkitRunnable
import kotlin.math.cos
import kotlin.math.sin

class HerobrineAI(val plugin: JavaPlugin, val herobrine: Zombie) : BukkitRunnable() {
    private var timer = 0
    private var isVanished = false
    private var isTrapping = false

    override fun run() {
        if (herobrine.isDead || !herobrine.isValid || isTrapping) {
            return
        }

        // --- SPRAWDZANIE OBRONY TOTEMU (RAGE MODE) ---
        val tw = plugin.config.getString("totem.world")
        if (tw != null && herobrine.world.name == tw) {
            val tx = plugin.config.getInt("totem.x")
            val ty = plugin.config.getInt("totem.y")
            val tz = plugin.config.getInt("totem.z")
            val totemLoc = Location(herobrine.world, tx.toDouble(), ty.toDouble(), tz.toDouble())

            val intruders = herobrine.world.getNearbyEntities(totemLoc, 7.0, 7.0, 7.0).filterIsInstance<Player>()

            if (intruders.isNotEmpty()) {
                val target = intruders.first()

                if (isVanished || herobrine.location.distance(totemLoc) > 15.0) {
                    val defendLoc = totemLoc.clone().add(0.0, 1.0, 2.0)
                    defendLoc.direction = target.location.toVector().subtract(defendLoc.toVector())
                    herobrine.setGravity(true)
                    herobrine.teleport(defendLoc)
                    isVanished = false

                    herobrine.world.playSound(defendLoc, Sound.ENTITY_WITHER_SPAWN, 1.0f, 0.5f)
                    target.sendMessage(Component.text("DON'T TOUCH IT!").color(NamedTextColor.DARK_RED))
                }

                herobrine.target = target
                herobrine.addPotionEffect(PotionEffect(PotionEffectType.SPEED, 40, 2))
                herobrine.world.spawnParticle(Particle.FLAME, herobrine.location.add(0.0, 1.0, 0.0), 10, 0.3, 0.3, 0.3, 0.0)

                return
            }
        }
        // ----------------------------------------------

        timer++

        if (!isVanished) {
            val loc = herobrine.location
            herobrine.world.spawnParticle(Particle.PORTAL, loc.clone().add(0.0, 1.0, 0.0), 5, 0.5, 0.5, 0.5, 0.0)
            extinguishTorches(loc)

            val nearbyPlayers = herobrine.getNearbyEntities(2.0, 2.0, 2.0).filterIsInstance<Player>()
            if (nearbyPlayers.isNotEmpty()) {
                val target = nearbyPlayers.first()
                target.damage(4.0, herobrine)
                target.addPotionEffect(PotionEffect(PotionEffectType.BLINDNESS, 60, 1))
                target.world.playSound(target.location, Sound.ENTITY_ENDERMAN_SCREAM, 1.0f, 0.5f)

                leaveCreepySign(loc)
                herobrine.teleport(Location(herobrine.world, loc.x, 320.0, loc.z))
                herobrine.setGravity(false)
                isVanished = true
                timer = 0
            }
        }

        // POBIERANIE CZASU Z CONFIGU (Domyślnie 60 sekund jeśli nie znajdzie)
        val tpTimeoutSeconds = plugin.config.getInt("herobrine.tp-timeout", 60)
        val tpTimeoutTicks = tpTimeoutSeconds * 20

        // Sprawdzanie czy minął czas
        if (timer >= tpTimeoutTicks) {
            val action = (1..100).random()
            when {
                action <= 12 -> triggerCageTrap()
                action <= 25 -> fakeCreeperEvent()
                action <= 38 -> minionArmyEvent()
                action <= 50 -> buildGraveEvent()
                action <= 62 -> itemDropEvent()
                action <= 75 -> teleportToRandomPlayer()
                action <= 88 -> placeSignNearPlayer()
                else -> placeCreepyBlocksNearPlayer()
            }
            timer = 0
        }
    }

    private fun fakeCreeperEvent() {
        val player = plugin.server.onlinePlayers.randomOrNull() ?: return
        val backLoc = player.location.clone().subtract(player.location.direction.multiply(2))
        player.playSound(backLoc, Sound.ENTITY_CREEPER_PRIMED, 1.0f, 0.5f)
    }

    private fun minionArmyEvent() {
        val player = plugin.server.onlinePlayers.randomOrNull() ?: return
        val world = player.world
        world.strikeLightningEffect(player.location)

        for (i in 1..3) {
            val spawnLoc = player.location.clone().add((-3..3).random().toDouble(), 0.0, (-3..3).random().toDouble())
            spawnLoc.y = world.getHighestBlockYAt(spawnLoc.blockX, spawnLoc.blockZ).toDouble() + 1.0

            val minion = world.spawnEntity(spawnLoc, EntityType.ZOMBIE) as Zombie
            minion.addPotionEffect(PotionEffect(PotionEffectType.SPEED, 9999, 1))
            minion.target = player
            minion.customName(Component.text("Herobrine's Minion").color(NamedTextColor.DARK_RED))
            minion.isCustomNameVisible = true
        }
    }

    private fun buildGraveEvent() {
        val player = plugin.server.onlinePlayers.randomOrNull() ?: return
        val world = player.world
        val frontLoc = player.location.clone().add(player.location.direction.multiply(5))
        frontLoc.y = world.getHighestBlockYAt(frontLoc.blockX, frontLoc.blockZ).toDouble()

        val block1 = frontLoc.block
        val block2 = frontLoc.clone().add(1.0, 0.0, 0.0).block

        if (block1.type.isSolid) {
            block1.type = Material.PODZOL
            block2.type = Material.PODZOL

            val signBlock = frontLoc.clone().add(0.0, 1.0, 0.0).block
            signBlock.type = Material.OAK_SIGN

            val signState = signBlock.state
            if (signState is Sign) {
                val frontSide = signState.getSide(Side.FRONT)
                frontSide.line(1, Component.text("R.I.P").color(NamedTextColor.DARK_RED))
                frontSide.line(2, Component.text(player.name).color(NamedTextColor.BLACK))
                signState.update(true)
            }
            world.playSound(frontLoc, Sound.BLOCK_GRAVEL_PLACE, 1.0f, 0.5f)
        }
    }

    private fun itemDropEvent() {
        val player = plugin.server.onlinePlayers.randomOrNull() ?: return
        val itemInHand = player.inventory.itemInMainHand

        if (itemInHand.type != Material.AIR) {
            player.world.dropItemNaturally(player.location, itemInHand)
            player.inventory.setItemInMainHand(ItemStack(Material.AIR))

            player.playSound(player.location, Sound.ENTITY_WITHER_SPAWN, 0.3f, 1.5f)
            player.sendMessage(Component.text("You don't need this.").color(NamedTextColor.DARK_RED))
        }
    }

    private fun triggerCageTrap() {
        val player = plugin.server.onlinePlayers.randomOrNull() ?: return
        val world = player.world
        val oldLocation = player.location.clone()
        isTrapping = true

        val cageLoc = player.location.clone().add(20.0, 0.0, 20.0)
        cageLoc.y = world.getHighestBlockYAt(cageLoc.blockX, cageLoc.blockZ).toDouble() + 2.0

        val blocksToReset = mutableMapOf<Location, Material>()

        for (x in -1..1) {
            for (z in -1..1) {
                for (y in 0..3) {
                    val b = cageLoc.clone().add(x.toDouble(), y.toDouble(), z.toDouble()).block
                    blocksToReset[b.location] = b.type

                    if (y == 0) b.type = Material.OBSIDIAN
                    else if (y == 3) {
                        if (x == 0 && z == 0) b.type = Material.AIR
                        else b.type = Material.IRON_BARS
                    }
                    else if (x == -1 || x == 1 || z == -1 || z == 1) b.type = Material.IRON_BARS
                    else b.type = Material.AIR
                }
            }
        }

        val lavaLoc = cageLoc.clone().add(0.0, 4.0, 0.0)
        blocksToReset[lavaLoc.block.location] = lavaLoc.block.type
        lavaLoc.block.type = Material.LAVA

        val playerInsideLoc = cageLoc.clone().add(0.5, 1.0, 0.5)
        player.teleport(playerInsideLoc)
        player.sendMessage(Component.text("LOOK UP.").color(NamedTextColor.DARK_RED))

        val herobrineWatchLoc = cageLoc.clone().add(5.0, 0.0, 0.0)
        val dir = playerInsideLoc.toVector().subtract(herobrineWatchLoc.toVector())
        herobrineWatchLoc.direction = dir

        herobrine.setGravity(true)
        herobrine.teleport(herobrineWatchLoc)
        herobrine.target = player
        isVanished = false

        object : BukkitRunnable() {
            var timeSpent = 0
            override fun run() {
                if (player.fireTicks > 0 || timeSpent > 200 || !player.isOnline) {
                    player.teleport(oldLocation)
                    player.fireTicks = 0

                    blocksToReset.forEach { (loc, mat) -> loc.block.type = mat }

                    herobrine.setGravity(false)
                    herobrine.teleport(Location(world, cageLoc.x, 320.0, cageLoc.z))

                    isVanished = true
                    isTrapping = false
                    this.cancel()
                }
                timeSpent++
            }
        }.runTaskTimer(plugin, 20L, 5L)
    }

    private fun teleportToRandomPlayer() {
        val player = plugin.server.onlinePlayers.randomOrNull() ?: return
        val targetWorld = player.world
        val distance = (5..15).random()
        val angle = Math.random() * 2 * Math.PI
        val dx = (cos(angle) * distance).toInt()
        val dz = (sin(angle) * distance).toInt()
        val x = player.location.blockX + dx
        val z = player.location.blockZ + dz
        val y = targetWorld.getHighestBlockYAt(x, z).toDouble() + 1.0
        val newLocation = Location(targetWorld, x.toDouble(), y, z.toDouble())
        newLocation.direction = player.location.toVector().subtract(newLocation.toVector())

        herobrine.setGravity(true)
        herobrine.teleport(newLocation)
        targetWorld.playSound(newLocation, Sound.ENTITY_ENDERMAN_TELEPORT, 1.0f, 0.5f)
        isVanished = false
        herobrine.target = player
    }

    private fun placeSignNearPlayer() {
        val player = plugin.server.onlinePlayers.randomOrNull() ?: return
        val backLoc = player.location.clone().subtract(player.location.direction.multiply(3))
        backLoc.y = player.world.getHighestBlockYAt(backLoc.blockX, backLoc.blockZ).toDouble() + 1.0
        leaveCreepySign(backLoc)
        player.playSound(backLoc, Sound.BLOCK_WOOD_PLACE, 1.0f, 0.5f)
    }

    private fun placeCreepyBlocksNearPlayer() {
        val player = plugin.server.onlinePlayers.randomOrNull() ?: return
        val targetLoc = player.location.clone().add((-7..7).random().toDouble(), 0.0, (-7..7).random().toDouble())
        targetLoc.y = player.world.getHighestBlockYAt(targetLoc.blockX, targetLoc.blockZ).toDouble()

        if (targetLoc.block.type.isSolid) {
            val fireLoc = targetLoc.clone().add(0.0, 1.0, 0.0)
            if (fireLoc.block.type == Material.AIR) {
                targetLoc.block.type = Material.NETHERRACK
                fireLoc.block.type = Material.FIRE
                player.world.playSound(targetLoc, Sound.ITEM_FLINTANDSTEEL_USE, 1.0f, 1.0f)
            }
        }
    }

    private fun extinguishTorches(center: Location) {
        val radius = 3
        for (x in -radius..radius) {
            for (y in -radius..radius) {
                for (z in -radius..radius) {
                    val block = center.clone().add(x.toDouble(), y.toDouble(), z.toDouble()).block
                    if (block.type == Material.TORCH || block.type == Material.WALL_TORCH) {
                        block.type = Material.AIR
                        block.world.spawnParticle(Particle.SMOKE, block.location.add(0.5, 0.5, 0.5), 5, 0.1, 0.1, 0.1, 0.0)
                        block.world.playSound(block.location, Sound.BLOCK_FIRE_EXTINGUISH, 0.5f, 1.0f)
                    }
                }
            }
        }
    }

    private fun leaveCreepySign(location: Location) {
        val block = location.block
        if (block.type == Material.AIR || block.type == Material.CAVE_AIR || block.type == Material.SHORT_GRASS) {
            block.type = Material.OAK_SIGN
            val signState = block.state
            if (signState is Sign) {
                val messages = listOf("I see you.", "Look behind you.", "Run.", "You can't hide.")
                signState.getSide(Side.FRONT).line(1, Component.text(messages.random()).color(NamedTextColor.DARK_RED))
                signState.update(true)
            }
        }
    }
}