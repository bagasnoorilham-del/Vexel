package com.vexel.studio.renderer

import android.graphics.Bitmap
import android.opengl.GLES11Ext
import android.opengl.GLES20
import android.opengl.GLUtils
import android.opengl.Matrix
import com.vexel.studio.domain.effects.EvaluatedEffectState
import com.vexel.studio.renderer.effects.VexelShaders
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer

class VexelEffectRenderer {

    private var oesProgram: ShaderProgram? = null
    private var tex2dProgram: ShaderProgram? = null

    private var oesTextureId: Int = 0
    private var imageTextureId: Int = 0

    private val mvpMatrix = FloatArray(16)
    private val identityMatrix = FloatArray(16).apply { Matrix.setIdentityM(this, 0) }

    private val vertexCoords = floatArrayOf(
        -1f, -1f, 0f,
        1f, -1f, 0f,
        -1f, 1f, 0f,
        1f, 1f, 0f
    )

    private val texCoords = floatArrayOf(
        0f, 0f,
        1f, 0f,
        0f, 1f,
        1f, 1f
    )

    private val vertexBuffer: FloatBuffer = ByteBuffer
        .allocateDirect(vertexCoords.size * 4)
        .order(ByteOrder.nativeOrder())
        .asFloatBuffer()
        .put(vertexCoords)
        .apply { position(0) }

    private val texBuffer: FloatBuffer = ByteBuffer
        .allocateDirect(texCoords.size * 4)
        .order(ByteOrder.nativeOrder())
        .asFloatBuffer()
        .put(texCoords)
        .apply { position(0) }

    fun init(): Int {
        release()
        oesProgram = ShaderProgram(VexelShaders.VERTEX_SHADER, VexelShaders.FRAGMENT_SHADER_OES)
        tex2dProgram = ShaderProgram(VexelShaders.VERTEX_SHADER, VexelShaders.FRAGMENT_SHADER_2D)

        val textures = IntArray(2)
        GLES20.glGenTextures(2, textures, 0)

        oesTextureId = textures[0]
        GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, oesTextureId)
        GLES20.glTexParameteri(
            GLES11Ext.GL_TEXTURE_EXTERNAL_OES,
            GLES20.GL_TEXTURE_MIN_FILTER,
            GLES20.GL_LINEAR
        )
        GLES20.glTexParameteri(
            GLES11Ext.GL_TEXTURE_EXTERNAL_OES,
            GLES20.GL_TEXTURE_MAG_FILTER,
            GLES20.GL_LINEAR
        )
        GLES20.glTexParameteri(
            GLES11Ext.GL_TEXTURE_EXTERNAL_OES,
            GLES20.GL_TEXTURE_WRAP_S,
            GLES20.GL_CLAMP_TO_EDGE
        )
        GLES20.glTexParameteri(
            GLES11Ext.GL_TEXTURE_EXTERNAL_OES,
            GLES20.GL_TEXTURE_WRAP_T,
            GLES20.GL_CLAMP_TO_EDGE
        )

