package cn.javacombat.adventure

import android.view.Choreographer
import android.view.View
import android.view.ViewGroup
import androidx.compose.runtime.*
import androidx.compose.runtime.snapshots.Snapshot
import kotlinx.coroutines.*

/** Compose runtime renders real framework widgets. Each node owns one Android view. */
private class WidgetApplier(root: ViewGroup) : AbstractApplier<View>(root) {
    private val parent get() = current as ViewGroup
    override fun insertTopDown(index: Int, instance: View) = Unit
    override fun insertBottomUp(index: Int, instance: View) = parent.addView(instance, index)
    override fun remove(index: Int, count: Int) = parent.removeViews(index, count)
    override fun move(from: Int, to: Int, count: Int) {
        val block = List(count) { parent.getChildAt(from + it) }
        remove(from, count)
        val offset = if (from < to) to - count else to
        block.forEachIndexed { index, child -> parent.addView(child, offset + index) }
    }
    override fun onClear() = (root as ViewGroup).removeAllViews()
}

private object DisplayClock : MonotonicFrameClock {
    override suspend fun <R> withFrameNanos(onFrame: (Long) -> R): R =
        suspendCancellableCoroutine { continuation ->
            val scheduler = Choreographer.getInstance()
            val callback = Choreographer.FrameCallback { time ->
                if (continuation.isActive) continuation.resumeWith(runCatching { onFrame(time) })
            }
            continuation.invokeOnCancellation { scheduler.removeFrameCallback(callback) }
            scheduler.postFrameCallback(callback)
        }
}

internal class NativeComposition(root: ViewGroup) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate + DisplayClock)
    private val recomposer = Recomposer(scope.coroutineContext)
    private val composition = Composition(WidgetApplier(root), recomposer)
    private val changes = Snapshot.registerGlobalWriteObserver {
        root.post { Snapshot.sendApplyNotifications() }
    }
    fun render(content: @Composable () -> Unit) {
        scope.launch { recomposer.runRecomposeAndApplyChanges() }
        composition.setContent(content)
    }
    fun dispose() {
        changes.dispose()
        composition.dispose()
        recomposer.cancel()
        scope.cancel()
    }
}

@Composable
internal fun Widget(factory: () -> View, children: @Composable () -> Unit = {}) {
    ComposeNode<View, WidgetApplier>(factory = factory, update = {}, content = children)
}
