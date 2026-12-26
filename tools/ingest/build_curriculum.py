"""Build curriculum.json (9 mainline temples + 3 [拓展·非必考] secret realms),
arena-levels.json (11 playable 2D grid Java tactical levels), and append
curated extension quiz questions/labs into question-bank.json / labs.json.
"""
from __future__ import annotations

import json
from pathlib import Path
from typing import Any, Dict, List

DATA_DIR = Path(__file__).resolve().parent.parent.parent / "data"


def build_arena_levels() -> List[Dict[str, Any]]:
    return [
        {
            "id": "arena-1-1",
            "unitId": 1,
            "order": 1,
            "title": "初火传送门",
            "subtitle": "输出咒语与基础移动",
            "difficulty": 1,
            "xp": 80,
            "optimalLines": 8,
            "goal": "输出欢迎语，向右走 3 步收集宝石并抵达金色传送门。",
            "grid": [
                "#######",
                "#S.*.*G",
                "#######",
            ],
            "doors": [],
            "enemies": [],
            "hints": [
                "Java 每条语句结尾都必须加上英文分号 ;",
                "使用 hero.moveRight(); 向右走，hero.collectGem(); 拾取脚下宝石。",
            ],
            "starterCode": """public class HeroAction {
    public void run(Hero hero) {
        System.out.println("欢迎进入Java 世界！");
        hero.moveRight();
        // TODO: 继续向右移动并收集宝石直到终点 G
    }
}""",
            "solutionCode": """public class HeroAction {
    public void run(Hero hero) {
        System.out.println("欢迎进入Java 世界！");
        hero.moveRight();
        hero.moveRight();
        hero.collectGem();
        hero.moveRight();
        hero.moveRight();
        hero.collectGem();
        hero.moveRight();
    }
}""",
            "parsons": {
                "blocks": [
                    {"id": "a1b1", "code": 'System.out.println("欢迎进入Java 世界！");', "display": 'System.out.println("____");', "indent": 2, "blankAnswer": "欢迎进入Java 世界！", "distractor": False},
                    {"id": "a1b2", "code": "hero.moveRight(2);", "display": "hero.moveRight(____);", "indent": 2, "blankAnswer": "2", "distractor": False},
                    {"id": "a1b3", "code": "hero.collectGem();", "display": "hero.collectGem();", "indent": 2, "blankAnswer": None, "distractor": False},
                    {"id": "a1b4", "code": "hero.moveRight(2);", "display": "hero.moveRight(2);", "indent": 2, "blankAnswer": None, "distractor": False},
                    {"id": "a1b5", "code": "hero.collectGem();", "display": "hero.collectGem();", "indent": 2, "blankAnswer": None, "distractor": False},
                    {"id": "a1b6", "code": "hero.moveRight();", "display": "hero.moveRight();", "indent": 2, "blankAnswer": None, "distractor": False},
                ],
                "distractors": [
                    {"id": "a1d1", "code": "hero.moveRight()", "display": "hero.moveRight()", "indent": 2, "blankAnswer": None, "distractor": True, "reason": "缺少语句末尾英文分号 ;"},
                ],
                "wrapperPrefix": "public class HeroAction {\n    public void run(Hero hero) {",
                "wrapperSuffix": "    }\n}",
            },
            "isExtension": False,
        },
        {
            "id": "arena-1-2",
            "unitId": 1,
            "order": 2,
            "title": "编译符文阵",
            "subtitle": "绕过障碍并击败史莱姆",
            "difficulty": 1,
            "xp": 90,
            "optimalLines": 10,
            "goal": "向上绕过墙壁，收集宝石，击败史莱姆守卫并进入传送门。",
            "grid": [
                "#######",
                "#..*E.#",
                "#S.#..G",
                "#######",
            ],
            "doors": [],
            "enemies": [{"x": 4, "y": 1, "name": "语法史莱姆", "hp": 1, "kind": "slime"}],
            "hints": [
                "使用 hero.moveUp() / hero.moveDown() / hero.moveRight() 控制方向。",
                "走到史莱姆相邻格子时调用 hero.attack(); 即可消灭它！",
            ],
            "starterCode": """public class HeroAction {
    public void run(Hero hero) {
        // 先向上走绕过墙壁
        hero.moveUp();
        hero.moveRight(2);
        // TODO: 捡宝石、消灭史莱姆、到达终点 G
    }
}""",
            "solutionCode": """public class HeroAction {
    public void run(Hero hero) {
        hero.moveUp();
        hero.moveRight(2);
        hero.collectGem();
        hero.attack("right");
        hero.moveRight(2);
        hero.moveDown();
        hero.moveRight();
    }
}""",
            "parsons": {
                "blocks": [
                    {"id": "a2b1", "code": "hero.moveUp();", "display": "hero.moveUp();", "indent": 2, "blankAnswer": None, "distractor": False},
                    {"id": "a2b2", "code": "hero.moveRight(2);", "display": "hero.moveRight(2);", "indent": 2, "blankAnswer": None, "distractor": False},
                    {"id": "a2b3", "code": "hero.collectGem();", "display": "hero.collectGem();", "indent": 2, "blankAnswer": None, "distractor": False},
                    {"id": "a2b4", "code": 'hero.attack("right");', "display": 'hero.attack("____");', "indent": 2, "blankAnswer": "right", "distractor": False},
                    {"id": "a2b5", "code": "hero.moveRight(2);", "display": "hero.moveRight(2);", "indent": 2, "blankAnswer": None, "distractor": False},
                    {"id": "a2b6", "code": "hero.moveDown();", "display": "hero.moveDown();", "indent": 2, "blankAnswer": None, "distractor": False},
                    {"id": "a2b7", "code": "hero.moveRight();", "display": "hero.moveRight();", "indent": 2, "blankAnswer": None, "distractor": False},
                ],
                "distractors": [
                    {"id": "a2d1", "code": "hero.attack('right');", "display": "hero.attack('right');", "indent": 2, "blankAnswer": None, "distractor": True, "reason": "Java 字符串必须用双引号 \"...\"，单引号只能放单个 char！"},
                ],
                "wrapperPrefix": "public class HeroAction {\n    public void run(Hero hero) {",
                "wrapperSuffix": "    }\n}",
            },
            "isExtension": False,
        },
        {
            "id": "arena-2-1",
            "unitId": 2,
            "order": 1,
            "title": "回文密门",
            "subtitle": "变量运算与 if-else 判断",
            "difficulty": 1,
            "xp": 100,
            "optimalLines": 14,
            "goal": "用整除 / 和取余 % 拆解数字 1221，判断是回文数后调用 hero.unlockDoor(1221) 开启密门并通关。",
            "grid": [
                "#######",
                "#S..D*G",
                "#######",
            ],
            "doors": [{"x": 4, "y": 1, "code": 1221}],
            "enemies": [],
            "hints": [
                "千位: n / 1000，百位: (n / 100) % 10，十位: (n / 10) % 10，个位: n % 10。",
                "整数除法 5/2 结果是 2，这是期末高频判断题考点！",
            ],
            "starterCode": """public class HeroAction {
    public void run(Hero hero) {
        int n = 1221;
        int qian = n / 1000;
        int bai = (n / 100) % 10;
        int shi = (n / 10) % 10;
        int ge = n % 10;
        hero.logVar("n", n);
        // TODO: 用 if 判断 qian == ge && bai == shi，成立则解锁密门并走到终点
        hero.moveRight(2);
    }
}""",
            "solutionCode": """public class HeroAction {
    public void run(Hero hero) {
        int n = 1221;
        int qian = n / 1000;
        int bai = (n / 100) % 10;
        int shi = (n / 10) % 10;
        int ge = n % 10;
        hero.logVar("qian", qian);
        hero.logVar("ge", ge);
        hero.moveRight(2);
        if (qian == ge && bai == shi) {
            hero.unlockDoor(n);
            hero.say("回文数验证通过!");
        }
        hero.moveRight(2);
        hero.collectGem();
        hero.moveRight();
    }
}""",
            "parsons": {
                "blocks": [
                    {"id": "b21_1", "code": "int n = 1221;", "display": "int n = 1221;", "indent": 2, "blankAnswer": None, "distractor": False},
                    {"id": "b21_2", "code": "int qian = n / 1000; int ge = n % 10;", "display": "int qian = n / 1000; int ge = n % ____;", "indent": 2, "blankAnswer": "10", "distractor": False},
                    {"id": "b21_3", "code": "hero.moveRight(2);", "display": "hero.moveRight(2);", "indent": 2, "blankAnswer": None, "distractor": False},
                    {"id": "b21_4", "code": "if (qian == ge) { hero.unlockDoor(n); }", "display": "if (qian ____ ge) { hero.unlockDoor(n); }", "indent": 2, "blankAnswer": "==", "distractor": False},
                    {"id": "b21_5", "code": "hero.moveRight(2); hero.collectGem(); hero.moveRight();", "display": "hero.moveRight(2); hero.collectGem(); hero.moveRight();", "indent": 2, "blankAnswer": None, "distractor": False},
                ],
                "distractors": [
                    {"id": "d21_1", "code": "if (qian = ge) { hero.unlockDoor(n); }", "display": "if (qian = ge) { hero.unlockDoor(n); }", "indent": 2, "blankAnswer": None, "distractor": True, "reason": "判断相等必须用双等号 ==，单等号 = 是赋值！"},
                ],
                "wrapperPrefix": "public class HeroAction {\n    public void run(Hero hero) {",
                "wrapperSuffix": "    }\n}",
            },
            "isExtension": False,
        },
        {
            "id": "arena-2-2",
            "unitId": 2,
            "order": 2,
            "title": "循环长廊",
            "subtitle": "for 循环连斩与宝石收割",
            "difficulty": 2,
            "xp": 110,
            "optimalLines": 9,
            "goal": "用 for 循环走完长廊，收集全部 4 颗宝石并抵达终点（<= 9 行获三星）。",
            "grid": [
                "########",
                "#S****G#",
                "########",
            ],
            "doors": [],
            "enemies": [],
            "hints": [
                "重复执行 4 次：向右一步 → collectGem()。",
                "使用 hero.logVar(\"i\", i); 可以在右侧实时观察循环变量变化！",
            ],
            "starterCode": """public class HeroAction {
    public void run(Hero hero) {
        for (int i = 0; i < 4; i++) {
            hero.logVar("i", i);
            // TODO: 向右移动并收集宝石
        }
        hero.moveRight();
    }
}""",
            "solutionCode": """public class HeroAction {
    public void run(Hero hero) {
        for (int i = 0; i < 4; i++) {
            hero.logVar("i", i);
            hero.moveRight();
            hero.collectGem();
        }
        hero.moveRight();
    }
}""",
            "parsons": {
                "blocks": [
                    {"id": "b22_1", "code": "for (int i = 0; i < 4; i++) {", "display": "for (int i = 0; i < ____; i++) {", "indent": 2, "blankAnswer": "4", "distractor": False},
                    {"id": "b22_2", "code": "    hero.moveRight();", "display": "hero.moveRight();", "indent": 3, "blankAnswer": None, "distractor": False},
                    {"id": "b22_3", "code": "    hero.collectGem();", "display": "hero.collectGem();", "indent": 3, "blankAnswer": None, "distractor": False},
                    {"id": "b22_4", "code": "}", "display": "}", "indent": 2, "blankAnswer": None, "distractor": False},
                    {"id": "b22_5", "code": "hero.moveRight();", "display": "hero.moveRight();", "indent": 2, "blankAnswer": None, "distractor": False},
                ],
                "distractors": [
                    {"id": "d22_1", "code": "for (int i = 0; i <= 4; i++) {", "display": "for (int i = 0; i <= 4; i++) {", "indent": 2, "blankAnswer": None, "distractor": True, "reason": "0 到 4（含）会循环 5 次，导致多走一步撞墙！"},
                ],
                "wrapperPrefix": "public class HeroAction {\n    public void run(Hero hero) {",
                "wrapperSuffix": "    }\n}",
            },
            "isExtension": False,
        },
        {
            "id": "arena-2-3",
            "unitId": 2,
            "order": 3,
            "title": "二维方阵扫荡",
            "subtitle": "数组与嵌套循环感知",
            "difficulty": 2,
            "xp": 120,
            "optimalLines": 15,
            "goal": "用二维数组思维结合 while/for 循环按蛇形路线收割宝石并抵达右下角终点。",
            "grid": [
                "#######",
                "#S***##",
                "#..*.##",
                "#..**G#",
                "#######",
            ],
            "doors": [],
            "enemies": [],
            "hints": [
                "复习考点：int[] a, b[]; 表示 a 是一维数组，b 是二维数组。",
                "先横向扫 3 格，下移 2 格，再收集终点前宝石。",
            ],
            "starterCode": """public class HeroAction {
    public void run(Hero hero) {
        int[][] counts = {{1, 1, 1}, {0, 0, 1}};
        hero.logVar("rows", counts.length);
        hero.logVar("cols", counts[0].length);
        // TODO: 用 for 循环收集上方 3 颗宝石，向下收集后抵达 G
    }
}""",
            "solutionCode": """public class HeroAction {
    public void run(Hero hero) {
        int[][] counts = {{1, 1, 1}, {0, 0, 1}};
        hero.logVar("rows", counts.length);
        hero.logVar("cols", counts[0].length);
        for (int i = 0; i < 3; i++) {
            hero.moveRight();
            hero.collectGem();
        }
        hero.moveDown();
        hero.moveLeft();
        hero.collectGem();
        hero.moveDown();
        hero.collectGem();
        hero.moveRight();
        hero.collectGem();
        hero.moveRight();
    }
}""",
            "parsons": {
                "blocks": [
                    {"id": "b23_1", "code": "for (int i = 0; i < 3; i++) { hero.moveRight(); hero.collectGem(); }", "display": "for (int i = 0; i < ____; i++) { hero.moveRight(); hero.collectGem(); }", "indent": 2, "blankAnswer": "3", "distractor": False},
                    {"id": "b23_2", "code": "hero.moveDown(); hero.moveLeft(); hero.collectGem();", "display": "hero.moveDown(); hero.moveLeft(); hero.collectGem();", "indent": 2, "blankAnswer": None, "distractor": False},
                    {"id": "b23_3", "code": "hero.moveDown(); hero.collectGem();", "display": "hero.moveDown(); hero.collectGem();", "indent": 2, "blankAnswer": None, "distractor": False},
                    {"id": "b23_4", "code": "hero.moveRight(); hero.collectGem(); hero.moveRight();", "display": "hero.moveRight(); hero.collectGem(); hero.moveRight();", "indent": 2, "blankAnswer": None, "distractor": False},
                ],
                "distractors": [
                    {"id": "d23_1", "code": "int len = counts.length();", "display": "int len = counts.length();", "indent": 2, "blankAnswer": None, "distractor": True, "reason": "数组的 length 是属性不是方法，不要加括号 ()！String 才是 length()。"},
                ],
                "wrapperPrefix": "public class HeroAction {\n    public void run(Hero hero) {",
                "wrapperSuffix": "    }\n}",
            },
            "isExtension": False,
        },
        {
            "id": "arena-3-1",
            "unitId": 3,
            "order": 1,
            "title": "锻造战士类",
            "subtitle": "类、属性、构造方法与 this",
            "difficulty": 2,
            "xp": 130,
            "optimalLines": 22,
            "goal": "定义 Warrior 类（含 name、power 属性与构造方法），实例化对象并让英雄借助战士之力击败守卫通关。",
            "grid": [
                "#######",
                "#S.*EG#",
                "#######",
            ],
            "doors": [],
            "enemies": [{"x": 4, "y": 1, "name": "铁甲傀儡", "hp": 2, "kind": "golem"}],
            "hints": [
                "构造方法名必须与类名完全相同，且没有返回值类型（连 void 也不能写）。",
                "使用 this.name = name; 区分成员变量与形参。",
            ],
            "starterCode": """class Warrior {
    String name;
    int power;
    Warrior(String name, int power) {
        this.name = name;
        this.power = power;
    }
    void charge(Hero hero) {
        hero.say(name + " 冲锋! 攻击力=" + power);
        for (int i = 0; i < power; i++) {
            hero.attack("right");
        }
    }
}

public class HeroAction {
    public void run(Hero hero) {
        hero.moveRight(2);
        hero.collectGem();
        // TODO: 用 new 创建 Warrior 对象并调用 charge(hero)
        hero.moveRight(2);
    }
}""",
            "solutionCode": """class Warrior {
    String name;
    int power;
    Warrior(String name, int power) {
        this.name = name;
        this.power = power;
    }
    void charge(Hero hero) {
        hero.say(name + " 冲锋! 攻击力=" + power);
        for (int i = 0; i < power; i++) {
            hero.attack("right");
        }
    }
}

public class HeroAction {
    public void run(Hero hero) {
        hero.moveRight(2);
        hero.collectGem();
        Warrior w = new Warrior("亚瑟", 2);
        w.charge(hero);
        hero.moveRight(2);
    }
}""",
            "parsons": {
                "blocks": [
                    {"id": "b31_1", "code": "Warrior w = new Warrior(\"亚瑟\", 2);", "display": "Warrior w = ____ Warrior(\"亚瑟\", 2);", "indent": 2, "blankAnswer": "new", "distractor": False},
                    {"id": "b31_2", "code": "hero.moveRight(2); hero.collectGem();", "display": "hero.moveRight(2); hero.collectGem();", "indent": 2, "blankAnswer": None, "distractor": False},
                    {"id": "b31_3", "code": "w.charge(hero);", "display": "w.charge(hero);", "indent": 2, "blankAnswer": None, "distractor": False},
                    {"id": "b31_4", "code": "hero.moveRight(2);", "display": "hero.moveRight(2);", "indent": 2, "blankAnswer": None, "distractor": False},
                ],
                "distractors": [
                    {"id": "d31_1", "code": "Warrior w = Warrior(\"亚瑟\", 2);", "display": "Warrior w = Warrior(\"亚瑟\", 2);", "indent": 2, "blankAnswer": None, "distractor": True, "reason": "Java 创建对象必须使用 new 关键字。"},
                ],
                "wrapperPrefix": "class Warrior { String name; int power; Warrior(String n, int p) { this.name=n; this.power=p; } void charge(Hero h) { h.say(name); for(int i=0;i<power;i++) h.attack(\"right\"); } }\npublic class HeroAction {\n    public void run(Hero hero) {",
                "wrapperSuffix": "    }\n}",
            },
            "isExtension": False,
        },
        {
            "id": "arena-3-2",
            "unitId": 3,
            "order": 2,
            "title": "皇家金库守卫",
            "subtitle": "private 封装与安全存取款",
            "difficulty": 2,
            "xp": 130,
            "optimalLines": 24,
            "goal": "封装 VaultAccount（private balance），充值并查询余额作为密码开启金库密门。",
            "grid": [
                "#######",
                "#S.*D*G",
                "#######",
            ],
            "doors": [{"x": 4, "y": 1, "code": 150}],
            "enemies": [],
            "hints": [
                "将 balance 设为 private，只允许通过 deposit() / withdraw() 修改余额。",
                "初始 100，存入 80，取出 30，最终余额 150 正好是门锁密码！",
            ],
            "starterCode": """class VaultAccount {
    private int balance;
    VaultAccount(int init) { this.balance = init; }
    void deposit(int amt) { if (amt > 0) balance += amt; }
    void withdraw(int amt) { if (amt > 0 && amt <= balance) balance -= amt; }
    int getBalance() { return balance; }
}

public class HeroAction {
    public void run(Hero hero) {
        VaultAccount acc = new VaultAccount(100);
        // TODO: 存入 80，取出 30，用余额开启密门
        hero.moveRight(2);
        hero.collectGem();
        hero.moveRight();
    }
}""",
            "solutionCode": """class VaultAccount {
    private int balance;
    VaultAccount(int init) { this.balance = init; }
    void deposit(int amt) { if (amt > 0) balance += amt; }
    void withdraw(int amt) { if (amt > 0 && amt <= balance) balance -= amt; }
    int getBalance() { return balance; }
}

public class HeroAction {
    public void run(Hero hero) {
        VaultAccount acc = new VaultAccount(100);
        acc.deposit(80);
        acc.withdraw(30);
        hero.logVar("balance", acc.getBalance());
        hero.moveRight(2);
        hero.collectGem();
        hero.unlockDoor(acc.getBalance());
        hero.moveRight(2);
        hero.collectGem();
        hero.moveRight();
    }
}""",
            "parsons": {
                "blocks": [
                    {"id": "b32_1", "code": "VaultAccount acc = new VaultAccount(100);", "display": "VaultAccount acc = new VaultAccount(100);", "indent": 2, "blankAnswer": None, "distractor": False},
                    {"id": "b32_2", "code": "acc.deposit(80); acc.withdraw(30);", "display": "acc.deposit(80); acc.withdraw(____);", "indent": 2, "blankAnswer": "30", "distractor": False},
                    {"id": "b32_3", "code": "hero.moveRight(2); hero.collectGem();", "display": "hero.moveRight(2); hero.collectGem();", "indent": 2, "blankAnswer": None, "distractor": False},
                    {"id": "b32_4", "code": "hero.unlockDoor(acc.getBalance());", "display": "hero.unlockDoor(acc.____());", "indent": 2, "blankAnswer": "getBalance", "distractor": False},
                    {"id": "b32_5", "code": "hero.moveRight(2); hero.collectGem(); hero.moveRight();", "display": "hero.moveRight(2); hero.collectGem(); hero.moveRight();", "indent": 2, "blankAnswer": None, "distractor": False},
                ],
                "distractors": [
                    {"id": "d32_1", "code": "hero.unlockDoor(acc.balance);", "display": "hero.unlockDoor(acc.balance);", "indent": 2, "blankAnswer": None, "distractor": True, "reason": "balance 是 private 私有属性，外部不能直接访问，须通过 getBalance()！"},
                ],
                "wrapperPrefix": "class VaultAccount { private int balance; VaultAccount(int i){balance=i;} void deposit(int a){balance+=a;} void withdraw(int a){balance-=a;} int getBalance(){return balance;} }\npublic class HeroAction {\n    public void run(Hero hero) {",
                "wrapperSuffix": "    }\n}",
            },
            "isExtension": False,
        },
        {
            "id": "arena-4-1",
            "unitId": 4,
            "order": 1,
            "title": "血脉继承战",
            "subtitle": "extends 继承、super 与 @Override 重写",
            "difficulty": 3,
            "xp": 140,
            "optimalLines": 26,
            "goal": "创建子类 Knight extends Fighter，使用 super 调用父类构造并重写 strike() 双倍斩击守卫。",
            "grid": [
                "#######",
                "#S.*E*G",
                "#######",
            ],
            "doors": [],
            "enemies": [{"x": 4, "y": 1, "name": "暗影骑士", "hp": 2, "kind": "knight"}],
            "hints": [
                "子类构造方法第一行通常用 super(...) 调用父类构造。",
                "Java 的类只能单继承（一个直接父类），但接口支持多继承。",
            ],
            "starterCode": """class Fighter {
    String title;
    Fighter(String title) { this.title = title; }
    void strike(Hero hero) { hero.attack("right"); }
}

class Knight extends Fighter {
    Knight(String title) { super(title); }
    @Override
    void strike(Hero hero) {
        // TODO: 调用 super.strike(hero) 两次完成双倍斩击
    }
}

public class HeroAction {
    public void run(Hero hero) {
        hero.moveRight(2);
        hero.collectGem();
        Fighter f = new Knight("圣光骑士"); // 向上转型
        f.strike(hero);
        hero.moveRight(2);
        hero.collectGem();
        hero.moveRight();
    }
}""",
            "solutionCode": """class Fighter {
    String title;
    Fighter(String title) { this.title = title; }
    void strike(Hero hero) { hero.attack("right"); }
}

class Knight extends Fighter {
    Knight(String title) { super(title); }
    @Override
    void strike(Hero hero) {
        hero.say(title + " 二连斩!");
        super.strike(hero);
        super.strike(hero);
    }
}

public class HeroAction {
    public void run(Hero hero) {
        hero.moveRight(2);
        hero.collectGem();
        Fighter f = new Knight("圣光骑士");
        f.strike(hero);
        hero.moveRight(2);
        hero.collectGem();
        hero.moveRight();
    }
}""",
            "parsons": {
                "blocks": [
                    {"id": "b41_1", "code": "hero.moveRight(2); hero.collectGem();", "display": "hero.moveRight(2); hero.collectGem();", "indent": 2, "blankAnswer": None, "distractor": False},
                    {"id": "b41_2", "code": "Fighter f = new Knight(\"圣光骑士\");", "display": "Fighter f = new ____(\"圣光骑士\");", "indent": 2, "blankAnswer": "Knight", "distractor": False},
                    {"id": "b41_3", "code": "f.strike(hero);", "display": "f.strike(hero);", "indent": 2, "blankAnswer": None, "distractor": False},
                    {"id": "b41_4", "code": "hero.moveRight(2); hero.collectGem(); hero.moveRight();", "display": "hero.moveRight(2); hero.collectGem(); hero.moveRight();", "indent": 2, "blankAnswer": None, "distractor": False},
                ],
                "distractors": [
                    {"id": "d41_1", "code": "class Knight extends Fighter, Hero {}", "display": "class Knight extends Fighter, Hero {}", "indent": 0, "blankAnswer": None, "distractor": True, "reason": "Java 的类只支持单继承，不能同时 extends 两个类！"},
                ],
                "wrapperPrefix": "class Fighter{String title;Fighter(String t){title=t;}void strike(Hero h){h.attack(\"right\");}} class Knight extends Fighter{Knight(String t){super(t);} @Override void strike(Hero h){h.say(title); super.strike(h); super.strike(h);}}\npublic class HeroAction {\n    public void run(Hero hero) {",
                "wrapperSuffix": "    }\n}",
            },
            "isExtension": False,
        },
        {
            "id": "arena-4-2",
            "unitId": 4,
            "order": 2,
            "title": "多态元素军团",
            "subtitle": "抽象类 Companion 与接口 Elemental",
            "difficulty": 3,
            "xp": 150,
            "optimalLines": 28,
            "goal": "定义 FireDragon 与 IceWolf 继承 Companion 并实现 Elemental 接口，放进同一个数组多态调用 summon() 击败双 Boss。",
            "grid": [
                "########",
                "#S.*E*EG",
                "########",
            ],
            "doors": [],
            "enemies": [
                {"x": 4, "y": 1, "name": "冰霜魔像", "hp": 1, "kind": "slime"},
                {"x": 6, "y": 1, "name": "烈焰巨兽", "hp": 1, "kind": "boss"},
            ],
            "hints": [
                "SDK 已提供抽象类 Companion 和接口 Elemental（含 void cast(Hero hero)）。",
                "使用多态数组 Companion[] team = { new FireDragon(), new IceWolf() }; 循环召唤！",
            ],
            "starterCode": """import javacombat.arena.*;

class FireDragon extends Companion implements Elemental {
    public FireDragon() { super("火龙", "fire"); }
    public void skill(Hero hero) { cast(hero); }
    public void cast(Hero hero) { hero.say("烈焰吐息!"); hero.attack("right"); }
}

class IceWolf extends Companion implements Elemental {
    public IceWolf() { super("冰狼", "ice"); }
    public void skill(Hero hero) { cast(hero); }
    public void cast(Hero hero) { hero.say("寒冰爪击!"); hero.attack("right"); }
}

public class HeroAction {
    public void run(Hero hero) {
        Companion[] team = { new FireDragon(), new IceWolf() };
        hero.moveRight(2);
        hero.collectGem();
        // TODO: 召唤 team[0] 击败第一个敌人，前进捡宝石再召唤 team[1]
        hero.summon(team[0]);
        hero.moveRight(2);
        hero.collectGem();
        hero.summon(team[1]);
        hero.moveRight(2);
    }
}""",
            "solutionCode": """import javacombat.arena.*;

class FireDragon extends Companion implements Elemental {
    public FireDragon() { super("火龙", "fire"); }
    public void skill(Hero hero) { cast(hero); }
    public void cast(Hero hero) { hero.say("烈焰吐息!"); hero.attack("right"); }
}

class IceWolf extends Companion implements Elemental {
    public IceWolf() { super("冰狼", "ice"); }
    public void skill(Hero hero) { cast(hero); }
    public void cast(Hero hero) { hero.say("寒冰爪击!"); hero.attack("right"); }
}

public class HeroAction {
    public void run(Hero hero) {
        Companion[] team = { new FireDragon(), new IceWolf() };
        hero.moveRight(2);
        hero.collectGem();
        hero.summon(team[0]);
        hero.moveRight(2);
        hero.collectGem();
        hero.summon(team[1]);
        hero.moveRight(2);
    }
}""",
            "parsons": {
                "blocks": [
                    {"id": "b42_1", "code": "Companion[] team = { new FireDragon(), new IceWolf() };", "display": "Companion[] team = { new FireDragon(), new IceWolf() };", "indent": 2, "blankAnswer": None, "distractor": False},
                    {"id": "b42_2", "code": "hero.moveRight(2); hero.collectGem(); hero.summon(team[0]);", "display": "hero.moveRight(2); hero.collectGem(); hero.summon(team[____]);", "indent": 2, "blankAnswer": "0", "distractor": False},
                    {"id": "b42_3", "code": "hero.moveRight(2); hero.collectGem(); hero.summon(team[1]);", "display": "hero.moveRight(2); hero.collectGem(); hero.summon(team[1]);", "indent": 2, "blankAnswer": None, "distractor": False},
                    {"id": "b42_4", "code": "hero.moveRight(2);", "display": "hero.moveRight(2);", "indent": 2, "blankAnswer": None, "distractor": False},
                ],
                "distractors": [
                    {"id": "d42_1", "code": "Companion c = new Companion(\"默认\", \"none\");", "display": "Companion c = new Companion(\"默认\", \"none\");", "indent": 2, "blankAnswer": None, "distractor": True, "reason": "抽象类不能直接用 new 实例化！"},
                ],
                "wrapperPrefix": "import javacombat.arena.*;\nclass FireDragon extends Companion implements Elemental{public FireDragon(){super(\"火龙\",\"fire\");} public void skill(Hero h){cast(h);} public void cast(Hero h){h.attack(\"right\");}}\nclass IceWolf extends Companion implements Elemental{public IceWolf(){super(\"冰狼\",\"ice\");} public void skill(Hero h){cast(h);} public void cast(Hero h){h.attack(\"right\");}}\npublic class HeroAction {\n    public void run(Hero hero) {",
                "wrapperSuffix": "    }\n}",
            },
            "isExtension": False,
        },
        {
            "id": "arena-e1-1",
            "unitId": 101,
            "order": 1,
            "title": "[拓展] 次元背包 ArrayList",
            "subtitle": "集合泛型动态存取",
            "difficulty": 2,
            "xp": 110,
            "optimalLines": 16,
            "goal": "使用 ArrayList<String> 动态记录沿途收集的 3 件战利品并输出数量。",
            "grid": [
                "#######",
                "#S***G#",
                "#######",
            ],
            "doors": [],
            "enemies": [],
            "hints": [
                "记得 import java.util.ArrayList;",
                "数组 length 固定，ArrayList 用 add() 添加、size() 获取长度。",
            ],
            "starterCode": """import java.util.ArrayList;

public class HeroAction {
    public void run(Hero hero) {
        ArrayList<String> bag = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
            hero.moveRight();
            hero.collectGem();
            bag.add("宝石#" + (i + 1));
        }
        hero.say("背包总数: " + bag.size());
        hero.moveRight();
    }
}""",
            "solutionCode": """import java.util.ArrayList;

public class HeroAction {
    public void run(Hero hero) {
        ArrayList<String> bag = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
            hero.moveRight();
            hero.collectGem();
            bag.add("宝石#" + (i + 1));
        }
        hero.say("背包总数: " + bag.size());
        hero.moveRight();
    }
}""",
            "parsons": {
                "blocks": [
                    {"id": "e1_1", "code": "ArrayList<String> bag = new ArrayList<>();", "display": "ArrayList<String> bag = new ArrayList<>();", "indent": 2, "blankAnswer": None, "distractor": False},
                    {"id": "e1_2", "code": "for (int i = 0; i < 3; i++) { hero.moveRight(); hero.collectGem(); bag.add(\"宝石\"); }", "display": "for (int i = 0; i < 3; i++) { hero.moveRight(); hero.collectGem(); bag.____(\"宝石\"); }", "indent": 2, "blankAnswer": "add", "distractor": False},
                    {"id": "e1_3", "code": "hero.say(\"总数:\" + bag.size()); hero.moveRight();", "display": "hero.say(\"总数:\" + bag.____()); hero.moveRight();", "indent": 2, "blankAnswer": "size", "distractor": False},
                ],
                "distractors": [
                    {"id": "e1_d1", "code": "int n = bag.length;", "display": "int n = bag.length;", "indent": 2, "blankAnswer": None, "distractor": True, "reason": "ArrayList 获取元素个数的方法是 size()，不是 length 属性！"},
                ],
                "wrapperPrefix": "import java.util.ArrayList;\npublic class HeroAction {\n    public void run(Hero hero) {",
                "wrapperSuffix": "    }\n}",
            },
            "isExtension": True,
        },
        {
            "id": "arena-e3-1",
            "unitId": 103,
            "order": 1,
            "title": "[拓展] 二分法定位能量晶核",
            "subtitle": "经典 O(log n) 算法思维",
            "difficulty": 3,
            "xp": 130,
            "optimalLines": 22,
            "goal": "在有序能量数组中使用二分查找找出目标值 42，用它开启晶核密门通关。",
            "grid": [
                "#######",
                "#S.*D*G",
                "#######",
            ],
            "doors": [{"x": 4, "y": 1, "code": 42}],
            "enemies": [],
            "hints": [
                "mid = left + (right - left) / 2 可以避免整数相加溢出。",
                "找到目标 arr[mid] == 42 后调用 hero.unlockDoor(arr[mid]);。",
            ],
            "starterCode": """public class HeroAction {
    public void run(Hero hero) {
        int[] energy = {7, 15, 23, 31, 42, 56, 88};
        int target = 42;
        int left = 0, right = energy.length - 1;
        int found = -1;
        while (left <= right) {
            int mid = left + (right - left) / 2;
            hero.logVar("mid", mid);
            if (energy[mid] == target) { found = energy[mid]; break; }
            else if (energy[mid] < target) left = mid + 1;
            else right = mid - 1;
        }
        hero.moveRight(2);
        hero.collectGem();
        hero.unlockDoor(found);
        hero.moveRight(2);
        hero.collectGem();
        hero.moveRight();
    }
}""",
            "solutionCode": """public class HeroAction {
    public void run(Hero hero) {
        int[] energy = {7, 15, 23, 31, 42, 56, 88};
        int target = 42;
        int left = 0, right = energy.length - 1;
        int found = -1;
        while (left <= right) {
            int mid = left + (right - left) / 2;
            hero.logVar("mid", mid);
            if (energy[mid] == target) { found = energy[mid]; break; }
            else if (energy[mid] < target) left = mid + 1;
            else right = mid - 1;
        }
        hero.moveRight(2);
        hero.collectGem();
        hero.unlockDoor(found);
        hero.moveRight(2);
        hero.collectGem();
        hero.moveRight();
    }
}""",
            "parsons": {
                "blocks": [
                    {"id": "e3_1", "code": "int left = 0, right = energy.length - 1;", "display": "int left = 0, right = energy.length - 1;", "indent": 2, "blankAnswer": None, "distractor": False},
                    {"id": "e3_2", "code": "while (left <= right) { int mid = left + (right - left) / 2; ... }", "display": "while (left ____ right) { /* 折半缩小区间 */ }", "indent": 2, "blankAnswer": "<=", "distractor": False},
                    {"id": "e3_3", "code": "hero.moveRight(2); hero.collectGem(); hero.unlockDoor(found);", "display": "hero.moveRight(2); hero.collectGem(); hero.unlockDoor(found);", "indent": 2, "blankAnswer": None, "distractor": False},
                    {"id": "e3_4", "code": "hero.moveRight(2); hero.collectGem(); hero.moveRight();", "display": "hero.moveRight(2); hero.collectGem(); hero.moveRight();", "indent": 2, "blankAnswer": None, "distractor": False},
                ],
                "distractors": [
                    {"id": "e3_d1", "code": "int mid = (left + right) % 2;", "display": "int mid = (left + right) % 2;", "indent": 2, "blankAnswer": None, "distractor": True, "reason": "求中点应该除以 2（/ 2），而不是取余 % 2！"},
                ],
                "wrapperPrefix": "public class HeroAction {\n    public void run(Hero hero) {",
                "wrapperSuffix": "    }\n}",
            },
            "isExtension": True,
        },
    ]


