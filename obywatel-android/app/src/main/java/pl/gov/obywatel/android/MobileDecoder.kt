// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import kotlin.math.*

/** Channel gains fold into the last convolution before tanh. */
internal class MobileDecoder(val gains: FloatArray) {
    init { require(gains.size in 2..64 && gains.all { it in .7f..1.3f }) }

    fun render(x: FloatArray): FloatArray {
        require(x.size % gains.size == 0)
        val n = x.size / gains.size
        val y = FloatArray(n)
        for (c in gains.indices) {
            val offset = c*n
            for (i in y.indices) y[i] += x[offset+i]*gains[c]
        }
        for (i in y.indices) y[i] = tanh(y[i])
        return y
    }

    // Log energies of delayed differences capture spectral tilt at several scales.
    private val lags = intArrayOf(0,1,2,4,8,16,32,64)
    private fun energy(y: FloatArray, lag: Int): Double {
        require(y.size > 64)
        var sum = 0.0
        for (i in lag until y.size) {
            val d = if (lag == 0) y[i] else y[i]-y[i-lag]
            sum += d*d
        }
        return sum/y.size + 1e-10
    }

    fun features(y: FloatArray): DoubleArray {
        val power = energy(y,0)
        require(power.isFinite() && power > 1e-6) { "Za słaby sygnał" }
        return DoubleArray(lags.size) { ln(energy(y,lags[it])/power) }
    }

    fun step(x: FloatArray, target: DoubleArray): Double {
        val y = render(x)
        val f = features(y)
        val grad = FloatArray(y.size)
        var loss = 0.0
        for (k in 1 until lags.size) {
            val lag = lags[k]
            val err = f[k]-target[k]
            loss += err*err/2
            val a = err/(energy(y,lag)*y.size)
            val b = err/(energy(y,0)*y.size)
            for (i in y.indices) {
                grad[i] -= (b*y[i]).toFloat()
                if (i >= lag) {
                    val d = (a*(y[i]-y[i-lag])).toFloat()
                    grad[i] += d
                    grad[i-lag] -= d
                }
            }
        }
        for (c in gains.indices) {
            var g = .1*(gains[c]-1)
            for (i in y.indices) g += grad[i]*(1-y[i]*y[i])*x[c*y.size+i]
            gains[c] = (gains[c]-.1*g.coerceIn(-.25,.25)).coerceIn(.7,1.3).toFloat()
            require(gains[c].isFinite())
        }
        return loss
    }
}
