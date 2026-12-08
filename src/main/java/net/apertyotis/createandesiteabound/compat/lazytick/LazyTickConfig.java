package net.apertyotis.createandesiteabound.compat.lazytick;

import net.pinkcats.createlazytick.config.ServerConfig;

public class LazyTickConfig {
    public static int getFluidDelayMax() {
        return ServerConfig.getEnableLazyTick() && ServerConfig.getEnableLazyFluid() ? ServerConfig.getFluidDelayMax() : 1;
    }
}
