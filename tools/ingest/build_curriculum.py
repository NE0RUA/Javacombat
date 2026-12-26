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
                        "六大核心特点：++简单性、完全面向对象、跨平台性、支持多线程、支持分布式计算、健壮安全（自动垃圾回收/异常处理）++",
                        "三大技术平台：**Java SE**（标准版：桌面/基础，本课全部考点）、**Java EE**（企业版：Web/后端）、**Java ME**（微型版：嵌入式/移动）",
                        "常见干扰项：==Java 不是面向过程的语言==；平台里 ==没有 Java NE、Java HE==；也不是 C++ 的超集",
                    ],
                    "codeExample": "// 三大平台定位速记（记住 SE / EE / ME）：\n// Java SE -> Standard Edition（标准版）\n// Java EE -> Enterprise Edition（企业版）\n// Java ME -> Micro Edition（微型版）",
                    "trap": "考场陷阱：选择题常把 ==Java NE / Java HE== 混入三大平台，或把 Java 特点写成“面向过程”！",
                    "keywords": ["1995", "sun", "特点", "平台", "版本", "se", "ee", "me", "面向对象", "多线程", "分布式", "简单性", "起源"],
                },
                {
                    "id": "u1-c2",
                    "title": "JDK / JRE / JVM、环境变量与编译运行全流程",
                    "examTag": "必考高频",
                    "diagramType": "jvm_flow",
                    "plainExplain": "把代码比作菜谱：.java 是你写的中文菜谱，javac 是翻译官，.class 是通用图解菜谱，JVM 就是各地厨房的厨师长！",
                    "bullets": [
                        "包含关系（俄式套娃）：++JDK ⊃ JRE ⊃ JVM++（开发装 **JDK**，只运行装 **JRE**）",
                        "`JVM` 全称 **Java 虚拟机**，负责解释执行 **`.class` 字节码文件**，实现 ++一次编译，到处运行（跨平台）++",
                        "必经两步：**① 编译**（`javac.exe` 把 `.java` 编成 `.class`）→ **② 运行**（`java.exe` 启动 JVM 解释执行，==运行时不加 .class 后缀==）",
                        "JDK 的 **`bin` 目录**工具：`javac.exe`（编译器）、`java.exe`（运行/解释执行器）、`javadoc.exe`（文档生成）、`javap.exe`（反编译）；==不包含 Web 服务器==",
                        "环境变量：若 JDK 装在 `D:\\JDK`，则 **`Path`** 配 `D:\\JDK\\bin`（通用 `%JAVA_HOME%\\bin`），**`CLASSPATH`** 配 `D:\\JDK\\lib`（或 `.;%JAVA_HOME%\\lib`）",
                    ],
                    "codeExample": "javac HelloWorld.java   // 编译：.java -> .class（用 javac.exe）\njava HelloWorld         // 运行：执行字节码（不要加 .class！）\n// Path=%JAVA_HOME%\\bin   CLASSPATH=.;%JAVA_HOME%\\lib",
                    "trap": "考场陷阱：==编译器是 javac.exe==，==解释执行器是 java.exe==，判断题极爱把两者写反！可执行命令在 **`bin`** 目录（不是 `lib`）！",
                    "keywords": ["jdk", "jre", "jvm", "虚拟机", "javac", "java.exe", "javap", "javadoc", "web", "编译", ".class", "字节码", "跨平台", "path", "classpath", "bin", "lib", "环境变量"],
                },
                {
                    "id": "u1-c3",
                    "title": "源文件结构、main 入口铁律与基础输出",
                    "examTag": "必考高频",
                    "diagramType": "jvm_flow",
                    "plainExplain": "每个 Java 程序都必须有一扇“检票正门”叫做 main，电脑一启动就会直奔这扇门开始执行第一行代码。",
                    "bullets": [
                        "标准源文件顺序：① `package` 包声明（若有，必为**第一条有效语句**）→ ② 零或多条 `import` 导包 → ③ 一个或多个 `class`/接口定义",
                        "一个程序可含**多个源文件**；一个 `.java` 文件可写**多个相互独立的类**，但 ==至多有一个 `public class`（也可以没有）==",
                        "若有 `public class`，其类名必须与文件名 ++完全一致（Java 严格区分大小写）++",
                        "入口铁律：`main` 方法**必须写在类里面**，签名 `public static void main(String[] args)`，返回类型必须是 **`void`**（==不是 int==）",
                        "语法铁律：每条功能执行语句末尾必须加英文分号 **`;`**；`System.out.println()` **换行输出**，`print()` 不换行",
                    ],
                    "codeExample": "public class HelloWorld {              // 文件名必须是 HelloWorld.java\n    public static void main(String[] args) {\n        System.out.print(\"欢迎 \");\n        System.out.println(\"Hello Java!\");\n    }\n}",
                    "trap": "考场陷阱：==main 方法返回值是 void==；Java **严格区分大小写**；一个源文件可含多个类但 ==至多一个 public class==！",
                    "keywords": ["main", "入口", "public class", "文件名", "源文件", "扩展名", ".java", "package", "程序的结构", "返回类型", "大小写", "分号", "println"],
                },
                {
                    "id": "u1-c4",
                    "title": "三种注释规范与编码习惯",
                    "examTag": "核心基础",
                    "diagramType": "jvm_flow",
                    "plainExplain": "注释就是贴在代码旁边的中文便利贴：给人和队友看，编译器编译时会直接把便利贴撕掉，一点不占运行空间。",
                    "bullets": [
                        "单行注释：**`//`**（从双斜线到本行末尾都算注释）",
                        "多行注释：**`/* ... */`**（可跨多行，==注意不能嵌套使用 `/* /* */ */`==）",
                        "文档注释：**`/** ... */`**（专门配合 **`javadoc`** 工具自动生成 API 说明文档）",
                        "核心铁律：++注释内容绝不会编译到 `.class` 字节码文件中++，也不影响程序运行速度",
                    ],
                    "codeExample": "/** 文档注释：可用 javadoc 生成文档 */\npublic class Demo {\n    /* 多行注释：\n       不能在里面再嵌套 /* */ */\n    public static void main(String[] args) {\n        // 单行注释：不会被编译进 Demo.class\n        System.out.println(\"OK\");\n    }\n}",
                    "trap": "考场陷阱：判断题爱说“Java 注释的内容也会编译到字节码文件中”——==必错！== 多行注释 `/* */` **不能嵌套**！",
                    "keywords": ["注释", "//", "/*", "/**", "javadoc", "嵌套", "字节码", "编码"],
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
            "summary": "标识符/关键字、8 大基本类型与转换、运算符陷阱、分支循环、一/二维数组、方法与 Scanner 全考点",
            "isExtension": False,
            "cards": [
                {
                    "id": "u2-c1",
                    "title": "标识符、关键字、保留字与导包",
                    "examTag": "必考高频",
                    "diagramType": "jvm_flow",
                    "plainExplain": "标识符就是给变量、类、方法起名字；Java 用 Unicode 字符集，所以字母、汉字、下划线 _ 和美元符 $ 都能用，但绝不能拿数字打头。",
                    "bullets": [
                        "合法标识符：由**字母（含汉字 Unicode）、数字、`_`、`$` 组成**；++不能以数字开头++；==没有 30 字符长度上限==；**严格区分大小写**",
                        "典型对错：`$abc`、`_int` ++合法++；`1234`、`2abc`、`class`、`good-class`、`Car.taxi` ==非法==",
                        "关键字是预先赋予特殊含义的**全小写**单词（如 `class`/`public`/`void`）；**`const`、`goto`** 是保留字（==定义常量用 `final` 不用 `const`==）",
                        "常考干扰项：**`TRUE`、`FALSE`、`NULL`、`String`、`main`、`System`** ==都不是 Java 关键字==",
                        "包语句：声明当前文件所在包用 **`package`**（首行）；引入其他类用 **`import`**（可写多条）",
                    ],
                    "codeExample": "package demo;                   // 声明包（第一条有效语句）\nimport java.util.Scanner;       // 导入工具类\nint _int = 1, $abc = 2, 分数 = 95; // 全部合法！\nfinal double PI = 3.14;         // 常量用 final（不是 const）",
                    "trap": "考场陷阱：==TRUE、String、const 常量定义==是高频陷阱！记住：标识符 **区分大小写、可含汉字、长度无 30 字符限制**！",
                    "keywords": ["标识符", "关键字", "保留字", "const", "package", "import", "命名", "汉字", "长度", "30"],
                },
                {
                    "id": "u2-c2",
                    "title": "8 大基本数据类型、引用类型与转换",
                    "examTag": "必考高频",
                    "diagramType": "array_dims",
                    "plainExplain": "Java 数据分两大阵营：8 种基本类型像固定大小收纳盒；类/接口/数组（如 String）是引用类型。小盒倒大盒稳稳的，大盒塞小盒得强制截断。",
                    "bullets": [
                        "两大分类：**基本数据类型（8 种）** 与 **引用数据类型**（类、接口、数组；==`String` 是引用类型不是基本类型！==）",
                        "**整数 4 种**：`byte`(1B, `-128~127`，==`byte i=2000;` 越界报错==)、`short`(2B)、`int`(4B)、`long`(8B，加 `L`)",
                        "**小数 2 种**：`float`(4B，小数常量必须加 **`f`/`F`**，如 `14F`/`0.618f`)、`double`(8B，==小数默认 `double`，末尾 `d/D` 可省略==)",
                        "**字符与布尔**：`char`(2B / **16 位 Unicode**，只能用++单引号++ `'a'`)、`boolean`(仅 `true`/`false`，==不能写 `boolean b1=\"true\";`==)",
                        "两种转换：小→大++自动转换++（`byte→short→int→long→float→double`）；大→小须**强制转换** `(int) 3.9` 得 `3`",
                    ],
                    "codeExample": "float f1 = 3.14f, f2 = 14F;   // 小数默认 double，不加 f 报错\ndouble d = 94.03;             // 不必强制加 D/d\nchar ch = 'A';                // 单引号 1 字符（\"a\" 是 String!）\nint n = (int) 3.9;            // 强转截断小数 -> 3",
                    "trap": "考场陷阱：==`float f = 45.0;`== 报错！==`char ch = \"a\";`== 报错！==`byte i = 2000;`== 报错！==`3.14` 默认是 `double` 不是 `float`！==",
                    "keywords": ["byte", "short", "int", "long", "float", "double", "char", "boolean", "转换", "强制", "自动", "变量定义", "unicode", "单引号", "双引号", "数据类型", "浮点", "基本数据", "string"],
                },
                {
                    "id": "u2-c3",
                    "title": "运算符优先级、自增追踪与表达式陷阱",
                    "examTag": "易混高危",
                    "diagramType": "array_dims",
                    "plainExplain": "Java 读表达式按优先级和从左到右规则算：整数相除砍掉小数，比较和逻辑运算结果永远是 true/false，字符串一碰 + 就变胶水。",
                    "bullets": [
                        "算术与拆位：==`5 / 2` 结果是 `2`==；拆四位数 `n=6789` → 个位 `n%10`、十位 `n/10%10`、百位 **`n/100%10`**(=7)、千位 `n/1000%10`",
                        "比较与逻辑：**`=` 赋值**、**`==` 相等**、**`!=` 不等**；比较与逻辑运算结果永远是 ++布尔值 (`true`/`false`)++（==不是 `int` / `0` / `1`==）",
                        "优先级从高到低（常考）：`++/--/!` > `* / %` > `+ -` > `<< >>` > `< <= > >=` > `== !=` > **`&` > `^` > `|`** > `&&` > `||` > `?:` > `=`",
                        "自增与复合赋值：**`++i` 先加再用，`i++` 先用再加**（例 `x=1` 时 `(x++)*3 == 3`；`x=1,y=2,z=3` 时 `y+=z--/++x` 得 `3`）",
                        "输出与拼接：原样打印 `12+13` 写 **`System.out.print(12+\"+\"+13)`**；`\"a=\"+1+2` 得 `a=12`；`println` 写到**标准输出流**（==不是标准错误流==）",
                    ],
                    "codeExample": "int n = 6789;\nSystem.out.println(n / 100 % 10);       // 7（取百位）\nSystem.out.println(10 > 20 - 17);       // true（不是 1！）\nSystem.out.println(12 + \"+\" + 13);      // 12+13\nint x = 1, y = 2, z = 3;\ny += z-- / ++x;                         // 2 + (3 / 2) = 3",
                    "trap": "考场陷阱：读程必考 `(x++) * 3`、`y += z-- / ++x`；逻辑结果是 **`boolean`** 不是 `1/0`；短路 `&&`/`||` 左定生死右不执行！",
                    "keywords": ["运算符", "除法", "取余", "==", "!=", "自增", "++", "--", "短路", "&&", "||", "12+13", "拼接", "三元", "优先级", "相等", "逻辑运算符", "6789", "比较运算符", "标准错误流"],
                },
                {
                    "id": "u2-c4",
                    "title": "分支结构（if / switch）与循环控制",
                    "examTag": "读程必考",
                    "diagramType": "exception_flow",
                    "plainExplain": "if 是岔路口；悬空 else 总是跟最近的 if 配对。switch 像电梯楼层，不写 break 就会往下穿透；break 退出整场循环，continue 只跳过本轮。",
                    "bullets": [
                        "`if` 条件必须是 **`boolean`**（==不能写 `if (m = 0)` 赋值！==）；**悬空 `else` 配对铁律**：永远与上方++最近且未配对的 `if`++ 配对",
                        "`switch` 规则：`case` 后==并非必须写 `break`==（漏写会**穿透**，也可故意合并多个 case）；**`default` 子句可以省略**",
                        "循环三兄弟：`for`（已知次数）、`while`（先判后做）、`do-while`（++至少执行 1 次++，末尾必带 `;`）",
                        "跳转区分：**`continue`** 只++终止本次循环++进入下一轮（==不是结束整个循环==）；**`break`** 直接结束整个当前循环",
                    ],
                    "codeExample": "int a = 3, c = 1;\nif (a > 0)\n    if (a > 3) c = 2;\n    else c = 3;         // 与最近的 if(a>3) 配对！-> c = 3\nelse c = 4;",
                    "trap": "考场陷阱：==`continue` 结束整个循环==必错！==`switch` 每个 case 必须有 break==必错！嵌套 `if` 务必看清缩进骗局找最近 `if`！",
                    "keywords": ["if", "else", "switch", "case", "default", "break", "continue", "for", "while", "do-while", "循环", "分支", "穿透"],
                },
                {
                    "id": "u2-c5",
                    "title": "一维/二维数组声明、下标与 length",
                    "examTag": "必考高频",
                    "diagramType": "array_dims",
                    "plainExplain": "数组就是一排编号从 0 开始的储物柜，本身也是对象；二维数组是“外层数行数、内层数列数”的大柜子，最大下标永远是长度减 1。",
                    "bullets": [
                        "合法声明：`int[] a;` 或 `int a[];`；**`int[] a, b;`** → 两个一维；**`int[] a, b[];`** → `a` 一维、`b` 二维",
                        "禁止写法：==`int a[5];`、`float a[20];` 编译报错==！长度只能在 `new int[20]` 创建时指定",
                        "下标与对象性：数组是**引用类型（对象）**；下标从 **`0`** 开始到 **`length - 1`**，可用整数或整型表达式（==最大下标不等于长度==）",
                        "长度区分：数组 **`a.length`（无括号）**、字符串 `s.length()`、集合 `list.size()`",
                        "二维数组：`int[][] b = new int[3][6];` → ++`b.length == 3`（行数）++，`b[0].length == 6`（列数）；`{{1,2,3},{4,5,6}}` 中 **`t.length==2, t[0].length==3`**",
                    ],
                    "codeExample": "int a[] = {45, 4, 67, 23, 65, 87, 34, 52, 56};\nSystem.out.println(a[5]);         // 87（从 0 数第 6 个！）\nint[][] t = {{1,2,3}, {4,5,6}};\n// t.length == 2 (2 行), t[0].length == 3 (3 列)",
                    "trap": "考场陷阱：==`t = {{1,2,3},{4,5,6}}` 说 `t.length==3` 必错==（是 **2**）！长度 `10` 的数组下标是 **`0~9`**！",
                    "keywords": ["数组", "二维", "一维", "length", "下标", "越界", "int[]", "char arr", "new int[", "最大下标"],
                },
                {
                    "id": "u2-c6",
                    "title": "方法定义、Scanner 输入与字符串转数值",
                    "examTag": "实训必用",
                    "diagramType": "types_ops",
                    "plainExplain": "Scanner 就像接上键盘的耳朵，能听懂你敲的整数、小数和文字；字符串转数字则是把 \"123\" 这张纸条变回能参加加减乘除的真数字。",
                    "bullets": [
                        "方法头语法：`[修饰符] 返回类型 方法名(参数列表)`（无返回值写 **`void`**，有返回值必须写对应 `return`）",
                        "键盘输入：**`java.util.Scanner`**（==不是 `BufferedReader`/`InputStream` 基础题首选==）：`Scanner sc = new Scanner(System.in);`，`nextInt()`/`nextDouble()`/`next()`",
                        "字符串转数值：**`Integer.parseInt(s)`**（转整数）、**`Float.parseFloat(s)`**（转单精度小数）；数字转字符串：`String.valueOf(x)`",
                        "三大实训套路：回文数（`n/1000`、`n%10` 拆位比较）、分段运费（`if-else if-else` 区间）、百钱买百鸡（双重 `for` 循环穷举）",
                    ],
                    "codeExample": "import java.util.Scanner;\nScanner sc = new Scanner(System.in);\nint n = sc.nextInt();\nint parsed = Integer.parseInt(\"42\");\nfloat val = Float.parseFloat(\"3.14\");",
                    "trap": "考场陷阱：拼写看仔细！是 **`parseFloat`** 不是 `praseFloat`，是 **`Integer.parseInt()`** 不是 `String.toInt()`！",
                    "keywords": ["scanner", "键盘输入", "parseint", "parsefloat", "方法头", "回文", "百钱买百鸡", "运费"],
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
            "summary": "类与对象内存模型、访问控制符与封装、构造方法与重载、this 与 static、多类协作建模",
            "isExtension": False,
            "cards": [
                {
                    "id": "u3-c1",
                    "title": "类与对象、栈/堆内存与参数传递",
                    "examTag": "简答/必考",
                    "diagramType": "memory_stack_heap",
                    "plainExplain": "类（class）是造房子的图纸，对象（new 出来的实例）才是住人的真房子；每个对象都有自己的屋子（内存），唯有 static 是全楼公用的公告栏。",
                    "bullets": [
                        "关系与组成：**类是对象的抽象（模板），对象是类的实例**；**成员变量**体现对象的**属性**，非构造方法体现对象的**行为**",
                        "变量分类：**成员变量**（定义在类中，堆内有默认值）；**局部变量**（定义在方法中，栈内需初始化，重名时方法内**就近优先**）",
                        "内存划分：同类的不同对象占用++不同堆内存段++，但 **`static` 静态成员共享同一份内存空间**；使用 **`new`** 创建对象，由 **GC 自动回收**（==无 `free`/`delete`==）",
                        "**简答必背（值传递 vs 引用传递）**：基本类型传++值拷贝++（改形参不影响实参）；引用类型（对象/数组）传++地址引用拷贝++（改堆内属性会影响原对象，重新 `new` 不会）",
                    ],
                    "codeExample": "class Demo {\n    int num = 10;                    // 成员变量\n    public static void main(String[] args) {\n        int num = 5;                 // 局部变量\n        System.out.println(num);     // 输出 5（就近原则）\n    }\n}",
                    "trap": "考场陷阱：==用 `free` 回收对象==必错！==同一类对象共用同一段内存==必错（仅 **static 静态成员**共享）！",
                    "keywords": ["类与对象", "栈", "堆", "内存", "new", "free", "gc", "垃圾回收", "值传递", "引用传递", "实例化", "成员变量", "局部变量", "属性", "行为", "数组是对象"],
                },
                {
                    "id": "u3-c2",
                    "title": "封装、private 与四大访问控制符",
                    "examTag": "简答/易混",
                    "diagramType": "memory_stack_heap",
                    "plainExplain": "封装就像给银行金库装门禁：把余额属性锁成 private（私有），外面只能走合规的存取款方法（getter/setter）来操作。",
                    "bullets": [
                        "**简答必背（权限从高到低）**：++`public`（任意类） > `protected`（同包+不同包子类） > 默认/friendly（同包） > `private`（仅本类自身）++",
                        "定义类时 `class` 前修饰符**可选**；**主类（顶层类）类头**只能用 **`public` 或 默认**（==不能用 `private`/`protected`==）",
                        "类与成员独立：即使类是 `public class`，==类中成员也不必全是 `public`==",
                        "封装定义：**隐藏对象的属性和实现细节，仅对外提供公有方法**（`getXxx`/`setXxx` 校验数据合法性）",
                    ],
                    "codeExample": "public class BankAccount {\n    private double balance;                 // 私有属性\n    public void deposit(double amount) {    // 公有受控方法\n        if (amount > 0) balance += amount;\n    }\n}",
                    "trap": "考场陷阱：==`public` 类的成员必须都是 `public`==必错！“只允许同包访问”是**默认权限**，“只允许自身访问”是 **`private`**！",
                    "keywords": ["封装", "private", "protected", "public", "默认", "friendly", "访问控制", "权限", "主类", "类头", "getter", "setter", "从高到低"],
                },
                {
                    "id": "u3-c3",
                    "title": "构造方法与方法重载（Overload）",
                    "examTag": "必考高频",
                    "diagramType": "memory_stack_heap",
                    "plainExplain": "构造方法就是对象出生时的“初始化仪式”，连 void 也不能写；重载就是同一个类里起几个同名方法，靠参数不同来区分。",
                    "bullets": [
                        "构造方法四铁律：① ++名称与类名完全相同（不能自定义）++；② **没有返回类型**（==连 `void` 也不能标==）；③ 仅在 **`new` 创建对象时**调用；④ 访问权限==不必是 `public`==",
                        "构造方法++有方法体++（用于**初始化成员变量**）；未显式定义时系统赠送默认**无参空体**构造；==一旦手写有参构造，默认无参构造消失==",
                        "一个类可以定义**多个构造方法**（即构造重载），靠参数**类型/个数/顺序**不同区分",
                        "**方法重载（Overload）**：++同一类中 + 方法名相同 + 形式参数列表不同++（==仅返回值不同或仅参数名不同都会编译报错！==）",
                    ],
                    "codeExample": "class Dog {\n    String name;\n    Dog() { this(\"无名\"); }          // 无参构造（绝无 void！）\n    Dog(String n) { this.name = n; } // 构造重载\n    void eat() {}\n    void eat(String food) {}         // 方法重载：参数列表不同\n}",
                    "trap": "考场陷阱：==构造方法标注为 `void`==必错！==只靠返回值不同或参数名不同==不算重载，会直接编译报错！",
                    "keywords": ["构造方法", "构造器", "构造函数", "重载", "overload", "同名", "参数列表", "无参", "有参", "void", "初始化"],
                },
                {
                    "id": "u3-c4",
                    "title": "this 引用与 static 静态成员",
                    "examTag": "易混高危",
                    "diagramType": "memory_stack_heap",
                    "plainExplain": "static 属于“整个班级的黑板”，大家共用一份，直接喊类名就能用；this 永远指“正在调用这个方法的我自己”，所以 static 里没有 this。",
                    "bullets": [
                        "**`this` 三大用法**：① 区分同名成员变量与局部变量（`this.name = name;`）；② 代表**调用当前方法的对象**；③ 构造首行 `this(...)` 调本类其他构造",
                        "**`static` 适用范围**：可修饰++成员变量、成员方法、静态代码块 `static {}`++（==不能修饰局部变量！==）",
                        "**类名直接调用**：要写 `AB.method()`，该方法头必须加 **`static`**（如 `static void method()`）",
                        "铁律：==`static` 方法不能直接访问非静态实例变量/实例方法，也不能出现 `this` 或 `super`==",
                        "实例变量==不用== `static` 声明；`static` 类变量随类加载存在",
                    ],
                    "codeExample": "class AB {\n    static int count = 0;         // 类变量（共享）\n    static { count = 10; }        // 静态代码块\n    static void method() {        // 可用 AB.method() 直接调用\n        System.out.println(count);\n    }\n}",
                    "trap": "考场陷阱：==`this` 出现在 `static` 方法中==必错！==`static` 修饰局部变量==必错！==类方法访问实例变量==必错！",
                    "keywords": ["static", "静态", "静态块", "类方法", "类变量", "实例变量", "this", "类名", "局部变量"],
                },
                {
                    "id": "u3-c5",
                    "title": "多类协作建模与空指针防坑",
                    "examTag": "实训/读程",
                    "diagramType": "memory_stack_heap",
                    "plainExplain": "真实项目不是把所有代码塞进一个类，而是让多个类各司其职合作：比如学生拿着书、顾客逛超市、银行管账户，记得先 new 再调用防空指针！",
                    "bullets": [
                        "对象协作套路：把一个类的对象作为另一个类的**属性**或**方法参数**（如 `student.read(book)`、`market.sell(product)`）",
                        "防空指针铁律：引用变量未 `new` 赋值时默认是 **`null`**；调用 `null` 对象的方法会抛 **`NullPointerException`**（例：循环输出 2 个 `hello` 后第 3 个为 `null` 触发异常）",
                        "类设计四步法：① 找名词定类（如 `Product`/`Market`/`Person`）→ ② 私有属性 → ③ 构造方法初始化 → ④ 公有方法协作测试",
                    ],
                    "codeExample": "class Book { String title; Book(String t) { title = t; } }\nclass Student {\n    void read(Book b) {\n        if (b != null) System.out.println(\"正在读: \" + b.title);\n    }\n}",
                    "trap": "考场陷阱：数组装对象时 `Person[] p = new Person[3];` 只是建了 3 个空槽（全为 `null`），**必须逐个 `new Person()`** 才能调方法！",
                    "keywords": ["空指针", "null", "协作", "超市", "bankaccount", "book", "phone", "多类"],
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
            "summary": "继承/super、重写与重载、final/修饰符冲突、抽象类与接口、多态转型、内部类与线程、挑错读程避坑（248 题最高占比）",
            "isExtension": False,
            "cards": [
                {
                    "id": "u4-c1",
                    "title": "继承 extends、Object 根类与 super",
                    "examTag": "必考高频",
                    "diagramType": "oop_polymorphism",
                    "plainExplain": "继承就是“徒弟拜师学艺”：实现了软件复用。Java 规定一个类只能拜一位亲师父（单继承），但没写 extends 也有默认总师父 Object。",
                    "bullets": [
                        "意义与传递性：继承使++软件复用++成为可能；具有传递性（`C extends B`, `B extends A` 则 C 也是 A 的子类）；非 `final` 类可有**多个子类**",
                        "单继承铁律：Java 类间是 ++单继承（一个直接父类）++；类声明 `class A` 等价于 **`class A extends Object`**（**`Object`** 是所有类的根）",
                        "继承范围：父类的 `public` / `protected`（及同包默认）成员++可被继承++；==`private` 成员与构造方法不能被继承==",
                        "**`super` 三大作用**：① 访问父类被隐藏的成员变量；② 调用父类被重写的方法；③ **`super(...)` 调用父类构造**（==必在子类构造第一行==）",
                        "禁区：==`this` 和 `super` 都不能用在 `main()` / `static` 方法中==，且 `super()` 与 `this()` 不能同放第一行",
                    ],
                    "codeExample": "class Animal { Animal(String n) {} }\nclass Dog extends Animal {\n    Dog(String n) {\n        super(n);   // 必须在子类构造方法第一行！\n    }\n}",
                    "trap": "考场陷阱：==“Java 支持类的单继承和多继承”必错==（类只单继承，接口才多继承）！==“protected 不可被继承”必错==！",
                    "keywords": ["继承", "extends", "单继承", "单重", "object", "super", "父类", "子类", "第一行", "软件复用", "main()"],
                },
                {
                    "id": "u4-c2",
                    "title": "方法重写（Override） vs 重载（Overload）",
                    "examTag": "简答/读程必考",
                    "diagramType": "oop_polymorphism",
                    "plainExplain": "重载是“我自己会好几种同名绝招”；重写是“徒弟把师父的同名绝招改良升级了”，招式名和参数必须一模一样。",
                    "bullets": [
                        "**重写（Override / 覆盖）**：发生在++父子类之间++，方法名、参数列表、返回值类型（或子类型）**完全一致**",
                        "访问权限铁律（两同两小一大）：子类重写时权限 ++只能更宽松或相同++（如父类默认 `void f()`，子类可用 `public`/`protected`，==写 `private` 编译报错！==）",
                        "不可重写：==`private`、`final`、`static` 方法不能被重写==（但 **`final` 方法可以被重载！**）",
                        "**简答必背对比**：① 范围：重载=同一类，重写=父子类；② 参数：重载必不同，重写必相同；③ 返回值：重载无关，重写兼容；④ 目的：重写实现动态多态",
                    ],
                    "codeExample": "class Parent { void mymethod(int a) {} }          // 默认权限\nclass Child extends Parent {\n    public void mymethod(int a) {}                // 权限变大 OK!\n    // private void mymethod(int a) {}            // 权限变小 报错!\n}",
                    "trap": "考场陷阱：==`final` 修饰的方法不能被重载==必错（不能**重写**，可以**重载**）！子类重写缩小权限必报错！",
                    "keywords": ["重写", "覆盖", "override", "overload", "两同两小一大", "访问权限", "区别", "mymethod"],
                },
                {
                    "id": "u4-c3",
                    "title": "final 规则与修饰符混用禁区",
                    "examTag": "必考高频",
                    "diagramType": "oop_polymorphism",
                    "plainExplain": "final 就像贴上“终稿封条”：贴在类上不能有徒弟（但依然能 new 对象！），贴在方法上不能重写，贴在变量上就变成常量。",
                    "bullets": [
                        "**`final` 修饰类**：++不能被继承（不能派生子类）++，但**依然可以 `new` 创建对象**（如 `String` 就是 `final` 类）",
                        "**`final` 修饰方法**：++不能被子类重写++；**普通类里也可以有 `final` 方法**（==不是只能在 final 类里==）",
                        "**`final` 修饰变量**：成为**常量**，==初始化赋值一次后不可更改==（注意是 **`final`** 不是 `finally`！）",
                        "修饰符混用铁律：==`abstract` 不能与 `final` / `private` / `static` 并列修饰同一个类或方法==；但 **`abstract` 抽象类中可以有 `private` 普通成员**",
                    ],
                    "codeExample": "final class Locked {}                  // 可 new Locked()，不可继承\nabstract class Base {\n    private int secret = 1;            // 抽象类允许有 private 成员！\n    final void rule() {}               // 普通/抽象类都可有 final 方法\n}",
                    "trap": "考场陷阱：==“final 类不能创建对象”必错==！==“abstract 类中不能有 private 成员”必错==！==`finally` 不能修饰变量==！",
                    "keywords": ["final", "finally", "最终类", "最终方法", "常量", "不能被继承", "不能重写", "修饰符混用"],
                },
                {
                    "id": "u4-c4",
                    "title": "抽象类（abstract） vs 接口（interface）",
                    "examTag": "简答/挑错必考",
                    "diagramType": "oop_polymorphism",
                    "plainExplain": "抽象类是“半成品图纸”，可以有普通方法和变量；接口是“职业合同”，规定你必须会干哪些活，一个类可以同时签多份合同。",
                    "bullets": [
                        "合法语法：声明抽象类必须写 **`abstract class`**（==`class abstract` 错误==）；抽象方法只有方法头无方法体（以 `;` 结尾），**可被继承**",
                        "抽象类特点：==不能 `new` 实例化==，但**可以有子类**（子类若未实现全部抽象方法，自身也须声明 **`abstract`**）",
                        "接口特点：接口是**引用类型**，顶层修饰符只能用 **`public` 或 默认**（==不能 `private`/`protected`==）；变量默认 **`public static final` 常量**；方法默认 **`public abstract`**（Java 8+ 可含 `default`/`static` 具体方法）",
                        "关键字铁律：类实现接口用 **`implements`**（**可多实现**）；接口继承接口用 **`extends`**（++可多继承：`interface A extends B, C`++）",
                        "**简答必背对比**：抽象类可含非抽象方法/普通变量/构造（单继承）；接口常用于定义规范常量与抽象方法（多实现）；二者均不可 `new`",
                    ],
                    "codeExample": "interface Com1 { int X = 10; }          // 默认 public static final\ninterface Com2 { void go(); }           // 默认 public abstract\ninterface A extends Com1, Com2 {}       // 接口多继承！\nclass UDisk implements Com2 {           // 类 implements 接口\n    public void go() {}                 // 必须是 public！\n}",
                    "trap": "考场陷阱：接口里写 ==`private void add();`== 非法！实现类重写接口方法漏写 **`public`** 编译报错！",
                    "keywords": ["抽象", "abstract", "接口", "interface", "implements", "usb", "u盘", "抽象方法", "不能实例化", "常量", "多继承", "引用类型"],
                },
                {
                    "id": "u4-c5",
                    "title": "多态、动态绑定与对象类型转型",
                    "examTag": "读程必考",
                    "diagramType": "oop_polymorphism",
                    "plainExplain": "多态就像“同一张宠物卡”：编译时只看左边卡面（父类），运行时才看里面真正装着狗还是猫（子类）！",
                    "bullets": [
                        "三大前提：① **继承/实现关系**；② **方法重写**；③ **父类引用指向子类对象**（`Employee e = new Manager();`）",
                        "口诀：**编译看左边（父类），运行看右边（子类）**；**重写方法**动态绑定看子类，==成员变量不参与多态看左边父类==",
                        "类型转型：向上转型（`p = c`）自动合法；无继承关系的类强转++编译报错++；**`new Parent()` 强转为 `Child`** 会抛 ==ClassCastException==（先用 **`instanceof`** 判断）",
                        "**简答必背**：面向对象三大基本特征——**封装、继承、多态**（四大特性加上**抽象**）",
                    ],
                    "codeExample": "Animal a = new Dog();           // 向上转型（天然合法）\na.speak();                      // 动态绑定 -> Dog.speak()\nif (a instanceof Dog) {\n    Dog d = (Dog) a;            // 安全向下转型\n}",
                    "trap": "考场陷阱：==“由 new 创建的父类对象可以强转为子类对象”必错==（运行时崩溃）！属性看左边类型，方法看右边实例！",
                    "keywords": ["多态", "动态绑定", "向上转型", "向下转型", "instanceof", "classcast", "三大特征", "四大特性", "对象类型转换"],
                },
                {
                    "id": "u4-c6",
                    "title": "内部类、匿名内部类与线程 Runnable",
                    "examTag": "判断/拓展高频",
                    "diagramType": "oop_polymorphism",
                    "plainExplain": "内部类就是“住在房子里的小阁楼”，它能随时拿大房子里的东西；线程则是同时干两件事，记住继承 Thread 或实现 Runnable 两条路。",
                    "bullets": [
                        "内部类定义：Java 支持在一个类的内部再定义一个类，称为**内部类**，包含它的类称为**外嵌类**",
                        "访问规则：外嵌类的**成员变量与方法在内部类中仍然有效**，内部类方法可直接调用外嵌类方法",
                        "使用约束：按教材经典考题口径，成员内部类通常仅供其外嵌类使用（外部不能像普通类一样直接独立声明使用）",
                        "线程创建两法（真题判断）：`Thread` 类的 **`run()` 方法体是空的**，所以要么① **派生 `Thread` 子类并重写 `run()`**，要么② **实现 `Runnable` 接口并书写 `run()`**",
                    ],
                    "codeExample": "class Outer {\n    int x = 10;\n    class Inner {\n        void show() { System.out.println(x); } // 可直接访问外嵌类成员\n    }\n}\nnew Thread(() -> System.out.println(\"Run!\")).start();",
                    "trap": "考场陷阱：线程启动必须调 **`start()`**（不是直接调 `run()`）；记住教材原句：==外嵌类成员在内部类中依然有效==！",
                    "keywords": ["内部类", "外嵌类", "thread", "runnable", "run()", "线程"],
                },
                {
                    "id": "u4-c7",
                    "title": "挑错题（83 题）与读程题（81 题）避坑指南",
                    "examTag": "高分秘籍",
                    "diagramType": "oop_polymorphism",
                    "plainExplain": "单元 4 占了全库 248 题，其中挑错题和读程题超过 160 道！掌握下面 6 招排查清单和 4 步追踪法，稳拿满分。",
                    "bullets": [
                        "**挑错 6 步清单**：① 重写权限是否变小（`public`→默认/私有）；② `static`/`main` 里是否误用非静态成员/`this`/`super`；③ `abstract` 是否误配 `final`/`private`/`static`；④ `super()`/`this()` 是否不在构造第一行；⑤ 重载是否只改返回值/参数名；⑥ `final` 变量是否被二次赋值",
                        "**读程 4 步追踪法**：① 静态变量/静态块先加载（仅 1 次）；② `new Child()` 先跑父类构造再跑子类构造；③ 同名字段看左边引用类型（变量隐藏），重写方法看右边真实对象（动态绑定）；④ 草稿纸列变量表逐行更新（如循环、`i++`、`static` 共享值）",
                        "**多态编程模板**（USB / Shape / Phones 真题）：① 定义父类/接口声明抽象方法 → ② 编写 2 个子类 `extends`/`implements` 并 `public` 重写 → ③ 测试类用父类/接口引用接收不同子类对象统一调用",
                    ],
                    "codeExample": "interface USB { void service(); }\nclass UDisk implements USB {\n    public void service() { System.out.println(\"传输数据\"); }\n}\nUSB dev = new UDisk();  // 多态统一调用\ndev.service();",
                    "trap": "考场陷阱：读程题遇到 `public class A { public static void main(...) { ... } }` 先检查 **`main` 能否调非静态方法**，再追打印顺序！",
                    "keywords": ["挑错", "读程序", "bug_hunt", "code_trace", "usb", "shape", "phones", "icompare", "polymorphism"],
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
                    "title": "Throwable 家族与受检/运行时异常",
                    "examTag": "必考高频",
                    "diagramType": "exception_flow",
                    "plainExplain": "异常体系像医院分诊：Error 是心脏骤停（程序没法救，如内存溢出），Exception 是感冒扭伤（代码可以包扎处理）。",
                    "bullets": [
                        "顶层根类：**`Throwable`**（位于 `java.lang`），表示一切可被抛出的异常或错误；直接子类为 **`Error`** 与 **`Exception`**",
                        "**`Error` 不是程序异常**：代表 JVM 严重错误（如 `OutOfMemoryError`），==通常无法通过修改代码恢复运行==",
                        "**编译时异常（受检异常）**：如 `IOException`、`SQLException`，==必须捕获或声明抛出，否则编译不通过（绝不可能正常运行）==",
                        "**运行时异常（`RuntimeException` 及其子类）**：编译不强制捕获；常见如 `NullPointerException`（空指针）、`ArrayIndexOutOfBoundsException`（越界）、`ArithmeticException`（除零）、`ClassCastException`（强转失败）",
                    ],
                    "codeExample": "Throwable\n ├── Error                 // 严重错误，代码通常不处理\n └── Exception             // 所有异常类的父类\n      ├── IOException      // 编译时异常：必须 try-catch 或 throws\n      └── RuntimeException // 运行时异常：空指针/越界/除零",
                    "trap": "考场陷阱：问“可被抛出的异常或错误的顶层类？”答 **`Throwable`**；问“所有**异常类**的父类？”选 **`Exception`**（或 `Throwable` 看选项！）；`Error` **不是**异常！",
                    "keywords": ["throwable", "error", "exception", "runtime", "nullpointer", "空指针", "越界", "除零", "受检", "编译时", "体系", "算术运算"],
                },
                {
                    "id": "u5-c2",
                    "title": "try-catch-finally 执行与顺序铁律",
                    "examTag": "读程必考",
                    "diagramType": "exception_flow",
                    "plainExplain": "try 是走钢丝，catch 是接住你的安全网，finally 就是不管你有没有摔倒、走完都必须收拾场地的那一步。",
                    "bullets": [
                        "5 个异常处理关键字：**`try`、`catch`、`finally`、`throw`、`throws`**（==`break` 和 `final` 不是异常关键字！==）",
                        "`try` 存放可能发生异常的语句；一个 `try` 可对应**多个 `catch` 块**（==子类异常必须在父类异常前面==，且 `catch` 括号必须带异常类型与参数）",
                        "`finally` 通常用于**释放资源、关闭文件**；++无论是否出错，就算 `try/catch` 里有 `return`，`finally` 都会执行++（除非 `System.exit(0)` / JVM 退出）",
                        "语法禁区：==`finally` 不能单独使用==（必须配合 `try`）；拼写是 **`finally`** 不是 `finaly`；修饰常量的是 **`final`**（==不是 `finally`！==）",
                    ],
                    "codeExample": "try {\n    int[] arr = new int[5];\n    System.out.println(arr[5]);        // 触发越界\n} catch (ArrayIndexOutOfBoundsException e) { // 子类在前\n    System.out.println(\"Array index out of bounds\");\n} catch (Exception e) {                // 父类在后\n    System.out.println(\"其他异常\");\n} finally {\n    System.out.println(\"释放资源，一定会执行\");\n}",
                    "trap": "考场陷阱：==`finally` 修饰的变量==必错（那是 `final`）！==一个 `try` 只能跟一个 `catch`==必错！==`finally` 可单独使用==必错！",
                    "keywords": ["try", "catch", "finally", "finaly", "return", "多个catch", "捕获", "处理", "释放资源", "关闭文件", "单独使用", "break"],
                },
                {
                    "id": "u5-c3",
                    "title": "throw vs throws 与自定义异常",
                    "examTag": "易混高危",
                    "diagramType": "exception_flow",
                    "plainExplain": "throws 是在门口挂牌警告“这屋里可能漏水”；throw 是你亲手往地上倒了一杯水（抛出一个具体的异常对象）。",
                    "bullets": [
                        "**`throws`**：写在++方法参数列表后面、左大括号 `{` 前面++，用于**声明该方法可能发生的异常类型**（可写多个，逗号隔开）",
                        "**`throw`**：写在++方法体内部++，手动抛出一个具体的**异常实例对象**（`throw new Exception(...)`）",
                        "调用已声明可能抛异常的方法时：++必须用 `try-catch` 捕获处理，或继续用 `throws` 向上声明++（==不能置之不理==）",
                        "自定义异常类：继承 **`Exception`**（编译时异常）或 **`RuntimeException`**（运行时异常），==绝不继承 `Error`/`AssertionError`/`Applet`==",
                    ],
                    "codeExample": "class MoneyException extends Exception {\n    MoneyException(String msg) { super(msg); }\n}\npublic void withdraw(double m) throws MoneyException { // throws 位置!\n    if (m <= 0) throw new MoneyException(\"金额非法\");  // throw 抛实例\n}",
                    "trap": "考场陷阱：写法必须是 **`public void fun() throws IOException {}`**（`throws` 在方法名和 `()` 之后！）；“宣布可能产生的异常用 `throw`”必错（是 **`throws`**）！",
                    "keywords": ["throws", "throw", "自定义异常", "宣布可能", "抛出", "声明"],
                },
                {
                    "id": "u5-c4",
                    "title": "异常执行追踪与业务校验实战",
                    "examTag": "读程/实训",
                    "diagramType": "exception_flow",
                    "plainExplain": "异常一旦触发就像拉响警报：try 里后面的代码立刻跳过，直接空降到匹配的 catch；没出错就跳过 catch 直接走 finally。",
                    "bullets": [
                        "**执行追踪铁律**：① `try` 中异常行**之后的代码不再执行**；② 无异常时**跳过 `catch`**；③ 正常处理时 **`try(不出错) + finally`**；④ 避免过度使用异常代替正常 `if-else`（**会影响执行效率**）",
                        "整数除零陷阱：`div(1, 2)` 是整数除法结果为 **`0`**，并不触发异常（只有除数为 **`0`** 如 `1/0` 才抛 `ArithmeticException`）",
                        "三大实训套路（借记卡透支 / 登录校验 / 输入非法）：① 自定义 `XxxException extends Exception` → ② 业务方法 `throws XxxException` 并在不合规时 `throw new` → ③ 测试类 `try-catch` 打印 `e.getMessage()`",
                    ],
                    "codeExample": "try {\n    card.spend(9999);                // 超额 -> throw MoneyException\n    System.out.println(\"不会执行\");\n} catch (MoneyException e) {\n    System.out.println(e.getMessage());\n}",
                    "trap": "考场陷阱：判断题爱说“只要能用异常的地方应尽量使用异常”——==错！滥用异常会降低程序性能==！",
                    "keywords": ["效率", "debitcard", "loginexception", "inputexception", "div", "追踪"],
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
            "summary": "java.lang 自动导包、Unicode/包装类、String 常量池与 == vs equals、StringBuffer/Builder、Math/Random/日期 API",
            "isExtension": False,
            "cards": [
                {
                    "id": "u6-c1",
                    "title": "java.lang 自动导包、Unicode 与包装类",
                    "examTag": "核心基础",
                    "diagramType": "string_pool",
                    "plainExplain": "java.lang 就像随身携带的工具腰带，写代码时不用喊 import，Java 解释器会自动帮你背上。",
                    "bullets": [
                        "**`java.lang`** 是唯一++无需手动 `import` 自动导入++的核心包（含 `String`、`Object`、`System`、`Math`、包装类）",
                        "==`java.io`、`java.util`、`java.sql` 都必须手动 `import`==",
                        "字符编码：Java 内部固定采用 **Unicode 编码**（==不是 ASCII==），每个字符固定占 ++16 个比特位（2 字节），与软硬件环境无关++",
                        "包装类区分：**`Float`** 是 `java.lang` 中的类，**`float`** 是基本类型关键字（同理 `Integer`/`int`）",
                        "`String` 合法初始化：`String s = \"abc\";` 或 `new String(\"abc\")`；==`String s = 'abc';`、`String s = abc;`、`String s = String();` 全报错==",
                    ],
                    "codeExample": "import java.util.Random;      // 非 java.lang 需手动导入\nFloat fObj = 3.14f;           // 包装类（首字母大写）\nfloat fPrim = 3.14f;          // 基本类型（小写关键字）\nString s = \"abc\";             // 正确初始化",
                    "trap": "考场陷阱：==“Java 使用 ASCII 字符集”必错==（是 **Unicode，固定 16 比特**）！==`String` 在 `java.util` 包==必错（在 **`java.lang`**）！",
                    "keywords": ["java.lang", "自动导入", "float", "包装类", "unicode", "ascii", "比特", "初始化"],
                },
                {
                    "id": "u6-c2",
                    "title": "String 不可变、常量池与 == vs equals()",
                    "examTag": "简答/必考",
                    "diagramType": "string_pool",
                    "plainExplain": "String 就像刻在石头上的字，一旦刻好就不能涂改；== 比的是“是不是同一块石头”，equals() 比的是“石头上的字是不是一样”。",
                    "bullets": [
                        "`String` 位于 `java.lang` 包，被 **`final` 修饰（不能有子类）**，是 ==不可变字符序列==（每次拼接都会创建新对象）",
                        "常量池规则：字面量 `\"abc\" == \"abc\"` 为 **`true`**（复用常量池）；`new String(\"java\") == new String(\"java\")` 为 **`false`**（堆中不同对象）",
                        "比较铁律：**`==` 比较引用地址**，**`equals()` 比较内容** → 字符串比较务必用 **`equals()`**（==两者作用不一样==）",
                        "传参陷阱：方法内 `s1 = s1 + \"q\"` 只让形参指向新对象，==不会修改调用方原来的 `s1`==（输出仍为 `ab`）",
                        "**简答必背（String vs StringBuffer）**：① 可变性：`String` 不可变、`StringBuffer` 原地可变；② 线程安全：`StringBuffer` 线程安全（`StringBuilder` 非线程安全更快）；③ 性能：频繁拼接用 `StringBuffer`/`StringBuilder`",
                    ],
                    "codeExample": "String str1 = new String(\"java\");\nString str2 = new String(\"java\");\nSystem.out.println(str1 == str2);      // false（地址不同）\nSystem.out.println(str1.equals(str2)); // true（内容相同）\nSystem.out.println(\"abc\" == \"abc\");    // true（常量池复用）",
                    "trap": "考场陷阱：==`String` 能创建可修改的字符序列==必错！==`\"abc\" == \"abc\"` 是 `false`==必错！",
                    "keywords": ["string", "不可变", "常量池", "equals", "==", "传参", "不可修改", "final", "stringdemo"],
                },
                {
                    "id": "u6-c3",
                    "title": "String 常用方法与 StringBuffer / Builder",
                    "examTag": "读程必考",
                    "diagramType": "string_pool",
                    "plainExplain": "需要反复拼接字符串时别用 String 一遍遍刻新石头，用 StringBuffer/Builder 这块“可擦写白板”又快又省内存。",
                    "bullets": [
                        "查询与长度：**`length()`**（带括号返回长度）、**`charAt(i)`**（返回指定索引字符）、**`indexOf(str)`**（首次位置）、**`lastIndexOf(str)`**（++最后一次出现位置++）",
                        "截取铁律：**`substring(begin, end)`** 是 ++左闭右开 `[begin, end)`++：例 `\"Hello\".substring(0,2)` → **`\"He\"`**；`\"itcast\".substring(3,4)` → **`\"a\"`**",
                        "大小写敏感：`\"Hello\".contains(\"hello\")` → **`false`**；`\"RedBird\".indexOf(\"Bird\")` → **`3`**",
                        "可变字符类：**`StringBuffer`**（线程安全）与 **`StringBuilder`**（更快），都有 **`append()`**（==`String` 没有 `append()`！==）",
                    ],
                    "codeExample": "String s = \"itcast\";\nSystem.out.println(s.substring(3, 4));     // \"a\"（下标 3）\nSystem.out.println(\"Hello\".contains(\"hello\")); // false\nStringBuffer sb = new StringBuffer(\"Hi\");\nsb.append(\" Java\");                        // 原地修改 -> \"Hi Java\"",
                    "trap": "考场陷阱：==`String.append()`== 不存在！`substring(3, 4)` ==只取 1 个字符（下标 3），不含 4==！",
                    "keywords": ["substring", "stringbuffer", "stringbuilder", "可修改", "append", "charat", "indexof", "lastindexof", "contains", "length()"],
                },
                {
                    "id": "u6-c4",
                    "title": "Math、Random 与日期时间 API",
                    "examTag": "填空/判断高频",
                    "diagramType": "string_pool",
                    "plainExplain": "Math 是自带静态公式的计算器（不用也不能 new）；Random 是摇色子工具；LocalDateTime + DateTimeFormatter 则是现代电子日历。",
                    "bullets": [
                        "**`Math` 类**：构造方法是 **`private`**（无法 `new Math()`，全用静态方法）；**`Math.round(double d)`** 四舍五入返回 **`long`**（==不是 `double`！==）",
                        "**`Random` 类**：位于 **`java.util`** 包，用于产生随机数（例 `new Random().nextInt(10)` 产生 `0~9`）",
                        "**日期时间类**：传统 **`Date`**；现代 **`LocalDateTime`**（`LocalDate` + `LocalTime` 的综合，**不带时区**）",
                        "**格式化与解析**：使用 **`DateTimeFormatter`** 对日期、时间进行++格式化（转字符串）或解析（字符串转日期）++",
                    ],
                    "codeExample": "import java.util.Random;\nimport java.time.LocalDateTime;\nimport java.time.format.DateTimeFormatter;\nlong r = Math.round(3.6);                       // 4 (long!)\nint num = new Random().nextInt(10);             // 0..9\nString t = LocalDateTime.now().format(DateTimeFormatter.ofPattern(\"yyyy-MM-dd\"));",
                    "trap": "考场陷阱：==`Math.round(double)` 返回 `double`==必错（返回 **`long`**，参数为 `float` 时返回 `int`）！`Math` 构造权限是 **`private`**！",
                    "keywords": ["math", "round", "random", "date", "日期", "localdatetime", "datetimeformatter", "格式化", "随机数"],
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
            "summary": "流源/目的地、File 非流类、字节流/缓冲流、字符流/BufferedReader 与三大必考编码模板",
            "isExtension": False,
            "cards": [
                {
                    "id": "u8-c1",
                    "title": "java.io 包、流的概念与 File 非流类",
                    "examTag": "必考高频",
                    "diagramType": "io_streams",
                    "plainExplain": "File 对象只是“文件快递单”，能查名字、大小、存不存在或列出文件夹内容；真要拆包裹读写内容还得靠字节流/字符流。",
                    "bullets": [
                        "导包铁律：IO 类位于 **`java.io.*`** 包（==不会自动导入，必须手动 `import`！==）",
                        "基本概念：按传输数据单位分**字节流**和**字符流**；输入流的指向称为++流的源++，输出流的指向称为流的++目的地++",
                        "**`File`** 是 `java.io` 中唯一的磁盘文件抽象对象，属于重要的 ++非流类++，只获取文件/目录本身信息，==不涉及文件内容读写==",
                        "常用方法：`exists()`、`isFile()`、`isDirectory()`、`length()`（返回 **`long` 字节数**）、**`listFiles()`**（返回 **`File[]` 数组**）、`delete()`（==删除非空目录前必须先删里面文件==）",
                    ],
                    "codeExample": "import java.io.File;\nFile dir = new File(\"d:\\\\abc\");\nif (dir.exists() && dir.isDirectory()) {\n    File[] files = dir.listFiles();\n    for (File f : files) System.out.println(f.getName() + \" \" + f.length());\n}",
                    "trap": "考场陷阱：问“哪个对象获取文件本身信息但不读写内容？”答 **`File`**；`listFiles()` 返回类型是 **`File[]`**！",
                    "keywords": ["file", "非流类", "文件夹", "遍历", "listfiles", "java.io", "exists", "本身信息", "delete", "流的源", "磁盘文件"],
                },
                {
                    "id": "u8-c2",
                    "title": "字节流（InputStream / OutputStream）与缓冲",
                    "examTag": "必考高频",
                    "diagramType": "io_streams",
                    "plainExplain": "字节流像通用水管，一次搬运 8 位（1 字节）二进制数据；给水管接个大水桶（字节数组缓冲区）比一滴一滴搬快得多！",
                    "bullets": [
                        "顶层抽象类：**`InputStream`**（字节输入流）、**`OutputStream`**（字节输出流），读写单位 ++8 位（1 字节）++",
                        "适用范围：**既能读写二进制文件（图片/音频），也能读写文本文件**（==不是只能读写二进制！==）",
                        "文件字节流：`FileInputStream`（读）、`FileOutputStream`（写）；构造 **`new FileOutputStream(path, true)`** 可实现++末尾追加内容++（默认覆盖）",
                        "效率与关闭：使用**字节数组缓冲区 `read(byte[] buf)`** 一次读写多字节，效率++远高于单字节读写++；末尾返回 **`-1`**；用 **`close()`** 关闭流（==不是 `skip`/`mark`/`reset`==）",
                    ],
                    "codeExample": "FileInputStream in = new FileInputStream(\"a.bin\");\nFileOutputStream out = new FileOutputStream(\"b.bin\", true); // true=追加\nbyte[] buf = new byte[1024];\nint len;\nwhile ((len = in.read(buf)) != -1) out.write(buf, 0, len);\nin.close(); out.close();",
                    "trap": "考场陷阱：==“字节流只能用来读写二进制文件”必错==！==“使用缓冲区效率更低”必错==！关流方法是 **`close()`**！",
                    "keywords": ["inputstream", "outputstream", "fileinputstream", "fileoutputstream", "字节流", "8位", "close", "缓冲区", "追加", "二进制", "图片"],
                },
                {
                    "id": "u8-c3",
                    "title": "字符流（Reader / Writer）与缓冲流",
                    "examTag": "必考高频",
                    "diagramType": "io_streams",
                    "plainExplain": "字符流专门搬运纯文字（一次 16 位 char），套上 Buffered 缓冲袋后还能一整行一整行读取！注意 BufferedWriter 只能接输出流！",
                    "bullets": [
                        "顶层抽象类：**`Reader`**（处理 **`char`** 的字符输入流）、**`Writer`**（字符输出流），单位 ++16 位 `char`++",
                        "文件字符流：**`FileReader`**（读文本文件）、**`FileWriter`**（写文本文件，便于处理字符/字符串）",
                        "缓冲字符流：**`BufferedReader`**（独有 **`readLine()`** 一次读一行，末尾返回 **`null`**）与 **`BufferedWriter`**（==目的地必须是字符**输出**流 `Writer`，不能是输入流 `Reader`！==）",
                        "末尾判定对比：`read()` 返回 **`-1`**，而 `BufferedReader.readLine()` 返回 **`null`**",
                    ],
                    "codeExample": "BufferedReader br = new BufferedReader(new FileReader(\"first.txt\"));\nBufferedWriter bw = new BufferedWriter(new FileWriter(\"second.txt\"));\nString line;\nwhile ((line = br.readLine()) != null) { bw.write(line); bw.newLine(); }\nbr.close(); bw.close();",
                    "trap": "考场陷阱：选择题常写 ==“BufferedWriter 的目的地必须是字符输入流”==（大错！必须是**输出流** `Writer`！）；`read()` 结尾 **`-1`**，`readLine()` 结尾 **`null`**！",
                    "keywords": ["reader", "writer", "filereader", "filewriter", "bufferedreader", "bufferedwriter", "字符流", "readline", "char"],
                },
                {
                    "id": "u8-c4",
                    "title": "IO 选型决策树与三大必考编码模板",
                    "examTag": "实训必考",
                    "diagramType": "io_streams",
                    "plainExplain": "考试写 IO 代码不用死记硬背：先分清“要查文件信息还是读写内容”，再分清“文本还是图片”，套用下面 3 个模板 100% 稳过！",
                    "bullets": [
                        "**选型口诀**：只查路径/删文件/遍历目录 → **`File`**；复制图片/音视频/通用文件 → **`FileInputStream`/`FileOutputStream` + `byte[]`**；读写纯文本（防乱码）→ **`FileReader`/`FileWriter` 或 `BufferedReader`**",
                        "**模板 1（递归遍历文件夹 `d:\\abc`）**：`if (dir.isDirectory()) for (File f : dir.listFiles())` 遇文件打印、遇子目录递归调用",
                        "**模板 2（字符流复制 `first.txt → second.txt`）**：`FileReader` 读 + `FileWriter` 写 + `finally` 关闭（或 `flush()` 刷新缓冲）",
                        "**读程速算**：若 `a.txt` 大小 `4` 字节，`FileInputStream` 按字节读循环 `4` 次后返 `-1`，`f.length()` 也等于 `4`",
                    ],
                    "codeExample": "void listAll(File dir) {\n    File[] files = dir.listFiles();\n    if (files == null) return;\n    for (File f : files) {\n        if (f.isDirectory()) listAll(f);\n        else System.out.println(f.getAbsolutePath());\n    }\n}",
                    "trap": "考场陷阱：递归遍历文件夹前先判 `files != null`，且 `FileWriter` 写完务必 **`close()`**（否则缓冲内容可能没刷盘变空文件）！",
                    "keywords": ["递归", "first.txt", "second.txt", "d:\\abc", "4:4", "复制", "选型"],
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
            "summary": "JDBC URL 与驱动、PreparedStatement/ResultSet 游标、事务四步、DBUtils ResultSetHandler 全家族",
            "isExtension": False,
            "cards": [
                {
                    "id": "u11-c1",
                    "title": "JDBC 驱动加载、URL 格式与连接获取",
                    "examTag": "必考高频",
                    "diagramType": "jdbc_pipeline",
                    "plainExplain": "JDBC 就像统一电源插座：Java 用一套标准接口就能连 MySQL、H2、Oracle 等各种数据库，只需换对应的驱动插头。",
                    "bullets": [
                        "加载/注册驱动常用方法：**`Class.forName(\"驱动类名\")`**（或 `DriverManager.registerDriver`）",
                        "**`DriverManager`** 负责管理驱动，定义了注册驱动及获取连接的静态方法；**`getConnection(url, user, pwd)`** 返回 **`Connection`** 对象",
                        "**MySQL URL 拼写格式**：++`jdbc:mysql://hostname:port/database`++（==中间是 `//`，不是 `@`！==）",
                        "**`Connection`** 两大职责：① 获取执行 SQL 的对象；② **管理事务**",
                        "经典简答（**JDBC-ODBC 桥接三步**）：① 建立 JDBC-ODBC 桥接器 → ② 建 ODBC 数据源 → ③ 和 ODBC 数据源建立连接",
                    ],
                    "codeExample": "Class.forName(\"com.mysql.cj.jdbc.Driver\");\nConnection conn = DriverManager.getConnection(\n    \"jdbc:mysql://localhost:3306/demo\", \"root\", \"123456\");",
                    "trap": "考场陷阱：`DriverManager.getConnection()` 返回的是 **`Connection`**（不是 `Statement` 或 `ResultSet`）！URL 是 **`jdbc:mysql://主机:端口/库名`**！",
                    "keywords": ["drivermanager", "getconnection", "class.forname", "驱动", "connection", "桥接", "odbc", "url", "mysql"],
                },
                {
                    "id": "u11-c2",
                    "title": "Statement / PreparedStatement 与 ResultSet",
                    "examTag": "必考高频",
                    "diagramType": "jdbc_pipeline",
                    "plainExplain": "Statement 每次现场拼 SQL 容易被黑客钻空子；PreparedStatement 先把 SQL 模板预编译好再填空（?），又快又安全。",
                    "bullets": [
                        "**`PreparedStatement`** 是 `Statement` 子接口，用于执行 ++预编译 SQL（带 `?` 占位符，防 SQL 注入）++，==不是执行静态 SQL==；通过 **`conn.prepareStatement(sql)`** 创建（不是 `prepareCall`）",
                        "参数传入：使用 setter 方法传入参数值（如 `setInt`/`setString`，也可用 `setObject` 灵活传值，索引从 **`1`** 开始）",
                        "三大执行方法：**`executeQuery()`**（查 SELECT，返回 **`ResultSet`**）、**`executeUpdate()`**（增删改 **`INSERT`/`UPDATE`/`DELETE`**，返回影响行数）、**`execute()`**（可能返回多个结果）",
                        "SQL 筛选子句用 **`WHERE`**；**`ResultSet`** 初始化时游标位于 ++第一行之前++，调用 **`next()`** 下移一行（==不是 `last()`==），列取值支持 `rs.getString(1)`（**从 1 开始**）或 `rs.getString(\"name\")`",
                    ],
                    "codeExample": "PreparedStatement ps = conn.prepareStatement(\n    \"SELECT name FROM employee WHERE id=?\");\nps.setInt(1, 101);                  // 参数索引从 1 开始\nResultSet rs = ps.executeQuery();\nwhile (rs.next()) System.out.println(rs.getString(\"name\"));",
                    "trap": "考场陷阱：==ResultSet 初始化游标在第一行==必错（在**第一行之前**）！下移一行用 **`next()`**（不是 `last()`）！",
                    "keywords": ["statement", "preparedstatement", "preparestatement", "executequery", "executeupdate", "execute(", "resultset", "next()", "last()", "where", "预编译", "游标", "第一列", "insert"],
                },
                {
                    "id": "u11-c3",
                    "title": "JDBC 事务控制与资源释放",
                    "examTag": "简答/必考",
                    "diagramType": "jdbc_pipeline",
                    "plainExplain": "事务就像银行转账：“扣我的钱”和“加你的钱”绑成一个整体，全成功才 commit（拍板），中途出错立马 rollback（撤回）！",
                    "bullets": [
                        "**简答必背（事务四步）**：① 获取 **`Connection`** 连接对象 → ② **`conn.setAutoCommit(false)`** 关闭自动提交（开启事务） → ③ 执行多条 SQL，全部成功 **`conn.commit()`** → ④ 捕获异常 **`conn.rollback()`** 回滚",
                        "关闭资源顺序：按照创建**逆序关闭** → **`rs.close()` → `ps.close()` → `conn.close()`**（写在 `finally` 块中）",
                    ],
                    "codeExample": "try {\n    conn.setAutoCommit(false);  // 关闭自动提交，开启事务\n    // ... 执行多条 SQL ...\n    conn.commit();              // 提交\n} catch (Exception e) {\n    conn.rollback();            // 回滚！\n} finally {\n    // 逆序关闭: rs -> ps -> conn\n}",
                    "trap": "考场陷阱：回滚方法是 **`conn.rollback()`**（不是 `commit()` 或 `setAutoCommit()`）！",
                    "keywords": ["事务", "rollback", "commit", "setautocommit", "回滚", "释放"],
                },
                {
                    "id": "u11-c4",
                    "title": "DBUtils 与 ResultSetHandler 全家族",
                    "examTag": "选择/填空必考",
                    "diagramType": "jdbc_pipeline",
                    "plainExplain": "原生态 ResultSet 要一行行手动取值太累，Apache DBUtils 就像全自动分拣机，选对 Handler 就能把查出来的数据直接装成对象或列表！",
                    "bullets": [
                        "Apache DBUtils 核心类：**`QueryRunner`**（结合 Druid/C3P0 连接池自动管理连接与 SQL 执行）",
                        "**单行类**：**`BeanHandler`**（++第一条记录 → 指定 JavaBean 对象++）、`ArrayHandler`（第一条记录 → `Object[]` 数组）、`MapHandler`（第一条记录 → `Map`）",
                        "**多行类**：**`BeanListHandler`**（所有记录 → `List<JavaBean>`）、`ArrayListHandler`（每一条记录 → `Object[]`，再装入 `List`）、`MapListHandler`（所有记录 → `List<Map>`）",
                        "**单值类**：**`ScalarHandler`**（取某行某列单个值，常用于 `SELECT COUNT(*)`）",
                    ],
                    "codeExample": "QueryRunner qr = new QueryRunner(dataSource);\n// 查询单条图书记录并封装为 Book 对象：\nBook b = qr.query(\"SELECT * FROM ebook WHERE id=?\", new BeanHandler<>(Book.class), 1);\n// 查询多条图书列表：\nList<Book> list = qr.query(\"SELECT * FROM ebook\", new BeanListHandler<>(Book.class));",
                    "trap": "考场陷阱：选择题爱把 `ArrayHandler` 和 `ArrayListHandler` 或 `BeanHandler` 和 `BeanListHandler` 写混——带 **`List`** 的才是多行集合，不带 `List` 的只取**第一条**！",
                    "keywords": ["beanhandler", "beanlisthandler", "arrayhandler", "arraylisthandler", "scalarhandler", "dbutils", "resultsethandler", "queryrunner", "druid"],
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
            "summary": "Swing/MVC、顶层/中间容器、三大布局与默认布局、常用组件、事件三要素与鼠标事件分工",
            "isExtension": False,
            "cards": [
                {
                    "id": "u12-c1",
                    "title": "Swing 规范、顶层容器与尺寸设置",
                    "examTag": "核心基础",
                    "diagramType": "swing_layouts",
                    "plainExplain": "JFrame 就是带标题栏的大画框，JPanel 是透明小隔板；Swing 组件大多以字母 J 开头，Frame 不带 J 所以是旧版 AWT 的。",
                    "bullets": [
                        "**GUI** 即图形用户界面；使用 Swing 需导包 **`import javax.swing.*;`**；采用改进的 **MVC（模型-视图-控制器）** 设计规范",
                        "Swing vs AWT：**`JButton`、`JDialog`、`JLabel`** 属于 Swing；==`Frame`（不带 J）属于旧 AWT，不属于 Swing==",
                        "容器层级：`Container` 是 `Component` 子类（**同时具有容器和组件特征**）；**顶层容器**：++`JFrame`、`JDialog`、`JApplet`++（`Applet` 继承 `Panel`）；==`JPanel`（面板）不是顶层容器==",
                        "窗口与对话框：**`JScrollPane`** 带滚动条面板++只能添加一个组件++；**模态对话框**必须处理完才能操作其他窗口（==非模态不会阻塞==）；设置大小用 **`setSize(w, h)`**",
                    ],
                    "codeExample": "import javax.swing.*;\nJFrame f = new JFrame(\"我的窗口\");\nf.setSize(400, 300);\nf.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);\nf.setVisible(true);",
                    "trap": "考场陷阱：==“非模态对话框需处理完才能与其他窗口交互”必错==（那是**模态**对话框）！==`Frame` 不是 Swing 组件==！",
                    "keywords": ["gui", "javax.swing", "mvc", "jframe", "jdialog", "顶层容器", "setsize", "applet", "jpanel", "container", "jscrollpane", "模态", "frame"],
                },
                {
                    "id": "u12-c2",
                    "title": "三大布局管理器与默认布局",
                    "examTag": "必考高频",
                    "diagramType": "swing_layouts",
                    "plainExplain": "布局管理器就像自动排版助理：FlowLayout 像写作文从左到右换行，BorderLayout 把窗口分成东西南北中五块。",
                    "bullets": [
                        "可通过容器的 **`setLayout(...)`** 方法指定布局管理器",
                        "**`BorderLayout`**（边界布局）：分 `North`/`South`/`East`/`West`/`Center` 五区，是 ++`Window`、`JFrame`、`JDialog` 的默认布局++",
                        "**`FlowLayout`**（流式布局）：从左到右排列自动换行，是 ++`JPanel` 的默认布局++",
                        "**`GridLayout`**（网格布局）：把容器等分为 `rows × cols` 单元格",
                        "添加方向写法：`p.add(b, \"South\");` 或 `p.add(b, BorderLayout.SOUTH);`（注意是**容器.add(组件, 位置)**，==不是 `b.add(p, ...)`==）",
                    ],
                    "codeExample": "p.setLayout(new BorderLayout());\np.add(btn, BorderLayout.SOUTH);  // 放在容器 p 的下边（南）",
                    "trap": "考场陷阱：==“FlowLayout 把容器分为东南西北中五区”必错==（那是 **`BorderLayout`**）！`JPanel` 默认 **`FlowLayout`**，`JFrame` 默认 **`BorderLayout`**！",
                    "keywords": ["borderlayout", "flowlayout", "gridlayout", "布局", "setlayout", "默认布局", "south", "north", "center"],
                },
                {
                    "id": "u12-c3",
                    "title": "Swing 常用基本组件大全",
                    "examTag": "必考高频",
                    "diagramType": "swing_layouts",
                    "plainExplain": "Swing 组件就是界面积木：JLabel 贴文字不能打字获焦点，JTextField 是单行输入框，想写多行就换 JTextArea！",
                    "bullets": [
                        "**`JLabel`**：标签组件（显示文字/图标），==不能获取键盘焦点==",
                        "**`JButton`**：按钮组件，允许用户单击交互",
                        "**`JTextField`**：++单行文本框++（==不允许输入多行！==）；**`new JTextField(8)`** 的 `8` 表示 ++列宽++（不是行高/编号）",
                        "**`JTextArea`**：多行文本域；**`JPasswordField`**：密码框；**`JCheckBox`**：复选框（多选）；**`JRadioButton`**：单选钮（配合 `ButtonGroup`）",
                        "**`JComboBox`**：下拉框组件，默认不可编辑但调用 `setEditable(true)` 后 ++可以输入内容作为当前项显示++",
                    ],
                    "codeExample": "JLabel lbl = new JLabel(\"用户名\");\nJTextField tf = new JTextField(8); // 8 表示列宽（单行！）\nJComboBox<String> box = new JComboBox<>(new String[]{\"A\", \"B\"});\nbox.setEditable(true);             // 可输入内容",
                    "trap": "考场陷阱：==`JTextField` 允许多行文本==必错！==`JComboBox` 不可以输入内容==必错！==`new JTextField(8)` 的 8 是行高==必错（是**列宽**）！",
                    "keywords": ["jtextfield", "jtextarea", "jbutton", "jlabel", "jcombobox", "jcheckbox", "列宽", "焦点"],
                },
                {
                    "id": "u12-c4",
                    "title": "Swing 事件监听机制与鼠标事件分工",
                    "examTag": "必考高频",
                    "diagramType": "swing_layouts",
                    "plainExplain": "给按钮装监听器就像给门铃接线：按钮是事件源，点击是事件对象，响铃的接口是监听器——注意里面没有“触发器”这个词！",
                    "bullets": [
                        "**事件三类对象**：**事件源**（如 `JButton`）、**事件对象**（如 `ActionEvent`/`MouseEvent`）、**事件监听器**（如 `ActionListener`）—— ==不包括“触发器”！==",
                        "注册 vs 回调：给按钮 `b` 绑点击监听用 **`b.addActionListener(listen);`**；单击按钮/文本框/菜单项时真正执行的处理器方法是 **`actionPerformed(ActionEvent e)`**",
                        "鼠标事件类：点击或拖动鼠标触发的事件对象是 **`MouseEvent`**",
                        "鼠标监听器分工（常考判断）：**`MouseListener`**（点击/按下/释放/进出）、**`MouseMotionListener`**（++移动/拖动++）、`MouseWheelListener`（滚轮）",
                    ],
                    "codeExample": "JButton b = new JButton(\"确定\");\nb.addActionListener(new ActionListener() {\n    public void actionPerformed(ActionEvent e) {\n        System.out.println(\"按钮被点击!\");\n    }\n});",
                    "trap": "考场陷阱：==“所有鼠标事件都由 MouseListener 处理”必错==（拖动/移动归 **`MouseMotionListener`**）！单击时触发的处理器方法是 **`actionPerformed()`**（不是 `addActionListener()`）！",
                    "keywords": ["actionlistener", "addactionlistener", "actionevent", "actionperformed", "mouselistener", "mousemotionlistener", "mouseevent", "事件源", "触发器", "鼠标", "拖动", "监视器"],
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
            "summary": "突破数组定长限制：ArrayList<E>、HashSet<E>、HashMap<K,V> 与增强 for-each 实战",
            "isExtension": True,
            "cards": [
                {
                    "id": "e1-c1",
                    "title": "ArrayList<E> 动态数组、HashSet 与长度三兄弟",
                    "examTag": "拓展实战",
                    "diagramType": "array_dims",
                    "plainExplain": "普通数组像固定座位的电影院，一旦造好不能加座；ArrayList 像会自动扩建的魔法背包，HashSet 则是自动去重的魔法袋！",
                    "bullets": [
                        "`ArrayList<String>` 动态增删：`add()`、`get(i)`、`remove(i)`；支持增强 `for (String s : bag)` 遍历",
                        "`HashSet<E>` 特点：元素**不重复、无固定顺序**，适合快速去重与 `contains()` 判存在",
                        "长度三兄弟对比：数组 **`arr.length`**（属性）、String **`s.length()`**（方法）、集合 **`list.size()`**（方法）",
                        "泛型尖括号内++必须是引用类型++（写 `Integer` 而不是 `int`）",
                    ],
                    "codeExample": "ArrayList<String> bag = new ArrayList<>();\nbag.add(\"宝石\");\nfor (String item : bag) System.out.println(item);\nSystem.out.println(bag.size()); // 1",
                    "trap": "拓展提醒：本秘境不计入期末必考通关率，但写任何实际 Java 项目每天都会用到！",
                    "keywords": ["arraylist", "hashset", "size()", "动态", "集合", "for-each"],
                },
                {
                    "id": "e1-c2",
                    "title": "HashMap<K, V> 键值对高速查询",
                    "examTag": "拓展实战",
                    "diagramType": "array_dims",
                    "plainExplain": "HashMap 就像手机通讯录：你输入名字（Key），几乎瞬间 O(1) 就能查出对应电话号码或战力值（Value）。",
                    "bullets": [
                        "`HashMap<String, Integer>` 存储 **Key → Value** 键值对，按 Key 查找平均 **`O(1)`**",
                        "常用 API：`put(k, v)`、`get(k)`、`getOrDefault(k, 0)`（统计频次神器）、`entrySet()` 遍历",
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
            "summary": "try-with-resources、Lambda、record、Stream 与 Optional 现代工程写法",
            "isExtension": True,
            "cards": [
                {
                    "id": "e2-c1",
                    "title": "try-with-resources 与 Optional 防空",
                    "examTag": "拓展实战",
                    "diagramType": "io_streams",
                    "plainExplain": "以前打开文件必须手写 finally close()，现在放进 try(...) 圆括号里会自动锁好；Optional 则像防空指针的保险盒。",
                    "bullets": [
                        "语法：`try (BufferedReader br = new BufferedReader(...)) { ... }`",
                        "凡是实现 **`AutoCloseable`** 的流或数据库连接，离开 try 块++自动安全关闭++",
                        "`Optional<T>` 用 `ofNullable(x).orElse(defaultVal)` 显式表达“可能为空”，减少 `NullPointerException`",
                    ],
                    "codeExample": "try (var br = new BufferedReader(new FileReader(\"a.txt\"))) {\n    System.out.println(br.readLine());\n} // 无需手写 br.close()！",
                    "trap": "拓展提醒：期末试卷按经典 Java 8 语法作答；日常写代码强烈推荐现代写法！",
                    "keywords": ["try-with-resources", "autocloseable", "自动关闭", "optional"],
                },
                {
                    "id": "e2-c2",
                    "title": "Lambda、Stream 流水线与 record 数据类",
                    "examTag": "拓展实战",
                    "diagramType": "oop_polymorphism",
                    "plainExplain": "Lambda 用一行箭头替代冗长匿名类；Stream 把过滤统计串成流水线；record 一行搞定数据卡片类。",
                    "bullets": [
                        "Lambda：`btn.addActionListener(e -> System.out.println(\"Clicked\"));` 替代臃肿匿名内部类",
                        "Stream：`list.stream().filter(x -> x > 10).toList()` 一行完成筛选转换",
                        "`record HeroCard(String name, int power) {}` 自动生成构造、getter、`equals`、`toString`",
                    ],
                    "codeExample": "record HeroCard(String name, int power) {}\nvar strong = heroes.stream().filter(h -> h.power() >= 80).toList();",
                    "trap": "拓展提醒：Lambda 仅适用于++只有一个抽象方法的函数式接口++（如 `ActionListener`）。",
                    "keywords": ["lambda", "record", "stream", "函数式", "->"],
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
            "summary": "5 秒读懂英文 Exception 报错栈、调试清单、二分查找与双指针直觉",
            "isExtension": True,
            "cards": [
                {
                    "id": "e3-c1",
                    "title": "5 秒破译 JDK 报错栈与调试清单",
                    "examTag": "拓展实战",
                    "diagramType": "exception_flow",
                    "plainExplain": "看到一大屏红字别慌！其实真相就藏在第一行 `because` 后面和第一个你自己写的类名行号里。",
                    "bullets": [
                        "第一眼看**异常类型 + 冒号后原因**（如 JDK 14+ 精准提示 `because \"s\" is null`）",
                        "第二眼找栈追踪里**你自己写的类名与行号**（如 `Main.java:12`），忽略库内部调用帧",
                        "3 步调试清单：① 看行号前变量值 → ② 打印中间结果 → ③ 写最小复现用例定位",
                    ],
                    "codeExample": "NullPointerException: Cannot invoke \"String.length()\" because \"s\" is null\n    at Main.main(Main.java:12)  // <- 直接跳去第 12 行查 s!",
                    "trap": "拓展提醒：学会看报错栈，定位 Bug 速度能提升 10 倍！",
                    "keywords": ["报错栈", "nullpointer", "because", "exception", "调试"],
                },
                {
                    "id": "e3-c2",
                    "title": "二分查找 O(log n) 与双指针直觉",
                    "examTag": "拓展实战",
                    "diagramType": "array_dims",
                    "plainExplain": "二分像猜 1~100 数字，每次先猜中间排除一半；双指针像左右两根手指同时往中间靠，优雅判断回文或反转数组！",
                    "bullets": [
                        "二分核心前提：待查找数组必须 ++有序++（升序或降序），复杂度 **`O(log n)`**",
                        "安全中点：`mid = left + (right - left) / 2`（防 `left + right` 整数溢出）",
                        "双指针套路：`left = 0, right = arr.length - 1`，边比较边 `left++`、`right--`（回文判断/数组反转 `O(n)` 原地搞定）",
                    ],
                    "codeExample": "while (left <= right) {\n    int mid = left + (right - left) / 2;\n    if (arr[mid] == target) return mid;\n    else if (arr[mid] < target) left = mid + 1;\n    else right = mid - 1;\n}",
                    "trap": "拓展提醒：==无序数组不能直接用二分查找==！",
                    "keywords": ["二分", "有序", "log", "查找", "双指针"],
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
