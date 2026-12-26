export interface TutorialStep {
  id: number
  title: string
}

export interface WarmupCard {
  id: string
  icon: string
  cn: string
  java: string
  note: string
}

export interface SymbolCard {
  good: string
  bad: string
  name: string
  analog: string
  tip: string
  example: string
  snippetPrefix: string
  snippetSuffix: string
  goodFirst: boolean
}

export type VocabCategory = 'gate' | 'data' | 'branch' | 'loop'

export interface VocabCard {
  id: string
  word: string
  category: VocabCategory
  catLabel: string
  phonetic: string
  meaning: string
  distractors: [string, string]
  metaphor: string
  code: string
  explain: string
  accent: string
}

export interface HelloToken {
  text: string
  desc: string
  color: string
}

export interface HelloChip {
  id: string
  text: string
  cnTag: string
  color: string
  desc: string
  intro: string
  role: string
  usage: string
}

export interface HelloSlot {
  id: number
  expectedId: string
  placeholder: string
  hint: string
}

export type VarBoxId = 'int' | 'double' | 'char' | 'String' | 'boolean'

export interface VarBoxDef {
  id: VarBoxId
  label: string
  short: string
  desc: string
  color: string
  initValue: string
}

export interface VarDragItem {
  id: string
  code: string
  hintTag: string
  target: VarBoxId
  displayVal?: string
  okMsg: string
}

export interface ForPartDef {
  id: 'init' | 'cond' | 'step'
  code: string
  badge: string
  meaning: string
  detail: string
  freq: string
  color: string
}

export interface GradQuizItem {
  id: number
  question: string
  code?: string
  options: { label: string; ok: boolean; hint: string }[]
  okMsg: string
}

export const TUTORIAL_STEPS: TutorialStep[] = [
  { id: 1, title: '编程与电脑' },
  { id: 2, title: '单词与符号' },
  { id: 3, title: '拼出第一句' },
  { id: 4, title: '手把手 2D' },
  { id: 5, title: '变量收纳盒' },
  { id: 6, title: 'if / else 判断' },
  { id: 7, title: 'for / while 循环' },
  { id: 8, title: '实战小测毕业' },
]

export const WARMUP_CARDS: WarmupCard[] = [
  {
    id: 'say',
    icon: '💬',
    cn: '“在屏幕上喊一句：你好！”',
    java: 'System.out.println("你好！");',
    note: '就像给机器人递一张写着台词的纸条，双引号里面写什么，屏幕就显示什么。',
  },
  {
    id: 'move',
    icon: '🏃',
    cn: '“英雄向右走一步！”',
    java: 'hero.moveRight();',
    note: '万能顺序：谁（hero）+ 的（.）+ 动作（moveRight）+ 英文分号收尾（;）。',
  },
  {
    id: 'loop',
    icon: '🔁',
    cn: '“同样的动作重复做 3 次！”',
    java: 'for (int i = 0; i < 3; i++) { ... }',
    note: '不用傻傻复制粘贴 3 遍，交给循环闹钟自动帮你数圈并重复执行。',
  },
]

