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
    val uSpecStrength: Int
    val uSpecPower: Int
    val uHdMode: Int
    val uTime: Int
    val uIsWater: Int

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
        uSpecStrength = GLES20.glGetUniformLocation(programId, "uSpecStrength")
        uSpecPower = GLES20.glGetUniformLocation(programId, "uSpecPower")
        uHdMode = GLES20.glGetUniformLocation(programId, "uHdMode")
        uTime = GLES20.glGetUniformLocation(programId, "uTime")
        uIsWater = GLES20.glGetUniformLocation(programId, "uIsWater")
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
        private const val GL_TEXTURE_MAX_ANISOTROPY_EXT = 0x84FE
        private const val GL_MAX_TEXTURE_MAX_ANISOTROPY_EXT = 0x84FF

        fun loadTexture(context: Context, resId: Int): Int {
            val texIds = IntArray(1)
            GLES20.glGenTextures(1, texIds, 0)
            val id = texIds[0]
            if (id == 0) return 0

            val opts = BitmapFactory.Options().apply {
                inScaled = false
                inPreferredConfig = android.graphics.Bitmap.Config.ARGB_8888
            }
            val bitmap = BitmapFactory.decodeResource(context.resources, resId, opts) ?: return 0

            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, id)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR_MIPMAP_LINEAR)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_REPEAT)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_REPEAT)
            // Enable anisotropic filtering for crisp HD textures at oblique MOBA camera angles
            runCatching {
                val exts = GLES20.glGetString(GLES20.GL_EXTENSIONS) ?: ""
                if (exts.contains("GL_EXT_texture_filter_anisotropic")) {
                    val maxArr = FloatArray(1)
                    GLES20.glGetFloatv(GL_MAX_TEXTURE_MAX_ANISOTROPY_EXT, maxArr, 0)
                    val aniso = maxArr[0].coerceIn(1f, 8f)
                    GLES20.glTexParameterf(GLES20.GL_TEXTURE_2D, GL_TEXTURE_MAX_ANISOTROPY_EXT, aniso)
                }
            }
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
            #ifdef GL_FRAGMENT_PRECISION_HIGH
            precision highp float;
            #else
            precision mediump float;
            #endif
            uniform vec4 uColor;
            uniform vec3 uLightDir;
            uniform vec3 uFogColor;
            uniform vec3 uCamPos;
            uniform float uEmissive;
            uniform float uFlash;
            uniform float uUseTex;
            uniform sampler2D uTexture;
            uniform float uSpecStrength;
            uniform float uSpecPower;
            uniform float uHdMode;
            uniform float uTime;
            uniform float uIsWater;
            varying vec3 vNormal;
            varying vec3 vWorldPos;
            varying vec2 vTexCoord;
            void main() {
                vec3 texSample = texture2D(uTexture, vTexCoord).rgb;
                // Enhanced HD painted texture contrast keeping rich stone/moss/fabric depth
                vec3 crispTex = clamp((texSample - 0.5) * (1.0 + 0.24 * uHdMode) + 0.5, 0.0, 1.0);
                vec3 baseRgb = mix(uColor.rgb, uColor.rgb * (crispTex * 1.48 + 0.14), uUseTex);

                vec3 n = normalize(vNormal);
                // Procedural animated water wave micro-normals for HD enchanted river shimmer
                if (uIsWater > 0.5 && uHdMode > 0.5) {
                    float w1 = sin(vWorldPos.x * 0.65 - vWorldPos.z * 0.65 + uTime * 2.4);
                    float w2 = cos(vWorldPos.x * 1.1 + vWorldPos.z * 0.45 - uTime * 1.8);
                    float w3 = sin((vWorldPos.x + vWorldPos.z) * 1.8 + uTime * 3.1);
                    n = normalize(vec3((w1 + w3 * 0.5) * 0.18, 1.0, (w2 - w3 * 0.5) * 0.18));
                    float caustic = pow(max(0.0, sin(vWorldPos.x * 0.55 + uTime * 1.3) * cos(vWorldPos.z * 0.55 - uTime * 1.1)), 3.0);
                    baseRgb += vec3(0.24, 0.56, 0.78) * caustic * 0.38;
                }

                vec3 lightDir = normalize(uLightDir);
                vec3 viewDir = normalize(uCamPos - vWorldPos);
                vec3 halfVec = normalize(lightDir + viewDir);

                float diff = max(dot(n, lightDir), 0.0);
                // Soft sky-to-ground hemisphere lighting
                float hemi = n.y * 0.28 + 0.56;
                // Crisp Fresnel rim highlight
                float ndotv = max(dot(n, viewDir), 0.0);
                float rim = pow(1.0 - ndotv, 2.3);
                // Blinn-Phong HD specular glint (stronger on armor, gold, river, and crystal)
                float spec = pow(max(dot(n, halfVec), 0.0), max(uSpecPower, 4.0)) * uSpecStrength * uHdMode;

                vec3 lit = baseRgb * (hemi * 0.70 + diff * 0.76)
                    + vec3(0.95, 0.90, 0.78) * spec
                    + vec3(0.36, 0.52, 0.85) * rim * (0.24 + 0.14 * uHdMode);

                // Atmospheric dual-base bounce lights (Warm Order golden glow vs Cool Dark emerald glow)
                float orderDist = length(vWorldPos.xz - vec2(-32.0, -32.0));
                float darkDist = length(vWorldPos.xz - vec2(32.0, 32.0));
                float orderGlow = clamp(1.0 - orderDist / 52.0, 0.0, 1.0);
                float darkGlow = clamp(1.0 - darkDist / 52.0, 0.0, 1.0);
                lit += vec3(0.14, 0.082, 0.024) * orderGlow * (1.0 - uEmissive) * (0.7 + 0.5 * uHdMode);
                lit += vec3(0.020, 0.115, 0.072) * darkGlow * (1.0 - uEmissive) * (0.7 + 0.5 * uHdMode);

                // Warm arcane central bridge glow
                if (uHdMode > 0.5) {
                    float midDist = length(vWorldPos.xz);
                    float midGlow = clamp(1.0 - midDist / 16.0, 0.0, 1.0);
                    lit += vec3(0.055, 0.075, 0.14) * midGlow * (1.0 - uEmissive);
                }

                vec3 col = mix(lit, baseRgb * 1.32, uEmissive);
                col = mix(col, vec3(1.0, 0.97, 0.92), uFlash);

                // Soft atmospheric twilight distance fog
                float dist = length(uCamPos - vWorldPos);
                float fog = clamp((dist - 40.0) / 76.0, 0.0, 0.56);
                col = mix(col, uFogColor, fog * (1.0 - uEmissive * 0.78));

                // Subtle filmic tone curve for crisp HD contrast without clipping highlights
                if (uHdMode > 0.5) {
                    col = col / (col + vec3(0.78)) * 1.62;
                    col = pow(clamp(col, 0.0, 1.0), vec3(0.94));
                }

                gl_FragColor = vec4(clamp(col, 0.0, 1.0), uColor.a);
            }
        """
    }
}
