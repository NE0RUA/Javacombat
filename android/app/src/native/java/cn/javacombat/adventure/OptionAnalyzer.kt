package cn.javacombat.adventure

import org.json.JSONObject

/**
 * Exact Kotlin port of main's `server/optionAnalyzer.js`.
 * Diagnoses why the user's selected wrong option is incorrect, contrasting it
 * directly against Java rules, the option text, and the correct answer.
 */
internal object OptionAnalyzer {

    private val BOOLEAN_STR_RE = Regex("""boolean\s+\w+\s*=\s*["']""")
    private val FLOAT_NO_F_RE = Regex("""float\s+\w+\s*=\s*\d+\.\d+(?![fFdD])""")
    private val BYTE_LIT_RE = Regex("""byte\s+\w+\s*=\s*(-?\d+)""")
    private val SHORT_LIT_RE = Regex("""short\s+\w+\s*=\s*(-?\d+)""")
    private val CHAR_DBL_RE = Regex("char\\s+\\w+\\s*=\\s*[\"“”][^\"“”]*[\"“”]")
    private val ABSTRACT_BODY_RE = Regex("""\{[^}]*system\.out|\{\s*\}""")
    private val VOID_CTOR_RE = Regex("""void\s+[A-Z]\w*\s*\(""")
    private val FINAL_ABS_RE = Regex("""(final|private|static).+abstract|abstract.+(final|private|static)""")

    private fun detectJavaTrapReason(wrongText: String, rightText: String, stem: String): String? {
        val w = wrongText.trim()
        val r = rightText.trim()
        val wl = w.lowercase()
        val rl = r.lowercase()
        val sl = stem.lowercase()

        if (BOOLEAN_STR_RE.containsMatchIn(w)) {
            return "给 boolean 赋值时不能加引号（\"true\" 是 String 字符串，不是布尔值 true）。"
        }
        if (FLOAT_NO_F_RE.containsMatchIn(w)) {
            return "Java 里小数默认是 double（8 字节），直接塞给 float（4 字节）会报精度丢失，必须在末尾加 f 或 F。"
        }
        BYTE_LIT_RE.find(w)?.let { m ->
            val n = m.groupValues[1].toLongOrNull()
            if (n != null && (n < -128L || n > 127L)) {
                return "byte 的取值范围只有 -128 ~ 127，$n 已经溢出越界了。"
            }
        }
        SHORT_LIT_RE.find(w)?.let { m ->
            val n = m.groupValues[1].toLongOrNull()
            if (n != null && (n < -32768L || n > 32767L)) {
                return "short 的取值范围是 -32768 ~ 32767，$n 已经溢出越界了。"
            }
        }
        if (CHAR_DBL_RE.containsMatchIn(w)) {
            return "char 只能装单个字符且必须用单引号 'a'，双引号 \"a\" 代表 String 字符串。"
        }
        if (wl.contains("class abstract")) {
            return "修饰符 abstract 必须写在 class 前面（正确写法是 abstract class）。"
        }
        if (wl.contains("abstract") && !wl.contains("class") && (rl.contains("abstract class") || sl.contains("抽象类"))) {
            return "定义抽象类时不能省略关键字 class，必须写成 abstract class 类名。"
        }
        if (wl.contains("abstract") && ABSTRACT_BODY_RE.containsMatchIn(wl) && rl.contains("();")) {
            return "抽象方法只声明签名、没有方法体 {}，应该直接以分号 ; 结尾。"
        }
        if (w.contains("对象是类的抽象")) {
            return "方向说反啦！“类”才是抽象模板（月饼模具），“对象”是照着类造出来的具体实例。"
        }
        if (w.contains("类是对象的具体实例")) {
            return "把“类”和“对象”说反了：对象才是类的具体实例，类只是定义结构与行为的模板。"
        }
        if (w.contains("对象是类的子类")) {
            return "“子类”是类与类之间的继承关系（extends），对象是类的实例，不是子类。"
        }
        if (wl.contains("javac") && (w.contains("运行") || w.contains("解释") || w.contains("执行"))) {
            return "javac.exe 只负责把 .java 编译成 .class 字节码，真正运行程序的是 java.exe。"
        }
        if (wl.contains(".class") && (sl.contains("运行") || sl.contains("命令") || w.contains("java "))) {
            return "用 java 类名 运行字节码时绝对不能带 .class 后缀，否则 JVM 会找不到类。"
        }
        if (w.contains("多个public") || w.contains("两个public") || w.contains("任意多个public")) {
            return "一个 .java 源文件可以写多个类，但至多只能有一个 public class，且必须与文件名同名。"
        }
        if (w.contains("==") && rl.contains("equals")) {
            return "== 比较的是对象在内存中的地址（是不是同一个东西），比较字符串内容要改用 equals()。"
        }
        if (w.contains(".length()") && rl.contains(".length") && !rl.contains(".length()")) {
            return "数组取长度用的是属性 .length（不带括号），.length() 是 String 的方法。"
        }
        if (w.contains(".size()") && sl.contains("数组")) {
            return ".size() 是集合（如 ArrayList）的方法，普通数组取长度要用 .length 属性。"
        }
        if (VOID_CTOR_RE.containsMatchIn(w) && (sl.contains("构造") || sl.contains("constructor"))) {
            return "构造方法没有任何返回类型，连 void 都不能写；一旦写了 void 就变成普通方法了。"
        }
        if (FINAL_ABS_RE.containsMatchIn(wl)) {
            return "抽象方法天生要被子类重写，所以不能和 final、private 或 static 一起修饰。"
        }
        if (w.contains("FlowLayout") && r.contains("BorderLayout")) {
            return "FlowLayout 是按顺序排队的流式布局；分“东西南北中”五区的是 BorderLayout。"
        }
        if (w.contains("BorderLayout") && r.contains("FlowLayout")) {
            return "BorderLayout 是五区边界布局；从左到右排成一行的流式布局是 FlowLayout。"
        }
        if (sl.contains("string") && w.contains("可变") && !w.contains("不可变") && r.contains("不可变")) {
            return "String 对象创建后内容不可变（每次拼接都会产生新对象）；可变的是 StringBuffer / StringBuilder。"
        }
        if (w.contains("continue") && r.contains("break")) {
            return "continue 只是跳过本次循环的剩余语句，继续下一次；直接结束整个循环的是 break。"
        }
        if (w.contains("break") && r.contains("continue")) {
            return "break 会立刻跳出整个循环；只跳过当前这一次迭代要用 continue。"
        }
        if (w.contains("throw ") && r.contains("throws")) {
            return "throw 写在方法体里“抛出一个异常对象”，方法头声明可能抛出的异常类型要用 throws。"
        }
        if (w.contains("throws") && r.contains("throw ") && !r.contains("throws")) {
            return "throws 只能写在方法签名末尾声明异常类型，真正抛出异常实例对象要用 throw。"
        }
        if (w.contains("implements") && r.contains("extends")) {
            return "类继承类、接口继承接口要用 extends；implements 是类“实现”接口时用的。"
        }
        if (w.contains("extends") && r.contains("implements")) {
            return "类实现接口必须使用 implements，extends 用于类继承父类或接口继承父接口。"
        }
        if (w.contains("重载") && r.contains("重写")) {
            return "别混淆啦！“重载（Overload）”是同类里同名不同参；“重写（Override）”才是子类覆盖父类同名同参方法。"
        }
        if (w.contains("重写") && r.contains("重载")) {
            return "“重写（Override）”要求父子类之间方法签名完全一致；同名不同参的是“重载（Overload）”。"
        }
        if (w.contains("接口") && w.contains("new ") && sl.contains("接口")) {
            return "接口没有具体实现也没有构造方法，不能直接 new 接口名() 实例化。"
        }
        if (w.contains("字节流") && r.contains("字符流")) {
            return "按字符（文本）读写用字符流（Reader/Writer），字节流（InputStream/OutputStream）更适合图片等二进制数据。"
        }
        if (w.contains("字符流") && r.contains("字节流")) {
            return "二进制文件（图片、视频等）应使用字节流（InputStream/OutputStream），字符流按编码解析文本会损坏数据。"
        }
        return null
    }

