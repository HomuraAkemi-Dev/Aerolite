package net.ccbluex.liquidbounce.features.module.modules.render

import net.ccbluex.liquidbounce.utils.render.BlurUtils
import net.ccbluex.liquidbounce.LiquidBounce
import net.ccbluex.liquidbounce.event.*
import net.ccbluex.liquidbounce.features.module.Module
import net.ccbluex.liquidbounce.features.module.Category
import net.ccbluex.liquidbounce.injection.access.StaticStorage
import net.ccbluex.liquidbounce.ui.font.AWTFontRenderer
import net.ccbluex.liquidbounce.ui.font.Fonts
import net.ccbluex.liquidbounce.utils.RenderUtil
import net.ccbluex.liquidbounce.utils.render.ColorUtils
import net.ccbluex.liquidbounce.utils.render.RenderUtils
import net.ccbluex.liquidbounce.utils.render.Translate
import kotlin.math.abs
import net.ccbluex.liquidbounce.utils.timing.MSTimer
import net.minecraft.client.gui.GuiGameOver
import net.minecraft.client.gui.ScaledResolution
import net.minecraft.client.renderer.GlStateManager
import net.minecraft.client.renderer.OpenGlHelper
import org.lwjgl.BufferUtils
import org.lwjgl.input.Keyboard
import org.lwjgl.opengl.GL11
import org.lwjgl.opengl.GL12
import java.awt.Color


object JelloTabGui : Module("JelloTabGui", Category.RENDER) {
    private const val SAMPLE_LEFT = 10
    private const val SAMPLE_RIGHT = 130
    private val gradientRow = BufferUtils.createIntBuffer(SAMPLE_RIGHT - SAMPLE_LEFT + 1)

    init { array = false }
    val notselectrect = boolean("SelectNotDrawRect", false)
    val selectgradientBackground = boolean("SelectGradientRect", false)
    val gradientBackground = boolean("GradientRect", true)
    val blur = boolean("Blur", false)

    val x = 5f
    val y = 50f
    val height = 78.5f
    var width1 = 75f

    var openModuleGui = false;
    var selectedCategory = 0
    var selecteModuleindex = 0

    var selecteModule = emptyList<Module>()
    var Modulecategory = mutableListOf<AnimaitonCategory>()

    val categoryAnimaiton = Translate(0f, 0f)
    val moduleAnimaiton = Translate(0f, 0f)
    var categoryPositonY = 0f
    var ModulePositonY = 0f

    var msTimer = MSTimer()

    init {
        state = true
        for(index in  0..Category.values().lastIndex) {
            val animationcategory = AnimaitonCategory(Category.values()[index].displayName , Translate(0f , 0f))
            Modulecategory.add(animationcategory)
        }
    }

    //��ʼ��ɫ
    var top = Color(255, 255, 255, 255)
    var bottom = Color(255, 255, 255, 255)

    //top gradient color
    var tRed = 0
    var tGreen= 0
    var tBlue = 0

    //last top gradient color
    var lasttRed = 0
    var lasttGreen = 0
    var lasttBlue= 0

    //bottom gradient color
    var bRed = 0
    var bGreen = 0
    var bBlue = 0

    //bottom top gradient color
    var lastbRed = 0
    var lastbGreen = 0
    var lastbBlue = 0

    //defaults
    var colorTop = 0
    var colorTopRight = 0
    var colorBottom = 0
    var colorBottomRight = 0

    private val needsGradient get() = gradientBackground.get() || selectgradientBackground.get()