export const SYMBOL_CARDS: SymbolCard[] = [
  {
    good: ';',
    bad: '；',
    name: '分号（一句话说完）',
    analog: '就像中文里的句号“。”',
    tip: '每条普通命令末尾必须加英文分号 ;，漏写或写成中文 ； 必报错！',
    example: 'hero.moveRight();',
    snippetPrefix: 'hero.moveRight()',
    snippetSuffix: '',
    goodFirst: true,
  },
  {
    good: '" "',
    bad: '“ ”',
    name: '双引号（装一串文字）',
    analog: '透明文字袋，装一句话',
    tip: 'String 字符串必须用英文直双引号 "" 包起来，中文弯引号电脑不认识。',
    example: 'String name = "亚瑟";',
    snippetPrefix: 'String name = ',
    snippetSuffix: '; // 装进文字 亚瑟',
    goodFirst: false,
  },
  {
    good: "' '",
    bad: '‘ ’',
    name: '单引号（装单个字符）',
    analog: '迷你邮票，只能贴 1 个字',
    tip: 'char 字符只能用英文单引号且里面只能放 1 个字符。',
    example: "char grade = 'A';",
    snippetPrefix: 'char grade = ',
    snippetSuffix: '; // 装进单个字母 A',
    goodFirst: true,
  },
  {
    good: '( )',
    bad: '（ ）',
    name: '小括号（放条件/材料）',
    analog: '命令后面的小口袋',
    tip: '条件和参数都放小括号里；动作没有材料也要保留一对空括号 ()。',
    example: 'if (hp > 50)',
    snippetPrefix: 'if ',
    snippetSuffix: ' { hero.attack(); }',
    goodFirst: false,
  },
  {
    good: '{ }',
    bad: '｛ ｝',
    name: '大括号（圈起一个房间）',
    analog: '左右两扇成对的门',
    tip: '永远成对出现！把属于同一个类、方法、if 或循环的代码关在同一间房里。',
    example: 'if (ok) { hero.jump(); }',
    snippetPrefix: 'if (ok) ',
    snippetSuffix: ' // 把动作关在房间里',
    goodFirst: true,
  },
  {
    good: '.',
    bad: '。',
    name: '英文点号（表示“的”）',
    analog: '中文里的“的”字',
    tip: '左边是主角，右边是它的本领：hero.attack() = 英雄的攻击。',
    example: 'hero.collectGem();',
    snippetPrefix: 'hero',
    snippetSuffix: 'collectGem();',
    goodFirst: false,
  },
  {
    good: '=',
    bad: '＝',
    name: '单等号（装进去）',
    analog: '往盒子里塞东西的箭头 ←',
    tip: '不是数学“等于”！而是把右边的东西放进左边的变量盒子里。',
    example: 'int hp = 100;',
    snippetPrefix: 'int hp ',
    snippetSuffix: ' 100;',
    goodFirst: true,
  },
  {
    good: '==',
    bad: '=',
    name: '双等号（问一样吗）',
    analog: '拿着两张卡片比对一模一样',
    tip: '在 if 条件里判断是否相等，必须连写两个等号 ==！',
    example: 'if (hp == 0)',
    snippetPrefix: 'if (hp ',
    snippetSuffix: ' 0) { lose(); }',
    goodFirst: false,
  },
  {
    good: '!=',
    bad: '≠',
    name: '感叹号加等号（不相等）',
    analog: '问“这两个不一样吗？”',
    tip: '键盘上没有 ≠ 键，在 Java 里用英文 ! 和 = 拼在一起表示“不等于”。',
    example: 'if (pwd != 1234)',
    snippetPrefix: 'if (pwd ',
    snippetSuffix: ' 1234) { deny(); }',
    goodFirst: true,
  },
  {
    good: '//',
    bad: '、、',
    name: '双斜杠（给人看的便签）',
    analog: '贴在代码旁的便利贴',
    tip: '电脑会直接忽略 // 后面的文字，专门用来给自己写中文备注。',
    example: '// 这行让英雄向右走',
    snippetPrefix: '',
    snippetSuffix: ' 这行让英雄向右走',
    goodFirst: false,
  },
]

export const VOCAB_CATEGORIES: { id: 'all' | VocabCategory; label: string }[] = [
  { id: 'all', label: '全部 (16)' },
  { id: 'gate', label: '🏠 门牌结构' },
  { id: 'data', label: '📦 数据盒子' },
  { id: 'branch', label: '🔀 岔路判断' },
  { id: 'loop', label: '🔁 重复循环' },
]

