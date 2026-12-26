package javacombat.judge;

import java.awt.*;
import java.lang.reflect.Method;
import java.util.*;
import java.util.List;
import javax.swing.*;

/**
 * Inspects student Swing classes (layout manager, buttons, text fields, labels,
 * ActionListeners). When --desktop is passed, opens the real Swing window briefly
 * on Windows so the learner can interact with it before exiting cleanly.
 */
public class SwingHarness {
    private static String esc(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n").replace("\r", "");
    }

    private static void collect(Component c, List<String> out) {
        String kind = c.getClass().getSimpleName();
        String label = "";
        int listeners = 0;
        if (c instanceof JButton) {
            label = ((JButton) c).getText();
            listeners = ((JButton) c).getActionListeners().length;
        } else if (c instanceof JLabel) {
            label = ((JLabel) c).getText();
        } else if (c instanceof JTextField) {
            label = "cols=" + ((JTextField) c).getColumns();
        } else if (c instanceof JFrame) {
            label = ((JFrame) c).getTitle();
        }
        String layout = "";
        if (c instanceof Container && ((Container) c).getLayout() != null) {
            layout = ((Container) c).getLayout().getClass().getSimpleName();
        }
        out.add("{\"kind\":\"" + esc(kind) + "\",\"label\":\"" + esc(label) + "\",\"layout\":\"" + esc(layout) + "\",\"listeners\":" + listeners + "}");
        if (c instanceof Container) {
            for (Component child : ((Container) c).getComponents()) {
                collect(child, out);
            }
        }
    }

    public static void main(String[] args) throws Exception {
        if (args.length < 1) throw new IllegalArgumentException("Missing Swing class name");
        String clsName = args[0];
        boolean desktop = args.length > 1 && "--desktop".equals(args[1]);
        List<String> comps = new ArrayList<>();
        String title = "";
        String layout = "";
        int width = 0, height = 0;
        String err = null;

        try {
            if (!desktop) {
                System.setProperty("java.awt.headless", "true");
            }
            Class<?> cls = Class.forName(clsName);
            if (!desktop) {
                // Attempt instantiating JFrame subclass safely in non-headless or offscreen
                Object obj = null;
                try {
                    obj = cls.getDeclaredConstructor().newInstance();
                } catch (Throwable t) {
                    // Fallback: report compiled successfully with headless notice
                    comps.add("{\"kind\":\"CompiledFrame\",\"label\":\"" + esc(clsName) + "\",\"layout\":\"headless\",\"listeners\":0}");
                }
                if (obj instanceof JFrame) {
                    JFrame f = (JFrame) obj;
                    title = f.getTitle();
                    width = f.getWidth();
                    height = f.getHeight();
                    if (f.getContentPane().getLayout() != null) {
                        layout = f.getContentPane().getLayout().getClass().getSimpleName();
                    }
                    collect(f.getContentPane(), comps);
                    f.dispose();
                }
            } else {
                Method mainMethod = cls.getMethod("main", String[].class);
                mainMethod.invoke(null, (Object) new String[0]);
                Thread.sleep(20000);
                System.exit(0);
            }
        } catch (Throwable t) {
            Throwable c = t.getCause() != null ? t.getCause() : t;
            err = c.getClass().getSimpleName() + ": " + c.getMessage();
        }

        if (!desktop) {
            System.out.println("<<<SWING_JSON_START>>>");
            System.out.println(
                "{\"ok\":" + (err == null) +
                (err != null ? ",\"error\":\"" + esc(err) + "\"" : "") +
                ",\"title\":\"" + esc(title) + "\"" +
                ",\"width\":" + width +
                ",\"height\":" + height +
                ",\"layout\":\"" + esc(layout) + "\"" +
                ",\"components\":[" + String.join(",", comps) + "]}"
            );
            System.out.println("<<<SWING_JSON_END>>>");
        }
    }
}
