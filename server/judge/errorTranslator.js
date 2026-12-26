/**
 * Translates common beginner JDK javac / runtime errors into friendly Chinese
 * diagnostics while preserving the raw English compiler output for learning.
 */

const RULES = [
  {
    re: /illegal character: '\\uff1b'|illegal character: '；'/,
    title: '混入了中文全角分号 ；',
    explanation: 'Java 只识别英文半角分号 ;，中文输入法敲出的 ； 会导致编译失败。',
    fixHint: '把报错位置的 ； 改成英文 ;（切换英文输入法）。',
  },
  {
    re: /illegal character: '\\uff08'|illegal character: '\\uff09'|illegal character: '（'|illegal character: '）'/,
    title: '混入了中文全角括号',
    explanation: 'Java 的小括号必须是英文半角 ()。',
    fixHint: '把 （ ） 替换为 ( )。',
  },
  {
    re: /illegal character: '\\u201c'|illegal character: '\\u201d'|illegal character: '“'|illegal character: '”'/,
    title: '混入了中文弯引号',
    explanation: '字符串必须用英文直双引号 "..."，字符必须用英文直单引号 \'a\'。',
    fixHint: '把 “ ” 替换为英文 " "。',
  },
  {
    re: /';' expected/,
    title: '语句末尾少了分号 ;',
    explanation: 'Java 中每条普通语句结束时都必须写一个英文分号 ;。',
    fixHint: '检查报错行或上一行末尾，补上 ;。',
  },
  {
    re: /reached end of file while parsing|'}' expected/,
    title: '大括号 { } 没有成对闭合',
    explanation: '某处开了 { 但忘了写对应的 }，导致编译器一直读到文件结尾。',
    fixHint: '检查类、方法、if/for 的大括号是否一一配对。',
  },
  {
    re: /is public, should be declared in a file named (\S+\.java)/,
    title: 'public 类名与文件名不一致',
    explanation: 'Java 规定：如果一个类被 public 修饰，文件名必须和类名完全一致（区分大小写）。',
    fixHint: '去掉非主类的 public 修饰符，或将类名改成与主类名相同。',
  },
  {
    re: /non-static (variable|method) (\S+) cannot be referenced from a static context/,
    title: '静态方法不能直接访问非静态成员',
    explanation: 'main 等 static 方法属于类本身，在没有创建对象时无法直接访问普通属性/方法。',
    fixHint: '先用 new 创建对象再调用，或给对应成员加上 static。',
  },
  {
    re: /package (\S+) does not exist/,
    title: '找不到包或类名拼写错误（常见：system 写成了小写）',
    explanation: 'Java 区分大小写。例如写成 system.out.println 时，编译器会误把小写 system 当成包名。',
    fixHint: '检查是否把 System 首字母写小写了，或者检查 import 的包名是否拼写正确。',
  },
  {
    re: /cannot find symbol/,
    title: '找不到符号（拼写错误 / 漏定义 / 漏 import）',
    explanation: '编译器不认识这个变量、方法或类名。常见原因：大小写拼错、没声明变量、忘了写 import。',
    fixHint: '核对 symbol 行的拼写与大小写（Java 区分大小写，如 String 首字母大写）。',
  },
  {
    re: /incompatible types/,
    title: '类型不匹配',
    explanation: '把一种类型的值直接赋给了不兼容的变量（例如把 double 3.14 赋给 float/int，或把 String 给 char）。',
    fixHint: 'float 常量加 f（3.14f），字符用单引号 \'a\'，必要时做强制类型转换。',
  },
  {
    re: /missing return statement/,
    title: '缺少 return 返回语句',
    explanation: '方法声明了非 void 的返回类型，但某条执行路径结束时没有 return 值。',
    fixHint: '确保 if/else 所有分支都有 return，或把返回类型改为 void。',
  },
  {
    re: /cannot assign a value to final variable/,
    title: '不能修改 final 常量',
    explanation: '被 final 修饰的变量一旦赋值就成为常量，不允许再次修改。',
    fixHint: '如果需要修改，请去掉 final，或新建另一个变量。',
  },
  {
    re: /cannot inherit from final/,
    title: '不能继承 final 类',
    explanation: '被 final 修饰的类不允许有子类（例如 String 类）。',
    fixHint: '去掉父类上的 final 修饰符。',
  },
  {
    re: /is abstract; cannot be instantiated/,
    title: '抽象类或接口不能直接 new 实例化',
    explanation: 'abstract class 和 interface 只是规范/蓝图，不能直接 new。',
    fixHint: '改用 new 它的具体子类或实现类（向上转型）。',
  },
  {
    re: /attempting to assign weaker access privileges/,
    title: '重写方法时缩小了访问权限',
    explanation: '子类重写父类/接口方法时，访问权限必须大于等于父类（接口方法默认 public）。',
    fixHint: '在子类实现的方法前加上 public。',
  },
  {
    re: /unclosed character literal/,
    title: '单引号字符写法错误',
    explanation: '单引号 \' \' 里只能放一个字符；放多个字符（字符串）必须用双引号 " "。',
    fixHint: '把 \'abc\' 改为 "abc"。',
  },
  {
    re: /unclosed string literal/,
    title: '字符串双引号没有闭合',
    explanation: '开头的 " 缺少对应的结束 "，或把中文引号混进来了。',
    fixHint: '补全末尾的英文双引号 "。',
  },
  {
    re: /NullPointerException/,
    title: '空指针异常（NullPointerException）',
    explanation: '某个对象引用当前为 null（没 new 初始化），却调用了它的方法或属性。',
    fixHint: '检查报错行里的对象变量，确保使用前已通过 new 正确赋值。',
  },
  {
    re: /ArrayIndexOutOfBoundsException/,
    title: '数组下标越界',
    explanation: '访问了不存在的数组下标。长度为 n 的数组合法下标只有 0 到 n-1。',
    fixHint: '把循环条件 i <= arr.length 改成 i < arr.length。',
  },
  {
    re: /ArithmeticException.*\/ by zero/,
    title: '除零异常（ArithmeticException）',
    explanation: '整数运算中除数变成了 0。',
    fixHint: '在做除法 / 或取余 % 前，先判断除数 != 0。',
  },
  {
    re: /InputMismatchException/,
    title: 'Scanner 输入类型不匹配',
    explanation: '期望读取数字（nextInt），但实际输入了非数字文本。',
    fixHint: '检查测试输入数据是否与 nextInt()/nextDouble() 匹配。',
  },
  {
    re: /ClassNotFoundException|NoClassDefFoundError/,
    title: '找不到指定的类',
    explanation: '类名拼写不对，或者运行目录/classpath 缺少对应类文件。',
    fixHint: '检查 mainClass 类名拼写与大小写是否一致。',
  },
  {
    re: /variable .* might not have been initialized/,
    title: '局部变量未初始化就使用',
    explanation: 'Java 的局部变量不会自动赋默认值，读取前必须先赋值。',
    fixHint: '在声明时赋初值，例如 int sum = 0;。',
  },
  {
    re: /unreported exception .* must be caught or declared to be thrown/,
    title: '受检异常未处理',
    explanation: '调用了可能抛出受检异常（如 IOException / SQLException）的方法，必须捕获或声明抛出。',
    fixHint: '用 try { ... } catch (Exception e) { ... } 包裹，或在方法后加 throws Exception。',
  },
]

function translateError(rawOutput, lineOffset = 0) {
  const raw = String(rawOutput || '').trim()
  if (!raw) return null

  const lineMatch = raw.match(/\.java:(\d+):/)
  const parsedLine = lineMatch ? Math.max(1, parseInt(lineMatch[1], 10) - lineOffset) : null

  for (const rule of RULES) {
    if (rule.re.test(raw)) {
      return {
        raw,
        line: parsedLine,
        title: rule.title,
        explanation: rule.explanation,
        fixHint: rule.fixHint,
      }
    }
  }

  return {
    raw,
    line: parsedLine,
    title: '编译或运行出现错误',
    explanation: '暂未命中常见新手规则，请先查看下方原始英文报错及报错行号定位问题。',
    fixHint: '可以先阅读第一行 error: 后的关键词，以及箭头 ^ 指向的具体符号。',
  }
}

module.exports = { translateError }
