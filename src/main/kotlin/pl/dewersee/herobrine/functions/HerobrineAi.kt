package pl.dewersee.herobrine.functions

import net.kyori.adventure.text.Component
import net.kyori.adventure.text.format.NamedTextColor
import org.bukkit.Bukkit
import org.bukkit.Location
import org.bukkit.Material
import org.bukkit.Particle
import org.bukkit.Sound
import org.bukkit.block.BlockFace
import org.bukkit.block.Sign
import org.bukkit.block.data.Rotatable
import org.bukkit.block.sign.Side
import org.bukkit.entity.EntityType
import org.bukkit.entity.Player
import org.bukkit.entity.TNTPrimed
import org.bukkit.entity.Zombie
import org.bukkit.inventory.ItemStack
import org.bukkit.plugin.java.JavaPlugin
import org.bukkit.potion.PotionEffect
import org.bukkit.potion.PotionEffectType
import org.bukkit.scheduler.BukkitRunnable
import org.bukkit.util.Vector
import kotlin.math.cos
import kotlin.math.sin

class HerobrineAi(val plugin: JavaPlugin, val herobrine: Zombie) : BukkitRunnable() {

    companion object {
        var instance: HerobrineAi? = null

        fun isActive(): Boolean {
            val current = instance ?: return false
            return !current.herobrine.isDead
        }

        fun shutdown() {
            instance?.cancel()
            instance = null
        }
    }

    init {
        instance = this
    }

    override fun cancel() {
        super.cancel()
        if (instance == this) instance = null
    }

    private var timer = 0
    private var isVanished = false
    private var isTrapping = false

