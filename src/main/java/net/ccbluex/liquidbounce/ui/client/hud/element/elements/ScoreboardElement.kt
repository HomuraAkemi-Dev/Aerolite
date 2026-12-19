/*
 * FDPClient Hacked Client
 * A free open source mixin-based injection hacked client for Minecraft using Minecraft Forge by LiquidBounce.
 * https://github.com/UnlegitMC/FDPClient/
 */
package net.ccbluex.liquidbounce.ui.client.hud.element.elements

import net.ccbluex.liquidbounce.LiquidBounce
import net.ccbluex.liquidbounce.features.module.modules.render.HUD
import net.ccbluex.liquidbounce.ui.client.hud.element.Border
import net.ccbluex.liquidbounce.ui.client.hud.element.Element
import net.ccbluex.liquidbounce.ui.client.hud.element.ElementInfo
import net.ccbluex.liquidbounce.ui.client.hud.element.Side
import net.ccbluex.liquidbounce.ui.font.Fonts
import net.ccbluex.liquidbounce.utils.kotlin.LruCache
import net.ccbluex.liquidbounce.utils.render.BlurUtils
import net.ccbluex.liquidbounce.utils.render.ColorUtils
import net.ccbluex.liquidbounce.utils.render.RenderUtils
import net.ccbluex.liquidbounce.utils.render.ShadowUtils
import net.ccbluex.liquidbounce.value.*
import net.minecraft.client.gui.Gui
import net.minecraft.client.renderer.GlStateManager
import net.minecraft.scoreboard.ScoreObjective
import net.minecraft.scoreboard.ScorePlayerTeam
import net.minecraft.scoreboard.Scoreboard
import net.minecraft.util.EnumChatFormatting
import org.lwjgl.opengl.GL11
import java.awt.Color
import kotlin.math.ceil
import kotlin.math.sqrt

/**
 * CustomHUD scoreboard
 *
 * Allows to move and customize minecraft scoreboard
 */
