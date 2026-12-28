/**
 * Analyzes why a user's selected wrong option is incorrect, contrasting it
 * directly against Java rules, the option text, and the question's right answer.
 */

function stripQuotes(s) {
  return String(s || '').trim()
}

function detectJavaTrapReason(wrongText, rightText, stem) {
  const w = stripQuotes(wrongText)
  const r = stripQuotes(rightText)
  const wl = w.toLowerCase()
  const rl = r.toLowerCase()
  const sl = String(stem || '').toLowerCase()

  // Boolean string literal trap: boolean b1="true";
  if (/boolean\s+\w+\s*=\s*["']/.test(w)) {
    return '给 boolean 赋值时不能加引号（`"true"` 是 String 字符串，不是布尔值 `true`）。'
  }
  // float missing f/F suffix
  if (/float\s+\w+\s*=\s*\d+\.\d+(?![fFdD])/.test(w)) {
    return 'Java 里小数默认是 `double`（8 字节），直接塞给 `float`（4 字节）会报精度丢失，必须在末尾加 `f` 或 `F`。'
  }
  // byte / short overflow literal
  const byteMatch = w.match(/byte\s+\w+\s*=\s*(-?\d+)/)
  if (byteMatch) {
    const n = Number(byteMatch[1])
    if (n < -128 || n > 127) {
      return `\`byte\` 的取值范围只有 \`-128 ~ 127\`，\`${n}\` 已经溢出越界了。`
    }
  }
  const shortMatch = w.match(/short\s+\w+\s*=\s*(-?\d+)/)
  if (shortMatch) {
    const n = Number(shortMatch[1])
    if (n < -32768 || n > 32767) {
      return `\`short\` 的取值范围是 \`-32768 ~ 32767\`，\`${n}\` 已经溢出越界了。`
    }
  }
  // char using double quotes
  if (/char\s+\w+\s*=\s*["“”][^"“”]*["“”]/.test(w)) {
    return '`char` 只能装单个字符且必须用单引号 `\'a\'`，双引号 `"a"` 代表 `String` 字符串。'
  }
  // abstract class modifier order or body trap
  if (wl.includes('class abstract')) {
    return '修饰符 `abstract` 必须写在 `class` 前面（正确写法是 `abstract class`）。'
  }
  if (wl.includes('abstract') && !wl.includes('class') && (rl.includes('abstract class') || sl.includes('抽象类'))) {
    return '定义抽象类时不能省略关键字 `class`，必须写成 `abstract class 类名`。'
  }
  if (wl.includes('abstract') && /\{[^}]*system\.out|\{\s*\}/.test(wl) && rl.includes('();')) {
    return '抽象方法只声明签名、没有方法体 `{}`，应该直接以分号 `;` 结尾。'
  }
  // Class vs object reversal
  if (w.includes('对象是类的抽象')) {
    return '方向说反啦！“类”才是抽象模板（月饼模具），“对象”是照着类造出来的具体实例。'
  }
  if (w.includes('类是对象的具体实例')) {
    return '把“类”和“对象”说反了：对象才是类的具体实例，类只是定义结构与行为的模板。'
  }
  if (w.includes('对象是类的子类')) {
    return '“子类”是类与类之间的继承关系（`extends`），对象是类的实例，不是子类。'
  }
  // javac vs java / .class suffix
  if (wl.includes('javac') && (w.includes('运行') || w.includes('解释') || w.includes('执行'))) {
    return '`javac.exe` 只负责把 `.java` 编译成 `.class` 字节码，真正运行程序的是 `java.exe`。'
  }
  if (wl.includes('.class') && (sl.includes('运行') || sl.includes('命令') || w.includes('java '))) {
    return '用 `java 类名` 运行字节码时绝对不能带 `.class` 后缀，否则 JVM 会找不到类。'
  }
  // public class count
  if (w.includes('多个public') || w.includes('两个public') || w.includes('任意多个public')) {
    return '一个 `.java` 源文件可以写多个类，但**至多只能有一个** `public class`，且必须与文件名同名。'
  }
  // == vs equals
  if (w.includes('==') && r.toLowerCase().includes('equals')) {
    return '`==` 比较的是对象在内存中的地址（是不是同一个东西），比较字符串内容要改用 `equals()`。'
  }
  // length vs length() vs size()
  if (w.includes('.length()') && (rl.includes('.length') && !rl.includes('.length()'))) {
    return '数组取长度用的是属性 `.length`（不带括号），`.length()` 是 `String` 的方法。'
  }
  if (w.includes('.size()') && sl.includes('数组')) {
    return '`.size()` 是集合（如 `ArrayList`）的方法，普通数组取长度要用 `.length` 属性。'
  }
  // Constructor return type
  if (/void\s+[A-Z]\w*\s*\(/.test(w) && (sl.includes('构造') || sl.includes('constructor'))) {
    return '构造方法**没有任何返回类型**，连 `void` 都不能写；一旦写了 `void` 就变成普通方法了。'
  }
  // final / static / private with abstract
  if (/(final|private|static).+abstract|abstract.+(final|private|static)/.test(wl)) {
    return '抽象方法天生要被子类重写，所以不能和 `final`、`private` 或 `static` 一起修饰。'
  }
  // BorderLayout / FlowLayout
  if (w.includes('FlowLayout') && r.includes('BorderLayout')) {
    return '`FlowLayout` 是按顺序排队的流式布局；分“东西南北中”五区的是 `BorderLayout`。'
  }
  if (w.includes('BorderLayout') && r.includes('FlowLayout')) {
    return '`BorderLayout` 是五区边界布局；从左到右排成一行的流式布局是 `FlowLayout`。'
  }
  // String immutability
  if (sl.includes('string') && (w.includes('可变') && !w.includes('不可变')) && r.includes('不可变')) {
    return '`String` 对象创建后内容不可变（每次拼接都会产生新对象）；可变的是 `StringBuffer` / `StringBuilder`。'
  }
  // Loop / exception / keyword traps
  if (w.includes('continue') && r.includes('break')) {
    return '`continue` 只是跳过本次循环的剩余语句，继续下一次；直接结束整个循环的是 `break`。'
  }
  if (w.includes('break') && r.includes('continue')) {
    return '`break` 会立刻跳出整个循环；只跳过当前这一次迭代要用 `continue`。'
  }
  if (w.includes('throw ') && r.includes('throws')) {
    return '`throw` 写在方法体里“抛出一个异常对象”，方法头声明可能抛出的异常类型要用 `throws`。'
  }
  if (w.includes('throws') && r.includes('throw ') && !r.includes('throws')) {
    return '`throws` 只能写在方法签名末尾声明异常类型，真正抛出异常实例对象要用 `throw`。'
  }
  if (w.includes('implements') && r.includes('extends')) {
    return '类继承类、接口继承接口要用 `extends`；`implements` 是类“实现”接口时用的。'
  }
  if (w.includes('extends') && r.includes('implements')) {
    return '类实现接口必须使用 `implements`，`extends` 用于类继承父类或接口继承父接口。'
  }
  if (w.includes('重载') && r.includes('重写')) {
    return '别混淆啦！“重载（Overload）”是同类里同名不同参；“重写（Override）”才是子类覆盖父类同名同参方法。'
  }
  if (w.includes('重写') && r.includes('重载')) {
    return '“重写（Override）”要求父子类之间方法签名完全一致；同名不同参的是“重载（Overload）”。'
  }
  if (w.includes('接口') && w.includes('new ') && sl.includes('接口')) {
    return '接口没有具体实现也没有构造方法，不能直接 `new 接口名()` 实例化。'
  }
  if (w.includes('字节流') && r.includes('字符流')) {
    return '按字符（文本）读写用字符流（`Reader`/`Writer`），字节流（`InputStream`/`OutputStream`）更适合图片等二进制数据。'
  }
  if (w.includes('字符流') && r.includes('字节流')) {
    return '二进制文件（图片、视频等）应使用字节流（`InputStream`/`OutputStream`），字符流按编码解析文本会损坏数据。'
  }
  return null
}

/**
 * Build a concise, vivid wrong-option diagnostic explaining why `userAnswer` is incorrect.
 */
function explainWrongChoice(q, userAnswer) {
  if (!q) return ''
  const type = q.type
  const rawUser = String(userAnswer ?? '').trim()

  if (type === 'tf') {
    if (typeof q.wrongReason === 'string' && q.wrongReason.trim()) {
      return q.wrongReason.trim()
    }
    const expectedBool = Boolean(q.answer)
    const userLabel = rawUser === 'true' ? '正确 (√)' : (rawUser === 'false' ? '错误 (×)' : rawUser)
    const rightLabel = expectedBool ? '正确 (√)' : '错误 (×)'
    return `你判断为「${userLabel}」，但题干说法实际上是「${rightLabel}」——注意对照下面的本题解析检查题干里的关键词或边界条件是否偷换了概念。`
  }

  if (type === 'mcq' && Array.isArray(q.options) && q.options.length > 0) {
    const userKey = rawUser.toUpperCase()
    const rightKey = String(q.answer ?? '').trim().toUpperCase()
    const wrongOpt = q.options.find(o => String(o.key).toUpperCase() === userKey)
    const rightOpt = q.options.find(o => String(o.key).toUpperCase() === rightKey)
    if (!wrongOpt || userKey === rightKey) return ''

    if (q.wrongReasons && typeof q.wrongReasons === 'object') {
      const authored = q.wrongReasons[userKey]
      if (typeof authored === 'string' && authored.trim()) {
        return authored.trim()
      }
    }

    const specific = detectJavaTrapReason(wrongOpt.text, rightOpt?.text || '', q.stem)
    if (specific) {
      return `你选的「${wrongOpt.key} · ${wrongOpt.text}」不对：${specific}`
    }
    if (rightOpt) {
      return `你选的「${wrongOpt.key} · ${wrongOpt.text}」不符合本题要求；正确选项是「${rightOpt.key} · ${rightOpt.text}」。对比两者差异，并结合下方解析确认错在哪个规则或细节。`
    }
    return `你选的「${wrongOpt.key} · ${wrongOpt.text}」不符合 Java 语法或题意规则，正确选项是 ${rightKey}。`
  }

  if (type === 'bug_hunt' && Array.isArray(q.options) && q.options.length > 0) {
    const userKey = rawUser.toUpperCase()
    const rightKey = String(q.answer ?? '').trim().toUpperCase()
    const wrongOpt = q.options.find(o => String(o.key).toUpperCase() === userKey)
    const rightOpt = q.options.find(o => String(o.key).toUpperCase() === rightKey)
    if (!wrongOpt || userKey === rightKey) return ''
    return `你标记的「${wrongOpt.key} · ${wrongOpt.text}」并不是本题的报错点（该行本身写法符合语法/题意）；真正的错误在「${rightOpt ? `${rightOpt.key} · ${rightOpt.text}` : rightKey}」，对照下方代码截图和解析即可定位原因。`
  }

  if (type === 'fill' || type === 'code_trace') {
    const expected = String(q.answer ?? '').trim()
    if (!rawUser) {
      return `本题还没有填写内容就提交了，正确答案是 \`${expected}\`。`
    }
    if (rawUser.toLowerCase() === expected.toLowerCase()) {
      return `你的拼写「${rawUser}」非常接近，但 Java **严格区分大小写**，正确写法必须是 \`${expected}\`。`
    }
    return `你填的「${rawUser}」与标准答案「${expected}」不一致——重点检查大小写、符号（如英文分号/引号）或程序执行中的变量变化。`
  }

  return ''
}

module.exports = { explainWrongChoice }