export const VOCAB_CARDS: VocabCard[] = [
  // Gate / structure (5)
  {
    id: 'public',
    word: 'public',
    category: 'gate',
    catLabel: '门牌结构',
    phonetic: '读作：帕布利克',
    meaning: '公开的、大家都能看的',
    distractors: ['偷偷藏起来的', '把代码删掉'],
    metaphor: '像商店写着“欢迎光临”，大门敞开，电脑运行程序时能进来找你的代码。',
    code: 'public class HelloJava',
    explain: '把 HelloJava 这个类设为公开，允许外部运行它。',
    accent: '#38bdf8',
  },
  {
    id: 'class',
    word: 'class',
    category: 'gate',
    catLabel: '门牌结构',
    phonetic: '读作：克拉丝',
    meaning: '类（图纸 / 房子）',
    distractors: ['关闭窗口', '让角色睡觉'],
    metaphor: 'Java 规定：任何代码都不能露宿街头，必须住进一栋叫 class 的房子里。',
    code: 'public class Hero { }',
    explain: '定义一栋叫 Hero 的房子，大括号里放英雄的本领。',
    accent: '#38bdf8',
  },
  {
    id: 'static',
    word: 'static',
    category: 'gate',
    catLabel: '门牌结构',
    phonetic: '读作：斯塔提克',
    meaning: '静态的（不用造对象就能用）',
    distractors: ['随机乱跑', '加快跑步速度'],
    metaphor: '像学校的广播喇叭，不用等某个同学出现，开机就能直接响起来。',
    code: 'public static void main',
    explain: '让程序刚启动、还没造任何英雄时就能直接跑 main 入口。',
    accent: '#a855f7',
  },
  {
    id: 'void',
    word: 'void',
    category: 'gate',
    catLabel: '门牌结构',
    phonetic: '读作：沃伊德',
    meaning: '空的、没有返回值',
    distractors: ['充满魔法能量', '必须返回整数'],
    metaphor: '像叫快递员“把信扔进信箱”，他干完活直接走，不需要带东西回来给你。',
    code: 'void jump() { ... }',
    explain: '告诉电脑：jump() 只负责跳一下，干完活不交回数字或文字。',
    accent: '#a855f7',
  },
  {
    id: 'main',
    word: 'main',
    category: 'gate',
    catLabel: '门牌结构',
    phonetic: '读作：梅恩',
    meaning: '主要的、正门入口',
    distractors: ['最后一句话', '保存文件按钮'],
    metaphor: '游乐园的检票正门——无论你写了多少行代码，电脑永远从 main 的第一行开跑。',
    code: 'public static void main(String[] args)',
    explain: '每个能独立运行的 Java 程序都离不开这个标准“正门”。',
    accent: '#34d399',
  },

  // Data boxes (5)
  {
    id: 'int',
    word: 'int',
    category: 'data',
    catLabel: '数据盒子',
    phonetic: '读作：音特',
    meaning: '整数（integer 的缩写）',
    distractors: ['带小数点的数', '一整段中文'],
    metaphor: '只能装整数的收纳盒：1、0、-5、100 可以，带小数点的会被弹出来。',
    code: 'int hp = 100;',
    explain: '准备一个叫 hp 的整数盒子，里面装进 100。',
    accent: '#38bdf8',
  },
  {
    id: 'double',
    word: 'double',
    category: 'data',
    catLabel: '数据盒子',
    phonetic: '读作：达波',
    meaning: '双精度小数',
    distractors: ['只能装 0 或 1', '把血量翻两倍'],
    metaphor: '比整数盒更细腻的量杯，可以稳稳装下 3.14、99.5 这种带小数点的数。',
    code: 'double price = 9.9;',
    explain: '准备一个叫 price 的小数盒子，装进 9.9。',
    accent: '#f59e0b',
  },
  {
    id: 'boolean',
    word: 'boolean',
    category: 'data',
    catLabel: '数据盒子',
    phonetic: '读作：布尔连',
    meaning: '布尔值（是或否的开关）',
    distractors: ['存放长篇文章', '画一个圆形'],
    metaphor: '家里的电灯开关：永远只有两种状态——亮（true）或灭（false）。',
    code: 'boolean hasKey = true;',
    explain: '准备一个开关变量 hasKey，现在处于“有钥匙（true）”状态。',
    accent: '#fb7185',
  },
  {
    id: 'true_false',
    word: 'true / false',
    category: 'data',
    catLabel: '数据盒子',
    phonetic: '读作：处 / 福斯',
    meaning: '真（是）/ 假（否）',
    distractors: ['大 / 小', '开始 / 暂停'],
    metaphor: '裁判举起的小牌子：绿牌 true 代表“成立！”，红牌 false 代表“不成立！”。',
    code: 'if (hasKey == true)',
    explain: '条件判断的结果永远只可能是 true 或 false（全小写）。',
    accent: '#fb7185',
  },
  {
    id: 'String',
    word: 'String',
    category: 'data',
    catLabel: '数据盒子',
    phonetic: '读作：斯追英（S 要大写）',
    meaning: '字符串（一串文字）',
    distractors: ['只能装单个数字', '弹吉他的一根弦'],
    metaphor: '把很多个字用线穿起来的一串珠子，记得外面一定要套英文双引号 ""。',
    code: 'String msg = "你好！";',
    explain: '准备一个文字盒子 msg，装进双引号里的一句话。',
    accent: '#c084fc',
  },

  // Branch / decision (3)
  {
    id: 'if',
    word: 'if',
    category: 'branch',
    catLabel: '岔路判断',
    phonetic: '读作：一夫',
    meaning: '如果',
    distractors: ['重复十遍', '立刻退出'],
    metaphor: '像出门前看天气：“如果”下雨了，就带伞！括号里是问题，大括号里是要做的事。',
    code: 'if (rain) { takeUmbrella(); }',
    explain: '只有当 rain 是 true 时，才会执行大括号里的带伞动作。',
    accent: '#fbbf24',
  },
  {
    id: 'else',
    word: 'else',
    category: 'branch',
    catLabel: '岔路判断',
    phonetic: '读作：艾尔斯',
    meaning: '否则、要不然',
    distractors: ['再做一次', '打印到屏幕'],
    metaphor: '承接上面的 if：如果没下雨，“否则”就戴墨镜！前面条件都不满足时走这条保底路。',
    code: 'else { walk(); }',
    explain: '当上面的 if 条件是 false 时，自动改走 else 房间。',
    accent: '#34d399',
  },
  {
    id: 'return',
    word: 'return',
    category: 'branch',
    catLabel: '岔路判断',
    phonetic: '读作：瑞特恩',
    meaning: '返回、交回结果',
    distractors: ['向右转弯', '重新开机'],
    metaphor: '你让朋友帮忙算“1+1”，他跑完算完喊一声“return 2！”把答案递回你手上。',
    code: 'return a + b;',
    explain: '立刻结束当前方法，并把 a + b 的结果交回去。',
    accent: '#60a5fa',
  },

  // Loop (3)
  {
    id: 'for',
    word: 'for',
    category: 'loop',
    catLabel: '重复循环',
    phonetic: '读作：福尔',
    meaning: '计次循环（为了…跑 N 圈）',
    distractors: ['向前走四步', '定义一个小数'],
    metaphor: '操场跑圈打卡机：提前说好“从第 0 圈开始，没满 3 圈就继续跑，每跑完一圈加 1”。',
    code: 'for (int i = 0; i < 3; i++)',
    explain: '最适合“明确知道要重复做几次”的场景，会整齐执行 3 次。',
    accent: '#38bdf8',
  },
  {
    id: 'while',
    word: 'while',
    category: 'loop',
    catLabel: '重复循环',
    phonetic: '读作：外奥',
    meaning: '当……的时候（一直重复）',
    distractors: ['把颜色变成白色', '只执行一次'],
    metaphor: '吃自助餐规则：“只要（while）肚子还饿，就继续拿吃的！”直到吃饱才停下。',
    code: 'while (hp < 100) { drink(); }',
    explain: '最适合“不知道要几轮，只知道停下来的条件”的场景。',
    accent: '#34d399',
  },
  {
    id: 'break_continue',
    word: 'break / continue',
    category: 'loop',
    catLabel: '重复循环',
    phonetic: '读作：不瑞克 / 康提纽',
    meaning: '中断退出 / 跳过本轮继续',
    distractors: ['暂停音乐 / 调大音量', '放大字体 / 缩小字体'],
    metaphor: '看剧时：break 是“直接关电视不看了”，continue 是“跳过这一集片头继续看下一集”。',
    code: 'if (bomb) break; // 或 continue;',
    explain: 'break 直接结束整个循环；continue 只跳过当前这一轮进入下一轮。',
    accent: '#fb7185',
  },
]

