import java.util.zip.ZipFile;
import javax.imageio.ImageIO;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import java.util.HashSet;
import org.mozilla.javascript.Context;
import org.mozilla.javascript.Scriptable;

class NativeCheck {
    public static void main(String[] args) throws Exception {
        try(var zip=new ZipFile(args[0]);var cx=Context.enter()) {
            int pngCount=0;
            Set<String> sfxFound=new HashSet<>();
            String[] expectedSfx = {
                "click","tick","modal_open","modal_close","page_turn","splash_chime",
                "step","compile_run","spell","attack","crit","shield_break",
                "hurt","error","victory","level_up","gem","clear"
            };
            for(var e:java.util.Collections.list(zip.entries())){
                var name=e.getName();
                if(name.endsWith(".html")||name.endsWith(".css")||name.endsWith(".vue"))throw new AssertionError(name);
                if(name.contains("duck_"))throw new AssertionError("Legacy duck sprite bundled: "+name);
                if(name.endsWith(".dex")){
                    String bytes=new String(zip.getInputStream(e).readAllBytes(),StandardCharsets.ISO_8859_1);
                    if(bytes.contains("Landroid/webkit/WebView;")||bytes.contains("InteractiveSession"))throw new AssertionError("WebView dependency");
                }
                if(name.startsWith("assets/sfx/")&&name.endsWith(".ogg")){
                    if(e.getSize()<=500)throw new AssertionError("SFX too small: "+name+" ("+e.getSize()+")");
                    String base=name.substring("assets/sfx/".length(),name.length()-4);
                    sfxFound.add(base);
                    continue;
                }
                if(!name.startsWith("assets/")||!name.endsWith(".png"))continue;
                var image=ImageIO.read(zip.getInputStream(e));
                if(image==null)throw new AssertionError(name);
                if(name.startsWith("assets/art/characters/")||name.startsWith("assets/art/enemies/")){
                    int opaque=0,transp=0;
                    for(int y=0;y<image.getHeight();y++)for(int x=0;x<image.getWidth();x++){
                        int a=image.getRGB(x,y)>>>24;
                        if(a>180)opaque++;
                        else if(a<25)transp++;
                    }
                    if(opaque<100||transp<100)throw new AssertionError("Bad cutout alpha in "+name+" opaque="+opaque+" transp="+transp);
                }
                pngCount++;
            }
            if(pngCount!=191)throw new AssertionError("Expected 191 PNGs, got "+pngCount);
            for(String s:expectedSfx){
                if(!sfxFound.contains(s))throw new AssertionError("Missing SFX: "+s+".ogg");
            }
            System.out.println("191 PNGs decoded (6 heroes + 1 boss + 3 enemies + 1 banner + 180 media), cutouts verified, 18 OGG SFX present, zero ducks/HTML/WebView");
            cx.setOptimizationLevel(-1);cx.setLanguageVersion(Context.VERSION_ES6);cx.setClassShutter(name->false);
            Scriptable env=cx.initSafeStandardObjects();
            for(String path:new String[]{"engine.js","arena-levels.json","labs.json","catalog.json","question-bank.json","papers.json"}){
                String s=new String(zip.getInputStream(zip.getEntry("assets/"+path)).readAllBytes(),StandardCharsets.UTF_8);
                if(path.endsWith(".json"))s="var "+path.split("[.-]")[0]+"="+s;
                cx.evaluateString(env,s,path,1,null);
            }
            String tests="""
                var examples=labs.filter(function(l){return l.mode==='console_oop'&&!l.solutionCode.includes('请根据题干要求')});
                if(examples.length!==24||arena.length!==11||papers.length!==21||question.length!==641||labs.length!==38||catalog.reduce(function(n,u){return n+u.cards.length},0)!==48)throw Error('catalog');
                arena.concat(examples).forEach(function(l){
                   var data=JSON.stringify({code:l.solutionCode,level:l.grid?l:null,input:initial(l)});
                   var r=JSON.parse(execute(data));
                   if(!r.passed)throw Error(l.id+' '+r.error)
                });
                arena.forEach(function(l){
                    var p=l.parsons;
                    var code=[p.wrapperPrefix].concat(p.blocks.map(function(b){return b.display.replace('____',b.blankAnswer)}),[p.wrapperSuffix]).join('\\n');
                    if(!run(code,l).passed)throw Error('Puzzle '+l.id);
                });
                if(run("class Main {public static void main(String[] args){while(true){}}}",null,"").passed)throw Error("limit");
                "Passed 11 arenas, 11 puzzles, 24 labs, loop limit and content counts"
                """;
            System.out.println(cx.evaluateString(env,tests,"tests",1,null));
            checkAndroidIcuRegexes();
        }
    }

