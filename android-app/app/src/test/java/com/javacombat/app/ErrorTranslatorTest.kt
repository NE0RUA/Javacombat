package com.javacombat.app

import com.javacombat.app.engine.JavaErrorTranslator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ErrorTranslatorTest {
    @Test
    fun hasAllTwentyFourRules() {
        assertEquals(24, JavaErrorTranslator.ruleCount)
    }

    @Test
    fun matchesAllTwentyFourRules() {
        val samples = listOf(
            "HeroAction.java:3: error: illegal character: '\\uff1b'" to "全角分号",
            "HeroAction.java:3: error: illegal character: '\\uff08'" to "全角括号",
            "HeroAction.java:3: error: illegal character: '\\u201c'" to "弯引号",
            "HeroAction.java:5: error: ';' expected" to "少了分号",
            "HeroAction.java:9: error: reached end of file while parsing" to "大括号",
            "HeroAction.java:1: error: class Foo is public, should be declared in a file named Foo.java" to "public 类名",
            "HeroAction.java:2: error: non-static method foo() cannot be referenced from a static context" to "静态方法",
            "HeroAction.java:2: error: package system does not exist" to "找不到包",
            "HeroAction.java:2: error: cannot find symbol" to "找不到符号",
            "HeroAction.java:2: error: incompatible types: possible lossy conversion" to "类型不匹配",
            "HeroAction.java:2: error: missing return statement" to "缺少 return",
            "HeroAction.java:2: error: cannot assign a value to final variable x" to "final 常量",
            "HeroAction.java:2: error: cannot inherit from final String" to "final 类",
            "HeroAction.java:2: error: Animal is abstract; cannot be instantiated" to "抽象类",
            "HeroAction.java:2: error: run() attempting to assign weaker access privileges" to "访问权限",
            "HeroAction.java:2: error: unclosed character literal" to "单引号",
            "HeroAction.java:2: error: unclosed string literal" to "双引号",
            "Exception in thread \"main\" java.lang.NullPointerException" to "空指针",
            "Exception in thread \"main\" java.lang.ArrayIndexOutOfBoundsException: Index 3" to "数组下标越界",
            "Exception in thread \"main\" java.lang.ArithmeticException: / by zero" to "除零异常",
            "Exception in thread \"main\" java.util.InputMismatchException" to "Scanner",
            "Exception in thread \"main\" java.lang.ClassNotFoundException: Test" to "找不到指定的类",
            "HeroAction.java:4: error: variable sum might not have been initialized" to "未初始化",
            "HeroAction.java:6: error: unreported exception IOException; must be caught or declared to be thrown" to "受检异常",
        )

        assertEquals(24, samples.size)
        for ((raw, expectedSubstr) in samples) {
            val diag = JavaErrorTranslator.translate(raw)
            assertNotNull("Expected diagnostic for: $raw", diag)
            assertTrue("Expected title containing '$expectedSubstr' for '$raw', got '${diag!!.title}'", diag.title.contains(expectedSubstr))
        }
    }
}
