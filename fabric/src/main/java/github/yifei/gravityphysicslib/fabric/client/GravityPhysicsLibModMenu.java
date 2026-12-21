package github.yifei.gravityphysicslib.fabric.client;

import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;

/** Registers the Fabric ModMenu configuration screen. */
public final class GravityPhysicsLibModMenu implements ModMenuApi {
    @Override
    public ConfigScreenFactory<?> getModConfigScreenFactory() {
        return GravityConfigScreen::new;
    }
}
