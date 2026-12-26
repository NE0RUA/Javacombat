package javacombat.judge;

import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

/**
 * Verifies simple reflection assertions from a spec file (lines: kind|name|parent).
 * Supported kinds: class, abstract, interface, extends
 */
public class OopAssert {
    private static String esc(String s) {
        return s == null ? "" : s.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    public static void main(String[] args) throws Exception {
        if (args.length < 1) {
            System.out.println("<<<OOP_JSON_START>>>[]<<<OOP_JSON_END>>>");
            return;
        }
        List<String> results = new ArrayList<>();
        for (String line : Files.readAllLines(Path.of(args[0]), StandardCharsets.UTF_8)) {
            line = line.trim();
            if (line.isEmpty()) continue;
            String[] parts = line.split("\\|");
            String kind = parts[0];
            String name = parts[1];
            String parent = parts.length > 2 ? parts[2] : "";
            boolean ok = false;
            String msg = "";
            try {
                Class<?> c = Class.forName(name);
                switch (kind) {
                    case "class":
                        ok = !c.isInterface();
                        msg = ok ? "已定义类 " + name : name + " 不是普通类";
                        break;
                    case "abstract":
                        ok = Modifier.isAbstract(c.getModifiers()) && !c.isInterface();
                        msg = ok ? "已定义抽象类 " + name : name + " 必须使用 abstract 修饰";
                        break;
                    case "interface":
                        ok = c.isInterface();
                        msg = ok ? "已定义接口 " + name : name + " 必须使用 interface 定义";
                        break;
                    case "extends":
                        Class<?> sup = c.getSuperclass();
                        ok = sup != null && (sup.getSimpleName().equals(parent) || sup.getName().equals(parent));
                        msg = ok ? name + " 正确继承自 " + parent : name + " 未继承 " + parent;
                        break;
                    default:
                        ok = true;
                        msg = "跳过未知检查 " + kind;
                }
            } catch (ClassNotFoundException e) {
                msg = "未找到类/接口: " + name;
            }
            results.add("{\"label\":\"" + esc(msg) + "\",\"passed\":" + ok + "}");
        }
        System.out.println("<<<OOP_JSON_START>>>[" + String.join(",", results) + "]<<<OOP_JSON_END>>>");
    }
}
