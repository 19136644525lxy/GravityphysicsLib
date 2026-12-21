package github.yifei.gravityphysicslib.fabric;

import github.yifei.gravityphysicslib.GravityPhysicsLib;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.fabricmc.loader.api.metadata.ModDependency;
import net.fabricmc.loader.api.metadata.ModMetadata;

public final class GravityPhysicsLibFabric implements ModInitializer {
    @Override
    public void onInitialize() {
        GravityPhysicsLib.init(GravityPhysicsLibFabric::isRequiredByAnotherMod);
    }

    private static boolean isRequiredByAnotherMod() {
        for (ModContainer container : FabricLoader.getInstance().getAllMods()) {
            ModMetadata metadata = container.getMetadata();
            if (GravityPhysicsLib.MOD_ID.equals(metadata.getId())) {
                continue;
            }
            for (ModDependency dependency : metadata.getDependencies()) {
                if (dependency.getKind() == ModDependency.Kind.DEPENDS
                        && GravityPhysicsLib.MOD_ID.equals(dependency.getModId())) {
                    return true;
                }
            }
        }
        return false;
    }
}