    fun explainWrongChoice(q: JSONObject, userAnswer: String): String {
        val type = q.optString("type")
        val rawUser = userAnswer.trim()

        if (type == "tf") {
            val authoredTf = q.optString("wrongReason").trim()
            if (authoredTf.isNotEmpty()) {
                return authoredTf
            }
            val expectedBool = q.optBoolean("answer")
            val userLabel = when (rawUser.lowercase()) {
                "true" -> "正确 (√)"
                "false" -> "错误 (×)"
                else -> rawUser
            }
            val rightLabel = if (expectedBool) "正确 (√)" else "错误 (×)"
            return "你判断为「$userLabel」，但题干说法实际上是「$rightLabel」——注意对照下方解析检查题干关键词或边界条件是否偷换了概念。"
        }

        val opts = q.optJSONArray("options")
        if ((type == "mcq" || type == "bug_hunt") && opts != null && opts.length() > 0) {
            val userKey = rawUser.uppercase()
            val rightKey = q.optString("answer").trim().uppercase()
            var wrongOpt: JSONObject? = null
            var rightOpt: JSONObject? = null
            for (i in 0 until opts.length()) {
                val o = opts.optJSONObject(i) ?: continue
                val k = o.optString("key").trim().uppercase()
                if (k == userKey) wrongOpt = o
                if (k == rightKey) rightOpt = o
            }
            if (wrongOpt == null || userKey == rightKey) return ""

            if (type == "bug_hunt") {
                val rightDesc = rightOpt?.let { "${it.optString("key")} · ${it.optString("text")}" } ?: rightKey
                return "你标记的「${wrongOpt.optString("key")} · ${wrongOpt.optString("text")}」并不是本题报错点（该行本身写法符合规则）；真正有误的是「$rightDesc」。"
            }

            val wrObj = q.optJSONObject("wrongReasons")
            if (wrObj != null) {
                val authored = wrObj.optString(userKey).trim()
                if (authored.isNotEmpty()) {
                    return authored
                }
            }

            val specific = detectJavaTrapReason(wrongOpt.optString("text"), rightOpt?.optString("text") ?: "", q.optString("stem"))
            if (specific != null) {
                return "你选的「${wrongOpt.optString("key")} · ${wrongOpt.optString("text")}」不对：$specific"
            }
            if (rightOpt != null) {
                return "你选的「${wrongOpt.optString("key")} · ${wrongOpt.optString("text")}」不符合题意；正确选项是「${rightOpt.optString("key")} · ${rightOpt.optString("text")}」。对比两者差异并结合下方解析排查细节。"
            }
            return "你选的「${wrongOpt.optString("key")} · ${wrongOpt.optString("text")}」不符合 Java 语法或题意规则，正确选项是 $rightKey。"
        }

        if (type == "fill" || type == "code_trace") {
            val expected = q.optString("answer").trim()
            if (rawUser.isBlank()) return "本题还没填写内容就提交了，正确答案是「$expected」。"
            if (rawUser.equals(expected, ignoreCase = true)) {
                return "你的拼写「$rawUser」非常接近，但 Java 严格区分大小写，正确写法必须是「$expected」。"
            }
            return "你填的「$rawUser」与标准答案「$expected」不一致——重点检查大小写、符号（英文分号/引号）或程序执行轨迹。"
        }

        return ""
    }
}
