package net.ccbluex.liquidbounce.utils.render

import net.ccbluex.liquidbounce.injection.access.StaticStorage
import net.ccbluex.liquidbounce.utils.MinecraftInstance
import net.minecraft.client.gui.ScaledResolution
import net.minecraft.client.renderer.GlStateManager
import net.minecraft.client.renderer.OpenGlHelper
import net.minecraft.client.renderer.Tessellator
import net.minecraft.client.renderer.vertex.DefaultVertexFormats
import net.minecraft.client.shader.Framebuffer
import net.minecraft.client.shader.ShaderGroup
import net.minecraft.util.ResourceLocation
import org.lwjgl.opengl.GL11.*
import org.lwjgl.opengl.GL12.GL_CLAMP_TO_EDGE

import java.io.IOException

object ShadowUtils : MinecraftInstance() {

    private var initFramebuffer: Framebuffer? = null
    var resultBuffer: Framebuffer? = null

    private var shaderGroup: ShaderGroup? = null
    private var lastStrength = Float.NaN

    private val blurDirectory = ResourceLocation("aerolite/shadow.json")

    @Throws(IOException::class)
    fun initShaderIfRequired(sc: ScaledResolution, strength: Float) {
        val width = sc.scaledWidth * sc.scaleFactor
        val height = sc.scaledHeight * sc.scaleFactor
        val input = initFramebuffer ?: Framebuffer(width, height, true).also {
            it.setFramebufferColor(0F, 0F, 0F, 0F)
            initFramebuffer = it
        }
        // The group retains its input and resizes only its own intermediate targets.
        if (input.framebufferWidth != width || input.framebufferHeight != height) {
            resultBuffer = null
            input.createBindFramebuffer(width, height)
        }
        val group = shaderGroup ?: ShaderGroup(mc.textureManager, mc.resourceManager, input, blurDirectory).also {
            shaderGroup = it
        }
        if (resultBuffer == null) {
            input.setFramebufferFilter(GL_LINEAR)
            group.createBindFramebuffers(width, height)
            val output = checkNotNull(group.getFramebufferRaw("braindead")) { "Missing shadow output target" }
            output.bindFramebufferTexture()
            glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE)
            glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE)
            output.unbindFramebufferTexture()
            resultBuffer = output
        }
        if (lastStrength != strength) {
            for (shader in group.listShaders)
                shader.shaderManager.getShaderUniform("Radius").set(strength)
            lastStrength = strength
        }
    }

    fun shadow(strength: Float, drawMethod: (() -> Unit), cutMethod: (() -> Unit)) {
        if (strength <= 0F || !OpenGlHelper.isFramebufferEnabled()) return

        val sc = StaticStorage.scaledResolution ?: ScaledResolution(mc)
        val width = sc.scaledWidth
        val height = sc.scaledHeight
        initShaderIfRequired(sc, strength)

        val group = checkNotNull(shaderGroup)
        val output = checkNotNull(resultBuffer)
        val input = group.mainFramebuffer
        // Shader.loadShader clears each pass's output before drawing it.
        input.framebufferClear()
        input.bindFramebuffer(true)
        try {
            drawMethod()
            group.loadShaderGroup(mc.timer.renderPartialTicks)
        } finally {
            mc.framebuffer.bindFramebuffer(true)
        }

        val fr_width = output.framebufferWidth.toDouble() / output.framebufferTextureWidth.toDouble()
        val fr_height = output.framebufferHeight.toDouble() / output.framebufferTextureHeight.toDouble()

        val tessellator = Tessellator.getInstance()
        val worldrenderer = tessellator.getWorldRenderer()

        glPushMatrix()
        GlStateManager.disableLighting()
        GlStateManager.disableAlpha()
        GlStateManager.enableTexture2D()
        GlStateManager.disableDepth()
        GlStateManager.depthMask(false)
        GlStateManager.colorMask(true, true, true, true)

        Stencil.write(false)
        cutMethod()
        Stencil.erase(false)

        GlStateManager.enableBlend()
        GlStateManager.blendFunc(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA)
        GlStateManager.color(1F, 1F, 1F, 1F)

        output.bindFramebufferTexture()

        worldrenderer.begin(7, DefaultVertexFormats.POSITION_TEX_COLOR)
        worldrenderer.pos(0.0, height.toDouble(), 0.0).tex(0.0, 0.0).color(255, 255, 255, 255).endVertex()
        worldrenderer.pos(width.toDouble(), height.toDouble(), 0.0).tex(fr_width, 0.0).color(255, 255, 255, 255).endVertex()
        worldrenderer.pos(width.toDouble(), 0.0, 0.0).tex(fr_width, fr_height).color(255, 255, 255, 255).endVertex()
        worldrenderer.pos(0.0, 0.0, 0.0).tex(0.0, fr_height).color(255, 255, 255, 255).endVertex()

        tessellator.draw()
        output.unbindFramebufferTexture()

        GlStateManager.disableBlend()
        GlStateManager.enableAlpha()
        GlStateManager.enableDepth()
        GlStateManager.depthMask(true)

        Stencil.dispose()
        glPopMatrix()

        GlStateManager.resetColor()
        GlStateManager.color(1F, 1F, 1F, 1F)
        GlStateManager.enableBlend()
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0)
    }

}