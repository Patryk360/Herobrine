package pl.dewersee.herobrine.functions

import org.bukkit.Bukkit
import org.bukkit.Color
import org.bukkit.Material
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
import java.util.UUID

data class BlockPosition(val x: Int, val y: Int, val z: Int, val type: Material)

class HerobrineTotem(val plugin: JavaPlugin) : Listener {

    private val totemStructure = arrayOf(
        BlockPosition(-1, -2, 1, Material.GOLD_BLOCK), BlockPosition(-1, -2, 0, Material.GOLD_BLOCK), BlockPosition(-1, -2, -1, Material.GOLD_BLOCK),
        BlockPosition(0, -2, 1, Material.GOLD_BLOCK), BlockPosition(0, -2, 0, Material.MOSSY_COBBLESTONE), BlockPosition(0, -2, -1, Material.GOLD_BLOCK),
        BlockPosition(1, -2, 1, Material.GOLD_BLOCK), BlockPosition(1, -2, 0, Material.GOLD_BLOCK), BlockPosition(1, -2, -1, Material.GOLD_BLOCK),
        BlockPosition(-1, -1, 0, Material.REDSTONE_TORCH), BlockPosition(0, -1, 1, Material.REDSTONE_TORCH), BlockPosition(0, -1, 0, Material.NETHERRACK),
        BlockPosition(0, -1, -1, Material.REDSTONE_TORCH), BlockPosition(1, -1, 0, Material.REDSTONE_TORCH)
    )

    @EventHandler
    fun onBlockIgnite(event: BlockIgniteEvent) {
        val player = event.player ?: return
        val block = event.block
        val world = block.world
        val bl = world.getBlockAt(block.x, block.y - 1, block.z)
        if (bl.type != Material.NETHERRACK) return

        var isTotem = 0
        for (bp in totemStructure) {
            val b = world.getBlockAt(block.x + bp.x, block.y + bp.y, block.z + bp.z)
            if (b.type == bp.type) isTotem++
        }

        if (isTotem >= 13) {
            if (plugin.config.getBoolean("herobrine.totem-enabled", false)) return
            if (HerobrineAi.isActive()) {
                player.sendMessage("Herobrine juz istnieje.")
                return
            }
            world.strikeLightningEffect(block.location)

            val zombie = world.spawnEntity(player.location, EntityType.ZOMBIE) as Zombie
            zombie.addScoreboardTag("herobrine")
            zombie.isPersistent = true
            zombie.isSilent = true
            zombie.removeWhenFarAway = false
            zombie.setAdult()
            zombie.setShouldBurnInDay(false)

            zombie.getAttribute(Attribute.MAX_HEALTH)?.baseValue = 150.0
            zombie.health = 150.0
            zombie.getAttribute(Attribute.ATTACK_DAMAGE)?.baseValue = 8.0
            zombie.getAttribute(Attribute.MOVEMENT_SPEED)?.baseValue = 0.32
            zombie.getAttribute(Attribute.KNOCKBACK_RESISTANCE)?.baseValue = 1.0

            zombie.addPotionEffect(PotionEffect(PotionEffectType.INVISIBILITY, Int.MAX_VALUE, 1, false, false))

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

            plugin.config.set("totem.world", world.name)
            plugin.config.set("totem.x", block.x)
            plugin.config.set("totem.y", block.y)
            plugin.config.set("totem.z", block.z)
            plugin.config.set("herobrine.totem-enabled", true)
            plugin.config.set("herobrine.death", false)
            plugin.saveConfig()

            HerobrineAi(plugin, zombie).runTaskTimer(plugin, 0L, 1L)
        }
    }

    @EventHandler
    fun onBlockBreak(event: BlockBreakEvent) {
        if (!plugin.config.getBoolean("herobrine.totem-enabled", false)) return
        val totemWorld = plugin.config.getString("totem.world") ?: return
        if (event.block.world.name != totemWorld) return
        val totemX = plugin.config.getInt("totem.x")
        val totemY = plugin.config.getInt("totem.y")
        val totemZ = plugin.config.getInt("totem.z")
        val brokenBlock = event.block
        val isTotemBlock = totemStructure.any { position ->
            brokenBlock.x == totemX + position.x &&
                brokenBlock.y == totemY + position.y &&
                brokenBlock.z == totemZ + position.z &&
                brokenBlock.type == position.type
        }
        if (!isTotemBlock) return
        plugin.config.set("herobrine.totem-enabled", false)
        plugin.config.set("herobrine.death", false)
        plugin.config.set("totem", null)
        plugin.saveConfig()
        val world = brokenBlock.world
        world.strikeLightningEffect(brokenBlock.location)
        HerobrineAi.shutdown()
        for (loadedWorld in plugin.server.worlds) {
            for (entity in loadedWorld.entities) {
                if (entity is Zombie && entity.scoreboardTags.contains("herobrine")) {
                    entity.remove()
                }
            }
        }
    }

    private fun setHerobrineSkin(meta: SkullMeta) {
        val texture = "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvYmE2YmZkOTU0MTU4YTcxMWE0MWNjMTNkYjYxN2M4ODc1ZDIzMDRhOTFkOTI4ZWFmZDJmNDU1ZDM0YzM0MmU0In19fQ=="
        try {
            val profileClass = Class.forName("com.mojang.authlib.GameProfile")
            val profile = profileClass.getConstructor(UUID::class.java, String::class.java).newInstance(UUID.randomUUID(), null)
            val propertyClass = Class.forName("com.mojang.authlib.properties.Property")
            val propertyMapClass = Class.forName("com.mojang.authlib.properties.PropertyMap")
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