        imageTextureId = textures[1]
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, imageTextureId)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(
            GLES20.GL_TEXTURE_2D,
            GLES20.GL_TEXTURE_WRAP_S,
            GLES20.GL_CLAMP_TO_EDGE
        )
        GLES20.glTexParameteri(
            GLES20.GL_TEXTURE_2D,
            GLES20.GL_TEXTURE_WRAP_T,
            GLES20.GL_CLAMP_TO_EDGE
        )

        return oesTextureId
    }

    fun uploadImageBitmap(bitmap: Bitmap) {
        if (imageTextureId == 0) return
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, imageTextureId)
        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bitmap, 0)
    }

    fun drawOesFrame(
        texMatrix: FloatArray,
        state: EvaluatedEffectState,
        srcWidth: Int,
        srcHeight: Int,
        dstWidth: Int,
        dstHeight: Int,
        rotationDegrees: Int = 0
    ) {
        val program = oesProgram ?: return
        drawInternal(
            program = program,
            textureTarget = GLES11Ext.GL_TEXTURE_EXTERNAL_OES,
            textureId = oesTextureId,
            texMatrix = texMatrix,
            state = state,
            srcWidth = srcWidth,
            srcHeight = srcHeight,
            dstWidth = dstWidth,
            dstHeight = dstHeight,
            rotationDegrees = rotationDegrees,
            flipVertical = false
        )
    }

    fun drawImageFrame(
        state: EvaluatedEffectState,
        srcWidth: Int,
        srcHeight: Int,
        dstWidth: Int,
        dstHeight: Int
    ) {
        val program = tex2dProgram ?: return
        drawInternal(
            program = program,
            textureTarget = GLES20.GL_TEXTURE_2D,
            textureId = imageTextureId,
            texMatrix = identityMatrix,
            state = state,
            srcWidth = srcWidth,
            srcHeight = srcHeight,
            dstWidth = dstWidth,
            dstHeight = dstHeight,
            rotationDegrees = 0,
            flipVertical = true
        )
    }

    private fun drawInternal(
        program: ShaderProgram,
        textureTarget: Int,
        textureId: Int,
        texMatrix: FloatArray,
        state: EvaluatedEffectState,
        srcWidth: Int,
        srcHeight: Int,
        dstWidth: Int,
        dstHeight: Int,
        rotationDegrees: Int,
        flipVertical: Boolean
    ) {
        GLES20.glViewport(0, 0, dstWidth.coerceAtLeast(1), dstHeight.coerceAtLeast(1))
        GLES20.glClearColor(0.051f, 0.051f, 0.059f, 1.0f) // #0D0D0F
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)

        computeFitMvpMatrix(srcWidth, srcHeight, dstWidth, dstHeight, rotationDegrees, flipVertical)

        program.use()

        val posHandle = program.getAttribLocation("aPosition")
        val texHandle = program.getAttribLocation("aTexCoord")
        GLES20.glEnableVertexAttribArray(posHandle)
        GLES20.glVertexAttribPointer(posHandle, 3, GLES20.GL_FLOAT, false, 0, vertexBuffer)

        GLES20.glEnableVertexAttribArray(texHandle)
        GLES20.glVertexAttribPointer(texHandle, 2, GLES20.GL_FLOAT, false, 0, texBuffer)

        GLES20.glUniformMatrix4fv(program.getUniformLocation("uMvpMatrix"), 1, false, mvpMatrix, 0)
        GLES20.glUniformMatrix4fv(program.getUniformLocation("uTexMatrix"), 1, false, texMatrix, 0)

        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(textureTarget, textureId)
        GLES20.glUniform1i(program.getUniformLocation("uTexture"), 0)

        GLES20.glUniform2f(program.getUniformLocation("uWaveAmp"), state.waveAmpX, state.waveAmpY)
        GLES20.glUniform1f(program.getUniformLocation("uWaveFreq"), state.waveFrequency)
        GLES20.glUniform1f(program.getUniformLocation("uWavePhase"), state.wavePhase)
        GLES20.glUniform2f(
            program.getUniformLocation("uShakeOffset"),
            state.shakeOffsetX,
            state.shakeOffsetY
        )
        GLES20.glUniform1f(program.getUniformLocation("uZoomScale"), state.zoomScale)
        GLES20.glUniform2f(
            program.getUniformLocation("uZoomCenter"),
            state.zoomCenterX,
            state.zoomCenterY
        )
        GLES20.glUniform1f(program.getUniformLocation("uBlurAmount"), state.blurAmount)
        GLES20.glUniform2f(program.getUniformLocation("uBlurDir"), state.blurDirX, state.blurDirY)
        GLES20.glUniform1f(program.getUniformLocation("uRgbSplitOffsetX"), state.rgbSplitOffsetX)
        GLES20.glUniform1f(program.getUniformLocation("uRgbSplitOffsetY"), state.rgbSplitOffsetY)
        GLES20.glUniform1f(program.getUniformLocation("uExposureBoost"), state.exposureBoost)
        GLES20.glUniform1i(program.getUniformLocation("uEdgeWrapMode"), state.edgeWrapMode)
        GLES20.glUniform1f(program.getUniformLocation("uTileScale"), state.tileScale)
        GLES20.glUniform2f(
            program.getUniformLocation("uTileOffset"),
            state.tileOffsetX,
            state.tileOffsetY
        )

        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)

        GLES20.glDisableVertexAttribArray(posHandle)
        GLES20.glDisableVertexAttribArray(texHandle)
    }

    private fun computeFitMvpMatrix(
        srcWidth: Int,
        srcHeight: Int,
        dstWidth: Int,
        dstHeight: Int,
        rotationDegrees: Int,
        flipVertical: Boolean
    ) {
        Matrix.setIdentityM(mvpMatrix, 0)
        val effectiveSrcW = if (rotationDegrees == 90 || rotationDegrees == 270) srcHeight else srcWidth
        val effectiveSrcH = if (rotationDegrees == 90 || rotationDegrees == 270) srcWidth else srcHeight

        if (effectiveSrcW <= 0 || effectiveSrcH <= 0 || dstWidth <= 0 || dstHeight <= 0) return

        val srcAspect = effectiveSrcW.toFloat() / effectiveSrcH.toFloat()
        val dstAspect = dstWidth.toFloat() / dstHeight.toFloat()

        var scaleX = 1f
        var scaleY = 1f
        if (srcAspect > dstAspect) {
            scaleY = dstAspect / srcAspect
        } else {
            scaleX = srcAspect / dstAspect
        }
        if (flipVertical) {
            scaleY = -scaleY
        }
        Matrix.scaleM(mvpMatrix, 0, scaleX, scaleY, 1f)
    }

    fun release() {
        oesProgram?.release()
        oesProgram = null
        tex2dProgram?.release()
        tex2dProgram = null

        val textures = intArrayOf(oesTextureId, imageTextureId).filter { it != 0 }.toIntArray()
        if (textures.isNotEmpty()) {
            GLES20.glDeleteTextures(textures.size, textures, 0)
        }
        oesTextureId = 0
        imageTextureId = 0
    }
}
