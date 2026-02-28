package pl.dewersee.herobrine.functions

import net.kyori.adventure.text.Component
import net.kyori.adventure.text.format.NamedTextColor
import org.bukkit.Bukkit
import org.bukkit.Color
import org.bukkit.Material
import org.bukkit.Sound
import org.bukkit.attribute.Attribute
import org.bukkit.entity.EntityType
import org.bukkit.entity.Zombie
import org.bukkit.event.EventHandler
import org.bukkit.event.Listener
import org.bukkit.event.block.BlockBreakEvent
import org.bukkit.event.block.BlockIgniteEvent
import org.bukkit.inventory.ItemStack
import org.bukkit.inventory.meta.LeatherArmorMeta
import org.bukkit.inventory.meta.SkullMeta
import org.bukkit.plugin.java.JavaPlugin
import org.bukkit.potion.PotionEffect
import org.bukkit.potion.PotionEffectType
import java.lang.reflect.Field
import java.util.*

data class BlockPosition(val x: Int, val y: Int, val z: Int, val type: Material)

class HerobrineTotem(val plugin: JavaPlugin) : Listener {

    @EventHandler
    fun onBlockIgnite(event: BlockIgniteEvent) {
        val player = event.player ?: return
        val block = event.block
        val world = block.world

        val bl = world.getBlockAt(block.x, block.y - 1, block.z)
        if (bl.type != Material.NETHERRACK) return

        val totemBlocks = arrayOf(
            BlockPosition(-1, -2, 1, Material.GOLD_BLOCK), BlockPosition(-1, -2, 0, Material.GOLD_BLOCK), BlockPosition(-1, -2, -1, Material.GOLD_BLOCK),
            BlockPosition(0, -2, 1, Material.GOLD_BLOCK), BlockPosition(0, -2, 0, Material.MOSSY_COBBLESTONE), BlockPosition(0, -2, -1, Material.GOLD_BLOCK),
            BlockPosition(1, -2, 1, Material.GOLD_BLOCK), BlockPosition(1, -2, 0, Material.GOLD_BLOCK), BlockPosition(1, -2, -1, Material.GOLD_BLOCK),
            BlockPosition(-1, -1, 1, Material.AIR), BlockPosition(-1, -1, 0, Material.REDSTONE_TORCH), BlockPosition(-1, -1, -1, Material.AIR),
            BlockPosition(0, -1, 1, Material.REDSTONE_TORCH), BlockPosition(0, -1, 0, Material.NETHERRACK), BlockPosition(0, -1, -1, Material.REDSTONE_TORCH),
            BlockPosition(1, -1, 1, Material.AIR), BlockPosition(1, -1, 0, Material.REDSTONE_TORCH), BlockPosition(1, -1, -1, Material.AIR)
        )

        var isTotem = 0
        for (bp in totemBlocks) {
            val b = world.getBlockAt(block.x + bp.x, block.y + bp.y, block.z + bp.z)
            if (b.type != bp.type) break
            isTotem++
        }

        if (isTotem == 18) {
            if (plugin.config.getBoolean("herobrine.totem-enabled", false)) {
                player.sendMessage(Component.text("Herobrine is already here...").color(NamedTextColor.DARK_RED))
                event.isCancelled = true
                return
            }

            for (w in plugin.server.worlds) {
                for (entity in w.entities) {
                    if (entity is Zombie && entity.scoreboardTags.contains("herobrine")) {
                        entity.remove()
                    }
                }
            }

            player.sendMessage(Component.text("Herobrine come back!").color(NamedTextColor.RED))
            world.strikeLightningEffect(block.location)

            val zombie = world.spawnEntity(player.location, EntityType.ZOMBIE) as Zombie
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

            plugin.config.set("totem.world", world.name)
            plugin.config.set("totem.x", block.x)
            plugin.config.set("totem.y", block.y - 1)
            plugin.config.set("totem.z", block.z)

            plugin.config.set("herobrine.totem-enabled", true)
            plugin.saveConfig()

            HerobrineAI(plugin, zombie).runTaskTimer(plugin, 0L, 1L)
        }
    }

    @EventHandler
    fun onBlockBreak(event: BlockBreakEvent) {
        if (!plugin.config.getBoolean("herobrine.totem-enabled", false)) return

        val tw = plugin.config.getString("totem.world") ?: return
        if (event.block.world.name != tw) return

        val tx = plugin.config.getInt("totem.x")
        val ty = plugin.config.getInt("totem.y")
        val tz = plugin.config.getInt("totem.z")

        val bx = event.block.x
        val by = event.block.y
        val bz = event.block.z

        if (Math.abs(bx - tx) <= 1 && Math.abs(bz - tz) <= 1 && (by == ty || by == ty - 1)) {

            plugin.config.set("herobrine.totem-enabled", false)
            plugin.saveConfig()

            val world = event.block.world
            world.strikeLightningEffect(event.block.location)
            world.playSound(event.block.location, Sound.ENTITY_ENDER_DRAGON_DEATH, 1.0f, 0.5f)

            Bukkit.broadcast(Component.text("The curse has been lifted...").color(NamedTextColor.GREEN))

            for (entity in world.entities) {
                if (entity is Zombie && entity.scoreboardTags.contains("herobrine")) {
                    entity.health = 0.0
                }
            }
        }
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