@ElementInfo(name = "Scoreboard")
class ScoreboardElement(
    x: Double = 5.0,
    y: Double = 0.0,
    scale: Float = 1F,
    side: Side = Side(Side.Horizontal.RIGHT, Side.Vertical.MIDDLE)
) : Element(x, y, scale, side) {

    private val textRedValue = IntegerValue("Text-R", 255, 0, 255)
    private val textGreenValue = IntegerValue("Text-G", 255, 0, 255)
    private val textBlueValue = IntegerValue("Text-B", 255, 0, 255)

    private val backgroundColorRedValue = IntegerValue("Background-R", 0, 0, 255)
    private val backgroundColorGreenValue = IntegerValue("Background-G", 0, 0, 255)
    private val backgroundColorBlueValue = IntegerValue("Background-B", 0, 0, 255)
    private val backgroundColorAlphaValue = IntegerValue("Background-Alpha", 95, 0, 255)

    private val shadowShaderValue = BoolValue("Background-Shadow", false)
    private val shadowStrength = FloatValue("Shadow-Strength", 0F, 0F, 30F).displayable{ shadowShaderValue.get() }
    // NOTE: this used to be named "Blur" as well, which collided with Element's generic float
    // value of the same name. HudConfig writes both values into the same JSON object, so the float
    // (0.0) always overwrote the boolean and the checkbox reset to false on every restart.
    private val blurValue2 = BoolValue("Background-Blur", true)
    private val blurStrength = FloatValue("Blur-Strength", 0F, 0F, 30F).displayable { blurValue2.get() }
    private val blurStyle2 = ListValue("Background-Blur-Style", BlurUtils.BlurStyle.names, "Normal")
        .displayable { blurValue2.get() }
    private val blurRefract2 = FloatValue("Background-Blur-Refract", 100F, 0F, 300F)
        .displayable { blurValue2.get() && blurStyle2.get().equals("LiquidGlass", true) }


    private val rectValue = BoolValue("Rect", false)
    private val bgRoundedValue = BoolValue("BgRounded", true)
    private val roundStrength = FloatValue("RoundStrength", 5F, 0F, 30F).displayable { bgRoundedValue.get() }
    private val rectColorModeValue = ListValue("Rect-Color", arrayOf("Custom", "Rainbow"), "Custom")
    private val rectColorRedValue = IntegerValue("Rect-R", 0, 0, 255)
    private val rectColorGreenValue = IntegerValue("Rect-G", 111, 0, 255)
    private val rectColorBlueValue = IntegerValue("Rect-B", 255, 0, 255)
    private val rectColorBlueAlpha = IntegerValue("Rect-Alpha", 255, 0, 255)



    private val rectBlurSet = BoolValue("RectExpandBlur", true)
    private val rainbowBarValue = BoolValue("RainbowBar", false)
    private val shadowValue = BoolValue("Shadow", false)
    private val serverValue = ListValue("ServerIp", arrayOf("None", "ClientName", "Website", "Funny"), "Website")
    private val noPointValue = BoolValue("NoPoints", false)
    private val fontValue = FontValue("Font", Fonts.minecraftFont)
    private val domainMatches = LruCache<String, Boolean>(64)

    private class ScoreLine {
        var name = ""
        var color = 0
        var points = ""
        var pointsWidth = 0
    }

    private val lines = Array(15) { ScoreLine() }

    private val allowedDomains = arrayOf(".ac", ".academy", ".accountant", ".accountants", ".actor", ".adult", ".ag", ".agency", ".ai", ".airforce", ".am", ".amsterdam", ".apartments", ".app", ".archi", ".army", ".art", ".asia", ".associates", ".at", ".attorney", ".au", ".auction", ".auto", ".autos", ".baby", ".band", ".bar", ".barcelona", ".bargains", ".bayern", ".be", ".beauty", ".beer", ".berlin", ".best", ".bet", ".bid", ".bike", ".bingo", ".bio", ".biz", ".biz.pl", ".black", ".blog", ".blue", ".boats", ".boston", ".boutique", ".build", ".builders", ".business", ".buzz", ".bz", ".ca", ".cab", ".cafe", ".camera", ".camp", ".capital", ".car", ".cards", ".care", ".careers", ".cars", ".casa", ".cash", ".casino", ".catering", ".cc", ".center", ".ceo", ".ch", ".charity", ".chat", ".cheap", ".church", ".city", ".cl", ".claims", ".cleaning", ".clinic", ".clothing", ".cloud", ".club", ".cn", ".co", ".co.in", ".co.jp", ".co.kr", ".co.nz", ".co.uk", ".co.za", ".coach", ".codes", ".coffee", ".college", ".com", ".com.ag", ".com.au", ".com.br", ".com.bz", ".com.cn", ".com.co", ".com.es", ".com.mx", ".com.pe", ".com.ph", ".com.pl", ".com.ru", ".com.tw", ".community", ".company", ".computer", ".condos", ".construction", ".consulting", ".contact", ".contractors", ".cooking", ".cool", ".country", ".coupons", ".courses", ".credit", ".creditcard", ".cricket", ".cruises", ".cymru", ".cz", ".dance", ".date", ".dating", ".de", ".deals", ".degree", ".delivery", ".democrat", ".dental", ".dentist", ".design", ".dev", ".diamonds", ".digital", ".direct", ".directory", ".discount", ".dk", ".doctor", ".dog", ".domains", ".download", ".earth", ".education", ".email", ".energy", ".engineer", ".engineering", ".enterprises", ".equipment", ".es", ".estate", ".eu", ".events", ".exchange", ".expert", ".exposed", ".express", ".fail", ".faith", ".family", ".fan", ".fans", ".farm", ".fashion", ".film", ".finance", ".financial", ".firm.in", ".fish", ".fishing", ".fit", ".fitness", ".flights", ".florist", ".fm", ".football", ".forsale", ".foundation", ".fr", ".fun", ".fund", ".furniture", ".futbol", ".fyi", ".gallery", ".games", ".garden", ".gay", ".gen.in", ".gg", ".gifts", ".gives", ".glass", ".global", ".gmbh", ".gold", ".golf", ".graphics", ".gratis", ".green", ".gripe", ".group", ".gs", ".guide", ".guru", ".hair", ".haus", ".health", ".healthcare", ".hockey", ".holdings", ".holiday", ".homes", ".horse", ".hospital", ".host", ".house", ".idv.tw", ".immo", ".immobilien", ".in", ".inc", ".ind.in", ".industries", ".info", ".info.pl", ".ink", ".institute", ".insure", ".international", ".investments", ".io", ".irish", ".ist", ".istanbul", ".it", ".jetzt", ".jewelry", ".jobs", ".jp", ".kaufen", ".kim", ".kitchen", ".kiwi", ".kr", ".la", ".land", ".law", ".lawyer", ".lease", ".legal", ".lgbt", ".life", ".lighting", ".limited", ".limo", ".live", ".llc", ".loan", ".loans", ".london", ".love", ".ltd", ".ltda", ".luxury", ".maison", ".makeup", ".management", ".market", ".marketing", ".mba", ".me", ".me.uk", ".media", ".melbourne", ".memorial", ".men", ".menu", ".miami", ".mobi", ".moda", ".moe", ".money", ".monster", ".mortgage", ".motorcycles", ".movie", ".ms", ".mx", ".nagoya", ".name", ".navy", ".ne.kr", ".net", ".net.ag", ".net.au", ".net.br", ".net.bz", ".net.cn", ".net.co", ".net.in", ".net.nz", ".net.pe", ".net.ph", ".net.pl", ".net.ru", ".network", ".news", ".ninja", ".nl", ".no", ".nom.co", ".nom.es", ".nom.pe", ".nrw", ".nyc", ".okinawa", ".one", ".onl", ".online", ".org", ".org.ag", ".org.au", ".org.cn", ".org.es", ".org.in", ".org.nz", ".org.pe", ".org.ph", ".org.pl", ".org.ru", ".org.uk", ".page", ".paris", ".partners", ".parts", ".party", ".pe", ".pet", ".ph", ".photography", ".photos", ".pictures", ".pink", ".pizza", ".pl", ".place", ".plumbing", ".plus", ".poker", ".porn", ".press", ".pro", ".productions", ".promo", ".properties", ".protection", ".pub", ".pw", ".quebec", ".quest", ".racing", ".re.kr", ".realestate", ".recipes", ".red", ".rehab", ".reise", ".reisen", ".rent", ".rentals", ".repair", ".report", ".republican", ".rest", ".restaurant", ".review", ".reviews", ".rich", ".rip", ".rocks", ".rodeo", ".ru", ".run", ".ryukyu", ".sale", ".salon", ".sarl", ".school", ".schule", ".science", ".se", ".security", ".services", ".sex", ".sg", ".sh", ".shiksha", ".shoes", ".shop", ".shopping", ".show", ".singles", ".site", ".ski", ".skin", ".soccer", ".social", ".software", ".solar", ".solutions", ".space", ".storage", ".store", ".stream", ".studio", ".study", ".style", ".supplies", ".supply", ".support", ".surf", ".surgery", ".sydney", ".systems", ".tax", ".taxi", ".team", ".tech", ".technology", ".tel", ".tennis", ".theater", ".theatre", ".tienda", ".tips", ".tires", ".today", ".tokyo", ".tools", ".tours", ".town", ".toys", ".top", ".trade", ".training", ".travel", ".tube", ".tv", ".tw", ".uk", ".university", ".uno", ".us", ".vacations", ".vegas", ".ventures", ".vet", ".viajes", ".video", ".villas", ".vin", ".vip", ".vision", ".vodka", ".vote", ".voto", ".voyage", ".wales", ".watch", ".webcam", ".website", ".wedding", ".wiki", ".win", ".wine", ".work", ".works", ".world", ".ws", ".wtf", ".xxx", ".xyz", ".yachts", ".yoga", ".yokohama", ".zone")

    private fun containsDomain(line: String): Boolean =
        '.' in line && domainMatches.getOrPut(line) {
            allowedDomains.any { line.contains(it, ignoreCase = true) }
        }

    /**
     * Draw element
     */
    override fun drawElement(partialTicks: Float): Border? {
        if (!HUD.state || scale <= 0F) return null
        val fontRenderer = fontValue.get()
        val textColor = textColor().rgb
        val backColor = backgroundColor().rgb

        val rectColorMode = rectColorModeValue.get()
        val rectCustomColor = Color(rectColorRedValue.get(), rectColorGreenValue.get(), rectColorBlueValue.get(),
            rectColorBlueAlpha.get()).rgb

        val worldScoreboard: Scoreboard = mc.theWorld.scoreboard
        var currObjective: ScoreObjective? = null
        val playerTeam = worldScoreboard.getPlayersTeam(mc.thePlayer.name)

        if (playerTeam != null) {
            val colorIndex = playerTeam.chatFormat.colorIndex

            if (colorIndex >= 0) {
                currObjective = worldScoreboard.getObjectiveInDisplaySlot(3 + colorIndex)
            }
        }

        val objective = currObjective ?: worldScoreboard.getObjectiveInDisplaySlot(1) ?: return null

        val scoreboard: Scoreboard = objective.scoreboard
        val scores = scoreboard.getSortedScores(objective).filter {
            it?.playerName != null && !it.playerName.startsWith("#")
        }
        val count = minOf(scores.size, lines.size)
        if (count == 0) return Border(0F, 0F, 0F, 0F)

        val serverMode = serverValue.get()
        val serverLabel = when (serverMode) {
            "ClientName" -> LiquidBounce.COLORED_NAME
            "Website" -> LiquidBounce.CLIENT_WEBSITE
            else -> null
        }
        val showPoints = !noPointValue.get()
        var nameWidth = 0
        var pointsWidth = 0
        // Measure exactly what will be drawn, including substituted server names.
        for (index in 0 until count) {
            val score = scores[scores.size - count + index]
            val team = scoreboard.getPlayersTeam(score.playerName)
            val line = lines[index]
            line.name = ScorePlayerTeam.formatPlayerName(team, score.playerName)
            line.color = textColor
            if (serverLabel != null && containsDomain(line.name)) {
                line.name = serverLabel
                line.color = ColorUtils.rainbow().rgb
            } else if (serverMode == "Funny") {
                if (line.name.contains("BlocksMC.com", true)) line.name = "StaffMC.net"
                else if (line.name.contains("mc.hypixel.net", true)) line.name = "mc.lagpixel.net"
                line.color = ColorUtils.rainbow().rgb
            }
            nameWidth = maxOf(nameWidth, fontRenderer.getStringWidth(line.name))
            if (showPoints) {
                line.points = "${EnumChatFormatting.RED}${score.scorePoints}"
                line.pointsWidth = fontRenderer.getStringWidth(line.points)
                pointsWidth = maxOf(pointsWidth, line.pointsWidth)
            }
        }

        val title = objective.displayName
        val titleWidth = fontRenderer.getStringWidth(title)
        val rowWidth = nameWidth + if (showPoints) 6 + pointsWidth else 0
        val textWidth = maxOf(titleWidth, rowWidth)
        val lineHeight = fontRenderer.FONT_HEIGHT
        val showBar = rectValue.get()
        val barSpace = if (showBar) 4F else 0F
        val panelWidth = textWidth + barSpace + 4F
        val panelHeight = (count + 1) * lineHeight + 4F

        // The arc meets the diagonal at r * (1 - 1/sqrt(2)) from each edge.
        // Grow the panel around the content, never take space from the columns.
        val diagonal = 1F / sqrt(2F)
        val radius = if (bgRoundedValue.get()) {
            minOf(roundStrength.get(), minOf(panelWidth, panelHeight) * 0.5F)
        } else 0F
        val extra = ceil(radius * (1F - diagonal))
        val right = 5F - extra
        val left = right - panelWidth
        val bounds = Border(left - extra, -2F - extra, 5F, panelHeight - 2F + extra)
        val nameX = left + 2F
        val pointsRight = nameX + textWidth

        if (rainbowBarValue.get()) {
            Gui.drawRect(left.toInt(), -2, right.toInt(), -1, ColorUtils.rainbow().rgb)
        }
        drawBackground(bounds, radius, backColor)

        val textShadow = shadowValue.get()
        for (index in 0 until count) {
            val line = lines[index]
            val y = ((count - index) * lineHeight).toFloat()
            GlStateManager.resetColor()
            fontRenderer.drawString(line.name, nameX, y, line.color, textShadow)
            if (showPoints) {
                fontRenderer.drawString(line.points, pointsRight - line.pointsWidth, y, textColor, textShadow)
            }
            if (showBar) {
                val color = if (rectColorMode.equals("Rainbow", true)) ColorUtils.rainbow(index).rgb else rectCustomColor
                val top = if (index == count - 1) -2F else y
                val bottom = y + lineHeight
                val barLeft = bounds.x2 - 3F
                RenderUtils.drawRect(barLeft, top, bounds.x2, bottom, color)
                if (rectBlurSet.get()) RenderUtils.drawShadow(barLeft, top, 3F, bottom - top)
            }
        }
        GlStateManager.resetColor()
        fontRenderer.drawString(title, nameX + (textWidth - titleWidth) / 2F, 0F, textColor, textShadow)
        return bounds
    }

    private fun drawBackground(bounds: Border, radius: Float, backColor: Int) {
        val (left, top, right, bottom) = bounds
        val shadow = shadowShaderValue.get() && shadowStrength.get() > 0F
        val blur = blurValue2.get()
        val style = BlurUtils.BlurStyle.fromName(blurStyle2.get())
        val glassBody = blur && style == BlurUtils.BlurStyle.LIQUID_GLASS && BlurUtils.canUseGlass()

        if (shadow || blur) {
            // HUD.render scales both the translation and the local coordinates. Post effects
            // composite a screen-sized quad, so pass screen bounds and undo both transforms.
            val x1 = (renderX + left).toFloat() * scale
            val y1 = (renderY + top).toFloat() * scale
            val x2 = (renderX + right).toFloat() * scale
            val y2 = (renderY + bottom).toFloat() * scale
            val scaledRadius = radius * scale
            GL11.glPushMatrix()
            try {
                GL11.glTranslated(-renderX, -renderY, 0.0)
                GL11.glScalef(1F / scale, 1F / scale, 1F / scale)
                if (shadow) {
                    ShadowUtils.shadow(shadowStrength.get(), {
                        if (scaledRadius > 0F)
                            RenderUtils.originalRoundedRect(x1, y1, x2, y2, scaledRadius, ColorUtils.rainbow().rgb)
                        else
                            RenderUtils.newDrawRect(x1, y1, x2, y2, ColorUtils.rainbow().rgb)
                    }, {
                        GlStateManager.enableBlend()
                        GlStateManager.disableTexture2D()
                        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0)
                        if (scaledRadius > 0F)
                            RenderUtils.fastRoundedRect(x1, y1, x2, y2, scaledRadius)
                        else
                            RenderUtils.quickDrawRect(x1, y1, x2, y2)
                        GlStateManager.enableTexture2D()
                        GlStateManager.disableBlend()
                    })
                }
                if (blur) {
                    BlurUtils.blurAreaRounded(
                        x1, y1, x2, y2, scaledRadius, blurStrength.get(), style,
                        blurRefract2.get() / 100F, if (glassBody) backColor else 0
                    )
                }
            } finally {
                GL11.glPopMatrix()
            }
        }

        // LiquidGlass paints the body in its composite pass, using the same antialiased edge.
        if (glassBody) return
        if (radius > 0F) {
            GlStateManager.enableBlend()
            GlStateManager.disableTexture2D()
            GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0)
            RenderUtils.aaRoundedRect(left, top, right, bottom, radius, backColor)
            GlStateManager.enableTexture2D()
            GlStateManager.disableBlend()
        } else {
            Gui.drawRect(left.toInt(), top.toInt(), right.toInt(), bottom.toInt(), backColor)
        }
    }

    private fun backgroundColor() = Color(backgroundColorRedValue.get(), backgroundColorGreenValue.get(),
        backgroundColorBlueValue.get(), backgroundColorAlphaValue.get())

    private fun textColor() = Color(textRedValue.get(), textGreenValue.get(),
        textBlueValue.get())
}