def build_extension_questions() -> List[Dict[str, Any]]:
    return [
        {
            "id": "ext1_q01",
            "source": "拓展秘境 E1",
            "paperId": "ext-1",
            "type": "mcq",
            "unitId": 101,
            "stem": "【拓展】ArrayList<String> 获取当前元素个数应调用哪个方法？",
            "options": [
                {"key": "A", "text": "list.length"},
                {"key": "B", "text": "list.length()"},
                {"key": "C", "text": "list.size()"},
                {"key": "D", "text": "list.count()"},
            ],
            "answer": "C",
            "acceptedAnswers": ["C"],
            "images": [],
            "explanation": "三者经典区分：数组用 .length 属性；String 用 .length() 方法；集合（ArrayList/HashMap）用 .size() 方法。",
            "variantGroupId": "ext1_q01",
            "isExtension": True,
        },
        {
            "id": "ext1_q02",
            "source": "拓展秘境 E1",
            "paperId": "ext-1",
            "type": "mcq",
            "unitId": 101,
            "stem": "【拓展】想要用“英雄名 → 战力值”做 O(1) 快速查询，最合适使用哪个集合类？",
            "options": [
                {"key": "A", "text": "ArrayList<String>"},
                {"key": "B", "text": "HashMap<String, Integer>"},
                {"key": "C", "text": "String[]"},
                {"key": "D", "text": "FileReader"},
            ],
            "answer": "B",
            "acceptedAnswers": ["B"],
            "images": [],
            "explanation": "HashMap 存储 Key-Value 键值对，按 Key 查找的平均时间复杂度为 O(1)。注意泛型只能填引用类型（Integer 而非 int）。",
            "variantGroupId": "ext1_q02",
            "isExtension": True,
        },
        {
            "id": "ext2_q01",
            "source": "拓展秘境 E2",
            "paperId": "ext-2",
            "type": "tf",
            "unitId": 102,
            "stem": "【拓展】使用 try (BufferedReader br = ...) 的 try-with-resources 语法，离开 try 块后会自动关闭资源，无需手写 finally close()。",
            "options": [{"key": "T", "text": "正确 (√)"}, {"key": "F", "text": "错误 (×)"}],
            "answer": True,
            "acceptedAnswers": ["true"],
            "images": [],
            "explanation": "凡是实现了 AutoCloseable 接口的流或数据库连接，都可以放进 try(...) 括号中自动安全关闭。",
            "variantGroupId": "ext2_q01",
            "isExtension": True,
        },
        {
            "id": "ext2_q02",
            "source": "拓展秘境 E2",
            "paperId": "ext-2",
            "type": "mcq",
            "unitId": 102,
            "stem": "【拓展】在 Swing 中为按钮绑定点击事件，以下哪种是现代 Lambda 写法？",
            "options": [
                {"key": "A", "text": "btn.addActionListener(e -> System.out.println(\"Clicked\"));"},
                {"key": "B", "text": "btn.addActionListener(new ActionListener());"},
                {"key": "C", "text": "btn.onClick = () -> {};"},
                {"key": "D", "text": "btn.click(function(){});"},
            ],
            "answer": "A",
            "acceptedAnswers": ["A"],
            "images": [],
            "explanation": "ActionListener 是只有一个抽象方法的函数式接口，可用 e -> ... 一行替代冗长的匿名内部类！",
            "variantGroupId": "ext2_q02",
            "isExtension": True,
        },
        {
            "id": "ext3_q01",
            "source": "拓展秘境 E3",
            "paperId": "ext-3",
            "type": "mcq",
            "unitId": 103,
            "stem": "【拓展】运行报错 Exception in thread \"main\" java.lang.NullPointerException: Cannot invoke \"String.length()\" because \"s\" is null，最直接的原因是？",
            "options": [
                {"key": "A", "text": "数组下标超出长度"},
                {"key": "B", "text": "变量 s 的引用为 null 却调用了它的方法"},
                {"key": "C", "text": "代码末尾少了分号"},
                {"key": "D", "text": "除数为 0"},
            ],
            "answer": "B",
            "acceptedAnswers": ["B"],
            "images": [],
            "explanation": "JDK 14+ 提供精准的空指针报错提示，直接告诉你哪个变量（\"s\"）为 null，养成先看行号和 because 后的习惯 5 秒即可定位 Bug！",
            "variantGroupId": "ext3_q01",
            "isExtension": True,
        },
        {
            "id": "ext3_q02",
            "source": "拓展秘境 E3",
            "paperId": "ext-3",
            "type": "fill",
            "unitId": 103,
            "stem": "【拓展】二分查找算法的前提条件是待查找数组必须______。",
            "options": [],
            "answer": "有序",
            "acceptedAnswers": ["有序", "已排序", "升序或降序"],
            "images": [],
            "explanation": "只有数组有序，才能每次比较中间值后放心丢弃一半区间，实现 O(log n) 查找效率。",
            "variantGroupId": "ext3_q02",
            "isExtension": True,
        },
    ]


