package net.apertyotis.createandesiteabound.content.fluids.hyper;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;

import java.util.Set;

/**
 * 一个难题在于，机械动力的流体网络机制是，将多源多汇的管道网络抽象为若干共用管道的单源多汇网络处理。<br/>
 * 那么某个网络失效时，应该如何清除它影响的液流，而完全不影响共用路径的其他网络？<br/>
 * 先前的方案依赖于比较 {@link com.simibubi.create.content.fluids.PipeConnection.Flow} 内液体类型来遍历管道，但实践表明该数据仅适合视觉渲染。<br/>
 * 为此，引入独立于原版区块机制的全维度统一网络状态管理机制，直接让每个 Flow 记录所属的网络，可以避免很多困境。
 */
public final class NetworkState {
    final LongSet involvedChunks = new LongOpenHashSet(2);
    // Linked only while watched. A pressure wipe can stop the source ticking before it resets.
    Set<NetworkState> pendingCleanup;
    private boolean valid = true;

    public boolean isValid() {
        return valid;
    }

    public void invalidate() {
        if (!valid)
            return;
        valid = false;
        if (pendingCleanup != null)
            pendingCleanup.add(this);
    }
}