    private static void checkAndroidIcuRegexes() throws Exception {
        java.nio.file.Path[] candidates = {
            java.nio.file.Path.of("android/app/src/native/java/cn/javacombat/adventure/ThemeTokens.kt"),
            java.nio.file.Path.of("app/src/native/java/cn/javacombat/adventure/ThemeTokens.kt"),
        };
        java.nio.file.Path srcPath = null;
        for (var p : candidates) {
            if (java.nio.file.Files.exists(p)) { srcPath = p; break; }
        }
        if (srcPath == null) throw new AssertionError("ThemeTokens.kt not found for ICU regex check");
        String src = java.nio.file.Files.readString(srcPath, StandardCharsets.UTF_8);
        var extractor = java.util.regex.Pattern.compile(
            "(?:safeRegex|Regex)\\(\\s*(?:\"\"\"([\\s\\S]*?)\"\"\"|\"((?:\\\\.|[^\"\\\\])*)\")"
        );
        var matcher = extractor.matcher(src);
        int checked = 0;
        while (matcher.find()) {
            boolean raw = matcher.group(1) != null;
            String pat = raw ? matcher.group(1) : unescapeKotlinString(matcher.group(2));
            java.util.regex.Pattern.compile(pat);
            assertNoUnescapedLoneBraces(pat, srcPath.toString());
            checked++;
        }
        if (checked < 40) throw new AssertionError("Expected >=40 regexes in ThemeTokens.kt, checked " + checked);
        System.out.println("ICU regex check passed (" + checked + " patterns verified)");
    }

    private static String unescapeKotlinString(String s) {
        StringBuilder sb = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '\\' && i + 1 < s.length()) {
                char n = s.charAt(++i);
                switch (n) {
                    case 'n': sb.append('\n'); break;
                    case 'r': sb.append('\r'); break;
                    case 't': sb.append('\t'); break;
                    case '"': sb.append('"'); break;
                    case '\\': sb.append('\\'); break;
                    case '\'': sb.append('\''); break;
                    case 'u':
                        if (i + 4 < s.length()) {
                            sb.append((char) Integer.parseInt(s.substring(i + 1, i + 5), 16));
                            i += 4;
                        } else {
                            sb.append("\\u");
                        }
                        break;
                    default:
                        sb.append('\\').append(n);
                        break;
                }
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    private static void assertNoUnescapedLoneBraces(String pat, String label) {
        boolean inClass = false;
        var quant = java.util.regex.Pattern.compile("\\{\\d+(?:,\\d*)?\\}");
        for (int i = 0; i < pat.length(); i++) {
            char c = pat.charAt(i);
            if (c == '\\') { i++; continue; }
            if (inClass) {
                if (c == ']') inClass = false;
                continue;
            }
            if (c == '[') { inClass = true; continue; }
            if (c == '{') {
                var qm = quant.matcher(pat).region(i, pat.length());
                if (qm.lookingAt()) {
                    i = qm.end() - 1;
                    continue;
                }
                throw new AssertionError("Unescaped '{' outside quantifier in " + label + ": " + pat);
            }
            if (c == '}') {
                throw new AssertionError("Unescaped '}' outside quantifier in " + label + ": " + pat);
            }
        }
    }
}