    @EventTarget
    fun onTick(event: TickEndEvent) {
        if (!needsGradient) return

        lasttRed = tRed
        lasttGreen = tGreen
        lasttBlue = tBlue
        lastbRed = bRed
        lastbGreen = bGreen
        lastbBlue = bBlue

        val top = ColorUtils.blend(ColorUtils.colorFromInt(colorTop), ColorUtils.colorFromInt(colorTopRight))
        val bottom = ColorUtils.blend(ColorUtils.colorFromInt(colorBottom), ColorUtils.colorFromInt(colorBottomRight))

        bRed += ((bottom.red - bRed) / 5 + 0.1).toInt()
        bGreen += ((bottom.green - bGreen) / 5 + 0.1).toInt()
        bBlue += ((bottom.blue - bBlue) / 5 + 0.1).toInt()

        tRed += ((top.red - tRed) / 5 + 0.1).toInt()
        tGreen += ((top.green - tGreen) / 5 + 0.1).toInt()
        tBlue += ((top.blue - tBlue) / 5 + 0.1).toInt()

        tRed = Math.min(tRed, 255)
        tGreen = Math.min(tGreen, 255)
        tBlue = Math.min(tBlue, 255)
        tRed = Math.max(tRed, 0)
        tGreen = Math.max(tGreen, 0)
        tBlue = Math.max(tBlue, 0)

        bRed = Math.min(bRed, 255)
        bGreen = Math.min(bGreen, 255)
        bBlue = Math.min(bBlue, 255)
        bRed = Math.max(bRed, 0)
        bGreen = Math.max(bGreen, 0)
        bBlue = Math.max(bBlue, 0)
    }

    @EventTarget
    fun onUpdate(event: UpdateEvent) {
        if (!needsGradient || !msTimer.hasTimePassed(50) || mc.gameSettings.guiScale != 2 ||
            mc.currentScreen is GuiGameOver || !OpenGlHelper.isFramebufferEnabled()
        ) return

        // Keep the four sample positions from the original 180 x 280 capture.
        val sr = StaticStorage.scaledResolution ?: ScaledResolution(mc)
        val originY = 2 * sr.scaledHeight - 280
        val topY = originY + 45 * sr.scaleFactor
        val bottomY = topY + 77 * sr.scaleFactor
        if (mc.displayWidth <= SAMPLE_RIGHT || topY < 0 || bottomY >= mc.displayHeight) return

        readGradientRow(topY)
        colorTop = gradientRow[0]
        colorTopRight = gradientRow[gradientRow.capacity() - 1]
        readGradientRow(bottomY)
        colorBottom = gradientRow[0]
        colorBottomRight = gradientRow[gradientRow.capacity() - 1]
        msTimer.reset()
    }

    private fun readGradientRow(y: Int) {
        GL11.glReadPixels(SAMPLE_LEFT, y, gradientRow.capacity(), 1, GL12.GL_BGRA,
            GL12.GL_UNSIGNED_INT_8_8_8_8_REV, gradientRow)
    }

    var tR = 0
    var tG = 0
    var tB = 0

    var bR = 0
    var bG = 0
    var bB = 0

