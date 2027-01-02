# Dragon Feeding Trough
Unofficial add-on for Book of Dragons (NeoForge, Minecraft 1.21.1). Not made or approved by its authors.
Status: first version, not yet compiled or tested in game.

## Build it (no installs, using GitHub)
1. Make a new GitHub repository and upload everything in this folder, including the hidden `.github` folder.
   If the upload skips `.github`, use "Add file > Create new file", name it `.github/workflows/build.yml`
   and paste in that file's contents.
2. Open the Actions tab and wait for "Build mod" to finish.
3. Download `dragontrough-jar` from the finished run, unzip it, and put the jar in your `mods` folder
   next to Book of Dragons and FAUNA Engine.

## Build it on your PC (needs Java 21 and Gradle 8.14)
Run `gradle build` in this folder. The jar appears in `build/libs`.

## Use it
Craft: a plank, an iron ingot and a plank in one row, with three planks below (5 planks total).
Right-click to open it and put in food. Hungry tamed Book of Dragons dragons within 20 blocks eat from it
until full. The - and + buttons set a lower stopping point (10% to 100%) for each trough.
The upper - and + buttons set how many hunger bars (1 to 9, out of 10) must be gone before a dragon starts. Hoppers can refill it.
Change the speed and range in
`config/dragontrough-common.toml`.

## Dragon Leash
Craft: one lead and any one dragon scale, anywhere in the crafting grid.
Right-click a wild dragon or your own tamed one to attach it, then right-click a fence to tie it up.
A dragon that falls behind is pulled along, and the lead only snaps if the dragon is stuck on a block more than 10 blocks away. Right-click the dragon while holding its lead to take it off.

## Dragon Treat
Craft: any fish, wheat and sugar (makes 2).
Right-click a dragon with it. The dragon warms to you, and your own dragon also gains trust.
Give treats to two dragons within 2 minutes and 16 blocks of each other and they warm to each other.
Each dragon takes one treat a minute.