    override fun run() {
        if (herobrine.isDead) {
            this.cancel()
            return
        }

        if (isTrapping) return

        val tw = plugin.config.getString("totem.world")
        if (tw != null) {
            val w = Bukkit.getWorld(tw) ?: plugin.server.getWorld(tw)
            if (w != null) {
                val tx = plugin.config.getInt("totem.x")
                val ty = plugin.config.getInt("totem.y")
                val tz = plugin.config.getInt("totem.z")
                val totemLoc = Location(w, tx.toDouble(), ty.toDouble(), tz.toDouble())

                val intruders = w.getNearbyEntities(totemLoc, 12.0, 12.0, 12.0).filterIsInstance<Player>()

                if (intruders.isNotEmpty()) {
                    val target = intruders.first()

                    if (isVanished || !herobrine.isValid || herobrine.world != w || herobrine.location.distanceSquared(totemLoc) > 144.0) {
                        val defendLoc = totemLoc.clone().add(0.0, 1.0, 2.0)
                        defendLoc.direction = target.location.toVector().subtract(defendLoc.toVector())

                        herobrine.setGravity(true)
                        herobrine.teleport(defendLoc)
                        isVanished = false

                        w.playSound(defendLoc, Sound.ENTITY_WITHER_SPAWN, 1.0f, 0.5f)
                        target.sendMessage(Component.text("DON'T TOUCH IT!").color(NamedTextColor.DARK_RED))
                    }

                    herobrine.target = target
                    herobrine.addPotionEffect(PotionEffect(PotionEffectType.SPEED, 40, 2, false, false))
                    herobrine.addPotionEffect(PotionEffect(PotionEffectType.STRENGTH, 40, 1, false, false))
                    w.spawnParticle(Particle.FLAME, herobrine.location.add(0.0, 1.0, 0.0), 10, 0.3, 0.3, 0.3, 0.0)

                    return
                }
            }
        }

        if (Math.random() < 0.01) {
            val randomPlayer = plugin.server.onlinePlayers.randomOrNull()
            if (randomPlayer != null) {
                val scarySounds = listOf(Sound.AMBIENT_CAVE, Sound.ENTITY_GHAST_WARN, Sound.ENTITY_FOX_SCREECH, Sound.BLOCK_SUSPICIOUS_GRAVEL_STEP)
                randomPlayer.playSound(randomPlayer.location, scarySounds.random(), 0.6f, 0.5f)
            }
        }

        if (!herobrine.isValid) {
            val p = plugin.server.onlinePlayers.randomOrNull()
            if (p != null && isVanished) {
                herobrine.teleport(Location(p.world, p.location.x, 320.0, p.location.z))
            }
            return
        }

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

                leaveCreepySign(loc, target)
                herobrine.teleport(Location(herobrine.world, loc.x, 320.0, loc.z))
                herobrine.setGravity(false)
                isVanished = true
                timer = 0
            }
        }

        val tpTimeoutSeconds = plugin.config.getInt("herobrine.tp-timeout", 20).coerceIn(5, 3600)
        val tpTimeoutTicks = tpTimeoutSeconds * 20

        if (timer >= tpTimeoutTicks) {
            val action = (1..110).random()
            when {
                action <= 7 -> triggerCageTrap()
                action <= 14 -> fakeCreeperEvent()
                action <= 21 -> minionArmyEvent()
                action <= 28 -> buildGraveEvent()
                action <= 35 -> itemDropEvent()
                action <= 42 -> teleportToRandomPlayer()
                action <= 49 -> placeSignNearPlayer()
                action <= 56 -> stalkerEvent()
                action <= 63 -> dashEvent()
                action <= 70 -> hallucinationEvent()
                action <= 77 -> paranoiaEvent()
                action <= 84 -> fakeWealthEvent()
                action <= 91 -> fakeTntEvent()
                action <= 100 -> stormEvent()
                else -> placeCreepyBlocksNearPlayer()
            }
            timer = 0
        }
    }

    fun stormEvent(targetPlayer: Player? = null) {
        val player = targetPlayer ?: plugin.server.onlinePlayers.randomOrNull() ?: return
        val world = player.world
        val startLoc = player.location.clone().add(player.location.direction.multiply(8))
        startLoc.y = world.getHighestBlockYAt(startLoc.blockX, startLoc.blockZ).toDouble() + 1.5
        startLoc.direction = player.location.toVector().subtract(startLoc.toVector())

        herobrine.teleport(startLoc)
        herobrine.setGravity(false)
        isVanished = false
        isTrapping = true

        player.sendMessage(Component.text("YOU CAN'T STOP THE STORM.").color(NamedTextColor.DARK_RED))
        world.playSound(startLoc, Sound.ENTITY_WITHER_SPAWN, 1.0f, 0.5f)

        object : BukkitRunnable() {
            var ticks = 0
            override fun run() {
                if (ticks > 100 || !herobrine.isValid) {
                    world.strikeLightningEffect(herobrine.location)
                    world.spawnParticle(Particle.LARGE_SMOKE, herobrine.location.add(0.0, 1.0, 0.0), 50, 0.5, 0.5, 0.5, 0.1)
                    herobrine.teleport(Location(world, herobrine.location.x, 320.0, herobrine.location.z))
                    isVanished = true
                    isTrapping = false
                    this.cancel()
                    return
                }
                herobrine.velocity = Vector(0.0, 0.05, 0.0)
                world.spawnParticle(Particle.SOUL_FIRE_FLAME, herobrine.location.add(0.0, 1.0, 0.0), 5, 0.3, 0.5, 0.3, 0.02)
                if (ticks % 10 == 0) {
                    val lightningLoc = herobrine.location.clone().add((Math.random() * 10 - 5), 0.0, (Math.random() * 10 - 5))
                    world.strikeLightningEffect(lightningLoc)
                }
                ticks++
            }
        }.runTaskTimer(plugin, 0L, 1L)
    }

    fun hallucinationEvent(targetPlayer: Player? = null) {
        val player = targetPlayer ?: plugin.server.onlinePlayers.randomOrNull() ?: return
        val world = player.world
        val clones = mutableListOf<Zombie>()
        val offsets = listOf(Vector(3.0, 0.0, 0.0), Vector(-3.0, 0.0, 0.0), Vector(0.0, 0.0, 3.0), Vector(0.0, 0.0, -3.0))

        for (offset in offsets) {
            val loc = player.location.clone().add(offset)
            loc.y = world.getHighestBlockYAt(loc.blockX, loc.blockZ).toDouble() + 1.0
            loc.direction = player.location.toVector().subtract(loc.toVector())
            val clone = world.spawnEntity(loc, EntityType.ZOMBIE) as Zombie
            clone.isSilent = true
            clone.setAI(false)
            clone.setGravity(false)
            val eq = clone.equipment
            if (eq != null) {
                eq.helmet = herobrine.equipment?.helmet?.clone()
                eq.chestplate = herobrine.equipment?.chestplate?.clone()
                eq.leggings = herobrine.equipment?.leggings?.clone()
                eq.boots = herobrine.equipment?.boots?.clone()
            }
            clones.add(clone)
        }
        player.playSound(player.location, Sound.ENTITY_ILLUSIONER_MIRROR_MOVE, 1.0f, 0.5f)
        object : BukkitRunnable() {
            override fun run() {
                for (clone in clones) {
                    world.spawnParticle(Particle.LARGE_SMOKE, clone.location.add(0.0, 1.0, 0.0), 20, 0.5, 0.5, 0.5, 0.0)
                    clone.remove()
                }
                player.playSound(player.location, Sound.ENTITY_ENDERMAN_TELEPORT, 1.0f, 0.5f)
            }
        }.runTaskLater(plugin, 40L)
    }

    fun paranoiaEvent(targetPlayer: Player? = null) {
        val player = targetPlayer ?: plugin.server.onlinePlayers.randomOrNull() ?: return
        player.addPotionEffect(PotionEffect(PotionEffectType.DARKNESS, 200, 1, false, false))
        player.playSound(player.location, Sound.AMBIENT_CAVE, 1.0f, 0.1f)
        val radius = 10
        val center = player.location
        val changedBlocks = mutableMapOf<Location, Material>()
        for (x in -radius..radius) {
            for (y in -radius..radius) {
                for (z in -radius..radius) {
                    val block = center.clone().add(x.toDouble(), y.toDouble(), z.toDouble()).block
                    if (block.type == Material.TORCH || block.type == Material.WALL_TORCH) {
                        changedBlocks[block.location] = block.type
                        if (block.type == Material.TORCH) block.type = Material.REDSTONE_TORCH
                        if (block.type == Material.WALL_TORCH) block.type = Material.REDSTONE_WALL_TORCH
                    }
                }
            }
        }
        object : BukkitRunnable() {
            override fun run() { changedBlocks.forEach { (loc, mat) -> loc.block.type = mat } }
        }.runTaskLater(plugin, 200L)
    }

    fun fakeWealthEvent(targetPlayer: Player? = null) {
        val player = targetPlayer ?: plugin.server.onlinePlayers.randomOrNull() ?: return
        val world = player.world
        val targetLoc = player.location.clone().add(player.location.direction.multiply(4))
        targetLoc.y = player.location.y
        var oreBlock = targetLoc.block
        if (oreBlock.type == Material.AIR) oreBlock.type = Material.DIAMOND_ORE else return
        object : BukkitRunnable() {
            var ticks = 0
            override fun run() {
                ticks += 5
                if (ticks > 600 || oreBlock.type != Material.DIAMOND_ORE || !player.isOnline) {
                    if (oreBlock.type == Material.DIAMOND_ORE) oreBlock.type = Material.AIR
                    this.cancel()
                    return
                }
                if (player.location.distanceSquared(oreBlock.location) < 9.0) {
                    oreBlock.type = Material.AIR
                    world.spawnParticle(Particle.LARGE_SMOKE, oreBlock.location.add(0.5, 0.5, 0.5), 20, 0.3, 0.3, 0.3, 0.0)
                    world.playSound(oreBlock.location, Sound.ENTITY_GHAST_WARN, 1.0f, 0.5f)
                    for (i in 1..3) world.spawnEntity(oreBlock.location, EntityType.BAT)
                    this.cancel()
                }
            }
        }.runTaskTimer(plugin, 0L, 5L)
    }

    fun fakeTntEvent(targetPlayer: Player? = null) {
        val player = targetPlayer ?: plugin.server.onlinePlayers.randomOrNull() ?: return
        val world = player.world
        val tnts = mutableListOf<TNTPrimed>()
        val offsets = listOf(Vector(2.0, 0.0, 2.0), Vector(-2.0, 0.0, -2.0), Vector(2.0, 0.0, -2.0))
        for (offset in offsets) {
            val loc = player.location.clone().add(offset)
            loc.y = world.getHighestBlockYAt(loc.blockX, loc.blockZ).toDouble() + 1.0
            val tnt = world.spawnEntity(loc, EntityType.TNT) as TNTPrimed
            tnt.fuseTicks = 60
            tnts.add(tnt)
        }
        player.playSound(player.location, Sound.ENTITY_CREEPER_PRIMED, 1.0f, 0.5f)
        object : BukkitRunnable() {
            override fun run() {
                for (tnt in tnts) if (tnt.isValid) {
                    world.spawnParticle(Particle.LARGE_SMOKE, tnt.location, 10, 0.2, 0.2, 0.2, 0.0)
                    tnt.remove()
                }
                player.playSound(player.location, Sound.ENTITY_WITCH_CELEBRATE, 1.0f, 0.1f)
            }
        }.runTaskLater(plugin, 50L)
    }

    fun stalkerEvent(targetPlayer: Player? = null) {
        val player = targetPlayer ?: plugin.server.onlinePlayers.randomOrNull() ?: return
        val world = player.world
        val frontLoc = player.location.clone().add(player.location.direction.multiply(15))
        frontLoc.y = world.getHighestBlockYAt(frontLoc.blockX, frontLoc.blockZ).toDouble() + 1.0
        frontLoc.direction = player.location.toVector().subtract(frontLoc.toVector())
        herobrine.setGravity(true)
        herobrine.teleport(frontLoc)
        herobrine.target = player
        isVanished = false
        player.playSound(player.location, Sound.ENTITY_WARDEN_HEARTBEAT, 1.0f, 1.0f)
        object : BukkitRunnable() {
            override fun run() {
                if (!isVanished && !isTrapping) {
                    world.playSound(herobrine.location, Sound.ENTITY_ENDERMAN_TELEPORT, 1.0f, 0.5f)
                    herobrine.setGravity(false)
                    herobrine.teleport(Location(world, herobrine.location.x, 320.0, herobrine.location.z))
                    isVanished = true
                }
            }
        }.runTaskLater(plugin, 60L)
    }

    fun dashEvent(targetPlayer: Player? = null) {
        val player = targetPlayer ?: plugin.server.onlinePlayers.randomOrNull() ?: return
        val world = player.world
        val rightDir = player.location.direction.clone().crossProduct(Vector(0.0, 1.0, 0.0)).normalize()
        val startLoc = player.location.clone().add(player.location.direction.multiply(5)).add(rightDir.clone().multiply(10))
        startLoc.y = world.getHighestBlockYAt(startLoc.blockX, startLoc.blockZ).toDouble() + 1.0
        startLoc.direction = rightDir.clone().multiply(-1)
        herobrine.setGravity(true)
        herobrine.teleport(startLoc)
        isVanished = false
        player.playSound(player.location, Sound.ENTITY_PHANTOM_SWOOP, 1.0f, 0.5f)
        val dashVector = rightDir.clone().multiply(-1.8).setY(0.2)
        herobrine.velocity = dashVector
        object : BukkitRunnable() {
            override fun run() {
                if (!isVanished && !isTrapping) {
                    herobrine.setGravity(false)
                    herobrine.teleport(Location(world, herobrine.location.x, 320.0, herobrine.location.z))
                    isVanished = true
                }
            }
        }.runTaskLater(plugin, 15L)
    }

    fun fakeCreeperEvent(targetPlayer: Player? = null) {
        val player = targetPlayer ?: plugin.server.onlinePlayers.randomOrNull() ?: return
        val backLoc = player.location.clone().subtract(player.location.direction.multiply(2))
        player.playSound(backLoc, Sound.ENTITY_CREEPER_PRIMED, 1.0f, 0.5f)
    }

    fun minionArmyEvent(targetPlayer: Player? = null) {
        val player = targetPlayer ?: plugin.server.onlinePlayers.randomOrNull() ?: return
        val world = player.world
        world.strikeLightningEffect(player.location)
        for (i in 1..3) {
            val spawnLoc = player.location.clone().add((-3..3).random().toDouble(), 0.0, (-3..3).random().toDouble())
            spawnLoc.y = world.getHighestBlockYAt(spawnLoc.blockX, spawnLoc.blockZ).toDouble() + 1.0
            val minion = world.spawnEntity(spawnLoc, EntityType.ZOMBIE) as Zombie
            minion.addPotionEffect(PotionEffect(PotionEffectType.SPEED, 9999, 1, false, false))
            minion.target = player
            minion.customName(Component.text("Herobrine's Minion").color(NamedTextColor.DARK_RED))
            minion.isCustomNameVisible = true
        }
    }

    fun buildGraveEvent(targetPlayer: Player? = null) {
        val player = targetPlayer ?: plugin.server.onlinePlayers.randomOrNull() ?: return
        val world = player.world
        val frontLoc = player.location.clone().add(player.location.direction.multiply(5))
        frontLoc.y = world.getHighestBlockYAt(frontLoc.blockX, frontLoc.blockZ).toDouble()
        val block1 = frontLoc.block
        if (block1.type.isSolid) {
            block1.type = Material.PODZOL
            val signBlock = frontLoc.clone().add(0.0, 1.0, 0.0).block
            signBlock.type = Material.OAK_SIGN
            val blockData = signBlock.blockData
            if (blockData is Rotatable) {
                val dirLoc = signBlock.location.clone()
                dirLoc.direction = player.location.toVector().subtract(signBlock.location.toVector())
                blockData.rotation = getSignRotation(dirLoc.yaw)
                signBlock.blockData = blockData
            }
            val signState = signBlock.state
            if (signState is Sign) {
                signState.getSide(Side.FRONT).line(1, Component.text("R.I.P").color(NamedTextColor.DARK_RED))
                signState.getSide(Side.FRONT).line(2, Component.text(player.name).color(NamedTextColor.BLACK))
                signState.update(true)
            }
        }
    }

    fun itemDropEvent(targetPlayer: Player? = null) {
        val player = targetPlayer ?: plugin.server.onlinePlayers.randomOrNull() ?: return
        val itemInHand = player.inventory.itemInMainHand
        if (itemInHand.type != Material.AIR) {
            player.world.dropItemNaturally(player.location, itemInHand)
            player.inventory.setItemInMainHand(ItemStack(Material.AIR))
            player.sendMessage(Component.text("You don't need this.").color(NamedTextColor.DARK_RED))
        }
    }

    fun triggerCageTrap(targetPlayer: Player? = null) {
        val player = targetPlayer ?: plugin.server.onlinePlayers.randomOrNull() ?: return
        val world = player.world
        val oldLocation = player.location.clone()
        isTrapping = true
        val cageLoc = player.location.clone().add(20.0, 0.0, 20.0)
        cageLoc.y = world.getHighestBlockYAt(cageLoc.blockX, cageLoc.blockZ).toDouble() + 2.0
        val blocksToReset = mutableMapOf<Location, Material>()
        for (x in -1..1) for (z in -1..1) for (y in 0..3) {
            val b = cageLoc.clone().add(x.toDouble(), y.toDouble(), z.toDouble()).block
            blocksToReset[b.location] = b.type
            if (y == 0) b.type = Material.OBSIDIAN else if (y == 3 && x == 0 && z == 0) b.type = Material.AIR else if (x == -1 || x == 1 || z == -1 || z == 1 || y == 3) b.type = Material.IRON_BARS else b.type = Material.AIR
        }
        val lavaLoc = cageLoc.clone().add(0.0, 4.0, 0.0)
        blocksToReset[lavaLoc.block.location] = lavaLoc.block.type
        lavaLoc.block.type = Material.LAVA
        player.teleport(cageLoc.clone().add(0.5, 1.0, 0.5))
        player.velocity = Vector(0.0, 0.0, 0.0)
        player.addPotionEffect(PotionEffect(PotionEffectType.SLOWNESS, 220, 255))
        player.addPotionEffect(PotionEffect(PotionEffectType.MINING_FATIGUE, 220, 255))
        herobrine.setGravity(true)
        herobrine.teleport(cageLoc.clone().add(5.0, 0.0, 0.0))
        isVanished = false
        object : BukkitRunnable() {
            var timeSpent = 0
            override fun run() {
                if (player.fireTicks > 0 || timeSpent > 200 || !player.isOnline) {
                    player.teleport(oldLocation)
                    player.removePotionEffect(PotionEffectType.SLOWNESS)
                    player.removePotionEffect(PotionEffectType.MINING_FATIGUE)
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

    fun teleportToRandomPlayer(targetPlayer: Player? = null) {
        val player = targetPlayer ?: plugin.server.onlinePlayers.randomOrNull() ?: return
        val targetWorld = player.world
        val angle = Math.random() * 2 * Math.PI
        val dx = (cos(angle) * 10).toInt()
        val dz = (sin(angle) * 10).toInt()
        val newLocation = Location(targetWorld, (player.location.x + dx), (targetWorld.getHighestBlockYAt((player.location.x + dx).toInt(), (player.location.z + dz).toInt()).toDouble() + 1.0), (player.location.z + dz))
        newLocation.direction = player.location.toVector().subtract(newLocation.toVector())
        herobrine.setGravity(true)
        herobrine.teleport(newLocation)
        isVanished = false
    }

    fun placeSignNearPlayer(targetPlayer: Player? = null) {
        val player = targetPlayer ?: plugin.server.onlinePlayers.randomOrNull() ?: return
        val backLoc = player.location.clone().subtract(player.location.direction.multiply(3))
        backLoc.y = player.world.getHighestBlockYAt(backLoc.blockX, backLoc.blockZ).toDouble() + 1.0
        leaveCreepySign(backLoc, player)
    }

    fun placeCreepyBlocksNearPlayer(targetPlayer: Player? = null) {
        val player = targetPlayer ?: plugin.server.onlinePlayers.randomOrNull() ?: return
        val targetLoc = player.location.clone().add((-5..5).random().toDouble(), 0.0, (-5..5).random().toDouble())
        targetLoc.y = player.world.getHighestBlockYAt(targetLoc.blockX, targetLoc.blockZ).toDouble()
        if (targetLoc.block.type.isSolid) {
            targetLoc.block.type = Material.NETHERRACK
            targetLoc.clone().add(0.0, 1.0, 0.0).block.type = Material.FIRE
        }
    }

    private fun extinguishTorches(center: Location) {
        val radius = 3
        for (x in -radius..radius) for (y in -radius..radius) for (z in -radius..radius) {
            val block = center.clone().add(x.toDouble(), y.toDouble(), z.toDouble()).block
            if (block.type == Material.TORCH || block.type == Material.WALL_TORCH) block.type = Material.AIR
        }
    }

    private fun leaveCreepySign(location: Location, target: Player? = null) {
        val block = location.block
        if (block.type == Material.AIR) {
            block.type = Material.OAK_SIGN
            if (target != null && block.blockData is Rotatable) {
                val data = block.blockData as Rotatable
                val dir = target.location.toVector().subtract(location.toVector())
                data.rotation = getSignRotation(Location(location.world, 0.0, 0.0, 0.0).apply { direction = dir }.yaw)
                block.blockData = data
            }
            val sign = block.state as Sign
            sign.getSide(Side.FRONT).line(1, Component.text("I see you.").color(NamedTextColor.DARK_RED))
            sign.update(true)
        }
    }

    private fun getSignRotation(yaw: Float): BlockFace {
        var rot = (yaw % 360).toDouble()
        if (rot < 0) rot += 360.0
        return when {
            rot < 22.5 -> BlockFace.SOUTH
            rot < 67.5 -> BlockFace.SOUTH_WEST
            rot < 112.5 -> BlockFace.WEST
            rot < 157.5 -> BlockFace.NORTH_WEST
            rot < 202.5 -> BlockFace.NORTH
            rot < 247.5 -> BlockFace.NORTH_EAST
            rot < 292.5 -> BlockFace.EAST
            rot < 337.5 -> BlockFace.SOUTH_EAST
            else -> BlockFace.SOUTH
        }
    }
}