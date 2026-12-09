-- Lua 5.1 checks for the plugins in mine/: every file parses, and every
-- _meta.lua returns a table with name, fullname and description.
-- Run: lua5.1 tests/check_lua.lua <files...>
local function gettext() return function(s) return s end end
package.preload["gettext"] = gettext
package.preload["l10n.gettext"] = gettext

local fails = 0
for _, path in ipairs(arg) do
    local chunk, err = loadfile(path)
    if not chunk then
        print("FAIL parse " .. err); fails = fails + 1
    elseif path:match("_meta%.lua$") then
        local ok, meta = pcall(chunk)
        if not ok or type(meta) ~= "table" then
            print("FAIL meta " .. path .. ": " .. tostring(meta)); fails = fails + 1
        else
            for _, k in ipairs({ "name", "fullname", "description" }) do
                if type(meta[k]) ~= "string" or meta[k] == "" then
                    print("FAIL meta " .. path .. ": missing " .. k); fails = fails + 1
                end
            end
        end
    end
end
print(#arg .. " Lua file(s), " .. fails .. " failure(s)")
os.exit(fails == 0 and 0 or 1)
