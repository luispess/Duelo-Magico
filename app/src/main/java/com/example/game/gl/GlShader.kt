package com.example.game.gl

import android.opengl.GLES20

class GlShader {
    val programId: Int
    val aPosition: Int
    val aNormal: Int
    val uMvp: Int
    val uModel: Int
    val uColor: Int
    val uLightDir: Int
    val uFogColor: Int
    val uCamPos: Int
    val uEmissive: Int
    val uFlash: Int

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
        uMvp = GLES20.glGetUniformLocation(programId, "uMvp")
        uModel = GLES20.glGetUniformLocation(programId, "uModel")
        uColor = GLES20.glGetUniformLocation(programId, "uColor")
        uLightDir = GLES20.glGetUniformLocation(programId, "uLightDir")
        uFogColor = GLES20.glGetUniformLocation(programId, "uFogColor")
        uCamPos = GLES20.glGetUniformLocation(programId, "uCamPos")
        uEmissive = GLES20.glGetUniformLocation(programId, "uEmissive")
        uFlash = GLES20.glGetUniformLocation(programId, "uFlash")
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
        private const val VERTEX_SHADER = """
            uniform mat4 uMvp;
            uniform mat4 uModel;
            attribute vec3 aPosition;
            attribute vec3 aNormal;
            varying vec3 vNormal;
            varying vec3 vWorldPos;
            void main() {
                vec4 worldPos = uModel * vec4(aPosition, 1.0);
                vWorldPos = worldPos.xyz;
                vNormal = mat3(uModel[0].xyz, uModel[1].xyz, uModel[2].xyz) * aNormal;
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
            varying vec3 vNormal;
            varying vec3 vWorldPos;
            void main() {
                vec3 n = normalize(vNormal);
                float diff = max(dot(n, normalize(uLightDir)), 0.0);
                float hemi = n.y * 0.25 + 0.52;
                float rim = pow(1.0 - max(dot(n, normalize(uCamPos - vWorldPos)), 0.0), 2.5);
                vec3 lit = uColor.rgb * (hemi * 0.68 + diff * 0.65) + vec3(0.28, 0.36, 0.58) * rim * 0.24;
                // Warm golden fill tint from the Order side & emerald tint from Dark side
                float warmBias = clamp((-vWorldPos.x - vWorldPos.z + 18.0) / 52.0, 0.0, 1.0);
                lit += vec3(0.08, 0.045, 0.01) * warmBias * (1.0 - uEmissive);
                lit += vec3(0.01, 0.06, 0.04) * (1.0 - warmBias) * (1.0 - uEmissive);
                vec3 col = mix(lit, uColor.rgb * 1.25, uEmissive);
                col = mix(col, vec3(1.0, 0.96, 0.90), uFlash);
                float dist = length(uCamPos - vWorldPos);
                float fog = clamp((dist - 28.0) / 48.0, 0.0, 0.68);
                col = mix(col, uFogColor, fog * (1.0 - uEmissive * 0.75));
                gl_FragColor = vec4(col, uColor.a);
            }
        """
    }
}
