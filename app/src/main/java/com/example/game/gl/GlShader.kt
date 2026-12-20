package com.example.game.gl

import android.content.Context
import android.graphics.BitmapFactory
import android.opengl.GLES20
import android.opengl.GLUtils

class GlShader {
    val programId: Int
    val aPosition: Int
    val aNormal: Int
    val aTexCoord: Int
    val uMvp: Int
    val uModel: Int
    val uColor: Int
    val uLightDir: Int
    val uFogColor: Int
    val uCamPos: Int
    val uEmissive: Int
    val uFlash: Int
    val uUseTex: Int
    val uTexScale: Int
    val uTexture: Int

    init {
        val vs = compile(GLES20.GL_VERTEX_SHADER, VERTEX_SHADER)
        val fs = compile(GLES20.GL_FRAGMENT_SHADER, FRAGMENT_SHADER)
        programId = GLES20.glCreateProgram()
        GLES20.glAttachShader(programId, vs)
        GLES20.glAttachShader(programId, fs)
        GLES20.glLinkProgram(programId)
        GLES20.glDeleteShader(vs)
        GLES20.glDeleteShader(fs)

        aPosition = GLES20.glGetAttribLocation(programId, "aPosition")
        aNormal = GLES20.glGetAttribLocation(programId, "aNormal")
        aTexCoord = GLES20.glGetAttribLocation(programId, "aTexCoord")
        uMvp = GLES20.glGetUniformLocation(programId, "uMvp")
        uModel = GLES20.glGetUniformLocation(programId, "uModel")
        uColor = GLES20.glGetUniformLocation(programId, "uColor")
        uLightDir = GLES20.glGetUniformLocation(programId, "uLightDir")
        uFogColor = GLES20.glGetUniformLocation(programId, "uFogColor")
        uCamPos = GLES20.glGetUniformLocation(programId, "uCamPos")
        uEmissive = GLES20.glGetUniformLocation(programId, "uEmissive")
        uFlash = GLES20.glGetUniformLocation(programId, "uFlash")
        uUseTex = GLES20.glGetUniformLocation(programId, "uUseTex")
        uTexScale = GLES20.glGetUniformLocation(programId, "uTexScale")
        uTexture = GLES20.glGetUniformLocation(programId, "uTexture")
    }

    fun use() {
        GLES20.glUseProgram(programId)
    }

    private fun compile(type: Int, source: String): Int {
        val shader = GLES20.glCreateShader(type)
        GLES20.glShaderSource(shader, source)
        GLES20.glCompileShader(shader)
        return shader
    }

    companion object {
        fun loadTexture(context: Context, resId: Int): Int {
            val texIds = IntArray(1)
            GLES20.glGenTextures(1, texIds, 0)
            val id = texIds[0]
            if (id == 0) return 0

            val opts = BitmapFactory.Options().apply { inScaled = false }
            val bitmap = BitmapFactory.decodeResource(context.resources, resId, opts) ?: return 0

            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, id)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR_MIPMAP_LINEAR)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_REPEAT)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_REPEAT)
            GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bitmap, 0)
            GLES20.glGenerateMipmap(GLES20.GL_TEXTURE_2D)
            bitmap.recycle()
            return id
        }

        private const val VERTEX_SHADER = """
            uniform mat4 uMvp;
            uniform mat4 uModel;
            uniform vec2 uTexScale;
            attribute vec3 aPosition;
            attribute vec3 aNormal;
            attribute vec2 aTexCoord;
            varying vec3 vNormal;
            varying vec3 vWorldPos;
            varying vec2 vTexCoord;
            void main() {
                vec4 worldPos = uModel * vec4(aPosition, 1.0);
                vWorldPos = worldPos.xyz;
                vNormal = mat3(uModel[0].xyz, uModel[1].xyz, uModel[2].xyz) * aNormal;
                vTexCoord = aTexCoord * uTexScale;
                gl_Position = uMvp * vec4(aPosition, 1.0);
            }
        """

        private const val FRAGMENT_SHADER = """
            precision mediump float;
            uniform vec4 uColor;
            uniform vec3 uLightDir;
            uniform vec3 uFogColor;
            uniform vec3 uCamPos;
            uniform float uEmissive;
            uniform float uFlash;
            uniform float uUseTex;
            uniform sampler2D uTexture;
            varying vec3 vNormal;
            varying vec3 vWorldPos;
            varying vec2 vTexCoord;
            void main() {
                vec3 texSample = texture2D(uTexture, vTexCoord).rgb;
                // Soft blend preserving painted highlights and shading even under tinting
                vec3 baseRgb = mix(uColor.rgb, uColor.rgb * (texSample * 1.42 + 0.16), uUseTex);
                vec3 n = normalize(vNormal);
                float diff = max(dot(n, normalize(uLightDir)), 0.0);
                float hemi = n.y * 0.25 + 0.56;
                float rim = pow(1.0 - max(dot(n, normalize(uCamPos - vWorldPos)), 0.0), 2.4);
                vec3 lit = baseRgb * (hemi * 0.72 + diff * 0.68) + vec3(0.32, 0.42, 0.68) * rim * 0.26;
                // Warm Order golden bounce vs Cool Dark emerald bounce
                float warmBias = clamp((-vWorldPos.x - vWorldPos.z + 24.0) / 86.0, 0.0, 1.0);
                lit += vec3(0.085, 0.048, 0.012) * warmBias * (1.0 - uEmissive);
                lit += vec3(0.012, 0.068, 0.045) * (1.0 - warmBias) * (1.0 - uEmissive);
                vec3 col = mix(lit, baseRgb * 1.28, uEmissive);
                col = mix(col, vec3(1.0, 0.96, 0.90), uFlash);
                float dist = length(uCamPos - vWorldPos);
                float fog = clamp((dist - 36.0) / 68.0, 0.0, 0.64);
                col = mix(col, uFogColor, fog * (1.0 - uEmissive * 0.75));
                gl_FragColor = vec4(col, uColor.a);
            }
        """
    }
}
