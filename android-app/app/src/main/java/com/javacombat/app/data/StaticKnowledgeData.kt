package com.javacombat.app.data

import com.javacombat.app.model.SymbolDictItem

/**
 * Built-in offline reference data ported verbatim from BeginnerGuideWidget.vue (31 entries)
 * and GrimoireView.vue (8 high-frequency exam pitfalls).
 */
object StaticKnowledgeData {
    val SYMBOL_DICTIONARY: List<SymbolDictItem> = listOf(
        SymbolDictItem(";", "英文分号", "中文里的句号“。”", "Java 几乎每条命令末尾都要写 ;，注意一定切换英文输入法！", "hero.moveRight();"),
        SymbolDictItem("{ }", "大括号", "一个独立的房间", "成对出现，把属于同一个类、方法、if 或 for 的代码关在同一个房间里。", "if (ok) { ... }"),
        SymbolDictItem("( )", "小括号", "给命令塞参数的小口袋", "跟在方法名后面，告诉动作“怎么做/走几步”。没参数也要留空括号。", "hero.moveRight(2);"),
        SymbolDictItem(".", "英文点号", "中文里的“的”字", "让某个对象执行它自己的本领，如 hero.moveRight() = 英雄.向右走()。", "hero.collectGem();"),
        SymbolDictItem("=", "单个等号（赋值）", "把东西装进右边盒子", "把右边的值放进左边变量盒子，不是数学里的“是否相等”。", "int hp = 100;"),
        SymbolDictItem("==", "双等号（比较）", "问“两边一样吗？”", "用来判断两个值是否相等，结果只有 true(是) 或 false(否)。", "if (hp == 0)"),
        SymbolDictItem("!=", "不等于", "问“这两个不一样吗？”", "键盘没有 ≠ 键，用英文感叹号加等号表示不等于，结果是 true 或 false。", "if (pwd != 1234)"),
        SymbolDictItem("//", "单行注释", "贴在代码旁的便利贴", "给人看的备注，电脑运行代码时会直接忽略 // 后面的文字。", "// 这行让英雄向右走"),
        SymbolDictItem("System.out.println", "打印并换行", "让电脑大声说出这句话", "把括号里的内容显示在屏幕控制台中，并自动换行。", "System.out.println(\"你好\");"),
        SymbolDictItem("public", "公开", "大门敞开谁都能访问", "修饰类或方法，允许外部调用；一个文件里至多一个 public class。", "public class Main"),
        SymbolDictItem("class", "类", "造房子的设计图纸", "Java 一切代码都写在 class 里。类是图纸，new 出来的对象才是真房子。", "class Hero { }"),
        SymbolDictItem("static", "静态", "属于整个学校而非某个学生", "不创建对象也能直接调用。main 方法必须带 static 才能直接启动。", "public static void main"),
        SymbolDictItem("void", "空返回", "只干活不交回东西", "写在方法名前，表示这个方法执行完动作后不需要返回计算结果。", "void jump() {}"),
        SymbolDictItem("main", "主入口方法", "游乐园的检票正门", "运行 Java 程序时 JVM 永远从 main 方法里的第一行开始执行。", "main(String[] args)"),
        SymbolDictItem("int", "整数类型", "整数专用收纳盒", "只存整数。高频考点：两个整数相除 5 / 2 结果是 2（舍去小数）。", "int score = 95;"),
        SymbolDictItem("double / float", "小数类型", "小数专用收纳盒", "Java 小数默认是 double；要放进 float 盒必须在末尾加 f（3.14f）。", "float pi = 3.14f;"),
        SymbolDictItem("char / String", "字符 vs 字符串", "单字便利贴 vs 一句话纸条", "char 只能用单引号 'a' 装 1 个字；String 必须用双引号 \"你好\" 装文字。", "char c = 'A';"),
        SymbolDictItem("boolean", "布尔（开关）", "只有开/关两种状态的电灯", "专门存真假判断的结果，取值只能是 true 或 false。", "boolean hasKey = true;"),
        SymbolDictItem("true / false", "真 / 假", "裁判举的绿牌和红牌", "全小写拼写！if 与 while 括号里的条件算完只会变成 true 或 false。", "if (ok == true)"),
        SymbolDictItem("new", "新建对象", "按图纸盖出真房子", "每次执行 new 都会在堆内存里造出一个崭新的对象实例。", "new Warrior(\"亚瑟\")"),
        SymbolDictItem("if / else", "分支判断", "遇到岔路口二选一", "括号里条件为真就走 if 房间，为假就走 else 房间。", "if (a > 0) { } else { }"),
        SymbolDictItem("else if", "否则如果", "多岔路口的中间选项", "用来判断第二、第三种情况；从上往下依次检查，命中一条就不再往下走。", "else if (hp >= 30) { }"),
        SymbolDictItem("&& / || / !", "并且 / 或者 / 取反", "两个条件怎么组合", "&& 两边都 true 才算 true；|| 满足一个就算 true；! 把 true 和 false 对调。", "if (hasKey && hp > 0)"),
        SymbolDictItem("for", "计次循环", "闹钟设定“重复做 N 次”", "适合明确知道要重复几圈的场景：起点 → 门票检查 → 计圈加一。", "for (int i=0; i<3; i++)"),
        SymbolDictItem("while", "条件循环", "只要还饿就继续吃", "适合不知道几轮、只知道停止条件的场景，每次开跑前先检查括号里是否为 true。", "while (hp < 100) { }"),
        SymbolDictItem("i++", "自增 1", "计圈器往下跳一格", "等价于 i = i + 1，循环里最常用它来推进计数。", "i++; // 0→1→2"),
        SymbolDictItem("break", "跳出循环", "直接关掉电视不看了", "立刻终止整个 for / while 循环，不再执行后续轮次。", "if (bomb) break;"),
        SymbolDictItem("continue", "跳过本轮", "跳过这集片头继续看", "只跳过当前这一轮剩下的代码，立刻开始下一轮循环检查。", "if (bomb) continue;"),
        SymbolDictItem("return", "返回结果", "把算好的答案递回来", "结束当前方法，并把后面的值交回给调用它的人。", "return a + b;"),
        SymbolDictItem("extends / implements", "继承 / 实现", "拜师学艺 / 签职业合同", "extends 继承一个父类（单继承）；implements 实现一个或多个接口规范。", "class Dog extends Pet"),
        SymbolDictItem("try / catch", "异常捕获", "走钢丝下方的安全网", "把容易出错的代码放进 try，真出事时 catch 接住处理，程序不崩溃。", "try {} catch (Exception e) {}"),
    )

    val EXAM_PITFALLS: List<String> = listOf(
        "javac.exe 是编译器，java.exe 是解释执行器；编译生成 .class 字节码，运行不加 .class 后缀。",
        "一个 .java 源文件可以有多个类，但至多有一个 public class 且须与文件名同名。",
        "小数 3.14 默认 double（加 f/F 才是 float）；char 固定 2 字节且用单引号 'a'。",
        "int[] a, b[]; 表示 a 是一维数组、b 是二维数组；数组用 .length 属性，String 用 .length() 方法，ArrayList 用 .size() 方法。",
        "构造方法无返回类型（连 void 也不能写）；手写有参构造后，默认无参构造消失。",
        "final 类不能继承、final 方法不能重写、final 变量值不可改；abstract 方法不能用 final/private/static 修饰。",
        "String 不可变，== 比地址，equals() 比内容；StringBuffer/Builder 可变。",
        "new JTextField(8) 中 8 表示列宽；BorderLayout 分东南西北中五区；FlowLayout 是流式布局。",
    )
}
