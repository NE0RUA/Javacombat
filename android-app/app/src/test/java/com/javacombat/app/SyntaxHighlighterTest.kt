package com.javacombat.app

import com.javacombat.app.ui.arena.JavaSyntaxHighlighter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SyntaxHighlighterTest {
    @Test
    fun highlightPreservesExactLengthAndAppliesStyles() {
        val sample = """
            // Move hero forward
            public class HeroAction {
                public void run(Hero hero) {
                    hero.moveRight(2);
                    System.out.println("Hello");
                }
            }
        """.trimIndent()

        val highlighted = JavaSyntaxHighlighter.highlight(sample)
        assertEquals(sample, highlighted.text)
        assertEquals(sample.length, highlighted.length)
        assertTrue(highlighted.spanStyles.isNotEmpty())
    }
}
