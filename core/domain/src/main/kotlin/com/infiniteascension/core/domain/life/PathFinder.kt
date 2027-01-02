package com.infiniteascension.core.domain.life

import com.infiniteascension.core.domain.player.WorldPosition
import com.infiniteascension.core.domain.world.CollisionWorld

/**
 * Breadth first search on a grid anchored at the start, then straightened wherever a direct
 * walk is clear. Every leg of the result is free of obstacles.
 */
class PathFinder(private val world: CollisionWorld, private val step: Float = 8f) {

    /** Waypoints after [from], ending at [to]; null when [to] cannot be reached. */
    fun find(from: WorldPosition, to: WorldPosition): List<WorldPosition>? {
        // A position a rounding error inside an edge must not leave a walker stuck forever.
        val start = world.nearestFree(from)
        if (!world.isFree(to.x, to.y)) return null
        if (world.isClear(start, to)) return listOf(to)

        val origin = Cell(0, 0)
        val parents = HashMap<Cell, Cell>()
        val open = ArrayDeque<Cell>()
        parents[origin] = origin
        open.add(origin)
        fun at(cell: Cell) = WorldPosition(start.x + cell.i * step, start.y + cell.j * step)

        while (open.isNotEmpty() && parents.size <= MAX_CELLS) {
            val cell = open.removeFirst()
            val here = at(cell)
            val dx = here.x - to.x
            val dy = here.y - to.y
            if (dx * dx + dy * dy <= 4 * step * step && world.isClear(here, to)) {
                val cells = generateSequence(cell) { parents.getValue(it).takeIf { p -> p != it } }
                return straighten(start, cells.toList().asReversed().drop(1).map(::at) + to)
            }
            for ((di, dj) in NEIGHBOURS) {
                val next = Cell(cell.i + di, cell.j + dj)
                if (next in parents || !world.isClear(here, at(next))) continue
                parents[next] = cell
                open.add(next)
            }
        }
        return null
    }

    private fun straighten(start: WorldPosition, path: List<WorldPosition>): List<WorldPosition> {
        val result = mutableListOf<WorldPosition>()
        var anchor = start
        var i = 0
        while (i < path.size) {
            var far = path.lastIndex
            while (far > i && !world.isClear(anchor, path[far])) far--
            anchor = path[far]
            result += anchor
            i = far + 1
        }
        return result
    }

    private data class Cell(val i: Int, val j: Int)

    private companion object {
        const val MAX_CELLS = 20_000
        val NEIGHBOURS = listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)
    }
}