export const HELLO_TOKENS: HelloToken[] = [
  { text: 'public', desc: '“公开的”：大门敞开，允许电脑从外面访问这个文件。', color: 'text-sky-400' },
  { text: 'class', desc: '“类（房子图纸）”：Java 所有代码都必须住在 class 房子里面。', color: 'text-sky-400' },
  { text: 'HelloJava', desc: '“房子名字”：你自己起的名字，public class 要求和文件名一致。', color: 'text-amber-300' },
  { text: '{', desc: '“房间左门”：表示里面的代码从这里开始。', color: 'text-slate-300' },
  { text: 'static', desc: '“无需造房就能进”：程序刚启动还没对象，靠它直接跑 main。', color: 'text-purple-400' },
  { text: 'void', desc: '“干完活不返回结果”：只负责把文字打印到屏幕上。', color: 'text-purple-400' },
  { text: 'main', desc: '“程序检票正门”：Java 永远从 main 里面的第一行开始执行！', color: 'text-emerald-400' },
  { text: 'System.out.println', desc: '“系统.输出.打印并换行”：把括号里的字显示在屏幕上。', color: 'text-cyan-300' },
  { text: '()', desc: '“参数小口袋”：要把什么字显示出来，就放进小括号里面。', color: 'text-amber-200' },
  { text: ';', desc: '“英文句号”：告诉电脑这句话说完了！漏写或打成中文 ； 必报错。', color: 'text-rose-400' },
]

