package com.ntnh.ntnhcore;

import com.ntnh.ntnhcore.modules.ModuleManager;
import com.ntnh.ntnhcore.modules.ntnh.antipenis.FlightRenderer;
import com.ntnh.ntnhcore.modules.tterrag.betterplacement.BetterPlacement;

public class ClientProxy extends CommonProxy {

    @Override
    protected void registerModules() {
        super.registerModules();
        FlightRenderer.register();
        ModuleManager.register(new BetterPlacement());
    }
}
