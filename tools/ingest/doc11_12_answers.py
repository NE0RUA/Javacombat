"""Curated, verified answers & explanations for 11.doc and 12.doc.

11.doc and 12.doc are traditional exam papers without inline answer keys.
Every item below is manually verified against Java SE specification and the
exact question text extracted from those two papers.
"""

DOC11_ANSWERS = {
    "mcq": [
        ("B", "javac 编译 .java 源文件后生成字节码文件，扩展名为 .class。"),
        ("A", "运算顺序：++x 先变为 2；z-- 先参与运算取 3（之后变 2）；整数除法 3 / 2 = 1；y += 1 即 2 + 1 = 3。"),
        ("B", "Java 的 char 使用 UTF-16 Unicode 编码，每个字符占 2 个字节 = 16 个比特位。"),
        ("D", "main 方法签名是 public static void main(String[] args)，返回类型为 void。"),
        ("A", "TRUE 大写不是关键字（true 是布尔字面量）；const、super、void 都是 Java 关键字/保留字。"),
        ("C", "Java 是面向对象的编程语言，不是面向过程的编程语言。"),
        ("A", "Java 所有方法（含 main）都必须写在类体内；一个源文件至多一个 public 类且须与文件名一致；方法体必须用 {}。"),
        ("B", "定义类的关键字是全小写的 class（Java 区分大小写，Public 错误）。"),
        ("A", "构造方法名必须与类名完全相同，没有返回类型（连 void 也不能写），通过 new 自动调用。"),
        ("C", "输入/输出流类位于 java.io 包（注意包名全小写 java.io.*，原题卷面印刷为 Java.io.*）。"),
    ],
    "fill": [
        (["super"], "this 指向当前对象，super 指向当前对象的直接父类。"),
        (["JVM", "Java虚拟机", "虚拟机"], "Java 源程序编译成字节码 .class，由各平台对应的 JVM 解释执行实现跨平台。"),
        (["多", "多个", "1或多个", "任意多"], "一个 try 块后可以跟多个 catch 块，按子类到父类顺序捕获不同异常。"),
        (["new"], "Java 使用 new 运算符在堆内存中创建对象实例。"),
        (["字符"], "按处理数据单位不同，Java 流分为字节流（InputStream/OutputStream）和字符流（Reader/Writer）。"),
        (["where", "WHERE"], "SQL 的 SELECT 查询中使用 WHERE 子句指定筛选条件。"),
        (["强制转换", "强制类型转换", "显式转换"], "数据类型转换分为自动（隐式）类型转换和强制（显式）类型转换。"),
        (["重载", "方法重载"], "同一类中方法名相同、参数列表不同（个数/类型/顺序）称为方法重载（Overload）。"),
        (["运行时异常", "RuntimeException", "受检异常", "非运行时异常", "编译时异常", "IOException", "NullPointerException"], "Exception 分为 RuntimeException（如算术异常、空指针）与受检异常（如 IOException），常见填法为运行时异常/IOException/空指针异常。"),
        (["final", "private"], "抽象方法需要被子类重写实现，不能用 final、private 或 static 修饰。"),
    ],
    "tf": [
        (False, "Java 使用 new 创建对象，但没有 free 关键字，垃圾回收由 GC 自动完成。"),
        (False, "Java 定义常量用 final，不是 const（const 是未使用保留字）。"),
        (False, "一个 try 块可以对应多个 catch 块，也可以直接跟 finally 块。"),
        (True, "Applet 继承自 java.awt.Panel，早期可嵌入浏览器运行（新版 JDK 已废弃但教材原题判对）。"),
        (True, "Thread.run() 默认空实现；通常通过继承 Thread 重写 run() 或实现 Runnable 接口定义线程任务。"),
        (False, "Java 跨平台的核心保证之一就是基本类型长度固定，char 固定占 2 字节（16 位）。"),
        (False, "鼠标移动/拖动事件由 MouseMotionListener 处理，滚轮事件由 MouseWheelListener 处理，并非全由 MouseListener 处理。"),
        (True, "数组下标从 0 开始，索引可以是整型字面量或整型表达式。"),
        (True, "子类对象可直接赋值给父类引用，这是合法的向上转型（多态基础）。"),
        (True, "若类中未显式定义任何构造方法，编译器会自动提供一个无参且方法体为空的默认构造方法。"),
    ],
    "short_answer": [
        {
            "keywords": ["面向对象", "跨平台", "健壮", "安全", "多线程"],
            "model": "Java 的主要特点：① 简单易学；② 面向对象（封装、继承、多态）；③ 平台无关/跨平台（字节码 + JVM）；④ 健壮性与安全性（自动垃圾回收、异常处理、强类型检查）；⑤ 支持多线程与网络/分布式编程。",
        },
        {
            "keywords": ["副本", "地址", "基本数据类型", "引用类型", "改变"],
            "model": "区别：① 值传递（基本数据类型）：传递的是变量值的副本，方法内修改形参不会影响原实参；② 引用传递（数组、对象等引用类型）：传递的是对象在堆内存中的地址引用（本质仍是地址值的拷贝），通过该引用修改对象属性会影响原对象。",
        },
    ],
}

