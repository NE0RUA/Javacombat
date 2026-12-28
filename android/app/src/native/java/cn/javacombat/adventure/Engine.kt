package cn.javacombat.adventure
import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import org.mozilla.javascript.Context as Rhino
import org.mozilla.javascript.Function
import org.mozilla.javascript.Scriptable
import java.util.concurrent.Executors

internal object Engine {
    // Serialized across a dedicated 4 MB-stack daemon thread so Rhino recursion never overflows ART worker stacks.
    // User Java code is always passed as data, never evaluated as JS.
    private val lock = Any()
    private var scope: Scriptable? = null
    private val judgeExecutor = Executors.newSingleThreadExecutor { runnable ->
        Thread(null, runnable, "jc-judge", 4L * 1024L * 1024L).apply {
            isDaemon = true
        }
    }

    fun executeAsync(
        ctx: Context,
        src: String,
        level: JSONObject?,
        input: String,
        onResult: (JSONObject) -> Unit,
    ) {
        val appCtx = ctx.applicationContext
        val safeLevel = level?.let(::trimLevel)
        try {
            judgeExecutor.execute {
                val res = execute(appCtx, src, safeLevel, input)
                try {
                    onResult(res)
                } catch (t: Throwable) {
                    CrashLog.record(appCtx, "Engine.onResult", t)
                }
            }
        } catch (t: Throwable) {
            CrashLog.record(appCtx, "Engine.executeAsync", t)
            runCatching { onResult(errResult("判题线程启动失败 · ${t.javaClass.simpleName}")) }
        }
    }

    private fun trimLevel(level: JSONObject): JSONObject =
        JSONObject().apply {
            put("id", level.optString("id"))
            put("grid", level.optJSONArray("grid") ?: JSONArray())
            put("doors", level.optJSONArray("doors") ?: JSONArray())
            put("enemies", level.optJSONArray("enemies") ?: JSONArray())
        }

    fun execute(ctx: Context, src: String, level: JSONObject?, input: String): JSONObject {
        synchronized(lock) {
            val appCtx = ctx.applicationContext
            var cx: Rhino? = null
            return try {
                cx = Rhino.enter()
                cx.optimizationLevel = -1
                cx.languageVersion = Rhino.VERSION_ES6
                cx.setClassShutter { false }
                val env = scope ?: cx.initSafeStandardObjects().also { newScope ->
                    appCtx.assets.open("engine.js").bufferedReader().use { reader ->
                        cx.evaluateReader(newScope, reader, "engine", 1, null)
                    }
                    scope = newScope
                }
                val fn = env.get("execute", env) as? Function
                    ?: run {
                        scope = null
                        return errResult("解释器入口异常，请重试一次。")
                    }
                val payload = JSONObject()
                    .put("code", src)
                    .put("level", level?.let(::trimLevel) ?: JSONObject.NULL)
                    .put("input", input)
                    .toString()
                val raw = Rhino.toString(fn.call(cx, env, env, arrayOf(payload)))
                if (raw.isBlank()) errResult("解释器未返回结果，请检查代码后重试。")
                else JSONObject(raw)
            } catch (t: Throwable) {
                if (t is Error || t is IllegalStateException) scope = null
                CrashLog.record(appCtx, "Engine.execute", t)
                val detail = t.message?.take(120)?.takeIf { it.isNotBlank() }?.let { "：$it" }.orEmpty()
                val prefix = if (t is LinkageError || t is VirtualMachineError) "解释器运行受限" else "执行异常"
                errResult("$prefix · ${t.javaClass.simpleName}$detail")
            } finally {
                if (cx != null) {
                    runCatching { Rhino.exit() }
                }
            }
        }
    }

    private fun errResult(msg: String): JSONObject =
        JSONObject()
            .put("passed", false)
            .put("error", msg)
            .put("stdout", "")
            .put("frames", JSONArray())
}


