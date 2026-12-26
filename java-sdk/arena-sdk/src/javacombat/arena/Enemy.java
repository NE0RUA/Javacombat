package javacombat.arena;

public class Enemy {
    public int x;
    public int y;
    public String name;
    public int hp;
    public int maxHp;
    public String kind;
    public boolean alive = true;

    public Enemy(int x, int y, String name, int hp, String kind) {
        this.x = x;
        this.y = y;
        this.name = name;
        this.hp = hp;
        this.maxHp = hp;
        this.kind = kind == null ? "slime" : kind;
    }
}
