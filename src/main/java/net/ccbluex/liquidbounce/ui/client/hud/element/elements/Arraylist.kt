/*
 * FDPClient Hacked Client
 * A free open source mixin-based injection hacked client for Minecraft using Minecraft Forge by LiquidBounce.
 * https://github.com/UnlegitMC/FDPClient/
 */
package net.ccbluex.liquidbounce.ui.client.hud.element.elements

import net.ccbluex.liquidbounce.LiquidBounce
import net.ccbluex.liquidbounce.features.module.Module
import net.ccbluex.liquidbounce.features.module.Category
import net.ccbluex.liquidbounce.features.module.modules.render.util.ColorMixer
import net.ccbluex.liquidbounce.ui.client.hud.designer.GuiHudDesigner
import net.ccbluex.liquidbounce.ui.client.hud.element.Border
import net.ccbluex.liquidbounce.ui.client.hud.element.Element
import net.ccbluex.liquidbounce.ui.client.hud.element.ElementInfo
import net.ccbluex.liquidbounce.ui.client.hud.element.Side
import net.ccbluex.liquidbounce.ui.client.hud.element.Side.Horizontal
import net.ccbluex.liquidbounce.ui.client.hud.element.Side.Vertical
import net.ccbluex.liquidbounce.ui.font.Fonts
import net.ccbluex.liquidbounce.ui.i18n.LanguageManager
import net.ccbluex.liquidbounce.utils.render.Animation
import net.ccbluex.liquidbounce.utils.render.ColorUtils
import net.ccbluex.liquidbounce.utils.render.RenderUtils
import net.ccbluex.liquidbounce.utils.render.ShadowUtils
import net.ccbluex.liquidbounce.value.*
import net.minecraft.client.renderer.GlStateManager
import org.lwjgl.opengl.GL11
import java.awt.Color

/**
 * CustomHUD Arraylist element
 *
 * Shows a list of enabled modules
 */
