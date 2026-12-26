package javacombat.arena;

public abstract class Companion {
    protected String name;
    protected String element;

    public Companion(String name, String element) {
        this.name = name;
        this.element = element;
    }

    public String getName() {
        return name;
    }

    public String getElement() {
        return element;
    }

    public abstract void skill(Hero hero);
}
