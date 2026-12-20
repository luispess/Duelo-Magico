package com.example.game.gl

import android.opengl.GLES20
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.*

class GlMesh(positions: FloatArray, normals: FloatArray, texCoords: FloatArray) {
    private val vertexCount = positions.size / 3
    private val posBuffer: FloatBuffer = toFloatBuffer(positions)
    private val normBuffer: FloatBuffer = toFloatBuffer(normals)
    private val uvBuffer: FloatBuffer = toFloatBuffer(texCoords)

    fun draw(shader: GlShader) {
        GLES20.glEnableVertexAttribArray(shader.aPosition)
        GLES20.glVertexAttribPointer(shader.aPosition, 3, GLES20.GL_FLOAT, false, 0, posBuffer)
        GLES20.glEnableVertexAttribArray(shader.aNormal)
        GLES20.glVertexAttribPointer(shader.aNormal, 3, GLES20.GL_FLOAT, false, 0, normBuffer)
        GLES20.glEnableVertexAttribArray(shader.aTexCoord)
        GLES20.glVertexAttribPointer(shader.aTexCoord, 2, GLES20.GL_FLOAT, false, 0, uvBuffer)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, vertexCount)
    }

    private fun toFloatBuffer(arr: FloatArray): FloatBuffer =
        ByteBuffer.allocateDirect(arr.size * 4)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
            .apply {
                put(arr)
                position(0)
            }
}

object GlPrimitives {
    fun createBox(): GlMesh {
        val p = ArrayList<Float>(108)
        val n = ArrayList<Float>(108)
        val uv = ArrayList<Float>(72)
        fun quad(
            x0: Float, y0: Float, z0: Float,
            x1: Float, y1: Float, z1: Float,
            x2: Float, y2: Float, z2: Float,
            x3: Float, y3: Float, z3: Float,
            nx: Float, ny: Float, nz: Float
        ) {
            p.addAll(listOf(x0, y0, z0, x1, y1, z1, x2, y2, z2, x0, y0, z0, x2, y2, z2, x3, y3, z3))
            repeat(6) { n.add(nx); n.add(ny); n.add(nz) }
            uv.addAll(listOf(0f, 1f, 1f, 1f, 1f, 0f, 0f, 1f, 1f, 0f, 0f, 0f))
        }
        val h = 0.5f
        quad(-h, -h, h, h, -h, h, h, h, h, -h, h, h, 0f, 0f, 1f)
        quad(h, -h, -h, -h, -h, -h, -h, h, -h, h, h, -h, 0f, 0f, -1f)
        quad(h, -h, h, h, -h, -h, h, h, -h, h, h, h, 1f, 0f, 0f)
        quad(-h, -h, -h, -h, -h, h, -h, h, h, -h, h, -h, -1f, 0f, 0f)
        quad(-h, h, h, h, h, h, h, h, -h, -h, h, -h, 0f, 1f, 0f)
        quad(-h, -h, -h, h, -h, -h, h, -h, h, -h, -h, h, 0f, -1f, 0f)
        return GlMesh(p.toFloatArray(), n.toFloatArray(), uv.toFloatArray())
    }

    fun createCylinder(segments: Int = 14, topRatio: Float = 1f): GlMesh {
        val p = ArrayList<Float>()
        val n = ArrayList<Float>()
        val uv = ArrayList<Float>()
        val step = (2.0 * PI / segments).toFloat()
        for (i in 0 until segments) {
            val u0 = i.toFloat() / segments
            val u1 = (i + 1).toFloat() / segments
            val a0 = i * step
            val a1 = (i + 1) * step
            val c0 = cos(a0); val s0 = sin(a0)
            val c1 = cos(a1); val s1 = sin(a1)
            val r0 = 0.5f
            val r1 = 0.5f * topRatio

            p.addAll(listOf(c1 * r0, -0.5f, s1 * r0, c0 * r0, -0.5f, s0 * r0, c0 * r1, 0.5f, s0 * r1))
            n.addAll(listOf(c1, 0.15f, s1, c0, 0.15f, s0, c0, 0.15f, s0))
            uv.addAll(listOf(u1, 1f, u0, 1f, u0, 0f))

            p.addAll(listOf(c1 * r0, -0.5f, s1 * r0, c0 * r1, 0.5f, s0 * r1, c1 * r1, 0.5f, s1 * r1))
            n.addAll(listOf(c1, 0.15f, s1, c0, 0.15f, s0, c1, 0.15f, s1))
            uv.addAll(listOf(u1, 1f, u0, 0f, u1, 0f))

            if (r1 > 0.001f) {
                p.addAll(listOf(0f, 0.5f, 0f, c1 * r1, 0.5f, s1 * r1, c0 * r1, 0.5f, s0 * r1))
                n.addAll(listOf(0f, 1f, 0f, 0f, 1f, 0f, 0f, 1f, 0f))
                uv.addAll(listOf(0.5f, 0.5f, 0.5f + c1 * 0.5f, 0.5f + s1 * 0.5f, 0.5f + c0 * 0.5f, 0.5f + s0 * 0.5f))
            }

            p.addAll(listOf(0f, -0.5f, 0f, c0 * r0, -0.5f, s0 * r0, c1 * r0, -0.5f, s1 * r0))
            n.addAll(listOf(0f, -1f, 0f, 0f, -1f, 0f, 0f, -1f, 0f))
            uv.addAll(listOf(0.5f, 0.5f, 0.5f + c0 * 0.5f, 0.5f + s0 * 0.5f, 0.5f + c1 * 0.5f, 0.5f + s1 * 0.5f))
        }
        return GlMesh(p.toFloatArray(), n.toFloatArray(), uv.toFloatArray())
    }