def build_extension_labs() -> List[Dict[str, Any]]:
    return [
        {
            "id": "ext-lab-1",
            "unitId": 101,
            "title": "[拓展] HashMap 统计怪物掉落频次",
            "sourceType": "extension",
            "mode": "console_oop",
            "prompt": "使用 `HashMap<String, Integer>` 统计数组 `{\"宝石\",\"药水\",\"宝石\",\"金币\",\"宝石\"}` 中每种物品的出现次数并打印。",
            "mainClass": "LootCounter",
            "referenceFiles": [],
            "solutionCode": """import java.util.HashMap;

public class LootCounter {
    public static void main(String[] args) {
        String[] drops = {"宝石", "药水", "宝石", "金币", "宝石"};
        HashMap<String, Integer> map = new HashMap<>();
        for (String item : drops) {
            map.put(item, map.getOrDefault(item, 0) + 1);
        }
        System.out.println("掉落统计: " + map);
        System.out.println("宝石数量: " + map.get("宝石"));
    }
}""",
            "skeletonCode": """import java.util.HashMap;

public class LootCounter {
    public static void main(String[] args) {
        String[] drops = {"宝石", "药水", "宝石", "金币", "宝石"};
        HashMap<String, Integer> map = new HashMap<>();
        // TODO: 遍历 drops 并使用 map.getOrDefault 累加次数
        System.out.println("宝石数量: " + map.get("宝石"));
    }
}""",
            "parsons": {
                "blocks": [
                    {"id": "el1_1", "code": "HashMap<String, Integer> map = new HashMap<>();", "display": "HashMap<String, Integer> map = new HashMap<>();", "indent": 2, "blankAnswer": None, "distractor": False},
                    {"id": "el1_2", "code": "for (String item : drops) {", "display": "for (String item : drops) {", "indent": 2, "blankAnswer": None, "distractor": False},
                    {"id": "el1_3", "code": "    map.put(item, map.getOrDefault(item, 0) + 1);", "display": "map.put(item, map.getOrDefault(item, ____) + 1);", "indent": 3, "blankAnswer": "0", "distractor": False},
                    {"id": "el1_4", "code": "}", "display": "}", "indent": 2, "blankAnswer": None, "distractor": False},
                    {"id": "el1_5", "code": 'System.out.println("宝石数量: " + map.get("宝石"));', "display": 'System.out.println("宝石数量: " + map.get("宝石"));', "indent": 2, "blankAnswer": None, "distractor": False},
                ],
                "distractors": [],
            },
            "oopChecks": [],
            "stdin": "",
            "expectedContains": ["3"],
            "xp": 100,
            "isExtension": True,
        },
        {
            "id": "ext-lab-2",
            "unitId": 102,
            "title": "[拓展] 现代 record 数据类与 Lambda 筛选",
            "sourceType": "extension",
            "mode": "console_oop",
            "prompt": "使用 Java `record HeroCard(String name, int power)` 与 `removeIf`/Lambda 筛选出战力 ≥ 50 的英雄并打印。",
            "mainClass": "ModernJavaDemo",
            "referenceFiles": [],
            "solutionCode": """import java.util.*;

record HeroCard(String name, int power) {}

public class ModernJavaDemo {
    public static void main(String[] args) {
        List<HeroCard> list = new ArrayList<>(List.of(
            new HeroCard("史莱姆", 15),
            new HeroCard("圣光骑士", 85),
            new HeroCard("烈焰法师", 92)
        ));
        list.removeIf(h -> h.power() < 50);
        list.forEach(h -> System.out.println(h.name() + ":" + h.power()));
    }
}""",
            "skeletonCode": """import java.util.*;

record HeroCard(String name, int power) {}

public class ModernJavaDemo {
    public static void main(String[] args) {
        List<HeroCard> list = new ArrayList<>(List.of(
            new HeroCard("史莱姆", 15),
            new HeroCard("圣光骑士", 85),
            new HeroCard("烈焰法师", 92)
        ));
        // TODO: 用 removeIf 与 Lambda 过滤战力 < 50 的角色并打印
    }
}""",
            "parsons": {
                "blocks": [
                    {"id": "el2_1", "code": "list.removeIf(h -> h.power() < 50);", "display": "list.removeIf(h -> h.power() < ____);", "indent": 2, "blankAnswer": "50", "distractor": False},
                    {"id": "el2_2", "code": 'list.forEach(h -> System.out.println(h.name() + ":" + h.power()));', "display": 'list.forEach(h -> System.out.println(h.name() + ":" + h.power()));', "indent": 2, "blankAnswer": None, "distractor": False},
                ],
                "distractors": [],
            },
            "oopChecks": [],
            "stdin": "",
            "expectedContains": ["圣光骑士"],
            "xp": 110,
            "isExtension": True,
        },
    ]