    @EventTarget
    fun onRender2D(event: Render2DEvent) {
        tR = smoothAnimation(tRed.toDouble(), lasttRed.toDouble())
        tG = smoothAnimation(tGreen.toDouble(), lasttGreen.toDouble())
        tB = smoothAnimation(tBlue.toDouble(), lasttBlue.toDouble())

        bR = smoothAnimation(bRed.toDouble(), lastbRed.toDouble())
        bG = smoothAnimation(bGreen.toDouble(), lastbGreen.toDouble())
        bB = smoothAnimation(bBlue.toDouble(), lastbBlue.toDouble())

        if(gradientBackground.get()) {
            RenderUtil.R2DUtils.drawGradientRect(5f , 50f , 80f ,  127.5f,
                Color(tR, tG, tB, 255).rgb,
                Color(bR, bG, bB, 255).rgb)
        }

        updateBackGound()
        enabler()
        enablerScissorBox()

        categoryAnimaiton.y = slide(categoryAnimaiton.y, selectedCategory * 15f)
        val categorysupery = if(categoryAnimaiton.y - 60f > 0) categoryAnimaiton.y - 60f else 0f

        if(!notselectrect.get()) {
            RenderUtils.drawRect(
                x,
                y + categoryAnimaiton.y - categorysupery,
                width1 + 5,
                y + categoryAnimaiton.y + 17f - categorysupery,
                Color(55, 55, 55, 50)
            )
        }

        if(selectgradientBackground.get()) {
            RenderUtil.R2DUtils.drawGradientRect(x, y + categoryAnimaiton.y - categorysupery, width1 + 5, y + categoryAnimaiton.y + 17f - categorysupery,  /*415277420*/
                Color(tR, tG, tB, 255).rgb,
                Color(bR, bG, bB, 255).rgb)
        }

        categoryPositonY = 0f
        Modulecategory.forEachIndexed { index, category ->

            category.animation.x = slide(category.animation.x, if (selectedCategory == index) 14f else 0f)

            drawLabel(category.displayname, x + 5f + category.animation.x, categoryPositonY - categorysupery, height)
            categoryPositonY += 15f
        }

        disablerScissorBox()
        disabler()

        moduleAnimaiton.y = slide(moduleAnimaiton.y, selecteModuleindex * 15f)

        val modulesupery = if(moduleAnimaiton.y - 150f > 0) moduleAnimaiton.y - 150f else 0f
        val positiony = minOf(selecteModule.size * 15f, 165f)

        if(openModuleGui) {
            enabler()
            val panelLeft = x + width1 + 10
            val panelRight = x + width1 + width1 + 15

            // No tint at all while the background is blurred - any fill on top of the blur reads as a
            // black mask over the module list. Only fall back to a light backdrop when blur is off,
            // otherwise the text would sit directly on the world.
            if (!blur.get()) {
                RenderUtils.drawRect(panelLeft, y, panelRight, y + positiony, Color(20, 20, 20, 90).rgb)
            }

            RenderUtils.drawShadow(x + width1 + 10, y,  width1 + 5,  positiony + 2f)

            if (blur.get()) BlurUtils.blurArea(x + width1 + 10, y, x + width1 + width1 + 15, y + positiony, 10F)

            if(!notselectrect.get()) {
                RenderUtils.drawRect(
                    x + width1 + 10,
                    y + moduleAnimaiton.y - modulesupery,
                    x + width1 + width1 + 15,
                    y + moduleAnimaiton.y - modulesupery + 17f,
                    Color(55, 55, 55, 50)
                )
            }

            if(selectgradientBackground.get()) {
                RenderUtil.R2DUtils.drawGradientRect(x + width1 + 10, y + moduleAnimaiton.y - modulesupery, x + width1 + width1 + 15, y + moduleAnimaiton.y - modulesupery + 17f,
                    Color(tR, tG, tB, 255).rgb,
                    Color(bR, bG, bB, 255).rgb)
            }

            RenderUtils.makeScissorBox(panelLeft, y, panelRight, y + positiony)
            GL11.glEnable(GL11.GL_SCISSOR_TEST)
            ModulePositonY = 0f
            selecteModule.forEachIndexed { index, module ->
                module.tab.x = slide(module.tab.x, if (selecteModuleindex == index) 14f else 0f)
                drawLabel(module.name, x + width1 + 15f + module.tab.x, ModulePositonY - modulesupery, positiony)
                ModulePositonY += 15f
            }
            GL11.glDisable(GL11.GL_SCISSOR_TEST)
            disabler()
        }
    }

    private fun drawLabel(label: String, left: Float, rowY: Float, panelHeight: Float) {
        // Keep partially visible glyphs at both edges while scrolling.
        if (rowY < -20f || rowY > panelHeight) return
        AWTFontRenderer.assumeNonVolatile {
            Fonts.fontJello.drawString(label, left, y + 5f + rowY, -1)
        }
    }

