package com.nametagicon.client.compat;

import com.nametagicon.client.gui.NametagIconConfigScreen;
import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;

public class ModMenuIntegration implements ModMenuApi {
    @Override
    public ConfigScreenFactory<?> getModConfigScreenFactory() {
        return NametagIconConfigScreen::new;
    }
}
