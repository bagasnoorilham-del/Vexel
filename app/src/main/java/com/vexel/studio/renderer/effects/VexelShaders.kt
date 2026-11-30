package com.vexel.studio.renderer.effects

object VexelShaders {

    const val VERTEX_SHADER = """
        attribute vec4 aPosition;
        attribute vec4 aTexCoord;
        uniform mat4 uMvpMatrix;
        uniform mat4 uTexMatrix;
        varying vec2 vTexCoord;

        void main() {
            gl_Position = uMvpMatrix * aPosition;
            vTexCoord = (uTexMatrix * aTexCoord).xy;
        }
    """

    private const val FRAGMENT_BODY = """
        precision mediump float;
        varying vec2 vTexCoord;

        uniform vec2 uWaveAmp;
        uniform float uWaveFreq;
        uniform float uWavePhase;
        uniform vec2 uShakeOffset;
        uniform float uZoomScale;
        uniform vec2 uZoomCenter;
        uniform float uBlurAmount;
        uniform vec2 uBlurDir;
        uniform float uRgbSplitOffsetX;
        uniform float uRgbSplitOffsetY;
        uniform float uExposureBoost;
        uniform int uEdgeWrapMode;
        uniform float uTileScale;
        uniform vec2 uTileOffset;

        vec2 wrapCoord(vec2 uv) {
            if (uEdgeWrapMode == 0) {
                // Mirror Edge
                return vec2(
                    1.0 - abs(mod(uv.x, 2.0) - 1.0),
                    1.0 - abs(mod(uv.y, 2.0) - 1.0)
                );
            } else if (uEdgeWrapMode == 1) {
                // Repeat Motion Tile
                return fract(uv);
            } else {
                // Clamp
                return clamp(uv, 0.001, 0.999);
            }
        }

        vec4 sampleEffectColor(vec2 baseUv) {
            vec2 rgbOffset = vec2(uRgbSplitOffsetX, uRgbSplitOffsetY);
            if (abs(rgbOffset.x) > 0.0001 || abs(rgbOffset.y) > 0.0001) {
                float r = texture2D(uTexture, wrapCoord(baseUv + rgbOffset)).r;
                vec4 center = texture2D(uTexture, wrapCoord(baseUv));
                float b = texture2D(uTexture, wrapCoord(baseUv - rgbOffset)).b;
                return vec4(r, center.g, b, center.a);
            }
            return texture2D(uTexture, wrapCoord(baseUv));
        }

        void main() {
            vec2 uv = vTexCoord;

            // Motion Tile Scale & Offset
            uv = (uv - 0.5) / max(uTileScale, 0.1) + 0.5 + uTileOffset;

            // Impact Zoom
            uv = (uv - uZoomCenter) / max(uZoomScale, 0.1) + uZoomCenter;

            // Velocity Shake
            uv += uShakeOffset;

            // Wave Warp Pro
            if (abs(uWaveAmp.x) > 0.00001 || abs(uWaveAmp.y) > 0.00001) {
                float wx = sin(uv.y * uWaveFreq + uWavePhase) * uWaveAmp.x;
                float wy = cos(uv.x * uWaveFreq + uWavePhase) * uWaveAmp.y;
                uv += vec2(wx, wy);
            }

            vec4 finalColor;
            if (uBlurAmount > 0.005) {
                vec2 stepUv = uBlurDir * (uBlurAmount * 0.012);
                vec4 accum = vec4(0.0);
                // 7-tap directional motion blur optimized for mid-range mobile GPUs
                for (int i = -3; i <= 3; i++) {
                    accum += sampleEffectColor(uv + stepUv * float(i));
                }
                finalColor = accum / 7.0;
            } else {
                finalColor = sampleEffectColor(uv);
            }

            // Exposure Flash
            if (uExposureBoost > 0.001) {
                finalColor.rgb = clamp(
                    finalColor.rgb * (1.0 + uExposureBoost * 1.4) + vec3(uExposureBoost * 0.25),
                    0.0,
                    1.0
                );
            }

            gl_FragColor = finalColor;
        }
    """

    const val FRAGMENT_SHADER_OES = """
        #extension GL_OES_EGL_image_external : require
        uniform samplerExternalOES uTexture;
    """ + FRAGMENT_BODY

    const val FRAGMENT_SHADER_2D = """
        uniform sampler2D uTexture;
    """ + FRAGMENT_BODY
}