// Step 3 guided drag-and-drop chips & slots (click shows tips above chip)
export const HELLO_CHIPS: HelloChip[] = [
  {
    id: 'println',
    text: 'System.out.println',
    cnTag: '打印并换行',
    color: 'text-cyan-300',
    desc: '“系统.输出.打印并换行”：把括号里的文字显示到屏幕上。',
    intro: 'System（系统）+ .out（输出通道）+ .println（打印并换行）组成的输出口令。',
    role: '把括号里的内容显示在控制台屏幕上，并自动换到下一行。',
    usage: '写在 main 大括号内，后接 ("文字"); —— 注意英文双引号与末尾英文分号 ;。',
  },
  {
    id: 'class',
    text: 'class',
    cnTag: '类（房子）',
    color: 'text-sky-400',
    desc: '“类（房子图纸）”：Java 所有代码都必须住在 class 房子里。',
    intro: '读作“克拉丝”，意思是“类（代码的房子图纸）”。',
    role: 'Java 规定所有代码不能露宿街头，必须住在 class 房子里。',
    usage: '紧跟在 public 后、类名前，并用大括号 { } 围起整个类体。',
  },
  {
    id: 'main',
    text: 'main',
    cnTag: '正门入口',
    color: 'text-emerald-400',
    desc: '“主入口正门”：无论写多少行，Java 永远从 main 里开跑。',
    intro: '读作“梅恩”，意思是“主要的、程序检票正门”。',
    role: '无论代码写多少行，Java 永远从 main 里的第一行开始执行。',
    usage: '紧跟 public static void 后，后面必接 (String[] args) { ... }，全小写不可改名。',
  },
  {
    id: 'public',
    text: 'public',
    cnTag: '公开的',
    color: 'text-sky-300',
    desc: '“公开的”：大门敞开，允许电脑从外面访问并运行它。',
    intro: '读作“帕布利克”，意思是“公开的、对外可见”。',
    role: '把程序大门敞开，让电脑/JVM 能从外部找到并运行它。',
    usage: '写在 class 最前面，如 public class HelloJava；一个文件至多一个 public class。',
  },
  {
    id: 'psv',
    text: 'public static void',
    cnTag: '入口三连词',
    color: 'text-purple-300',
    desc: 'main 正门的标准开场三件套：公开 + 无需造对象 + 不返回结果。',
    intro: '程序入口的“固定开场三连词”（公开 + 静态 + 无返回值）。',
    role: 'public 允许外部进入，static 无需先造对象即可启动，void 表示干完活不返回数据。',
    usage: '固定写在 main 之前，零基础阶段当作标准口令整块记住：public static void main(...)。',
  },
  {
    id: 'hello',
    text: 'HelloJava',
    cnTag: '房子名字',
    color: 'text-amber-300',
    desc: '你自己给房子起的名字（public class 要求和文件名一模一样）。',
    intro: '你给这栋类房子起的英文名字（类名）。',
    role: '标识程序的身份，编译和运行时电脑靠它定位文件。',
    usage: '紧跟在 class 后，采用大驼峰命名；若是 public class，必须与 .java 文件名完全一致。',
  },
]