    /**
     * Sigma style easing: move [current] towards [target] by at most 14% of the remaining distance per
     * frame (scaled by [speed]). Unlike the old `Translate.translate` this never overshoots, so the
     * selected entry can not drift far away from the list.
     */
    private fun slide(current: Float, target: Float, speed: Float = 2f): Float {
        val diff = target - current

        if (abs(diff) < 0.01f) return target

        val step = minOf(abs(diff), abs(diff) * 0.14f * speed)

        return current + if (diff > 0) step else -step
    }

    private fun updateBackGound() {
        RenderUtils.drawShadow(x , y , width1 , height - 1)
        if (blur.get()) BlurUtils.blurArea(x, y, width1 + 4.9f, height + 49.5f, 10F)
    }

    private fun enablerScissorBox() {
        RenderUtils.makeScissorBox(x, y,x + width1, y + height )
        GL11.glEnable(GL11.GL_SCISSOR_TEST)
    }

    private fun disablerScissorBox() {
        GL11.glDisable(GL11.GL_SCISSOR_TEST)
    }

    private fun enabler() {
        GlStateManager.pushMatrix()
    }

    private fun disabler() {
        GlStateManager.popMatrix()
    }


    @EventTarget
    fun onKey(event : KeyEvent) {
        val key = event.key
        handleKey(key)
    }

    fun drawGradientRect(x: Float, y: Float, x1: Float, y1: Float, topColor: Int, bottomColor: Int) {
        RenderUtil.R2DUtils.enableGL2D()
        GL11.glShadeModel(7425)
        GL11.glBegin(7)
        RenderUtil.R2DUtils.glColor(topColor)
        GL11.glVertex2f(x, y1)
        GL11.glVertex2f(x1, y1)
        RenderUtil.R2DUtils.glColor(bottomColor)
        GL11.glVertex2f(x1, y)
        GL11.glVertex2f(x, y)
        GL11.glEnd()
        GL11.glShadeModel(7424)
        RenderUtil.R2DUtils.disableGL2D()
    }

    private fun handleKey(keyCode: Int) {
        when (keyCode) {
            Keyboard.KEY_UP  -> { parseAction(Action.UP) }
            Keyboard.KEY_DOWN -> { parseAction(Action.DOWN) }
            Keyboard.KEY_LEFT -> { parseAction(Action.LEFT) }
            Keyboard.KEY_RIGHT -> { parseAction(Action.RIGHT) }
            Keyboard.KEY_RETURN-> { parseAction(Action.TOGGLE) }
        }
    }

    fun smoothAnimation(current: Double, last: Double): Int {
        return (current * mc.timer.renderPartialTicks + last * (1.0f - mc.timer.renderPartialTicks)).toInt()
    }

    private fun parseAction(action: Action) {
        when (action) {
            Action.UP -> {
                if (selectedCategory > 0 && !openModuleGui) selectedCategory--
                if (selecteModuleindex > 0) selecteModuleindex--
            }
            Action.DOWN -> {
                if (selectedCategory < Modulecategory.lastIndex && !openModuleGui) selectedCategory++
                if (selecteModuleindex < selecteModule.lastIndex) selecteModuleindex++
            }
            Action.LEFT -> {
                if(openModuleGui) {
                    openModuleGui = false
                    selecteModuleindex = 0
                    selecteModule = listOf()
                }
            }
            Action.RIGHT -> {
                if(!openModuleGui) {
                    openModuleGui = true
                    selecteModule = LiquidBounce.moduleManager.filter { it.category == Category.values()[selectedCategory]}.sortedBy { 0 }
                }
            }
            Action.TOGGLE -> {
                if(openModuleGui) {
                    val selecetd = selecteModule[selecteModuleindex]
                    selecetd.toggle()
                }
            }
        }
    }

    /**
     * TabGUI Action
     */
    enum class Action { UP, DOWN, LEFT, RIGHT, TOGGLE }

    class AnimaitonCategory(var displayname : String , var animation : Translate) {}
}