    fun createCone(segments: Int = 14): GlMesh = createCylinder(segments, 0f)

    fun createSphere(stacks: Int = 8, slices: Int = 12): GlMesh {
        val p = ArrayList<Float>()
        val n = ArrayList<Float>()
        val uv = ArrayList<Float>()
        for (i in 0 until stacks) {
            val v0 = i.toFloat() / stacks
            val v1 = (i + 1).toFloat() / stacks
            val lat0 = (PI * (-0.5 + v0)).toFloat()
            val lat1 = (PI * (-0.5 + v1)).toFloat()
            val y0 = sin(lat0); val zr0 = cos(lat0)
            val y1 = sin(lat1); val zr1 = cos(lat1)
            for (j in 0 until slices) {
                val u0 = j.toFloat() / slices
                val u1 = (j + 1).toFloat() / slices
                val lng0 = (2.0 * PI * u0).toFloat()
                val lng1 = (2.0 * PI * u1).toFloat()
                val x00 = cos(lng0) * zr0; val z00 = sin(lng0) * zr0
                val x10 = cos(lng1) * zr0; val z10 = sin(lng1) * zr0
                val x01 = cos(lng0) * zr1; val z01 = sin(lng0) * zr1
                val x11 = cos(lng1) * zr1; val z11 = sin(lng1) * zr1

                val r = 0.5f
                p.addAll(listOf(x10 * r, y0 * r, z10 * r, x00 * r, y0 * r, z00 * r, x01 * r, y1 * r, z01 * r))
                n.addAll(listOf(x10, y0, z10, x00, y0, z00, x01, y1, z01))
                uv.addAll(listOf(u1, 1f - v0, u0, 1f - v0, u0, 1f - v1))

                p.addAll(listOf(x10 * r, y0 * r, z10 * r, x01 * r, y1 * r, z01 * r, x11 * r, y1 * r, z11 * r))
                n.addAll(listOf(x10, y0, z10, x01, y1, z01, x11, y1, z11))
                uv.addAll(listOf(u1, 1f - v0, u0, 1f - v1, u1, 1f - v1))
            }
        }
        return GlMesh(p.toFloatArray(), n.toFloatArray(), uv.toFloatArray())
    }

    fun createDisc(segments: Int = 24): GlMesh {
        val p = ArrayList<Float>()
        val n = ArrayList<Float>()
        val uv = ArrayList<Float>()
        val step = (2.0 * PI / segments).toFloat()
        for (i in 0 until segments) {
            val a0 = i * step
            val a1 = (i + 1) * step
            val c0 = cos(a0); val s0 = sin(a0)
            val c1 = cos(a1); val s1 = sin(a1)
            p.addAll(listOf(0f, 0f, 0f, c1 * 0.5f, 0f, s1 * 0.5f, c0 * 0.5f, 0f, s0 * 0.5f))
            n.addAll(listOf(0f, 1f, 0f, 0f, 1f, 0f, 0f, 1f, 0f))
            uv.addAll(listOf(0.5f, 0.5f, 0.5f + c1 * 0.5f, 0.5f + s1 * 0.5f, 0.5f + c0 * 0.5f, 0.5f + s0 * 0.5f))
        }
        return GlMesh(p.toFloatArray(), n.toFloatArray(), uv.toFloatArray())
    }

    fun createRing(segments: Int = 28, innerRatio: Float = 0.78f): GlMesh {
        val p = ArrayList<Float>()
        val n = ArrayList<Float>()
        val uv = ArrayList<Float>()
        val step = (2.0 * PI / segments).toFloat()
        val ro = 0.5f
        val ri = 0.5f * innerRatio
        for (i in 0 until segments) {
            val a0 = i * step
            val a1 = (i + 1) * step
            val c0 = cos(a0); val s0 = sin(a0)
            val c1 = cos(a1); val s1 = sin(a1)
            p.addAll(listOf(c0 * ri, 0f, s0 * ri, c1 * ro, 0f, s1 * ro, c0 * ro, 0f, s0 * ro))
            p.addAll(listOf(c0 * ri, 0f, s0 * ri, c1 * ri, 0f, s1 * ri, c1 * ro, 0f, s1 * ro))
            repeat(6) { n.add(0f); n.add(1f); n.add(0f) }
            uv.addAll(listOf(0f, 0f, 1f, 1f, 1f, 0f, 0f, 0f, 0f, 1f, 1f, 1f))
        }
        return GlMesh(p.toFloatArray(), n.toFloatArray(), uv.toFloatArray())
    }
}
