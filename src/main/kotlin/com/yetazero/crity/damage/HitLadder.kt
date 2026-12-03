package com.yetazero.crity.damage

class HitLadder(hits: List<ClosedFloatingPointRange<Float>>) {
    val steps: List<ClosedFloatingPointRange<Float>> = merged(hits)
    private val starts = FloatArray(steps.size)
    private val length: Float

    init {
        var at = 0f
        steps.forEachIndexed { index, step ->
            starts[index] = at
            at += width(step) + 1f
        }
        length = if (steps.isEmpty()) 0f else at - 1f
    }

    val empty: Boolean get() = steps.isEmpty()

    fun holds(amount: Float) = steps.any { amount in it.start - NEAR..it.endInclusive + NEAR }

    fun distance(amount: Float) = when {
        amount < steps.first().start -> steps.first().start - amount
        amount > steps.last().endInclusive -> amount - steps.last().endInclusive
        else -> 0f
    }

    fun ratio(amount: Float): Float {
        if (length == 0f) return 0.5f
        return (position(amount) / length).coerceIn(0f, 1f)
    }

    private fun position(amount: Float): Float {
        if (amount < steps.first().start - NEAR) return 0f
        steps.forEachIndexed { index, step ->
            if (amount <= step.endInclusive + NEAR) {
                if (amount >= step.start - NEAR) return starts[index] + within(amount, step)
                val below = steps[index - 1]
                val end = starts[index - 1] + width(below)
                return end + (starts[index] - end) * (amount - below.endInclusive) / (step.start - below.endInclusive)
            }
        }
        return length
    }

    private fun within(amount: Float, step: ClosedFloatingPointRange<Float>) =
        if (width(step) == 0f) 0f else ((amount - step.start) / (step.endInclusive - step.start)).coerceIn(0f, 1f)

    private fun width(step: ClosedFloatingPointRange<Float>) = if (step.endInclusive > step.start) 1f else 0f

    private companion object {
        const val NEAR = 0.5f

        fun merged(hits: List<ClosedFloatingPointRange<Float>>): List<ClosedFloatingPointRange<Float>> {
            val joined = ArrayList<ClosedFloatingPointRange<Float>>()
            for (hit in hits.filter { it.endInclusive > 0f }.sortedBy { it.start }) {
                val last = joined.lastOrNull()
                if (last != null && hit.start <= last.endInclusive + NEAR) joined[joined.lastIndex] = last.start..maxOf(last.endInclusive, hit.endInclusive)
                else joined += hit
            }
            return joined
        }
    }
}