export const HELLO_SLOTS: HelloSlot[] = [
  {
    id: 0,
    expectedId: 'public',
    placeholder: '第 1 格：公开',
    hint: '第 1 格要先把门敞开，告诉电脑“公开的”，试试 public。',
  },
  {
    id: 1,
    expectedId: 'class',
    placeholder: '第 2 格：建房子',
    hint: '第 2 格需要建一栋装代码的“类”房子，试试 class。',
  },
  {
    id: 2,
    expectedId: 'hello',
    placeholder: '第 3 格：起名字',
    hint: '第 3 格给这栋房子起个英文名字，试试 HelloJava。',
  },
  {
    id: 3,
    expectedId: 'psv',
    placeholder: '第 4 格：入口修饰',
    hint: '第 4 格是入口的标准三连修饰词，试试 public static void。',
  },
  {
    id: 4,
    expectedId: 'main',
    placeholder: '第 5 格：正门名字',
    hint: '第 5 格是程序检票正门，试试 main。',
  },
  {
    id: 5,
    expectedId: 'println',
    placeholder: '第 6 格：打印口令',
    hint: '第 6 格让电脑在屏幕上“打印并换行”，试试 System.out.println。',
  },
]

export const VAR_BOXES: VarBoxDef[] = [
  { id: 'int', label: 'int（整数盒）', short: '整数', desc: '只装整数。5 / 2 = 2（小数直接切掉）！', color: '#38bdf8', initValue: '100' },
  { id: 'double', label: 'double（小数盒）', short: '小数', desc: '小数默认 double；float 须加 f（3.14f）。', color: '#f59e0b', initValue: '3.14' },
  { id: 'char', label: 'char（单字符盒）', short: '单字', desc: '单引号 \' \' 只能装 1 个字。', color: '#10b981', initValue: "'A'" },
  { id: 'String', label: 'String（文字盒）', short: '文字', desc: '双引号 " " 装任意长短的一句话。', color: '#a855f7', initValue: '"亚瑟"' },
  { id: 'boolean', label: 'boolean（开关盒）', short: '真假', desc: '只有 true（是）和 false（否）两种值。', color: '#fb7185', initValue: 'true' },
]

