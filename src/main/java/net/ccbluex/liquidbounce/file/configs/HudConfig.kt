/*
 * LiquidBounce Hacked Client
 * A free open source mixin-based injection hacked client for Minecraft using Minecraft Forge.
 * https://github.com/CCBlueX/LiquidBounce/
 */
package net.ccbluex.liquidbounce.file.configs

import com.google.gson.JsonArray
import com.google.gson.JsonObject
import net.ccbluex.liquidbounce.LiquidBounce
import net.ccbluex.liquidbounce.file.FileConfig
import net.ccbluex.liquidbounce.ui.client.hud.HUD
import net.ccbluex.liquidbounce.ui.client.hud.element.Element
import net.ccbluex.liquidbounce.ui.client.hud.element.ElementInfo
import net.ccbluex.liquidbounce.ui.client.hud.element.Side
import net.ccbluex.liquidbounce.utils.client.ClientUtils
import net.ccbluex.liquidbounce.utils.io.json
import net.ccbluex.liquidbounce.utils.io.jsonArray
import net.ccbluex.liquidbounce.utils.io.readJson
import net.ccbluex.liquidbounce.utils.io.writeJson
import net.ccbluex.liquidbounce.value.FontValue
import java.io.File
import java.io.IOException

class HudConfig(file: File) : FileConfig(file) {

    override fun loadDefault() {
        LiquidBounce.hud = HUD.createDefault()
    }

    /**
     * Load config from file
     *
     * @throws IOException
     */
    @Throws(IOException::class)
    override fun loadConfig() {
        val jsonArray = file.readJson() as? JsonArray ?: return

        // Parse into a scratch list first. The live HUD is only replaced once every entry has been
        // processed, so one broken element can no longer leave the player with an empty HUD (and
        // an empty hud.json on the next save).
        val loaded = ArrayList<Element>()

        for (jsonObject in jsonArray) {
            if (jsonObject !is JsonObject)
                continue

            if (!jsonObject.has("Type"))
                continue

            val type = jsonObject["Type"].asString

            try {
                // Match on the annotation instead of instantiating every registered element.
                // `newInstance()` runs arbitrary constructors, and another client in the mods
                // folder can contribute a class with the same element name whose constructor does
                // not match our Element. Try every candidate and keep the first that works.
                val candidates = HUD.elements.filter {
                    it.getAnnotation(ElementInfo::class.java)?.name == type
                }

                if (candidates.isEmpty()) {
                    ClientUtils.LOGGER.warn("Unrecognized HUD element: '$type'")
                    continue
                }

                var element: Element? = null

                for (candidate in candidates) {
                    try {
                        element = candidate.newInstance()
                        break
                    } catch (t: Throwable) {
                        ClientUtils.LOGGER.warn(
                            "Skipping HUD element class '${candidate.name}' for '$type': ${t.javaClass.simpleName}"
                        )
                    }
                }

                if (element == null) {
                    ClientUtils.LOGGER.error("No usable HUD element class for '$type'.")
                    continue
                }

                val newElement = element

                newElement.x = jsonObject["X"].asDouble
                newElement.y = jsonObject["Y"].asDouble
                newElement.scale = jsonObject["Scale"].asFloat
                newElement.side = Side(
                    Side.Horizontal.getByName(jsonObject["HorizontalFacing"].asString) ?: Side.Horizontal.RIGHT,
                    Side.Vertical.getByName(jsonObject["VerticalFacing"].asString) ?: Side.Vertical.UP
                )

                // Older scoreboards stored both the text and panel shadow under "Shadow".
                if (type == "Scoreboard" && !jsonObject.has("Background-Shadow") && jsonObject.has("Shadow")) {
                    jsonObject.add("Background-Shadow", jsonObject["Shadow"])
                }

                for (value in newElement.values) {
                    if (jsonObject.has(value.name))
                        value.fromJson(jsonObject[value.name])
                }

                // Support for old HUD files
                if (jsonObject.has("font"))
                    newElement.values.find { it is FontValue }?.fromJson(jsonObject["font"])

                loaded.add(newElement)
            } catch (t: Throwable) {
                ClientUtils.LOGGER.error("Error while loading custom HUD element '$type' from config.", t)
            }
        }

        val hud = LiquidBounce.hud
        hud.clearElements()
        loaded.forEach(hud::addElement)
    }

    /**
     * Save config to file
     *
     * @throws IOException
     */
    @Throws(IOException::class)
    override fun saveConfig() {
        val jsonArray = jsonArray {
            for (element in LiquidBounce.hud.elements) {
                // Values are keyed by name, so two values with the same name in one element would
                // silently overwrite each other (that is how the Scoreboard "Blur" checkbox used to
                // be reset by the generic element "Blur" slider).
                val usedNames = HashSet<String>()

                +json {
                    "Type" to element.name
                    "X" to element.x
                    "Y" to element.y
                    "Scale" to element.scale
                    "HorizontalFacing" to element.side.horizontal.sideName
                    "VerticalFacing" to element.side.vertical.sideName

                    element.values.forEach {
                        if (!usedNames.add(it.name)) {
                            ClientUtils.LOGGER.warn(
                                "[HUD] Element '${element.name}' has duplicate value name '${it.name}'; the later value overwrites the earlier one in hud.json."
                            )
                        }

                        it.name to it.toJson()
                    }
                }
            }
        }

        file.writeJson(jsonArray)
    }
}
