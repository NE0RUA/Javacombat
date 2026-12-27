import java.util.zip.ZipFile;
import javax.imageio.ImageIO;
import java.nio.charset.StandardCharsets;
import org.mozilla.javascript.Context;
import org.mozilla.javascript.Function;
import org.mozilla.javascript.Scriptable;

class NativeCheck {
    public static void main(String[] args) throws Exception {
        try(var zip=new ZipFile(args[0]);var cx=Context.enter()) {
            int count=0;
            for(var e:java.util.Collections.list(zip.entries())){
                var name=e.getName();
                if(name.endsWith(".html")||name.endsWith(".css")||name.endsWith(".vue"))throw new AssertionError(name);
                if(name.endsWith(".dex")){
                    String bytes=new String(zip.getInputStream(e).readAllBytes(),StandardCharsets.ISO_8859_1);
                    if(bytes.contains("Landroid/webkit/WebView;")||bytes.contains("InteractiveSession"))throw new AssertionError("WebView dependency");
                }
                if(!name.startsWith("assets/")||!name.endsWith(".png"))continue;
                var image=ImageIO.read(zip.getInputStream(e));
                if(image==null)throw new AssertionError(name);
                if(name.contains("duck_")){
                    int pixels=0;
                    for(int y=0;y<image.getHeight();y++)for(int x=0;x<image.getWidth();x++)if((image.getRGB(x,y)>>>24)>100)pixels++;
                    if(pixels<100)throw new AssertionError("Blank: "+name);
                }
                count++;
            }
            if(count!=193)throw new AssertionError(count);
            System.out.println("193 PNGs decoded, avatar opacity checked, no HTML or WebView");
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
        }
    }
}
