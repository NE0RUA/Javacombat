package com.javacombat.app.engine

data class TranslatedJavaError(
    val raw: String,
    val line: Int?,
    val title: String,
    val explanation: String,
    val fixHint: String,
)

/**
 * Exact 24 Chinese beginner diagnostic rules ported from server/judge/errorTranslator.js.
 */
object JavaErrorTranslator {
    private data class Rule(
        val regex: Regex,
        val title: String,
        val explanation: String,
        val fixHint: String,
    )

    private val RULES: List<Rule> = listOf(
        Rule(
            Regex("""illegal character: '\\uff1b'|illegal character: '；'"""),
            "混入了中文全角分号 ；",
            "Java 只识别英文半角分号 ;，中文输入法敲出的 ； 会导致编译失败。",
            "把报错位置的 ； 改成英文 ;（切换英文输入法）。",
        ),
        Rule(
            Regex("""illegal character: '\\uff08'|illegal character: '\\uff09'|illegal character: '（'|illegal character: '）'"""),
            "混入了中文全角括号",
            "Java 的小括号必须是英文半角 ()。",
            "把 （ ） 替换为 ( )。",
        ),
        Rule(
            Regex("""illegal character: '\\u201c'|illegal character: '\\u201d'|illegal character: '“'|illegal character: '”'"""),
            "混入了中文弯引号",
            "字符串必须用英文直双引号 \"...\"，字符必须用英文直单引号 'a'。",
            "把 “ ” 替换为英文 \" \"。",
        ),
        Rule(
            Regex("""';' expected"""),
            "语句末尾少了分号 ;",
            "Java 中每条普通语句结束时都必须写一个英文分号 ;。",
            "检查报错行或上一行末尾，补上 ;。",
        ),
        Rule(
            Regex("""reached end of file while parsing|'}' expected"""),
            "大括号 { } 没有成对闭合",
            "某处开了 { 但忘了写对应的 }，导致编译器一直读到文件结尾。",
            "检查类、方法、if/for 的大括号是否一一配对。",
        ),
        Rule(
            Regex("""is public, should be declared in a file named (\S+\.java)"""),
            "public 类名与文件名不一致",
            "Java 规定：如果一个类被 public 修饰，文件名必须和类名完全一致（区分大小写）。",
            "去掉非主类的 public 修饰符，或将类名改成与主类名相同。",
        ),
        Rule(
            Regex("""non-static (variable|method) (\S+) cannot be referenced from a static context"""),
            "静态方法不能直接访问非静态成员",
            "main 等 static 方法属于类本身，在没有创建对象时无法直接访问普通属性/方法。",
            "先用 new 创建对象再调用，或给对应成员加上 static。",
        ),
        Rule(
            Regex("""package (\S+) does not exist"""),
            "找不到包或类名拼写错误（常见：system 写成了小写）",
            "Java 区分大小写。例如写成 system.out.println 时，编译器会误把小写 system 当成包名。",
            "检查是否把 System 首字母写小写了，或者检查 import 的包名是否拼写正确。",
        ),
        Rule(
            Regex("""cannot find symbol"""),
            "找不到符号（拼写错误 / 漏定义 / 漏 import）",
            "编译器不认识这个变量、方法或类名。常见原因：大小写拼错、没声明变量、忘了写 import。",
            "核对 symbol 行的拼写与大小写（Java 区分大小写，如 String 首字母大写）。",
        ),
        Rule(
            Regex("""incompatible types"""),
            "类型不匹配",
            "把一种类型的值直接赋给了不兼容的变量（例如把 double 3.14 赋给 float/int，或把 String 给 char）。",
            "float 常量加 f（3.14f），字符用单引号 'a'，必要时做强制类型转换。",
        ),
        Rule(
            Regex("""missing return statement"""),
            "缺少 return 返回语句",
            "方法声明了非 void 的返回类型，但某条执行路径结束时没有 return 值。",
            "确保 if/else 所有分支都有 return，或把返回类型改为 void。",
        ),
        Rule(
            Regex("""cannot assign a value to final variable"""),
            "不能修改 final 常量",
            "被 final 修饰的变量一旦赋值就成为常量，不允许再次修改。",
            "如果需要修改，请去掉 final，或新建另一个变量。",
        ),
        Rule(
            Regex("""cannot inherit from final"""),
            "不能继承 final 类",
            "被 final 修饰的类不允许有子类（例如 String 类）。",
            "去掉父类上的 final 修饰符。",
        ),
        Rule(
            Regex("""is abstract; cannot be instantiated"""),
            "抽象类或接口不能直接 new 实例化",
            "abstract class 和 interface 只是规范/蓝图，不能直接 new。",
            "改用 new 它的具体子类或实现类（向上转型）。",
        ),
        Rule(
            Regex("""attempting to assign weaker access privileges"""),
            "重写方法时缩小了访问权限",
            "子类重写父类/接口方法时，访问权限必须大于等于父类（接口方法默认 public）。",
            "在子类实现的方法前加上 public。",
        ),
        Rule(
            Regex("""unclosed character literal"""),
            "单引号字符写法错误",
            "单引号 ' ' 里只能放一个字符；放多个字符（字符串）必须用双引号 \" \"。",
            "把 'abc' 改为 \"abc\"。",
        ),
        Rule(
            Regex("""unclosed string literal"""),
            "字符串双引号没有闭合",
            "开头的 \" 缺少对应的结束 \"，或把中文引号混进来了。",
            "补全末尾的英文双引号 \"。",
        ),
        Rule(
            Regex("""NullPointerException"""),
            "空指针异常（NullPointerException）",
            "某个对象引用当前为 null（没 new 初始化），却调用了它的方法或属性。",
            "检查报错行里的对象变量，确保使用前已通过 new 正确赋值。",
        ),
        Rule(
            Regex("""ArrayIndexOutOfBoundsException"""),
            "数组下标越界",
            "访问了不存在的数组下标。长度为 n 的数组合法下标只有 0 到 n-1。",
            "把循环条件 i <= arr.length 改成 i < arr.length。",
        ),
        Rule(
            Regex("""ArithmeticException.*/ by zero"""),
            "除零异常（ArithmeticException）",
            "整数运算中除数变成了 0。",
            "在做除法 / 或取余 % 前，先判断除数 != 0。",
        ),
        Rule(
            Regex("""InputMismatchException"""),
            "Scanner 输入类型不匹配",
            "期望读取数字（nextInt），但实际输入了非数字文本。",
            "检查测试输入数据是否与 nextInt()/nextDouble() 匹配。",
        ),
        Rule(
            Regex("""ClassNotFoundException|NoClassDefFoundError"""),
            "找不到指定的类",
            "类名拼写不对，或者运行目录/classpath 缺少对应类文件。",
            "检查 mainClass 类名拼写与大小写是否一致。",
        ),
        Rule(
            Regex("""variable .* might not have been initialized"""),
            "局部变量未初始化就使用",
            "Java 的局部变量不会自动赋默认值，读取前必须先赋值。",
            "在声明时赋初值，例如 int sum = 0;。",
        ),
        Rule(
            Regex("""unreported exception .* must be caught or declared to be thrown"""),
            "受检异常未处理",
            "调用了可能抛出受检异常（如 IOException / SQLException）的方法，必须捕获或声明抛出。",
            "用 try { ... } catch (Exception e) { ... } 包裹，或在方法后加 throws Exception。",
        ),
    )

    val ruleCount: Int get() = RULES.size

    fun translate(rawOutput: String?, lineOffset: Int = 0): TranslatedJavaError? {
        val raw = (rawOutput ?: "").trim()
        if (raw.isEmpty()) return null

        val lineMatch = Regex("""\.java:(\d+):""").find(raw)
        val parsedLine = lineMatch?.groupValues?.getOrNull(1)?.toIntOrNull()?.let { maxOf(1, it - lineOffset) }

        for (rule in RULES) {
            if (rule.regex.containsMatchIn(raw)) {
                return TranslatedJavaError(
                    raw = raw,
                    line = parsedLine,
                    title = rule.title,
                    explanation = rule.explanation,
                    fixHint = rule.fixHint,
                )
            }
        }

        return TranslatedJavaError(
            raw = raw,
            line = parsedLine,
            title = "编译或运行出现错误",
            explanation = "暂未命中常见新手规则，请先查看下方原始英文报错及报错行号定位问题。",
            fixHint = "可以先阅读第一行 error: 后的关键词，以及箭头 ^ 指向的具体符号。",
        )
    }
}