def classify_question_kp(q: Dict[str, Any], unit_cards: List[Dict[str, Any]]) -> Dict[str, Any]:
    """Match a question to its best-fitting micro-lesson card within the same unit."""
    parts = [str(q.get("stem", "")), str(q.get("answer", "")), str(q.get("explanation", ""))]
    for opt in (q.get("options") or []):
        parts.append(str(opt.get("text", "")))
    haystack = " ".join(parts).lower()

    best_card = unit_cards[0]
    best_score = -1.0
    for card in unit_cards:
        score = 0.0
        for kw in card.get("keywords", []):
            k = kw.lower()
            if k and k in haystack:
                score += 1.0 + min(2.0, len(k) / 8.0)
        if score > best_score:
            best_score = score
            best_card = card
    return best_card


def build_curriculum(questions: List[Dict[str, Any]], labs: List[Dict[str, Any]], arenas: List[Dict[str, Any]]) -> Dict[str, Any]:
    units_meta = [
        {
            "id": 1,
            "slug": "unit-1",
            "title": "单元 1 · Java 开发入门",
            "templeName": "第一殿 · 初火觉醒",
            "badgeColor": "#F59E0B",
            "icon": "/coco-assets/pages/play/duck_anya.png",
            "summary": "Java 起源/平台、JDK/JRE/JVM、javac 编译流程、环境变量、源文件结构与 main 入口",
            "isExtension": False,
            "cards": [
                {
                    "id": "u1-c1",
                    "title": "Java 起源、特点与三大技术平台",
                    "examTag": "核心基础",
                    "diagramType": "jvm_flow",
                    "plainExplain": "Java 就像一款通用世界语：当年 Sun 公司设计它，就是想让同一套代码在 Windows、Mac、Linux 甚至小家电上都能跑起来。",
                    "bullets": [
                        "Java 由 **Sun 公司**于 **1995 年 5 月**推出（后被 Oracle 收购）",
                        "核心特点：++完全面向对象、跨平台、健壮安全、自动垃圾回收++（==不是面向过程==）",
                        "三大技术平台：**Java SE**（桌面/基础）、**Java EE**（企业/Web）、**Java ME**（嵌入式/移动）",
                        "常见干扰项：==没有 Java NE==，也不是 C++ 的超集",
                    ],
                    "codeExample": "// 三大平台定位速记：\n// Java SE -> 标准版（本课程全部考点）\n// Java EE -> 企业版（网站/后端）\n// Java ME -> 微型版（嵌入式/旧手机）",
                    "trap": "考场陷阱：选择题常把 ==Java NE== 混入三大平台，或把 Java 特点写成“面向过程”！",
                    "keywords": ["1995", "sun", "特点", "平台", "版本", "se", "ee", "me", "面向对象", "起源"],
                },
                {
                    "id": "u1-c2",
                    "title": "JDK / JRE / JVM 与编译运行全流程",
                    "examTag": "必考高频",
                    "diagramType": "jvm_flow",
                    "plainExplain": "把代码比作菜谱：.java 是你写的中文菜谱，javac 是翻译官，.class 是通用图解菜谱，JVM 就是各地厨房的厨师长！",
                    "bullets": [
                        "包含关系（俄式套娃）：++JDK ⊃ JRE ⊃ JVM++（开发装 **JDK**，只运行装 **JRE**）",
                        "`JVM` 全称 **Java 虚拟机**，正是各系统对应的 JVM 实现了 ++一次编译，到处运行++",
                        "编译：命令 `javac.exe` 把 `.java` 源文件编成 `.class` **字节码文件**",
                        "运行：命令 `java.exe` 启动 JVM 解释执行字节码（==运行时不加 .class 后缀==）",
                        "目录与环境变量：`javac`/`java` 放在 JDK 的 **`bin` 目录**（==不是 lib==）；`Path` 配 `%JAVA_HOME%\\bin`，`CLASSPATH` 常配 `.;%JAVA_HOME%\\lib`",
                    ],
                    "codeExample": "javac HelloWorld.java   // 编译生成 HelloWorld.class\njava HelloWorld         // 运行（千万不要加 .class！）",
                    "trap": "考场陷阱：==编译器是 javac.exe==，==解释执行器是 java.exe==，判断题极爱把两者写反！",
                    "keywords": ["jdk", "jre", "jvm", "虚拟机", "javac", "java.exe", "编译", ".class", "字节码", "跨平台", "path", "classpath", "bin", "lib", "环境变量"],
                },
                {
                    "id": "u1-c3",
                    "title": "源文件结构与 main 入口铁律",
                    "examTag": "必考高频",
                    "diagramType": "jvm_flow",
                    "plainExplain": "每个 Java 程序都必须有一扇“检票正门”叫做 main，电脑一启动就会直奔这扇门开始执行第一行代码。",
                    "bullets": [
                        "标准源文件顺序：① `package` 包声明（第一条有效语句）→ ② `import` 导包 → ③ `class` 类定义",
                        "一个 `.java` 文件可写**多个类**，但 ==至多有一个 public class==",
                        "若有 `public class`，其类名必须与文件名 ++完全一致（严格区分大小写）++",
                        "入口签名铁律：`public static void main(String[] args)`，返回类型必须是 **`void`**",
                    ],
                    "codeExample": "public class HelloWorld {              // 文件名必须是 HelloWorld.java\n    public static void main(String[] args) {\n        System.out.println(\"Hello Java!\");\n    }\n}",
                    "trap": "考场陷阱：==main 方法返回值是 void==（不是 int），且 Java **严格区分大小写**！",
                    "keywords": ["main", "入口", "public class", "文件名", "源文件", "扩展名", ".java", "package", "程序的结构", "返回类型"],
                },
            ],
        },
        {
            "id": 2,
            "slug": "unit-2",
            "title": "单元 2 · Java 编程基础",
            "templeName": "第二殿 · 秩序迷宫",
            "badgeColor": "#3B82F6",
            "icon": "/coco-assets/pages/play/duck_okar.png",
            "summary": "标识符/关键字、8 大基本类型与转换、运算符陷阱、分支循环、一/二维数组全考点",
            "isExtension": False,
            "cards": [
                {
                    "id": "u2-c1",
                    "title": "标识符、关键字、注释与导包",
                    "examTag": "必考高频",
                    "diagramType": "jvm_flow",
                    "plainExplain": "标识符就是给变量、方法起名字；规则很简单：只能用字母、数字、下划线 _ 和美元符 $，而且不能拿数字打头。",
                    "bullets": [
                        "合法标识符：只能含**字母、数字、`_`、`$`**, ++不能以数字开头++，==不能包含空格/减号/关键词==",
                        "关键字全是**小写**：`TRUE`、`FALSE`、`NULL`、`String`、`main` ==都不是关键字==",
                        "注释三种：单行 `//`、多行 `/* */`、文档注释 `/** */`（注释不参与编译）",
                        "导包用 `import`（如 `import java.util.Scanner;`），声明当前包用 **`package`**（首行）",
                    ],
                    "codeExample": "package demo;                 // 声明包（必须在第一行）\nimport java.util.Scanner;     // 导入工具类\nint _score = 95, $bonus = 5;  // 合法标识符",
                    "trap": "考场陷阱：==TRUE、String、main、System 都不是关键字==；`2abc`、`class`、`my-var` 都是非法标识符！",
                    "keywords": ["标识符", "关键字", "保留字", "注释", "package", "import", "命名"],
                },
                {
                    "id": "u2-c2",
                    "title": "8 大基本数据类型与类型转换",
                    "examTag": "必考高频",
                    "diagramType": "array_dims",
                    "plainExplain": "不同类型的变量就像不同大小的收纳盒：小盒倒进大盒（自动转换）稳稳当当；大盒硬塞进小盒（强制转换）可能会洒出来丢失精度。",
                    "bullets": [
                        "**整数 4 种**：`byte`(1B)、`short`(2B)、`int`(4B)、`long`(8B，字面量加 `L`)",
                        "**小数 2 种**：`float`(4B，加 **`f`/`F`**)、`double`(8B，==小数默认 double==)",
                        "**字符与布尔**：`char`(2 字节 / **16 位 Unicode**，必须用++单引号++ `'a'`)、`boolean`(仅 `true`/`false`)",
                        "转换规则：小→大++自动转换++（`byte→short→int→long→float→double`）；大→小须**强制转换** `(int) 3.9` 结果为 `3`",
                    ],
                    "codeExample": "float pi = 3.14f;     // 不加 f 会报错（默认 double）\nchar ch = 'A';        // 单引号放 1 个字符；\"A\" 是 String\nint n = (int) 3.9;    // 强制转换直接截断小数 -> 3",
                    "trap": "考场陷阱：==float f = 3.14;== 编译报错！==String s = 'a';== 编译报错！`char` 占 **2 字节 16 位**！",
                    "keywords": ["byte", "short", "int", "long", "float", "double", "char", "boolean", "转换", "强制", "自动", "变量定义", "unicode", "单引号", "双引号", "数据类型", "浮点"],
                },
                {
                    "id": "u2-c3",
                    "title": "运算符高频陷阱与表达式求值",
                    "examTag": "易混高危",
                    "diagramType": "array_dims",
                    "plainExplain": "Java 读表达式是从左到右算的：遇到整数相除直接砍掉小数，遇到字符串加号立马变成“拼接胶水”。",
                    "bullets": [
                        "整数除法：==`5 / 2` 结果是 `2`==（想得 `2.5` 需写 `5.0 / 2`）；`%` 求余结果符号跟**被除数**走",
                        "赋值 vs 比较：**`=` 是赋值**，**`==` 才是判断是否相等**；`boolean` 不能和 `0/1` 混用",
                        "自增：`++i` ++先加再用++，`i++` ++先用再加++",
                        "短路逻辑：`&&` 左假右不执行，`||` 左真右不执行；字符串 `+` 拼接：`\"12+13\"` 原样输出需加引号",
                    ],
                    "codeExample": "System.out.println(5 / 2);         // 2\nSystem.out.println(\"12+13\");       // 12+13\nSystem.out.println(\"a=\" + 1 + 2);  // a=12（从左到右拼接）\nSystem.out.println(1 + 2 + \"a\");   // 3a",
                    "trap": "考场陷阱：读程序题最爱考 `\"a=\" + 1 + 2` 得 `a=12` 而不是 `a=3`，以及 `i++` 先取值后自增！",
                    "keywords": ["运算符", "除法", "取余", "==", "自增", "++", "--", "短路", "&&", "||", "12+13", "拼接", "三元", "优先级", "相等"],
                },
                {
                    "id": "u2-c4",
                    "title": "分支结构（if / switch）与循环控制",
                    "examTag": "读程必考",
                    "diagramType": "exception_flow",
                    "plainExplain": "if 是岔路口二选一；switch 像电梯楼层按钮，如果忘了写 break（关门），程序就会一直往下“穿透”执行后面楼层！",
                    "bullets": [
                        "`if / else if / else` 条件表达式必须是 **`boolean` 类型**（==不能写 `if (1)`==）",
                        "`switch` 匹配后若**漏写 `break`**，会发生 ++case 穿透++，继续执行后续分支直到遇 `break`",
                        "循环三兄弟：`for`（已知次数）、`while`（先判后做）、`do-while`（++至少执行 1 次++，末尾有 `;`）",
                        "跳转关键字：**`break`** 跳出整个当前循环，`continue` 跳过**本次**剩余语句进入下一轮",
                    ],
                    "codeExample": "int number = 9;\nswitch (number) {\n    case 9:  System.out.print(\"A\"); // 没有 break -> 继续穿透!\n    case 10: System.out.print(\"B\"); break;\n} // 输出: AB",
                    "trap": "考场陷阱：==switch 漏写 break 会发生穿透==；`do { ... } while (cond);` 末尾**必须有分号**！",
                    "keywords": ["if", "else", "switch", "case", "break", "continue", "for", "while", "do-while", "循环", "分支", "穿透"],
                },
                {
                    "id": "u2-c5",
                    "title": "一维/二维数组声明、下标与 length",
                    "examTag": "必考高频",
                    "diagramType": "array_dims",
                    "plainExplain": "数组就是一排编号从 0 开始的储物柜；二维数组则是“一排套着一排”的大柜子，外层数有几行，内层数每行有几格。",
                    "bullets": [
                        "合法声明：`int[] a;` 或 `int a[];`；**`int[] a, b[];`** → `a` 是++一维++，`b` 是++二维++",
                        "禁止写法：==`int a[20];` 编译报错==！长度只能在 `new int[20]` 创建时指定",
                        "下标范围：**`0` 到 `length - 1`**，访问 `arr[arr.length]` 会抛 ==ArrayIndexOutOfBoundsException==",
                        "长度区分：数组用 **`a.length`（属性无括号）**，字符串用 `s.length()`（方法），集合用 `list.size()`",
                        "二维数组：`int[][] b = new int[3][6];` → ++`b.length == 3`（行数）++，`b[0].length == 6`（列数）",
                    ],
                    "codeExample": "int[] a = new int[5];            // 下标 0..4, a.length == 5\nint[][] b = new int[3][6];       // b.length == 3, b[0].length == 6\nint[][] t = {{1,2,3}, {4,5,6}};  // t[1][2] == 6",
                    "trap": "考场陷阱：==数组长度是 `.length` 不带括号==，下标从 `0` 开始，长度为 `10` 的数组下标是 **`0~9`**（==不是 0~10==）！",
                    "keywords": ["数组", "二维", "一维", "length", "下标", "越界", "int[]", "char arr", "new int["],
                },
            ],
        },
        {
            "id": 3,
            "slug": "unit-3",
            "title": "单元 3 · 面向对象（上）",
            "templeName": "第三殿 · 万物塑形",
            "badgeColor": "#8B5CF6",
            "icon": "/coco-assets/pages/play/duck_hattori.png",
            "summary": "类与对象内存模型、封装访问修饰符、构造方法与重载、this 与 static 核心规则",
            "isExtension": False,
            "cards": [
                {
                    "id": "u3-c1",
                    "title": "类与对象、栈/堆内存与参数传递",
                    "examTag": "必考高频",
                    "diagramType": "memory_stack_heap",
                    "plainExplain": "类（class）是造房子的图纸，对象（new 出来的实例）才是住人的真房子；栈里存着房子钥匙（地址），堆里建着真房子。",
                    "bullets": [
                        "关系：**类是对象的抽象（模板），对象是类的具体实例**",
                        "内存划分：**栈（Stack）**存局部变量与对象引用地址；**堆（Heap）**存 `new` 出的对象实例与成员变量",
                        "Java 使用 **`new`** 创建对象，==没有 `free`/`delete` 关键字==，由 **GC 垃圾回收器**自动回收",
                        "参数传递：基本类型传递**值拷贝**（改形参不影响实参）；引用类型传递**地址拷贝**（通过引用改属性会影响原对象）",
                    ],
                    "codeExample": "Hero h = new Hero();  // h(地址)在栈，Hero 对象在堆\nh.hp = 100;           // 通过引用修改堆内属性",
                    "trap": "考场陷阱：方法里把引用参数重新 `new` 赋值，==不会改变调用方原引用指向的对象==！",
                    "keywords": ["类与对象", "栈", "堆", "内存", "new", "free", "gc", "垃圾回收", "值传递", "引用传递", "实例化"],
                },
                {
                    "id": "u3-c2",
                    "title": "封装、private 与四大访问控制符",
                    "examTag": "易混高危",
                    "diagramType": "memory_stack_heap",
                    "plainExplain": "封装就像给银行金库装门禁：把余额属性锁成 private（私有），外面只能走合规的存取款方法（getter/setter）来操作。",
                    "bullets": [
                        "访问权限从小到大：**`private` → 默认(包权限) → `protected` → `public`**",
                        "`private` 仅限**本类内部**访问；默认权限同包可访；`protected` 同包+不同包子类可访；`public` 任意处可访",
                        "主类（顶层类）的类头修饰符只能用 **`public` 或 默认**（==不能用 `private`/`protected`==）",
                        "封装规范：属性 `private` 私有化，对外提供 `public getXxx()` / `setXxx()` 方法进行校验",
                    ],
                    "codeExample": "public class Student {\n    private int age;                        // 外部不能直接改\n    public void setAge(int age) {\n        if (age >= 0) this.age = age;       // 安全校验\n    }\n}",
                    "trap": "考场陷阱：选择题常问“主类/顶层类可用的访问控制符”——++只有 `public`（和默认）++，==没有 `private`/`protected`==！",
                    "keywords": ["封装", "private", "protected", "public", "访问控制", "权限", "主类", "类头", "getter", "setter"],
                },
                {
                    "id": "u3-c3",
                    "title": "构造方法与方法重载（Overload）",
                    "examTag": "必考高频",
                    "diagramType": "memory_stack_heap",
                    "plainExplain": "构造方法就是对象出生时的“初始化仪式”，连 void 也不能写；重载就是同一个类里起几个同名方法，靠参数不同来区分。",
                    "bullets": [
                        "构造方法三铁律：① ++方法名与类名完全相同++；② **没有返回类型**（==连 `void` 也不能写==）；③ 只能通过 **`new`** 调用",
                        "构造方法++有方法体++，主要作用是**初始化新对象的成员变量**",
                        "未手写任何构造时编译器赠送默认无参构造；==一旦手写有参构造，默认无参构造就消失==",
                        "**重载（Overload）**：++同一类中 + 方法名相同 + 参数列表不同++（个数/类型/顺序不同，与返回值类型无关）",
                    ],
                    "codeExample": "class Dog {\n    String name;\n    Dog() { this(\"无名\"); }        // 无参构造（无 void！）\n    Dog(String n) { this.name = n; } // 重载：参数列表不同\n}",
                    "trap": "考场陷阱：==只靠返回值不同不算重载==！==构造方法只有方法头没有方法体==是错的！",
                    "keywords": ["构造方法", "构造器", "重载", "overload", "同名", "参数列表", "无参", "有参", "void"],
                },
                {
                    "id": "u3-c4",
                    "title": "this 引用与 static 静态成员",
                    "examTag": "易混高危",
                    "diagramType": "memory_stack_heap",
                    "plainExplain": "static 属于“整个班级的黑板”，大家共用一份，直接喊类名就能用；实例变量属于“每个学生自己的课本”，得先 new 出学生才有。",
                    "bullets": [
                        "**`this`** 指向++当前对象本身++，常用于区分同名成员与形参（`this.name = name;`）及调本类其他构造",
                        "**`static`** 修饰类变量/类方法，所有对象**共享同一份**，推荐直接用 **`类名.成员`** 调用",
                        "铁律：==`static` 方法不能直接访问非静态实例变量/实例方法/ `this` / `super`==",
                        "实例变量==不用== `static` 声明；`static` 变量随类加载存在，早于任何对象创建",
                    ],
                    "codeExample": "class Counter {\n    static int total = 0;         // 类变量（共享）\n    int id;                       // 实例变量（每人一份）\n    static void show() {\n        System.out.println(total);// OK!\n        // System.out.println(id);// 编译报错！\n    }\n}",
                    "trap": "考场陷阱：==类方法既可以访问类变量也可以访问实例变量==是错的！题目要求“用类名直接调用方法”必须加 **`static`**！",
                    "keywords": ["static", "静态", "类方法", "类变量", "实例变量", "this", "类名"],
                },
            ],
        },
        {
            "id": 4,
            "slug": "unit-4",
            "title": "单元 4 · 面向对象（下）",
            "templeName": "第四殿 · 血脉与契约",
            "badgeColor": "#EC4899",
            "icon": "/coco-assets/pages/play/duck_ida.png",
            "summary": "继承 extends、super、重写 Override、final、抽象类/接口对比、多态与转型（占比最高 248 题）",
            "isExtension": False,
            "cards": [
                {
                    "id": "u4-c1",
                    "title": "继承 extends、Object 根类与 super",
                    "examTag": "必考高频",
                    "diagramType": "oop_polymorphism",
                    "plainExplain": "继承就是“徒弟拜师学艺”：Java 规定一个类只能拜一位亲师父（单继承），但可以考很多职业证书（多实现接口）。",
                    "bullets": [
                        "Java 类间继承是 ++单继承++（用 **`extends`**），所有类默认直接或间接继承 **`java.lang.Object`**",
                        "子类**不能继承**父类的 `private` 成员（可通过公有方法间接访问）和构造方法",
                        "**`super`** 代表父类引用：调父类构造方法 `super(...)` ==必须放在子类构造方法第一行==",
                        "构造执行顺序：创建子类对象时，++先执行父类构造，再执行子类构造++",
                    ],
                    "codeExample": "class Animal { Animal(String n) {} }\nclass Dog extends Animal {\n    Dog(String n) {\n        super(n);   // 必须在第一行！\n    }\n}",
                    "trap": "考场陷阱：Java ==不支持类的多继承==（不能 `class C extends A, B`），`super()` 和 `this()` 不能同时放第一行！",
                    "keywords": ["继承", "extends", "单继承", "object", "super", "父类", "子类", "第一行"],
                },
                {
                    "id": "u4-c2",
                    "title": "方法重写（Override） vs 重载（Overload）",
                    "examTag": "简答/读程必考",
                    "diagramType": "oop_polymorphism",
                    "plainExplain": "重载是“我自己会好几种同名绝招”；重写是“徒弟把师父的同名绝招改良升级了”，招式名和参数必须一模一样。",
                    "bullets": [
                        "**重写（Override / 覆盖）**：发生在++父子类之间++，方法名、参数列表必须**完全一致**",
                        "重写规则：“两同两小一大” → 访问权限 ++只能更宽松或相同++（==不能更严格==），抛出异常不能更大",
                        "==`private`、`final`、`static` 方法不能被重写==",
                        "**简答必背对比**：重载=同一类+参数不同；重写=父子类+签名一致+实现多态（建议加 `@Override`）",
                    ],
                    "codeExample": "class Parent { protected void speak() {} }\nclass Child extends Parent {\n    @Override\n    public void speak() { System.out.println(\"Hi\"); } // 权限变大 OK!\n}",
                    "trap": "考场陷阱：父类是 `public void f()`，子类写成 `void f()`（默认权限变小）会 ==直接编译报错==！",
                    "keywords": ["重写", "覆盖", "override", "overload", "两同两小一大", "访问权限", "区别"],
                },
                {
                    "id": "u4-c3",
                    "title": "final 关键字三大封锁规则",
                    "examTag": "必考高频",
                    "diagramType": "oop_polymorphism",
                    "plainExplain": "final 就像贴上“终稿封条”：贴在类上不能有徒弟，贴在方法上不能改配方，贴在变量上就变成铁打的常量。",
                    "bullets": [
                        "**`final` 修饰类**：++不能被继承++（如 `String` 类就是 `final`）",
                        "**`final` 修饰方法**：++不能被子类重写++（但**普通类里也可以有 `final` 方法**）",
                        "**`final` 修饰变量**：成为**常量**，==只能赋值一次，之后不可更改==",
                        "常见判断题：==“最终方法只能存在于最终类中”是错误的！==",
                    ],
                    "codeExample": "final class Locked {}                  // 不能 extends Locked\nclass Base {\n    final int MAX = 100;               // 常量，不可修改\n    final void rule() {}               // 子类不能重写 rule()\n}",
                    "trap": "考场陷阱：==“final 方法只能写在 final 类里”必错==！`final` 变量赋值一次后不能再改！",
                    "keywords": ["final", "最终类", "最终方法", "常量", "不能被继承", "不能重写"],
                },
                {
                    "id": "u4-c4",
                    "title": "抽象类（abstract） vs 接口（interface）",
                    "examTag": "简答/挑错必考",
                    "diagramType": "oop_polymorphism",
                    "plainExplain": "抽象类是“半成品图纸”，可以有已写好的普通方法；接口是“职业合同”，规定你必须会干哪些活，一个类可以同时签多份合同。",
                    "bullets": [
                        "二者共同点：==都不能用 `new` 直接实例化==；抽象方法**没有方法体**（以 `;` 结尾）",
                        "抽象类规则：含抽象方法的类必声明 `abstract`；抽象类**可以有**普通方法/构造/变量；==抽象方法不能配 `final`/`private`/`static`==",
                        "接口成员默认：所有属性默认 **`public static final`** 常量；所有抽象方法默认 **`public abstract`**",
                        "关键字：类实现接口用 **`implements`**（可多实现）；接口继承接口用 **`extends`**（++可多继承++）",
                        "实现类若不把接口/抽象类的全部抽象方法实现完，则该类自己也必须声明为 **`abstract`**",
                    ],
                    "codeExample": "interface USB {                   // 默认 public abstract\n    int VOLT = 5;                 // 默认 public static final\n    void transfer();\n}\nclass UDisk implements USB {      // implements 实现接口\n    public void transfer() {}     // 必须是 public!\n}",
                    "trap": "考场陷阱：类实现接口写成 `extends` 必错！实现接口方法漏写 `public`（权限变小）必错！`abstract` 与 `final/private/static` ==水火不容==！",
                    "keywords": ["抽象", "abstract", "接口", "interface", "implements", "usb", "u盘", "抽象方法", "不能实例化", "常量"],
                },
                {
                    "id": "u4-c5",
                    "title": "多态、动态绑定与类型转型",
                    "examTag": "读程必考",
                    "diagramType": "oop_polymorphism",
                    "plainExplain": "多态就像“同一张宠物卡”：今天里面装的是狗调用叫声就汪汪，明天装的是猫调用叫声就喵喵。",
                    "bullets": [
                        "三大前提：① **有继承/实现关系**；② **有方法重写**；③ **父类引用指向子类对象**",
                        "向上转型：`Parent p = new Child();` ++天然合法++",
                        "执行口诀：**编译看左边（父类），运行看右边（子类）** → 调重写方法时执行++子类版本++（动态绑定）",
                        "向下转型：`(Child) p` 需强转，先用 **`p instanceof Child`** 判断可避免 `ClassCastException`",
                        "面向对象四大/三大特性：**封装、继承、多态**（加上**抽象**为四大特性）",
                    ],
                    "codeExample": "Animal a = new Dog();           // 向上转型\na.speak();                      // 执行 Dog 的 speak()!\nif (a instanceof Dog) {\n    Dog d = (Dog) a;            // 安全向下转型\n}",
                    "trap": "考场陷阱：==成员变量不参与多态重写==（属性看左边父类类型），**方法重写才动态绑定看右边子类**！",
                    "keywords": ["多态", "动态绑定", "向上转型", "向下转型", "instanceof", "classcast", "三大特征", "四大特性"],
                },
            ],
        },
        {
            "id": 5,
            "slug": "unit-5",
            "title": "单元 5 · 异常处理",
            "templeName": "第五殿 · 结界守护",
            "badgeColor": "#EF4444",
            "icon": "/coco-assets/pages/play/duck_nalfar.png",
            "summary": "Throwable 体系、Error vs Exception、try-catch-finally、throw vs throws、自定义异常",
            "isExtension": False,
            "cards": [
                {
                    "id": "u5-c1",
                    "title": "Throwable 家族与常见运行时异常",
                    "examTag": "必考高频",
                    "diagramType": "exception_flow",
                    "plainExplain": "异常体系像医院分诊：Error 是心脏骤停（程序没法救，如内存溢出），Exception 是感冒扭伤（代码可以包扎处理）。",
                    "bullets": [
                        "所有异常和错误的顶层父类都是 **`Throwable`**（位于 `java.lang`）",
                        "两大分支：**`Error`**（JVM 严重错误，如 `OutOfMemoryError`）和 **`Exception`**（可捕获处理）",
                        "常见 **`RuntimeException`**（运行时/非受检异常，编译不强制捕获）：`NullPointerException`（空指针）、`ArrayIndexOutOfBoundsException`（越界）、`ArithmeticException`（除零）",
                        "受检异常（如 `IOException`、`SQLException`）==必须用 `try-catch` 处理或 `throws` 声明==",
                    ],
                    "codeExample": "Throwable\n ├── Error              // 严重错误，程序通常不处理\n └── Exception\n      ├── IOException   // 受检异常：必须处理/声明\n      └── RuntimeException // 运行时异常：空指针/越界/除零",
                    "trap": "考场陷阱：问“所有异常类皆继承哪个类？”答 **`Throwable`**（不是 `Object` 或 `Error`）！",
                    "keywords": ["throwable", "error", "exception", "runtime", "nullpointer", "空指针", "越界", "除零", "受检", "体系"],
                },
                {
                    "id": "u5-c2",
                    "title": "try-catch-finally 执行与顺序铁律",
                    "examTag": "读程必考",
                    "diagramType": "exception_flow",
                    "plainExplain": "try 是走钢丝，catch 是接住你的安全网，finally 就是不管你有没有摔倒、走完都必须收拾场地的那一步。",
                    "bullets": [
                        "异常处理 5 个关键字：**`try`、`catch`、`finally`、`throw`、`throws`**（==没有 `final`==）",
                        "一个 `try` 可配多个 `catch`：**子类异常必须写在父类异常前面**，否则编译报错",
                        "`finally` 铁律：++无论是否出错、就算 `try/catch` 里写了 `return`，`finally` 依然会执行++（除非 `System.exit(0)`）",
                        "==`finally` 不是修饰变量的修饰符==（修饰常量的是 `final`！）",
                    ],
                    "codeExample": "try {\n    int x = 10 / 0;\n} catch (ArithmeticException e) { // 子类在前\n    System.out.println(\"除零\");\n} catch (Exception e) {           // 父类在后\n    System.out.println(\"其他\");\n} finally {\n    System.out.println(\"一定会执行\");\n}",
                    "trap": "考场陷阱：判断题爱混写 ==`finally` 修饰的变量==（错！那是 **`final`**）！",
                    "keywords": ["try", "catch", "finally", "return", "多个catch", "捕获", "处理"],
                },
                {
                    "id": "u5-c3",
                    "title": "throw vs throws 与自定义异常",
                    "examTag": "易混高危",
                    "diagramType": "exception_flow",
                    "plainExplain": "throws 是在门口挂牌警告“这屋里可能漏水”；throw 是你亲手往地上倒了一杯水（抛出一个具体的异常对象）。",
                    "bullets": [
                        "**`throws`**：写在++方法签名后面++，声明可能抛出的异常**类型**（可写多个，逗号隔开）",
                        "**`throw`**：写在++方法体内部++，手动抛出一个具体的异常**对象**（`throw new Exception(...)`）",
                        "自定义异常类：继承 **`Exception`**（受检异常）或 **`RuntimeException`**（运行时异常）",
                    ],
                    "codeExample": "class AgeException extends Exception {\n    AgeException(String msg) { super(msg); }\n}\nvoid check(int age) throws AgeException { // throws 声明\n    if (age < 0) throw new AgeException(\"年龄非法\"); // throw 抛出\n}",
                    "trap": "考场陷阱：判断题常说“在方法中宣布可能产生的异常使用 `throw`”——错！应该是 **`throws`**！",
                    "keywords": ["throws", "throw", "自定义异常", "宣布可能", "抛出"],
                },
            ],
        },
        {
            "id": 6,
            "slug": "unit-6",
            "title": "单元 6 · Java 常用 API",
            "templeName": "第六殿 · 秘典工坊",
            "badgeColor": "#14B8A6",
            "icon": "/coco-assets/pages/play/duck_omarn.png",
            "summary": "java.lang 自动导包、包装类与 Unicode、String 不可变与常量池、== vs equals、StringBuffer/Builder",
            "isExtension": False,
            "cards": [
                {
                    "id": "u6-c1",
                    "title": "java.lang 自动导包、包装类与常用工具",
                    "examTag": "核心基础",
                    "diagramType": "string_pool",
                    "plainExplain": "java.lang 就像随身携带的工具腰带，写代码时不用喊 import，Java 解释器会自动帮你背上。",
                    "bullets": [
                        "**`java.lang`** 是唯一++无需手动 `import` 自动导入++的核心包（含 `String`/`Object`/`System`/`Math`/包装类）",
                        "==`java.io`、`java.util`、`java.sql` 都必须手动 `import`==",
                        "包装类区分：**`Float`** 是 `java.lang` 中的类，**`float`** 是基本类型关键字（同理 `Integer`/`int`）",
                        "字符编码：Java 内部采用 **Unicode 编码**，每个字符占 ++16 个比特位（2 字节）++",
                        "日期类：`Date` / `Calendar` / 现代 `LocalDateTime`；随机数：`Random`",
                    ],
                    "codeExample": "import java.util.Date;      // 非 java.lang 需手动导入\nFloat fObj = 3.14f;         // 包装类（首字母大写）\nfloat fPrim = 3.14f;        // 基本类型（小写关键字）",
                    "trap": "考场陷阱：选择题/判断常把自动导入包写成 `java.io` 或 `java.util`——++只有 `java.lang` 自动导入++！",
                    "keywords": ["java.lang", "自动导入", "float", "包装类", "unicode", "比特", "date", "日期", "random", "math"],
                },
                {
                    "id": "u6-c2",
                    "title": "String 不可变、常量池与 == vs equals()",
                    "examTag": "必考高频",
                    "diagramType": "string_pool",
                    "plainExplain": "String 就像刻在石头上的字，一旦刻好就不能涂改；== 比的是“是不是同一块石头”，equals() 比的是“石头上的字是不是一样”。",
                    "bullets": [
                        "`String` 位于 `java.lang` 包，是 ==不可变字符序列==（底层 `final` 修饰，修改会生成新对象）",
                        "字面量 `\"Java\"` 存入**字符串常量池**复用；`new String(\"Java\")` ++一定在堆里开新对象++",
                        "**`==` 比较引用地址**，**`equals()` 比较字符串内容** → 字符串比较务必用 **`equals()`**",
                        "传参陷阱：在方法内拼接修改 `String` 形参，==不会影响外部实参==",
                    ],
                    "codeExample": "String s1 = \"Java\";\nString s2 = new String(\"Java\");\nSystem.out.println(s1 == s2);       // false（地址不同）\nSystem.out.println(s1.equals(s2));  // true（内容相同）",
                    "trap": "考场陷阱：==“String 类能创建可修改的字符串序列”必错==！可修改的是 **`StringBuffer` / `StringBuilder`**！",
                    "keywords": ["string", "不可变", "常量池", "equals", "==", "传参", "不可修改"],
                },
                {
                    "id": "u6-c3",
                    "title": "String 常用方法与 StringBuffer / Builder",
                    "examTag": "读程必考",
                    "diagramType": "string_pool",
                    "plainExplain": "需要反复拼接字符串时别用 String 一遍遍刻新石头，用 StringBuffer/Builder 这块“可擦写白板”又快又省内存。",
                    "bullets": [
                        "**`substring(begin, end)`** 是 ++左闭右开 `[begin, end)`++：`\"Hello\".substring(0, 2)` → **`\"He\"`**",
                        "`length()`（带括号方法）、`charAt(i)`、`indexOf(str)`、`replace()`、`trim()`、`split()`",
                        "**`StringBuffer`**：++可变字符序列++，线程安全（加锁），常用 `append()` 拼接",
                        "**`StringBuilder`**：++可变字符序列++，单线程更快（非线程安全）",
                    ],
                    "codeExample": "String a = \"Java\";\nString b = a.substring(0, 2);   // \"Ja\"（下标 0 和 1，不含 2）\nStringBuffer sb = new StringBuffer(\"Hi\");\nsb.append(\" Java\");             // 原地修改 -> \"Hi Java\"",
                    "trap": "考场陷阱：`substring(0, 2)` ==只取 2 个字符（下标 0、1），不含下标 2==！读程序高频送分坑！",
                    "keywords": ["substring", "stringbuffer", "stringbuilder", "可修改", "append", "charat", "indexof"],
                },
            ],
        },
        {
            "id": 8,
            "slug": "unit-8",
            "title": "单元 8 · IO 输入输出流",
            "templeName": "第八殿 · 时空卷轴",
            "badgeColor": "#06B6D4",
            "icon": "/coco-assets/pages/play/duck_pender.png",
            "summary": "File 非流类、字节流 InputStream/OutputStream、字符流 Reader/Writer、BufferedReader 缓冲流",
            "isExtension": False,
            "cards": [
                {
                    "id": "u8-c1",
                    "title": "java.io 包与 File 非流类",
                    "examTag": "必考高频",
                    "diagramType": "io_streams",
                    "plainExplain": "File 对象只是“文件快递单”，能查名字、大小、存不存在，或者列出文件夹里有哪些东西；真要拆包裹读写内容还得靠流。",
                    "bullets": [
                        "所有 IO 类位于 **`java.io.*`** 包（==必须手动 `import`==）",
                        "`File` 是一个重要的 ++非流类++，只负责操作文件/目录本身信息，==不涉及文件内容读写==",
                        "常用方法：`exists()`、`isFile()`、`isDirectory()`、`mkdirs()`、`listFiles()`（递归遍历文件夹）",
                    ],
                    "codeExample": "import java.io.File;\nFile dir = new File(\"src_dir\");\nif (dir.exists() && dir.isDirectory()) {\n    for (File f : dir.listFiles()) System.out.println(f.getName());\n}",
                    "trap": "考场陷阱：问“哪个对象获取文件本身信息但不读写内容？”答 **`File`**；`java.io` 不会自动导入！",
                    "keywords": ["file", "非流类", "文件夹", "遍历", "listfiles", "java.io", "exists", "本身信息"],
                },
                {
                    "id": "u8-c2",
                    "title": "字节流（InputStream / OutputStream）",
                    "examTag": "必考高频",
                    "diagramType": "io_streams",
                    "plainExplain": "字节流像通用水管，一次搬运 8 位（1 字节）二进制数据，不管是图片、视频还是文本文件全都能原样搬走。",
                    "bullets": [
                        "顶层抽象类：**`InputStream`**（读输入）、**`OutputStream`**（写输出），读写单位是 ++8 位（1 字节）++",
                        "文件字节流：**`FileInputStream`** / **`FileOutputStream`**（适合复制图片/音频/任意文件）",
                        "读到文件末尾时 `read()` 返回 **`-1`**；使用完毕必须调用 **`close()`** 释放系统句柄",
                    ],
                    "codeExample": "FileInputStream in = new FileInputStream(\"a.bin\");\nFileOutputStream out = new FileOutputStream(\"b.bin\");\nint b;\nwhile ((b = in.read()) != -1) out.write(b);\nin.close(); out.close();",
                    "trap": "考场陷阱：==字节流处理 8 位 byte==，读到末尾返回 **`-1`**；关流方法是 **`close()`**！",
                    "keywords": ["inputstream", "outputstream", "fileinputstream", "fileoutputstream", "字节流", "8位", "close", "二进制", "图片"],
                },
                {
                    "id": "u8-c3",
                    "title": "字符流（Reader / Writer）与缓冲流",
                    "examTag": "必考高频",
                    "diagramType": "io_streams",
                    "plainExplain": "字符流专门搬运纯文字（一次搬一个 16 位字符），套上一层 Buffered 缓冲袋后还能一整行一整行飞快读取！",
                    "bullets": [
                        "顶层抽象类：**`Reader`**（读字符输入）、**`Writer`**（写字符输出），处理单位是 ++16 位 `char`++",
                        "文件字符流：**`FileReader`** / **`FileWriter`**（专用于纯文本，避免中文乱码）",
                        "缓冲流：**`BufferedReader`**（独有 **`readLine()`** 一次读一行，末尾返回 `null`）与 `BufferedWriter`",
                        "注意区分：`FileReader` 读到末尾返回 **`-1`**，`BufferedReader.readLine()` 读到末尾返回 **`null`**",
                    ],
                    "codeExample": "BufferedReader br = new BufferedReader(new FileReader(\"a.txt\"));\nString line;\nwhile ((line = br.readLine()) != null) {\n    System.out.println(line);\n}\nbr.close();",
                    "trap": "考场陷阱：问“处理 `char` 类型的输入流类是？”答 **`Reader`**；缓冲流读行结尾判断是 **`== null`**！",
                    "keywords": ["reader", "writer", "filereader", "filewriter", "bufferedreader", "bufferedwriter", "字符流", "readline"],
                },
            ],
        },
        {
            "id": 11,
            "slug": "unit-11",
            "title": "单元 11 · 数据库编程（JDBC）",
            "templeName": "第十一殿 · 数据晶石",
            "badgeColor": "#6366F1",
            "icon": "/coco-assets/pages/play/duck_ritic.png",
            "summary": "驱动加载、DriverManager/Connection、PreparedStatement、ResultSet、事务与 DBUtils/BeanHandler",
            "isExtension": False,
            "cards": [
                {
                    "id": "u11-c1",
                    "title": "JDBC 驱动加载与连接获取",
                    "examTag": "必考高频",
                    "diagramType": "jdbc_pipeline",
                    "plainExplain": "JDBC 就像统一电源插座：Java 用一套标准接口就能连 MySQL、H2、Oracle 等各种数据库，只需换对应的驱动插头。",
                    "bullets": [
                        "加载/注册驱动常用方法：**`Class.forName(\"驱动类名\")`**",
                        "**`DriverManager`** 负责管理驱动，调用 **`getConnection(url, user, pwd)`** 返回 **`Connection`** 对象",
                        "**`Connection`** 两大职责：① 获取执行 SQL 的对象；② **管理事务**",
                        "经典简答（JDBC-ODBC 桥接三步）：① 建立桥接器 → ② 连接数据源 → ③ 执行 SQL 并关闭",
                    ],
                    "codeExample": "Class.forName(\"com.mysql.cj.jdbc.Driver\");\nConnection conn = DriverManager.getConnection(\n    \"jdbc:mysql://localhost:3306/demo\", \"root\", \"123456\");",
                    "trap": "考场陷阱：`DriverManager.getConnection()` 返回的是 **`Connection`**（不是 `Statement` 或 `ResultSet`）！",
                    "keywords": ["drivermanager", "getconnection", "class.forname", "驱动", "connection", "桥接", "odbc"],
                },
                {
                    "id": "u11-c2",
                    "title": "Statement / PreparedStatement 与 ResultSet",
                    "examTag": "必考高频",
                    "diagramType": "jdbc_pipeline",
                    "plainExplain": "Statement 每次现场拼 SQL 容易被黑客钻空子；PreparedStatement 先把 SQL 模板预编译好再填空（?），又快又安全。",
                    "bullets": [
                        "**`PreparedStatement`** 是 `Statement` 子接口，用于执行 ++预编译 SQL（带 `?` 占位符，防 SQL 注入）++",
                        "三大执行方法：**`executeQuery()`**（查 SELECT，返回 `ResultSet`）、**`executeUpdate()`**（增删改 INSERT/UPDATE/DELETE，返回影响行数）、`execute()`（可返多个结果）",
                        "SQL 条件筛选子句用 **`WHERE`**",
                        "**`ResultSet`** 游标向下移一行用 **`next()`**（==不是 `last()`==），列索引 ++从 `1` 开始++（`rs.getString(1)`）",
                    ],
                    "codeExample": "PreparedStatement ps = conn.prepareStatement(\"SELECT name FROM emp WHERE id=?\");\nps.setInt(1, 101);                  // 参数索引从 1 开始\nResultSet rs = ps.executeQuery();\nwhile (rs.next()) System.out.println(rs.getString(1));",
                    "trap": "考场陷阱：==PreparedStatement 用于执行静态 SQL== 是错的（它执行**预编译** SQL）；`rs` 列号从 **`1`** 开始，下移是 **`next()`**！",
                    "keywords": ["statement", "preparedstatement", "executequery", "executeupdate", "resultset", "next()", "last()", "where", "预编译", "游标", "第一列"],
                },
                {
                    "id": "u11-c3",
                    "title": "JDBC 事务控制与 DBUtils BeanHandler",
                    "examTag": "简答/填空必考",
                    "diagramType": "jdbc_pipeline",
                    "plainExplain": "事务就像银行转账：“扣我的钱”和“加你的钱”绑成一个整体，全成功才 commit（拍板），中途出错立马 rollback（撤回）！",
                    "bullets": [
                        "JDBC 事务四步：① 获取 `Connection` → ② **`conn.setAutoCommit(false)`**（关闭自动提交）→ ③ 成功 **`conn.commit()`** → ④ 异常 **`conn.rollback()`**",
                        "Apache DBUtils 核心类 `QueryRunner`，结果集处理器 `ResultSetHandler` 实现类：",
                        "**`BeanHandler`** 将结果集 ++第一条记录++ 封装为一个指定 JavaBean 对象；`BeanListHandler` 封装成 List",
                    ],
                    "codeExample": "try {\n    conn.setAutoCommit(false);  // 开启事务\n    // ... 执行多条 SQL ...\n    conn.commit();              // 全部成功才提交\n} catch (Exception e) {\n    conn.rollback();            // 出错全部回滚\n}",
                    "trap": "考场陷阱：回滚方法是 **`rollback()`**，查询单条记录转对象用的是 **`BeanHandler`**！",
                    "keywords": ["事务", "rollback", "commit", "setautocommit", "beanhandler", "dbutils", "resultsethandler", "回滚"],
                },
            ],
        },
        {
            "id": 12,
            "slug": "unit-12",
            "title": "单元 12 · 图形用户界面（Swing）",
            "templeName": "第十二殿 · 幻象神殿",
            "badgeColor": "#F97316",
            "icon": "/coco-assets/pages/play/duck_senick.png",
            "summary": "Swing/MVC、JFrame/JDialog/JPanel、三大布局管理器、常用组件（JTextField 列宽）与事件监听",
            "isExtension": False,
            "cards": [
                {
                    "id": "u12-c1",
                    "title": "Swing 规范、顶层容器与尺寸设置",
                    "examTag": "核心基础",
                    "diagramType": "swing_layouts",
                    "plainExplain": "JFrame 就是带标题栏的大画框，JPanel 是画框里的透明小隔板；所有按钮、文本框都得放进容器里才能显示。",
                    "bullets": [
                        "GUI 即图形用户界面；使用 Swing 组件需导入 **`import javax.swing.*;`**",
                        "Swing 采用改进的 **MVC（模型-视图-控制器）** 设计规范",
                        "常用**顶层容器**：++`JFrame`、 `JDialog`++（`JApplet`）；==`JPanel` 是中间容器（不是顶层容器）==",
                        "设置窗口/组件大小使用 **`setSize(width, height)`**；早期 `Applet` 继承自 `java.awt.Panel`",
                    ],
                    "codeExample": "import javax.swing.*;\nJFrame f = new JFrame(\"我的窗口\");\nf.setSize(400, 300);\nf.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);\nf.setVisible(true);",
                    "trap": "考场陷阱：选择题常问“哪个**不是**顶层容器？”→ 选 **`JPanel` / `JButton`**（只有 `JFrame`/`JDialog` 等才是）！",
                    "keywords": ["gui", "javax.swing", "mvc", "jframe", "jdialog", "顶层容器", "setsize", "applet", "jpanel"],
                },
                {
                    "id": "u12-c2",
                    "title": "三大布局管理器与默认布局",
                    "examTag": "必考高频",
                    "diagramType": "swing_layouts",
                    "plainExplain": "布局管理器就像自动排版助理：FlowLayout 像写作文从左到右换行，BorderLayout 把窗口分成东西南北中五块。",
                    "bullets": [
                        "通过 **`container.setLayout(...)`** 为容器指定布局管理器",
                        "**`BorderLayout`**（边界布局）：分 `NORTH`、`SOUTH`、`EAST`、`WEST`、`CENTER` 五区，是 ++`JFrame` 默认布局++",
                        "**`FlowLayout`**（流式布局）：从左到右排列自动换行，是 ++`JPanel` 默认布局++",
                        "**`GridLayout`**（网格布局）：把容器等分成 `rows × cols` 格子",
                    ],
                    "codeExample": "p.setLayout(new BorderLayout());\np.add(btn, BorderLayout.SOUTH);  // 放在下边（南）",
                    "trap": "考场陷阱：==“FlowLayout 把容器分为东南西北中五个位置”必错==（那是 **`BorderLayout`**）！`JPanel` 默认是 **`FlowLayout`**！",
                    "keywords": ["borderlayout", "flowlayout", "gridlayout", "布局", "setlayout", "默认布局", "south", "north", "center"],
                },
                {
                    "id": "u12-c3",
                    "title": "常用组件与事件监听三要素",
                    "examTag": "必考高频",
                    "diagramType": "swing_layouts",
                    "plainExplain": "给按钮装“监听器”就像给门铃接线：按钮是事件源，点击是事件对象，响铃的函数就是监听器。",
                    "bullets": [
                        "常用组件：`JButton`（按钮）、`JLabel`（标签）、**`JTextField`**（++单行文本框++，==不可多行==）、`JTextArea`（多行文本域）",
                        "**`new JTextField(8)`** 中的 `8` 表示文本框的 ++列宽++（能显示约 8 个字符宽）",
                        "事件三要素：**事件源**（如 `JButton`）、**事件对象**（如 `ActionEvent`）、**监听器**（`ActionListener`）",
                        "给按钮绑定点击监听：**`b.addActionListener(listen);`**",
                        "鼠标事件拆分：`MouseListener`（点击/进出）、**`MouseMotionListener`**（移动/拖动）、`MouseWheelListener`（滚轮）",
                    ],
                    "codeExample": "JButton btn = new JButton(\"确定\");\nJTextField tf = new JTextField(8); // 8 表示列宽\nbtn.addActionListener(e -> System.out.println(tf.getText()));",
                    "trap": "考场陷阱：==JTextField 允许输入多行文本==必错（多行是 `JTextArea`）；==所有鼠标事件都由 MouseListener 处理==必错（拖动归 `MouseMotionListener`）！",
                    "keywords": ["jtextfield", "jtextarea", "jbutton", "列宽", "actionlistener", "addactionlistener", "actionevent", "mouselistener", "mousemotionlistener", "鼠标", "拖动", "监视器"],
                },
            ],
        },
    ]

    ext_meta = [
        {
            "id": 101,
            "slug": "ext-1",
            "title": "[拓展·非必考] 秘境 E1 · 集合与泛型",
            "templeName": "隐藏秘境 · 无尽次元袋",
            "badgeColor": "#10B981",
            "icon": "/coco-assets/pages/play/duck_amara.png",
            "summary": "突破数组定长限制：ArrayList<E>、HashMap<K,V> 与增强 for-each 实战",
            "isExtension": True,
            "cards": [
                {
                    "id": "e1-c1",
                    "title": "ArrayList<E> 动态数组与长度三兄弟",
                    "examTag": "拓展实战",
                    "diagramType": "array_dims",
                    "plainExplain": "普通数组像固定座位的电影院，一旦造好不能加座；ArrayList 像会自动扩建的魔法背包，随装随长！",
                    "bullets": [
                        "`ArrayList<String>` 可动态增删：`add()` 添加、`get(i)` 读取、`remove(i)` 删除",
                        "经典长度三兄弟对比：数组 **`arr.length`**（属性）、String **`s.length()`**（方法）、集合 **`list.size()`**（方法）",
                        "泛型尖括号内++必须是引用类型++（写 `Integer` 而不是 `int`）",
                    ],
                    "codeExample": "ArrayList<String> bag = new ArrayList<>();\nbag.add(\"宝石\");\nSystem.out.println(bag.size()); // 1",
                    "trap": "拓展提醒：本秘境不计入期末必考通关率，但写任何实际 Java 项目每天都会用到！",
                    "keywords": ["arraylist", "size()", "动态", "集合"],
                },
                {
                    "id": "e1-c2",
                    "title": "HashMap<K, V> 键值对高速查询",
                    "examTag": "拓展实战",
                    "diagramType": "array_dims",
                    "plainExplain": "HashMap 就像手机通讯录：你输入名字（Key），几乎瞬间 O(1) 就能查出对应电话号码或战力值（Value）。",
                    "bullets": [
                        "`HashMap<String, Integer>` 存储 **Key → Value** 键值对，按 Key 查找平均 **`O(1)`**",
                        "常用 API：`put(k, v)`、`get(k)`、`getOrDefault(k, 0)`（统计频次神器）",
                    ],
                    "codeExample": "HashMap<String, Integer> power = new HashMap<>();\npower.put(\"亚瑟\", 95);\nint v = power.getOrDefault(\"亚瑟\", 0);",
                    "trap": "拓展提醒：泛型只能填引用类型（`HashMap<String, Integer>`），==不能写 `int`==。",
                    "keywords": ["hashmap", "key", "value", "键值对", "o(1)", "getordefault"],
                },
            ],
        },
        {
            "id": 102,
            "slug": "ext-2",
            "title": "[拓展·非必考] 秘境 E2 · 现代 Java 优雅写法",
            "templeName": "隐藏秘境 · 现代吟唱术",
            "badgeColor": "#22D3EE",
            "icon": "/coco-assets/pages/play/duck_arryn.png",
            "summary": "try-with-resources 自动关流、Lambda 表达式、var 与 record 数据类",
            "isExtension": True,
            "cards": [
                {
                    "id": "e2-c1",
                    "title": "try-with-resources 自动关闭资源",
                    "examTag": "拓展实战",
                    "diagramType": "io_streams",
                    "plainExplain": "以前打开文件必须手写 finally close()，现在放进 try(...) 圆括号里，走出大门会自动帮你锁好。",
                    "bullets": [
                        "语法：`try (BufferedReader br = new BufferedReader(...)) { ... }`",
                        "凡是实现 **`AutoCloseable`** 的流或数据库连接，离开 try 块++自动安全关闭++",
                    ],
                    "codeExample": "try (var br = new BufferedReader(new FileReader(\"a.txt\"))) {\n    System.out.println(br.readLine());\n} // 无需手写 br.close()！",
                    "trap": "拓展提醒：期末试卷按经典 Java 8 语法作答；日常写代码强烈推荐现代写法！",
                    "keywords": ["try-with-resources", "autocloseable", "自动关闭"],
                },
                {
                    "id": "e2-c2",
                    "title": "Lambda 表达式与 record 数据类",
                    "examTag": "拓展实战",
                    "diagramType": "oop_polymorphism",
                    "plainExplain": "Lambda 让你用一行箭头 `e -> ...` 替代冗长匿名类；record 让你一行定义数据卡片，自动送齐全套方法。",
                    "bullets": [
                        "Lambda：`btn.addActionListener(e -> System.out.println(\"Clicked\"));` 替代臃肿匿名内部类",
                        "`record HeroCard(String name, int power) {}` 自动生成构造、getter、`equals`、`toString`",
                    ],
                    "codeExample": "record HeroCard(String name, int power) {}\nbtn.addActionListener(e -> System.out.println(\"Clicked\"));",
                    "trap": "拓展提醒：Lambda 仅适用于++只有一个抽象方法的函数式接口++（如 `ActionListener`）。",
                    "keywords": ["lambda", "record", "函数式", "->"],
                },
            ],
        },
        {
            "id": 103,
            "slug": "ext-3",
            "title": "[拓展·非必考] 秘境 E3 · 报错栈破译与算法思维",
            "templeName": "隐藏秘境 · 真视之眼",
            "badgeColor": "#A855F7",
            "icon": "/coco-assets/pages/play/duck_illia.png",
            "summary": "5 秒读懂英文 Exception 报错栈、二分查找与双指针直觉",
            "isExtension": True,
            "cards": [
                {
                    "id": "e3-c1",
                    "title": "5 秒破译 JDK 报错栈口诀",
                    "examTag": "拓展实战",
                    "diagramType": "exception_flow",
                    "plainExplain": "看到一大屏红字别慌！其实真相就藏在第一行 `because` 后面和第一个你自己写的类名行号里。",
                    "bullets": [
                        "第一眼看**异常类型 + 冒号后原因**（如 JDK 14+ 精准提示 `because \"s\" is null`）",
                        "第二眼找栈追踪里**你自己写的类名与行号**（如 `Main.java:12`），忽略库内部调用帧",
                    ],
                    "codeExample": "NullPointerException: Cannot invoke \"String.length()\" because \"s\" is null\n    at Main.main(Main.java:12)  // <- 直接跳去第 12 行查 s!",
                    "trap": "拓展提醒：学会看报错栈，定位 Bug 速度能提升 10 倍！",
                    "keywords": ["报错栈", "nullpointer", "because", "exception"],
                },
                {
                    "id": "e3-c2",
                    "title": "二分查找 O(log n) 核心前提",
                    "examTag": "拓展实战",
                    "diagramType": "array_dims",
                    "plainExplain": "就像猜 1~100 的数字，每次先猜中间 50，一句话就能排除一半错误答案！",
                    "bullets": [
                        "核心前提：待查找数组必须 ++有序++（升序或降序）",
                        "每次取 `mid = left + (right - left) / 2`，比大小后丢弃一半区间，复杂度 **`O(log n)`**",
                    ],
                    "codeExample": "while (left <= right) {\n    int mid = left + (right - left) / 2;\n    if (arr[mid] == target) return mid;\n    else if (arr[mid] < target) left = mid + 1;\n    else right = mid - 1;\n}",
                    "trap": "拓展提醒：==无序数组不能直接用二分查找==！写中点用 `left + (right - left) / 2` 可防整数溢出。",
                    "keywords": ["二分", "有序", "log", "查找"],
                },
            ],
        },
    ]

    # Classify every question to its best-matching micro-lesson card within its unit
    cards_by_unit: Dict[int, List[Dict[str, Any]]] = {}
    for item in [*units_meta, *ext_meta]:
        cards_by_unit[item["id"]] = item["cards"]
    for q in questions:
        uc = cards_by_unit.get(q.get("unitId"))
        if uc:
            matched = classify_question_kp(q, uc)
            q["kpId"] = matched["id"]
            q["kpTitle"] = matched["title"]

    def strip_keywords(cards: List[Dict[str, Any]], uid: int) -> List[Dict[str, Any]]:
        out = []
        for c in cards:
            out.append({
                "id": c["id"],
                "unitId": uid,
                "title": c["title"],
                "examTag": c.get("examTag", "必考考点"),
                "diagramType": c["diagramType"],
                "plainExplain": c.get("plainExplain", ""),
                "bullets": c["bullets"],
                "codeExample": c.get("codeExample", ""),
                "trap": c["trap"],
            })
        return out

    def attach_links(item: Dict[str, Any]) -> Dict[str, Any]:
        uid = item["id"]
        q_ids = [q["id"] for q in questions if q["unitId"] == uid]
        l_ids = [l["id"] for l in labs if l["unitId"] == uid]
        a_ids = [a["id"] for a in arenas if a["unitId"] == uid]
        return {
            **item,
            "cards": strip_keywords(item["cards"], uid),
            "questionIds": q_ids,
            "questionCount": len(q_ids),
            "labIds": l_ids,
            "arenaIds": a_ids,
        }

    return {
        "mainline": [attach_links(u) for u in units_meta],
        "extensions": [attach_links(e) for e in ext_meta],
    }


