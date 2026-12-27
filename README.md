# SignLink
[Spigot Resource Page](https://www.spigotmc.org/resources/signlink.39593/) | [Dev Builds](https://ci.mg-dev.eu/job/SignLink/)

A simple plugin 'framework' to display variables on signs based on keys.

**This is an unofficial Fabric port for Minecraft 26.3.** Players can join with an unmodified client.
- Disclaimer: This was ported entirely using Claude as a quick solution for migrating my personal building server to fabric. It is not a serious project and will likely not be maintained.

## Installation
1. Install the Fabric version of TrainCarts, with everything that it requires (Fabric Loader, Fabric API and Java 25)
2. Put the SignLink jar in the `mods` folder, next to the TrainCarts jar
3. Optional: install [Text Placeholder API](https://modrinth.com/mod/placeholder-api) to display placeholders of other mods on signs

Both jars must be built from matching sources. When updating one of them, update the other as well.

The variables and configuration are stored in `config/SignLink`, in the same format as the plugin.

## Usage
* Write `%name%` on a sign to display the variable. Use `%name` on the first sign and `%` on the last to continue the text on the signs next to it
* Use `/variable edit name set some text` to change the value, and `/variable help` for all commands
* The variables `time`, `date`, `tps` and `playername` are always available
* TrainCarts trigger signs set the arrival time (`name` and `nameT`), train name (`nameN`), destination (`nameD`) and speed (`nameV`)

By default, operators can use all commands and make signs with variables. The permissions are the same as those of the plugin, such as `signlink.addsign`.

## Placeholders
The PlaceholderAPI plugin does not exist for Fabric. The Text Placeholder API mod is supported instead:
* `%player:name%` on a sign displays that placeholder. Names of the plugin, like `%player_name%`, work if the mod has a placeholder with the same name
* Variables on signs can't have spaces, so arguments are written after a slash: `%namespace:placeholder/argument%`
* Other mods can display the variables of SignLink with `%signlink:var name%` or `%sl:var name%`, instead of `%signlink_name%`
* Placeholders are updated when a player joins or teleports. Use `/variable edit player:name papiautoupdate true` to update one every tick

## Building
The source code of the Fabric version of TrainCarts must be in a folder named `TrainCarts-Fabric` next to this one. Use `-Ptraincarts.dir=<path>` if it is somewhere else.

* `./gradlew build` writes the mod to `build/libs`, and builds the TrainCarts jar as well
* `./gradlew runGameTest` runs the in-game tests, `./gradlew productionGameTest` runs them with the built jars
