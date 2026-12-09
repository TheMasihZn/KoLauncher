local _ = require("gettext")
return {
    name = "AndroidInputBridge",                                             -- Internal plugin identifier used in code (e.g., "dictionary", "clock", "wifi")
    fullname = _("AndroidInputBridge"),                                      -- Display name shown in UI (translatable) (e.g., "Dictionary", "Clock Widget", "WiFi Manager")
    description = _([[Use any Android device in vicinity as input device]]), -- Plugin description shown in manager (translatable) (e.g., "Provides dictionary lookup functionality")
    icon = "appbar.menu",                                                    -- Use a built-in KOReader icon to avoid external assets
    version = "1.0.0",                                                       -- Plugin version for updates (e.g., "1.2.3", "0.9.0")
    author = "Masih",                                                      -- Plugin creator/maintainer (e.g., "John Doe", "KOReader Team")
    license = "All rights reserved (personal use)",                                                     -- Software license (e.g., "AGPL", "MIT", "GPL-3.0")
    category = "tools",                                                      -- Show this plugin under the Tools menu
    conflicts = {},                                                          -- List of incompatible plugins (e.g., {"old_dictionary", "legacy_widget"})
    requires = {},                                                           -- List of required plugins (e.g., {"base_widget", "settings"})
    sorting_hint = "replace",                                                -- Hint for menu sorting (e.g., "dictionary", "zzz_last")
    priority = 1,                                                            -- Plugin loading order priority (e.g., 1 for highest, 100 for lowest)
    configurable = true,                                                     -- Whether plugin has settings (true/false)
    main = "main",                                                           -- Entry point module name (e.g., "main", "init")
}