export const VAR_DRAG_ITEMS: VarDragItem[] = [
  {
    id: 'v-999',
    code: '999',
    hintTag: '英雄血量',
    target: 'int',
    okMsg: '装入成功！999 是不带小数点的整数，稳稳放进 int 整数盒。',
  },
  {
    id: 'v-div',
    code: '5 / 2',
    hintTag: '整数相除',
    target: 'int',
    displayVal: '2 (5/2)',
    okMsg: '装入成功！两个整数相除 5 / 2 结果直接舍去小数得整数 2，期末高频考点！',
  },
  {
    id: 'v-pi',
    code: '3.14',
    hintTag: '圆周率',
    target: 'double',
    okMsg: '装入成功！Java 小数默认是 double 双精度小数盒（放 float 须写 3.14f）。',
  },
  {
    id: 'v-char',
    code: "'A'",
    hintTag: '单个等级字母',
    target: 'char',
    okMsg: "装入成功！英文单引号 '' 包着 1 个字符，正好放进 char 单字符盒。",
  },
  {
    id: 'v-str-name',
    code: '"亚瑟"',
    hintTag: '英雄名字',
    target: 'String',
    okMsg: '装入成功！英文双引号 "" 包起来的一串文字，必须放进 String 文字盒。',
  },
  {
    id: 'v-str-num',
    code: '"100"',
    hintTag: '带双引号的 100',
    target: 'String',
    okMsg: '太敏锐了！只要套了双引号 "100"，在 Java 里就是文字 String 而不是数字 int！',
  },
  {
    id: 'v-bool',
    code: 'false',
    hintTag: '开关状态',
    target: 'boolean',
    okMsg: '装入成功！不带引号的 true / false 专属于 boolean 开关盒。',
  },
  {
    id: 'v-str-a',
    code: '"a"',
    hintTag: '双引号里的 a',
    target: 'String',
    okMsg: '识破陷阱！哪怕里面只有 1 个字母，用了双引号 "a" 就一定是 String，不是 char！',
  },
]

export function explainVarDropError(item: VarDragItem, wrongBoxId: VarBoxId): string {
  if (item.id === 'v-pi' && wrongBoxId === 'int') {
    return '放错啦！3.14 带有小数点，而 int 整数盒只能装整数，强行塞入会导致丢失精度报错！小数应放进 double 盒子。'
  }
  if (item.id === 'v-div' && wrongBoxId === 'double') {
    return '常见陷阱！5 / 2 的两边都是整数，Java 整数相除会直接截断小数得到整数 2（想得到 2.5 必须写 5.0 / 2），所以它的结果类型是 int！'
  }
  if (item.id === 'v-str-num' && wrongBoxId === 'int') {
    return '放错啦！"100" 外面套了双引号，在 Java 里属于 String 文字串而不是数字，int 整数盒拒收！'
  }
  if (item.id === 'v-str-a' && wrongBoxId === 'char') {
    return '放错啦！char 单字符盒只认英文单引号 \'a\'；哪怕只有 1 个字母，用了双引号 "a" 也一定是 String 文字串！'
  }
  if (item.id === 'v-char' && wrongBoxId === 'String') {
    return '放错啦！\'A\' 外面是英文单引号，属于 char 单字符；String 文字盒必须使用英文双引号 "A"！'
  }
  if (item.id === 'v-bool' && wrongBoxId === 'String') {
    return '放错啦！false 没有加双引号，它是 Java 的布尔开关值 boolean，不是 String 文字串！'
  }
  const rightBox = VAR_BOXES.find(b => b.id === item.target)!
  const wrongBox = VAR_BOXES.find(b => b.id === wrongBoxId)!
  return `放错盒子啦！${item.code} 属于「${rightBox.short}（${rightBox.id}）」，而 ${wrongBox.label} 只能装「${wrongBox.short}」（如 ${wrongBox.initValue}），类型不匹配编译器会报错拒收！`
}

