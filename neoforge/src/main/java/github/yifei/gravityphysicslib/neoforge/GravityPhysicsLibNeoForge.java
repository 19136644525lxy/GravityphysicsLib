package github.yifei.gravityphysicslib.neoforge;

import github.yifei.gravityphysicslib.GravityPhysicsLib;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforgespi.language.IModInfo;

@Mod(GravityPhysicsLib.MOD_ID)
public final class GravityPhysicsLibNeoForge {
    public GravityPhysicsLibNeoForge() {
        GravityPhysicsLib.init(GravityPhysicsLibNeoForge::isRequiredByAnotherMod);
    }

    private static boolean isRequiredByAnotherMod() {
        for (IModInfo mod : ModList.get().getMods()) {
            if (GravityPhysicsLib.MOD_ID.equals(mod.getModId())) {
                continue;
            }
            for (IModInfo.ModVersion dependency : mod.getDependencies()) {
                if (dependency.getType() == IModInfo.DependencyType.REQUIRED
                        && GravityPhysicsLib.MOD_ID.equals(dependency.getModId())) {
                    return true;
                }
            }
        }
        return false;
    }
}
