package javacombat.arena;

public class Hero {
    private final GridWorld world;
    private int x;
    private int y;
    private int hp = 100;
    private int collectedGems = 0;

    public Hero(GridWorld world) {
        this.world = world;
        this.x = world.startX;
        this.y = world.startY;
        world.emitEvent("spawn", x, y, "英雄降临战场");
    }

    private int[] dirDelta(String dir) {
        if (dir == null) return new int[]{1, 0};
        switch (dir.toLowerCase()) {
            case "right": case "east": return new int[]{1, 0};
            case "left": case "west": return new int[]{-1, 0};
            case "up": case "north": return new int[]{0, -1};
            case "down": case "south": return new int[]{0, 1};
            default: return new int[]{1, 0};
        }
    }

    public void moveRight() { move("right"); }
    public void moveLeft() { move("left"); }
    public void moveUp() { move("up"); }
    public void moveDown() { move("down"); }

    public void moveRight(int steps) { for (int i = 0; i < steps; i++) moveRight(); }
    public void moveLeft(int steps) { for (int i = 0; i < steps; i++) moveLeft(); }
    public void moveUp(int steps) { for (int i = 0; i < steps; i++) moveUp(); }
    public void moveDown(int steps) { for (int i = 0; i < steps; i++) moveDown(); }

    private void move(String dir) {
        world.stepGuard();
        int[] d = dirDelta(dir);
        int nx = x + d[0];
        int ny = y + d[1];
        if (world.isBlocked(nx, ny)) {
            world.emitEvent("blocked", x, y, "前方受阻: (" + nx + "," + ny + ")");
            return;
        }
        x = nx;
        y = ny;
        world.emitEvent("move", x, y, dir);
    }

    public boolean canMove(String dir) {
        int[] d = dirDelta(dir);
        return !world.isBlocked(x + d[0], y + d[1]);
    }

    public boolean hasEnemyAhead() {
        return world.getEnemyAt(x + 1, y) != null;
    }

    public void collectGem() {
        world.stepGuard();
        String k = GridWorld.key(x, y);
        if (world.gems.remove(k)) {
            collectedGems++;
            world.emitEvent("gem", x, y, "宝石 +1 (共 " + collectedGems + "/" + world.totalGems + ")");
        } else {
            world.emitEvent("say", x, y, "脚下没有宝石");
        }
    }

    public void attack() {
        world.stepGuard();
        int[][] dirs = {{1, 0}, {0, -1}, {0, 1}, {-1, 0}};
        for (int[] d : dirs) {
            if (world.getEnemyAt(x + d[0], y + d[1]) != null) {
                attackCoords(x + d[0], y + d[1], "auto");
                return;
            }
        }
        world.emitEvent("attack", x, y, "挥空了！");
    }

    public void attack(String dir) {
        world.stepGuard();
        int[] d = dirDelta(dir);
        attackCoords(x + d[0], y + d[1], dir);
    }

    private void attackCoords(int tx, int ty, String dir) {
        Enemy e = world.getEnemyAt(tx, ty);
        if (e == null) {
            world.emitEvent("attack", x, y, dir + ":miss");
            return;
        }
        e.hp -= 1;
        if (e.hp <= 0) {
            e.alive = false;
            world.emitEvent("kill", tx, ty, "击败了 " + e.name + "!");
        } else {
            world.emitEvent("attack", tx, ty, "击中 " + e.name + " (HP " + e.hp + "/" + e.maxHp + ")");
        }
    }

    public void unlockDoor(int code) {
        world.stepGuard();
        int[][] dirs = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}, {0, 0}};
        for (int[] d : dirs) {
            String k = GridWorld.key(x + d[0], y + d[1]);
            Integer expected = world.doors.get(k);
            if (expected != null && !world.openedDoors.contains(k)) {
                if (expected == code) {
                    world.openedDoors.add(k);
                    world.emitEvent("unlock", x + d[0], y + d[1], "密门解锁成功 (" + code + ")");
                } else {
                    world.emitEvent("blocked", x + d[0], y + d[1], "密码错误: " + code);
                }
                return;
            }
        }
        world.emitEvent("say", x, y, "附近没有密门");
    }

    public void summon(Companion companion) {
        if (companion == null) return;
        world.stepGuard();
        world.emitEvent("summon", x, y, companion.getName() + ":" + companion.getElement());
        companion.skill(this);
    }

    public void say(String msg) {
        world.emitEvent("say", x, y, msg);
    }

    public void logVar(String name, Object val) {
        world.vars.put(name, String.valueOf(val));
        world.emitEvent("var", x, y, name + "=" + val);
    }

    public int getX() { return x; }
    public int getY() { return y; }
    public int getHp() { return hp; }
    public int getCollectedGems() { return collectedGems; }
}
