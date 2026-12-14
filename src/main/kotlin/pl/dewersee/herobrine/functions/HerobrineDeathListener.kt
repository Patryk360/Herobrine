package pl.dewersee.herobrine.functions

import net.kyori.adventure.text.Component
import net.kyori.adventure.text.format.NamedTextColor
import org.bukkit.*
import org.bukkit.attribute.Attribute
import org.bukkit.entity.EntityType
import org.bukkit.entity.Zombie
import org.bukkit.event.EventHandler
import org.bukkit.event.Listener
import org.bukkit.event.entity.EntityDeathEvent
import org.bukkit.inventory.ItemStack
import org.bukkit.inventory.meta.LeatherArmorMeta
import org.bukkit.inventory.meta.SkullMeta
import org.bukkit.plugin.java.JavaPlugin
import org.bukkit.potion.PotionEffect
import org.bukkit.potion.PotionEffectType
import org.bukkit.scheduler.BukkitRunnable
import java.lang.reflect.Field
import java.util.*

class HerobrineDeathListener(val plugin: JavaPlugin) : Listener {

    @EventHandler
    fun onHerobrineDeath(event: EntityDeathEvent) {
        val entity = event.entity

        if (entity is Zombie && entity.scoreboardTags.contains("herobrine")) {
            if (HerobrineAi.instance?.herobrine == entity) {
                HerobrineAi.shutdown()
            }
            val loc = entity.location
            val world = loc.world

            world.playSound(loc, Sound.ENTITY_WITHER_DEATH, 1.0f, 0.8f)
            world.spawnParticle(Particle.SMOKE, loc.add(0.0, 1.0, 0.0), 30, 0.3, 0.4, 0.3, 0.02)
            world.spawnParticle(Particle.EXPLOSION, loc, 3, 0.2, 0.2, 0.2, 0.01)

            event.drops.clear()
            event.droppedExp = 0

            if (plugin.config.getBoolean("herobrine.totem-enabled", false)) {
                Bukkit.broadcast(Component.text("You cannot kill me...").color(NamedTextColor.DARK_RED))

                val deathTimeoutSeconds = plugin.config.getInt("herobrine.death-timeout", 120).coerceIn(5, 86400)
                val deathTimeoutTicks = deathTimeoutSeconds * 20L
                scheduleRespawn(deathTimeoutTicks)
            } else {
                plugin.config.set("herobrine.death", true)
                plugin.saveConfig()
            }
        }
    }

    private fun scheduleRespawn(delayTicks: Long) {
        object : BukkitRunnable() {
            override fun run() {
                if (!plugin.config.getBoolean("herobrine.totem-enabled", false)) return
                if (HerobrineAi.isActive()) return
                if (plugin.server.onlinePlayers.isEmpty()) {
                    scheduleRespawn(1200L)
                    return
                }
                respawnHerobrine()
            }
        }.runTaskLater(plugin, delayTicks)
    }

    private fun respawnHerobrine() {
        if (!plugin.config.getBoolean("herobrine.totem-enabled", false)) return
        if (HerobrineAi.isActive()) return

        val player = plugin.server.onlinePlayers.randomOrNull() ?: return
        val world = player.world

        val spawnLoc = player.location.clone().add(15.0, 0.0, 15.0)
        spawnLoc.y = world.getHighestBlockYAt(spawnLoc.blockX, spawnLoc.blockZ).toDouble() + 1.0

        world.strikeLightningEffect(spawnLoc)

        val zombie = world.spawnEntity(spawnLoc, EntityType.ZOMBIE) as Zombie
        zombie.addScoreboardTag("herobrine")
        zombie.isCustomNameVisible = false
        zombie.isSilent = true
        zombie.removeWhenFarAway = false
        zombie.isPersistent = true
        zombie.setAdult()
        zombie.setShouldBurnInDay(false)

        zombie.getAttribute(Attribute.MAX_HEALTH)?.baseValue = 150.0
        zombie.health = 150.0
        zombie.getAttribute(Attribute.ATTACK_DAMAGE)?.baseValue = 8.0
        zombie.getAttribute(Attribute.MOVEMENT_SPEED)?.baseValue = 0.32
        zombie.getAttribute(Attribute.KNOCKBACK_RESISTANCE)?.baseValue = 1.0

        val equipment = zombie.equipment
        if (equipment != null) {
            val head = ItemStack(Material.PLAYER_HEAD)
            val headMeta = head.itemMeta as SkullMeta
            setHerobrineSkin(headMeta)
            head.itemMeta = headMeta
            equipment.helmet = head

            equipment.chestplate = createArmor(Material.LEATHER_CHESTPLATE, 0, 170, 170)
            equipment.leggings = createArmor(Material.LEATHER_LEGGINGS, 45, 45, 120)
            equipment.boots = createArmor(Material.LEATHER_BOOTS, 150, 150, 150)

            equipment.helmetDropChance = 0f
            equipment.chestplateDropChance = 0f
            equipment.leggingsDropChance = 0f
            equipment.bootsDropChance = 0f
        }

        zombie.addPotionEffect(PotionEffect(PotionEffectType.INVISIBILITY, Int.MAX_VALUE, 1, false, false))

        HerobrineAi(plugin, zombie).runTaskTimer(plugin, 0L, 1L)
    }

    private fun setHerobrineSkin(meta: SkullMeta) {
        val texture = "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvYmE2YmZkOTU0MTU4YTcxMWE0MWNjMTNkYjYxN2M4ODc1ZDIzMDRhOTFkOTI4ZWFmZDJmNDU1ZDM0YzM0MmU0In19fQ=="
        try {
            val profileClass = Class.forName("com.mojang.authlib.GameProfile")
            val propertyClass = Class.forName("com.mojang.authlib.properties.Property")
            val propertyMapClass = Class.forName("com.mojang.authlib.properties.PropertyMap")

            val profile = profileClass.getConstructor(UUID::class.java, String::class.java).newInstance(UUID.randomUUID(), null)
            val property = try {
                propertyClass.getConstructor(String::class.java, String::class.java).newInstance("textures", texture)
            } catch (e: NoSuchMethodException) {
                propertyClass.getConstructor(String::class.java, String::class.java, String::class.java).newInstance("textures", texture, null)
            }

            val getProperties = profileClass.getMethod("getProperties")
            val properties = getProperties.invoke(profile)

            val putMethod = propertyMapClass.getMethod("put", Any::class.java, Any::class.java)
            putMethod.invoke(properties, "textures", property)

            val profileField: Field = meta.javaClass.getDeclaredField("profile")
            profileField.isAccessible = true
            profileField.set(meta, profile)
        } catch (e: Exception) {
            meta.owningPlayer = Bukkit.getOfflinePlayer(UUID.fromString("6a94de64-c4b2-4714-aef3-82977a3d7615"))
        }
    }

    private fun createArmor(m: Material, r: Int, g: Int, b: Int): ItemStack {
        val i = ItemStack(m)
        val meta = i.itemMeta as LeatherArmorMeta
        meta.setColor(Color.fromRGB(r, g, b))
        i.itemMeta = meta
        return i
    }
}