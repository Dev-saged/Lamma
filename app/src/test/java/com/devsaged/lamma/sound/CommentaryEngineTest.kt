package com.devsaged.lamma.sound

import com.devsaged.lamma.domain.sound.CommentaryEngine
import com.devsaged.lamma.domain.sound.CommentaryEngine.Category
import com.devsaged.lamma.domain.sound.CommentaryEngine.Clip
import com.devsaged.lamma.domain.sound.CommentaryEngine.Intensity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CommentaryEngineTest {

    private fun clips(cat: Category, n: Int) = (1..n).map { Clip("$cat-$it", cat, "نص $it") }

    @Test fun `off intensity never plays`() {
        val e = CommentaryEngine()
        assertNull(e.pick(Category.LEADER_PRAISE, clips(Category.LEADER_PRAISE, 3), Intensity.OFF))
    }

    @Test fun `no immediate repeats while pool allows`() {
        val e = CommentaryEngine(random = { 0 })
        val all = clips(Category.RANDOM_BANTER, 6)
        val first = e.pick(Category.RANDOM_BANTER, all, Intensity.LIGHT)!!
        val second = e.pick(Category.RANDOM_BANTER, all, Intensity.LIGHT)!!
        assertNotEquals(first.id, second.id)
    }

    @Test fun `kaboot beats other events`() {
        val e = CommentaryEngine()
        val c = e.classifyRound(listOf(-100, 50, 30, 20), listOf(-100, 50, 30, 20),
            previousLeader = 1, kaboot = true, target = 41)
        assertEquals(Category.KABOOT, c)
    }

    @Test fun `comeback detected on leader change`() {
        val e = CommentaryEngine()
        val c = e.classifyRound(listOf(30, -10, -10, -10), listOf(50, 40, 30, 20),
            previousLeader = 1, kaboot = false, target = null)
        assertEquals(Category.COMEBACK, c)
    }

    @Test fun `big loss threshold`() {
        val e = CommentaryEngine()
        val c = e.classifyRound(listOf(-75, 25, 25, 25), listOf(-75, 25, 25, 25),
            previousLeader = 1, kaboot = false, target = null)
        assertEquals(Category.BIG_LOSS, c)
    }

    @Test fun `comeback outranks big loss when leader changes`() {
        val e = CommentaryEngine()
        val c = e.classifyRound(listOf(-75, 25, 25, 25), listOf(-75, 25, 25, 25),
            previousLeader = 3, kaboot = false, target = null)
        assertEquals(Category.COMEBACK, c)
    }

    @Test fun `random banter respects intensity gap`() {
        val e = CommentaryEngine()
        assertTrue(!e.shouldPlayRandomBanter(1, Intensity.LIGHT))
        assertTrue(e.shouldPlayRandomBanter(4, Intensity.LIGHT))
        assertTrue(e.shouldPlayRandomBanter(2, Intensity.HEAVY))
    }
    @Test fun `two voice clips alternate even when both are in recent history`() {
        val e = CommentaryEngine(random = { 0 })
        val list = clips(Category.COMEBACK, 2)
        val first = e.pick(Category.COMEBACK, list, Intensity.LIGHT)!!
        val second = e.pick(Category.COMEBACK, list, Intensity.LIGHT)!!
        assertNotEquals(first, second)
        assertEquals(first, e.pick(Category.COMEBACK, list, Intensity.LIGHT))
    }
}
