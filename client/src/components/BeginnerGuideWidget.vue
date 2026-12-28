<script setup lang="ts">
import { ref, computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { HelpCircle, X, BookOpen, Compass, GraduationCap, Search, Swords } from 'lucide-vue-next'
import { sfx } from '../utils/sfx'

const route = useRoute()
const router = useRouter()
const open = ref(false)
const tab = ref<'guide' | 'dict' | 'quick'>('guide')
const query = ref('')

const DICTIONARY = [
  { term: ';', alias: '英文分号', analog: '中文里的句号“。”', desc: 'Java 几乎每条命令末尾都要写 ;，注意一定切换英文输入法！', example: 'hero.moveRight();' },
  { term: '{ }', alias: '大括号', analog: '一个独立的房间', desc: '成对出现，把属于同一个类、方法、if 或 for 的代码关在同一个房间里。', example: 'if (ok) { ... }' },
  { term: '( )', alias: '小括号', analog: '给命令塞参数的小口袋', desc: '跟在方法名后面，告诉动作“怎么做/走几步”。没参数也要留空括号。', example: 'hero.moveRight(2);' },
  { term: '.', alias: '英文点号', analog: '中文里的“的”字', desc: '让某个对象执行它自己的本领，如 hero.moveRight() = 英雄.向右走()。', example: 'hero.collectGem();' },
  { term: '=', alias: '单个等号（赋值）', analog: '把东西装进右边盒子', desc: '把右边的值放进左边变量盒子，不是数学里的“是否相等”。', example: 'int hp = 100;' },
  { term: '==', alias: '双等号（比较）', analog: '问“两边一样吗？”', desc: '用来判断两个值是否相等，结果只有 true(是) 或 false(否)。', example: 'if (hp == 0)' },
  { term: '!=', alias: '不等于', analog: '问“这两个不一样吗？”', desc: '键盘没有 ≠ 键，用英文感叹号加等号表示不等于，结果是 true 或 false。', example: 'if (pwd != 1234)' },
  { term: '//', alias: '单行注释', analog: '贴在代码旁的便利贴', desc: '给人看的备注，电脑运行代码时会直接忽略 // 后面的文字。', example: '// 这行让英雄向右走' },
  { term: 'System.out.println', alias: '打印并换行', analog: '让电脑大声说出这句话', desc: '把括号里的内容显示在屏幕控制台中，并自动换行。', example: 'System.out.println("你好");' },
  { term: 'public', alias: '公开', analog: '大门敞开谁都能访问', desc: '修饰类或方法，允许外部调用；一个文件里至多一个 public class。', example: 'public class Main' },
  { term: 'class', alias: '类', analog: '造房子的设计图纸', desc: 'Java 一切代码都写在 class 里。类是图纸，new 出来的对象才是真房子。', example: 'class Hero { }' },
  { term: 'static', alias: '静态', analog: '属于整个学校而非某个学生', desc: '不创建对象也能直接调用。main 方法必须带 static 才能直接启动。', example: 'public static void main' },
  { term: 'void', alias: '空返回', analog: '只干活不交回东西', desc: '写在方法名前，表示这个方法执行完动作后不需要返回计算结果。', example: 'void jump() {}' },
  { term: 'main', alias: '主入口方法', analog: '游乐园的检票正门', desc: '运行 Java 程序时 JVM 永远从 main 方法里的第一行开始执行。', example: 'main(String[] args)' },
  { term: 'int', alias: '整数类型', analog: '整数专用收纳盒', desc: '只存整数。高频考点：两个整数相除 5 / 2 结果是 2（舍去小数）。', example: 'int score = 95;' },
  { term: 'double / float', alias: '小数类型', analog: '小数专用收纳盒', desc: 'Java 小数默认是 double；要放进 float 盒必须在末尾加 f（3.14f）。', example: 'float pi = 3.14f;' },
  { term: 'char / String', alias: '字符 vs 字符串', analog: '单字便利贴 vs 一句话纸条', desc: 'char 只能用单引号 \'a\' 装 1 个字；String 必须用双引号 "你好" 装文字。', example: "char c = 'A';" },
  { term: 'boolean', alias: '布尔（开关）', analog: '只有开/关两种状态的电灯', desc: '专门存真假判断的结果，取值只能是 true 或 false。', example: 'boolean hasKey = true;' },
  { term: 'true / false', alias: '真 / 假', analog: '裁判举的绿牌和红牌', desc: '全小写拼写！if 与 while 括号里的条件算完只会变成 true 或 false。', example: 'if (ok == true)' },
  { term: 'new', alias: '新建对象', analog: '按图纸盖出真房子', desc: '每次执行 new 都会在堆内存里造出一个崭新的对象实例。', example: 'new Warrior("亚瑟")' },
  { term: 'if / else', alias: '分支判断', analog: '遇到岔路口二选一', desc: '括号里条件为真就走 if 房间，为假就走 else 房间。', example: 'if (a > 0) { } else { }' },
  { term: 'else if', alias: '否则如果', analog: '多岔路口的中间选项', desc: '用来判断第二、第三种情况；从上往下依次检查，命中一条就不再往下走。', example: 'else if (hp >= 30) { }' },
  { term: '&& / || / !', alias: '并且 / 或者 / 取反', analog: '两个条件怎么组合', desc: '&& 两边都 true 才算 true；|| 满足一个就算 true；! 把 true 和 false 对调。', example: 'if (hasKey && hp > 0)' },
  { term: 'for', alias: '计次循环', analog: '闹钟设定“重复做 N 次”', desc: '适合明确知道要重复几圈的场景：起点 → 门票检查 → 计圈加一。', example: 'for (int i=0; i<3; i++)' },
  { term: 'while', alias: '条件循环', analog: '只要还饿就继续吃', desc: '适合不知道几轮、只知道停止条件的场景，每次开跑前先检查括号里是否为 true。', example: 'while (hp < 100) { }' },
  { term: 'i++', alias: '自增 1', analog: '计圈器往下跳一格', desc: '等价于 i = i + 1，循环里最常用它来推进计数。', example: 'i++; // 0→1→2' },
  { term: 'break', alias: '跳出循环', analog: '直接关掉电视不看了', desc: '立刻终止整个 for / while 循环，不再执行后续轮次。', example: 'if (bomb) break;' },
  { term: 'continue', alias: '跳过本轮', analog: '跳过这集片头继续看', desc: '只跳过当前这一轮剩下的代码，立刻开始下一轮循环检查。', example: 'if (bomb) continue;' },
  { term: 'return', alias: '返回结果', analog: '把算好的答案递回来', desc: '结束当前方法，并把后面的值交回给调用它的人。', example: 'return a + b;' },
  { term: 'extends / implements', alias: '继承 / 实现', analog: '拜师学艺 / 签职业合同', desc: 'extends 继承一个父类（单继承）；implements 实现一个或多个接口规范。', example: 'class Dog extends Pet' },
  { term: 'try / catch', alias: '异常捕获', analog: '走钢丝下方的安全网', desc: '把容易出错的代码放进 try，真出事时 catch 接住处理，程序不崩溃。', example: 'try {} catch (Exception e) {}' },
]

const filteredDict = computed(() => {
  const q = query.value.trim().toLowerCase()
  if (!q) return DICTIONARY
  return DICTIONARY.filter(d =>
    d.term.toLowerCase().includes(q) ||
    d.alias.toLowerCase().includes(q) ||
    d.analog.toLowerCase().includes(q) ||
    d.desc.toLowerCase().includes(q)
  )
})

const pageGuide = computed(() => {
  const n = String(route.name || 'map')
  if (n === 'tutorial') {
    return {
      title: '零基础 8 步启蒙学院',
      steps: [
        '按 1 → 8 步循序渐进：先认英文词与键盘符号，再玩 2D 舞台、变量盒、if/else 决策台与 for/while 循环。',
        '第 2 步可把每个英文单词标记「已记住」；第 3 步还能故意打中文分号体验人话报错！',
        '随时点击上方步骤条自由跳回复习，或在「符号词典」搜任何单词。',
      ],
    }
  }
  if (n === 'arena') {
    return {
      title: '2D 网格代码战场',
      steps: [
        '绝对新手建议先留在「Lv.1 积木拼装」，点击代码块就能拼出程序！',
        '切到「真 Java 编辑器」后，点编辑器上方的快捷指令条自动插入代码，不用怕拼错。',
        '点「运行并出招」后，右边英雄会按你的代码跳步战斗；如果报错，下方会用中文告诉你哪行出错和怎么改。',
      ],
    }
  }
  if (n === 'forge') {
    return {
      title: '三阶代码锻造坊',
      steps: [
        '每个实训都有三种难度：Lv.1 积木拼装 → Lv.2 骨架补全 → Lv.3 考场白板手写（1.5x XP）。',
        '单元 8 会展示运行前后的虚拟文件夹变化；单元 11 直接连接内嵌 H2-MySQL 数据表；单元 12 支持弹窗预览真实 Swing 窗口！',
      ],
    }
  }
  if (n === 'battle') {
    return {
      title: 'RPG 真题回合战斗',
      steps: [
        '键盘按 1 / 2 / 3 / 4 可秒选答案，连击答对触发暴击和法术光弹！',
        '遇到不会的题可使用上方 3 张战术法术卡：排错透镜（排除干扰项）、语法圣典（看速记卡）、时光回溯（免扣血重答）。每道题限用 1 个道具且仅限 1 次（不适用题型不会扣次数）。',
        '答错或用提示的题会自动收录进「封印魔典」，考前重点追击。',
      ],
    }
  }
  if (n === 'grimoire' || n === 'exams') {
    return {
      title: n === 'grimoire' ? '封印魔典与备考雷达' : '终焉高塔 · 全真模考',
      steps: [
        '9×7 热力矩阵红色/灰色格子就是你目前最薄弱的题型，考前优先刷亮它们。',
        '模考高塔 1:1 还原老师 12 套真题卷与 9 份单元测试，交卷后自动批改并把错题送入封印魔典。',
      ],
    }
  }
  return {
    title: '大陆地图 · 新手推荐路线',
    steps: [
      '如果你完全没学过编程：先点「新手零基础 8 步互动教程」，连英文单词和键盘符号都会手把手带你认。',
      '正式刷关顺序：选一个圣殿 → 先看 60s「微课」→ 再玩「2D 战场」→ 再做「锻造」→ 最后「试炼」刷真题。',
      '右下角/左下角这个「零基础助教」随时点开都能查符号人话解释！',
    ],
  }
})

function toggle() {
  open.value = !open.value
  if (open.value) sfx.modalOpen()
  else sfx.modalClose()
}

function go(path: string) {
  sfx.click()
  open.value = false
  router.push(path)
}
</script>

<template>
  <!-- Floating Trigger Button (bottom-left so it never covers code Run buttons) -->
  <button
    class="fixed bottom-5 left-5 z-40 flex items-center gap-2 px-3.5 py-2.5 rounded-full font-bold text-xs shadow-2xl border border-amber-400/60 bg-slate-900/95 text-amber-300 hover:bg-amber-500 hover:text-slate-950 transition-all animate-guide-pulse"
    @click="toggle"
  >
    <HelpCircle class="w-4 h-4" />
    <span>零基础助教</span>
  </button>

  <!-- Slide-out Drawer -->
  <Teleport to="body">
    <Transition name="drawer-right">
      <div v-if="open" class="fixed inset-0 !m-0 z-[100] flex justify-end bg-black/55 backdrop-blur-sm" @click.self="sfx.modalClose(); open = false">
        <aside class="jc-drawer-panel w-full max-w-md h-full miuix-sheet rounded-none rounded-l-[30px] flex flex-col border-l border-amber-500/25 shadow-2xl">
        <div class="p-4 border-b flex items-center justify-between" style="border-color: var(--border-color);">
          <div class="flex items-center gap-2.5">
            <img :src="'/mobile-art/characters/char_daisy.png'" class="w-9 h-9 rounded-xl border border-amber-400 bg-slate-800 object-cover object-top" />
            <div>
              <div class="font-extrabold text-sm">零基础随身助教</div>
              <div class="text-[11px] jc-muted">忘掉符号意思或卡关时，随时点开我</div>
            </div>
          </div>
          <button class="p-1.5 jc-muted hover:text-rose-400" @click="sfx.modalClose(); open = false"><X class="w-5 h-5" /></button>
        </div>

        <div class="px-4 pt-3 flex gap-1.5">
          <button
            class="flex-1 py-1.5 rounded-lg text-xs font-bold flex items-center justify-center gap-1"
            :class="tab === 'guide' ? 'bg-amber-500 text-slate-950' : 'jc-btn-secondary'"
            @click="tab = 'guide'; sfx.click()"
          ><Compass class="w-3.5 h-3.5" /> 本页指引</button>
          <button
            class="flex-1 py-1.5 rounded-lg text-xs font-bold flex items-center justify-center gap-1"
            :class="tab === 'dict' ? 'bg-amber-500 text-slate-950' : 'jc-btn-secondary'"
            @click="tab = 'dict'; sfx.click()"
          ><BookOpen class="w-3.5 h-3.5" /> 符号词典</button>
          <button
            class="flex-1 py-1.5 rounded-lg text-xs font-bold flex items-center justify-center gap-1"
            :class="tab === 'quick' ? 'bg-amber-500 text-slate-950' : 'jc-btn-secondary'"
            @click="tab = 'quick'; sfx.click()"
          ><GraduationCap class="w-3.5 h-3.5" /> 快速直达</button>
        </div>

        <div class="flex-1 overflow-y-auto p-4 space-y-3">
          <template v-if="tab === 'guide'">
            <div class="jc-card-subtle p-4 space-y-3">
              <div class="font-bold text-sm text-amber-400">📍 {{ pageGuide.title }}</div>
              <ol class="space-y-2.5 text-xs leading-relaxed">
                <li v-for="(s, i) in pageGuide.steps" :key="i" class="flex gap-2">
                  <span class="w-5 h-5 rounded-full bg-amber-500/20 text-amber-300 font-bold flex items-center justify-center shrink-0">{{ i + 1 }}</span>
                  <span>{{ s }}</span>
                </li>
              </ol>
            </div>
            <div class="jc-card-subtle p-3.5 text-xs leading-relaxed jc-muted">
              💡 <strong>新手心法：</strong>写代码不怕报错！看到红字别慌，本系统会自动把英文报错翻译成中文，并高亮具体出错的那一行。
            </div>
          </template>

          <template v-else-if="tab === 'dict'">
            <div class="relative">
              <Search class="w-4 h-4 jc-muted absolute left-3 top-2.5" />
              <input
                v-model="query"
                class="w-full pl-9 pr-3 py-2 rounded-xl jc-card-subtle text-xs focus:outline-none focus:border-amber-400"
                placeholder="搜符号或单词，如 ;  void  for  char ..."
              />
            </div>
            <div class="space-y-2">
              <div v-for="item in filteredDict" :key="item.term" class="jc-card-subtle p-3 space-y-1">
                <div class="flex items-center justify-between gap-2">
                  <code class="px-2 py-0.5 rounded bg-amber-500/20 text-amber-300 font-mono text-xs font-bold">{{ item.term }}</code>
                  <span class="text-[11px] font-bold text-emerald-400">{{ item.alias }}</span>
                </div>
                <div class="text-xs font-semibold">类比：{{ item.analog }}</div>
                <p class="text-[11px] jc-muted leading-relaxed">{{ item.desc }}</p>
                <pre class="text-[11px] font-mono text-sky-300 bg-slate-950/60 px-2 py-1 rounded">{{ item.example }}</pre>
              </div>
            </div>
          </template>

          <template v-else>
            <button class="w-full jc-btn-primary p-3.5 text-sm flex items-center justify-between" @click="go('/tutorial')">
              <span class="flex items-center gap-2"><GraduationCap class="w-4 h-4" /> 重温零基础 8 步互动启蒙学院</span>
              <span>→</span>
            </button>
            <button class="w-full jc-btn-secondary p-3.5 text-sm flex items-center justify-between" @click="go('/arena/arena-1-1')">
              <span class="flex items-center gap-2"><Swords class="w-4 h-4 text-emerald-400" /> 去第一关 2D 战场（积木模式）</span>
              <span>→</span>
            </button>
            <button class="w-full jc-btn-secondary p-3.5 text-sm flex items-center justify-between" @click="go('/grimoire')">
              <span class="flex items-center gap-2"><BookOpen class="w-4 h-4 text-rose-400" /> 查看考前 1 分钟高频陷阱速查</span>
              <span>→</span>
            </button>
          </template>
        </div>
      </aside>
    </div>
  </Transition>
  </Teleport>
</template>