@ElementInfo(name = "Arraylist", blur = true)
class Arraylist(
    x: Double = 1.0,
    y: Double = 1.0,
    scale: Float = 1F,
    side: Side = Side(Horizontal.RIGHT, Vertical.UP)
) : Element(x, y, scale, side) {

    private val colorModeValue = ListValue("Text-Color", arrayOf("Custom", "Random", "Rainbow", "AnotherRainbow", "Slowly", "SkyRainbow","Mixer"), "Rainbow")
    private val colorRedValue = IntegerValue("Text-R", 0, 0, 255)
    private val colorGreenValue = IntegerValue("Text-G", 111, 0, 255)
    private val colorBlueValue = IntegerValue("Text-B", 255, 0, 255)
    private val tagColorModeValue = ListValue("Tag-Color", arrayOf("Custom", "Random", "Rainbow", "AnotherRainbow", "Slowly", "SkyRainbow","Mixer"), "Custom")
    private val tagColorRedValue = IntegerValue("Tag-R", 195, 0, 255)
    private val tagColorGreenValue = IntegerValue("Tag-G", 195, 0, 255)
    private val tagColorBlueValue = IntegerValue("Tag-B", 195, 0, 255)
    private val rectColorModeValue = ListValue("Rect-Color", arrayOf("Custom", "Random", "Rainbow", "AnotherRainbow", "Slowly", "SkyRainbow","Mixer"), "Rainbow")
    private val rectColorRedValue = IntegerValue("Rect-R", 255, 0, 255)
    private val rectColorGreenValue = IntegerValue("Rect-G", 255, 0, 255)
    private val rectColorBlueValue = IntegerValue("Rect-B", 255, 0, 255)
    private val rectColorBlueAlpha = IntegerValue("Rect-Alpha", 255, 0, 255)
    private val saturationValue = FloatValue("Random-Saturation", 0.9f, 0f, 1f)
    private val brightnessValue = FloatValue("Random-Brightness", 1f, 0f, 1f)
    private val mixerSecValue = IntegerValue("Mixer-Seconds", 2, 1, 10)
    private val mixerDistValue = IntegerValue("Mixer-Distance", 2, 0, 10)
    private val tagsValue = ListValue("TagsStyle", arrayOf("-", "|", "()", "[]", "<>", ">", "->", "=", "Space", "None"), "Space")
    private val shadow = BoolValue("ShadowText", false)
    private val rectblur = BoolValue("RectBlur", false)
    private val split = BoolValue("SplitName", false)
    private val slideInAnimation = BoolValue("SlideInAnimation", true)
    private val noRenderModules = BoolValue("NoRenderModules", true)
    private val backgroundColorModeValue = ListValue("Background-Color", arrayOf("Custom", "Random", "Rainbow", "AnotherRainbow", "Slowly", "SkyRainbow","Mixer"), "Custom")
    private val backgroundColorRedValue = IntegerValue("Background-R", 0, 0, 255)
    private val backgroundColorGreenValue = IntegerValue("Background-G", 0, 0, 255)
    private val backgroundColorBlueValue = IntegerValue("Background-B", 0, 0, 255)
    private val backgroundColorAlphaValue = IntegerValue("Background-Alpha", 20, 0, 255)
    private val backgroundExpand = IntegerValue("Background-Expand", 2, 0, 10)
    private val shadowShaderValue = BoolValue("Shadow", false)
    private val shadowNoCutValue = BoolValue("Shadow-NoCut", false)
    private val shadowStrength = IntegerValue("Shadow-Strength", 1, 1, 30)
    private val shadowColorMode = ListValue("Shadow-Color", arrayOf("Background", "Text", "Custom"), "Background")
    private val shadowColorRedValue = IntegerValue("Shadow-Red", 0, 0, 255)
    private val shadowColorGreenValue = IntegerValue("Shadow-Green", 111, 0, 255)
    private val shadowColorBlueValue = IntegerValue("Shadow-Blue", 255, 0, 255)
    private val rainbowSpeed = IntegerValue("RainbowSpeed", 1, 1, 10)
    private val rectValue = ListValue("Rect", arrayOf("None", "Left", "Right", "Outline", "Special", "Top"), "Right")
    private val jelloblur = BoolValue("JelloBlur",false)
    private val caseValue = ListValue("Case", arrayOf("Upper", "Normal", "Lower"), "Normal")
    private val spaceValue = FloatValue("Space", 0F, 0F, 5F)
    private val textHeightValue = FloatValue("TextHeight", 11F, 1F, 20F)
    private val textYValue = FloatValue("TextY", 1F, 0F, 20F)
    private val fontValue = FontValue("Font", Fonts.font35)

    private var x2 = 0
    private var y2 = 0F

    private var modules = emptyList<Module>()

    // Animation getters advance with time. Sample once for the shadow, cutout and foreground.
    private class Row {
        var x = 0F
        var y = 0F
        var moduleColor = 0
        var mixerColor = 0
    }

    private val rows = ArrayList<Row>()

    private fun shouldExpect(module: Module): Boolean {
        return noRenderModules.get() && module.category == Category.RENDER
    }

    private fun changeCase(inStr: String): String {
        val str = LanguageManager.replace(inStr)
        return when (caseValue.get()) {
            "Upper" -> str.uppercase()
            "Lower" -> str.lowercase()
            else -> str
        }
    }

    private fun getModuleTag(module: Module): String {
        val style = tagsValue.get()
        if (style == "None") return ""
        val tag = module.tag ?: return ""
        return when (style) {
            "-" -> " - $tag"
            "|" -> " | $tag"
            "()" -> " ($tag)"
            "[]" -> " [$tag]"
            "<>" -> " <$tag>"
            "Space" -> " $tag"
            ">" -> " > $tag"
            "->" -> " -> $tag"
            "=" -> " = $tag"
            else -> ""
        }
    }

    private fun getModuleName(module: Module) = if (split.get()) { module.splicedName } else { module.localizedName }

    private fun drawListShadow(textHeight: Float, rightRect: Boolean, customColor: Color, background: Color) {
        val leftOffset = if (rightRect) 3F else 2F
        val right = if (rightRect) -1F else 0F
        val shadowMode = shadowColorMode.get()
        val textMode = colorModeValue.get().lowercase()
        val solidColor = if (shadowMode == "Background") background.rgb or (0xFF shl 24)
            else Color(shadowColorRedValue.get(), shadowColorGreenValue.get(), shadowColorBlueValue.get()).rgb

        fun drawRows(cut: Boolean) {
            GL11.glPushMatrix()
            try {
                GL11.glTranslated(renderX, renderY, 0.0)
                for (index in modules.indices) {
                    val row = rows[index]
                    val left = row.x - leftOffset
                    if (cut) {
                        RenderUtils.quickDrawRect(left, row.y, right, row.y + textHeight)
                        continue
                    }
                    val color = if (shadowMode != "Text") solidColor else when (textMode) {
                        "random" -> row.moduleColor
                        "rainbow" -> ColorUtils.hslRainbow(index + 1, indexOffset = 100 * rainbowSpeed.get()).rgb
                        "skyrainbow" -> ColorUtils.skyRainbow(index, saturationValue.get(), brightnessValue.get(), rainbowSpeed.get().toDouble()).rgb
                        "slowly" -> ColorUtils.slowlyRainbow(System.nanoTime(), index * 30 * rainbowSpeed.get(), saturationValue.get(), brightnessValue.get()).rgb
                        "anotherrainbow" -> ColorUtils.fade(customColor, 100, index + 1).rgb
                        "mixer" -> row.mixerColor
                        else -> customColor.rgb
                    }
                    RenderUtils.newDrawRect(left, row.y, right, row.y + textHeight, color)
                }
            } finally {
                GL11.glPopMatrix()
            }
        }

        GL11.glPushMatrix()
        try {
            GL11.glTranslated(-renderX, -renderY, 0.0)
            ShadowUtils.shadow(shadowStrength.get().toFloat(), { drawRows(false) }, {
                if (!shadowNoCutValue.get()) drawRows(true)
            })
        } finally {
            GL11.glPopMatrix()
        }
    }

    override fun drawElement(partialTicks: Float): Border? {
        val fontRenderer = fontValue.get()

        for (module in LiquidBounce.moduleManager) {
            if (!module.array || shouldExpect(module) || (!module.state && module.slide == 0F && (module.yPosAnimation == null || module.yPosAnimation!!.state == Animation.EnumAnimationState.STOPPED))) continue

            module.width = fontRenderer.getStringWidth(changeCase(getModuleName(module) + getModuleTag(module)))

            val targetSlide = if (module.state) { module.width.toFloat() } else { 0f }
            if (module.slide != targetSlide) {
                module.slide = targetSlide
            }
        }

        // Draw arraylist
        val colorMode = colorModeValue.get().lowercase()
        val rectColorMode = rectColorModeValue.get().lowercase()
        val backgroundColorMode = backgroundColorModeValue.get().lowercase()
        val tagColorMode = tagColorModeValue.get().lowercase()
        val customColor = Color(colorRedValue.get(), colorGreenValue.get(), colorBlueValue.get())
        val tagCustomColor = Color(tagColorRedValue.get(), tagColorGreenValue.get(), tagColorBlueValue.get())
        val rectCustomColor = Color(rectColorRedValue.get(), rectColorGreenValue.get(), rectColorBlueValue.get(), rectColorBlueAlpha.get())
        val space = spaceValue.get()
        val textHeight = textHeightValue.get()
        val textY = textYValue.get()
        val rectMode = rectValue.get().lowercase()
        val backgroundCustomColor = Color(backgroundColorRedValue.get(), backgroundColorGreenValue.get(), backgroundColorBlueValue.get(), backgroundColorAlphaValue.get())
        val textShadow = shadow.get()
        val textSpacer = textHeight + space
        val saturation = saturationValue.get()
        val brightness = brightnessValue.get()

        val useMixer = colorMode == "mixer" || backgroundColorMode == "mixer" || rectColorMode == "mixer"
        val useRandom = colorMode == "random" || backgroundColorMode == "random" ||
                rectColorMode == "random" || tagColorMode == "random"
        val down = side.vertical == Vertical.DOWN
        val leftAligned = side.horizontal == Horizontal.LEFT
        val leftOffset = if (rectMode == "left") 5 else 2

        fun drawTag(index: Int, tag: String, name: String, x: Float, y: Float) {
            if (tag.isEmpty()) return
            val color = when (tagColorMode) {
                "rainbow" -> if (leftAligned) ColorUtils.hslRainbow(index + 1, indexOffset = 100 * rainbowSpeed.get()) else ColorUtils.rainbow()
                "random" -> ColorUtils.reverseColor(Color(rows[index].moduleColor))
                "skyrainbow" -> ColorUtils.reverseColor(ColorUtils.skyRainbow(index, saturation, brightness, rainbowSpeed.get().toDouble()))
                "slowly" -> ColorUtils.reverseColor(ColorUtils.slowlyRainbow(System.nanoTime(), index * 30 * rainbowSpeed.get(), saturation, brightness))
                "anotherrainbow" -> ColorUtils.fade(tagCustomColor, 100, index + 1)
                else -> tagCustomColor
            }
            fontRenderer.drawString(tag, x + fontRenderer.getStringWidth(name), y, color.rgb, textShadow)
        }

        modules.forEachIndexed { index, module ->
            if (index == rows.size) rows.add(Row())
            val row = rows[index]
            row.x = if (leftAligned) -(module.width - module.slide) + leftOffset else -module.slide - 2
            row.y = module.yPos
            val targetY = when {
                slideInAnimation.get() && !module.state -> if (down) 0F else -textHeight
                down -> -textSpacer * (index + 1)
                else -> textSpacer * index
            }
            if (row.y != targetY) module.yPos = targetY
            if (useRandom) row.moduleColor = Color.HSBtoRGB(module.hue, saturation, brightness)
            if (useMixer) row.mixerColor = ColorMixer.getMixedColor(-index * mixerDistValue.get() * 10, mixerSecValue.get()).rgb
        }

        when (side.horizontal) {
            Horizontal.RIGHT, Horizontal.MIDDLE -> {
                val rightRect = rectMode == "right"
                if (modules.isNotEmpty() && shadowShaderValue.get()) {
                    drawListShadow(textHeight, rightRect, customColor, backgroundCustomColor)
                }
                modules.forEachIndexed { index, module ->
                    val row = rows[index]
                    val xPos = row.x
                    val yPos = row.y
                    val moduleColor = row.moduleColor
                    val mixerColor = row.mixerColor
                    val rectX = xPos - if (rightRect) 5 else 2
                    blur(rectX - backgroundExpand.get(), yPos, if (rightRect) -3F else 0F, yPos + textHeight)
                    if(rectblur.equals(true)) {
                        RenderUtils.drawcircleshadow(rectX - backgroundExpand.get() - 35f, yPos-35f, module.width.toFloat() +70f, 70f)
                    }

                    val mName = changeCase(getModuleName(module))
                    val mTag = changeCase(getModuleTag(module))

                    if (rectMode != "none") {
                        val rectColor = when (rectColorMode) {
                            "rainbow" -> ColorUtils.rainbow().rgb
                            "random" -> moduleColor
                            "skyrainbow" -> ColorUtils.skyRainbow(index, saturationValue.get(), brightnessValue.get(), rainbowSpeed.get().toDouble()).rgb
                            "slowly" -> ColorUtils.slowlyRainbow(System.nanoTime(), index * 30 * rainbowSpeed.get(), saturationValue.get(), brightnessValue.get()).rgb
                            "anotherrainbow" -> ColorUtils.fade(rectCustomColor, 100, index + 1).rgb
                            "mixer" -> mixerColor
                            else -> rectCustomColor.rgb
                        }

                        when (rectMode) {
                            "left" -> RenderUtils.drawRect(xPos - 5, yPos, xPos - 2, yPos + textHeight,
                                rectColor)
                            "right" -> RenderUtils.drawRect(-3F, yPos, 0F,
                                yPos + textHeight, rectColor)
                            "outline" -> {
                                RenderUtils.drawRect(-1F, yPos - 1F, 0F,
                                    yPos + textHeight, rectColor)
                                RenderUtils.drawRect(xPos - 3, yPos, xPos - 2, yPos + textHeight,
                                    rectColor)
                                if (module != modules[0]) {
                                    RenderUtils.drawRect(xPos - 3 - (modules[index - 1].width - module.width), yPos, xPos - 2, yPos + 1,
                                        rectColor)
                                    if (module == modules[modules.size - 1]) {
                                        RenderUtils.drawRect(xPos - 3, yPos + textHeight, 0.0F, yPos + textHeight + 1,
                                            rectColor)
                                    }
                                }
                            }
                            "special" -> {
                                if (module == modules[0]) {
                                    RenderUtils.drawRect(xPos - 2, yPos, 0F, yPos - 1, rectColor)
                                }
                                if (module == modules[modules.size - 1]) {
                                    RenderUtils.drawRect(xPos - 2, yPos + textHeight, 0F, yPos + textHeight + 1, rectColor)
                                }
                            }
                            "top" -> {
                                if (module == modules[0]) {
                                    RenderUtils.drawRect(xPos - 2, yPos, 0F, yPos - 1, rectColor)
                                }
                            }
                        }
                    }

                        RenderUtils.drawRect(
                            rectX - backgroundExpand.get(),
                            yPos,
                            if (rightRect) -3F else 0F,
                            yPos + textHeight,
                            when (backgroundColorMode) {
                                "rainbow" -> ColorUtils.rainbow().rgb
                                "random" -> moduleColor
                                "skyrainbow" -> ColorUtils.skyRainbow(index, saturationValue.get(), brightnessValue.get(), rainbowSpeed.get().toDouble()).rgb
                                "slowly" -> ColorUtils.slowlyRainbow(System.nanoTime(), index * 30 * rainbowSpeed.get(), saturationValue.get(), brightnessValue.get()).rgb
                                "anotherrainbow" -> ColorUtils.fade(backgroundCustomColor, 100, index + 1).rgb
                                "mixer" -> mixerColor
                                else -> backgroundCustomColor.rgb
                            }
                        )
                    if(jelloblur.equals(true)){
                        RenderUtils.drawcircleshadow(rectX - backgroundExpand.get(), yPos-5f, module.width.toFloat() +5f, textHeight + 8f)
                    }

                    val nameX = xPos - if (rightRect) 3 else 0
                    fontRenderer.drawString(mName, nameX, yPos + textY,
                        when (colorMode) {
                            "rainbow" -> ColorUtils.rainbow().rgb
                            "random" -> moduleColor
                            "skyrainbow" -> ColorUtils.skyRainbow(index, saturationValue.get(), brightnessValue.get(), rainbowSpeed.get().toDouble()).rgb
                            "slowly" -> ColorUtils.slowlyRainbow(System.nanoTime(), index * 30 * rainbowSpeed.get(), saturationValue.get(), brightnessValue.get()).rgb
                            "anotherrainbow" -> ColorUtils.fade(customColor, 100, index + 1).rgb
                            "mixer" -> mixerColor
                            else -> customColor.rgb
                        }, textShadow)

                    drawTag(index, mTag, mName, nameX, yPos + textY)
                }
            }

            Horizontal.LEFT -> {
                modules.forEachIndexed { index, module ->
                    val row = rows[index]
                    val xPos = row.x
                    val yPos = row.y
                    val moduleColor = row.moduleColor
                    val mixerColor = row.mixerColor
                    val rightEdge = xPos + module.width + if (rectMode == "right") 5 else 2 + backgroundExpand.get()
                    blur(0F, yPos, rightEdge, yPos + textHeight)

                    RenderUtils.drawRect(
                        0F,
                        yPos,
                        rightEdge,
                        yPos + textHeight,
                        when (backgroundColorMode) {
                            "rainbow" -> ColorUtils.hslRainbow(index + 1, indexOffset = 100 * rainbowSpeed.get()).rgb
                            "random" -> moduleColor
                            "skyrainbow" -> ColorUtils.skyRainbow(index, saturationValue.get(), brightnessValue.get(), rainbowSpeed.get().toDouble()).rgb
                            "slowly" -> ColorUtils.slowlyRainbow(System.nanoTime(), index * 30 * rainbowSpeed.get(), saturationValue.get(), brightnessValue.get()).rgb
                            "anotherrainbow" -> ColorUtils.fade(backgroundCustomColor, 100, index + 1).rgb
                            "mixer" -> mixerColor
                            else -> backgroundCustomColor.rgb
                        }
                    )

                    val mName = changeCase(getModuleName(module))
                    val mTag = changeCase(getModuleTag(module))
                    fontRenderer.drawString(mName, xPos, yPos + textY, when (colorMode) {
                        "rainbow" -> ColorUtils.hslRainbow(index + 1, indexOffset = 100 * rainbowSpeed.get()).rgb
                        "random" -> moduleColor
                        "skyrainbow" -> ColorUtils.skyRainbow(index, saturationValue.get(), brightnessValue.get(), rainbowSpeed.get().toDouble()).rgb
                        "slowly" -> ColorUtils.slowlyRainbow(System.nanoTime(), index * 30 * rainbowSpeed.get(), saturationValue.get(), brightnessValue.get()).rgb
                        "anotherrainbow" -> ColorUtils.fade(customColor, 100, index + 1).rgb
                        "mixer" -> mixerColor
                        else -> customColor.rgb
                    }, textShadow)

                    drawTag(index, mTag, mName, xPos, yPos + textY)

                    if (rectMode != "none") {
                        val rectColor = when (rectColorMode) {
                            "rainbow" -> ColorUtils.hslRainbow(index + 1, indexOffset = 100 * rainbowSpeed.get()).rgb
                            "random" -> moduleColor
                            "skyrainbow" -> ColorUtils.skyRainbow(index, saturationValue.get(), brightnessValue.get(), rainbowSpeed.get().toDouble()).rgb
                            "slowly" -> ColorUtils.slowlyRainbow(System.nanoTime(), index * 30 * rainbowSpeed.get(), saturationValue.get(), brightnessValue.get()).rgb
                            "anotherrainbow" -> ColorUtils.fade(rectCustomColor, 100, index + 1).rgb
                            "mixer" -> mixerColor
                            else -> rectCustomColor.rgb
                        }

                        when {
                            rectMode == "left" ->
                                RenderUtils.drawRect(0F, yPos - 1, 3F, yPos + textHeight, rectColor)
                            rectMode == "right" ->
                                RenderUtils.drawRect(xPos + module.width + 2, yPos, xPos + module.width + 2 + 3, yPos + textHeight, rectColor)
                        }
                    }
                }
            }
        }

        // Draw border
        if (mc.currentScreen is GuiHudDesigner) {
            x2 = Int.MIN_VALUE

            if (modules.isEmpty()) {
                return if (side.horizontal == Horizontal.LEFT) {
                    Border(0F, -1F, 20F, 20F)
                } else {
                    Border(0F, -1F, -20F, 20F)
                }
            }

            for (module in modules) {
                when (side.horizontal) {
                    Horizontal.RIGHT, Horizontal.MIDDLE -> {
                        val xPos = -module.slide.toInt() - 2
                        if (x2 == Int.MIN_VALUE || xPos < x2) x2 = xPos
                    }
                    Horizontal.LEFT -> {
                        val xPos = module.slide.toInt() + 14
                        if (x2 == Int.MIN_VALUE || xPos > x2) x2 = xPos
                    }
                }
            }
            y2 = (if (side.vertical == Vertical.DOWN) -textSpacer else textSpacer) * modules.size

            return Border(0F, 0F, x2 - 7F, y2 - if (side.vertical == Vertical.DOWN) 1F else 0F)
        }

        GlStateManager.resetColor()
        return null
    }

    override fun updateElement() {
        modules = LiquidBounce.moduleManager
            .filter { it.array && !shouldExpect(it) && (it.state || it.slide > 0 || !(it.yPosAnimation==null || it.yPosAnimation!!.state==Animation.EnumAnimationState.STOPPED)) }
            .sortedBy { -it.width }
    }

    override fun drawBoarderBlur(blurRadius: Float) {}
}
