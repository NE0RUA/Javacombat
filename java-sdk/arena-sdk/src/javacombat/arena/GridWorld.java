package javacombat.arena;

import java.util.*;

public class GridWorld {
    public int width;
    public int height;
    public char[][] cells;
    public int startX, startY;
    public int goalX, goalY;
    public Set<String> gems = new LinkedHashSet<>();
    public int totalGems = 0;
    public Map<String, Integer> doors = new LinkedHashMap<>();
    public Set<String> openedDoors = new LinkedHashSet<>();
    public List<Enemy> enemies = new ArrayList<>();
    public List<String> events = new ArrayList<>();
    public Map<String, String> vars = new LinkedHashMap<>();
    public int maxSteps = 200;
    public int steps = 0;

    public static String key(int x, int y) {
        return x + "," + y;
    }

    public void addGrid(String[] rows) {
        height = rows.length;
        width = rows[0].length();
        cells = new char[height][width];
        for (int y = 0; y < height; y++) {
            String row = rows[y];
            for (int x = 0; x < width; x++) {
                char c = x < row.length() ? row.charAt(x) : '#';
                if (c == 'S') {
                    startX = x; startY = y; cells[y][x] = '.';
                } else if (c == 'G') {
                    goalX = x; goalY = y; cells[y][x] = 'G';
                } else if (c == '*') {
                    gems.add(key(x, y)); totalGems++; cells[y][x] = '.';
                } else if (c == 'E') {
                    cells[y][x] = '.';
                } else {
                    cells[y][x] = c;
                }
            }
        }
    }

    public void addDoor(int x, int y, int code) {
        doors.put(key(x, y), code);
    }

    public void addEnemy(int x, int y, String name, int hp, String kind) {
        enemies.add(new Enemy(x, y, name, hp, kind));
    }

    public boolean inBounds(int x, int y) {
        return x >= 0 && y >= 0 && x < width && y < height;
    }

    public Enemy getEnemyAt(int x, int y) {
        for (Enemy e : enemies) {
            if (e.alive && e.x == x && e.y == y) return e;
        }
        return null;
    }

    public boolean isBlocked(int x, int y) {
        if (!inBounds(x, y)) return true;
        if (cells[y][x] == '#') return true;
        String k = key(x, y);
        if (doors.containsKey(k) && !openedDoors.contains(k)) return true;
        if (getEnemyAt(x, y) != null) return true;
        return false;
    }

    public void stepGuard() {
        steps++;
        if (steps > maxSteps) {
            throw new RuntimeException("超过最大步数限制 (" + maxSteps + ")，请检查是否出现死循环！");
        }
    }

    public void emitEvent(String type, int x, int y, String detail) {
        StringBuilder sb = new StringBuilder();
        sb.append("{\"type\":\"").append(esc(type))
          .append("\",\"x\":").append(x)
          .append(",\"y\":").append(y)
          .append(",\"detail\":\"").append(esc(detail)).append("\"");
        if (!vars.isEmpty()) {
            sb.append(",\"vars\":{");
            boolean first = true;
            for (Map.Entry<String, String> en : vars.entrySet()) {
                if (!first) sb.append(",");
                sb.append("\"").append(esc(en.getKey())).append("\":\"").append(esc(en.getValue())).append("\"");
                first = false;
            }
            sb.append("}");
        }
        sb.append("}");
        events.add(sb.toString());
    }

    public boolean allEnemiesDefeated() {
        for (Enemy e : enemies) if (e.alive) return false;
        return true;
    }

    public static String esc(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n").replace("\r", "");
    }
}
