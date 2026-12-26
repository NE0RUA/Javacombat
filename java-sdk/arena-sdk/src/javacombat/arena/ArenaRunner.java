package javacombat.arena;

import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

/**
 * Loads a simple line-based level spec file (written by Node jdkRunner.js),
 * executes student's HeroAction.run(Hero hero), and prints timeline JSON between
 * <<<ARENA_JSON_START>>> and <<<ARENA_JSON_END>>>.
 */
public class ArenaRunner {
    public static void main(String[] args) throws Exception {
        if (args.length < 1) {
            throw new IllegalArgumentException("Missing level spec file path");
        }
        int optimalLines = 15;
        int studentLines = 0;
        GridWorld world = new GridWorld();
        List<String> gridRows = new ArrayList<>();

        for (String line : Files.readAllLines(Path.of(args[0]), StandardCharsets.UTF_8)) {
            if (line.startsWith("ROW:")) {
                gridRows.add(line.substring(4));
            } else if (line.startsWith("DOOR:")) {
                String[] p = line.substring(5).split(",");
                world.addDoor(Integer.parseInt(p[0]), Integer.parseInt(p[1]), Integer.parseInt(p[2]));
            } else if (line.startsWith("ENEMY:")) {
                String[] p = line.substring(6).split(",");
                world.addEnemy(Integer.parseInt(p[0]), Integer.parseInt(p[1]), p[2], Integer.parseInt(p[3]), p.length > 4 ? p[4] : "slime");
            } else if (line.startsWith("OPTIMAL_LINES:")) {
                optimalLines = Integer.parseInt(line.substring(14).trim());
            } else if (line.startsWith("STUDENT_LINES:")) {
                studentLines = Integer.parseInt(line.substring(14).trim());
            }
        }
        world.addGrid(gridRows.toArray(new String[0]));

        Hero hero = new Hero(world);
        String runtimeError = null;
        try {
            Class<?> actionCls = Class.forName("HeroAction");
            Object actionObj = actionCls.getDeclaredConstructor().newInstance();
            Method runMethod = actionCls.getMethod("run", Hero.class);
            runMethod.invoke(actionObj, hero);
        } catch (java.lang.reflect.InvocationTargetException ite) {
            Throwable cause = ite.getCause() != null ? ite.getCause() : ite;
            runtimeError = cause.getClass().getSimpleName() + ": " + cause.getMessage();
            world.emitEvent("error", hero.getX(), hero.getY(), runtimeError);
        } catch (Throwable t) {
            runtimeError = t.getClass().getSimpleName() + ": " + t.getMessage();
            world.emitEvent("error", hero.getX(), hero.getY(), runtimeError);
        }

        boolean reachedGoal = (hero.getX() == world.goalX && hero.getY() == world.goalY);
        boolean allGems = (hero.getCollectedGems() == world.totalGems);
        boolean allEnemies = world.allEnemiesDefeated();
        boolean passed = (runtimeError == null) && reachedGoal;

        int stars = 0;
        if (passed) {
            stars = 1;
            if (allGems && allEnemies) stars = 2;
            if (stars == 2 && (studentLines == 0 || studentLines <= optimalLines)) stars = 3;
        }

        StringBuilder sb = new StringBuilder();
        sb.append("{\"passed\":").append(passed)
          .append(",\"reachedGoal\":").append(reachedGoal)
          .append(",\"gemsCollected\":").append(hero.getCollectedGems())
          .append(",\"totalGems\":").append(world.totalGems)
          .append(",\"allEnemiesDefeated\":").append(allEnemies)
          .append(",\"stars\":").append(stars)
          .append(",\"studentLines\":").append(studentLines)
          .append(",\"optimalLines\":").append(optimalLines)
          .append(",\"finalX\":").append(hero.getX())
          .append(",\"finalY\":").append(hero.getY());
        if (runtimeError != null) {
            sb.append(",\"error\":\"").append(GridWorld.esc(runtimeError)).append("\"");
        }
        sb.append(",\"events\":[");
        for (int i = 0; i < world.events.size(); i++) {
            if (i > 0) sb.append(",");
            sb.append(world.events.get(i));
        }
        sb.append("]}");

        System.out.println("<<<ARENA_JSON_START>>>");
        System.out.println(sb.toString());
        System.out.println("<<<ARENA_JSON_END>>>");
    }
}