def main() -> None:
    questions = json.loads((DATA_DIR / "question-bank.json").read_text(encoding="utf-8"))
    labs = json.loads((DATA_DIR / "labs.json").read_text(encoding="utf-8"))

    # Idempotently replace extension items
    questions = [q for q in questions if not q.get("isExtension")]
    labs = [l for l in labs if not l.get("isExtension")]

    ext_qs = build_extension_questions()
    ext_labs = build_extension_labs()
    questions.extend(ext_qs)
    labs.extend(ext_labs)

    arenas = build_arena_levels()
    curriculum = build_curriculum(questions, labs, arenas)

    (DATA_DIR / "question-bank.json").write_text(json.dumps(questions, ensure_ascii=False, indent=2), encoding="utf-8")
    (DATA_DIR / "labs.json").write_text(json.dumps(labs, ensure_ascii=False, indent=2), encoding="utf-8")
    (DATA_DIR / "arena-levels.json").write_text(json.dumps(arenas, ensure_ascii=False, indent=2), encoding="utf-8")
    (DATA_DIR / "curriculum.json").write_text(json.dumps(curriculum, ensure_ascii=False, indent=2), encoding="utf-8")

    print(
        f"CURRICULUM_READY mainline={len(curriculum['mainline'])} "
        f"extensions={len(curriculum['extensions'])} arenas={len(arenas)} "
        f"questions={len(questions)} (ext={len(ext_qs)}) labs={len(labs)} (ext={len(ext_labs)})"
    )


if __name__ == "__main__":
    main()
