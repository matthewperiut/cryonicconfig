package com.periut.cryonicconfig;

public class CryonicConfig {
    // Always the local config: its getters already prefer any value the server has synced.
    public static ConfigStorage getConfig(String mod_id) {
        return UtilityCryonicConfig.local(mod_id);
    }
}
