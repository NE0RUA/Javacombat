package cn.javacombat.adventure
import org.json.*
import android.content.Context
import org.mozilla.javascript.Context as Rhino
import org.mozilla.javascript.Function
import org.mozilla.javascript.Scriptable

internal object Engine {
    // Only called on the worker. Code entered in the editor is data, never an evaluated script.
    private var scope:Scriptable?=null
    fun execute(ctx:Context,src:String,level:JSONObject?,input:String):JSONObject{
        return try{
            Rhino.enter().use{cx->
                cx.optimizationLevel=-1
                cx.languageVersion=Rhino.VERSION_ES6
                cx.setClassShutter{false}
                val env=scope?:cx.initSafeStandardObjects().also{
                    ctx.assets.open("engine.js").bufferedReader().use{reader->cx.evaluateReader(it,reader,"engine",1,null)}
                    scope=it
                }
                val payload=JSONObject().put("code",src).put("level",level?:JSONObject.NULL).put("input",input).toString()
                val fn=env.get("execute",env) as Function
                JSONObject(Rhino.toString(fn.call(cx,env,env,arrayOf(payload))))
            }
        }catch(e:Exception){JSONObject().put("error","执行失败 · "+e.javaClass.simpleName)}
        catch(e:LinkageError){JSONObject().put("error","解释器不可用 · "+e.javaClass.simpleName)}
    }
}