export const FOR_PARTS: ForPartDef[] = [
  {
    id: 'init',
    code: 'int i = 0',
    badge: '① 起点',
    meaning: '准备一个计圈器 i，从 0 开始数',
    detail: '你可以把 i 想象成“第几圈（从 0 起算）”。比如 i = 0 代表还没开始跑。',
    freq: '只在进循环前执行 1 次',
    color: '#38bdf8',
  },
  {
    id: 'cond',
    code: 'i < N',
    badge: '② 门票检查',
    meaning: '每次开跑前先问：i 还小于 N 吗？',
    detail: '答案是 true（是）就放行跑这一圈；一旦变成 false（否），立刻停下结束循环！',
    freq: '每跑一圈之前都检查 1 次',
    color: '#fbbf24',
  },
  {
    id: 'step',
    code: 'i++',
    badge: '③ 计圈 +1',
    meaning: '等价于 i = i + 1，让数字往上加 1',
    detail: '每跑完一圈，打卡器自动跳一格：0 → 1 → 2 → … 直到触发 ② 停止。',
    freq: '每跑完一圈之后执行 1 次',
    color: '#34d399',
  },
]

export const COMPARE_OPS: { op: string; label: string; ex: string }[] = [
  { op: '>', label: '大于', ex: 'hp > 50' },
  { op: '<', label: '小于', ex: 'i < 5' },
  { op: '>=', label: '大于等于', ex: 'score >= 60' },
  { op: '<=', label: '小于等于', ex: 'age <= 18' },
  { op: '==', label: '等于（比较）', ex: 'hp == 100' },
  { op: '!=', label: '不等于', ex: 'key != 0' },
]

export const GRAD_QUIZ: GradQuizItem[] = [
  {
    id: 1,
    question: 'Java 中每条普通命令末尾必须加什么符号？（注意输入法！）',
    options: [
      { label: '英文分号 ;', ok: true, hint: '' },
      { label: '中文分号 ；', ok: false, hint: '中文标点电脑不认识，请按 Shift 切换到英文输入法！' },
      { label: '中文句号 。', ok: false, hint: '在 Java 里结束一句话用的是英文分号 ; 哦。' },
    ],
    okMsg: '完全正确！英文分号 ; 是 Java 的“句号”。',
  },
  {
    id: 2,
    question: '下面哪个写法可以正确定义一个“单个字符”盒子？',
    options: [
      { label: 'char c = "A";', ok: false, hint: '双引号 "" 是给 String 文字串用的！' },
      { label: "char c = 'A';", ok: true, hint: '' },
      { label: "char c = 'AB';", ok: false, hint: 'char 就像迷你邮票，单引号里只能放 1 个字！' },
    ],
    okMsg: '太棒了！单引号装单字，双引号装一串文字。',
  },
  {
    id: 3,
    question: '下面这段代码运行后，英雄会做什么？',
    code: 'int score = 45;\nif (score >= 60) { hero.cheer(); }\nelse { hero.study(); }',
    options: [
      { label: 'cheer()（庆祝）', ok: false, hint: '45 >= 60 是 false（假），不会进 if 房间。' },
      { label: 'study()（继续学习）', ok: true, hint: '' },
    ],
    okMsg: '逻辑满级！if 条件不成立时，就会自动走 else 的保底路线。',
  },
  {
    id: 4,
    question: '下面这个 for 循环大括号里的动作，一共会执行几次？',
    code: 'for (int i = 0; i < 3; i++) {\n    hero.moveRight();\n}',
    options: [
      { label: '2 次', ok: false, hint: '从 0 开始数：i = 0、1、2，一共是 3 个数哦！' },
      { label: '3 次（i = 0, 1, 2）', ok: true, hint: '' },
      { label: '4 次', ok: false, hint: '当 i 变成 3 时，3 < 3 是 false（假），立刻停下不再执行。' },
    ],
    okMsg: '精准！从 0 起算、小于 N（i < N），刚好执行 N 次。',
  },
]