DOC12_ANSWERS = {
    "mcq": [
        ("A", "Java 由 Sun Microsystems 公司于 1995 年发布（后被 Oracle 收购）。"),
        ("A", "Java 源文件后缀为 .java，编译后的字节码文件后缀为 .class。"),
        ("A", "new JTextField(8) 中的 8 表示文本框的列宽（近似可显示 8 个字符宽度）。"),
        ("A", "入口 main 方法必须为 public static void main(String[] args)。"),
        ("B", "定义类必须使用 class 关键字。"),
        ("C", "定义接口必须使用 interface 关键字。"),
        ("B", "Swing/AWT 中设置组件大小的方法是 setSize(width, height)。"),
        ("C", "MouseEvent 表示鼠标事件类（KeyEvent 键盘，WindowEvent 窗口）。"),
        ("C", "创建输入/输出流对象需导入 java.io.*。"),
        ("A", "一个程序可以包含多个源文件；一个源文件可以有多个类，但至多一个 public 类。"),
    ],
    "fill": [
        ([".class", "class"], "编译 .java 源文件生成的字节码文件扩展名为 .class。"),
        (["JVM", "Java虚拟机", "虚拟机"], "通过编译生成统一字节码，由不同操作系统的 JVM 分别解释执行实现跨平台。"),
        (["多", "多个", "1或多个", "任意多"], "一个 try 块后可以跟多个 catch 块处理不同类型的异常。"),
        (["new"], "使用 new 运算符实例化类对象。"),
        (["字符"], "按处理数据单位不同，Java 流分为字节流（InputStream/OutputStream）和字符流（Reader/Writer）。"),
        (["where", "WHERE"], "SQL 的 SELECT 查询中使用 WHERE 子句指定筛选条件。"),
        (["强制转换", "强制类型转换", "显式转换"], "类型转换分为自动类型转换和强制类型转换两种。"),
        (["重载", "方法重载"], "同一类中方法名相同、参数列表不同称为方法重载（Overload）。"),
        (["this"], "this 指向当前对象，super 指向当前对象的直接父类。"),
        (["final", "private"], "抽象方法必须由子类重写，不能被 final、private 或 static 修饰。"),
    ],
    "tf": [
        (True, "独立运行的 Java Application 需包含 main 方法作为程序执行入口。"),
        (False, "Java 严格区分大小写，num 和 Num 是两个不同的标识符。"),
        (True, "switch 语句中的 default 分支是可选的。"),
        (False, "浮点字面量默认是 double 类型；写成 87.363f/F 才是 float。"),
        (False, "构造方法不允许有任何返回值类型声明，连 void 也不能写。"),
        (False, "未显式写 extends 的类，其默认直接父类是 java.lang.Object。"),
        (True, "抽象方法没有方法体（以分号结尾），且只能声明在抽象类或接口中。"),
        (False, "public 类中的成员仍可自由使用 private/默认/protected/public 访问修饰符。"),
        (True, "Java 中使用 new 关键字创建新的类对象。"),
        (False, "t 有 2 行 3 列：t.length 等于 2（行数），t[0].length 等于 3（第一行列数）。"),
    ],
    "short_answer": [
        {
            "keywords": ["封装", "继承", "多态", "抽象"],
            "model": "面向对象的三大核心特征是：封装（隐藏内部细节、通过公共方法受控访问）、继承（子类复用并扩展父类属性与方法）、多态（同一父类/接口引用指向不同子类对象时呈现不同行为）。（部分教材同时列出“抽象”作为第四特征。）",
        },
        {
            "keywords": ["不可变", "可变", "线程安全", "同步", "效率", "性能"],
            "model": "① 可变性：String 是不可变字符序列，每次拼接/修改都会创建新对象；StringBuffer 是可变字符序列，在原对象上修改。② 线程安全：StringBuffer 方法带 synchronized，线程安全（比 StringBuilder 略慢）；频繁拼接字符串时优先使用 StringBuffer 或 StringBuilder。",
        },
    ],
}
